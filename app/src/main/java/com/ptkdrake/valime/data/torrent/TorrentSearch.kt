package com.ptkdrake.valime.data.torrent

import com.ptkdrake.valime.data.cache.AppCache
import com.ptkdrake.valime.data.model.Media
import com.ptkdrake.valime.diagnostics.DiagnosticsLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** AniDB's ids for one AniList title, as ani.zip maps them. */
@Serializable
internal data class AniDbEpisodeMap(
    val anidbAid: Int? = null,
    /** AniList episode number to AniDB episode id. */
    val episodeIds: Map<Int, Int> = emptyMap(),
)

/**
 * Finds torrents for one episode, the way Shiru's sources do.
 *
 * Shiru itself ships no sources; the community ones it is used with all reduce to the same three
 * calls, and this makes them directly:
 *
 *  1. **ani.zip** maps the AniList id to AniDB's anime id and each episode's AniDB episode id.
 *  2. **AnimeTosho** is asked by that episode id (`?eid=`), which is an exact match — AnimeTosho
 *     files every Nyaa/TokyoTosho/AniDex release against AniDB itself. A title with no per-episode
 *     match is asked by anime id (`?aid=`), which also brings back season packs.
 *  3. **SeaDex** (releases.moe) names the releases its editors judge best for the AniList id, with
 *     the file list of each, so a season pack can be played one episode at a time.
 *
 * Nyaa's own search is the last resort, by title and episode number, for titles AniDB has not placed.
 * Every source fails soft: one site being down narrows the list, it does not empty it.
 */
internal class TorrentSearch(
    client: OkHttpClient,
    private val json: Json,
    private val cache: AppCache,
) {
    private val client = client.newBuilder()
        // Short enough that mapping, AnimeTosho and the Nyaa fallback fit TORRENT_SOURCE_ATTEMPT_TIMEOUT_MS.
        .callTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun search(
        media: Media,
        episode: Int,
        preferredHeight: Int?,
        support: DecoderSupport,
        subtitleLanguage: String = "eng",
    ): List<TorrentCandidate> = coroutineScope {
        // SeaDex needs no mapping, so it runs while the mapping is fetched.
        val seaDex = async { soft("seadex") { seaDex(media.id, episode) } }
        val mapping = runCatching { episodeMap(media.id) }
            .onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                DiagnosticsLog.throwable("Torrent ani.zip mapping failed id=${media.id}", it)
            }
            .getOrNull()
        val eid = mapping?.episodeIds?.get(episode)
        val byEpisode = async { if (eid != null) soft("animetosho-eid") { animeTosho("eid", eid, TorrentAccuracy.HIGH) } else emptyList() }
        val byAnime = async {
            val aid = mapping?.anidbAid ?: return@async emptyList()
            soft("animetosho-aid") { animeTosho("aid", aid, TorrentAccuracy.MEDIUM) }
        }
        var found = seaDex.await() + byEpisode.await() + byAnime.await()
        if (rankTorrents(found, episode, preferredHeight, support, subtitleLanguage).size < 3) {
            found = found + soft("nyaa") { nyaa(media, episode) }
        }
        val ranked = rankTorrents(found, episode, preferredHeight, support, subtitleLanguage)
        DiagnosticsLog.event(
            category = "torrent",
            name = "torrent.search",
            attributes = mapOf(
                "anilistId" to media.id,
                "episode" to episode,
                "eid" to (eid ?: -1),
                "found" to found.size,
                "offered" to ranked.size,
            ),
        )
        ranked
    }

    private suspend fun soft(source: String, block: suspend () -> List<TorrentCandidate>): List<TorrentCandidate> =
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            DiagnosticsLog.throwable("Torrent source failed source=$source", e)
            emptyList()
        }

    suspend fun episodeMap(anilistId: Int): AniDbEpisodeMap = cache.getOrFetch(
        key = "torrent:anidbmap:v1:$anilistId",
        serializer = AniDbEpisodeMap.serializer(),
        ttlMs = MAPPING_TTL_MS,
    ) {
        runInterruptible(Dispatchers.IO) { parseAniZipEpisodes(json.parseToJsonElement(get("https://api.ani.zip/v1/episodes?anilist_id=$anilistId"))) }
    }

    private suspend fun animeTosho(param: String, id: Int, accuracy: TorrentAccuracy): List<TorrentCandidate> =
        runInterruptible(Dispatchers.IO) {
            // The feed moved from animetosho.org to .net in 2026; the old feed host no longer resolves.
            parseAnimeTosho(json.parseToJsonElement(get("https://feed.animetosho.net/json?$param=$id")), accuracy)
        }

    private suspend fun seaDex(anilistId: Int, episode: Int): List<TorrentCandidate> = runInterruptible(Dispatchers.IO) {
        val url = "https://releases.moe/api/collections/entries/records".toHttpUrl().newBuilder()
            .addQueryParameter("filter", "(alID=$anilistId)")
            .addQueryParameter("expand", "trs")
            .build()
        parseSeaDex(json.parseToJsonElement(get(url.toString())), episode)
    }

    private suspend fun nyaa(media: Media, episode: Int): List<TorrentCandidate> = runInterruptible(Dispatchers.IO) {
        val titles = listOfNotNull(media.title.romaji, media.title.english).distinct().take(2)
        titles.flatMap { title ->
            val url = "https://nyaa.si/".toHttpUrl().newBuilder()
                .addQueryParameter("page", "rss")
                .addQueryParameter("q", "$title %02d".format(episode))
                .addQueryParameter("c", "1_2")
                .addQueryParameter("f", "0")
                .build()
            runCatching { parseNyaaRss(get(url.toString())) }.getOrDefault(emptyList())
        }
    }

    private fun get(url: String): String {
        val request = Request.Builder().url(url).header("Accept", "application/json, application/xml;q=0.9").build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} from ${request.url.host}")
            response.body.string()
        }
    }

    private companion object {
        const val MAPPING_TTL_MS = 3L * 24 * 60 * 60 * 1000
    }
}

private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.content.toIntOrNull() }
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.let { it.longOrNull ?: it.content.toLongOrNull() }

/** ani.zip's `/v1/episodes` answer, reduced to AniDB ids. Specials ("S1") are not AniList episodes. */
internal fun parseAniZipEpisodes(root: JsonElement): AniDbEpisodeMap {
    val obj = root.obj() ?: return AniDbEpisodeMap()
    val aid = obj["mappings"].obj()?.int("anidb_id")
    val episodes = obj["episodes"].obj().orEmpty().mapNotNull { (key, value) ->
        val number = key.toIntOrNull() ?: return@mapNotNull null
        val eid = value.obj()?.int("anidbEid") ?: return@mapNotNull null
        number to eid
    }.toMap()
    return AniDbEpisodeMap(aid, episodes)
}

/** AnimeTosho's JSON feed. Its seeder counts above 30k are a sentinel for "never scraped". */
internal fun parseAnimeTosho(root: JsonElement, accuracy: TorrentAccuracy): List<TorrentCandidate> {
    val items = (root as? JsonArray) ?: return emptyList()
    return items.mapNotNull { element ->
        val item = element.obj() ?: return@mapNotNull null
        val hash = item.str("info_hash")?.lowercase()?.takeIf(::isInfoHash) ?: return@mapNotNull null
        val title = item.str("title") ?: item.str("torrent_name") ?: return@mapNotNull null
        val magnet = item.str("magnet_uri")?.let(::withDefaultTrackers) ?: buildMagnet(hash, title)
        TorrentCandidate(
            title = title,
            infoHash = hash,
            magnet = magnet,
            seeders = item.int("seeders")?.takeIf { it in 0 until 30_000 },
            leechers = item.int("leechers")?.takeIf { it in 0 until 30_000 },
            sizeBytes = item.long("total_size"),
            publishedAtEpochSec = item.long("timestamp"),
            accuracy = accuracy,
            origin = "AnimeTosho",
        )
    }
}

/**
 * SeaDex's entry for a title. Only releases on Nyaa carry a usable hash — the private trackers'
 * are published as "<redacted>" — and a season pack is only offered when its file list names this
 * episode, because SeaDex lists one entry per season and the wrong season would otherwise play.
 */
internal fun parseSeaDex(root: JsonElement, episode: Int): List<TorrentCandidate> {
    val entries = root.obj()?.get("items") as? JsonArray ?: return emptyList()
    return entries.flatMap { entryElement ->
        val torrents = entryElement.obj()?.get("expand").obj()?.get("trs") as? JsonArray ?: return@flatMap emptyList()
        torrents.mapNotNull { element ->
            val torrent = element.obj() ?: return@mapNotNull null
            val hash = torrent.str("infoHash")?.lowercase()?.takeIf(::isInfoHash) ?: return@mapNotNull null
            if (!torrent.str("tracker").equals("Nyaa", ignoreCase = true)) return@mapNotNull null
            val files = (torrent["files"] as? JsonArray).orEmpty().mapIndexedNotNull { index, file ->
                val f = file.obj() ?: return@mapIndexedNotNull null
                TorrentFileEntry(index, f.str("name") ?: return@mapIndexedNotNull null, f.long("length") ?: 0L)
            }
            val fileIndex = pickEpisodeFile(files, episode) ?: return@mapNotNull null
            val file = files.first { it.index == fileIndex }
            val group = torrent.str("releaseGroup")
            val best = (torrent["isBest"] as? JsonPrimitive)?.booleanOrNull == true
            TorrentCandidate(
                title = file.path.substringAfterLast('/'),
                infoHash = hash,
                magnet = buildMagnet(hash, group?.let { "[$it] ${file.path.substringAfterLast('/')}" }),
                seeders = null,
                leechers = null,
                sizeBytes = file.size.takeIf { it > 0 },
                publishedAtEpochSec = null,
                accuracy = TorrentAccuracy.HIGH,
                origin = "SeaDex",
                seaDex = if (best) SeaDexRank.BEST else SeaDexRank.ALT,
                fileName = file.path.substringAfterLast('/'),
                parsed = ReleaseNames.parse(file.path.substringAfterLast('/')).copy(group = group ?: ReleaseNames.parse(file.path).group),
            )
        }
    }
}

private val NYAA_ITEM = Regex("""<item>([\s\S]*?)</item>""")

private fun nyaaTag(item: String, tag: String): String? =
    Regex("""<$tag>(?:<!\[CDATA\[)?([\s\S]*?)(?:]]>)?</$tag>""").find(item)?.groupValues?.get(1)?.trim()

/** Nyaa's RSS search. Sizes are written "1.4 GiB". */
internal fun parseNyaaRss(xml: String): List<TorrentCandidate> = NYAA_ITEM.findAll(xml).mapNotNull { match ->
    val item = match.groupValues[1]
    val hash = nyaaTag(item, "nyaa:infoHash")?.lowercase()?.takeIf(::isInfoHash) ?: return@mapNotNull null
    val title = nyaaTag(item, "title")?.let(::unescapeXml) ?: return@mapNotNull null
    TorrentCandidate(
        title = title,
        infoHash = hash,
        magnet = buildMagnet(hash, title),
        seeders = nyaaTag(item, "nyaa:seeders")?.toIntOrNull(),
        leechers = nyaaTag(item, "nyaa:leechers")?.toIntOrNull(),
        sizeBytes = nyaaTag(item, "nyaa:size")?.let(::parseHumanSize),
        publishedAtEpochSec = null,
        accuracy = TorrentAccuracy.LOW,
        origin = "Nyaa",
    )
}.toList()

private fun unescapeXml(text: String): String = text
    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")

internal fun parseHumanSize(text: String): Long? {
    val match = Regex("""([\d.]+)\s*([KMGT]i?B)""", RegexOption.IGNORE_CASE).find(text) ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    val unit = when (match.groupValues[2].uppercase().first()) {
        'K' -> 1L shl 10
        'M' -> 1L shl 20
        'G' -> 1L shl 30
        'T' -> 1L shl 40
        else -> 1L
    }
    return (value * unit).toLong()
}

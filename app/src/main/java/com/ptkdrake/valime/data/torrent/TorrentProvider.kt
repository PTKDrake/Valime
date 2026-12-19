package com.ptkdrake.valime.data.torrent

import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.net.ConnectivityManager
import com.ptkdrake.valime.data.cache.AppCache
import com.ptkdrake.valime.data.model.Media
import com.ptkdrake.valime.data.model.SourcesResult
import com.ptkdrake.valime.data.model.StreamItem
import com.ptkdrake.valime.data.remote.EpisodeAvailability
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.playback.torrent.TorrentStreamRequest
import com.ptkdrake.valime.playback.torrent.TorrentUris
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

/** Why the torrent server declined before searching, worded for the viewer. */
internal class TorrentUnavailableException(message: String) : IllegalStateException(message)

/**
 * The "Torrent" server: an episode's releases as playable streams.
 *
 * Every release becomes one [StreamItem], best first, so the player's existing fallback walks down
 * the list when one cannot be opened (no peers sent its file list) exactly as it walks a provider's
 * mirrors. Nothing is downloaded here — the swarm is joined when the player first reads the stream.
 */
internal class TorrentProvider(
    private val context: Context,
    client: OkHttpClient,
    json: Json,
    cache: AppCache,
) {
    private val search = TorrentSearch(client, json, cache)

    /**
     * Every aired episode, sub only. There is no cheap way to ask the torrent sites which episodes
     * exist, so the server lists the season and a missing episode is answered at resolve time.
     */
    fun episodeAvailability(count: Int): EpisodeAvailability = EpisodeAvailability.counts(sub = count, dub = 0)

    suspend fun sources(media: Media, episode: Int): SourcesResult {
        if (SettingsStore.torrentWifiOnly.value && isMetered()) {
            throw TorrentUnavailableException("Torrents only play on Wi-Fi. Change this in Settings › Torrent.")
        }
        val ranked = search.search(
            media = media,
            episode = episode,
            preferredHeight = SettingsStore.torrentResolution.value.height,
            support = decoderSupport(),
            subtitleLanguage = SettingsStore.preferredSubtitleLanguage.value.storedValue.ifEmpty { "eng" },
        )
        if (ranked.isEmpty()) throw TorrentUnavailableException("No torrent found for episode $episode")
        // A release picked by name from the panel plays first; the rest keep their ranking.
        val preferred = TorrentReleases.takePreferred(media.id, episode)
        val ordered = ranked.sortedByDescending { it.infoHash.equals(preferred, ignoreCase = true) }
        val streams = ordered.mapIndexed { index, candidate ->
            val fileName = candidate.fileName
            val extension = (fileName ?: candidate.title).substringAfterLast('.', "").lowercase()
                .takeIf { it in setOf("mkv", "mp4", "webm", "m4v") } ?: "mkv"
            val url = TorrentUris.build(
                TorrentStreamRequest(candidate.infoHash, candidate.magnet, episode, fileName),
                extension,
            )
            TorrentReleases.remember(url, candidate)
            StreamItem(
                url = url,
                type = extension,
                quality = candidate.shortLabel(),
                audio = if (candidate.parsed.dualAudio) "dual" else null,
                referer = null,
                isActive = index == 0,
                width = null,
                height = candidate.parsed.resolution,
            )
        }
        TorrentReleases.rememberEpisode(media.id, episode, streams)
        return SourcesResult(streams = streams, subtitles = emptyList(), skip = null, download = null)
    }

    private fun isMetered(): Boolean =
        (context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.isActiveNetworkMetered ?: false

    private companion object {
        @Volatile var cachedSupport: DecoderSupport? = null

        fun decoderSupport(): DecoderSupport = cachedSupport ?: probeDecoders().also { cachedSupport = it }

        fun probeDecoders(): DecoderSupport = runCatching {
            val decoders = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filterNot { it.isEncoder }
            fun supports(mime: String) = decoders.any { info -> info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
            val hevc10 = decoders.any { info ->
                info.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) } &&
                    runCatching {
                        info.getCapabilitiesForType("video/hevc").profileLevels.any {
                            it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10
                        }
                    }.getOrDefault(false)
            }
            DecoderSupport(hevc = supports("video/hevc"), hevc10Bit = hevc10, av1 = supports("video/av01"))
        }.getOrDefault(DecoderSupport(hevc = true, hevc10Bit = false, av1 = false))
    }
}

/**
 * The release behind each torrent stream URL, for the picker to describe it. A lookup that misses —
 * after a process restart — only costs the picker its detail line; playback reads the URL itself.
 */
internal object TorrentReleases {
    private val byUrl = ConcurrentHashMap<String, TorrentCandidate>()

    fun remember(url: String, candidate: TorrentCandidate) {
        if (byUrl.size > 400) byUrl.clear()
        byUrl[url] = candidate
    }

    fun forUrl(url: String): TorrentCandidate? = byUrl[url]

    /**
     * Recent searches' releases by episode, so the panel can offer them while another server plays.
     * Keyed per episode because the next episode is searched ahead of time while this one plays.
     */
    private val byEpisode = object : LinkedHashMap<Pair<Int, Int>, List<StreamItem>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Int, Int>, List<StreamItem>>?) = size > 6
    }
    private val preferred = ConcurrentHashMap<Pair<Int, Int>, String>()

    /** Bumped when releases are learned, so an open picker refreshes. */
    val revision = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun rememberEpisode(anilistId: Int, episode: Int, streams: List<StreamItem>) {
        synchronized(byEpisode) { byEpisode[anilistId to episode] = streams }
        revision.value++
    }

    fun forEpisode(anilistId: Int, episode: Int): List<StreamItem> =
        synchronized(byEpisode) { byEpisode[anilistId to episode] }.orEmpty()

    /** Asks the next torrent resolve of this episode to start with this release. */
    fun prefer(anilistId: Int, episode: Int, infoHash: String) {
        preferred[anilistId to episode] = infoHash
    }

    fun takePreferred(anilistId: Int, episode: Int): String? = preferred.remove(anilistId to episode)

    /** The torrent stream the player is on, so a picker outside it can mark the release playing. */
    val playingUrl = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** Releases a picker asked the player to switch to, in place. */
    val switchRequests = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 1)

    fun requestSwitch(url: String) {
        switchRequests.tryEmit(url)
    }
}

/** "1080p · SubsPlease · 120 seeds", the shortest description that tells two releases apart. */
internal fun TorrentCandidate.shortLabel(): String = listOfNotNull(
    parsed.resolution?.let { if (it >= 2160) "4K" else "${it}p" },
    parsed.group,
    seeders?.let { "$it seeds" },
).joinToString(" · ").ifEmpty { title.take(40) }

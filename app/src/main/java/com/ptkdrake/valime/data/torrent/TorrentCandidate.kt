package com.ptkdrake.valime.data.torrent

import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min

/** How sure the source that found a release is that it belongs to the requested episode. */
internal enum class TorrentAccuracy { HIGH, MEDIUM, LOW }

/** SeaDex's verdict on a release, where it has one. */
internal enum class SeaDexRank { BEST, ALT }

/**
 * One release offered for an episode.
 *
 * [seeders] is null when the source that found it does not count peers (SeaDex), which is not the
 * same as a dead torrent and is not ranked as one.
 */
internal data class TorrentCandidate(
    val title: String,
    val infoHash: String,
    val magnet: String,
    val seeders: Int?,
    val leechers: Int?,
    val sizeBytes: Long?,
    val publishedAtEpochSec: Long?,
    val accuracy: TorrentAccuracy,
    val origin: String,
    val seaDex: SeaDexRank? = null,
    /** The file inside the torrent that plays the episode, when the source listed the files. */
    val fileName: String? = null,
    val parsed: ReleaseName = ReleaseNames.parse(title),
)

/** Which of the codecs fansubs encode in this device can decode in hardware or software. */
internal data class DecoderSupport(
    val hevc: Boolean,
    val hevc10Bit: Boolean,
    val av1: Boolean,
) {
    companion object {
        val EVERYTHING = DecoderSupport(hevc = true, hevc10Bit = true, av1 = true)
    }
}

/**
 * The releases worth offering for [episode], best first.
 *
 * Mirrors the order Shiru's picker lands on: SeaDex's chosen release when it is seeded, then
 * whatever matched by AniDB episode id, then the rest — with the viewer's preferred resolution and
 * the swarm's size deciding between equals. Releases this device cannot decode (AV1 without a
 * decoder, 10-bit HEVC without a Main10 profile, Hi10P H.264 anywhere) are dropped rather than
 * ranked low, because the player would only fail on them after the swarm had been joined.
 */
internal fun rankTorrents(
    candidates: List<TorrentCandidate>,
    episode: Int,
    preferredHeight: Int?,
    support: DecoderSupport,
    /** ISO 639-2 code of the subtitles the viewer reads; releases made for another audience sink. */
    subtitleLanguage: String = "eng",
    limit: Int = 12,
): List<TorrentCandidate> {
    val merged = LinkedHashMap<String, TorrentCandidate>()
    for (candidate in candidates) {
        val key = candidate.infoHash.lowercase()
        val existing = merged[key]
        merged[key] = if (existing == null) candidate else mergeCandidates(existing, candidate)
    }
    return merged.values
        .filter { it.coversEpisode(episode) }
        .filter { it.decodableOn(support) }
        .sortedByDescending { it.score(preferredHeight, subtitleLanguage) }
        .take(limit)
}

private fun mergeCandidates(a: TorrentCandidate, b: TorrentCandidate): TorrentCandidate {
    val primary = if (b.accuracy.ordinal < a.accuracy.ordinal) b else a
    val other = if (primary === a) b else a
    return primary.copy(
        seeders = listOfNotNull(a.seeders, b.seeders).maxOrNull(),
        leechers = listOfNotNull(a.leechers, b.leechers).maxOrNull(),
        sizeBytes = primary.sizeBytes ?: other.sizeBytes,
        publishedAtEpochSec = primary.publishedAtEpochSec ?: other.publishedAtEpochSec,
        seaDex = primary.seaDex ?: other.seaDex,
        fileName = primary.fileName ?: other.fileName,
        magnet = if (primary.magnet.contains("&tr=")) primary.magnet else other.magnet,
    )
}

private fun TorrentCandidate.coversEpisode(episode: Int): Boolean {
    if (fileName != null) return true
    val range = parsed.episodes ?: return accuracy == TorrentAccuracy.HIGH || parsed.batch
    return episode in range
}

private fun TorrentCandidate.decodableOn(support: DecoderSupport): Boolean = when (parsed.codec) {
    VideoCodec.AV1 -> support.av1
    VideoCodec.HEVC -> support.hevc && (!parsed.tenBit || support.hevc10Bit)
    // 10-bit H.264 has no hardware decoder on any phone or TV box.
    VideoCodec.AVC -> !parsed.tenBit
    VideoCodec.UNKNOWN -> !parsed.tenBit || support.hevc10Bit
}

internal fun TorrentCandidate.score(preferredHeight: Int?, subtitleLanguage: String = "eng"): Double {
    var score = when (seaDex) {
        SeaDexRank.BEST -> 30.0
        SeaDexRank.ALT -> 15.0
        null -> 0.0
    }
    score += when (accuracy) {
        TorrentAccuracy.HIGH -> 20.0
        TorrentAccuracy.MEDIUM -> 10.0
        TorrentAccuracy.LOW -> 0.0
    }
    val height = parsed.resolution
    score += when {
        preferredHeight == null -> (height ?: 720) / 108.0
        height == null -> 5.0
        height == preferredHeight -> 20.0
        else -> 20.0 - min(20.0, abs(height - preferredHeight) / 36.0)
    }
    score += when (val seeds = seeders) {
        null -> 14.0
        0 -> -100.0
        // A healthy swarm is what makes a torrent start in seconds rather than a minute, so seeds
        // keep counting well past the first few dozen.
        else -> min(40.0, 14.0 * ln(seeds + 1.0) / ln(10.0))
    }
    if (parsed.batch) score -= 3.0
    // Unmarked releases are English fansubs, which every viewer gets when nothing closer exists.
    score += when (parsed.subtitleLanguage) {
        null -> 0.0
        subtitleLanguage -> 15.0
        RAW_RELEASE -> -45.0
        else -> -40.0
    }
    return score
}

/** Public trackers every magnet is given, so a hash alone still finds a swarm without DHT. */
internal val DEFAULT_TRACKERS = listOf(
    "http://nyaa.tracker.wf:7777/announce",
    "udp://open.stealth.si:80/announce",
    "udp://tracker.opentrackr.org:1337/announce",
    "udp://exodus.desync.com:6969/announce",
    "udp://tracker.torrent.eu.org:451/announce",
)

/** A magnet for [infoHash] named [name], carrying [DEFAULT_TRACKERS] plus any [extraTrackers]. */
internal fun buildMagnet(infoHash: String, name: String?, extraTrackers: List<String> = emptyList()): String = buildString {
    append("magnet:?xt=urn:btih:").append(infoHash.lowercase())
    if (!name.isNullOrBlank()) append("&dn=").append(URLEncoder.encode(name, "UTF-8"))
    (extraTrackers + DEFAULT_TRACKERS).distinct().forEach { append("&tr=").append(URLEncoder.encode(it, "UTF-8")) }
}

/** [magnet] with [DEFAULT_TRACKERS] added to whatever trackers it already names. */
internal fun withDefaultTrackers(magnet: String): String {
    val present = Regex("""[?&]tr=([^&]+)""").findAll(magnet)
        .map { java.net.URLDecoder.decode(it.groupValues[1], "UTF-8") }
        .toSet()
    val missing = DEFAULT_TRACKERS.filterNot { it in present }
    return magnet + missing.joinToString("") { "&tr=" + URLEncoder.encode(it, "UTF-8") }
}

private val HEX_HASH = Regex("^[0-9a-fA-F]{40}$")

internal fun isInfoHash(value: String?): Boolean = value != null && HEX_HASH.matches(value)

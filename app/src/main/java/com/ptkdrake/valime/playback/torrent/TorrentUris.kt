package com.ptkdrake.valime.playback.torrent

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * The address a torrent episode plays from, carrying everything needed to open it.
 *
 * Self-contained on purpose: the magnet, the episode and the expected file name all ride in the
 * URI, so a stream URL saved for resume, handed back by the fallback walk or rebuilt after the
 * process died still opens without a registry that would have to survive alongside it.
 *
 * The scheme is the app's own, which is what keeps these reads out of the HTTP stack and the media
 * cache: [TorrentRoutingDataSource] answers it before either is reached.
 */
data class TorrentStreamRequest(
    val infoHash: String,
    val magnet: String,
    val episode: Int?,
    val fileName: String?,
)

object TorrentUris {
    const val SCHEME = "valime-torrent"

    fun build(request: TorrentStreamRequest, extension: String): String = buildString {
        append(SCHEME).append("://").append(request.infoHash.lowercase()).append("/")
        append(request.episode?.let { "e$it" } ?: "file").append('.').append(extension)
        append("?m=").append(encode(request.magnet))
        request.episode?.let { append("&e=").append(it) }
        request.fileName?.let { append("&f=").append(encode(it)) }
    }

    fun isTorrent(uri: String?): Boolean = uri?.startsWith("$SCHEME://", ignoreCase = true) == true

    fun parse(uri: String): TorrentStreamRequest? {
        if (!isTorrent(uri)) return null
        val afterScheme = uri.substring(SCHEME.length + 3)
        val hash = afterScheme.substringBefore('/').substringBefore('?').lowercase()
        if (!Regex("^[0-9a-f]{40}$").matches(hash)) return null
        val query = afterScheme.substringAfter('?', "")
        val params = query.split('&').filter { it.contains('=') }.associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        val magnet = params["m"] ?: "magnet:?xt=urn:btih:$hash"
        return TorrentStreamRequest(
            infoHash = hash,
            magnet = magnet,
            episode = params["e"]?.toIntOrNull(),
            fileName = params["f"],
        )
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}

package com.ptkdrake.valime.playback.torrent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TorrentUrisTest {
    @Test
    fun roundTripsEverythingTheEngineNeeds() {
        val request = TorrentStreamRequest(
            infoHash = "ABCDEF0123456789ABCDEF0123456789ABCDEF01",
            magnet = "magnet:?xt=urn:btih:abcdef0123456789abcdef0123456789abcdef01&dn=%5BG%5D+Show&tr=udp%3A%2F%2Fx%3A1",
            episode = 7,
            fileName = "[G] Show - 07 (1080p) & more.mkv",
        )
        val uri = TorrentUris.build(request, "mkv")
        assertTrue(TorrentUris.isTorrent(uri))
        assertTrue(uri.startsWith("valime-torrent://abcdef0123456789abcdef0123456789abcdef01/e7.mkv?"))
        assertEquals(request.copy(infoHash = request.infoHash.lowercase()), TorrentUris.parse(uri))
    }

    @Test
    fun rejectsAnythingElse() {
        assertFalse(TorrentUris.isTorrent("https://example.com/a.mkv"))
        assertNull(TorrentUris.parse("valime-torrent://not-a-hash/e1.mkv"))
    }
}

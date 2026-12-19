package com.ptkdrake.valime.data.torrent

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TorrentRankingTest {
    private fun candidate(
        title: String,
        hash: Char,
        seeders: Int? = 10,
        accuracy: TorrentAccuracy = TorrentAccuracy.HIGH,
        seaDex: SeaDexRank? = null,
    ) = TorrentCandidate(
        title = title,
        infoHash = hash.toString().repeat(40),
        magnet = "magnet:?xt=urn:btih:" + hash.toString().repeat(40),
        seeders = seeders,
        leechers = 0,
        sizeBytes = null,
        publishedAtEpochSec = null,
        accuracy = accuracy,
        origin = "test",
        seaDex = seaDex,
    )

    @Test
    fun seaDexBestLeadsAndTheWrongEpisodeIsDropped() {
        val ranked = rankTorrents(
            listOf(
                candidate("[SubsPlease] Show - 05 (1080p)", 'a', seeders = 400),
                candidate("[sam] Show - 05 [BD 1080p]", 'b', seeders = null, seaDex = SeaDexRank.BEST),
                candidate("[SubsPlease] Show - 06 (1080p)", 'c', seeders = 900),
            ),
            episode = 5,
            preferredHeight = 1080,
            support = DecoderSupport.EVERYTHING,
        )
        assertEquals(listOf("b", "a"), ranked.map { it.infoHash.take(1) })
    }

    @Test
    fun deadAndUndecodableReleasesGoLastOrNowhere() {
        val ranked = rankTorrents(
            listOf(
                candidate("[A] Show - 05 [1080p]", 'a', seeders = 0),
                candidate("[B] Show - 05 [1080p HEVC 10bit]", 'b', seeders = 50),
                candidate("[C] Show - 05 [720p]", 'c', seeders = 5),
                candidate("[D] Show - 05 [1080p Hi10P]", 'd', seeders = 500),
            ),
            episode = 5,
            preferredHeight = 1080,
            support = DecoderSupport(hevc = true, hevc10Bit = false, av1 = false),
        )
        assertEquals(listOf("c", "a"), ranked.map { it.infoHash.take(1) })
    }

    @Test
    fun duplicatesFromTwoSourcesMerge() {
        val ranked = rankTorrents(
            listOf(
                candidate("[A] Show - 05 [1080p]", 'a', seeders = null, seaDex = SeaDexRank.ALT),
                candidate("[A] Show - 05 [1080p]", 'a', seeders = 42, accuracy = TorrentAccuracy.MEDIUM),
            ),
            episode = 5,
            preferredHeight = 1080,
            support = DecoderSupport.EVERYTHING,
        )
        assertEquals(1, ranked.size)
        assertEquals(42, ranked.single().seeders)
        assertEquals(SeaDexRank.ALT, ranked.single().seaDex)
    }

    @Test
    fun magnetsCarryTheDefaultTrackers() {
        val magnet = buildMagnet("A".repeat(40), "[G] Show - 01")
        assertTrue(magnet.startsWith("magnet:?xt=urn:btih:" + "a".repeat(40)))
        assertTrue(magnet.contains("tracker.opentrackr.org"))
        val extended = withDefaultTrackers("magnet:?xt=urn:btih:" + "b".repeat(40) + "&tr=http%3A%2F%2Fnyaa.tracker.wf%3A7777%2Fannounce")
        assertEquals(1, Regex("nyaa.tracker.wf").findAll(java.net.URLDecoder.decode(extended, "UTF-8")).count())
    }

    @Test
    fun parsesAniZipAnimeToshoSeaDexAndNyaa() {
        val json = Json { ignoreUnknownKeys = true }
        val map = parseAniZipEpisodes(
            json.parseToJsonElement(
                """{"mappings":{"anidb_id":17870},"episodes":{"1":{"anidbEid":271689},"2":{"anidbEid":271690},"S1":{"anidbEid":1}}}""",
            ),
        )
        assertEquals(17870, map.anidbAid)
        assertEquals(mapOf(1 to 271689, 2 to 271690), map.episodeIds)

        val tosho = parseAnimeTosho(
            json.parseToJsonElement(
                """[{"title":"[SubsPlease] Show - 01 (1080p)","info_hash":"cccccccccccccccccccccccccccccccccccccccc","magnet_uri":"magnet:?xt=urn:btih:cccccccccccccccccccccccccccccccccccccccc","seeders":12,"leechers":3,"total_size":1400000000,"timestamp":1700000000},
                   {"title":"no hash"},
                   {"title":"[X] Show - 01","info_hash":"dddddddddddddddddddddddddddddddddddddddd","seeders":4294967295}]""",
            ),
            TorrentAccuracy.HIGH,
        )
        assertEquals(2, tosho.size)
        assertEquals(12, tosho[0].seeders)
        assertEquals(null, tosho[1].seeders)

        val seaDex = parseSeaDex(
            json.parseToJsonElement(
                """{"items":[{"expand":{"trs":[
                  {"infoHash":"<redacted>","tracker":"AB","isBest":true,"files":[{"name":"[sam] Show - 02.mkv","length":5}]},
                  {"infoHash":"eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee","tracker":"Nyaa","isBest":true,"releaseGroup":"sam","files":[{"name":"[sam] Show - 01.mkv","length":5},{"name":"[sam] Show - 02.mkv","length":6}]}
                ]}}]}""",
            ),
            episode = 2,
        )
        assertEquals(1, seaDex.size)
        assertEquals("[sam] Show - 02.mkv", seaDex.single().fileName)
        assertEquals(SeaDexRank.BEST, seaDex.single().seaDex)
        assertEquals("sam", seaDex.single().parsed.group)

        val nyaa = parseNyaaRss(
            """<rss><channel><item><title>[G] Show - 03 [1080p] &amp; more</title><nyaa:seeders>7</nyaa:seeders><nyaa:leechers>1</nyaa:leechers>
            <nyaa:infoHash>ffffffffffffffffffffffffffffffffffffffff</nyaa:infoHash><nyaa:size>1.5 GiB</nyaa:size></item></channel></rss>""",
        )
        assertEquals(1, nyaa.size)
        assertEquals("[G] Show - 03 [1080p] & more", nyaa.single().title)
        assertEquals((1.5 * (1L shl 30)).toLong(), nyaa.single().sizeBytes)
    }
}

package com.ptkdrake.valime.data.torrent

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private val nekoShow = """
        {"data":{"media":{"id":"s1477","episodes":[
          {"id":1,"season":0,"episode":1},
          {"id":10,"season":1,"episode":10},
          {"id":34,"season":2,"episode":10},
          {"id":46,"season":3,"episode":10}
        ],"anilist":{"entries":[
          {"season":1,"src_start":1,"src_end":24,"dst_start":1,"dst_end":24,"ratio":null,"anilist_id":161645},
          {"season":2,"src_start":1,"src_end":24,"dst_start":1,"dst_end":24,"ratio":null,"anilist_id":176301},
          {"season":3,"src_start":1,"src_end":12,"dst_start":1,"dst_end":12,"ratio":null,"anilist_id":195516}
        ]}},"results":[]}}
    """.trimIndent()

    @Test
    fun `nekoBT maps an AniList entry to its own season`() {
        val show = Json.parseToJsonElement(nekoShow)
        assertEquals(NekoBtEpisode("s1477", "34"), nekoBtEpisode(show, anilistId = 176301, episode = 10))
        assertEquals(NekoBtEpisode("s1477", "46"), nekoBtEpisode(show, anilistId = 195516, episode = 10))
        assertNull(nekoBtEpisode(show, anilistId = 195516, episode = 13))
    }

    @Test
    fun `nekoBT without a mapping table only matches a single-season show`() {
        val single = Json.parseToJsonElement(
            """{"data":{"media":{"id":"s12467","episodes":[{"id":558881,"season":1,"episode":10}]}}}""",
        )
        assertEquals(NekoBtEpisode("s12467", "558881"), nekoBtEpisode(single, anilistId = 207191, episode = 10))
        val unmapped = Json.parseToJsonElement(nekoShow.replace("\"anilist_id\"", "\"other_id\""))
        assertNull(nekoBtEpisode(unmapped, anilistId = 176301, episode = 10))
    }

    @Test
    fun `nekoBT releases keep the requested episode and drop its tag suffix`() {
        val answer = Json.parseToJsonElement(
            """
            {"data":{"results":[
              {"title":null,"auto_title":"[Erai-raws] Show - 10 [1080p] {Tags:OTL;A=ja;}","infohash":"${"A".repeat(40)}",
               "magnet":null,"media_episode_ids":["558881"],"seeders":"76","leechers":"2","filesize":"919880765","uploaded_at":1797262718673},
              {"title":"[Group] Show (Batch)","infohash":"${"b".repeat(40)}","media_episode_ids":["558880","558881"],"seeders":"5"},
              {"title":"[Group] Show - 11","infohash":"${"c".repeat(40)}","media_episode_ids":["558882"],"seeders":"9"}
            ]}}
            """.trimIndent(),
        )
        val releases = parseNekoBt(answer, "558881")
        assertEquals(listOf("a".repeat(40), "b".repeat(40)), releases.map { it.infoHash })
        assertEquals("[Erai-raws] Show - 10 [1080p]", releases[0].title)
        assertEquals(76, releases[0].seeders)
        assertEquals(1797262718L, releases[0].publishedAtEpochSec)
        assertEquals(TorrentAccuracy.HIGH, releases[0].accuracy)
        assertEquals(TorrentAccuracy.MEDIUM, releases[1].accuracy)
    }

    @Test
    fun `TsukiHime releases have no seed count`() {
        val answer = Json.parseToJsonElement(
            """{"results":[{"name":"[ASW] Show - 10 [1080p HEVC]","btih":"${"D".repeat(40)}","totalsize":400000000,"source_date":1797000000},{"name":"broken","btih":"xyz"}]}""",
        )
        val releases = parseTsukiHime(answer)
        assertEquals(1, releases.size)
        assertEquals("d".repeat(40), releases[0].infoHash)
        assertNull(releases[0].seeders)
        assertTrue(releases[0].magnet.startsWith("magnet:?xt=urn:btih:" + "d".repeat(40)))
    }
}

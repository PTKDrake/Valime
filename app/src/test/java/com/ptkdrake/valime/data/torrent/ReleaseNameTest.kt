package com.ptkdrake.valime.data.torrent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNameTest {
    @Test
    fun readsAnOrdinaryFansubEpisode() {
        val name = ReleaseNames.parse("[SubsPlease] Kusuriya no Hitorigoto - 05 (1080p) [A1B2C3D4].mkv")
        assertEquals("SubsPlease", name.group)
        assertEquals(1080, name.resolution)
        assertEquals(5, name.singleEpisode)
        assertFalse(name.batch)
    }

    @Test
    fun readsAVersionedEpisodeAndItsCodec() {
        val name = ReleaseNames.parse("[sam] Kusuriya no Hitorigoto - 01v2 [BD 1080p FLAC] [58719017].mkv")
        assertEquals(1, name.singleEpisode)
        assertEquals(VideoCodec.UNKNOWN, name.codec)
    }

    @Test
    fun readsSeasonEpisodeNotation() {
        val name = ReleaseNames.parse("The Apothecary Diaries S02E07 1080p WEB H.264 -VARYG (Kusuriya no Hitorigoto 2nd Season, Multi-Subs)")
        assertEquals(2, name.season)
        assertEquals(7, name.singleEpisode)
        assertEquals(VideoCodec.AVC, name.codec)
    }

    @Test
    fun readsABatchRange() {
        val name = ReleaseNames.parse("[Judas] Frieren (Season 1) [1080p][HEVC x265 10bit][Dual-Audio][Multi-Subs] (Batch)")
        assertTrue(name.batch)
        assertEquals(VideoCodec.HEVC, name.codec)
        assertTrue(name.tenBit)
        assertTrue(name.dualAudio)

        val ranged = ReleaseNames.parse("[Anime Time] Frieren - 01-28 [1080p][HEVC]")
        assertEquals(1..28, ranged.episodes)
        assertTrue(ranged.batch)

        val bracketed = ReleaseNames.parse("[DB] Kaiju No. 8 (01-12) [Dual Audio 10bit 1080p][HEVC-x265]")
        assertEquals(1..12, bracketed.episodes)
    }

    @Test
    fun doesNotMistakeAYearOrResolutionForAnEpisode() {
        assertNull(ReleaseNames.parse("Cowboy Bebop 1998 [BD 1080p]").episodes)
        assertEquals(12, ReleaseNames.parse("[Erai-raws] Some Show 2024 - 12 [720p].mkv").singleEpisode)
        assertEquals(720, ReleaseNames.parse("[Erai-raws] Some Show 2024 - 12 [720p].mkv").resolution)
    }

    @Test
    fun readsDottedSceneNames() {
        val name = ReleaseNames.parse("Dandadan.S01E03.1080p.NF.WEB-DL.AAC2.0.H.264-VARYG.mkv")
        assertEquals(1, name.season)
        assertEquals(3, name.singleEpisode)
        assertEquals(1080, name.resolution)
    }

    @Test
    fun picksTheEpisodeOutOfASeasonPackAndSkipsExtras() {
        val files = listOf(
            TorrentFileEntry(0, "Show/Extras/[G] Show - NCOP1 [1080p].mkv", 200),
            TorrentFileEntry(1, "Show/[G] Show - 01 [1080p].mkv", 1_000),
            TorrentFileEntry(2, "Show/[G] Show - 02 [1080p].mkv", 1_000),
            TorrentFileEntry(3, "Show/[G] Show - 02 [1080p].ass", 10),
        )
        assertEquals(2, pickEpisodeFile(files, 2))
        assertNull(pickEpisodeFile(files, 9))
        assertEquals(1, pickEpisodeFile(files, 7, expectedName = "[G] Show - 01 [1080p].mkv"))
    }

    @Test
    fun aSingleVideoIsThatEpisodeWhateverItIsCalled() {
        val files = listOf(TorrentFileEntry(0, "movie.mkv", 5_000), TorrentFileEntry(1, "cover.jpg", 5))
        assertEquals(0, pickEpisodeFile(files, 1))
    }

    @Test
    fun `releases made for another audience are recognised`() {
        assertEquals("fra", ReleaseNames.parse("Firefly Wedding S01E01 MULTi AD 1080p CR WEB-DL AAC2.0 x264-Tsundere-Raws.mkv").subtitleLanguage)
        assertEquals("fra", ReleaseNames.parse("[Tsundere-Raws] Firefly Wedding - 01 VOSTFR [1080p].mkv").subtitleLanguage)
        assertEquals(RAW_RELEASE, ReleaseNames.parse("[Ohys-Raws] Firefly Wedding - 01 (BS11 1280x720 x264 AAC).mp4").subtitleLanguage)
        assertEquals("zho", ReleaseNames.parse("[ANi] Firefly Wedding - 01 [1080P][Baha][WEB-DL][AAC AVC][CHT].mp4").subtitleLanguage)
        assertEquals(null, ReleaseNames.parse("[Erai-raws] Firefly Wedding - 01 [1080p CR WEB-DL AVC AAC][MultiSub]").subtitleLanguage)
        assertEquals(null, ReleaseNames.parse("[SubsPlease] Firefly Wedding - 01 (1080p) [ABCD1234].mkv").subtitleLanguage)
        assertEquals(null, ReleaseNames.parse("[VARYG] Firefly Wedding S01E01 1080p CR WEB-DL MULTi AAC2.0 H 264").subtitleLanguage)
    }
}

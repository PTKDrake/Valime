package com.ptkdrake.valime.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbLocalizedDetailsTest {
    private fun video(lang: String, key: String, type: String = "Trailer", official: Boolean = true, at: String = "2023-01-01") =
        TmdbVideo(iso_639_1 = lang, key = key, site = "YouTube", type = type, official = official, published_at = at)

    @Test
    fun `the earliest official trailer in the language wins`() {
        val videos = listOf(
            video("vi", "season2", at = "2025-05-01"),
            video("vi", "teaser", type = "Teaser", at = "2022-01-01"),
            video("vi", "first", at = "2023-08-01"),
            video("en", "english", at = "2020-01-01"),
            video("vi", "fan", official = false, at = "2021-01-01"),
        )
        assertEquals("first", pickLocalizedTrailer(videos, "vi"))
        assertNull(pickLocalizedTrailer(videos, "es"))
    }

    @Test
    fun `clips and other sites are not trailers`() {
        val videos = listOf(
            video("vi", "clip", type = "Clip"),
            TmdbVideo(iso_639_1 = "vi", key = "vimeo", site = "Vimeo", type = "Trailer"),
        )
        assertNull(pickLocalizedTrailer(videos, "vi"))
    }

    @Test
    fun `the home region's synopsis comes first and empty ones are skipped`() {
        val translations = listOf(
            TmdbTranslation("es", "MX", TmdbTranslationData(overview = "mexicano")),
            TmdbTranslation("es", "ES", TmdbTranslationData(overview = "  ")),
            TmdbTranslation("vi", "VN", TmdbTranslationData(overview = "tiếng Việt")),
        )
        assertEquals("mexicano", pickTranslatedOverview(translations, "es"))
        assertEquals("tiếng Việt", pickTranslatedOverview(translations, "vi"))
        assertNull(pickTranslatedOverview(translations, "fr"))
    }

    @Test
    fun `a missing season is the show itself only when that show began the entry's year`() {
        val split = TmdbTranslationsAndVideos(first_air_date = "2026-10-02", number_of_seasons = 1)
        org.junit.Assert.assertTrue(splitSeasonShow(split, 2, 2026))
        org.junit.Assert.assertFalse(splitSeasonShow(split, 2, 2027))
        val notListedYet = TmdbTranslationsAndVideos(first_air_date = "2023-09-29", number_of_seasons = 1)
        org.junit.Assert.assertFalse(splitSeasonShow(notListedYet, 2, 2026))
    }
}

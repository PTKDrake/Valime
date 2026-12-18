package com.ptkdrake.valime.data.settings

import com.ptkdrake.valime.data.model.MediaTitle
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayTitlesTest {
    private val frieren = MediaTitle(
        romaji = "Sousou no Frieren",
        english = "Frieren: Beyond Journey’s End",
        native = "葬送のフリーレン",
    )
    private val tmdb = mapOf("en" to "Frieren: Beyond Journey’s End", "vi" to "Frieren: Pháp Sư Tiễn Táng")

    @Test
    fun `the main title follows the app language when a translation exists`() {
        val titles = displayTitles(frieren, isSequel = false, tmdb, "vi", emptySet())
        assertEquals("Frieren: Pháp Sư Tiễn Táng", titles.main)
        assertEquals(emptyList<String>(), titles.extras)
    }

    @Test
    fun `no translation falls back to AniList's title`() {
        assertEquals(frieren.preferred, displayTitles(frieren, false, emptyMap(), "vi", emptySet()).main)
        assertEquals(frieren.preferred, displayTitles(frieren, false, tmdb, "es", emptySet()).main)
    }

    @Test
    fun `extras come in a fixed order and skip what is already shown`() {
        val titles = displayTitles(
            frieren, false, tmdb, "vi",
            setOf(ExtraTitleLanguage.JAPANESE, ExtraTitleLanguage.ENGLISH, ExtraTitleLanguage.VIETNAMESE, ExtraTitleLanguage.KOREAN),
        )
        assertEquals(listOf("Frieren: Beyond Journey’s End", "葬送のフリーレン"), titles.extras)
    }

    @Test
    fun `a sequel keeps its season tail on the translation`() {
        val season2 = MediaTitle(english = "JUJUTSU KAISEN Season 2", romaji = "Jujutsu Kaisen 2nd Season")
        val map = mapOf("en" to "JUJUTSU KAISEN", "vi" to "Chú Thuật Hồi Chiến")
        assertEquals("Chú Thuật Hồi Chiến Season 2", displayTitles(season2, true, map, "vi", emptySet()).main)
    }

    @Test
    fun `a sequel whose title does not line up with the series keeps AniList's`() {
        val movie = MediaTitle(english = "Demon Slayer: Mugen Train")
        val map = mapOf("en" to "Demon Slayer: Kimetsu no Yaiba", "vi" to "Thanh Gươm Diệt Quỷ")
        assertEquals("Demon Slayer: Mugen Train", displayTitles(movie, true, map, "vi", emptySet()).main)
    }

    @Test
    fun `a list entry without relations is told a sequel by its season marker`() {
        val noEnglish = MediaTitle(romaji = "Hyouheki 2nd Season")
        assertEquals(true, noEnglish.hasSeasonMarker())
        val map = mapOf("en" to "The Ramparts of Ice", "vi" to "Bức Tường Băng")
        assertEquals("Hyouheki 2nd Season", displayTitles(noEnglish, true, map, "vi", emptySet()).main)
        assertEquals(false, MediaTitle(romaji = "Sousou no Frieren", english = "Frieren").hasSeasonMarker())
    }

    @Test
    fun `a first season with a subtitle keeps it on the translation`() {
        val title = MediaTitle(english = "JUJUTSU KAISEN: Hidden Inventory")
        val map = mapOf("en" to "JUJUTSU KAISEN", "vi" to "Chú Thuật Hồi Chiến")
        assertEquals("Chú Thuật Hồi Chiến: Hidden Inventory", displayTitles(title, false, map, "vi", emptySet()).main)
    }

    @Test
    fun `curly and straight apostrophes are the same title`() {
        val season2 = MediaTitle(english = "Frieren: Beyond Journey’s End Season 2")
        val map = mapOf("en" to "Frieren: Beyond Journey's End", "vi" to "Frieren: Pháp Sư Tiễn Táng")
        assertEquals("Frieren: Pháp Sư Tiễn Táng Season 2", displayTitles(season2, true, map, "vi", emptySet()).main)
    }

    @Test
    fun `the stored set round-trips`() {
        val set = setOf(ExtraTitleLanguage.JAPANESE, ExtraTitleLanguage.ENGLISH)
        assertEquals("en,ja", ExtraTitleLanguage.encode(set))
        assertEquals(set, ExtraTitleLanguage.decode("ja, en,bogus"))
    }
}

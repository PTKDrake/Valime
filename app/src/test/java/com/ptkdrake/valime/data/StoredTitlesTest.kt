package com.ptkdrake.valime.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StoredTitlesTest {
    private val overgeared = mapOf("en" to "Overgeared", "vi" to "Thợ Rèn Huyền Thoại", "es" to "Overgeared")

    @Test
    fun `a saved row shows the interface-language title the detail page leads with`() {
        assertEquals("Thợ Rèn Huyền Thoại", localizedStoredTitle("Overgeared", overgeared, "vi"))
    }

    @Test
    fun `English, no translation or no known names keep the saved name`() {
        assertEquals("Overgeared", localizedStoredTitle("Overgeared", overgeared, "en"))
        assertEquals("Overgeared", localizedStoredTitle("Overgeared", null, "vi"))
        assertEquals("Overgeared", localizedStoredTitle("Overgeared", emptyMap(), "vi"))
        assertEquals("Frieren", localizedStoredTitle("Frieren", mapOf("en" to "Frieren"), "vi"))
    }

    @Test
    fun `a saved romaji name of a first entry still takes the translation`() {
        val titles = mapOf("en" to "Frieren: Beyond Journey's End", "vi" to "Frieren: Pháp Sư Tiễn Táng")
        assertEquals("Frieren: Pháp Sư Tiễn Táng", localizedStoredTitle("Sousou no Frieren", titles, "vi"))
    }

    @Test
    fun `a sequel keeps its season tail, and one that does not line up keeps its own name`() {
        val jjk = mapOf("en" to "JUJUTSU KAISEN", "vi" to "Chú Thuật Hồi Chiến")
        assertEquals("Chú Thuật Hồi Chiến Season 2", localizedStoredTitle("JUJUTSU KAISEN Season 2", jjk, "vi"))
        assertEquals("Chú Thuật Hồi Chiến 2nd Season", localizedStoredTitle("Jujutsu Kaisen 2nd Season", jjk, "vi"))
        assertEquals("Sorcery Fight 2nd Season", localizedStoredTitle("Sorcery Fight 2nd Season", jjk, "vi"))
    }
}

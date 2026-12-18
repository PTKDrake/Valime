package com.ptkdrake.valime.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbTranslatedTitleTest {
    private fun tr(lang: String, region: String, name: String?, title: String? = null) =
        TmdbTranslation(lang, region, TmdbTranslationData(name = name, title = title))

    @Test
    fun `the home region wins and empty titles are skipped`() {
        val list = listOf(
            tr("en", "US", "Frieren: Beyond Journey's End"),
            tr("vi", "XX", ""),
            tr("vi", "US", "Frieren: Hành Trình Sau Cuộc Phiêu Lưu"),
            tr("vi", "VN", "Frieren: Pháp Sư Tiễn Táng"),
        )
        assertEquals("Frieren: Pháp Sư Tiễn Táng", pickTranslatedTitle(list, "vi"))
    }

    @Test
    fun `films carry their name as title`() {
        assertEquals("Tu Nombre", pickTranslatedTitle(listOf(tr("es", "MX", null, "Tu Nombre")), "es"))
    }

    @Test
    fun `no translation in the language is no title`() {
        assertNull(pickTranslatedTitle(listOf(tr("en", "US", "Name"), tr("vi", "VN", " ")), "vi"))
    }
}

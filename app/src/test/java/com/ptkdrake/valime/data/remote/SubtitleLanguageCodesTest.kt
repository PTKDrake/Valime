package com.ptkdrake.valime.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleLanguageCodesTest {
    @Test
    fun `codes in every form providers write them come back as two letters`() {
        assertEquals("vi", SubtitleLanguageCodes.fromCode("vie"))
        assertEquals("vi", SubtitleLanguageCodes.fromCode("VI"))
        assertEquals("fr", SubtitleLanguageCodes.fromCode("fre"))
        assertEquals("de", SubtitleLanguageCodes.fromCode("ger"))
        assertEquals("zh", SubtitleLanguageCodes.fromCode("chi"))
        assertEquals("pt", SubtitleLanguageCodes.fromCode("pt-BR"))
        assertEquals("he", SubtitleLanguageCodes.fromCode("heb"))
        assertNull(SubtitleLanguageCodes.fromCode("und"))
        assertNull(SubtitleLanguageCodes.fromCode(""))
    }

    @Test
    fun `labels in English, in the language itself, or qualified are all recognised`() {
        assertEquals("vi", SubtitleLanguageCodes.fromLabel("Vietnamese"))
        assertEquals("vi", SubtitleLanguageCodes.fromLabel("Tiếng Việt"))
        assertEquals("es", SubtitleLanguageCodes.fromLabel("Español (Latinoamérica)"))
        assertEquals("pt", SubtitleLanguageCodes.fromLabel("Portuguese (Portuguese - Brazilian [Full])"))
        assertEquals("en", SubtitleLanguageCodes.fromLabel("English [CC]"))
        assertEquals("id", SubtitleLanguageCodes.fromLabel("Bahasa Indonesia"))
        assertEquals("th", SubtitleLanguageCodes.fromLabel("Thai"))
        assertEquals("ms", SubtitleLanguageCodes.fromLabel("Malay"))
        assertEquals("tl", SubtitleLanguageCodes.fromLabel("Filipino"))
    }

    @Test
    fun `labels that name no language stay undetermined`() {
        assertNull(SubtitleLanguageCodes.fromLabel("Full Subtitles [9volt]"))
        assertNull(SubtitleLanguageCodes.fromLabel("Signs & Songs"))
        assertEquals("und", SubtitleLanguageCodes.resolve("Subtitle 2"))
    }

    @Test
    fun `a declared code wins over the label`() {
        assertEquals("ja", SubtitleLanguageCodes.resolve(label = "Subtitle", code = "jpn"))
        assertEquals("vi", SubtitleLanguageCodes.resolve(label = "Vietnamese", code = null))
    }

    @Test
    fun `every numbered caption on an embed is read, not just the first`() {
        val embed = "https://embed.test/e/1?caption_1=https%3A%2F%2Fcdn.test%2Fen.vtt&sub_1=English" +
            "&caption_2=https%3A%2F%2Fcdn.test%2Fvi.vtt&c2_label=Vietnamese" +
            "&caption_3=https%3A%2F%2Fcdn.test%2Fth.vtt&c3_label=Thai"
        val subtitles = AnimeKaiParser.embedSubtitles(embed)
        assertEquals(listOf("en", "vi", "th"), subtitles.map { it.language })
    }
}

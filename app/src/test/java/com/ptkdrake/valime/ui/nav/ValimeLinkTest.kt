package com.ptkdrake.valime.ui.nav

import com.ptkdrake.valime.parity.ParityCorpus
import com.ptkdrake.valime.parity.ParityCorpus.cases
import com.ptkdrake.valime.parity.ParityCorpus.double
import com.ptkdrake.valime.parity.ParityCorpus.string
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The `valime://` cases both apps must answer alike: the parity corpus's `links.json`. */
class ValimeLinkTest {

    private val corpus = ParityCorpus.load("links.json")

    @Test
    fun `reads every form the desktop reads`() {
        for (case in corpus.cases("read")) {
            val text = case.string("link")
            assertEquals(text, ValimeLink.Reading.Read(linkOf(case)), ValimeLink.read(text))
        }
    }

    @Test
    fun `refuses what the desktop refuses`() {
        val cases = corpus["refuse"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }
        assertTrue("the corpus's \"refuse\" section is empty", cases.isNotEmpty())
        for (text in cases) {
            assertTrue(text, ValimeLink.read(text) is ValimeLink.Reading.Refused)
        }
    }

    @Test
    fun `writes the canonical form and reads it back`() {
        for (case in corpus.cases("write")) {
            val link = linkOf(case)
            assertEquals(case.string("link"), link.toUrl())
            // A written `t` is floored, so a fractional start reads back as a different link.
            if (!(link is ValimeLink.Watch && link.startSeconds != null)) {
                assertEquals(link, ValimeLink.parse(link.toUrl()))
            }
        }
    }

    @Test
    fun `query values decode the way a form does`() {
        assertEquals(
            ValimeLink.Search("100% & more"),
            ValimeLink.parse("valime://search?q=100%+%26+more"),
        )
        assertEquals(ValimeLink.Search("ü"), ValimeLink.parse("valime://search?q=%C3%BC"))
        assertEquals(ValimeLink.Search("x"), ValimeLink.parse("valime://search?from=a&q=x&q=y#frag"))
    }

    @Test
    fun `numbers follow the desktop's grammar, not Kotlin's`() {
        // Kotlin's own parsers would take each of these.
        for (text in listOf("valime://watch/1/1d", "valime://watch/1/0x10", "valime://anime/١٢", "valime://watch/1/NaN")) {
            assertTrue(text, ValimeLink.read(text) is ValimeLink.Reading.Refused)
        }
        assertEquals(ValimeLink.Watch(1, 5.0), ValimeLink.parse("valime://watch/1/5."))
        assertEquals(ValimeLink.Watch(1, 0.0), ValimeLink.parse("valime://watch/1/-0"))
        assertEquals(ValimeLink.Anime(4), ValimeLink.parse("valime://anime/+4"))
        // The one deliberate difference: routes here carry an Int id, the desktop's an i64. No
        // AniList id is anywhere near the boundary.
        assertEquals(null, ValimeLink.parse("valime://anime/4294967296"))
    }

    @Test
    fun `an episode label is the number as both apps write it`() {
        assertEquals("6.5", ValimeLink.Watch(1, 6.5).episodeLabel)
        assertEquals("3", ValimeLink.Watch(1, 3.0).episodeLabel)
        assertEquals("valime://watch/1/12.25?t=9", ValimeLink.Watch(1, 12.25, 9.99).toUrl())
    }

    private fun linkOf(case: kotlinx.serialization.json.JsonObject): ValimeLink {
        val id = case["id"]?.jsonPrimitive?.int ?: 0
        return when (val page = case.string("page")) {
            "anime" -> ValimeLink.Anime(id)
            "watch" -> ValimeLink.Watch(
                id = id,
                episode = case.double("episode"),
                startSeconds = if ("start" in case) case.double("start") else null,
            )
            "search" -> ValimeLink.Search(case.string("query"))
            else -> error("unknown page $page")
        }
    }
}

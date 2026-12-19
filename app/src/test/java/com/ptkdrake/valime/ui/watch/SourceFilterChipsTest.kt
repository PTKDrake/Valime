package com.ptkdrake.valime.ui.watch

import com.ptkdrake.valime.data.model.Category
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceFilterChipsTest {
    private fun option(label: String, torrent: Boolean = false, category: Category? = Category.SUB, detail: String? = null) =
        PlayerSourceOption(label, label, detail, selected = false, enabled = true, onSelect = {}, torrent = torrent, category = category)

    private val all = listOf(
        option("Bee"),
        option("Bee", category = Category.DUB, detail = "Dub"),
        option("Torrent", torrent = true),
        option("VARYG · 1080p", torrent = true, category = null, detail = "49 seeds"),
    )

    private fun pick(kind: SourceKindFilter, audio: Category?, query: String) =
        all.filter { it.matches(kind, audio, query) }.map { it.label + ":" + it.category }

    @Test
    fun `kind separates streams from torrents`() {
        assertEquals(2, all.count { it.matches(SourceKindFilter.STREAM, null, "") })
        assertEquals(2, all.count { it.matches(SourceKindFilter.TORRENT, null, "") })
    }

    @Test
    fun `audio keeps entries that carry both`() {
        assertEquals(listOf("Bee:DUB", "VARYG · 1080p:null"), pick(SourceKindFilter.ALL, Category.DUB, ""))
    }

    @Test
    fun `name search reads the label and the detail line`() {
        assertEquals(listOf("VARYG · 1080p:null"), pick(SourceKindFilter.ALL, null, "varyg"))
        assertEquals(listOf("VARYG · 1080p:null"), pick(SourceKindFilter.ALL, null, "seeds"))
        assertEquals(4, pick(SourceKindFilter.ALL, null, "  ").size)
    }

    private fun track(provider: String, category: Category, selected: Boolean = false, languages: Set<String> = setOf("English")) =
        PlayerSourceOption("$provider:$category", provider, null, selected, true, {}, category = category, group = provider, languages = languages)

    @Test
    fun `a server is one row however many audio tracks it has`() {
        val groups = groupSourceOptions(
            listOf(track("Bee", Category.SUB), track("Bee", Category.DUB), track("Zoro", Category.SUB, selected = true)),
            SourceKindFilter.ALL, null, null, "",
        )
        assertEquals(listOf("Zoro", "Bee"), groups.map { it.key })
        assertEquals(2, groups[1].variants.size)
    }

    @Test
    fun `a dub filter keeps the server whole but drops servers without a dub`() {
        val groups = groupSourceOptions(
            listOf(track("Bee", Category.SUB), track("Bee", Category.DUB), track("Zoro", Category.SUB)),
            SourceKindFilter.ALL, Category.DUB, null, "",
        )
        assertEquals(listOf("Bee"), groups.map { it.key })
        assertEquals(2, groups.single().variants.size)
    }

    private val torrentServer =
        PlayerSourceOption("torrent:sub", "Torrent", null, false, true, {}, torrent = true, category = Category.SUB, group = "torrent")

    private fun release(id: String, selected: Boolean = false) =
        PlayerSourceOption(id, "VARYG · 1080p", "49 seeds", selected, true, {}, torrent = true, category = null, release = true)

    @Test
    fun `releases are rows of their own in place of the torrent server`() {
        val groups = groupSourceOptions(
            listOf(track("Bee", Category.SUB), torrentServer, release("r1"), release("r2")),
            SourceKindFilter.ALL, null, null, "",
        )
        assertEquals(listOf("Bee", "r1", "r2"), groups.map { it.key })
    }

    @Test
    fun `the torrent server stands in until its releases are known`() {
        val groups = groupSourceOptions(listOf(track("Bee", Category.SUB), torrentServer), SourceKindFilter.ALL, null, null, "")
        assertEquals(listOf("Bee", "torrent"), groups.map { it.key })
    }

    @Test
    fun `the playing release leads and a name search finds releases`() {
        val options = listOf(track("Bee", Category.SUB), torrentServer, release("r1"), release("r2", selected = true))
        assertEquals("r2", groupSourceOptions(options, SourceKindFilter.ALL, null, null, "").first().key)
        assertEquals(listOf("r2", "r1"), groupSourceOptions(options, SourceKindFilter.ALL, null, null, "varyg").map { it.key })
    }

    @Test
    fun `language narrows by what each track carries`() {
        val groups = groupSourceOptions(
            listOf(track("Bee", Category.SUB), track("AnimeAV1", Category.SUB, languages = setOf("Spanish"))),
            SourceKindFilter.ALL, null, "Spanish", "",
        )
        assertEquals(listOf("AnimeAV1"), groups.map { it.key })
    }
}

package com.ptkdrake.valime.ui.watch

import com.ptkdrake.valime.data.model.SubtitleItem

/**
 * Subtitles the viewer imported or downloaded, kept per episode for as long as the app runs.
 *
 * The player is torn down whenever a phone goes back to the episode page, and when the system
 * recreates the activity; without this a file attached a minute earlier was gone on return.
 */
internal object AttachedSubtitleMemory {
    data class Entry(val subtitles: List<SubtitleItem>, val selectedUrl: String?)

    private const val MAX_EPISODES = 24
    private val entries = LinkedHashMap<String, Entry>(MAX_EPISODES, 0.75f, true)

    fun key(animeId: Int, episode: String): String = "$animeId/$episode"

    @Synchronized
    fun get(key: String): Entry? = entries[key]

    @Synchronized
    fun put(key: String, entry: Entry) {
        if (entry.subtitles.isEmpty()) {
            entries.remove(key)
            return
        }
        entries[key] = entry
        while (entries.size > MAX_EPISODES) entries.remove(entries.keys.first())
    }
}

package com.ptkdrake.valime.data

import com.ptkdrake.valime.data.model.Media
import com.ptkdrake.valime.data.model.MediaTitle
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.data.settings.displayTitles
import com.ptkdrake.valime.data.settings.hasSeasonMarker
import com.ptkdrake.valime.data.settings.isSequelEntry
import java.util.Locale

/**
 * A show's name as the detail page leads with it, for places that only kept the name they were
 * saved with — Continue Watching, history, My List, the player. Those rows store AniList's
 * English-first title once, so they kept showing "Overgeared" beside a detail page that reads
 * "Thợ Rèn Huyền Thoại". Resolved at display time from the AniList id, so rows saved before the
 * translation was known (or in another interface language) pick it up too.
 *
 * Uses the same [displayTitles] rule as the detail page and the same [TitleTranslationStore]
 * (bundled names plus every lookup the detail page made); it never goes to the network itself.
 */
object StoredTitles {
    /** The interface language a title is drawn in: the menu language picked in Settings, else the device's. */
    fun language(): String = SettingsStore.menuLanguage.value.localeTag ?: Locale.getDefault().language

    /** [stored] — the name a row was saved with — in [language] where the show has a translation. */
    fun main(anilistId: Int, stored: String, language: String = language()): String =
        localizedStoredTitle(stored, TitleTranslationStore.peek(anilistId), language)

    /** [media]'s main title in [language], exactly as the detail page's header picks it. */
    fun main(media: Media, language: String = language()): String {
        val translations = TitleTranslationStore.peek(media.id)
        if (translations.isNullOrEmpty() || language.equals("en", ignoreCase = true)) return media.title.preferred
        return displayTitles(media.title, media.isSequelEntry, translations, language, emptySet()).main
    }
}

/**
 * [stored] in [language] from a show's [translations]. The row kept only one name, so it stands in
 * for AniList's English title: a sequel's tail (" Season 2") is kept on the translation when the
 * name lines up with the series', and a name that marks a later season but does not line up is
 * left as it is rather than given the whole series' name — the detail page's rule for sequels.
 */
fun localizedStoredTitle(stored: String, translations: Map<String, String>?, language: String): String {
    if (stored.isBlank() || translations.isNullOrEmpty() || language.equals("en", ignoreCase = true)) return stored
    val title = MediaTitle(english = stored)
    return displayTitles(title, title.hasSeasonMarker(), translations, language, emptySet()).main
}

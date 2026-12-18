package com.ptkdrake.valime.data.settings

import com.ptkdrake.valime.data.remote.seriesSearchQuery
import com.ptkdrake.valime.data.model.Media
import com.ptkdrake.valime.data.model.MediaTitle

/**
 * A language whose name for a show can be listed under its title on the detail page. Romaji,
 * English and Japanese come from AniList itself; the rest are TMDB's community translations.
 */
enum class ExtraTitleLanguage(val storedValue: String) {
    ROMAJI("romaji"),
    ENGLISH("en"),
    JAPANESE("ja"),
    VIETNAMESE("vi"),
    SPANISH("es"),
    CHINESE("zh"),
    KOREAN("ko"),
    FRENCH("fr"),
    GERMAN("de"),
    PORTUGUESE("pt"),
    ITALIAN("it"),
    RUSSIAN("ru"),
    THAI("th"),
    INDONESIAN("id"),
    ;

    /** Whether showing it can need TMDB's translations, rather than only AniList's own titles. */
    val needsTranslations: Boolean get() = this != ROMAJI

    companion object {
        fun decode(stored: String?): Set<ExtraTitleLanguage> =
            stored.orEmpty().split(',').mapNotNull { part -> entries.firstOrNull { it.storedValue == part.trim() } }.toSet()

        fun encode(value: Set<ExtraTitleLanguage>): String =
            entries.filter { it in value }.joinToString(",") { it.storedValue }
    }
}

/** The title a page leads with, and the other names listed under it, in order, none repeated. */
data class DisplayTitles(val main: String, val extras: List<String>)

/**
 * Picks the names a page shows for a show: the main one in [appLanguage] where a translation exists
 * (AniList's English-first title otherwise), and one line per [extras] language that has a name not
 * already shown.
 *
 * TMDB translates whole series, so a sequel season matched to its series would otherwise lose what
 * sets it apart. For a sequel, a translation is used only when AniList's English title is the
 * series' English name plus a tail — " Season 2", ": Shibuya Incident" — which is then kept on the
 * translation (for any entry, not only sequels); when a sequel's do not line up the translation is
 * not used at all.
 */
fun displayTitles(
    title: MediaTitle,
    isSequel: Boolean,
    translations: Map<String, String>,
    appLanguage: String,
    extras: Set<ExtraTitleLanguage>,
): DisplayTitles {
    fun translated(code: String): String? {
        val name = translations[code]?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val english = title.english?.trim()
        val seriesEnglish = translations["en"]?.trim()?.takeIf(String::isNotEmpty)
        if (english != null && seriesEnglish != null) {
            // AniList writes "Journey’s", TMDB "Journey's": compared with the typography evened out.
            val plainEnglish = english.plainPunctuation()
            val plainSeries = seriesEnglish.plainPunctuation()
            if (plainEnglish.equals(plainSeries, ignoreCase = true)) return name
            val tail = english.substring(minOf(seriesEnglish.length, english.length))
            val boundary = tail.firstOrNull()
            if (plainEnglish.startsWith(plainSeries, ignoreCase = true) && boundary != null &&
                (boundary.isWhitespace() || boundary in ":-–—")
            ) {
                return name + tail
            }
        }
        return name.takeUnless { isSequel }
    }

    val language = appLanguage.lowercase()
    val main = (if (language == "en") null else translated(language)) ?: title.preferred
    val shown = mutableListOf(main)
    val lines = ExtraTitleLanguage.entries.filter { it in extras }.mapNotNull { extra ->
        when (extra) {
            ExtraTitleLanguage.ROMAJI -> title.romaji
            ExtraTitleLanguage.ENGLISH -> title.english ?: translated("en")
            ExtraTitleLanguage.JAPANESE -> title.native ?: translated("ja")
            else -> translated(extra.storedValue)
        }?.trim()?.takeIf { name -> name.isNotEmpty() && shown.none { it.equals(name, ignoreCase = true) } }
            ?.also(shown::add)
    }
    return DisplayTitles(main, lines)
}

/** Curly quotes and long dashes as their plain forms, one character for one, so lengths still line up. */
private fun String.plainPunctuation(): String = map { char ->
    when (char) {
        '’', '‘', '`', '´' -> '\''
        '“', '”' -> '"'
        '–', '—' -> '-'
        else -> char
    }
}.joinToString("")

/** A follow-on to another AniList entry — the case TMDB's series-wide names do not fit as they are. */
val Media.isSequelEntry: Boolean
    get() = relations.edges.any { it.relationType == "PREQUEL" || it.relationType == "PARENT" } ||
        title.hasSeasonMarker()

/**
 * Whether a title names a later season itself ("2nd Season", "Part 2", "II") — how a sequel is told
 * apart where the entry came without its relations, as list and search results do.
 */
fun MediaTitle.hasSeasonMarker(): Boolean = listOfNotNull(romaji, english).any { raw ->
    val plain = raw.replace(Regex("""\s+"""), " ").trim()
    seriesSearchQuery(plain) != plain
}

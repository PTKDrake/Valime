package com.ptkdrake.valime.ui.settings

import android.content.res.Resources
import androidx.core.os.ConfigurationCompat
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.remote.SubtitleLanguageCodes
import com.ptkdrake.valime.data.settings.PreferredSubtitleLanguage
import com.ptkdrake.valime.data.settings.SubtitleSearchLanguage
import java.text.Collator
import java.util.Locale

/**
 * Language names as the interface's own language writes them — "Tiếng Nhật" in Vietnamese,
 * "Japonés" in Spanish — straight from the platform's locale data, so the subtitle pickers need
 * no translation of their own for the dozens of languages they list.
 */
internal fun languageName(code: String, res: Resources): String {
    val two = SubtitleLanguageCodes.fromCode(code) ?: return code.uppercase()
    val inLocale = ConfigurationCompat.getLocales(res.configuration)[0] ?: Locale.getDefault()
    // Android names Filipino only under its ICU code, fil; tl comes back as the bare code.
    val display = Locale.forLanguageTag(if (two == "tl") "fil" else two)
    return display.getDisplayLanguage(inLocale)
        .takeIf { it.isNotBlank() && !it.equals(two, ignoreCase = true) }
        ?.replaceFirstChar { it.titlecase(inLocale) }
        ?: code.uppercase()
}

internal fun PreferredSubtitleLanguage.displayLabel(res: Resources): String =
    if (this == PreferredSubtitleLanguage.AUTOMATIC) {
        res.getString(R.string.subtitle_language_automatic)
    } else {
        languageName(storedValue, res)
    }

internal fun SubtitleSearchLanguage.displayLabel(res: Resources): String =
    if (this == SubtitleSearchLanguage.FOLLOW_DEVICE) {
        res.getString(R.string.subtitle_language_follow_device)
    } else {
        languageName(storedValue, res)
    }

/** A stored search value, including several codes typed in the player's own field. */
internal fun describeSubtitleSearchLanguages(value: String, res: Resources): String =
    SubtitleSearchLanguage.fromStored(value)?.displayLabel(res)
        ?: value.split(',').filter(String::isNotBlank).joinToString(", ") { languageName(it.trim(), res) }

/** [entries] with [keepFirst] on top and the rest in the interface language's alphabetical order. */
internal fun <T> sortedLanguageOptions(entries: List<T>, keepFirst: T, res: Resources, label: (T) -> String): List<T> {
    val inLocale = ConfigurationCompat.getLocales(res.configuration)[0] ?: Locale.getDefault()
    val collator = Collator.getInstance(inLocale)
    return listOf(keepFirst) + entries.filter { it != keepFirst }.sortedWith(compareBy(collator) { label(it) })
}

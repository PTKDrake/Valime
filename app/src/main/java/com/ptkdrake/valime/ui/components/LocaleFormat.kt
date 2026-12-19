package com.ptkdrake.valime.ui.components

import android.content.res.Resources
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import com.ptkdrake.valime.data.model.FuzzyDate
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Numbers, dates and scores in the language the app is drawn in.
 *
 * The app's own language (Settings › App › Language) reaches Compose only through [LocalResources]
 * (see ProvideAppLanguage), not through [Locale.getDefault], so every formatter here takes the
 * locale from those resources. Hard-coded US patterns read "9/27/2026" and "92,964" on a page that
 * is otherwise in Vietnamese.
 */
@Suppress("DEPRECATION")
fun Resources.appLocale(): Locale =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) configuration.locales[0] else configuration.locale
        ?: Locale.getDefault()

/** The locale of the app's current language, for formatting inside a composable. */
@Composable
@ReadOnlyComposable
fun appLocale(): Locale = LocalResources.current.appLocale()

/** A whole number with the locale's grouping: 92,964 / 92.964. */
fun formatCount(value: Int, locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(value)

/**
 * A head count shortened the way the locale writes it: 93K in English, 93 N in Vietnamese,
 * 93 mil in Spanish. ICU knows those abbreviations from Android 7 on; before that the English
 * suffixes are kept with the locale's own decimal mark.
 */
fun formatCompactCount(value: Int, locale: Locale): String {
    if (value < 1_000) return formatCount(value, locale)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        runCatching {
            val format = android.icu.text.CompactDecimalFormat.getInstance(
                locale,
                android.icu.text.CompactDecimalFormat.CompactStyle.SHORT,
            )
            format.maximumFractionDigits = 1
            return format.format(value.toLong())
        }
    }
    val decimals = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 1
    }
    return when {
        value >= 1_000_000 -> decimals.format(value / 1_000_000.0) + "M"
        else -> decimals.format(value / 1_000.0) + "K"
    }
}

/**
 * AniList's 0-100 community score as the one visible form the app uses everywhere: the number as a
 * percentage in the locale's style (84%, 84 %), drawn beside a star icon by the caller. The spoken
 * form is R.string.shell_rated_percent.
 */
fun formatScorePercent(score: Int, locale: Locale): String =
    NumberFormat.getPercentInstance(locale).format(score / 100.0)

/** [formatScorePercent] in the language [res] is configured for. */
fun formatScorePercent(score: Int, res: Resources): String = formatScorePercent(score, res.appLocale())

/** A full date in the locale's medium style: "27 thg 9, 2026", "Sep 27, 2026", "27 sept 2026". */
fun formatLocalDate(date: LocalDate, locale: Locale, style: FormatStyle = FormatStyle.MEDIUM): String =
    date.format(DateTimeFormatter.ofLocalizedDate(style).withLocale(locale))

/** A clock time in the locale's short style: "1:30 AM", "01:30". */
fun formatLocalTime(time: LocalDateTime, locale: Locale): String =
    time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))

/**
 * A short weekday and day of month ("Sat, Oct 3", "T7, 3 thg 10") from the locale's own skeleton
 * where the platform has one.
 */
fun formatWeekdayAndDay(date: LocalDate, locale: Locale): String {
    val pattern = runCatching { android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEMMMd") }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "EEE, MMM d"
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/**
 * AniList's partial dates: a full date in the medium style, a month and year as the locale writes
 * them, or the year alone.
 */
fun FuzzyDate?.formatLocalized(locale: Locale): String? {
    this ?: return null
    val y = year ?: return null
    val m = month?.takeIf { it in 1..12 }
    val d = day
    if (m != null && d != null) {
        runCatching { return formatLocalDate(LocalDate.of(y, m, d), locale) }
    }
    if (m != null) {
        val pattern = runCatching { android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMM") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "MMM yyyy"
        return YearMonth.of(y, m).format(DateTimeFormatter.ofPattern(pattern, locale))
    }
    return y.toString()
}

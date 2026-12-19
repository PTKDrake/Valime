package com.ptkdrake.valime.ui.components

import com.ptkdrake.valime.data.model.FuzzyDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LocaleFormatTest {
    private val vi = Locale.forLanguageTag("vi")

    @Test
    fun countsUseTheLocaleGrouping() {
        assertEquals("92,964", formatCount(92_964, Locale.US))
        assertEquals("92.964", formatCount(92_964, vi))
        assertEquals("2.394", formatCount(2_394, vi))
    }

    @Test
    fun compactCountsKeepSmallNumbersWhole() {
        assertEquals("950", formatCompactCount(950, Locale.US))
        assertEquals("93K", formatCompactCount(92_964, Locale.US))
        assertEquals("1.2M", formatCompactCount(1_234_567, Locale.US))
        assertEquals("1,2M", formatCompactCount(1_234_567, vi))
    }

    @Test
    fun scoreIsAPercentage() {
        assertEquals("84%", formatScorePercent(84, Locale.US))
    }

    @Test
    fun fuzzyDatesFollowTheLocale() {
        assertEquals("Sep 27, 2026", FuzzyDate(2026, 9, 27).formatLocalized(Locale.US))
        assertEquals("2026", FuzzyDate(2026).formatLocalized(Locale.US))
        assertEquals(null, FuzzyDate().formatLocalized(Locale.US))
        assertEquals(null, (null as FuzzyDate?).formatLocalized(Locale.US))
    }
}

package com.ptkdrake.valime.ui.tour

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsNewTourDecisionTest {
    @Test
    fun freshInstallRecordsTheTourWithoutShowingIt() {
        assertEquals(
            WhatsNewTourDecision.MARK_SEEN,
            whatsNewTourDecision(seenId = null, tourId = "home-2026-10", freshInstall = true),
        )
    }

    @Test
    fun updateFromAReleaseWithoutTheTourShowsIt() {
        assertEquals(
            WhatsNewTourDecision.SHOW,
            whatsNewTourDecision(seenId = null, tourId = "home-2026-10", freshInstall = false),
        )
        assertEquals(
            WhatsNewTourDecision.SHOW,
            whatsNewTourDecision(seenId = "home-2026-04", tourId = "home-2026-10", freshInstall = false),
        )
    }

    @Test
    fun aTourAlreadySeenNeverShowsAgain() {
        assertEquals(
            WhatsNewTourDecision.ALREADY_SEEN,
            whatsNewTourDecision(seenId = "home-2026-10", tourId = "home-2026-10", freshInstall = false),
        )
        assertEquals(
            WhatsNewTourDecision.ALREADY_SEEN,
            whatsNewTourDecision(seenId = "home-2026-10", tourId = "home-2026-10", freshInstall = true),
        )
    }
}

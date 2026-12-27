package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class AdminDashboardPresentationTest {
    @Test fun defaultsPrioritizePrayerAndMemberRequests() {
        assertEquals(listOf("prayers", "members", "devotional", "banners"), AdminDashboardPresentation.normalize(emptyList()))
    }

    @Test fun invalidAndDuplicatePreferencesDoNotHideActions() {
        val pinned = AdminDashboardPresentation.normalize(listOf("invalid", "xp", "xp", "services"))
        assertEquals(listOf("xp", "services", "prayers", "members"), pinned)
        val remaining = AdminDashboardPresentation.remaining(pinned)
        assertEquals(AdminDashboardPresentation.available.toSet(), (pinned + remaining).toSet())
        assertEquals(AdminDashboardPresentation.available.size, pinned.size + remaining.size)
    }

    @Test fun preserveChosenOrderAndBoundFour() {
        val selected = listOf("redemptions", "ibr", "media", "profiles")
        assertEquals(selected, AdminDashboardPresentation.normalize(selected + "settings"))
        assertEquals(selected, AdminDashboardPresentation.toggle(selected, "settings"))
        val removed = AdminDashboardPresentation.toggle(selected, "media")
        assertEquals(listOf("redemptions", "ibr", "profiles"), removed)
        assertEquals(listOf("redemptions", "ibr", "profiles", "settings"), AdminDashboardPresentation.toggle(removed, "settings"))
        assertEquals(removed, AdminDashboardPresentation.toggle(removed, "unknown"))
    }
}

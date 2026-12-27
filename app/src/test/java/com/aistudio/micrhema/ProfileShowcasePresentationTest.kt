package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class ProfileShowcasePresentationTest {
    private val saved = ProfileShowcaseSelections("badge", "frame", "effect")

    @Test fun noDraftDoesNotRewriteAccount() {
        assertTrue(profileShowcaseChanges(ProfileShowcaseSelections(), saved).isEmpty())
        assertTrue(profileShowcaseChanges(saved, saved).isEmpty())
    }

    @Test fun oneChangedTabDoesNotOverwriteOtherSelections() {
        assertEquals(listOf(ProfileShowcaseChange(ProfileShowcaseKind.FRAME, "new-frame")),
            profileShowcaseChanges(ProfileShowcaseSelections(frame = "new-frame"), saved))
    }

    @Test fun clearIsExplicitAndDoesNotClearOtherCosmetics() {
        assertEquals(listOf(ProfileShowcaseChange(ProfileShowcaseKind.DISTINCTIVE, "")),
            profileShowcaseChanges(ProfileShowcaseSelections(distinctive = ""), saved))
        assertTrue(profileShowcaseChanges(ProfileShowcaseSelections(distinctive = ""), ProfileShowcaseSelections()).isEmpty())
    }

    @Test fun multipleCategoryDraftsRetainOrderAndClears() {
        assertEquals(listOf(
            ProfileShowcaseChange(ProfileShowcaseKind.DISTINCTIVE, "new-badge"),
            ProfileShowcaseChange(ProfileShowcaseKind.FRAME, ""),
            ProfileShowcaseChange(ProfileShowcaseKind.EFFECT, "new-effect")
        ), profileShowcaseChanges(ProfileShowcaseSelections("new-badge", "", "new-effect"), saved))
    }

    @Test fun completedPartOfSaveDoesNotRetryIt() {
        assertEquals(listOf(ProfileShowcaseChange(ProfileShowcaseKind.EFFECT, "new-effect")),
            profileShowcaseChanges(ProfileShowcaseSelections("new-badge", null, "new-effect"),
                ProfileShowcaseSelections("new-badge", "frame", "effect")))
    }

    @Test fun columnCountAdaptsToPhoneTabletAndLargeFont() {
        assertEquals(1, profileShowcaseColumns(240f, 1f))
        assertEquals(2, profileShowcaseColumns(300f, 1f))
        assertEquals(3, profileShowcaseColumns(510f, 1f))
        assertEquals(1, profileShowcaseColumns(300f, 1.5f))
        assertEquals(1, profileShowcaseColumns(300f, 2f))
        assertEquals(2, profileShowcaseColumns(550f, 2f))
    }
}

package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class JourneyBaselineMigrationTest {
    @Test fun reservedNameMigratesWithoutChangingSnapshotOrQuizHistory() {
        val legacy = listOf("BIBLE_CHAPTERS=10", "QUIZ_CORRECT=2")
        val input = mapOf(LEGACY_BIBLE_JOURNEY_BASELINE_KEY to legacy, "quiz_answered" to listOf("q1", "q2"))
        val actual = normalizeBibleJourneyActivityKeys(input)
        assertFalse(actual.containsKey(LEGACY_BIBLE_JOURNEY_BASELINE_KEY))
        assertEquals(legacy, actual[BIBLE_JOURNEY_BASELINE_KEY])
        assertEquals(input["quiz_answered"], actual["quiz_answered"])
    }
    @Test fun existingPortableBaselineCannotBeOverwrittenByOldClientSnapshot() {
        val saved = listOf("QUIZ_CORRECT=2")
        val input = mapOf(BIBLE_JOURNEY_BASELINE_KEY to saved, LEGACY_BIBLE_JOURNEY_BASELINE_KEY to listOf("QUIZ_CORRECT=9"))
        assertEquals(mapOf(BIBLE_JOURNEY_BASELINE_KEY to saved), normalizeBibleJourneyActivityKeys(input))
    }
    @Test fun noLegacyKeyIsIdentityAndDoesNotInventBaseline() {
        val input = mapOf("quiz_answered" to listOf("q1"))
        assertSame(input, normalizeBibleJourneyActivityKeys(input))
    }
}

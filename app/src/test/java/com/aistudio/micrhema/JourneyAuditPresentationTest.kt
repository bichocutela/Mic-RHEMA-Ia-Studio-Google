package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class JourneyAuditPresentationTest {
    @Test fun partialServerHistoryNeverShowsFalseZeroAccuracy() {
        val display = journeyAccuracyDisplay(0, 0, incomplete = true)
        assertEquals("—", display.precision)
        assertTrue(display.incomplete)
        assertEquals("Acertos conhecidos: 0", display.answers)
    }
    @Test fun emptyHistoryDoesNotDisplayDivisionByZero() {
        val display = journeyAccuracyDisplay(0, 0, incomplete = false)
        assertEquals("—", display.precision)
        assertEquals("Nenhuma resposta registrada", display.answers)
    }
    @Test fun actualZeroAndKnownPrecisionRemainAccurate() {
        assertEquals("0%", journeyAccuracyDisplay(20, 0, false).precision)
        assertEquals("75%", journeyAccuracyDisplay(20, 15, false).precision)
        assertEquals("100%", journeyAccuracyDisplay(20, 21, false).precision)
    }
    @Test fun difficultButtonNeverNeedsSingleLetterColumns() {
        assertTrue(journeyStackDifficulty(226f, 1f))
        assertFalse(journeyStackDifficulty(320f, 1f))
        assertTrue(journeyStackDifficulty(320f, 1.5f))
        assertTrue(journeyStackDifficulty(480f, 2f))
    }
    @Test fun registeredTeamCategoriesAreAllReachable() {
        assertEquals(listOf("Todos","Diaconato","Geral","Liderança","Pastoral"),
            teamCategoryLabels(listOf("Pastoral", "Diaconato", "Liderança", "Pastoral", " ", "TODOS")))
    }
    @Test fun teamCategoryMatchesWhitespaceCaseAndDefault() {
        assertTrue(matchesTeamCategory("  liderança ", "Liderança"))
        assertTrue(matchesTeamCategory("", "Geral"))
        assertFalse(matchesTeamCategory("Louvor", "Pastoral"))
        assertTrue(matchesTeamCategory("Nova categoria", "Todos"))
    }
    @Test fun singularAndPluralProfileCountsReadCorrectly() {
        assertEquals("1 aula", profileCount(1, "aula", "aulas"))
        assertEquals("0 aulas", profileCount(0, "aula", "aulas"))
        assertEquals("2 aulas", profileCount(2, "aula", "aulas"))
    }
}

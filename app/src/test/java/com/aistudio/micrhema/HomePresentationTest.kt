package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class HomePresentationTest {
    private val now = LocalDateTime.of(2026, 12, 26, 22, 30)
    private fun service(day: String, time: String, title: String = "Culto") =
        ChurchService(day = day, time = time, title = title)
    private fun event(id: String, start: String, end: String = "", published: Boolean = true, time: String = "") =
        ChurchEventModel(id = id, title = id, startDate = start, endDate = end, time = time, isPublished = published)

    @Test fun parseRealTimesAndDoNotInventMissingOnes() {
        assertEquals(LocalTime.of(19, 0), HomePresentation.time("19h"))
        assertEquals(LocalTime.of(19, 30), HomePresentation.time("19h30"))
        assertEquals(LocalTime.of(7, 5), HomePresentation.time("07:05"))
        assertEquals(DayOfWeek.TUESDAY, HomePresentation.weekday("TERÇA-FEIRA"))
        assertEquals(DayOfWeek.SATURDAY, HomePresentation.weekday(" sábado "))
        listOf("", "a combinar", "19", "19:", "25:00", "18:99", "19:00 - 21:00").forEach {
            assertNull(it, HomePresentation.time(it))
        }
        assertNull(HomePresentation.weekday("feriado"))
        assertNull(HomePresentation.next(service("feriado", "19:00"), now))
        assertNull(HomePresentation.next(service("Domingo", "a definir"), now))
    }

    @Test fun nextServiceUsesRealDateAcrossWeekAndYearBoundary() {
        assertEquals(LocalDateTime.of(2026, 12, 27, 19, 0),
            HomePresentation.next(service("Domingo", "19:00"), now)?.dateTime)
        assertEquals(LocalDateTime.of(2027, 1, 2, 19, 0),
            HomePresentation.next(service("Sábado", "19:00"), now)?.dateTime)
        assertEquals(LocalDateTime.of(2026, 12, 26, 22, 30),
            HomePresentation.next(service("Sábado", "22:30"), now.plusSeconds(20))?.dateTime)
        assertTrue(HomePresentation.displayDate(LocalDate.of(2026, 12, 27)).contains("27/12/2026"))
    }

    @Test fun onlyPublishedAndCurrentEventsAreIncludedInChronologicalAgenda() {
        val fixed = listOf(service("Domingo", "19:00"), service("Terça", "19:00"))
        val events = listOf(
            event("old", "2026-12-25"),
            event("ongoing", "2026-12-25", "2026-12-27"),
            event("future", "2026-12-27", time = "10h"),
            event("private", "2026-12-27", published = false),
            event("invalid", "bad"),
            event("reverse", "2026-12-30", "2026-12-29")
        )
        val result = HomePresentation.agenda(fixed, events, now)
        assertEquals(listOf("ongoing", "future", "Culto", "Culto"),
            result.map { it.event?.id ?: it.service?.title })
        assertEquals(now.toLocalDate(), result.first().date)
        assertTrue(HomePresentation.eventPeriod(events[1]).contains("25/12/2026"))
        assertTrue(HomePresentation.eventPeriod(events[1]).contains("27/12/2026"))
        assertTrue(HomePresentation.agenda(emptyList(), emptyList(), now).isEmpty())
    }

    @Test fun devotionalDateLabelDoesNotCallOlderContentToday() {
        assertEquals("Devocional de hoje", HomePresentation.devotionalLabel("26/12/2026", now.toLocalDate()))
        assertEquals("Último devocional", HomePresentation.devotionalLabel("25-12-2026", now.toLocalDate()))
        assertEquals("Último devocional", HomePresentation.devotionalLabel("", now.toLocalDate()))
    }

    @Test fun shortcutRespectsHiddenTabAndLegacyCatalog() {
        val tabs = listOf(AppTab(id = "bible_tab", isVisible = false),
            AppTab(id = "prayers", systemRoute = "prayer", isVisible = true))
        assertFalse(HomePresentation.quickVisible(tabs, "bible"))
        assertTrue(HomePresentation.quickVisible(tabs, "prayer"))
        assertTrue(HomePresentation.quickVisible(tabs, "members"))
        assertTrue(HomePresentation.quickVisible(emptyList(), "bible"))
    }
}

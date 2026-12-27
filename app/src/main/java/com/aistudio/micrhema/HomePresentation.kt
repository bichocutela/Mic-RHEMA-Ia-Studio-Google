package com.aistudio.micrhema

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class HomeServiceOccurrence(val service: ChurchService, val dateTime: LocalDateTime)
internal data class HomeAgendaEntry(val date: LocalDate, val time: LocalTime?, val service: ChurchService? = null,
                                    val event: ChurchEventModel? = null)

internal object HomePresentation {
    private val weekdays = mapOf("domingo" to DayOfWeek.SUNDAY, "segunda" to DayOfWeek.MONDAY,
        "terca" to DayOfWeek.TUESDAY, "quarta" to DayOfWeek.WEDNESDAY, "quinta" to DayOfWeek.THURSDAY,
        "sexta" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY)
    private val ptBr = Locale.forLanguageTag("pt-BR")
    private val dateFormat = DateTimeFormatter.ofPattern("EEE, dd/MM/yyyy", ptBr)

    fun weekday(raw: String): DayOfWeek? {
        val key = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").substringBefore('-').substringBefore(' ').trim()
        return weekdays[key]
    }

    /** Do not manufacture 23:59 for unknown, malformed or ambiguous schedules. */
    fun time(raw: String): LocalTime? {
        val value = raw.trim().lowercase(Locale.ROOT)
        val match = Regex("^(\\d{1,2})(?:[:h](\\d{0,2}))?$").matchEntire(value) ?: return null
        // A bare number is not necessarily a clock time in legacy content.
        if (!value.contains(':') && !value.contains('h')) return null
        if (value.endsWith(':')) return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: return null
        return runCatching { LocalTime.of(hour, minute) }.getOrNull()
    }

    fun next(service: ChurchService, now: LocalDateTime): HomeServiceOccurrence? {
        val day = weekday(service.day) ?: return null
        val clock = time(service.time) ?: return null
        val delta = (day.value - now.dayOfWeek.value + 7) % 7
        var occurrence = now.toLocalDate().plusDays(delta.toLong()).atTime(clock)
        if (occurrence.isBefore(now.withSecond(0).withNano(0))) occurrence = occurrence.plusWeeks(1)
        return HomeServiceOccurrence(service, occurrence)
    }

    fun agenda(services: List<ChurchService>, events: List<ChurchEventModel>, now: LocalDateTime): List<HomeAgendaEntry> {
        val today = now.toLocalDate()
        val fixed = services.mapNotNull { next(it, now) }.map {
            HomeAgendaEntry(it.dateTime.toLocalDate(), it.dateTime.toLocalTime(), service = it.service)
        }
        val special = events.filter { it.isPublished }.mapNotNull { event ->
            val start = date(event.startDate) ?: return@mapNotNull null
            val end = if (event.endDate.isBlank()) start else date(event.endDate) ?: return@mapNotNull null
            if (end < start || end < today) return@mapNotNull null
            HomeAgendaEntry(maxOf(start, today), time(event.time), event = event)
        }
        return (fixed + special).sortedWith(compareBy<HomeAgendaEntry> { it.date }
            .thenBy { it.time ?: LocalTime.MAX })
    }

    fun date(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.trim()) }.getOrNull()
    fun displayDate(date: LocalDate): String = date.format(dateFormat).replaceFirstChar { it.titlecase(ptBr) }
    fun eventPeriod(event: ChurchEventModel): String {
        val start = date(event.startDate) ?: return event.startDate
        val end = date(event.endDate)
        return if (end == null || end == start) displayDate(start)
            else "${displayDate(start)} até ${displayDate(end)}"
    }

    fun devotionalLabel(raw: String, today: LocalDate): String =
        if (DevotionalDateUtils.parse(raw) == today) "Devocional de hoje" else "Último devocional"

    // Respect explicitly hidden tabs, but preserve legacy shortcuts when an old catalog lacks the tab.
    fun quickVisible(tabs: List<AppTab>, route: String): Boolean {
        val matching = tabs.filter { it.systemRoute == route || (route == "bible" && it.id == "bible_tab") }
        return matching.isEmpty() || matching.any { it.isVisible }
    }
}

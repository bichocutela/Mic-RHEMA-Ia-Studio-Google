package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class ContentNavigationTest {
    @Test fun verseReferencePreservesBookChapterVerseAndTranslation() {
        assertEquals(PlanVerseTarget("João", 3, 16, null), ContentNavigation.parsePlanReference("João 3:16"))
        assertEquals(PlanVerseTarget("1 João", 4, 8, "NVI"), ContentNavigation.parsePlanReference("1 Joao 4:8 (nvi)"))
        assertEquals(PlanVerseTarget("2 Coríntios", 5, 17, null), ContentNavigation.parsePlanReference("2 Coríntios 5.17"))
        assertEquals(PlanVerseTarget("Salmos", 23, 1, null), ContentNavigation.parsePlanReference("Salmo 23:1-6"))
        assertEquals(PlanVerseTarget("Salmos", 23, null, null), ContentNavigation.parsePlanReference("Salmos 23"))
    }

    @Test fun badReferencesNeverJumpToAnUnrelatedChapter() {
        listOf("", "Livro 2:1", "João 99:3", "João 0:1", "João 3:0", "João 3:16 (XYZ)", "João 3:").forEach {
            assertNull(it, ContentNavigation.parsePlanReference(it))
        }
    }

    @Test fun audioLinkMatchesOnlyRequestedIdAndCurrentPlayerSource() {
        val first = ContentAudio(id = "one", title = "Primeiro", audioUrl = "https://example.com/1")
        val second = ContentAudio(id = "two", title = "Segundo", audioUrl = "https://example.com/2")
        val list = listOf(first, second)
        assertEquals(second, ContentNavigation.findAudio(list, "two"))
        assertNull(ContentNavigation.findAudio(list, "missing"))
        assertNull(ContentNavigation.findAudio(list, ""))
        assertNull(ContentNavigation.findAudio(emptyList(), "two"))
        assertTrue(ContentNavigation.isCurrentAudio(AudioTrack("two", "Segundo", audioUrl = second.audioUrl), second))
        assertFalse(ContentNavigation.isCurrentAudio(AudioTrack("two", "Segundo", audioUrl = first.audioUrl), second))
        assertFalse(ContentNavigation.isCurrentAudio(null, second))
        assertFalse(ContentNavigation.canPlayAudio(ContentAudio(id = "no-file")))
    }
}

class IbrStudyPresentationTest {
    private fun chapter(id: String, minutes: Int = 10, mode: String = IBR_LESSON_FREE) =
        IbrChapter(id = id, title = id, durationMinutes = minutes, accessMode = mode)
    private fun course(id: String, mode: String = IBR_COURSE_AUTO, vararg lessons: IbrChapter) =
        IbrCourse(id = id, title = id, accessMode = mode, chapters = lessons.toList())
    private fun progress(course: String, lesson: String, completed: Boolean = false, last: Int = 0) =
        IbrProgress(courseId = course, chapterId = lesson, isCompleted = completed, lastPositionSeconds = last)

    @Test fun completedMinutesCountAllCompletedLessonsEvenOutOfOrder() {
        val a = course("a", IBR_COURSE_AUTO, chapter("1", 10), chapter("2", 20), chapter("3", 30))
        val records = listOf(progress("a", "2", true), progress("a", "3", true))
        assertEquals(50, IbrStudyPresentation.completedMinutes(listOf(a), records))
        assertFalse(IbrStudyPresentation.completed(a, records))
    }

    @Test fun nextLessonPrefersInProgressButRespectsModuleAndLessonLocks() {
        val a = course("a", IBR_COURSE_AUTO, chapter("a1"), chapter("a2", mode = IBR_LESSON_AFTER_PREVIOUS),
            chapter("a3", mode = IBR_LESSON_MANUAL_LOCKED))
        val b = course("b", IBR_COURSE_AUTO, chapter("b1"))
        val c = course("c", IBR_COURSE_LOCKED, chapter("c1"))
        val blockedProgress = listOf(progress("a", "a2", last = 5), progress("b", "b1", last = 10),
            progress("c", "c1", last = 12), progress("a", "a3", last = 2))
        val catalog = listOf(a, b, c)
        assertEquals("a1", IbrStudyPresentation.next(catalog, blockedProgress)?.second?.id)
        val afterFirst = blockedProgress + progress("a", "a1", true)
        assertEquals("a2", IbrStudyPresentation.next(catalog, afterFirst)?.second?.id)
        assertTrue(IbrStudyPresentation.locked(catalog, 1, afterFirst))
        assertTrue(IbrStudyPresentation.locked(catalog, 2, afterFirst))
    }

    @Test fun manualCourseUnlockAndCompletedCoursePermitNextLesson() {
        val a = course("a", IBR_COURSE_AUTO, chapter("1"))
        val b = course("b", IBR_COURSE_AUTO, chapter("2"))
        val c = course("c", IBR_COURSE_UNLOCKED, chapter("3"))
        val catalog = listOf(a, b, c)
        assertEquals("3", IbrStudyPresentation.next(catalog, listOf(progress("c", "3", last = 2)))?.second?.id)
        assertEquals("2", IbrStudyPresentation.next(catalog, listOf(progress("a", "1", true)))?.second?.id)
        assertNull(IbrStudyPresentation.next(emptyList(), emptyList()))
    }
}

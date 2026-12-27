package com.aistudio.micrhema

import java.text.Normalizer
import java.util.Locale

internal data class PlanVerseTarget(val book: String, val chapter: Int, val verse: Int?, val version: String?)

internal object ContentNavigation {
    private fun canonicalKey(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace(Regex("\\s+"), "")

    /** Resolve the actual book and verse; do not silently jump to chapter 1 for invalid data. */
    fun parsePlanReference(raw: String): PlanVerseTarget? {
        val suffix = Regex("\\s*\\(([A-Za-z0-9]+)\\)\\s*$").find(raw)
        val version = suffix?.groupValues?.get(1)?.let { code ->
            BollsBibleCatalog.translations.firstOrNull { it.code.equals(code, ignoreCase = true) }?.code
        }
        if (suffix != null && version == null) return null
        val reference = (if (suffix == null) raw else raw.substring(0, suffix.range.first)).trim()
        val match = Regex("^(.+?)\\s*(\\d+)\\s*(?:[:.,]\\s*(\\d+)(?:\\s*[-–—]\\s*\\d+)?)?$").matchEntire(reference)
            ?: return null
        val key = canonicalKey(match.groupValues[1].trim())
        val book = chapterCounts.keys.firstOrNull { canonicalKey(it) == key }
            ?: when (key) {
                "salmo" -> "Salmos"
                "cantares", "cantaresdesalomao" -> "Cânticos"
                "filemon" -> "Filemom"
                "revelacao" -> "Apocalipse"
                else -> null
            } ?: return null
        val chapter = match.groupValues[2].toIntOrNull() ?: return null
        if (chapter !in 1..(chapterCounts[book] ?: return null)) return null
        val verseText = match.groupValues[3]
        val verse = if (verseText.isBlank()) null else verseText.toIntOrNull()?.takeIf { it > 0 } ?: return null
        return PlanVerseTarget(book, chapter, verse, version)
    }

    /** Deep-linked audio selection must be exact, never the first item in the catalog. */
    fun findAudio(audios: List<ContentAudio>, id: String?): ContentAudio? =
        id?.takeIf { it.isNotBlank() }?.let { target -> audios.firstOrNull { it.id == target } }

    fun isCurrentAudio(track: AudioTrack?, audio: ContentAudio): Boolean =
        track != null && track.id == audio.id && track.audioUrl == audio.audioUrl

    fun canPlayAudio(audio: ContentAudio): Boolean = audio.audioUrl.isNotBlank()
}

/** Read-only calculation, sharing the same course/chapter locks as the destinations. */
internal object IbrStudyPresentation {
    fun completed(course: IbrCourse, progress: List<IbrProgress>): Boolean =
        course.chapters.isNotEmpty() && course.chapters.all { chapter ->
            progress.any { it.courseId == course.id && it.chapterId == chapter.id && it.isCompleted }
        }

    fun locked(courses: List<IbrCourse>, index: Int, progress: List<IbrProgress>): Boolean =
        isIbrCourseLocked(courses[index], index > 0 && !completed(courses[index - 1], progress))

    fun completedMinutes(courses: List<IbrCourse>, progress: List<IbrProgress>): Int =
        courses.sumOf { course -> course.chapters.sumOf { chapter ->
            if (progress.any { it.courseId == course.id && it.chapterId == chapter.id && it.isCompleted })
                chapter.durationMinutes.coerceAtLeast(0) else 0
        } }

    fun next(courses: List<IbrCourse>, progress: List<IbrProgress>): Pair<IbrCourse, IbrChapter>? {
        val available = courses.flatMapIndexed { index, course ->
            if (locked(courses, index, progress)) emptyList()
            else course.chapters.filter { chapter ->
                isIbrChapterUnlocked(course, chapter, progress) &&
                    progress.none { it.courseId == course.id && it.chapterId == chapter.id && it.isCompleted }
            }.map { course to it }
        }
        return available.firstOrNull { (course, chapter) ->
            progress.any { it.courseId == course.id && it.chapterId == chapter.id && it.lastPositionSeconds > 0 }
        } ?: available.firstOrNull()
    }
}

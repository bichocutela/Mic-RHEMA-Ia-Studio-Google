package com.aistudio.micrhema

internal data class JourneyAccuracyDisplay(val precision: String, val answers: String, val incomplete: Boolean)

internal fun journeyAccuracyDisplay(answered: Int, correct: Int, incomplete: Boolean): JourneyAccuracyDisplay {
    val count = answered.coerceAtLeast(0)
    val successes = correct.coerceIn(0, count)
    val unknown = incomplete || count == 0
    return JourneyAccuracyDisplay(
        precision = if (unknown) "—" else "${(successes.toLong() * 100L / count)}%",
        answers = when {
            incomplete -> "Acertos conhecidos: $successes"
            count == 0 -> "Nenhuma resposta registrada"
            else -> "$successes/$count acertos registrados"
        },
        incomplete = incomplete
    )
}

internal fun journeyStackDifficulty(widthDp: Float, fontScale: Float): Boolean =
    widthDp < 282f * fontScale.coerceAtLeast(1f)

internal fun teamCategoryLabels(categories: List<String>): List<String> =
    listOf("Todos") + categories.map { it.trim().ifBlank { "Geral" } }
        .filterNot { it.equals("Todos", ignoreCase = true) }
        .distinctBy { it.lowercase() }.sortedWith(String.CASE_INSENSITIVE_ORDER)

internal fun matchesTeamCategory(category: String, selection: String): Boolean =
    selection.equals("Todos", ignoreCase = true) ||
        category.trim().ifBlank { "Geral" }.equals(selection, ignoreCase = true)

internal fun profileCount(count: Int, singular: String, plural: String): String =
    "$count ${if (count == 1) singular else plural}"

/** Optional read-only summary supplied by the Quiz authority, never used to award XP. */
data class QuizServerSummary private constructor(val answered: Int, val knownOutcomes: Int, val correct: Int, val hardCorrect: Int) {
    val incomplete: Boolean get() = knownOutcomes < answered

    fun afterConfirmedAnswer(isCorrect: Boolean, isHard: Boolean): QuizServerSummary =
        QuizServerSummary(answered + 1, knownOutcomes + 1, correct + if (isCorrect) 1 else 0,
            hardCorrect + if (isCorrect && isHard) 1 else 0)

    companion object {
        fun validated(answered: Int, knownOutcomes: Int, correct: Int, hardCorrect: Int): QuizServerSummary? =
            if (answered >= 0 && knownOutcomes in 0..answered && correct in 0..knownOutcomes && hardCorrect in 0..correct) {
                QuizServerSummary(answered, knownOutcomes, correct, hardCorrect)
            } else null
    }
}

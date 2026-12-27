export type QuizDifficulty = "easy" | "medium" | "hard";
type CatalogQuestion = { id: string; difficulty: QuizDifficulty };
type Attempt = { question_id: unknown; correct: unknown };
type LegacyReceipt = { question_id: unknown };

/**
 * Calculate read-only counts from the member's confirmed attempts.
 * Legacy/client-only IDs prevent repeated questions but do not prove correctness.
 */
export function summarizeQuiz(
  catalog: readonly CatalogQuestion[],
  attempts: readonly Attempt[],
  legacy: readonly LegacyReceipt[],
  clientAnswered: readonly string[],
) {
  const difficultyById = new Map(catalog.map(question => [question.id, question.difficulty]));
  const answered = new Set<string>();
  const outcomes = new Map<string, boolean>();
  for (const attempt of attempts) {
    const id = String(attempt.question_id);
    if (!difficultyById.has(id)) continue;
    answered.add(id);
    if (typeof attempt.correct === "boolean") outcomes.set(id, attempt.correct);
  }
  for (const id of [...legacy.map(receipt => String(receipt.question_id)), ...clientAnswered]) {
    if (difficultyById.has(id)) answered.add(id);
  }
  let correct = 0, hardCorrect = 0;
  for (const [id, outcome] of outcomes) {
    if (outcome) {
      correct++;
      if (difficultyById.get(id) === "hard") hardCorrect++;
    }
  }
  return {
    answered,
    summary: { answered: answered.size, knownOutcomes: outcomes.size, correct, hardCorrect },
  };
}

import { test } from "node:test";
import assert from "node:assert/strict";
import { summarizeQuiz } from "./quiz-summary.ts";
const catalog = [
  { id: "easy1", difficulty: "easy" as const },
  { id: "easy2", difficulty: "easy" as const },
  { id: "medium1", difficulty: "medium" as const },
  { id: "hard1", difficulty: "hard" as const },
];
test("server outcomes across three difficulties produce exact accuracy", () => {
  const result = summarizeQuiz(catalog, [
    { question_id: "easy1", correct: true }, { question_id: "medium1", correct: false },
    { question_id: "hard1", correct: true }
  ], [], []);
  assert.deepEqual(result.summary, { answered: 3, knownOutcomes: 3, correct: 2, hardCorrect: 1 });
});
test("legacy and client-only ids never become invented failures or successes", () => {
  const result = summarizeQuiz(catalog, [{ question_id: "easy1", correct: true }],
    [{ question_id: "easy2" }], ["hard1"]);
  assert.deepEqual(result.summary, { answered: 3, knownOutcomes: 1, correct: 1, hardCorrect: 0 });
  assert.deepEqual([...result.answered].sort(), ["easy1", "easy2", "hard1"]);
});
test("duplicates from server local cache and legacy count once", () => {
  const result = summarizeQuiz(catalog, [{ question_id: "hard1", correct: true }],
    [{ question_id: "hard1" }], ["hard1", "hard1"]);
  assert.deepEqual(result.summary, { answered: 1, knownOutcomes: 1, correct: 1, hardCorrect: 1 });
});
test("unknown or removed catalog IDs do not affect current stats or next question", () => {
  const result = summarizeQuiz(catalog, [{ question_id: "gone", correct: true }],
    [{ question_id: "unknown" }], ["foreign"]);
  assert.deepEqual(result.summary, { answered: 0, knownOutcomes: 0, correct: 0, hardCorrect: 0 });
});
test("malformed outcomes are not inferred", () => {
  assert.deepEqual(summarizeQuiz(catalog, [{ question_id: "easy1", correct: "true" }], [], []).summary,
    { answered: 1, knownOutcomes: 0, correct: 0, hardCorrect: 0 });
});
test("known incorrect answer counts as answered and an actual miss", () => {
  assert.deepEqual(summarizeQuiz(catalog, [{ question_id: "easy1", correct: false }], [], []).summary,
    { answered: 1, knownOutcomes: 1, correct: 0, hardCorrect: 0 });
});

import {test} from "node:test";
import assert from "node:assert/strict";
import {BASELINE_KEY, LEGACY_KEY, compatibleJourneyActivity, unionActivitySources} from "./journey-baseline.ts";
test("legacy key migrates without losing baseline or activity", () => {
 const old = ["QUIZ_CORRECT=2","BIBLE_CHAPTERS=10"];
 const result = unionActivitySources({[LEGACY_KEY]:old,quiz_answered:["q1"]},{quiz_answered:["q1","q2"]});
 assert.deepEqual({...result},{[BASELINE_KEY]:old,quiz_answered:["q1","q2"]});
});
test("saved canonical snapshot wins, never combines start points", () => {
 const result=unionActivitySources({[LEGACY_KEY]:["QUIZ_CORRECT=9"]},{[BASELINE_KEY]:["QUIZ_CORRECT=2"]});
 assert.deepEqual(result[BASELINE_KEY],["QUIZ_CORRECT=2"]);
 assert.equal(Object.hasOwn(result,LEGACY_KEY),false);
});
test("no baseline is invented", () => {
 assert.deepEqual({...unionActivitySources({quiz_correct:["q1"]})},{quiz_correct:["q1"]});
});
test("compatibility alias is response only and can roundtrip safely", () => {
 const response=compatibleJourneyActivity({[BASELINE_KEY]:["QUIZ_CORRECT=2"]});
 assert.deepEqual(response[BASELINE_KEY],response[LEGACY_KEY]);
 assert.equal(Object.hasOwn(unionActivitySources(response),LEGACY_KEY),false);
});
test("multiple old snapshots retain the first existing one", () => {
 assert.deepEqual(unionActivitySources({[LEGACY_KEY]:["QUIZ_CORRECT=2"]},{[LEGACY_KEY]:["QUIZ_CORRECT=7"]})[BASELINE_KEY],["QUIZ_CORRECT=2"]);
});

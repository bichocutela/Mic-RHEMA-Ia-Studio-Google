export const BASELINE_KEY = "bible_journey_baseline_v1";
export const LEGACY_KEY = "__bible_journey_baseline__";

function activityMap(value: unknown): Record<string, string[]> {
  if (!value || typeof value !== "object" || Array.isArray(value)) return {};
  return Object.fromEntries(Object.entries(value as Record<string, unknown>).map(([key, item]) =>
    [key, Array.isArray(item) ? item.map(String).filter(Boolean) : []]));
}

/** Preserve all activity IDs; store exactly one existing baseline under a Firestore-compatible key. */
export function unionActivitySources(...sources: unknown[]): Record<string, string[]> {
  const maps = sources.map(activityMap);
  const merged: Record<string, string[]> = Object.create(null);
  const canonical = maps.find(map => Object.hasOwn(map, BASELINE_KEY))?.[BASELINE_KEY];
  const legacy = maps.find(map => Object.hasOwn(map, LEGACY_KEY))?.[LEGACY_KEY];
  if (canonical !== undefined || legacy !== undefined) merged[BASELINE_KEY] = canonical ?? legacy!;
  for (const source of maps) {
    for (const [key, items] of Object.entries(source)) {
      if (key === BASELINE_KEY || key === LEGACY_KEY) continue;
      merged[key] = [...new Set([...(merged[key] ?? []), ...items])];
    }
  }
  return merged;
}

/** Old apps can still read their original field name in JSON, never in Firestore writes. */
export function compatibleJourneyActivity(value: unknown): Record<string, string[]> {
  const activity = unionActivitySources(value);
  if (Object.hasOwn(activity, BASELINE_KEY)) {
    return { ...activity, [LEGACY_KEY]: activity[BASELINE_KEY] };
  }
  return activity;
}

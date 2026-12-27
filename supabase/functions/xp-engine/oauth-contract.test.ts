import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
test("Google service-account token exchange uses RFC 7523 grant type", () => {
    const src=readFileSync(new URL("./index.ts",import.meta.url),"utf8");
    assert.ok(src.includes("urn:ietf:params:oauth:grant-type:jwt-bearer"));
    assert.ok(!src.includes("urn:ietf:params:oauth2:grant-type:jwt-bearer"));
});

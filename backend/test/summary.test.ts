import assert from "node:assert/strict";
import test from "node:test";
import express from "express";
import { summaryRouter } from "../src/summary";
import { AppConfig } from "../src/config";
import http from "node:http";

function config(overrides: Partial<AppConfig> = {}): AppConfig {
  return {
    port: 0,
    aiEnabled: false,
    deepseekApiKey: "",
    deepseekBaseUrl: "https://example.invalid",
    deepseekModel: "deepseek-chat",
    timeoutMs: 1000,
    maxOutputTokens: 200,
    ...overrides,
  };
}

async function withServer(cfg: AppConfig, fn: (base: string) => Promise<void>) {
  const app = express();
  app.use(express.json({ limit: "8kb" }));
  app.use("/v1", summaryRouter(cfg));
  const server = await new Promise<http.Server>((resolve) => {
    const s = app.listen(0, () => resolve(s));
  });
  const address = server.address();
  if (!address || typeof address === "string") throw new Error("no port");
  const base = `http://127.0.0.1:${address.port}`;
  try {
    await fn(base);
  } finally {
    await new Promise<void>((resolve, reject) => server.close((e) => (e ? reject(e) : resolve())));
  }
}

test("valid summary returns structured local fallback when AI off", async () => {
  await withServer(config(), async (base) => {
    const res = await fetch(`${base}/v1/summary`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        task: "SUMMARY",
        locale: "id",
        facts: { inspectionStatus: "visual_only", limitationsPreset: "edu_prototype" },
      }),
    });
    assert.equal(res.status, 200);
    const json = (await res.json()) as { summary: string; limitations: string[] };
    assert.ok(json.summary.length > 0);
    assert.ok(Array.isArray(json.limitations));
  });
});

test("invalid schema rejected", async () => {
  await withServer(config(), async (base) => {
    const res = await fetch(`${base}/v1/summary`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ task: "HACK", locale: "id", facts: {} }),
    });
    assert.equal(res.status, 400);
  });
});

test("PII-like / image fields rejected", async () => {
  await withServer(config(), async (base) => {
    const res = await fetch(`${base}/v1/summary`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        task: "SUMMARY",
        locale: "id",
        facts: { inspectionStatus: "visual_only" },
        image: "base64abc",
        name: "Someone",
      }),
    });
    assert.equal(res.status, 400);
  });
});

test("unknown facts keys rejected by strict schema", async () => {
  await withServer(config(), async (base) => {
    const res = await fetch(`${base}/v1/summary`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        task: "SUMMARY",
        locale: "id",
        facts: { subjectId: "x", inspectionStatus: "visual_only" },
      }),
    });
    assert.equal(res.status, 400);
  });
});

test("missing key still returns local fallback when AI enabled without key", async () => {
  await withServer(config({ aiEnabled: true, deepseekApiKey: "" }), async (base) => {
    const res = await fetch(`${base}/v1/summary`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        task: "LIMITATIONS",
        locale: "en",
        facts: { limitationsPreset: "edu_prototype" },
      }),
    });
    assert.equal(res.status, 200);
    const json = (await res.json()) as { summary: string };
    assert.ok(json.summary);
  });
});

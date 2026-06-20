import test from "node:test";
import assert from "node:assert/strict";

import { classifyQuestion, createServer } from "./server.mjs";

test("allows banking information questions", () => {
  assert.equal(classifyQuestion("How does a savings account work?").allowed, true);
});

test("rejects unrelated questions", () => {
  assert.equal(classifyQuestion("Tell me a cricket joke").allowed, false);
});

test("rejects sensitive and transactional requests", () => {
  const result = classifyQuestion("My PIN is 1234, transfer money for me");
  assert.equal(result.allowed, false);
  assert.equal(result.category, "SENSITIVE_OR_TRANSACTIONAL");
});

test("health endpoint reports backend readiness", async () => {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));

  try {
    const address = server.address();
    const response = await fetch(`http://127.0.0.1:${address.port}/health`);
    const body = await response.json();

    assert.equal(response.status, 200);
    assert.equal(body.status, "ok");
    assert.equal(typeof body.geminiConfigured, "boolean");
  } finally {
    await new Promise((resolve, reject) =>
      server.close((error) => error ? reject(error) : resolve()));
  }
});

import { env } from "cloudflare:test";
import { fetchMock } from "./fetch-mock";
import { afterEach, beforeAll, beforeEach, describe, expect, it } from "vitest";
import app from "../src/index";
import {
  checkIntegrity,
  MAX_CONSECUTIVE_FAIL_OPEN,
  MAX_TOKEN_AGE_MS,
  requestHashFor,
  resetIntegrityOutageState,
} from "../src/middleware/integrity";
import {
  GATEWAY_HOST,
  GATEWAY_PATH,
  generateServiceAccountJson,
  makeAssistInput,
  makeAssistOutput,
  makeEnvelope,
  mockAnthropicToolResponse,
} from "./helpers";

const DECODE_HOST = "https://playintegrity.googleapis.com";
const DECODE_PATH = "/v1/com.arshadshah.nimaz:decodeIntegrityToken";
const REAL_TOKEN = "a-real-looking-integrity-token";

/** Mint interceptor — one per service account (the access token is cached). */
function mockTokenMint(status = 200, body: object = {
  access_token: "ya29.test",
  expires_in: 3600,
}) {
  fetchMock
    .get("https://oauth2.googleapis.com")
    .intercept({ path: "/token", method: "POST" })
    .reply(status, body);
}

function mockDecode(status: number, body: object, times = 1) {
  fetchMock
    .get(DECODE_HOST)
    .intercept({ path: DECODE_PATH, method: "POST" })
    .reply(status, body)
    .times(times);
}

/** A decoded payload that passes every check, with the given overrides. */
function verdict(overrides: Record<string, unknown> = {}) {
  return {
    tokenPayloadExternal: {
      appIntegrity: { appRecognitionVerdict: "PLAY_RECOGNIZED" },
      deviceIntegrity: { deviceRecognitionVerdict: ["MEETS_DEVICE_INTEGRITY"] },
      requestDetails: {
        requestPackageName: "com.arshadshah.nimaz",
        timestampMillis: String(Date.now()),
      },
      ...overrides,
    },
  };
}

async function liveEnv() {
  return {
    ...env,
    SKIP_ATTESTATION: "false",
    GOOGLE_SERVICE_ACCOUNT_JSON: await generateServiceAccountJson(),
  };
}

// checkIntegrity never throws. It is the Worker's only guard. Anything the
// caller controls — no token, a short token, a token Google won't decode, a
// verdict that doesn't clear app/device/package — is "failed" and the
// dispatcher rejects it (ATTESTATION_FAILED/403). Only reasons outside the
// caller's control (no service account, Google-side error) fail open, and only
// within the bounded window. Throttling/cost caps live in the AI Gateway.
describe("integrity verification", () => {
  beforeAll(() => {
    fetchMock.activate();
    fetchMock.disableNetConnect();
  });
  beforeEach(() => resetIntegrityOutageState());
  afterEach(() => fetchMock.assertNoPendingInterceptors());

  it("returns verified when SKIP_ATTESTATION is true (no network)", async () => {
    // No fetch interceptors registered → any network call would throw.
    await expect(
      checkIntegrity({ ...env, SKIP_ATTESTATION: "true" }, "anything", Date.now()),
    ).resolves.toBe("verified");
  });

  it("returns unavailable when no service account is configured", async () => {
    await expect(
      checkIntegrity(
        { ...env, SKIP_ATTESTATION: "false", GOOGLE_SERVICE_ACCOUNT_JSON: undefined },
        REAL_TOKEN,
        Date.now(),
      ),
    ).resolves.toBe("unavailable");
  });

  it("returns unavailable for an empty token when no service account is configured", async () => {
    // The staging Worker's state (#816): no credentials, so there is nothing
    // to verify against and the CI smoke test's empty token fails open. No
    // interceptors are registered, so this also proves no Google call.
    await expect(
      checkIntegrity(
        { ...env, SKIP_ATTESTATION: "false", GOOGLE_SERVICE_ACCOUNT_JSON: undefined },
        "",
        Date.now(),
      ),
    ).resolves.toBe("unavailable");
  });

  it("fails an empty token without calling Google", async () => {
    // No interceptors: reaching the network here would throw, so this also
    // proves the empty token short-circuits before any Google call.
    await expect(checkIntegrity(await liveEnv(), "", Date.now())).resolves.toBe(
      "failed",
    );
  });

  it("fails a token too short to be real, without calling Google", async () => {
    const live = await liveEnv();
    await expect(checkIntegrity(live, "short", Date.now())).resolves.toBe(
      "failed",
    );
    await expect(checkIntegrity(live, "123456789", Date.now())).resolves.toBe(
      "failed",
    );
  });

  it("verifies a token with PLAY_RECOGNIZED + MEETS_DEVICE_INTEGRITY", async () => {
    mockTokenMint();
    mockDecode(200, verdict());

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("verified");
  });

  it("accepts MEETS_BASIC_INTEGRITY as sufficient device integrity", async () => {
    mockTokenMint();
    mockDecode(
      200,
      verdict({
        deviceIntegrity: { deviceRecognitionVerdict: ["MEETS_BASIC_INTEGRITY"] },
      }),
    );

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("verified");
  });

  it("fails an unrecognized app verdict (never throws)", async () => {
    mockTokenMint();
    mockDecode(
      200,
      verdict({
        appIntegrity: { appRecognitionVerdict: "UNRECOGNIZED_VERSION" },
        deviceIntegrity: { deviceRecognitionVerdict: [] },
      }),
    );

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("failed");
  });

  it("fails a verdict with no requestDetails at all", async () => {
    mockTokenMint();
    mockDecode(200, {
      tokenPayloadExternal: {
        appIntegrity: { appRecognitionVerdict: "PLAY_RECOGNIZED" },
        deviceIntegrity: {
          deviceRecognitionVerdict: ["MEETS_DEVICE_INTEGRITY"],
        },
      },
    });

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("failed");
  });

  it("fails a verdict whose requestDetails names another package", async () => {
    mockTokenMint();
    mockDecode(
      200,
      verdict({ requestDetails: { requestPackageName: "com.someone.else" } }),
    );

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("failed");
  });

  it("fails a 200 response with no decoded payload", async () => {
    mockTokenMint();
    mockDecode(200, {});

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("failed");
  });

  it("fails a token Google refuses to decode (400)", async () => {
    mockTokenMint();
    mockDecode(400, { error: { status: "INVALID_ARGUMENT" } });

    await expect(
      checkIntegrity(
        await liveEnv(),
        "not-a-real-token-just-long-enough",
        Date.now(),
      ),
    ).resolves.toBe("failed");
  });

  it("returns unavailable when the Play Integrity API is down", async () => {
    mockTokenMint();
    mockDecode(503, { error: "unavailable" });

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("unavailable");
  });

  it("returns unavailable when Google token minting fails", async () => {
    mockTokenMint(500, { error: "boom" });

    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("unavailable");
  });

  it("stops failing open past the bounded outage window", async () => {
    const live = await liveEnv();
    const attempts = MAX_CONSECUTIVE_FAIL_OPEN + 1;
    mockTokenMint();
    mockDecode(503, { error: "unavailable" }, attempts);

    const results: string[] = [];
    for (let i = 0; i < attempts; i++) {
      results.push(await checkIntegrity(live, REAL_TOKEN, Date.now()));
    }

    expect(results.slice(0, MAX_CONSECUTIVE_FAIL_OPEN)).toEqual(
      Array(MAX_CONSECUTIVE_FAIL_OPEN).fill("unavailable"),
    );
    // Past the bound an induced outage is no longer a way through.
    expect(results[MAX_CONSECUTIVE_FAIL_OPEN]).toBe("failed");
  });

  it("resets the fail-open budget once Google answers a decode again", async () => {
    const live = await liveEnv();
    const now = Date.now();
    mockTokenMint();
    mockDecode(503, { error: "unavailable" }, MAX_CONSECUTIVE_FAIL_OPEN);
    for (let i = 0; i < MAX_CONSECUTIVE_FAIL_OPEN; i++) {
      await checkIntegrity(live, REAL_TOKEN, now);
    }

    // Google recovers…
    mockDecode(200, verdict());
    await expect(checkIntegrity(live, REAL_TOKEN, now)).resolves.toBe(
      "verified",
    );

    // …so the next blip is fail-open again rather than instantly closed.
    mockDecode(503, { error: "unavailable" });
    await expect(checkIntegrity(live, REAL_TOKEN, now)).resolves.toBe(
      "unavailable",
    );
  });

  it("starts a fresh fail-open run after the outage window lapses", async () => {
    const live = await liveEnv();
    const start = Date.now();
    mockTokenMint();
    mockDecode(503, { error: "unavailable" }, MAX_CONSECUTIVE_FAIL_OPEN + 1);
    for (let i = 0; i < MAX_CONSECUTIVE_FAIL_OPEN; i++) {
      await checkIntegrity(live, REAL_TOKEN, start);
    }

    // Ten minutes later the earlier run is stale (the window is five) — a lone
    // blip must not be punished for failures that happened long ago.
    await expect(
      checkIntegrity(live, REAL_TOKEN, start + 10 * 60_000),
    ).resolves.toBe("unavailable");
  });
});

describe("integrity gating (integration)", () => {
  beforeAll(() => {
    fetchMock.activate();
    fetchMock.disableNetConnect();
  });
  beforeEach(() => resetIntegrityOutageState());
  afterEach(() => fetchMock.assertNoPendingInterceptors());

  it("rejects a failed verdict with ATTESTATION_FAILED/403", async () => {
    mockTokenMint();
    mockDecode(
      200,
      verdict({
        appIntegrity: { appRecognitionVerdict: "UNRECOGNIZED_VERSION" },
        deviceIntegrity: { deviceRecognitionVerdict: [] },
      }),
    );

    const res = await app.request(
      "/v1/invoke",
      {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(makeEnvelope(makeAssistInput())),
      },
      await liveEnv(),
    );
    expect(res.status).toBe(403);
    expect(((await res.json()) as any).error.code).toBe("ATTESTATION_FAILED");
  });

  it("rejects an empty integrityToken with ATTESTATION_FAILED/403", async () => {
    // The reported bypass: no token, no Google call, a real Claude answer.
    // No interceptors are registered, so a Claude call would throw too.
    const res = await app.request(
      "/v1/invoke",
      {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(
          makeEnvelope(makeAssistInput(), { integrityToken: "" }),
        ),
      },
      await liveEnv(),
    );
    expect(res.status).toBe(403);
    expect(((await res.json()) as any).error.code).toBe("ATTESTATION_FAILED");
  });

  // #816: the post-deploy smoke test sends an empty token to the *staging*
  // Worker, which has no GOOGLE_SERVICE_ACCOUNT_JSON. These two cases pin
  // both halves of that split: unconfigured → the request reaches Claude;
  // configured (production) → the same body is a 403.
  it("lets an empty integrityToken through when no service account is configured (staging)", async () => {
    fetchMock
      .get(GATEWAY_HOST)
      .intercept({ path: GATEWAY_PATH, method: "POST" })
      .reply(200, mockAnthropicToolResponse(makeAssistOutput()));

    const res = await app.request(
      "/v1/invoke",
      {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(
          makeEnvelope(makeAssistInput(), {
            integrityToken: "",
            deviceId: "ci-smoke-staging",
          }),
        ),
      },
      { ...env, SKIP_ATTESTATION: "false", GOOGLE_SERVICE_ACCOUNT_JSON: undefined },
    );
    expect(res.status).toBe(200);
    expect(((await res.json()) as any).answer.length).toBeGreaterThan(0);
  });

  it("rejects a short integrityToken with ATTESTATION_FAILED/403", async () => {
    const res = await app.request(
      "/v1/invoke",
      {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(
          makeEnvelope(makeAssistInput(), { integrityToken: "abc" }),
        ),
      },
      await liveEnv(),
    );
    expect(res.status).toBe(403);
    expect(((await res.json()) as any).error.code).toBe("ATTESTATION_FAILED");
  });

  // ── Replay protection (#708) ──────────────────────────────────────────────

  /** requestDetails for a token minted `ageMs` ago, optionally hash-bound. */
  function details(ageMs: number, requestHash?: string) {
    return {
      requestDetails: {
        requestPackageName: "com.arshadshah.nimaz",
        timestampMillis: String(Date.now() - ageMs),
        ...(requestHash === undefined ? {} : { requestHash }),
      },
    };
  }

  it("hashes exactly as the app does (vector pinned in IntegrityRequestHashTest.kt)", async () => {
    await expect(
      requestHashFor(
        "search-assist",
        "00000000-0000-4000-8000-000000000000",
        "What is zakat? \u0627\u0644\u0632\u0643\u0627\u0629",
      ),
    ).resolves.toBe("eBHqNlcPqBcABq4KLu6ExG517Ektag3OU0NzqEf5gUM");
  });

  it("fails a token older than the freshness window", async () => {
    mockTokenMint();
    mockDecode(200, verdict(details(MAX_TOKEN_AGE_MS + 60_000)));
    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("failed");
  });

  it("fails a token issued too far in the future", async () => {
    mockTokenMint();
    mockDecode(200, verdict(details(-(MAX_TOKEN_AGE_MS + 60_000))));
    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("failed");
  });

  it("fails a verdict with no timestamp", async () => {
    mockTokenMint();
    mockDecode(200, verdict({ requestDetails: { requestPackageName: "com.arshadshah.nimaz" } }));
    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now()),
    ).resolves.toBe("failed");
  });

  it("verifies a fresh token bound to this request", async () => {
    mockTokenMint();
    mockDecode(200, verdict(details(10_000, "hash-of-this-request")));
    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now(), "hash-of-this-request"),
    ).resolves.toBe("verified");
  });

  it("fails a token bound to a different request", async () => {
    mockTokenMint();
    mockDecode(200, verdict(details(10_000, "hash-of-another-request")));
    await expect(
      checkIntegrity(await liveEnv(), REAL_TOKEN, Date.now(), "hash-of-this-request"),
    ).resolves.toBe("failed");
  });

  it("accepts an unbound token from an older app until the flag is on", async () => {
    mockTokenMint();
    mockDecode(200, verdict(details(10_000)), 2);
    const live = await liveEnv();
    await expect(
      checkIntegrity(live, REAL_TOKEN, Date.now(), "hash-of-this-request"),
    ).resolves.toBe("verified");
    await expect(
      checkIntegrity(
        { ...live, INTEGRITY_REQUIRE_REQUEST_HASH: "true" },
        REAL_TOKEN,
        Date.now(),
        "hash-of-this-request",
      ),
    ).resolves.toBe("failed");
  });

  it("rejects a token replayed with a different question (403)", async () => {
    // Captured from a real request for one question, sent with another.
    const envelope = makeEnvelope({ ...makeAssistInput(), question: "a different question" });
    const original = await requestHashFor(
      envelope.capability,
      envelope.deviceId,
      "the question the token was requested for",
    );
    mockTokenMint();
    mockDecode(200, verdict(details(10_000, original)));

    const res = await app.request(
      "/v1/invoke",
      {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(envelope),
      },
      await liveEnv(),
    );
    expect(res.status).toBe(403);
    expect(((await res.json()) as any).error.code).toBe("ATTESTATION_FAILED");
  });
});

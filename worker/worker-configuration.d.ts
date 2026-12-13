// Ambient environment bindings for the Nimaz AI Worker.
// Vars come from wrangler.jsonc; secrets are set via `wrangler secret put`.
//
// Declared on `Cloudflare.Env` (the shape `wrangler types` generates) so the
// same bindings type both the Worker's global `Env` and the `env` exported by
// `cloudflare:test` / `cloudflare:workers` in tests.

declare namespace Cloudflare {
  interface Env {
    // ── Vars (wrangler.jsonc) ──────────────────────────────────────────────
    SKIP_ATTESTATION: string; // "true" | "false"
    // "true" refuses a token that carries no request hash (#708). Off until app
    // versions that send one have rolled out; see README "Replay protection".
    INTEGRITY_REQUIRE_REQUEST_HASH?: string;

    // ── Secrets (`wrangler secret put`) ────────────────────────────────────
    // Scoped Cloudflare API token with AI Gateway Run permission.
    // Authenticates the Worker to the `nimaz` gateway (Unified Billing injects
    // the Anthropic credentials — this is never an Anthropic key).
    CLOUDFLARE_AI_TOKEN: string;
    // Full Google service-account JSON (as a single string) used to mint an
    // OAuth2 token for the Play Integrity API. Optional when SKIP_ATTESTATION.
    GOOGLE_SERVICE_ACCOUNT_JSON?: string;
  }
}

// eslint-disable-next-line @typescript-eslint/no-empty-object-type
interface Env extends Cloudflare.Env {}

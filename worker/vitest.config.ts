import { cloudflareTest } from "@cloudflare/vitest-plugin";
import { defineConfig } from "vitest/config";

export default defineConfig({
  plugins: [
    cloudflareTest({
      // Test-time miniflare config. Bindings here are test values so tests
      // never touch real credentials. Keep compatibility settings in sync
      // with wrangler.jsonc.
      miniflare: {
        compatibilityDate: "2025-01-15",
        // `enable_nodejs_inspector_module` is test-only: Vitest 5's runner
        // imports `node:inspector`, which this compatibility date doesn't
        // provide by default (it does from 2026-01-29). The Worker never
        // imports it, so production config doesn't need the flag.
        compatibilityFlags: ["nodejs_compat", "enable_nodejs_inspector_module"],
        bindings: {
          SKIP_ATTESTATION: "true",
          CLOUDFLARE_AI_TOKEN: "test-gateway-token",
        },
      },
    }),
  ],
});

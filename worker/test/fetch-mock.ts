import { vi } from "vitest";

// A minimal stand-in for the undici `fetchMock` that `cloudflare:test` used to
// export. @cloudflare/vitest-plugin removed it ("mock globalThis.fetch
// directly"), so this reproduces the strict subset these tests rely on, with
// the same call shape so the tests read as before:
//
//   fetchMock.get(origin).intercept({ path, method, headers?, body? })
//     .reply(status, json, { headers? }).times(n)
//
// Semantics kept from undici's MockAgent:
//   - activate() + disableNetConnect(): any request with no matching
//     interceptor throws (no real network, ever);
//   - each interceptor is consumed once (or `times(n)` times);
//   - assertNoPendingInterceptors() fails if a registered reply was never
//     requested — then clears them, so one failure doesn't cascade.

interface InterceptOptions {
  path: string;
  method?: string;
  /** Exact header values the request must carry (names case-insensitive). */
  headers?: Record<string, string>;
  /** Predicate over the raw request body. */
  body?: (raw: string) => boolean;
}

interface Interceptor {
  origin: string;
  options: InterceptOptions;
  status: number;
  responseBody: string;
  responseHeaders: Record<string, string>;
  remaining: number;
}

const interceptors: Interceptor[] = [];
let active = false;

function label(i: Interceptor): string {
  return `${i.options.method ?? "GET"} ${i.origin}${i.options.path} (${i.remaining} left)`;
}

async function matches(i: Interceptor, req: Request, raw: string) {
  const url = new URL(req.url);
  if (url.origin !== i.origin) return false;
  if (url.pathname + url.search !== i.options.path) return false;
  if ((i.options.method ?? "GET").toUpperCase() !== req.method.toUpperCase()) {
    return false;
  }
  for (const [name, value] of Object.entries(i.options.headers ?? {})) {
    if (req.headers.get(name) !== value) return false;
  }
  if (i.options.body && !i.options.body(raw)) return false;
  return true;
}

async function mockedFetch(
  input: RequestInfo | URL,
  init?: RequestInit,
): Promise<Response> {
  const req = new Request(input, init);
  const raw = req.body ? await req.clone().text() : "";
  for (const i of interceptors) {
    if (i.remaining > 0 && (await matches(i, req, raw))) {
      i.remaining--;
      return new Response(i.responseBody, {
        status: i.status,
        headers: { "content-type": "application/json", ...i.responseHeaders },
      });
    }
  }
  throw new Error(
    `fetchMock: no interceptor matched ${req.method} ${req.url} and net connect is disabled`,
  );
}

export const fetchMock = {
  activate() {
    if (active) return;
    active = true;
    vi.spyOn(globalThis, "fetch").mockImplementation(mockedFetch);
  },
  /** Unmatched requests always throw while active; kept for call-site parity. */
  disableNetConnect() {},
  get(origin: string) {
    return {
      intercept(options: InterceptOptions) {
        return {
          reply(
            status: number,
            body: unknown,
            opts: { headers?: Record<string, string> } = {},
          ) {
            const interceptor: Interceptor = {
              origin,
              options,
              status,
              responseBody: JSON.stringify(body),
              responseHeaders: opts.headers ?? {},
              remaining: 1,
            };
            interceptors.push(interceptor);
            return {
              times(n: number) {
                interceptor.remaining = n;
              },
            };
          },
        };
      },
    };
  },
  assertNoPendingInterceptors() {
    const pending = interceptors.filter((i) => i.remaining > 0);
    interceptors.length = 0;
    if (pending.length > 0) {
      throw new Error(
        `fetchMock: ${pending.length} interceptor(s) never requested:\n` +
          pending.map(label).join("\n"),
      );
    }
  },
};

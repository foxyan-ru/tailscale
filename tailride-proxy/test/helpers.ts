import { createContext } from "../src/context";
import type { AppContext } from "../src/types";

export function makeContext(): AppContext {
  return createContext({
    COINGECKO_API_KEY: "test-key",
    DB_PATH: ":memory:",
    PORT: 0,
    HOST: "127.0.0.1",
  });
}

export function jsonResponse(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json" },
  });
}

export function installFetchMock(
  handler: (url: URL, init?: RequestInit) => Response | Promise<Response>,
): () => void {
  const original = globalThis.fetch;
  globalThis.fetch = (async (input: RequestInfo | URL, init?: RequestInit) => {
    const raw =
      typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
    return handler(new URL(raw), init);
  }) as typeof fetch;
  return () => {
    globalThis.fetch = original;
  };
}

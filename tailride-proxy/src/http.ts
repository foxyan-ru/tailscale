import { ATTRIBUTION, MAX_BODY_BYTES, ONCHAIN_ATTRIBUTION } from "./constants";
import { ApiError, UpstreamError, upstreamErrorFromResponse } from "./errors";

const CORS_HEADERS: Record<string, string> = {
  "access-control-allow-origin": "*",
  "access-control-allow-methods": "GET, POST, OPTIONS",
  "access-control-allow-headers": "content-type",
  "access-control-max-age": "86400",
};

export function withOnchainAttribution<T extends object>(data: T): T & { onchainAttribution: string } {
  return { ...data, onchainAttribution: ONCHAIN_ATTRIBUTION };
}

export function json(
  data: unknown,
  status = 200,
  headers: Record<string, string> = {},
): Response {
  const payload =
    data && typeof data === "object" && !Array.isArray(data)
      ? {
          ...(data as Record<string, unknown>),
          attribution: (data as Record<string, unknown>).attribution ?? ATTRIBUTION,
        }
      : { data, attribution: ATTRIBUTION };

  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      ...CORS_HEADERS,
      ...headers,
    },
  });
}

export function apiError(
  status: number,
  code: string,
  message: string,
  headers: Record<string, string> = {},
): Response {
  return json({ error: { code, message } }, status, headers);
}

export function emptyResponse(status = 204, headers: Record<string, string> = {}): Response {
  return new Response(null, {
    status,
    headers: {
      ...CORS_HEADERS,
      ...headers,
    },
  });
}

export async function readJson(request: Request): Promise<unknown> {
  const contentLength = Number(request.headers.get("content-length") ?? "0");
  if (Number.isFinite(contentLength) && contentLength > MAX_BODY_BYTES) {
    throw new ApiError(413, "body_too_large", `Request body must be at most ${MAX_BODY_BYTES} bytes`);
  }

  const raw = await request.text();
  if (raw.length > MAX_BODY_BYTES) {
    throw new ApiError(413, "body_too_large", `Request body must be at most ${MAX_BODY_BYTES} bytes`);
  }

  if (!raw.trim()) {
    throw new ApiError(400, "invalid_json", "Request body must be valid JSON");
  }

  try {
    return JSON.parse(raw);
  } catch {
    throw new ApiError(400, "invalid_json", "Request body must be valid JSON");
  }
}

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function fetchWithTimeout(input: string, init: RequestInit, timeoutMs: number): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(input, { ...init, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

export async function fetchUpstream(
  url: string,
  init: RequestInit,
  options: { retries?: number; timeoutMs?: number } = {},
): Promise<Response> {
  const retries = options.retries ?? 2;
  const timeoutMs = options.timeoutMs ?? 10_000;
  let lastTimeout = false;

  for (let attempt = 0; attempt <= retries; attempt += 1) {
    let response: Response;
    try {
      response = await fetchWithTimeout(url, init, timeoutMs);
    } catch {
      lastTimeout = true;
      if (attempt === retries) break;
      await sleep(150 * 2 ** attempt + Math.random() * 150);
      continue;
    }

    if (response.ok) return response;

    const body = (await response.text()).slice(0, 2_048);
    const retryable = response.status === 429 || response.status >= 500;
    if (retryable && attempt < retries && response.status !== 501 && response.status !== 505) {
      const retryAfter = response.headers.get("retry-after");
      const parsed = retryAfter ? Number(retryAfter) : Number.NaN;
      const delay = Number.isFinite(parsed)
        ? Math.min(Math.max(parsed * 1_000, 0), 2_000)
        : 150 * 2 ** attempt + Math.random() * 150;
      await sleep(delay);
      continue;
    }

    throw upstreamErrorFromResponse(response.status, body, response.headers.get("retry-after"));
  }

  if (lastTimeout) {
    throw new UpstreamError(504, "upstream_timeout", "Upstream request timed out");
  }

  throw new UpstreamError(502, "upstream_error", "Upstream request failed");
}

const inflight = new Map<string, Promise<unknown>>();

export function coalesce<T>(key: string, loader: () => Promise<T>): Promise<T> {
  const existing = inflight.get(key) as Promise<T> | undefined;
  if (existing) return existing;

  const promise = loader().finally(() => {
    inflight.delete(key);
  });
  inflight.set(key, promise);
  return promise;
}

export function clearInflightForTest(): void {
  inflight.clear();
}

export async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(digest))
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}

export function withHeaders(response: Response, headers: Record<string, string>): Response {
  const next = new Response(response.body, response);
  for (const [key, value] of Object.entries(headers)) next.headers.set(key, value);
  return next;
}

export function todayUtc(now = new Date()): string {
  return now.toISOString().slice(0, 10);
}

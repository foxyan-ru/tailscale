interface MemoryEntry {
  expiresAt: number;
  value: unknown;
}

const memory = new Map<string, MemoryEntry>();
const inflight = new Map<string, Promise<unknown>>();
const CACHE_ORIGIN = "https://tailride-cache.internal/";

function prune(now: number): void {
  for (const [key, entry] of memory) {
    if (entry.expiresAt <= now) memory.delete(key);
  }
  while (memory.size > 500) {
    const oldest = memory.keys().next().value as string | undefined;
    if (oldest === undefined) break;
    memory.delete(oldest);
  }
}

function cacheRequest(key: string): Request {
  return new Request(`${CACHE_ORIGIN}${encodeURIComponent(key)}`, { method: "GET" });
}

function webCache(): Cache | null {
  try {
    if (typeof caches !== "undefined" && caches.default) return caches.default;
  } catch {
    return null;
  }
  return null;
}

export async function cached<T>(
  key: string,
  ttlSeconds: number,
  loader: () => Promise<T>,
  ctx?: ExecutionContext,
): Promise<T> {
  const now = Date.now();
  const entry = memory.get(key);
  if (entry && entry.expiresAt > now) return entry.value as T;
  if (entry) memory.delete(key);

  const pending = inflight.get(key) as Promise<T> | undefined;
  if (pending) return pending;

  const cache = webCache();
  if (cache) {
    try {
      const hit = await cache.match(cacheRequest(key));
      if (hit) {
        const value = (await hit.json()) as T;
        memory.set(key, { value, expiresAt: now + ttlSeconds * 1_000 });
        prune(now);
        return value;
      }
    } catch {
      void 0;
    }
  }

  const promise = loader()
    .then(async (value) => {
      memory.set(key, { value, expiresAt: Date.now() + ttlSeconds * 1_000 });
      prune(Date.now());

      if (cache) {
        const put = cache
          .put(
            cacheRequest(key),
            new Response(JSON.stringify(value), {
              headers: {
                "content-type": "application/json",
                "cache-control": `max-age=${ttlSeconds}`,
              },
            }),
          )
          .catch(() => undefined);
        if (ctx) ctx.waitUntil(put);
        else await put;
      }

      return value;
    })
    .finally(() => {
      inflight.delete(key);
    });

  inflight.set(key, promise);
  return promise;
}

export function clearMemoryCache(): void {
  memory.clear();
  inflight.clear();
}

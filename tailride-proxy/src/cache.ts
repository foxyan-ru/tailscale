interface MemoryEntry {
  expiresAt: number;
  value: unknown;
}

const memory = new Map<string, MemoryEntry>();
const inflight = new Map<string, Promise<unknown>>();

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

export async function cached<T>(key: string, ttlSeconds: number, loader: () => Promise<T>): Promise<T> {
  const now = Date.now();
  const entry = memory.get(key);
  if (entry && entry.expiresAt > now) return entry.value as T;
  if (entry) memory.delete(key);

  const pending = inflight.get(key) as Promise<T> | undefined;
  if (pending) return pending;

  const promise = loader()
    .then((value) => {
      memory.set(key, { value, expiresAt: Date.now() + ttlSeconds * 1_000 });
      prune(Date.now());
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

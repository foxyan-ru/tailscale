import { Database } from "bun:sqlite";
import type { Env } from "../src/types";

class TestD1 {
  private readonly db: Database;

  constructor() {
    this.db = new Database(":memory:");
    this.db.exec(`
      CREATE TABLE rides (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        nonce TEXT NOT NULL UNIQUE,
        course_hash TEXT NOT NULL,
        public_key TEXT NOT NULL,
        survival_bp INTEGER NOT NULL,
        points INTEGER NOT NULL,
        created_at TEXT NOT NULL,
        asset_key TEXT,
        range_code TEXT,
        input_hash TEXT,
        signed_message TEXT,
        signature TEXT
      );
      CREATE INDEX idx_rides_rank ON rides (course_hash, survival_bp DESC, points DESC, created_at ASC, id ASC);
    `);
  }

  prepare(sql: string) {
    const db = this.db;
    let params: unknown[] = [];

    const statement = {
      bind(...values: unknown[]) {
        params = values;
        return statement;
      },
      async first<T>(): Promise<T | null> {
        return db.query(sql).get(...(params as never[])) as T | null;
      },
      async all<T>(): Promise<{ results: T[]; success: true; meta: Record<string, unknown> }> {
        const results = db.query(sql).all(...(params as never[])) as T[];
        return { results, success: true, meta: {} };
      },
      async run(): Promise<{
        results: unknown[];
        success: true;
        meta: { last_row_id: number; changes: number };
      }> {
        const result = db.query(sql).run(...(params as never[]));
        return {
          results: [],
          success: true,
          meta: {
            last_row_id: Number(result.lastInsertRowid),
            changes: Number(result.changes),
          },
        };
      },
    };

    return statement;
  }

  close(): void {
    this.db.close();
  }
}

class TestKV {
  private readonly values = new Map<string, string>();

  async get<T>(key: string, type?: string): Promise<T | null> {
    const value = this.values.get(key);
    if (value === undefined) return null;
    if (type === "json") return JSON.parse(value) as T;
    return value as T;
  }

  async put(
    key: string,
    value: string,
    options?: { expirationTtl?: number },
  ): Promise<void> {
    void options;
    this.values.set(key, value);
  }

  async delete(key: string): Promise<void> {
    this.values.delete(key);
  }
}

export interface TestExecutionContext extends ExecutionContext {
  flush(): Promise<void>;
}

export function makeExecutionContext(): TestExecutionContext {
  const pending: Promise<unknown>[] = [];
  return {
    waitUntil(promise: Promise<unknown>) {
      pending.push(promise);
    },
    passThroughOnException() {
      void 0;
    },
    props: {},
    async flush() {
      await Promise.all(pending);
      pending.length = 0;
    },
  } as unknown as TestExecutionContext;
}

export function makeEnv(): { env: Env; close: () => void } {
  const db = new TestD1();
  const env = {
    COINGECKO_API_KEY: "test-key",
    DB: db as unknown as D1Database,
    DAILY_KV: new TestKV() as unknown as KVNamespace,
  };
  return { env, close: () => db.close() };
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

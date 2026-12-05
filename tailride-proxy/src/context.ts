import { Database } from "bun:sqlite";
import { mkdirSync } from "node:fs";
import { dirname } from "node:path";
import type { AppContext, Env } from "./types";

const SCHEMA = `
CREATE TABLE IF NOT EXISTS rides (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  nonce TEXT NOT NULL UNIQUE,
  course_hash TEXT NOT NULL,
  public_key TEXT NOT NULL,
  survival_bp INTEGER NOT NULL CHECK (survival_bp BETWEEN 0 AND 10000),
  points INTEGER NOT NULL CHECK (points >= 0),
  created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_rides_rank
  ON rides (course_hash, survival_bp DESC, points DESC, created_at ASC, id ASC);

CREATE INDEX IF NOT EXISTS idx_rides_public_key
  ON rides (public_key);

CREATE TABLE IF NOT EXISTS daily_courses (
  date TEXT PRIMARY KEY,
  payload TEXT NOT NULL,
  created_at TEXT NOT NULL
);
`;

export function createContext(env: Env): AppContext {
  if (env.DB_PATH !== ":memory:") {
    mkdirSync(dirname(env.DB_PATH), { recursive: true });
  }

  const db = new Database(env.DB_PATH, { create: true });
  db.exec("PRAGMA journal_mode = WAL;");
  db.exec("PRAGMA foreign_keys = ON;");
  db.exec(SCHEMA);

  return { env, db };
}

export function closeContext(ctx: AppContext): void {
  ctx.db.close();
}

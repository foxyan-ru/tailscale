CREATE TABLE IF NOT EXISTS rides (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  nonce TEXT NOT NULL UNIQUE,
  course_hash TEXT NOT NULL,
  public_key TEXT NOT NULL,
  survival_bp INTEGER NOT NULL,
  points INTEGER NOT NULL,
  created_at TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_rides_nonce ON rides (nonce);
CREATE INDEX IF NOT EXISTS idx_rides_rank ON rides (course_hash, survival_bp DESC, points DESC, created_at ASC, id ASC);

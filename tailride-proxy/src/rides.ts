import bs58 from "bs58";
import { z } from "zod";
import { COURSE_HASH_RE, RIDE_MAX_AGE_SECONDS } from "./constants";
import { ApiError } from "./errors";
import type { Env } from "./types";

const LegacyRideMessageSchema = z
  .object({
    courseHash: z.string().regex(COURSE_HASH_RE),
    survivalBp: z.number().int().min(0).max(10_000),
    points: z.number().int().min(0).max(1_000_000_000),
    issuedAt: z.number().int(),
    nonce: z.string().min(8).max(128),
  })
  .strict();

const RideRequestSchema = z
  .object({
    message: z.string().min(2).max(4_096),
    signature: z.string().min(32).max(128),
    publicKey: z.string().min(32).max(64),
  })
  .strict();

export interface RideMessage {
  courseHash: string;
  survivalBp: number;
  points: number;
  issuedAt: number;
  nonce: string;
  assetKey?: string;
  range?: string;
  inputHash?: string;
}

export type RideRequest = z.infer<typeof RideRequestSchema>;

export function parseRideRequest(raw: unknown): RideRequest {
  const parsed = RideRequestSchema.safeParse(raw);
  if (!parsed.success) {
    throw new ApiError(400, "invalid_request", parsed.error.issues[0]?.message ?? "Invalid ride request");
  }
  return parsed.data;
}

function parseCanonicalRideMessage(raw: string): RideMessage {
  const parts = raw.split("|");
  if (parts.length !== 8 || parts[0] !== "tailride:v1") {
    throw new ApiError(400, "invalid_message", "Ride message must use the Tailride v1 signing format");
  }

  const [, courseHash, assetKey, range, survivalRaw, inputHash, nonce, issuedAtRaw] = parts;
  if (!COURSE_HASH_RE.test(courseHash ?? "")) {
    throw new ApiError(400, "invalid_message", "courseHash must be a 64-character hex hash");
  }
  if (!assetKey || assetKey.trim() !== assetKey || assetKey.length > 256) {
    throw new ApiError(400, "invalid_message", "assetKey is invalid");
  }
  if (!["7d", "30d", "90d", "1y", "max"].includes(range ?? "")) {
    throw new ApiError(400, "invalid_message", "range is invalid");
  }
  if (!/^(0|[1-9][0-9]{0,4})$/.test(survivalRaw ?? "")) {
    throw new ApiError(400, "invalid_message", "survivalBasisPoints must be an integer");
  }
  const survivalBp = Number(survivalRaw);
  if (survivalBp < 0 || survivalBp > 10_000) {
    throw new ApiError(400, "invalid_message", "survivalBasisPoints is out of range");
  }
  if (!/^[a-f0-9]{64}$/i.test(inputHash ?? "")) {
    throw new ApiError(400, "invalid_message", "inputHash must be a 64-character hex hash");
  }
  if (!/^[a-f0-9]{32}$/.test(nonce ?? "")) {
    throw new ApiError(400, "invalid_message", "nonce must contain 16 random bytes as lowercase hex");
  }
  if (!/^[1-9][0-9]{0,11}$/.test(issuedAtRaw ?? "")) {
    throw new ApiError(400, "invalid_message", "issuedAtUnix must be a positive integer");
  }

  // The signed v1 message carries survival, but deliberately no unsigned client score.
  // Use its signed survival basis points as the deterministic leaderboard tiebreaker.
  return {
    courseHash: courseHash!.toLowerCase(),
    survivalBp,
    points: survivalBp,
    issuedAt: Number(issuedAtRaw),
    nonce: nonce!,
    assetKey,
    range,
    inputHash: inputHash!.toLowerCase(),
  };
}

function parseRideMessage(raw: string): RideMessage {
  if (raw.startsWith("tailride:v1|")) return parseCanonicalRideMessage(raw);

  let decoded: unknown;
  try {
    decoded = JSON.parse(raw);
  } catch {
    throw new ApiError(400, "invalid_message", "Ride message must be valid Tailride v1 text or legacy JSON");
  }

  const legacy = LegacyRideMessageSchema.safeParse(decoded);
  if (!legacy.success) {
    throw new ApiError(400, "invalid_message", legacy.error.issues[0]?.message ?? "Invalid ride message");
  }
  return legacy.data;
}

function decodeBase58(value: string, label: string): Uint8Array {
  try {
    return bs58.decode(value);
  } catch {
    throw new ApiError(400, "invalid_signature", label + " must be base58 encoded");
  }
}

export async function verifyRide(
  request: RideRequest,
  now = Date.now(),
): Promise<{ message: RideMessage; publicKey: string }> {
  const message = parseRideMessage(request.message);

  const signature = decodeBase58(request.signature, "signature");
  const publicKey = decodeBase58(request.publicKey, "publicKey");
  if (signature.length !== 64) {
    throw new ApiError(400, "invalid_signature", "Signature must be 64 bytes");
  }
  if (publicKey.length !== 32) {
    throw new ApiError(400, "invalid_public_key", "Public key must be 32 bytes");
  }

  let verified = false;
  try {
    const key = await crypto.subtle.importKey(
      "raw",
      publicKey as BufferSource,
      { name: "Ed25519" },
      false,
      ["verify"],
    );
    verified = await crypto.subtle.verify(
      { name: "Ed25519" },
      key,
      signature as BufferSource,
      new TextEncoder().encode(request.message),
    );
  } catch {
    verified = false;
  }

  if (!verified) {
    throw new ApiError(400, "invalid_signature", "Ride signature is invalid");
  }

  const nowSeconds = Math.floor(now / 1_000);
  if (Math.abs(nowSeconds - message.issuedAt) > RIDE_MAX_AGE_SECONDS) {
    throw new ApiError(400, "stale_ride", "issuedAt must be within " + RIDE_MAX_AGE_SECONDS + " seconds of now");
  }

  return { message, publicKey: request.publicKey };
}

function isUniqueViolation(error: unknown): boolean {
  const text = error instanceof Error ? error.message : String(error);
  return /unique|constraint/i.test(text);
}

export async function submitRide(
  env: Env,
  raw: unknown,
  now = Date.now(),
): Promise<{ ok: true; rank: number }> {
  const request = parseRideRequest(raw);
  const { message, publicKey } = await verifyRide(request, now);
  const courseHash = message.courseHash.toLowerCase();
  const createdAt = new Date(now).toISOString();

  let id: number;
  try {
    const inserted = await env.DB.prepare(
      \`INSERT INTO rides (nonce, course_hash, public_key, survival_bp, points, created_at)
       VALUES (?, ?, ?, ?, ?, ?)\`,
    )
      .bind(message.nonce, courseHash, publicKey, message.survivalBp, message.points, createdAt)
      .run();
    id = Number(inserted.meta.last_row_id);
  } catch (error) {
    if (isUniqueViolation(error)) {
      throw new ApiError(409, "duplicate_nonce", "This ride nonce has already been submitted");
    }
    throw error;
  }

  if (!Number.isFinite(id) || id <= 0) {
    throw new ApiError(500, "insert_failed", "Unable to store ride");
  }

  const rankRow = await env.DB.prepare(
    \`SELECT COUNT(*) + 1 AS rank
     FROM rides
     WHERE course_hash = ?
       AND (
         survival_bp > ?
         OR (survival_bp = ? AND points > ?)
         OR (survival_bp = ? AND points = ? AND (created_at < ? OR (created_at = ? AND id < ?)))
       )\`,
  )
    .bind(
      courseHash,
      message.survivalBp,
      message.survivalBp,
      message.points,
      message.survivalBp,
      message.points,
      createdAt,
      createdAt,
      id,
    )
    .first<{ rank: number }>();

  return { ok: true, rank: Number(rankRow?.rank ?? 1) };
}

interface LeaderboardRow {
  public_key: string;
  survival_bp: number;
  points: number;
  created_at: string;
  sealed_count: number;
}

export async function getLeaderboard(
  env: Env,
  courseHash: string,
): Promise<{
  course: string;
  count: number;
  rides: Array<{
    rank: number;
    publicKey: string;
    survivalBp: number;
    points: number;
    createdAt: string;
    isGoldenRider: boolean;
  }>;
}> {
  if (!COURSE_HASH_RE.test(courseHash)) {
    throw new ApiError(400, "invalid_course", "course must be a 64-character hex hash");
  }

  const normalized = courseHash.toLowerCase();
  const rows = await env.DB.prepare(
    \`SELECT public_key, survival_bp, points, created_at,
       (SELECT COUNT(*) FROM rides AS all_rides WHERE all_rides.public_key = rides.public_key) AS sealed_count
     FROM rides
     WHERE course_hash = ?
     ORDER BY survival_bp DESC, points DESC, created_at ASC, id ASC
     LIMIT 50\`,
  )
    .bind(normalized)
    .all<LeaderboardRow>();

  const results = rows.results ?? [];

  return {
    course: normalized,
    count: results.length,
    rides: results.map((row, index) => ({
      rank: index + 1,
      publicKey: row.public_key,
      survivalBp: row.survival_bp,
      points: row.points,
      createdAt: row.created_at,
      isGoldenRider: row.sealed_count >= 5,
    })),
  };
}

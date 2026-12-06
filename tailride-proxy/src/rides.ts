import bs58 from "bs58";
import { z } from "zod";
import { COURSE_HASH_RE, RANGES, RIDE_MAX_AGE_SECONDS } from "./constants";
import { ApiError } from "./errors";
import type { Env } from "./types";

const RideMessageSchema = z
  .object({
    courseHash: z.string().regex(COURSE_HASH_RE),
    assetKey: z.string().min(1).max(256).refine((value) => !value.includes("|")),
    range: z.enum(RANGES),
    survivalBp: z.number().int().min(0).max(10_000),
    inputHash: z.string().min(1).max(256).refine((value) => !value.includes("|")),
    nonce: z.string().regex(/^[0-9a-f]{32}$/),
    issuedAt: z.number().int().positive(),
  })
  .strict();

const RideRequestSchema = z
  .object({
    message: z.string().min(2).max(4_096),
    signature: z.string().min(32).max(128),
    publicKey: z.string().min(32).max(64),
  })
  .strict();

export type RideMessage = z.infer<typeof RideMessageSchema>;
export type RideRequest = z.infer<typeof RideRequestSchema>;

export function parseRideRequest(raw: unknown): RideRequest {
  const parsed = RideRequestSchema.safeParse(raw);
  if (!parsed.success) {
    throw new ApiError(400, "invalid_request", parsed.error.issues[0]?.message ?? "Invalid ride request");
  }
  return parsed.data;
}

/** Parse the exact UTF-8 message that the Android wallet signs. No JSON re-serialization occurs. */
export function parseRideMessage(message: string): RideMessage {
  const parts = message.split("|");
  if (parts.length !== 8 || parts[0] !== "tailride:v1") {
    throw new ApiError(400, "invalid_message", "Ride message must use the canonical tailride:v1 format");
  }

  const [, courseHash, assetKey, range, survivalRaw, inputHash, nonce, issuedAtRaw] = parts;
  if (!/^(0|[1-9][0-9]*)$/.test(survivalRaw ?? "") ||
      !/^(0|[1-9][0-9]*)$/.test(issuedAtRaw ?? "")) {
    throw new ApiError(400, "invalid_message", "Survival basis points and issuedAt must be canonical integers");
  }

  const parsed = RideMessageSchema.safeParse({
    courseHash,
    assetKey,
    range,
    survivalBp: Number(survivalRaw),
    inputHash,
    nonce,
    issuedAt: Number(issuedAtRaw),
  });
  if (!parsed.success) {
    throw new ApiError(400, "invalid_message", parsed.error.issues[0]?.message ?? "Invalid ride message");
  }
  return parsed.data;
}

function decodeBase58(value: string, label: string): Uint8Array {
  try {
    return bs58.decode(value);
  } catch {
    throw new ApiError(400, "invalid_signature", `${label} must be base58 encoded`);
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
    throw new ApiError(400, "stale_ride", `issuedAt must be within ${RIDE_MAX_AGE_SECONDS} seconds of now`);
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
      `INSERT INTO rides (
         nonce, course_hash, public_key, survival_bp, points, created_at,
         asset_key, range_code, input_hash, signed_message, signature
       ) VALUES (?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?)`,
    )
      .bind(
        message.nonce,
        courseHash,
        publicKey,
        message.survivalBp,
        createdAt,
        message.assetKey,
        message.range,
        message.inputHash,
        request.message,
        request.signature,
      )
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
    `SELECT COUNT(*) + 1 AS rank
     FROM rides
     WHERE course_hash = ?
       AND (
         survival_bp > ?
         OR (survival_bp = ? AND points > 0)
         OR (survival_bp = ? AND points = 0 AND (created_at < ? OR (created_at = ? AND id < ?)))
       )`,
  )
    .bind(
      courseHash,
      message.survivalBp,
      message.survivalBp,
      message.survivalBp,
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
}

export async function getLeaderboard(
  env: Env,
  courseHash: string,
): Promise<{
  course: string;
  count: number;
  rides: Array<{ rank: number; publicKey: string; survivalBp: number; points: number; createdAt: string }>;
}> {
  if (!COURSE_HASH_RE.test(courseHash)) {
    throw new ApiError(400, "invalid_course", "course must be a 64-character hex hash");
  }

  const normalized = courseHash.toLowerCase();
  const rows = await env.DB.prepare(
    `SELECT public_key, survival_bp, points, created_at
     FROM rides
     WHERE course_hash = ?
     ORDER BY survival_bp DESC, points DESC, created_at ASC, id ASC
     LIMIT 50`,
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
    })),
  };
}

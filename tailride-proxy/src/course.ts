import { cached } from "./cache";
import {
  COURSE_TTL_SECONDS,
  CURATED_KEYS,
  DAILY_RANGE,
  DAILY_TTL_SECONDS,
  MAX_CANDLES,
  classifyCoin,
  type Kind,
  type Range,
} from "./constants";
import { ApiError } from "./errors";
import { getMarketChart, getMarkets, getOhlc } from "./coingecko";
import { sha256Hex } from "./http";
import {
  getHoldersChart,
  getLiquidityEvents,
  getPoolOhlcv,
  getTokenInfo,
  getTokenPools,
  getTopHolders,
  selectTopPool,
  trendingCandidates,
} from "./onchain";
import type { AppContext, Candle, CourseResponse, Env, VolumePoint } from "./types";

interface ParsedKey {
  key: string;
  kind: "coin" | "onchain";
  id: string;
}

function numeric(value: string | number | null | undefined): number | null {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

export function parseCourseKey(key: string): ParsedKey {
  if (key.startsWith("coin:")) {
    const id = key.slice("coin:".length);
    if (!/^[a-z0-9][a-z0-9-]{0,127}$/.test(id)) {
      throw new ApiError(400, "invalid_key", "Coin key must be coin:<coingecko-id>");
    }
    return { key, kind: "coin", id };
  }

  if (key.startsWith("onchain:solana:")) {
    const id = key.slice("onchain:solana:".length);
    if (!/^[1-9A-HJ-NP-Za-km-z]{32,44}$/.test(id)) {
      throw new ApiError(400, "invalid_key", "Onchain key must be onchain:solana:<mint>");
    }
    return { key, kind: "onchain", id };
  }

  throw new ApiError(400, "invalid_key", "Key must be coin:<id> or onchain:solana:<mint>");
}

function downsample<T>(values: T[], max: number): T[] {
  if (values.length <= max) return values;
  if (max <= 1) return values.slice(0, max);
  const result: T[] = [];
  for (let index = 0; index < max; index += 1) {
    const position = Math.round((index * (values.length - 1)) / (max - 1));
    result.push(values[position]!);
  }
  return result;
}

function normalizeCandles(rows: Array<[number, number, number, number, number]>): Candle[] {
  const candles: Candle[] = [];
  for (const row of rows) {
    if (!Array.isArray(row) || row.length < 5) continue;
    const [timestamp, open, high, low, close] = row.map(Number) as [
      number,
      number,
      number,
      number,
      number,
    ];
    if (![timestamp, open, high, low, close].every((value) => Number.isFinite(value))) continue;
    if (open < 0 || high < 0 || low < 0 || close < 0) continue;
    candles.push([timestamp, open, high, low, close]);
  }
  candles.sort((a, b) => a[0] - b[0]);
  return downsample(candles, MAX_CANDLES);
}

function synthesizeCandles(prices: Array<[number, number]>): Candle[] {
  const candles: Candle[] = [];
  for (const [timestamp, price] of prices) {
    const value = Number(price);
    if (!Number.isFinite(timestamp) || !Number.isFinite(value) || value < 0) continue;
    candles.push([timestamp, value, value, value, value]);
  }
  candles.sort((a, b) => a[0] - b[0]);
  return downsample(candles, MAX_CANDLES);
}

function normalizeVolumes(volumes: VolumePoint[]): VolumePoint[] {
  const points: VolumePoint[] = [];
  for (const [timestamp, volume] of volumes) {
    if (!Number.isFinite(timestamp) || !Number.isFinite(volume) || volume < 0) continue;
    points.push([timestamp, volume]);
  }
  points.sort((a, b) => a[0] - b[0]);
  return downsample(points, MAX_CANDLES);
}

function change24h(candles: Candle[]): number | null {
  if (candles.length < 2) return null;
  const last = candles[candles.length - 1]!;
  const cutoff = last[0] - 86_400_000;
  let past: Candle | null = null;
  for (const candle of candles) {
    if (candle[0] <= cutoff) past = candle;
    else break;
  }
  if (!past || past[4] <= 0) return null;
  return ((last[4] - past[4]) / past[4]) * 100;
}

async function buildCoinCourse(
  env: Env,
  id: string,
  range: Range,
  courseHash: string,
): Promise<CourseResponse> {
  const [markets, chart, ohlc] = await Promise.all([
    getMarkets(env, [id]).catch(() => []),
    getMarketChart(env, id, range),
    getOhlc(env, id, range),
  ]);

  const market = markets.find((item) => item.id === id);
  const prices = (chart.prices ?? []).filter(
    (price): price is [number, number] => Array.isArray(price) && price.length >= 2,
  );
  const ohlcCandles = normalizeCandles(ohlc);
  const candles = ohlcCandles.length ? ohlcCandles : synthesizeCandles(prices);

  if (!candles.length) {
    throw new ApiError(404, "no_price_data", "No price data is available for this coin");
  }

  const volumes = normalizeVolumes(chart.total_volumes ?? []);
  const lastPrice = candles[candles.length - 1]![4];
  const meta: Record<string, unknown> = {
    name: market?.name ?? id,
    symbol: (market?.symbol ?? id).toUpperCase(),
    imageUrl: market?.image ?? null,
    priceUsd: numeric(market?.current_price) ?? lastPrice,
    change24h: numeric(market?.price_change_percentage_24h) ?? change24h(candles),
    marketCapUsd: numeric(market?.market_cap),
    volume24hUsd: numeric(market?.total_volume) ?? volumes.at(-1)?.[1] ?? null,
    marketCapRank: numeric(market?.market_cap_rank),
    candleQuality: ohlcCandles.length ? "ohlc" : "synthetic",
    candleCount: candles.length,
  };

  return {
    key: `coin:${id}`,
    kind: classifyCoin(id, market?.name ?? id) as Kind,
    range,
    courseHash,
    currency: "usd",
    candles,
    volumes,
    meta,
    generatedAt: new Date().toISOString(),
  };
}

async function buildOnchainCourse(
  env: Env,
  mint: string,
  range: Range,
  courseHash: string,
): Promise<CourseResponse> {
  const [info, pools] = await Promise.all([
    getTokenInfo(env, mint).catch(() => null),
    getTokenPools(env, mint),
  ]);

  const pool = selectTopPool(pools);
  if (!pool) {
    throw new ApiError(404, "no_pool", "No onchain liquidity pool is available for this token");
  }

  const [ohlcv, holders, holdersChart, liquidityEvents] = await Promise.all([
    getPoolOhlcv(env, pool.attributes.address, range),
    getTopHolders(env, mint),
    getHoldersChart(env, mint, range),
    getLiquidityEvents(env, pool.attributes.address),
  ]);

  if (!ohlcv.candles.length) {
    throw new ApiError(404, "no_price_data", "No pool price data is available for this token");
  }

  const kind: Kind = info?.categories?.includes("Tokenized Stocks")
    ? "stock"
    : classifyCoin(mint, info?.name ?? pool.attributes.name);

  const meta: Record<string, unknown> = {
    name: info?.name ?? ohlcv.base?.name ?? pool.attributes.name,
    symbol: (info?.symbol ?? ohlcv.base?.symbol ?? pool.attributes.name.split("/")[0] ?? mint).trim(),
    imageUrl: info?.image_url ?? null,
    priceUsd: numeric(pool.attributes.base_token_price_usd) ?? ohlcv.candles.at(-1)?.[4] ?? null,
    change24h: numeric(pool.attributes.price_change_percentage?.h24),
    marketCapUsd: numeric(pool.attributes.market_cap_usd),
    fdvUsd: numeric(pool.attributes.fdv_usd),
    reserveUsd: numeric(pool.attributes.reserve_in_usd),
    volume24hUsd: numeric(pool.attributes.volume_usd?.h24),
    gtScore: numeric(info?.gt_score),
    gtVerified: info?.gt_verified ?? null,
    categories: info?.categories ?? [],
    candleQuality: "ohlc",
    candleCount: ohlcv.candles.length,
    pool: {
      address: pool.attributes.address,
      name: pool.attributes.name,
      dex: pool.relationships?.dex?.data?.id ?? null,
      reserveUsd: numeric(pool.attributes.reserve_in_usd),
      volume24hUsd: numeric(pool.attributes.volume_usd?.h24),
      priceChange24h: numeric(pool.attributes.price_change_percentage?.h24),
    },
    security: {
      isHoneypot: info?.is_honeypot ?? null,
      isNsfw: info?.is_nsfw ?? null,
      mintAuthority: info?.mint_authority ?? null,
      freezeAuthority: info?.freeze_authority ?? null,
      developerAddress: info?.developer_address ?? null,
      developerHoldingPercentage: numeric(info?.developer_holding_percentage),
    },
    tokenHolders: {
      count: info?.holders?.count ?? null,
      distributionPercentage: info?.holders?.distribution_percentage ?? null,
      lastUpdated: info?.holders?.last_updated ?? null,
    },
    topHolders: holders,
    holdersChart,
    liquidityEvents,
  };

  return {
    key: `onchain:solana:${mint}`,
    kind,
    range,
    courseHash,
    currency: "usd",
    candles: ohlcv.candles,
    volumes: ohlcv.volumes,
    meta,
    generatedAt: new Date().toISOString(),
    onchain: true,
  };
}

async function buildCourseUncached(
  env: Env,
  key: string,
  range: Range,
  hashOverride?: string,
): Promise<CourseResponse> {
  const parsed = parseCourseKey(key);
  const courseHash = hashOverride ?? (await sha256Hex(`${parsed.key}|${range}`));

  if (parsed.kind === "coin") {
    return buildCoinCourse(env, parsed.id, range, courseHash);
  }
  return buildOnchainCourse(env, parsed.id, range, courseHash);
}

export function buildCourse(env: Env, key: string, range: Range): Promise<CourseResponse> {
  const cacheKey = `course:${key}:${range}`;
  return cached(cacheKey, COURSE_TTL_SECONDS, () => buildCourseUncached(env, key, range));
}

function seedFromString(value: string): number {
  let hash = 2_166_136_261;
  for (let index = 0; index < value.length; index += 1) {
    hash ^= value.charCodeAt(index);
    hash = Math.imul(hash, 16_777_619);
  }
  return hash >>> 0;
}

function mulberry32(seed: number): () => number {
  let state = seed;
  return () => {
    state |= 0;
    state = (state + 0x6d2b79f5) | 0;
    let value = Math.imul(state ^ (state >>> 15), 1 | state);
    value = (value + Math.imul(value ^ (value >>> 7), 61 | value)) ^ value;
    return ((value ^ (value >>> 14)) >>> 0) / 4_294_967_296;
  };
}

export function pickDailyIndex(date: string, candidates: string[]): number {
  if (!candidates.length) return -1;
  const random = mulberry32(seedFromString(date));
  return Math.floor(random() * candidates.length);
}

export async function buildDailyCourse(env: Env, date: string): Promise<CourseResponse> {
  const trending = await trendingCandidates(env);
  const candidates = [...CURATED_KEYS, ...trending.map((candidate) => candidate.key)];
  const start = pickDailyIndex(date, candidates);
  if (start < 0) {
    throw new ApiError(500, "daily_unavailable", "No daily candidates are available");
  }

  const hash = await sha256Hex(`daily:${date}`);
  let lastError: unknown = null;

  for (let offset = 0; offset < Math.min(candidates.length, 8); offset += 1) {
    const key = candidates[(start + offset) % candidates.length]!;
    try {
      const course = await buildCourseUncached(env, key, DAILY_RANGE, hash);
      return {
        ...course,
        courseHash: hash,
        date,
        daily: true,
        mystery: true,
      };
    } catch (error) {
      lastError = error;
    }
  }

  throw lastError instanceof ApiError
    ? lastError
    : new ApiError(500, "daily_unavailable", "Unable to build the daily course");
}

interface DailyRow {
  payload: string;
}

function readDaily(ctx: AppContext, date: string): CourseResponse | null {
  const row = ctx.db
    .prepare("SELECT payload FROM daily_courses WHERE date = ?")
    .get(date) as DailyRow | null;
  if (!row) return null;
  try {
    const parsed = JSON.parse(row.payload) as CourseResponse;
    return parsed && typeof parsed === "object" ? parsed : null;
  } catch {
    return null;
  }
}

function writeDaily(ctx: AppContext, date: string, course: CourseResponse): void {
  const cutoff = new Date(Date.now() - DAILY_TTL_SECONDS * 1_000).toISOString();
  ctx.db.prepare("DELETE FROM daily_courses WHERE created_at < ?").run(cutoff);
  ctx.db
    .prepare(
      `INSERT INTO daily_courses (date, payload, created_at)
       VALUES (?, ?, ?)
       ON CONFLICT(date) DO UPDATE SET payload = excluded.payload, created_at = excluded.created_at`,
    )
    .run(date, JSON.stringify(course), new Date().toISOString());
}

export async function getDailyCourse(
  env: Env,
  ctx: AppContext,
  date: string,
): Promise<CourseResponse> {
  const stored = readDaily(ctx, date);
  if (stored) return stored;

  const course = await buildDailyCourse(env, date);
  writeDaily(ctx, date, course);
  return course;
}

export async function precomputeDaily(
  env: Env,
  ctx: AppContext,
  date: string,
): Promise<CourseResponse> {
  const course = await buildDailyCourse(env, date);
  writeDaily(ctx, date, course);
  return course;
}

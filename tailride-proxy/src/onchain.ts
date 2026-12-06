import { cached } from "./cache";
import {
  BASE58_RE,
  DAILY_MAX_TRENDING,
  ONCHAIN_HOLDERS_TTL_SECONDS,
  ONCHAIN_INFO_TTL_SECONDS,
  ONCHAIN_POOLS_TTL_SECONDS,
  ONCHAIN_TRENDING_TTL_SECONDS,
  PRICE_TTL_SECONDS,
  SEARCH_TTL_SECONDS,
  SOLANA_NETWORK,
  SOL_MINT,
  USDC_MINT,
  type Range,
} from "./constants";
import { ApiError, UpstreamError } from "./errors";
import { cgCached, cgFetch } from "./coingecko";
import type {
  Env,
  OnchainHolder,
  OnchainPool,
  OnchainTokenInfo,
  PriceResponse,
  VolumePoint,
} from "./types";

interface ListResponse<T> {
  data: T[];
}

interface HolderResponse {
  data: {
    attributes: {
      holders: OnchainHolder[];
    };
  };
}

interface HoldersChartResponse {
  data: {
    attributes: {
      token_holders_list: Array<[string, number]>;
    };
  };
}

interface OhlcvResponse {
  data: {
    attributes: {
      ohlcv_list: Array<[number, number, number, number, number, number]>;
    };
  };
  meta?: {
    base?: { name?: string; symbol?: string; address?: string };
    quote?: { name?: string; symbol?: string; address?: string };
  };
}

interface LiquidityEventsResponse {
  data: Array<{
    id: string;
    type: string;
    attributes: Record<string, unknown>;
  }>;
}

function onchainPath(path: string): string {
  return `/onchain/networks/${SOLANA_NETWORK}${path}`;
}

function mintFromRelationship(id: string | undefined): string | null {
  if (!id) return null;
  const prefix = `${SOLANA_NETWORK}_`;
  return id.startsWith(prefix) ? id.slice(prefix.length) : null;
}

function numeric(value: string | number | null | undefined): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : 0;
}

export function poolMint(pool: OnchainPool): string | null {
  return mintFromRelationship(pool.relationships?.base_token?.data?.id);
}

export async function searchSolanaPools(
  env: Env,
  ctx: ExecutionContext,
  query: string,
): Promise<OnchainPool[]> {
  const response = await cached(
    `cg:onchain:search:${query.toLowerCase()}`,
    SEARCH_TTL_SECONDS,
    () =>
      cgFetch<ListResponse<OnchainPool>>(env, "/onchain/search/pools", {
        query,
        network: SOLANA_NETWORK,
      }),
    ctx,
  );
  return response.data ?? [];
}

export function getTrendingSolanaPools(
  env: Env,
  ctx: ExecutionContext,
): Promise<OnchainPool[]> {
  return cached(
    "cg:onchain:trending:solana",
    ONCHAIN_TRENDING_TTL_SECONDS,
    async () => {
      const response = await cgFetch<ListResponse<OnchainPool>>(
        env,
        `/onchain/networks/${SOLANA_NETWORK}/trending_pools`,
        { duration: "24h", page: 1 },
      );
      return response.data ?? [];
    },
    ctx,
  );
}

export async function trendingCandidates(
  env: Env,
  ctx: ExecutionContext,
): Promise<Array<{ key: string; name: string; mint: string }>> {
  try {
    const pools = await getTrendingSolanaPools(env, ctx);
    const seen = new Set<string>();
    const candidates: Array<{ key: string; name: string; mint: string }> = [];

    for (const pool of pools) {
      const mint = poolMint(pool);
      if (!mint || seen.has(mint) || mint === SOL_MINT || mint === USDC_MINT) continue;
      seen.add(mint);
      candidates.push({
        key: `onchain:${SOLANA_NETWORK}:${mint}`,
        name: pool.attributes.name,
        mint,
      });
      if (candidates.length >= DAILY_MAX_TRENDING) break;
    }

    return candidates;
  } catch {
    return [];
  }
}

interface OnchainSimplePriceResponse {
  data?: {
    attributes?: {
      token_prices?: Record<string, string>;
      last_trade_timestamp?: Record<string, string>;
    };
  };
}

function isoFromMilliseconds(value: number): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? new Date().toISOString() : date.toISOString();
}

function asOfFromValue(value: unknown): string {
  const text = String(value ?? "").trim();
  const seconds = Number(text);
  if (Number.isFinite(seconds) && seconds > 0) {
    return isoFromMilliseconds(seconds * 1_000);
  }
  const parsed = Date.parse(text);
  return Number.isFinite(parsed) ? isoFromMilliseconds(parsed) : new Date().toISOString();
}

export async function getOnchainPrice(
  env: Env,
  ctx: ExecutionContext,
  mint: string,
): Promise<PriceResponse | null> {
  const response = await cgCached<OnchainSimplePriceResponse>(
    env,
    ctx,
    \`/onchain/simple/networks/\${SOLANA_NETWORK}/token_price/\${mint}\`,
    { mcap_fdv_fallback: "true", include_inactive_source: "true" },
    PRICE_TTL_SECONDS,
  );

  const attributes = response.data?.attributes;
  const prices = attributes?.token_prices ?? {};
  const rawPrice =
    prices[mint] ??
    Object.entries(prices).find(([address]) => address.toLowerCase() === mint.toLowerCase())?.[1];
  const price = Number(rawPrice);
  if (!Number.isFinite(price) || price <= 0) return null;

  const timestamps = attributes?.last_trade_timestamp ?? {};
  const rawTimestamp =
    timestamps[mint] ??
    Object.entries(timestamps).find(([address]) => address.toLowerCase() === mint.toLowerCase())?.[1];

  return {
    priceUsd: price,
    asOf: asOfFromValue(rawTimestamp),
  };
}

export async function getTokenPools(
  env: Env,
  ctx: ExecutionContext,
  mint: string,
): Promise<OnchainPool[]> {
  const response = await cached(
    `cg:onchain:pools:${mint}`,
    ONCHAIN_POOLS_TTL_SECONDS,
    () =>
      cgFetch<ListResponse<OnchainPool>>(env, onchainPath(`/tokens/${mint}/pools`), {
        page: 1,
      }),
    ctx,
  );
  return response.data ?? [];
}

export function selectTopPool(pools: OnchainPool[]): OnchainPool | null {
  if (!pools.length) return null;
  return [...pools].sort((a, b) => {
    const reserveDiff = numeric(b.attributes.reserve_in_usd) - numeric(a.attributes.reserve_in_usd);
    if (reserveDiff !== 0) return reserveDiff;
    return numeric(b.attributes.volume_usd?.h24) - numeric(a.attributes.volume_usd?.h24);
  })[0]!;
}

export async function getTokenInfo(
  env: Env,
  ctx: ExecutionContext,
  mint: string,
): Promise<OnchainTokenInfo | null> {
  const response = await cached(
    `cg:onchain:info:${mint}`,
    ONCHAIN_INFO_TTL_SECONDS,
    () =>
      cgFetch<ListResponse<OnchainTokenInfo & { type?: string }>>(
        env,
        onchainPath(`/tokens/${mint}/info`),
      ),
    ctx,
  );

  const match = response.data?.find((item) => item.address === mint);
  return match ?? null;
}

export async function getTopHolders(
  env: Env,
  ctx: ExecutionContext,
  mint: string,
): Promise<OnchainHolder[] | null> {
  try {
    const response = await cached(
      `cg:onchain:top_holders:${mint}`,
      ONCHAIN_HOLDERS_TTL_SECONDS,
      () => cgFetch<HolderResponse>(env, onchainPath(`/tokens/${mint}/top_holders`)),
      ctx,
    );
    return response.data?.attributes?.holders ?? null;
  } catch {
    return null;
  }
}

export async function getHoldersChart(
  env: Env,
  ctx: ExecutionContext,
  mint: string,
  range: Range,
): Promise<Array<[number, number]> | null> {
  const days = range === "7d" || range === "30d" || range === "90d" ? "30" : "max";
  try {
    const response = await cached(
      `cg:onchain:holders_chart:${mint}:${days}`,
      ONCHAIN_HOLDERS_TTL_SECONDS,
      () =>
        cgFetch<HoldersChartResponse>(env, onchainPath(`/tokens/${mint}/holders_chart`), {
          days,
        }),
      ctx,
    );
    const list = response.data?.attributes?.token_holders_list ?? [];
    return list
      .map(([timestamp, count]) => [Date.parse(timestamp), Number(count)] as [number, number])
      .filter(([timestamp, count]) => Number.isFinite(timestamp) && Number.isFinite(count));
  } catch {
    return null;
  }
}

export async function getLiquidityEvents(
  env: Env,
  ctx: ExecutionContext,
  poolAddress: string,
): Promise<LiquidityEventsResponse["data"] | null> {
  try {
    const response = await cached(
      `cg:onchain:liquidity_events:${poolAddress}`,
      300,
      () =>
        cgFetch<LiquidityEventsResponse>(
          env,
          onchainPath(`/pools/${poolAddress}/liquidity_events`),
          { per_page: 50 },
        ),
      ctx,
    );
    return response.data ?? [];
  } catch (error) {
    if (error instanceof UpstreamError && (error.status === 400 || error.status === 404)) return null;
    return null;
  }
}

export interface PoolOhlcv {
  candles: Array<[number, number, number, number, number]>;
  volumes: VolumePoint[];
  base?: { name?: string; symbol?: string; address?: string };
  quote?: { name?: string; symbol?: string; address?: string };
}

function ohlcvParams(range: Range): { timeframe: string; aggregate: string; limit: number } {
  switch (range) {
    case "7d":
      return { timeframe: "hour", aggregate: "1", limit: 1000 };
    case "30d":
      return { timeframe: "hour", aggregate: "1", limit: 1000 };
    case "90d":
      return { timeframe: "day", aggregate: "1", limit: 1000 };
    case "1y":
      return { timeframe: "day", aggregate: "1", limit: 1000 };
    case "max":
      return { timeframe: "day", aggregate: "1", limit: 1000 };
  }
}

export async function getPoolOhlcv(
  env: Env,
  ctx: ExecutionContext,
  poolAddress: string,
  range: Range,
): Promise<PoolOhlcv> {
  const params = ohlcvParams(range);
  const response = await cached(
    `cg:onchain:ohlcv:${poolAddress}:${range}`,
    ONCHAIN_POOLS_TTL_SECONDS,
    () =>
      cgFetch<OhlcvResponse>(env, onchainPath(`/pools/${poolAddress}/ohlcv/${params.timeframe}`), {
        aggregate: params.aggregate,
        limit: params.limit,
        currency: "usd",
        token: "base",
      }),
    ctx,
  );

  const rows = [...(response.data?.attributes?.ohlcv_list ?? [])].sort((a, b) => a[0] - b[0]);
  const candles: Array<[number, number, number, number, number]> = [];
  const volumes: VolumePoint[] = [];

  for (const [timestamp, open, high, low, close, volume] of rows) {
    const values = [open, high, low, close, volume];
    if (!values.every((value) => Number.isFinite(Number(value)))) continue;
    candles.push([timestamp * 1_000, Number(open), Number(high), Number(low), Number(close)]);
    volumes.push([timestamp * 1_000, Number(volume)]);
  }

  return {
    candles,
    volumes,
    base: response.meta?.base,
    quote: response.meta?.quote,
  };
}

export async function validateSolanaMint(
  env: Env,
  ctx: ExecutionContext,
  mint: string,
): Promise<boolean> {
  if (!BASE58_RE.test(mint)) return false;
  if (mint === SOL_MINT || mint === USDC_MINT) return true;

  try {
    const info = await getTokenInfo(env, ctx, mint);
    return info !== null;
  } catch (error) {
    if (error instanceof UpstreamError && error.status === 404) return false;
    if (error instanceof ApiError) throw error;
    return false;
  }
}

export function assertSolanaMint(mint: string): void {
  if (!BASE58_RE.test(mint)) {
    throw new ApiError(400, "invalid_mint", "Mint must be a base58 Solana address");
  }
}

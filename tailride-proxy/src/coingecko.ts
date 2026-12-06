import { cached } from "./cache";
import {
  CG_BASE,
  MARKET_TTL_SECONDS,
  PRICE_TTL_SECONDS,
  RANGE_DAYS,
  type Range,
} from "./constants";
import { ApiError, UpstreamError } from "./errors";
import { coalesce, fetchUpstream } from "./http";
import type {
  CoinGeckoSearchResponse,
  Env,
  Market,
  PriceResponse,
  VolumePoint,
} from "./types";

type Params = Record<string, string | number | boolean | undefined>;

function buildUrl(path: string, params: Params = {}): string {
  const url = new URL(`${CG_BASE}${path}`);
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined) url.searchParams.set(key, String(value));
  }
  return url.toString();
}

export async function cgFetch<T>(env: Env, path: string, params: Params = {}): Promise<T> {
  if (!env.COINGECKO_API_KEY) {
    throw new ApiError(500, "not_configured", "CoinGecko API key is not configured");
  }

  const url = buildUrl(path, params);
  return coalesce(url, async () => {
    const response = await fetchUpstream(url, {
      headers: {
        accept: "application/json",
        "x-cg-pro-api-key": env.COINGECKO_API_KEY,
        "user-agent": "tailride-proxy/1.0",
      },
    });
    const text = await response.text();
    try {
      return JSON.parse(text) as T;
    } catch {
      throw new UpstreamError(502, "upstream_invalid_json", "Upstream returned invalid JSON");
    }
  });
}

export function cgCached<T>(
  env: Env,
  ctx: ExecutionContext,
  path: string,
  params: Params,
  ttlSeconds: number,
): Promise<T> {
  const url = buildUrl(path, params);
  return cached(`cg:${url}`, ttlSeconds, () => cgFetch<T>(env, path, params), ctx);
}

export function getMarkets(env: Env, ctx: ExecutionContext, ids: string[]): Promise<Market[]> {
  const sorted = Array.from(new Set(ids)).sort();
  return cgCached<Market[]>(
    env,
    ctx,
    "/coins/markets",
    {
      vs_currency: "usd",
      ids: sorted.join(","),
      sparkline: "false",
      price_change_percentage: "24h",
    },
    MARKET_TTL_SECONDS,
  );
}

interface SimplePriceEntry {
  usd?: number;
  last_updated_at?: number;
}

function isoFromMilliseconds(value: number): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? new Date().toISOString() : date.toISOString();
}

function asOfFromSeconds(value: unknown): string {
  const seconds = Number(value);
  return Number.isFinite(seconds) && seconds > 0
    ? isoFromMilliseconds(seconds * 1_000)
    : new Date().toISOString();
}

export async function getCoinPrice(
  env: Env,
  ctx: ExecutionContext,
  id: string,
): Promise<PriceResponse | null> {
  const data = await cgCached<Record<string, SimplePriceEntry>>(
    env,
    ctx,
    "/simple/price",
    { ids: id, vs_currencies: "usd", include_last_updated_at: "true" },
    PRICE_TTL_SECONDS,
  );
  const entry = data[id];
  const price = Number(entry?.usd);
  if (!Number.isFinite(price) || price <= 0) return null;
  return {
    priceUsd: price,
    asOf: asOfFromSeconds(entry?.last_updated_at),
  };
}

export function searchCoins(
  env: Env,
  ctx: ExecutionContext,
  query: string,
): Promise<CoinGeckoSearchResponse> {
  return cgCached<CoinGeckoSearchResponse>(env, ctx, "/search", { query }, 300);
}

export interface MarketChart {
  prices: Array<[number, number]>;
  total_volumes: VolumePoint[];
}

export function getMarketChart(
  env: Env,
  ctx: ExecutionContext,
  id: string,
  range: Range,
): Promise<MarketChart> {
  return cgCached<MarketChart>(
    env,
    ctx,
    `/coins/${id}/market_chart`,
    { vs_currency: "usd", days: RANGE_DAYS[range] },
    300,
  );
}

export async function getOhlc(
  env: Env,
  ctx: ExecutionContext,
  id: string,
  range: Range,
): Promise<Array<[number, number, number, number, number]>> {
  try {
    return await cgCached<Array<[number, number, number, number, number]>>(
      env,
      ctx,
      `/coins/${id}/ohlc`,
      { vs_currency: "usd", days: RANGE_DAYS[range] },
      300,
    );
  } catch (error) {
    if (error instanceof UpstreamError && (error.status === 400 || error.status === 404)) return [];
    throw error;
  }
}

export async function validateCoinExists(
  env: Env,
  ctx: ExecutionContext,
  id: string,
): Promise<boolean> {
  const markets = await getMarkets(env, ctx, [id]);
  return markets.some((market) => market.id === id);
}

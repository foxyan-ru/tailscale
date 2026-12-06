import { ZodError } from "zod";
import {
  FEATURED_KEYS,
  RANGES,
  RATE_LIMIT_MAX,
  RATE_LIMIT_WINDOW_MS,
  type Range,
  classifyCoin,
} from "./constants";
import { getMarkets } from "./coingecko";
import { buildCourse, getDailyCourse, precomputeDaily } from "./course";
import { ApiError, UpstreamError } from "./errors";
import {
  apiError,
  emptyResponse,
  json,
  readJson,
  todayUtc,
  withHeaders,
  withOnchainAttribution,
} from "./http";
import { getLeaderboard, submitRide } from "./rides";
import { searchAssets } from "./search";
import { getPrice } from "./price";
import { checkSeeker } from "./seeker";
import { buildSwapTransaction, getSwapQuote } from "./swap";
import type { Env } from "./types";

interface RateBucket {
  count: number;
  resetAt: number;
}

interface RateLimitResult {
  allowed: boolean;
  limit: number;
  remaining: number;
  resetAt: number;
  retryAfter?: number;
}

const rateBuckets = new Map<string, RateBucket>();

export function checkRateLimit(ip: string, now = Date.now()): RateLimitResult {
  let bucket = rateBuckets.get(ip);
  if (!bucket || bucket.resetAt <= now) {
    bucket = { count: 0, resetAt: now + RATE_LIMIT_WINDOW_MS };
    rateBuckets.set(ip, bucket);
  }
  bucket.count += 1;

  if (rateBuckets.size > 10_000) {
    for (const [key, value] of rateBuckets) {
      if (value.resetAt <= now) rateBuckets.delete(key);
    }
  }

  const allowed = bucket.count <= RATE_LIMIT_MAX;
  return {
    allowed,
    limit: RATE_LIMIT_MAX,
    remaining: Math.max(0, RATE_LIMIT_MAX - bucket.count),
    resetAt: bucket.resetAt,
    retryAfter: allowed ? undefined : Math.max(1, Math.ceil((bucket.resetAt - now) / 1_000)),
  };
}

export function resetRateLimitsForTest(): void {
  rateBuckets.clear();
}

function rateHeaders(result: RateLimitResult): Record<string, string> {
  const headers: Record<string, string> = {
    "x-ratelimit-limit": String(result.limit),
    "x-ratelimit-remaining": String(result.remaining),
    "x-ratelimit-reset": String(Math.ceil(result.resetAt / 1_000)),
  };
  if (result.retryAfter !== undefined) headers["retry-after"] = String(result.retryAfter);
  return headers;
}

function clientIp(request: Request): string {
  return request.headers.get("cf-connecting-ip") ?? request.headers.get("x-forwarded-for") ?? "unknown";
}

function methodNotAllowed(allow: string): Response {
  return apiError(405, "method_not_allowed", "Method not allowed", { allow });
}

function requireGet(method: string): Response | null {
  return method === "GET" ? null : methodNotAllowed("GET");
}

function requirePost(method: string): Response | null {
  return method === "POST" ? null : methodNotAllowed("POST");
}

async function handleGetCourse(
  env: Env,
  ctx: ExecutionContext,
  url: URL,
): Promise<Response> {
  const key = url.searchParams.get("key");
  if (!key) throw new ApiError(400, "missing_key", "key is required");
  const rangeParam = url.searchParams.get("range") ?? "30d";
  if (!RANGES.includes(rangeParam as Range)) {
    throw new ApiError(400, "invalid_range", `range must be one of ${RANGES.join(", ")}`);
  }

  const course = await buildCourse(env, ctx, key, rangeParam as Range);
  return json(course.onchain ? withOnchainAttribution(course) : course);
}

async function handleGetDaily(env: Env, ctx: ExecutionContext): Promise<Response> {
  const course = await getDailyCourse(env, ctx, todayUtc());
  return json(course.onchain ? withOnchainAttribution(course) : course);
}

async function handleSearch(
  env: Env,
  ctx: ExecutionContext,
  url: URL,
): Promise<Response> {
  const query = (url.searchParams.get("q") ?? "").trim();
  if (!query) throw new ApiError(400, "missing_query", "q is required");
  if (query.length > 64) throw new ApiError(400, "invalid_query", "q must be at most 64 characters");

  const result = await searchAssets(env, ctx, query);
  return json(result.onchain ? withOnchainAttribution(result) : result);
}

async function handlePrice(
  env: Env,
  ctx: ExecutionContext,
  url: URL,
): Promise<Response> {
  const key = url.searchParams.get("key");
  if (!key) throw new ApiError(400, "missing_key", "key is required");
  const price = await getPrice(env, ctx, key);
  return json(key.startsWith("onchain:") ? withOnchainAttribution(price) : price);
}

async function handleSeeker(
  env: Env,
  ctx: ExecutionContext,
  url: URL,
): Promise<Response> {
  const address = url.searchParams.get("address");
  if (!address) throw new ApiError(400, "missing_address", "address is required");
  return json(await checkSeeker(env, ctx, address));
}

async function handleFeatured(env: Env, ctx: ExecutionContext): Promise<Response> {
  const ids = FEATURED_KEYS.map((key) => key.slice("coin:".length));
  const markets = await getMarkets(env, ctx, ids);
  const byId = new Map(markets.map((market) => [market.id, market]));

  const items = FEATURED_KEYS.map((key) => {
    const id = key.slice("coin:".length);
    const market = byId.get(id);
    return {
      key,
      kind: classifyCoin(id, market?.name ?? id),
      name: market?.name ?? id,
      symbol: (market?.symbol ?? id).toUpperCase(),
      logoUrl: market?.image ?? null,
      priceUsd: market?.current_price ?? null,
      change24h: market?.price_change_percentage_24h ?? null,
      marketCapRank: market?.market_cap_rank ?? null,
    };
  });

  return json({ items });
}

async function handleRides(request: Request, env: Env): Promise<Response> {
  const body = await readJson(request);
  const result = await submitRide(env, body);
  return json(result, 201);
}

async function handleLeaderboard(env: Env, url: URL): Promise<Response> {
  const course = url.searchParams.get("course");
  if (!course) throw new ApiError(400, "missing_course", "course is required");
  const leaderboard = await getLeaderboard(env, course);
  return json(leaderboard);
}

function handleError(error: unknown): Response {
  if (error instanceof ApiError) {
    return apiError(error.status, error.code, error.message, error.headers);
  }

  if (error instanceof ZodError) {
    const issue = error.issues[0];
    return apiError(400, "invalid_request", issue?.message ?? "Invalid request");
  }

  if (error instanceof UpstreamError) {
    const status = error.status === 404 ? 404 : error.status === 429 ? 429 : 502;
    const message =
      status === 404
        ? "Requested resource was not found upstream"
        : status === 429
          ? "Upstream rate limit reached"
          : "Upstream service is unavailable";
    const headers: Record<string, string> = {};
    if (error.retryAfter) headers["retry-after"] = error.retryAfter;
    return apiError(status, error.code, message, headers);
  }

  console.error(
    JSON.stringify({
      level: "error",
      message: "unhandled_error",
      name: error instanceof Error ? error.name : "unknown",
    }),
  );
  return apiError(500, "internal_error", "Internal server error");
}

export async function handleRequest(
  request: Request,
  env: Env,
  ctx: ExecutionContext,
): Promise<Response> {
  const started = Date.now();
  const requestId = crypto.randomUUID();
  const url = new URL(request.url);
  const method = request.method.toUpperCase();
  let response: Response;

  try {
    if (method === "OPTIONS") {
      response = emptyResponse();
    } else if (url.pathname === "/health") {
      response =
        requireGet(method) ??
        json({
          ok: true,
          service: "tailride-proxy",
          runtime: "cloudflare-workers",
          version: "1.0.0",
          time: new Date().toISOString(),
        });
    } else {
      const limit = checkRateLimit(clientIp(request));
      if (!limit.allowed) {
        response = apiError(429, "rate_limited", "Rate limit exceeded", rateHeaders(limit));
      } else if (url.pathname === "/v1/search") {
        response = requireGet(method) ?? (await handleSearch(env, ctx, url));
      } else if (url.pathname === "/v1/course") {
        response = requireGet(method) ?? (await handleGetCourse(env, ctx, url));
      } else if (url.pathname === "/v1/daily") {
        response = requireGet(method) ?? (await handleGetDaily(env, ctx));
      } else if (url.pathname === "/v1/featured") {
        response = requireGet(method) ?? (await handleFeatured(env, ctx));
      } else if (url.pathname === "/v1/price") {
        response = requireGet(method) ?? (await handlePrice(env, ctx, url));
      } else if (url.pathname === "/v1/seeker") {
        response = requireGet(method) ?? (await handleSeeker(env, ctx, url));
      } else if (url.pathname === "/v1/rides") {
        response = requirePost(method) ?? (await handleRides(request, env));
      } else if (url.pathname === "/v1/leaderboard") {
        response = requireGet(method) ?? (await handleLeaderboard(env, url));
      } else if (url.pathname === "/v1/swap/quote") {
        response =
          requirePost(method) ??
          (await (async () => {
            const body = await readJson(request);
            return json(await getSwapQuote(env, ctx, body));
          })());
      } else if (url.pathname === "/v1/swap/build") {
        response =
          requirePost(method) ??
          (await (async () => {
            const body = await readJson(request);
            return json(await buildSwapTransaction(env, ctx, body));
          })());
      } else {
        response = apiError(404, "not_found", "Route not found");
      }

      if (limit.allowed) {
        response = withHeaders(response, rateHeaders(limit));
      }
    }
  } catch (error) {
    response = handleError(error);
  }

  response = withHeaders(response, { "x-request-id": requestId });
  console.log(
    JSON.stringify({
      level: response.status >= 500 ? "error" : "info",
      requestId,
      method,
      path: url.pathname,
      status: response.status,
      durationMs: Date.now() - started,
    }),
  );
  return response;
}

const worker = {
  async fetch(request: Request, env: Env, ctx: ExecutionContext): Promise<Response> {
    return handleRequest(request, env, ctx);
  },
  async scheduled(
    controller: ScheduledController,
    env: Env,
    ctx: ExecutionContext,
  ): Promise<void> {
    const date = todayUtc(new Date(controller.scheduledTime));
    const course = await precomputeDaily(env, ctx, date);
    console.log(
      JSON.stringify({
        level: "info",
        message: "daily_precomputed",
        date,
        courseHash: course.courseHash,
      }),
    );
  },
} satisfies ExportedHandler<Env>;

export default worker;

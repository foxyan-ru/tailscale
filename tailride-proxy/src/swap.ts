import { z } from "zod";
import { BASE58_RE, JUP_BASE } from "./constants";
import { ApiError, UpstreamError } from "./errors";
import { fetchUpstream } from "./http";
import { validateSolanaMint } from "./onchain";
import type { Env } from "./types";

const MintSchema = z.string().regex(BASE58_RE, "Mint must be a base58 Solana address");
const AmountSchema = z.string().regex(/^\d{1,24}$/, "Amount must be a positive integer string");

const SwapBaseSchema = z
  .object({
    inputMint: MintSchema,
    outputMint: MintSchema,
    amount: AmountSchema,
    slippageBps: z.number().int().min(0).max(10_000).optional(),
  })
  .strict();

const BuildSchema = SwapBaseSchema.extend({
  publicKey: MintSchema,
}).strict();

type BuildRequest = z.infer<typeof BuildSchema>;

function parseSwap<T>(schema: z.ZodType<T, any>, raw: unknown): T {
  const parsed = schema.safeParse(raw);
  if (!parsed.success) {
    throw new ApiError(400, "invalid_request", parsed.error.issues[0]?.message ?? "Invalid swap request");
  }
  return parsed.data;
}

async function assertMints(
  env: Env,
  ctx: ExecutionContext,
  inputMint: string,
  outputMint: string,
): Promise<void> {
  if (inputMint === outputMint) {
    throw new ApiError(400, "invalid_mints", "inputMint and outputMint must differ");
  }

  const [inputOk, outputOk] = await Promise.all([
    validateSolanaMint(env, ctx, inputMint),
    validateSolanaMint(env, ctx, outputMint),
  ]);

  if (!inputOk || !outputOk) {
    throw new ApiError(400, "unsupported_mint", "Both mints must be Solana tokens known to CoinGecko");
  }
}

async function jupiterOrder(
  params: Record<string, string | number | undefined>,
): Promise<unknown> {
  const url = new URL(`${JUP_BASE}/order`);
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined) url.searchParams.set(key, String(value));
  }

  try {
    const response = await fetchUpstream(
      url.toString(),
      {
        headers: {
          accept: "application/json",
          "user-agent": "tailride-proxy/1.0",
        },
      },
      { retries: 1, timeoutMs: 10_000 },
    );
    const text = await response.text();
    try {
      return JSON.parse(text);
    } catch {
      throw new UpstreamError(502, "jupiter_invalid_json", "Jupiter returned invalid JSON");
    }
  } catch (error) {
    if (error instanceof UpstreamError) {
      const status = error.status === 400 ? 400 : error.status === 429 ? 429 : 502;
      throw new ApiError(
        status,
        "jupiter_error",
        error.message,
        error.retryAfter ? { "retry-after": error.retryAfter } : undefined,
      );
    }
    throw error;
  }
}

function checkAmount(amount: string): void {
  let parsed: bigint;
  try {
    parsed = BigInt(amount);
  } catch {
    throw new ApiError(400, "invalid_amount", "Amount must be a positive integer string");
  }
  if (parsed <= 0n) {
    throw new ApiError(400, "invalid_amount", "Amount must be greater than zero");
  }
}

function baseParams(request: { inputMint: string; outputMint: string; amount: string; slippageBps?: number }): Record<string, string | number | undefined> {
  return {
    inputMint: request.inputMint,
    outputMint: request.outputMint,
    amount: request.amount,
    swapMode: "ExactIn",
    slippageBps: request.slippageBps,
  };
}

export async function getSwapQuote(
  env: Env,
  ctx: ExecutionContext,
  raw: unknown,
): Promise<unknown> {
  const request = parseSwap(SwapBaseSchema, raw);
  checkAmount(request.amount);
  await assertMints(env, ctx, request.inputMint, request.outputMint);
  return jupiterOrder(baseParams(request));
}

export async function buildSwapTransaction(
  env: Env,
  ctx: ExecutionContext,
  raw: unknown,
): Promise<unknown> {
  const request = parseSwap<BuildRequest>(BuildSchema, raw);
  checkAmount(request.amount);
  await assertMints(env, ctx, request.inputMint, request.outputMint);
  return jupiterOrder({
    ...baseParams(request),
    taker: request.publicKey,
  });
}

import { address, createSolanaRpc } from "@solana/kit";
import { hasSeekerGenesisToken } from "@solana-mobile/skr-genesis-token";
import { cached } from "./cache";
import { BASE58_RE, SEEKER_TTL_SECONDS, SOLANA_RPC_FALLBACK } from "./constants";
import { ApiError } from "./errors";
import type { Env, SeekerResponse } from "./types";

const SEEKER_TIMEOUT_MS = 10_000;

export async function checkSeeker(
  env: Env,
  ctx: ExecutionContext,
  wallet: string,
): Promise<SeekerResponse> {
  if (!BASE58_RE.test(wallet)) {
    throw new ApiError(400, "invalid_address", "address must be a base58 Solana address");
  }

  let owner: ReturnType<typeof address>;
  try {
    owner = address(wallet);
  } catch {
    throw new ApiError(400, "invalid_address", "address must be a valid Solana address");
  }

  try {
    const holdsSgt = await cached(
      `seeker:${wallet}`,
      SEEKER_TTL_SECONDS,
      async () => {
        const rpc = createSolanaRpc(env.SOLANA_MAINNET_RPC_URL || SOLANA_RPC_FALLBACK);
        const controller = new AbortController();
        const timer = setTimeout(() => controller.abort(), SEEKER_TIMEOUT_MS);
        try {
          return await hasSeekerGenesisToken(rpc, owner, {
            abortSignal: controller.signal,
            commitment: "confirmed",
          });
        } finally {
          clearTimeout(timer);
        }
      },
      ctx,
    );
    return { holdsSgt };
  } catch (error) {
    console.error(
      JSON.stringify({
        level: "warn",
        message: "seeker_check_failed",
        name: error instanceof Error ? error.name : "unknown",
      }),
    );
    return { holdsSgt: false };
  }
}

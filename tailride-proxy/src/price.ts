import { getCoinPrice } from "./coingecko";
import { parseCourseKey } from "./course";
import { ApiError } from "./errors";
import { getOnchainPrice } from "./onchain";
import type { Env, PriceResponse } from "./types";

export async function getPrice(
  env: Env,
  ctx: ExecutionContext,
  key: string,
): Promise<PriceResponse> {
  const parsed = parseCourseKey(key);
  const price =
    parsed.kind === "coin"
      ? await getCoinPrice(env, ctx, parsed.id)
      : await getOnchainPrice(env, ctx, parsed.id);

  if (!price) {
    throw new ApiError(404, "no_price_data", "No price is available for this asset");
  }

  return price;
}

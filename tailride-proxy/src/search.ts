import { cached } from "./cache";
import {
  SEARCH_TTL_SECONDS,
  SOL_MINT,
  USDC_MINT,
  classifyCoin,
  type Kind,
} from "./constants";
import { searchCoins } from "./coingecko";
import { poolMint, searchSolanaPools } from "./onchain";
import type { Env, SearchResult } from "./types";

interface ScoredResult {
  result: SearchResult;
  score: number;
}

export async function searchAssets(
  env: Env,
  ctx: ExecutionContext,
  query: string,
): Promise<{ query: string; results: SearchResult[]; onchain: boolean }> {
  const normalized = query.trim();
  const cacheKey = `search:${normalized.toLowerCase()}`;

  return cached(
    cacheKey,
    SEARCH_TTL_SECONDS,
    async () => {
      const [coinOutcome, poolOutcome] = await Promise.allSettled([
        searchCoins(env, ctx, normalized),
        searchSolanaPools(env, ctx, normalized),
      ]);

      if (coinOutcome.status === "rejected" && poolOutcome.status === "rejected") {
        throw coinOutcome.reason;
      }

      const scored: ScoredResult[] = [];
      const needle = normalized.toLowerCase();

      if (coinOutcome.status === "fulfilled") {
        for (const coin of coinOutcome.value.coins ?? []) {
          if (!coin.id || !coin.name || !coin.symbol) continue;
          const symbol = coin.symbol.toUpperCase();
          const id = coin.id.toLowerCase();
          const name = coin.name.toLowerCase();
          let score = 3 + (Number(coin.market_cap_rank) || 100_000) / 100_000;
          if (symbol.toLowerCase() === needle || id === needle) score = 0;
          else if (name === needle) score = 1;
          else if (name.startsWith(needle) || symbol.toLowerCase().startsWith(needle)) score = 2;

          scored.push({
            score,
            result: {
              key: `coin:${coin.id}`,
              kind: classifyCoin(coin.id, coin.name),
              name: coin.name,
              symbol,
              logoUrl: coin.large ?? coin.thumb ?? null,
              marketCapRank: coin.market_cap_rank ?? null,
              network: null,
              address: null,
            },
          });
        }
      }

      if (poolOutcome.status === "fulfilled") {
        const seen = new Set<string>();
        for (const pool of poolOutcome.value) {
          const mint = poolMint(pool);
          if (!mint || seen.has(mint) || mint === SOL_MINT || mint === USDC_MINT) continue;
          seen.add(mint);

          const poolName = pool.attributes.name;
          const base = poolName.split("/")[0]?.trim() || mint;
          const kind: Kind = classifyCoin(mint, poolName) === "stock" ? "stock" : "onchain";
          const symbolMatch = base.toLowerCase() === needle;

          scored.push({
            score: symbolMatch ? 2 : 4,
            result: {
              key: `onchain:solana:${mint}`,
              kind,
              name: poolName,
              symbol: base,
              logoUrl: null,
              marketCapRank: null,
              network: "solana",
              address: mint,
              reserveUsd: Number(pool.attributes.reserve_in_usd) || null,
            },
          });
        }
      }

      const results = scored
        .sort((a, b) => a.score - b.score)
        .slice(0, 20)
        .map((item) => item.result);

      return {
        query: normalized,
        results,
        onchain: results.some((result) => result.key.startsWith("onchain:")),
      };
    },
    ctx,
  );
}

import { afterEach, beforeEach, describe, expect, it } from "bun:test";
import bs58 from "bs58";
import { clearMemoryCache } from "../src/cache";
import { USDC_MINT, SOL_MINT } from "../src/constants";
import { todayUtc } from "../src/http";
import {
  SGT_GROUP_ADDRESS,
  TOKEN_2022_PROGRAM_ID,
} from "../src/seeker";
import worker, { checkRateLimit, handleRequest, resetRateLimitsForTest } from "../src/index";
import type { Env } from "../src/types";
import {
  installFetchMock,
  jsonResponse,
  makeEnv,
  makeExecutionContext,
  type TestExecutionContext,
} from "./helpers";

let env: Env;
let ctx: TestExecutionContext;
let closeEnv: () => void;
let restoreFetch: (() => void) | null = null;

beforeEach(() => {
  const made = makeEnv();
  env = made.env;
  closeEnv = made.close;
  ctx = makeExecutionContext();
  clearMemoryCache();
  resetRateLimitsForTest();
});

afterEach(() => {
  restoreFetch?.();
  restoreFetch = null;
  closeEnv();
});

describe("http shell", () => {
  it("serves health with attribution", async () => {
    const response = await worker.fetch(new Request("http://localhost/health"), env, ctx);
    expect(response.status).toBe(200);
    const body = (await response.json()) as Record<string, unknown>;
    expect(body.ok).toBe(true);
    expect(body.runtime).toBe("cloudflare-workers");
    expect(body.attribution).toBe("Powered by CoinGecko API");
  });

  it("handles CORS preflight", async () => {
    const response = await handleRequest(
      new Request("http://localhost/v1/course", { method: "OPTIONS" }),
      env,
      ctx,
    );
    expect(response.status).toBe(204);
    expect(response.headers.get("access-control-allow-origin")).toBe("*");
  });

  it("rejects unsupported methods", async () => {
    const response = await handleRequest(
      new Request("http://localhost/v1/course", { method: "POST" }),
      env,
      ctx,
    );
    expect(response.status).toBe(405);
    expect(response.headers.get("allow")).toBe("GET");
  });

  it("rate limits after 60 requests", async () => {
    for (let index = 0; index < 60; index += 1) {
      expect(checkRateLimit("203.0.113.10").allowed).toBe(true);
    }
    const response = await handleRequest(
      new Request("http://localhost/v1/nope", {
        headers: { "cf-connecting-ip": "203.0.113.10" },
      }),
      env,
      ctx,
    );
    expect(response.status).toBe(429);
    expect(response.headers.get("retry-after")).toBeTruthy();
  });
});

describe("course", () => {
  it("builds a coin course from markets, chart, and OHLC", async () => {
    restoreFetch = installFetchMock((url) => {
      if (url.pathname.endsWith("/coins/markets")) {
        return jsonResponse([
          {
            id: "bitcoin",
            symbol: "btc",
            name: "Bitcoin",
            image: "https://example.com/btc.png",
            current_price: 43000,
            market_cap: 800000000000,
            market_cap_rank: 1,
            total_volume: 20000000000,
            price_change_percentage_24h: 2.5,
          },
        ]);
      }
      if (url.pathname.endsWith("/coins/bitcoin/market_chart")) {
        return jsonResponse({
          prices: [
            [1700000000000, 42000],
            [1700086400000, 43000],
          ],
          total_volumes: [
            [1700000000000, 100],
            [1700086400000, 110],
          ],
        });
      }
      if (url.pathname.endsWith("/coins/bitcoin/ohlc")) {
        return jsonResponse([
          [1700000000000, 42000, 42500, 41800, 42400],
          [1700086400000, 42400, 43200, 42300, 43000],
        ]);
      }
      return jsonResponse({ error: "unexpected" }, 500);
    });

    const response = await handleRequest(
      new Request("http://localhost/v1/course?key=coin:bitcoin&range=7d"),
      env,
      ctx,
    );
    expect(response.status).toBe(200);
    const body = (await response.json()) as {
      key: string;
      kind: string;
      courseHash: string;
      candles: number[][];
      meta: Record<string, unknown>;
      attribution: string;
    };
    expect(body.key).toBe("coin:bitcoin");
    expect(body.kind).toBe("coin");
    expect(body.courseHash).toMatch(/^[a-f0-9]{64}$/);
    expect(body.candles.length).toBe(2);
    expect(body.meta.candleQuality).toBe("ohlc");
    expect(body.attribution).toBe("Powered by CoinGecko API");
  });

  it("rejects invalid keys", async () => {
    const response = await handleRequest(
      new Request("http://localhost/v1/course?key=bad:key&range=30d"),
      env,
      ctx,
    );
    expect(response.status).toBe(400);
  });
});

describe("search", () => {
  it("merges coin and Solana pool results", async () => {
    const mint = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263";
    restoreFetch = installFetchMock((url) => {
      if (url.pathname === "/api/v3/search") {
        return jsonResponse({
          coins: [
            {
              id: "bonk",
              name: "Bonk",
              symbol: "bonk",
              market_cap_rank: 50,
              large: "https://example.com/bonk.png",
            },
          ],
        });
      }
      if (url.pathname === "/api/v3/onchain/search/pools") {
        return jsonResponse({
          data: [
            {
              id: `solana_${mint}`,
              type: "pool",
              attributes: {
                address: "pool-address",
                name: "BONK / SOL",
                reserve_in_usd: "12345",
              },
              relationships: {
                base_token: { data: { id: `solana_${mint}` } },
              },
            },
          ],
        });
      }
      return jsonResponse({ error: "unexpected" }, 500);
    });

    const response = await handleRequest(new Request("http://localhost/v1/search?q=bonk"), env, ctx);
    expect(response.status).toBe(200);
    const body = (await response.json()) as {
      results: Array<{ key: string; kind: string }>;
      onchain: boolean;
      onchainAttribution: string;
    };
    expect(body.onchain).toBe(true);
    expect(body.results.some((result) => result.key === "coin:bonk")).toBe(true);
    expect(body.results.some((result) => result.key === `onchain:solana:${mint}`)).toBe(true);
    expect(body.onchainAttribution).toBe("On-chain data provided by GeckoTerminal");
  });
});

describe("seeker", () => {
  it("checks Token-2022 mint group membership through the proxy only", async () => {
    const address = "11111111111111111111111111111111";
    const mint = "So11111111111111111111111111111111111111112";
    const calls: string[] = [];
    restoreFetch = installFetchMock((url, init) => {
      if (url.hostname !== "api.mainnet-beta.solana.com") {
        throw new Error("Unexpected upstream host");
      }
      const body = JSON.parse(String(init?.body ?? "{}")) as {
        method: string;
        params: unknown[];
      };
      calls.push(body.method);
      if (body.method === "getTokenAccountsByOwner") {
        expect(body.params[1]).toEqual({ programId: TOKEN_2022_PROGRAM_ID });
        return jsonResponse({
          result: {
            value: [{
              account: {
                data: {
                  parsed: {
                    info: {
                      mint,
                      tokenAmount: { amount: "1", uiAmount: 1 },
                    },
                  },
                },
              },
            }],
          },
        });
      }
      if (body.method === "getMultipleAccounts") {
        expect(body.params[0]).toEqual([mint]);
        return jsonResponse({
          result: {
            value: [{
              data: {
                parsed: {
                  info: {
                    extensions: [
                      {
                        extension: "tokenGroupMember",
                        state: { group: SGT_GROUP_ADDRESS },
                      },
                      {
                        extension: "metadataPointer",
                        state: { metadataAddress: SGT_GROUP_ADDRESS },
                      },
                    ],
                  },
                },
              },
            }],
          },
        });
      }
      throw new Error("Unexpected RPC method");
    });

    const response = await handleRequest(
      new Request(`http://localhost/v1/seeker?address=${address}`),
      env,
      ctx,
    );
    expect(response.status).toBe(200);
    const body = (await response.json()) as { holdsSgt: boolean };
    expect(body.holdsSgt).toBe(true);
    expect(calls).toEqual(["getTokenAccountsByOwner", "getMultipleAccounts"]);
  });

  it("does not accept a mint with only the token-group extension", async () => {
    const address = "11111111111111111111111111111111";
    const mint = "So11111111111111111111111111111111111111112";
    restoreFetch = installFetchMock((url, init) => {
      const body = JSON.parse(String(init?.body ?? "{}")) as { method: string };
      if (body.method === "getTokenAccountsByOwner") {
        return jsonResponse({
          result: {
            value: [{
              account: {
                data: {
                  parsed: {
                    info: {
                      mint,
                      tokenAmount: { amount: "1", uiAmount: 1 },
                    },
                  },
                },
              },
            }],
          },
        });
      }
      return jsonResponse({
        result: {
          value: [{
            data: {
              parsed: {
                info: {
                  extensions: [{
                    extension: "tokenGroupMember",
                    state: { group: SGT_GROUP_ADDRESS },
                  }],
                },
              },
            },
          }],
        },
      });
    });

    const response = await handleRequest(
      new Request(`http://localhost/v1/seeker?address=${address}`),
      env,
      ctx,
    );
    expect(response.status).toBe(200);
    const body = (await response.json()) as { holdsSgt: boolean };
    expect(body.holdsSgt).toBe(false);
  });

  it("fails closed when the read-only mainnet lookup is unavailable", async () => {
    restoreFetch = installFetchMock(() => jsonResponse({ error: "RPC unavailable" }, 503));
    const response = await handleRequest(
      new Request("http://localhost/v1/seeker?address=11111111111111111111111111111111"),
      env,
      ctx,
    );
    expect(response.status).toBe(200);
    const body = (await response.json()) as { holdsSgt: boolean };
    expect(body.holdsSgt).toBe(false);
  });
});

describe("rides", () => {
  async function signedRide(courseHash: string, nonce: string) {
    const keyPair = (await crypto.subtle.generateKey({ name: "Ed25519" }, true, [
      "sign",
      "verify",
    ])) as CryptoKeyPair;
    const publicKey = bs58.encode(
      new Uint8Array(
        (await crypto.subtle.exportKey("raw", keyPair.publicKey)) as ArrayBuffer,
      ),
    );
    const message = [
      "tailride:v1",
      courseHash,
      "coin:bitcoin",
      "30d",
      "9000",
      "a".repeat(64),
      nonce,
      String(Math.floor(Date.now() / 1000)),
    ].join("|");
    const signature = bs58.encode(
      new Uint8Array(
        await crypto.subtle.sign(
          { name: "Ed25519" },
          keyPair.privateKey,
          new TextEncoder().encode(message),
        ),
      ),
    );
    return { message, signature, publicKey };
  }

  it("stores a signed ride and returns a leaderboard entry", async () => {
    const courseHash = "a".repeat(64);
    const body = await signedRide(courseHash, "0123456789abcdef0123456789abcdef");
    const response = await handleRequest(
      new Request("http://localhost/v1/rides", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(body),
      }),
      env,
      ctx,
    );
    expect(response.status).toBe(201);
    const submitted = (await response.json()) as { ok: boolean; rank: number };
    expect(submitted.ok).toBe(true);
    expect(submitted.rank).toBe(1);

    const leaderboard = await handleRequest(
      new Request(`http://localhost/v1/leaderboard?course=${courseHash}`),
      env,
      ctx,
    );
    expect(leaderboard.status).toBe(200);
    const board = (await leaderboard.json()) as { count: number };
    expect(board.count).toBe(1);
  });

  it("rejects a non-canonical range in the signed message", async () => {
    const valid = await signedRide("c".repeat(64), "00112233445566778899aabbccddeeff");
    const invalid = { ...valid, message: valid.message.replace("|30d|", "|30days|") };
    const response = await handleRequest(
      new Request("http://localhost/v1/rides", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(invalid),
      }),
      env,
      ctx,
    );
    expect(response.status).toBe(400);
  });

  it("rejects duplicate nonces", async () => {
    const courseHash = "b".repeat(64);
    const body = await signedRide(courseHash, "fedcba9876543210fedcba9876543210");
    const request = new Request("http://localhost/v1/rides", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify(body),
    });
    expect((await handleRequest(request, env, ctx)).status).toBe(201);
    const duplicate = await handleRequest(
      new Request("http://localhost/v1/rides", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(body),
      }),
      env,
      ctx,
    );
    expect(duplicate.status).toBe(409);
  });
});

describe("swap", () => {
  it("proxies quote and build requests to Jupiter", async () => {
    const orderUrls: URL[] = [];
    restoreFetch = installFetchMock((url) => {
      if (url.hostname === "api.jup.ag" && url.pathname === "/swap/v2/order") {
        orderUrls.push(url);
        return jsonResponse({ inputMint: SOL_MINT, outputMint: USDC_MINT, outAmount: "1000000" });
      }
      return jsonResponse({ error: "unexpected" }, 500);
    });

    const quote = await handleRequest(
      new Request("http://localhost/v1/swap/quote", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({ inputMint: SOL_MINT, outputMint: USDC_MINT, amount: "100000000" }),
      }),
      env,
      ctx,
    );
    expect(quote.status).toBe(200);
    expect(orderUrls[0]?.searchParams.get("taker")).toBeNull();

    const build = await handleRequest(
      new Request("http://localhost/v1/swap/build", {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({
          inputMint: SOL_MINT,
          outputMint: USDC_MINT,
          amount: "100000000",
          publicKey: USDC_MINT,
        }),
      }),
      env,
      ctx,
    );
    expect(build.status).toBe(200);
    expect(orderUrls[1]?.searchParams.get("taker")).toBe(USDC_MINT);
  });
});

describe("daily", () => {
  it("builds and persists one daily course", async () => {
    restoreFetch = installFetchMock((url) => {
      if (url.pathname.endsWith("/onchain/networks/solana/trending_pools")) {
        return jsonResponse({ data: [] });
      }
      if (url.pathname.endsWith("/coins/markets")) {
        const ids = (url.searchParams.get("ids") ?? "").split(",").filter(Boolean);
        return jsonResponse(
          ids.map((id) => ({
            id,
            symbol: id.slice(0, 3),
            name: id,
            image: null,
            current_price: 100,
            market_cap: 1000,
            market_cap_rank: 10,
            total_volume: 100,
            price_change_percentage_24h: 1,
          })),
        );
      }
      if (url.pathname.includes("/market_chart")) {
        return jsonResponse({
          prices: [
            [1700000000000, 100],
            [1700086400000, 105],
          ],
          total_volumes: [
            [1700000000000, 10],
            [1700086400000, 11],
          ],
        });
      }
      if (url.pathname.includes("/ohlc")) {
        return jsonResponse([
          [1700000000000, 100, 102, 99, 101],
          [1700086400000, 101, 106, 100, 105],
        ]);
      }
      return jsonResponse({ error: "unexpected" }, 500);
    });

    const response = await handleRequest(new Request("http://localhost/v1/daily"), env, ctx);
    expect(response.status).toBe(200);
    const body = (await response.json()) as {
      daily: boolean;
      mystery: boolean;
      date: string;
      courseHash: string;
    };
    expect(body.daily).toBe(true);
    expect(body.mystery).toBe(true);
    expect(body.date).toBe(todayUtc());
    expect(body.courseHash).toMatch(/^[a-f0-9]{64}$/);

    await ctx.flush();
    const stored = await env.DAILY_KV.get(`daily:${todayUtc()}`, "json");
    expect(stored).toBeTruthy();
  });
});

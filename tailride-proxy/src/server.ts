import { closeContext, createContext } from "./context";
import { precomputeDaily } from "./course";
import { todayUtc } from "./http";
import { handleRequest } from "./index";
import type { AppContext, Env } from "./types";

const port = Number(Bun.env.PORT ?? "3000");
const hostname = Bun.env.HOST ?? "0.0.0.0";

const env: Env = {
  COINGECKO_API_KEY: Bun.env.COINGECKO_API_KEY ?? "",
  DB_PATH: Bun.env.DB_PATH ?? "./data/tailride.sqlite",
  PORT: port,
  HOST: hostname,
};

const ctx = createContext(env);

function msUntilNextDaily(now = new Date()): number {
  const next = new Date(
    Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() + 1, 0, 5, 0),
  );
  return Math.max(1_000, next.getTime() - now.getTime());
}

function scheduleDaily(context: AppContext): void {
  setTimeout(async () => {
    const date = todayUtc();
    try {
      await precomputeDaily(context.env, context, date);
      console.log(JSON.stringify({ level: "info", message: "daily_precomputed", date }));
    } catch (error) {
      console.error(
        JSON.stringify({
          level: "error",
          message: "daily_precompute_failed",
          date,
          name: error instanceof Error ? error.name : "unknown",
        }),
      );
    } finally {
      scheduleDaily(context);
    }
  }, msUntilNextDaily());
}

const server = Bun.serve({
  port,
  hostname,
  fetch: (request) => handleRequest(request, ctx),
  error(error) {
    console.error(
      JSON.stringify({
        level: "error",
        message: "server_error",
        name: error instanceof Error ? error.name : "unknown",
      }),
    );
    return new Response(JSON.stringify({ error: { code: "internal_error", message: "Internal server error" } }), {
      status: 500,
      headers: { "content-type": "application/json; charset=utf-8" },
    });
  },
});

console.log(
  JSON.stringify({
    level: "info",
    message: "server_started",
    runtime: "bun",
    version: Bun.version,
    hostname,
    port: server.port,
    dbPath: env.DB_PATH,
    coingeckoConfigured: Boolean(env.COINGECKO_API_KEY),
  }),
);

scheduleDaily(ctx);

function shutdown(): void {
  server.stop();
  closeContext(ctx);
  process.exit(0);
}

process.on("SIGINT", shutdown);
process.on("SIGTERM", shutdown);

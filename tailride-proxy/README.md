# Tailride Proxy

Cloudflare Workers proxy for Tailride. It combines CoinGecko Pro, GeckoTerminal on-chain data, and read-only Solana mainnet checks behind a small, cacheable API.

Runtime: Cloudflare Workers, D1, KV, and the Workers Cache API.
Tooling: Bun only. Do not use npm, npx, pnpm, or yarn.

## Requirements

- Bun 1.4 or newer
- A Cloudflare account with Workers, D1, and KV enabled
- A CoinGecko Pro API key
- Optional Solana mainnet RPC URL for Seeker Genesis Token checks

## Install

```sh
bun install
```

## Cloudflare setup

Create the D1 database and KV namespace:

```sh
bunx wrangler d1 create tailride
bunx wrangler kv namespace create DAILY_KV
```

Copy the returned IDs into `wrangler.toml`:

- `database_id` under `[[d1_databases]]`
- `id` under `[[kv_namespaces]]`

Apply the D1 migration:

```sh
bunx wrangler d1 migrations apply tailride --remote
```

Store the CoinGecko key as a Worker secret:

```sh
bunx wrangler secret put COINGECKO_API_KEY
```

Optionally store a dedicated Solana mainnet RPC URL. Without it, the Worker uses the public mainnet RPC:

```sh
bunx wrangler secret put SOLANA_MAINNET_RPC_URL
```

Deploy:

```sh
bunx wrangler deploy
```

The cron trigger in `wrangler.toml` runs at `00:05 UTC` and precomputes the daily course into KV.

## Local development

Create `.dev.vars` from `.dev.vars.example` and set `COINGECKO_API_KEY`. `SOLANA_MAINNET_RPC_URL` is optional.

```sh
bunx wrangler d1 migrations apply tailride --local
bun run dev
```

`wrangler dev` provides local D1 and KV bindings. `.dev.vars` is gitignored.

## Checks

```sh
bun run typecheck
bun run build
bun test
```

`bun run build` runs `wrangler deploy --dry-run` and writes the Worker bundle to `dist/`.

## Bindings

| Binding | Type | Purpose |
| --- | --- | --- |
| `DB` | D1 | Signed rides and leaderboard |
| `DAILY_KV` | KV | Daily course cache, key `daily:<YYYY-MM-DD>`, TTL 172800 seconds |
| `COINGECKO_API_KEY` | Secret | Sent upstream as `x-cg-pro-api-key` |
| `SOLANA_MAINNET_RPC_URL` | Secret | Optional Solana RPC for Seeker Genesis Token checks |

D1 table:

```sql
rides (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  nonce TEXT NOT NULL UNIQUE,
  course_hash TEXT NOT NULL,
  public_key TEXT NOT NULL,
  survival_bp INTEGER NOT NULL,
  points INTEGER NOT NULL,
  created_at TEXT NOT NULL
)
```

## Endpoints

- `GET /health`
- `GET /v1/search?q=`
- `GET /v1/course?key=&range=7d|30d|90d|1y|max`
- `GET /v1/daily`
- `GET /v1/featured`
- `GET /v1/price?key=`
- `GET /v1/seeker?address=`
- `POST /v1/rides`
- `GET /v1/leaderboard?course=`

Course and price keys are `coin:<coingecko-id>` or `onchain:solana:<mint>`. The proxy is read-only for Solana: it never signs or sends transactions.

`GET /v1/price` returns `{ priceUsd, asOf, attribution }`, where `asOf` is an ISO 8601 timestamp. `GET /v1/seeker` returns `{ holdsSgt }` and uses the Seeker Genesis Token Token-2022 collection check.

Every JSON response includes `Powered by CoinGecko API` attribution. On-chain responses also include `On-chain data provided by GeckoTerminal`.

Errors use:

```json
{
  "error": {
    "code": "invalid_request",
    "message": "Description"
  }
}
```

## Caching and limits

- Cache API namespaces: CoinGecko, on-chain, course, search, price, and Seeker keys are distinct.
- In-memory fallback and in-flight coalescing support Bun tests and isolate reuse.
- Price cache: 30 seconds. Seeker cache: 10 minutes.
- Rate limit: 60 requests per minute per IP, except `/health`.
- Request body limit: 16KB.
- Upstream timeout: 10 seconds with retries for 429 and 5xx.

## Ride verification

Rides are signed with Ed25519 over strict JSON:

```json
{
  "courseHash": "<64 hex chars>",
  "survivalBp": 9000,
  "points": 1234,
  "issuedAt": 1700000000,
  "nonce": "unique-value"
}
```

Signatures and public keys are base58 encoded. `issuedAt` must be within 600 seconds of the Worker clock. Nonces are unique in D1.

# Tailride Proxy

Cloudflare Workers proxy for Tailride. It combines CoinGecko Pro, GeckoTerminal on-chain data, and Jupiter Swap API V2 behind a small, cacheable API.

Runtime: Cloudflare Workers, D1, KV, and the Workers Cache API.
Tooling: Bun only. Do not use npm, npx, pnpm, or yarn.

## Requirements

- Bun 1.4 or newer
- A Cloudflare account with Workers, D1, and KV enabled
- A CoinGecko Pro API key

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

Run the migrations again after pulling changes that add a new numbered SQL migration. Phase 6 adds
`0002_sealed_ride_payload.sql`, which stores the signed message and signature alongside the
leaderboard fields. The migration must be applied before deploying the Phase 6 Worker.

Store the CoinGecko key as a Worker secret:

```sh
bunx wrangler secret put COINGECKO_API_KEY
```

Deploy:

```sh
bunx wrangler deploy
```

The cron trigger in `wrangler.toml` runs at `00:05 UTC` and precomputes the daily course into KV.

## Local development

Create `.dev.vars` from `.dev.vars.example` and set `COINGECKO_API_KEY`.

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

D1 table:

```sql
rides (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  nonce TEXT NOT NULL UNIQUE,
  course_hash TEXT NOT NULL,
  public_key TEXT NOT NULL,
  survival_bp INTEGER NOT NULL,
  points INTEGER NOT NULL,
  created_at TEXT NOT NULL,
  asset_key TEXT,
  range_code TEXT,
  input_hash TEXT,
  signed_message TEXT,
  signature TEXT
)
```

## Endpoints

- `GET /health`
- `GET /v1/search?q=`
- `GET /v1/course?key=&range=7d|30d|90d|1y|max`
- `GET /v1/daily`
- `GET /v1/featured`
- `GET /v1/seeker?address=` (read-only Token-2022 Seeker Genesis ownership check; mainnet RPC is called only by this Worker)
- `POST /v1/rides`
- `GET /v1/leaderboard?course=`
- `POST /v1/swap/quote`
- `POST /v1/swap/build`

Course keys are `coin:<coingecko-id>` or `onchain:solana:<mint>`.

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

- Cache API namespaces: CoinGecko, on-chain, course, and search keys are distinct.
- In-memory fallback and in-flight coalescing support Bun tests and isolate reuse.
- Rate limit: 60 requests per minute per IP, except `/health`.
- Request body limit: 16KB.
- Upstream timeout: 10 seconds with retries for 429 and 5xx.

## Seeker Genesis eligibility

`GET /v1/seeker?address=<wallet-public-key>` uses Solana Mobile's maintained `@solana-mobile/skr-genesis-token` verifier against Solana mainnet from the Worker. It returns `{ "holdsSgt": boolean }`. RPC failures intentionally fail closed as `false`; the Android app never connects to a mainnet RPC or requests a mainnet signature.

## Ride verification

Rides are signed with Ed25519 over the exact UTF-8 message bytes:

```text
tailride:v1|courseHash|assetKey|range|survivalBasisPoints|inputHash|nonce|issuedAtUnix
```

The Android app posts `{ message, signature, publicKey }` to `POST /v1/rides`. The Worker
validates the eight canonical fields, verifies the Ed25519 signature against the supplied
base58 public key, enforces the 600-second issue-time window, and rejects duplicate 16-byte
hex nonces. It stores the original signed message and signature in D1; leaderboard fields are
derived from that verified message.

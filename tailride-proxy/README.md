# Tailride Proxy

Bun-only HTTP proxy for Tailride. It combines CoinGecko Pro, GeckoTerminal on-chain data, and Jupiter Swap API V2 behind a small, cacheable API. It uses Bun's built-in HTTP server, test runner, WebCrypto, and SQLite driver.

## Requirements

- Bun 1.4 or newer
- A CoinGecko Pro API key

Do not use npm, npx, or node to install or run this service.

## Setup

```sh
bun install
cp .env.example .env
```

Set `COINGECKO_API_KEY` in `.env`. Bun loads `.env` automatically.

```sh
bun run start
```

Development mode:

```sh
bun run dev
```

Checks:

```sh
bun run typecheck
bun run build
bun test
```

The server listens on `http://0.0.0.0:3000` by default. Configuration:

| Variable | Default | Purpose |
| --- | --- | --- |
| `COINGECKO_API_KEY` | none | CoinGecko Pro key sent as `x-cg-pro-api-key` |
| `PORT` | `3000` | HTTP port |
| `HOST` | `0.0.0.0` | Bind host |
| `DB_PATH` | `./data/tailride.sqlite` | Bun SQLite database file |

SQLite tables and indexes are created on startup. The database stores signed rides, leaderboard data, and the daily course cache.

## Endpoints

### `GET /health`

Returns service status and runtime information.

### `GET /v1/search?q=<query>`

Searches CoinGecko coins and Solana pools. Results include:

```json
{
  "query": "bonk",
  "results": [
    {
      "key": "coin:bonk",
      "kind": "coin",
      "name": "Bonk",
      "symbol": "BONK",
      "logoUrl": "https://...",
      "marketCapRank": 50,
      "network": null,
      "address": null
    }
  ],
  "onchain": false,
  "attribution": "Powered by CoinGecko API"
}
```

When any result is on-chain, the response also includes `onchainAttribution`.

### `GET /v1/course?key=<key>&range=<range>`

Builds a price-history course. Supported keys:

- `coin:<coingecko-id>`
- `onchain:solana:<mint>`

Supported ranges: `7d`, `30d`, `90d`, `1y`, `max`.

```json
{
  "key": "coin:bitcoin",
  "kind": "coin",
  "range": "30d",
  "courseHash": "64-character hex",
  "currency": "usd",
  "candles": [[1700000000000, 42000, 42500, 41800, 42400]],
  "volumes": [[1700000000000, 100]],
  "meta": {
    "name": "Bitcoin",
    "symbol": "BTC",
    "priceUsd": 43000,
    "candleQuality": "ohlc",
    "candleCount": 1
  },
  "generatedAt": "2026-12-05T00:00:00.000Z",
  "attribution": "Powered by CoinGecko API"
}
```

On-chain courses add `onchain: true` and `onchainAttribution`, plus pool, security, holder, and liquidity metadata. Optional on-chain fields are `null` when unavailable.

Coin metadata comes from `/coins/markets`, not `/coins/{id}?market_data=true`, because some valid assets return 404 on the latter endpoint.

### `GET /v1/daily`

Returns the deterministic daily mystery course for the current UTC date. It uses a 30-day range, a date-derived course hash, and is persisted in SQLite. A scheduled task precomputes the next course at 00:05 UTC.

### `GET /v1/featured`

Returns six featured market cards from `/coins/markets`.

### `POST /v1/rides`

Accepts a signed ride:

```json
{
  "message": "{\"courseHash\":\"...64 hex...\",\"survivalBp\":9000,\"points\":1234,\"issuedAt\":1764892800,\"nonce\":\"nonce-12345\"}",
  "signature": "base58-encoded 64-byte Ed25519 signature",
  "publicKey": "base58-encoded 32-byte Ed25519 public key"
}
```

The signature must cover the exact `message` string. `issuedAt` must be within 600 seconds of server time. Nonces are unique. Duplicate nonces return `409`. Successful submissions return `201` with `{ "ok": true, "rank": 1 }`.

### `GET /v1/leaderboard?course=<courseHash>`

Returns the top 50 rides ordered by `survivalBp` descending, `points` descending, then oldest first.

### `POST /v1/swap/quote`

```json
{
  "inputMint": "So11111111111111111111111111111111111111112",
  "outputMint": "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v",
  "amount": "100000000",
  "slippageBps": 50
}
```

Proxies Jupiter Swap API V2 `GET /order` without a taker.

### `POST /v1/swap/build`

Same body plus `publicKey`. Proxies Jupiter `GET /order` with `taker` so the response contains an assembled base64 transaction for the client to sign.

Jupiter quotes are keyless but limited to roughly 0.5 requests per second. The proxy validates mints against CoinGecko on-chain token info. SOL and USDC are always accepted.

## Caching and limits

- In-memory TTL cache with in-flight request coalescing.
- Search: 5 minutes.
- Course: 15 minutes.
- Featured and markets: 15 minutes and 5 minutes.
- On-chain pools/OHLCV: 5 minutes.
- Token info: 10 minutes.
- Holders: 15 minutes.
- Daily courses: 2 days in SQLite.
- 60 requests per minute per client IP.
- 16 KB JSON body limit.
- 10-second upstream timeout with two retries.
- CORS is open; `OPTIONS` returns `204`.

## Attribution

Every JSON response includes:

```json
{ "attribution": "Powered by CoinGecko API" }
```

On-chain course, daily, and search responses also include:

```json
{ "onchainAttribution": "On-chain data provided by GeckoTerminal" }
```

## Deployment

Run the service with Bun behind a reverse proxy:

```sh
bun install
COINGECKO_API_KEY=... bun run start
```

The process serves HTTP directly and persists SQLite under `DB_PATH`. Ensure the data directory is writable and backed up.

# Tailride

Feel a market before you buy it. Tailride turns real CoinGecko price history into a 60-second, one-thumb riding game for Android, with a Solana Devnet wallet flow through Mobile Wallet Adapter (MWA).

Built for the **Long Tail: Seeker Mobile Apps with CoinGecko Data** track.

| Home | Ride |
| --- | --- |
| ![Home](docs/screenshots/home.png) | ![Ride](docs/screenshots/ride.png) |

| Ride report | My rides |
| --- | --- |
| ![Report](docs/screenshots/report.png) | ![My Rides](docs/screenshots/my-rides.png) |

## What it is

- Search coins, Solana tokens, stocks and commodities, or play the hidden daily ride.
- The course is built deterministically from real candles: price movement shapes the terrain, and cliffs, pumps, mud flats, boosts and liquidity drops become hazards.
- Ride with one thumb: hold to dive, release to float. A crash, a chasm or a stall ends the ride.
- The ride report separates **full-range market stats** (return, drawdown, best day, time below the start) from **how much of the course you actually rode**.
- Seal a ride with a wallet message signature to join the leaderboard, or make an optional paper buy.

## Install

- **APK:** download `app-debug.apk` from the [v1.0 release](https://github.com/spivak321c/tailscale/releases/tag/v1.0).
- Requires Android 7.0 (API 24) or newer, target SDK 36.
- The wallet flow needs an MWA-compatible Solana wallet. For testing on an emulator, install the [Mock MWA Wallet](https://github.com/solana-mobile/mock-mwa-wallet) and set a screen-lock PIN.

## Build from source

Requirements: JDK 21, Android SDK 36, and the Android Gradle plugin toolchain from the Gradle wrapper.

```sh
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The app talks to the deployed Tailride proxy at `https://tailride-proxy.simonlevi453.workers.dev` by default. Override it with the `TAILRIDE_PROXY_BASE_URL` Gradle property:

```sh
./gradlew assembleDebug -PTAILRIDE_PROXY_BASE_URL=https://your-worker.example
```

## Environment

The Android app ships no secrets: **no API key is packaged in the APK**. Market data is fetched from the Tailride proxy, which holds the CoinGecko key as a Cloudflare Worker secret.

`.env.example` documents the only environment values the toolchain knows about. All are placeholders; never commit real keys.

The proxy is a separate Bun/Cloudflare Worker project in [`tailride-proxy/`](tailride-proxy/README.md) with its own setup notes (D1, KV, `COINGECKO_API_KEY` via `wrangler secret`).

## How CoinGecko API is used

Every market-data surface is backed by CoinGecko data through the proxy:

- **Search** (`/v1/search`) for coins and tokens, via CoinGecko's coin list.
- **Course data** (`/v1/course`) for an asset and time range: candles become the terrain, hazards and price statistics. Nothing decorative: the whole course shape *is* the price series.
- **Daily ride** (`/v1/daily`) precomputed at 00:05 UTC and cached in Workers KV.
- **Featured rides** (`/v1/featured`) for the Home carousel.
- **Paper-buy pricing** (`/v1/price`) for the simulated position.

The proxy is the only component that talks to CoinGecko; it sends the key upstream as a header, never to the client. GeckoTerminal on-chain data is folded in for Solana tokens when available.

Attribution follows the [CoinGecko attribution guide](https://brand.coingecko.com/resources/attribution-guide): the CoinGecko logo and link appear in the footer of every screen and inside API responses, and GeckoTerminal is credited wherever on-chain data is shown.

## How Solana Mobile is used

- **Connect and sign with MWA**: ride sealing is a detached Ed25519 message signature (`WalletService.signMessage`), and the optional paper-buy Memo transaction is signed and sent through the wallet. There is no in-app signer and no private key ever reaches the app.
- **Devnet only**: cluster `solana:devnet`, RPC `https://api.devnet.solana.com`. Sealing never requires SOL; the Memo is best effort and the paper position is saved locally when the wallet or devnet has no funds.
- **No key custody**: the MWA authorization token and public address are stored encrypted with an Android Keystore AES-GCM key.
- **Seeker-ready**: Seeker Genesis Token detection unlocks the golden rider for SGT holders.
- Debug and release builds use the same real MWA wallet service; testing uses the Mock MWA Wallet app, never an in-app fake signer.

## What was built from 1 Dec onwards

This project started from an Android template during the hackathon. Since 1 December it has grown into:

- A deterministic game pipeline: candle-to-terrain course builder (slope caps, cliffs, landing pads, chasms, hazards), fixed-step physics, ride session with crash/chasm/stall endings, checkpoints and scoring.
- The Cloudflare Worker proxy over CoinGecko Pro, GeckoTerminal and Jupiter, with D1 ride verification and KV daily caching.
- MWA-only wallet integration: connect, message signing for seals, Devnet balance/airdrop, and Memo paper-buy transactions with local fallback.
- Ride sealing and leaderboard, Room-backed ride history, course cache and paper positions with forward migrations.
- The CoinGecko-skin design system (light default, x.com-style dark mode), all screens (Home, Garage, Ride, Report, My Rides, About) and a CI-validated debug APK.

## Checks

Android validation runs on GitHub Actions (`.github/workflows/android-validation.yml`): unit tests, then a debug APK build that is uploaded as an artifact.

## Demo video

TODO before submission: a public link to a demo video (max 3 minutes) showing the wallet flow on an Android emulator with the Mock MWA Wallet.

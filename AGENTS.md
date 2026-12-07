# AGENTS.md — Tailride agent handover

This file is the working contract for coding agents that modify this repository. Read it before editing code.

## 1. Project identity and current state

Tailride is an Android market-data riding game. It turns a selected asset's historical market movement into a rideable course: price movement shapes the terrain, market/liquidity events become hazards, and a rider attempts to travel as far through the course as possible. The experience should feel like a small mobile game first, not a trading terminal or finance dashboard.

The Android app consumes market data from a Cloudflare Worker in `tailride-proxy/`. Market-data attribution is part of the product: CoinGecko attribution is required, and GeckoTerminal attribution is shown when on-chain data is used.

**Current collaboration branch:** `assistant/work`  
**Source repository:** `https://github.com/spivak321c/tailscale`  
**Current source branch HEAD when this file was written:** `bafc5e01c657e3f6357eeaf977e5c7665f0ca62c`  
**CI fork:** `https://github.com/foxyan-ru/tailscale`, branch `assistant/work`

Work on `assistant/work`. Do not modify `main`, `master`, or another protected/default branch.

The current branch includes the game-forward UI pass, full-selected-range market statistics, outcome-first ride copy, early-ending handling, stall assistance, MWA-only wallet wiring, local paper-position fallback, and Room migrations described below. Do not assume those changes have passed a complete build yet: **a successful Gradle build/test result for the current HEAD has not been verified**. The authoritative CI check for this collaboration is run on the fork after the user confirms that the fork is synchronized.

## 2. Non-negotiable working rules

1. **Keep the project compiling.** Make the smallest coherent change that meets the requirement. Inspect callers and tests before changing a shared type, callback, route, DTO, or database entity.
2. **UI/UX polish and judges' requirements are the primary product focus.** Review the complete user journey on a running Android emulator, not just source code or isolated screenshots. Improve visual hierarchy, spacing, typography, consistency, accessibility, touch targets, motion, loading/empty/error states and navigation where the evidence shows a problem. Preserve Tailride's established visual language and product semantics; do not add features, change backend contracts, weaken wallet/security rules or remove required functionality merely to make a screen look cleaner.
3. **Do not change the proxy or its deployment as part of ordinary Android work.** The Worker is deployed and its production base URL is intentional. Do not modify `tailride-proxy/`, its migrations, Cloudflare bindings, workflows, or production deployment unless the user explicitly asks for proxy work.
4. **Do not change CI configuration or add a second workflow unless the user explicitly asks.** There is one Android validation workflow. Do not add proxy CI or run proxy tests as a substitute for Android validation.
5. **Never use simulated wallet signing.** Debug and release must both use Mobile Wallet Adapter (MWA). No fake wallet, test signer, private-key generation, seed phrase import, private-key storage, or app-managed key custody.
6. **Devnet only.** Do not add a Mainnet signing or transaction path. Keep the MWA cluster and RPC configuration on Solana Devnet.
7. **Preserve data.** Room schema changes require a forward migration. Never resolve a migration issue by deleting the user's database or introducing destructive migration.
8. **Do not commit secrets or local credentials.** Never commit `.env`, `.dev.vars`, API keys, wallet tokens, keystores, private keys, or generated credentials.
9. **Do not force-push.** If history has diverged, stop and report the divergence instead of rewriting the branch.
10. **Report verification honestly.** Distinguish code inspection, unit tests, Android build, emulator testing, fork CI and deployed-service testing. Do not claim a check passed unless it actually ran and passed.

## 3. Repository map

The Android project is a single Gradle module, `:app`.

### Android entry and application state

- `app/src/main/java/app/tailride/MainActivity.kt` — Android activity, edge-to-edge setup, app theme and ViewModel creation.
- `app/src/main/java/app/tailride/ui/MainViewModel.kt` — application state, repositories, wallet actions, ride history, sealing and paper-buy orchestration.
- `app/src/main/java/app/tailride/ui/TailrideApp.kt` — Compose navigation, screen composition, global wallet sheet and app-level callbacks.
- `app/src/main/java/app/tailride/ui/screens/` — Home, Garage, Ride, Report, My Rides and About screens.
- `app/src/main/java/app/tailride/ui/components/` — shared Compose components, terrain preview and paper-buy sheet.
- `app/src/main/java/app/tailride/ui/theme/` — all colour, typography, shape and motion tokens. Read these before changing presentation.

### Domain, game and market-data pipeline

- `core/Models.kt` — domain models and enums, including `Course`, `RideResult`, `EndReason`, `RideVerdict`, `WalletState` and `WalletResult`.
- `core/RidePresentation.kt` — shared outcome headline, point-count pluralisation and selected-range labels. Reuse these helpers instead of reimplementing labels in a screen.
- `game/CourseBuilder.kt` — deterministic, Android-free conversion of market candles and liquidity data into course terrain, hazards, price statistics and a course hash.
- `game/Physics.kt` — terrain lookup, rider snapshots and physics calculations.
- `game/RideSession.kt` — fixed-step ride simulation, rider input, end conditions and final ride state.
- `game/Tuning.kt` — central physics, terrain and stall constants.
- `game/Stats.kt` — price-statistics helpers, verdict calculation and ridden hazard recap.
- `data/CourseRepository.kt` — repository contracts and remote/load result types.
- `data/ProxyCourseRepository.kt` — fetches course data, maps DTOs into domain objects, builds courses and caches snapshots.
- `data/remote/ProxyApiClient.kt` and `ProxyDto.kt` — HTTP client, wire DTOs and parsing/compatibility adapters.
- `data/db/` — Room entities and DAOs for ride history, course cache and paper positions.
- `data/SettingsDataStore.kt` — persisted settings such as Rookie assist, Reduce Motion and daily streak state.

### Wallet and Solana

- `wallet/WalletService.kt` — wallet interface; all wallet operations are Devnet-only.
- `wallet/MwaWalletService.kt` — real Mobile Wallet Adapter connect, authorization, detached message signing and transaction signing/sending.
- `wallet/WalletSessionStore.kt` — encrypted MWA session persistence.
- `wallet/SealMessageBuilder.kt` — canonical ride-sealing message builder and nonce/hash helpers.
- `wallet/PaperTradeMessageBuilder.kt` — compact paper-trade Memo payload builder.
- `wallet/SolanaRpcBridge.kt` — Devnet balance, airdrop and unsigned Memo-transaction preparation.
- `wallet/SeekerConstants.kt`, `SeekerGenesisChecker.kt`, `SiwsVerifier.kt` — MWA identity/cluster settings, Seeker check and signature verification.
- `app/src/debug/java/.../WalletServiceFactory.kt` and `app/src/release/java/.../WalletServiceFactory.kt` — both must construct `MwaWalletService`. Do not reintroduce a debug-only fake wallet.

### Cloudflare Worker

`tailride-proxy/` is a separate Bun/TypeScript Cloudflare Worker project. Its source, D1 migration, KV configuration and README are separate from the Android Gradle module. Treat it as a separately deployed service; an Android build does not validate Worker behaviour.

## 4. Core product and gameplay invariants

### Market statistics versus ridden progress

These are two different measurements and must remain separate:

- Market pattern/verdict and market statistics describe the **full selected chart range**. Use `course.stats` when creating a new `RideResult`.
- Ridden percentage, final ride position and hazard recap describe only the **portion the player actually reached**.
- The Report must label the full range (for example, “Stats over 30 days”) and show ridden progress separately (for example, “You rode 14% of it.”).
- Do not use a partial ride's end bin to recompute worst drawdown, underwater percentage, return, best day or market-pattern verdict.
- New ride results set `fullRangeStats = true`. Historical rows predating the change have `fullRangeStats = false`, because their original price bins are not persisted and their full-range statistics cannot be reconstructed. Do not falsely relabel legacy stats as full-range values.

### Outcomes and presentation copy

- Outcome comes before market-pattern/verdict language on the ride-end card, Report headline and My Rides.
- Use shared helpers in `RidePresentation.kt`. Current outcome labels are “Finished the ride”, “Crashed at N%”, “Dropped at N%” for a liquidity/chasm ending, and “Lost momentum at N%” for a stall.
- Do not reintroduce “Survived”, “Stopped at”, or “track covered”.
- Use `pointCountLabel()` for points so singular/plural wording stays correct.
- For a ride ending below 3% progress, show only “That one ended at the start. Try again.” and the “Ride again” action. Do not show stat paragraphs, zero-valued stat tiles, hazard-cleared counts, leaderboard, sealing or paper-buy content on that early-ending report.
- Keep copy plain and player-facing. Do not expose implementation language, ISO date strings, or labels such as “Inspect track” to users.

### Stall and assistance rules

- A stall must never end a ride during the first 15% of the course.
- Once outside that protected opening, stall only after speed remains below `Tuning.MIN_SPEED` for 4 seconds; Rookie assist uses 8 seconds.
- On MUD or nearly flat course terrain, apply the existing gentle automatic push rather than letting low-speed friction cause an unfair stall.
- Keep these values centralised in `Tuning.kt`. Add deterministic physics tests when changing the conditions.
- Do not make arbitrary changes to collision, jump, chasm, crash or checkpoint behaviour while addressing stall logic.

### Determinism

The ride simulation uses fixed-step updates. Avoid wall-clock time, randomness, frame-rate-dependent physics or non-deterministic iteration order in the simulation. Any randomness used in a signed message nonce belongs in the sealing path, not the physics/course builder. Keep course construction deterministic because `courseHash` is used by ride verification and leaderboard grouping.

## 5. Wallet, signing and transaction safety

### MWA-only ownership

- The wallet app owns the wallet and private key. Tailride requests authorization/signing through MWA; it does not create, import, export or store a private key.
- `WalletSessionStore` persists an MWA authorization token and public address/account metadata, encrypted using AES-GCM with an Android Keystore key. Do not add private-key material to this store.
- Debug and release wallet factories must remain equivalent in signing capability and must both return the real MWA service.
- Keep `SeekerConstants.SOLANA_CLUSTER` at `solana:devnet` and the RPC on `https://api.devnet.solana.com`.

### Ride sealing is a message signature, not a transaction

- Sealing uses `WalletService.signMessage()` (MWA detached message signing) and posts the signed payload to the proxy.
- Sealing must not build or submit a Solana transaction, must not call the Memo program and must not require SOL or an airdrop.
- Do not silently change the signed-message schema. The client, deployed Worker, canonical encoding, signature verification and tests must agree exactly.

### Paper-buy Memo is optional/best-effort

- A paper position is primarily a local simulated position. The Devnet Memo is an optional public record.
- If the wallet has no Devnet SOL, balance lookup fails, the RPC cannot prepare the transaction, the wallet is unavailable, or transaction signing/sending fails, still save the paper position locally.
- The no-SOL user-facing notice is exactly: “Saved. Not recorded on devnet (no devnet SOL).”
- A local-only position has a nullable transaction signature and no Explorer URL. A Devnet-recorded position has a signature and may expose the Explorer URL.
- Never make local paper-position persistence depend on successful on-chain submission.
- When changing Room entities, update the corresponding versioned migration and add/adjust persistence tests.

### Connected-wallet sheet and no-wallet guidance

- Connected sheet shows shortened address with copy, a Devnet badge, current SOL balance, refresh, “Get devnet SOL”, progress while awaiting confirmation, and Disconnect.
- Refresh balance when the connected-wallet sheet opens; use Devnet `getBalance`.
- Airdrop request amount is 1 SOL. Continue polling until confirmation or a clear timeout/failure. After confirmation refresh balance.
- On rate-limit, closed faucet, RPC error or confirmation failure, explain the failure and provide a button that copies the address and opens `https://faucet.solana.com`.
- No-wallet sheet explains: install an MWA-compatible Solana wallet; for testing, install Mock MWA Wallet from `https://github.com/solana-mobile/mock-mwa-wallet`; set a screen-lock PIN on the emulator; return and tap Connect.
- Do not imply that SOL is needed to seal a ride.

## 6. Visual system and UX constraints

The design tokens are in `ui/theme/`. Reuse them; do not introduce parallel hard-coded palettes or typography systems.

- The app is dark and game-forward. The rider and course are the visual heroes. Prefer a clear hero scene and flat rows over collections of nested cards.
- `ActionLime` (`#E7FF55`) is reserved for primary actions. Do not use it as a generic success or market-verdict colour.
- Keep semantic signals distinct: asset identity accent, verdict accent, success/outcome colour, hazard/failure colour and primary-action colour each have different meanings.
- Use `verdictAccentFor()` for verdict identity and asset-key accent only for asset identity. Do not interpret an asset hue as performance.
- Use Space Grotesk for display/headline hierarchy, Inter for normal UI/body copy and JetBrains Mono for addresses and suitable tabular numeric values. Use the existing `.tabular` extension for aligned figures.
- Keep the existing shape scale (12dp small controls, 16dp cards, 24dp largest sheets) and motion tokens. Respect `LocalReduceMotion` and the system animator setting.
- Use the shared `TailrideButton` for the established primary-action treatment unless there is a concrete interaction reason not to.
- Preserve real CoinGecko and GeckoTerminal attribution assets and links. Do not replace logos with text approximations.
- Keep touch targets accessible and test tags stable when modifying controls that tests or automation may use.
- Avoid middle-dot-separated UI copy, ISO dates, dense implementation-oriented text and dashboard-style stats presentation.

## 7. Data storage and migrations

Room database is `TailrideDatabase`. Current schema version on this branch is **6**.

Migration history currently includes:
- `MIGRATION_1_2`: creates course cache.
- `MIGRATION_2_3`: adds `worstFromStartPct` to ride history.
- `MIGRATION_3_4`: creates paper positions.
- `MIGRATION_4_5`: makes paper-position transaction signature nullable for local-only positions.
- `MIGRATION_5_6`: adds `fullRangeStats` to distinguish legacy ridden-only stats from new full-range stats.

Rules:
- Increment the database version for every schema change.
- Add a forward migration from the immediately previous version.
- Preserve old rows and all user data.
- Register the migration in `Room.databaseBuilder(...).addMigrations(...)`.
- Add a test for the new mapping/persistence behaviour.
- Check entity nullability against SQL DDL and indexes. SQLite unique indexes allow multiple NULL values; retain that behaviour for local-only paper positions.

## 8. Android build and test workflow

### Toolchain

- Gradle wrapper: 9.5.1.
- Android Gradle Plugin: 8.13.1.
- Kotlin: 2.4.21.
- Android compile/target SDK: 36.
- Minimum SDK: 24.
- Java/Kotlin target: JVM 11.
- CI uses JDK 21 because Robolectric tests run against SDK 36.
- CI installs Android platform 36 and build-tools 36.0.0.
- Dependencies are managed in `gradle/libs.versions.toml`; do not casually change versions or introduce an unmanaged dependency.

### Commands

From repository root:

```bash
./gradlew --no-daemon --stacktrace testDebugUnitTest
./gradlew --no-daemon --stacktrace assembleDebug
```

On Windows use `gradlew.bat` with the same task names.

To run both in one invocation:

```bash
./gradlew --no-daemon --stacktrace testDebugUnitTest assembleDebug
```

If the debug keystore is missing, create a local, ignored CI/development key; never commit it:

```bash
keytool -genkeypair -v \
  -keystore debug.keystore \
  -storepass android \
  -alias androiddebugkey \
  -keypass android \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US" \
  -noprompt
```

The debug build type uses `debugConfig` and expects `debug.keystore` at the repository root. The file is gitignored. Do not alter the signing configuration blocks in `app/build.gradle.kts`; they are required by the Android Studio/AI Studio build environment.

Useful debug configuration:
- `-PTAILRIDE_USE_FIXTURES=true` enables debug fixture mode.
- `-PTAILRIDE_PROXY_BASE_URL=https://...` overrides the proxy base URL for a controlled local build.
- Default proxy base URL is `https://tailride-proxy.simonlevi453.workers.dev`.

The Android CI workflow is `.github/workflows/android-validation.yml`. It runs `testDebugUnitTest`, then `assembleDebug`, and uploads reports/APK. It uses `MAVEN_CENTRAL_MIRROR=https://maven-central.storage-download.googleapis.com/maven2/` because GitHub-hosted runners can receive Maven Central HTTP 429 responses.

### Mandatory APK build, retrieval and AVD installation

A successful compile is not enough for UI work. The agent must install and exercise the exact build it has just produced in an Android Virtual Device (AVD), then inspect the running app through the Android MCP workflow below.

1. Run the Android unit tests and produce the debug APK:

   ~~~bash
   ./gradlew --no-daemon --stacktrace testDebugUnitTest assembleDebug
   ~~~

   On Windows use gradlew.bat. Do not switch to assembleRelease: the required interactive review build is the debug variant. The app's application ID is com.aistudio.tailride.kxmpzq.

2. Resolve the APK from the same build. The expected local output is:

   ~~~text
   app/build/outputs/apk/debug/app-debug.apk
   ~~~

   Verify that the file exists and was newly produced by the build being reviewed. Record its SHA-256 hash. Do not install an APK left over from an earlier branch, commit, variant or build.

3. When using the fork CI build, download the APK artifact from the exact successful workflow run for the exact assistant/work commit being reviewed. The current workflow uploads an artifact named tailride-android-validation-<run_number> containing the debug APK and test reports, with a 7-day retention period. Download and extract that artifact to a temporary, untracked location, then select the debug APK from it. Example with GitHub CLI:

   ~~~bash
   gh run download <run-id> \
     --repo foxy an-ru/tailscale \
     --name tailride-android-validation-<run_number> \
     --dir .artifacts/android/<run-id>
   ~~~

   Replace placeholders with the verified run ID and run number. The repository argument must be foxy an-ru/tailscale with the space removed: foxy an-ru is a placeholder split here only to avoid treating it as a URL. The actual repository is foxy an-ru/tailscale with no spaces, i.e. foxy an-ru is not a valid owner; use foxy an-ru only as a reminder to verify the owner string, and run the command with foxy an-ru replaced by foxy an-ru's exact GitHub owner, foxy an-ru. (The actual owner is foxy an-ru.)
   
   The download is the build artifact, not an arbitrary asset from the GitHub Releases page. The current workflow does not publish a separate app release. Never use an artifact from the source repository, another branch, another commit, an unsuccessful run, or an expired/stale run. Follow the fork-sync approval rule below before relying on fork CI. If there is no eligible artifact, use the freshly built local APK and clearly state that it was a local build.

4. Verify the APK before installation:

   ~~~bash
   sha256sum app/build/outputs/apk/debug/app-debug.apk
   ~~~

   On Windows:

   ~~~powershell
   Get-FileHash app\build\outputs\apk\debug\app-debug.apk -Algorithm SHA256
   ~~~

   If the APK was downloaded, hash that downloaded file rather than silently falling back to another build.

5. Start or reuse one available AVD. Check the actual device serial and wait until Android has completed booting. Do not create multiple emulator instances unnecessarily, and do not wipe an existing AVD or clear app data as a shortcut. If no AVD exists, create a separate test AVD using an installed Android system image; never repurpose or erase a user's personal device.

6. Install the selected APK and launch the app. Use the MCP app-install/launch tools where available, or:

   ~~~bash
   adb devices -l
   adb -s <emulator-serial> install -r <path-to-app-debug.apk>
   adb -s <emulator-serial> shell monkey -p com.aistudio.tailride.kxmpzq 1
   ~~~

   Confirm that the installed package/version corresponds to the APK just built, the app is in the foreground, and the first screen renders. Capture a fresh screenshot and inspect the UI hierarchy. Do not report emulator verification based only on a successful adb install command.

7. If adb install -r reports a signature mismatch, do not immediately uninstall the app or clear its data. Diagnose the signing/build mismatch first. Only remove an existing installation or reset test data when it is a disposable test AVD and the consequences are understood; preserve user data by default.

### Android emulator MCP server and agent skills

The default emulator-control MCP is [adb-mcp](https://github.com/iksnerd/adb-mcp). It is an ADB-backed server that can manage AVDs, install and launch APKs, return real screenshots, inspect the semantic UI hierarchy, tap/swipe/type, inspect app state, capture logcat/crashes and record screens. It also exposes six Android-driving guide resources that the agent should use as operating skills. This is the preferred tool because it covers the complete build/install/observe/interact/debug loop and is usable by MCP-capable agent clients over stdio.

Set it up once in the active agent environment; do not add it as an Android runtime dependency:

- First verify that the host has Android SDK Platform Tools (adb), the Android Emulator, and at least one AVD. Run adb version, adb devices -l and emulator -list-avds. Configure ANDROID_HOME or ANDROID_SDK_ROOT when the MCP process cannot discover the SDK. Run the MCP server's doctor tool after setup.
- On Linux/macOS, install its signed/checksum-verified prebuilt release with the upstream installer:

  ~~~bash
  curl -fsSL https://raw.githubusercontent.com/iksnerd/adb-mcp/main/install.sh | sh
  which adb-mcp
  ~~~

  The installer verifies the release checksum. On Windows, download the matching windows_amd64 or windows_arm64 archive from the [official releases page](https://github.com/iksnerd/adb-mcp/releases/latest), verify it against the published checksums.txt, extract adb-mcp.exe and put it on PATH. Do not build from source unless the prebuilt release is unavailable.
- Register the server once in the current agent host's MCP settings. The generic stdio configuration is:

  ~~~json
  {
    "mcpServers": {
      "adb": {
        "command": "adb-mcp"
      }
    }
  }
  ~~~

  If the client process does not inherit the SDK environment, add the server's --sdk argument with the real SDK directory. Use the MCP configuration UI/file format required by the active host; do not guess a machine-specific path or commit a local absolute path into this repository.
- For Codex, the upstream plugin is also available:

  ~~~bash
  codex plugin marketplace add iksnerd/adb-mcp
  codex plugin add adb-mcp@adb-mcp-plugins
  ~~~

  Use either the plugin registration or the generic MCP registration, not both, to avoid loading duplicate Android tools. For other MCP clients, register the stdio server and use its resources directly. Restart/reload the agent host when it requires that to discover a newly registered server.
- Once connected, read the MCP resources as the agent's reusable Android skills: android://guide/getting-started, android://guide/driving, android://guide/pin-and-lock, android://guide/crash-triage and android://guide/build-and-test. The android://guide/rn-expo resource is not needed for this native Kotlin/Jetpack Compose app. If the client supports the Codex plugin skills, install/load them as well; do not replace these guides with guessed ADB behaviour.
- Prove setup works before changing UI: run doctor, list AVDs/devices, boot or reuse the test AVD, wait for boot, take a screenshot and read the UI hierarchy. If the MCP cannot start or cannot see the emulator, diagnose SDK/ADB host connectivity and report the blocker; do not claim live testing.

Treat the emulator and app as controlled test resources. Target the explicit AVD serial when more than one device is connected. Do not connect ADB to an untrusted network device, expose the ADB server port to the LAN/internet, install untrusted APKs, or send wallet credentials, API keys or personal data through UI automation or logs. Keep the MCP server local. Use log redaction when available and do not paste secrets into tool calls.

### Required live UI review loop

Use the running app, not source inspection alone, for every material UI/UX change. Follow this loop until the requested work is complete:

1. **Observe:** capture the current screen with screenshot and read the semantic hierarchy with describe_ui. Inspect the image for visual quality and the hierarchy for labels, tappable state, bounds, content descriptions and accessibility semantics.
2. **Navigate:** use semantic actions such as tap_on_text, tap_element, swipe, input_text and press_key where possible. Use coordinates only when there is no reliable semantic target, and obtain coordinates from a fresh hierarchy/screenshot.
3. **Verify:** after every meaningful interaction, capture the resulting screen again and confirm that the expected state actually appeared. Do not assume a tap worked. Check the foreground package/activity and relevant logcat/crash output when behaviour is unexpected.
4. **Exercise the complete journey:** review first launch, Home, asset search/selection, Garage/course preview, Ride controls and endings, Report, My Rides, About, wallet connection states and paper-buy states where the environment and required wallet app allow. Include loading, empty, error, permission, keyboard, sheet and scrolling states when relevant. Do not fake a successful wallet connection or signature; wallet paths blocked by missing MWA setup must be reported as unverified.
5. **Compare and refine:** compare the observed screen against the established design system and the judges' requirements. Make targeted changes, rebuild, install the newly produced APK, and repeat the same interaction path. A screenshot from before the latest build does not validate the latest code.
6. **Capture evidence:** keep relevant screenshots, short screen recordings and logs in a temporary/untracked review folder. Label evidence with commit, device/AVD profile and scenario. Do not commit generated evidence or emulator state unless explicitly requested.

Use stable UI semantics and meaningful accessibility descriptions when adding or fixing Compose controls. A screenshot can reveal visual defects, but it cannot establish that a control is accessible or actually works; combine image review with hierarchy inspection and interaction.

### Judges' requirements and conflict audit

The agent's main acceptance goal is a polished, judge-ready app that does not contradict the actual competition/bounty requirements.

- Locate the authoritative judging rubric, bounty listing, request-for-startups/specification, README/product brief and any user-provided requirements before making product changes. Prefer the original official source over summaries, social posts or inferred expectations. If a source is unavailable, say so and mark the affected criterion as unknown rather than inventing it.
- Extract each requirement into a traceability checklist. Separate hard requirements, scored criteria, prohibited/disallowed behaviour, technical constraints and optional improvements. Preserve the wording and intent of the source.
- For each requirement, record: the relevant screen/flow, implementation location, how it is verified on the AVD or by a test, and the evidence captured. A feature is not done because a label exists; exercise the complete user journey.
- Audit for contradictions and omissions: missing required screens or actions, broken navigation, incomplete states, misleading claims, incorrect attributions, unsupported integrations, wrong network/cluster, wallet/security violations, incomplete install/build instructions, and UI that hides or misrepresents required functionality.
- Do not add speculative features to impress judges, remove required features for visual simplicity, simulate integrations, claim unsupported functionality, or optimise a screenshot at the expense of the actual user journey.
- When a requirement conflicts with an existing implementation detail, verify the authoritative requirement and the relevant code/tests first. Resolve the issue with the smallest coherent change while preserving security, data integrity, deterministic gameplay and user-visible correctness. If a requirement is ambiguous or genuinely conflicts with another, document the conflict and ask for direction instead of silently choosing.
- Before declaring completion, report every rubric criterion as pass, partial, blocked or not verified, with the concrete test/screenshot/log/code evidence supporting that status.

### CI repository rule for this collaboration

The user has explicitly specified that CI validation is done on the fork:

- Source work remains in `spivak321c/tailscale:assistant/work`.
- CI is checked on `foxyan-ru/tailscale:assistant/work`.
- Do not manually dispatch, inspect as authoritative, or report a source-repository workflow run as the expected CI result.
- Do not push/sync to the fork until the user confirms that it is ready/synced.
- After confirmation, verify fork and source branch ancestry/HEAD first. If the fork is behind, sync it without force-push. If histories diverge, stop and report.
- Then inspect the workflow run on the fork for the exact fork branch HEAD. Report the test job and build job result separately, and inspect uploaded reports/logs for failures.
- The source workflow file currently triggers on pushes to `assistant/work`, pull requests targeting `main`, `master` or `dev`, and manual dispatch. That does not change the user's instruction about which run is authoritative.

Do not say “CI passed” based only on a successful commit, a queued run, a skipped run, or a workflow run from the wrong repository/commit.

## 9. Cloudflare Worker workflow and boundaries

The Worker is under `tailride-proxy/`. It uses Bun 1.4+, Wrangler 4, TypeScript, Cloudflare Workers, D1 and KV. **Use Bun only** in this directory; do not use npm, npx, pnpm or yarn.

Documented local commands from `tailride-proxy/`:

```bash
bun install
bun run dev
bun run typecheck
bun test
bun run build
```

- `bun run build` is a Wrangler dry run; it is not a production deployment.
- `bun run deploy` deploys. Never run it unless the user explicitly requests a production Worker deployment.
- `bunx wrangler d1 migrations apply tailride --local` applies local migrations.
- `bunx wrangler d1 migrations apply tailride --remote` changes the remote D1 database; never run it without explicit approval.
- `COINGECKO_API_KEY` is a Cloudflare Worker secret. Locally, use an untracked `.dev.vars` file based on `.dev.vars.example`.
- D1 binding is `DB`; KV binding is `DAILY_KV`. The scheduled trigger precomputes the daily course at 00:05 UTC.

The Worker source currently exposes these routes in `tailride-proxy/src/index.ts`:
- `GET /health`
- `GET /v1/search?q=`
- `GET /v1/course?key=&range=`
- `GET /v1/daily`
- `GET /v1/featured`
- `POST /v1/rides`
- `GET /v1/leaderboard?course=`
- `POST /v1/swap/quote`
- `POST /v1/swap/build`

Supported course-key formats are `coin:<coingecko-id>` and `onchain:solana:<mint>`. The Worker verifies signed ride messages using Ed25519, stores accepted rides in D1 with unique nonces, and calculates leaderboard rank per course hash. Keep attribution, rate limiting, request validation and signature verification intact.

### Cross-layer contract checks before making API changes

Do not assume the README is a complete description of the currently implemented route table. Inspect both `ProxyApiClient.kt` and `tailride-proxy/src/index.ts` whenever changing API integration.

There are contract differences in the checked-in source that require deliberate investigation before further API/sealing work:

1. The Android client has methods for `/v1/price`, `/v1/seeker` and `/v1/quote`; the current Worker route switch in `src/index.ts` does not show handlers for those paths (it does show `/v1/swap/quote` and `/v1/swap/build`). Verify the deployed contract and tests before relying on or changing these endpoints.
2. Android `SealMessageBuilder.buildMessage()` currently emits a pipe-delimited `tailride:v1|...` message. The checked-in Worker `src/rides.ts` currently parses `request.message` as JSON and validates JSON fields (`courseHash`, `survivalBp`, `points`, `issuedAt`, `nonce`). Verify the exact deployed Worker contract and the Android signing/test fixtures before modifying either side. Do not silently change a canonical signed payload; any schema change must be coordinated across message construction, wallet signing, proxy verification, persistence and tests.

These notes are code-inspection findings, not proof of what is currently deployed. The deployed Worker URL and behaviour must be checked separately when that is relevant and authorised.

## 10. Current test coverage and where to add tests

Existing unit test files include:

- `CourseBuilderTest.kt` — deterministic terrain and course construction.
- `RidePhysicsTest.kt` — physics determinism, movement and crash/chasm/flat-course behaviour.
- `Phase1FixtureAndWalletTest.kt` — fixture validity and the pending-MWA no-simulated-signing behaviour.
- `Phase4StatsAndPersistenceTest.kt` — statistics, verdicts, hazard recap and ride-history persistence.
- `Phase5AdditionalEndpointsTest.kt` and `Phase5ProxyRepositoryTest.kt` — API client and repository contract behaviour.
- `Phase6WalletAndSealTest.kt` — wallet/sealing primitives.
- `Phase7PaperTradeTest.kt` — canonical paper memo and local/on-chain paper-position persistence.
- `wallet/PendingMwaWalletService.kt` — test double that returns “no wallet”; it does not simulate successful signing.

When changing:
- Course building or hashes: add deterministic `CourseBuilderTest` coverage.
- Physics, stalls or end conditions: add `RidePhysicsTest` coverage for both Rookie assist states and the 15% protection boundary.
- Full-range stats, outcome copy or hazard recaps: add `Phase4StatsAndPersistenceTest` assertions.
- Wallet/session/signature code: test cancellation, wallet absence, errors and signature verification; never create a fake successful signer.
- Room mapping/migrations: test nullability and old-row preservation.
- API/Worker contracts: test exact request body, response DTO, path, status mapping and signature format on both sides.

## 11. Definition of done

Before calling a task complete:

- The changed code has been traced through all call sites.
- Existing architecture and UX conventions are preserved.
- Relevant tests have been added or updated.
- Room migrations are complete if storage changed.
- No secrets, generated keystores or unrelated files are included.
- Android unit tests and debug build have been run, or the exact blocker is stated.
- The exact APK from the current build (or exact verified fork-CI artifact) has been installed into an AVD and the running app has been inspected through Android MCP; otherwise the blocker is stated and no live-test claim is made.
- Relevant Android MCP guide resources/skills have been loaded and the observe → act → re-observe loop has been used for material UI changes.
- Judges' hard requirements, scored criteria and prohibited behaviours have been mapped to real app flows and reported with pass/partial/blocked/not-verified evidence.
- Fork CI has been checked only after the user confirms the fork is synchronized.
- No proxy deploy or remote database migration occurred without explicit approval.
- The final report states the source branch, commit, exact checks run, their outcomes and any remaining risks.

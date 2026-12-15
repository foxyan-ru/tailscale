# Tailride Trailhead: Gameplay Guardrails (authoritative)

**Read this first. If anything else in this bundle conflicts with this file, this file wins.**
The Trailhead bundle is a *presentation layer*. It restyles screens. It must not change how the game plays, scores, signs, stores or fetches.

## 1. Protected, do not edit

| Path | Why |
|---|---|
| `app/src/main/java/app/tailride/game/**` (CourseBuilder, Physics, RideSession, Stats, Tuning) | Deterministic simulation, terrain, scoring, end conditions |
| `app/src/main/java/app/tailride/wallet/**` | MWA, SIWS, seal and paper-trade messages |
| `app/src/main/java/app/tailride/data/**` | Repositories, API client, Room, settings store. **One owner-approved exception:** add a single boolean `sound_enabled` key (default true) to `SettingsDataStore` and its ViewModel plumbing. Nothing else under `data/` may change. |
| `app/src/main/java/app/tailride/core/**` | Models and shared constants |
| `tailride-proxy/**`, Room schema and migrations | Backend contract |
| Existing unit tests | They are the safety net (`RidePhysicsTest`, `CourseBuilderTest`, ...) |

If a UI need seems to require touching any of these, **stop and ask**.

## 2. Gameplay invariants

1. The simulation is fixed-step (1/120 s) and deterministic. Do not move, rewrite or "optimise" the loop. Do not add frame-rate-dependent maths (`dt * k` lerps).
2. Rider position, angle, grounded/airborne state, speed, combo, points, perfect landings, checkpoints, stall and end reason come from `RideSession` / `RiderSnapshot` only.
3. The terrain you draw is the polyline the physics uses (`course.x/y` through `TerrainLookup`). No smoothing, no resampling, no price-to-pixel mapping. A drawn surface that differs from the collision surface makes crashes feel unfair.
4. Input is exactly `setHeld(true/false)` from pointer down/up, as `RideScreen.kt` does today. Never call `setHeld` while paused.
5. Scoring, combo, survival %, outcome copy helpers and the 3% early-end rule are unchanged.
6. The ride is saved when it ends (before any tap). Do not move that call.
7. Pause = stop calling `stepFixed`, nothing else. On resume require a fresh press.

## 3. Removed from the product (do not build)

- Trail calls / forecasts: the "Will $X close higher or lower in 5 days?" card, fog, 10 s timer, +250 points, "calls" counter, Called/Missed stamps. Reasons: it adds scoring, pauses the simulation, turns the game into a price-prediction bet, its answer is already drawn on the terrain ahead, and it leaks prices on mystery rides.
- The demo ride model: speed lerp, distance/score/combo formulas, offset maths, Catmull-Rom smoothing, `PX_PER_DOLLAR`, `$62/$52/$42` grid labels.
- Toast-only finish ("Finished the trail / Ride it again"). Use the real end cards.
- One-tap "Pocket $50". Paper buy goes through the existing sheet.
- Demo data: APEX-FIX, Apex Layer, Steady Climber, Calm Gold, Volatile Crash, 7xKX…AsU, 2.0 SOL, No. 014, fixed leaderboard, token P&L.

## 4. Mystery rides

When `daily.mystery == true` (or the ride is launched with `mystery=true`), nothing identifies the asset before the Report:

| Screen | Rule |
|---|---|
| Home ticket | Tear reveals route facts only (`{n} hazards · 4 camps`). Never the name. |
| Garage | "?" avatar, "Mystery track", "The reveal comes at the finish". |
| Ride | HUD reads `MYSTERY · {range}`. No price. No `$` text anywhere on the terrain. |
| Report | First place the asset is named. |

Named (non-mystery) rides show real names and live price.

## 5. Ride rendering must keep

- Slope colouring (rising vs falling) **and** direction ticks. A single cream line is not acceptable.
- Every hazard: cliff, pump/launch ramp, mud, chasm gap, boost, checkpoint flags; and all six hazard callout pills.
- Combo pill, points, perfect-landing feedback, crash flash/shake, Rookie-assist-saved banner.
- Airborne, grounded and crashed rider poses.
- Reduce motion removes *decorative* motion only; never freeze terrain or rider.

## 6. Existing features that must survive the redesign

Garage risk chips (tap to expand) · snapshot/offline banners · loading/error/Retry with range chips still visible · daily range lock · hazard recap on the Report · leaderboard · Share · Journal filters (5+ rides), Sealed only, sort, Paper positions tab, zero-ride state · Seeker/golden-rider label · wallet sheet (balance, airdrop, disconnect) and not-installed sheet.

## 7. Wallet and money honesty

- Devnet only. Never simulate a signature. "Sealed" appears only after the proxy confirms.
- Seal while disconnected: connect, then **resume the seal automatically**.
- Paper buy trigger must contain the word "paper" and open the existing `PaperBuySheet`.
- No language that implies real money, profit or advice. Keep "No real money", "Not financial advice".

## 8. Defaults that must not change

Reduce motion = **off**. Appearance = **"light"** (stored values stay `light`/`dark`/`system`; Day = light, Dusk = dark). Rookie assist = **on** (shown as "Training wheels").

## 9. Attribution

Official CoinGecko lockup + link on every screen that shows market data, **including Journal and the share card**. GeckoTerminal wherever on-chain data is shown, **including the share card**. Text-only attribution is not enough.

## 10. Accessibility floor

Touch targets ≥ 44 dp (extend hit areas, keep visuals). Real buttons/switches with roles and selected state. Essential micro-labels ≥ 10 sp; keep the composition. Bundle fonts with their OFL licences.

## 11. Sound (owner-approved)

Effects only, no music. Use the pre-rendered WAVs in `assets/sounds/rendered/` (copy unchanged to `app/src/main/res/raw/`), played through `SoundPool` with one shared volume. Triggers: `blip` taps/chips/toggles/search/trail cards; `tear` then `chime` (+220 ms) on the first ticket tear; `whoosh` on Head out, ride start and Ride again; `coin` on a perfect landing / combo increase and on a confirmed paper buy; `thud` on crash/chasm/stall end; `chime` on finish; `stamp` on a confirmed seal and on Journal stamp-card taps. Edge-triggered only. Triggered from UI event handlers or from the existing HUD update that reads `RideSession` fields; **never inside `stepFixed`, never from `game/`**. Audio must never block signing, sealing, saving or ride completion. A Sound toggle in the Guide persists `sound_enabled`. Haptics are not approved.

## 12. Naming (owner decisions)

"Seal" everywhere: `Seal this ride`, `Connect to seal`, `Sealed`. UI-only renames: Training wheels = Rookie assist, camps = checkpoints. Code identifiers and stored keys do not change.

## 13. Verification (this repo's rules)

No local builds and no local tests. Compilation and tests happen only in fork CI (`foxyan-ru/tailscale:assistant/work`, job `android-build-and-test`) after the owner confirms the fork is synchronized. Report verification honestly: code inspection, CI, emulator.

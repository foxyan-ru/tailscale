# Trailhead Phase 0 - Recon

**Task:** Trailhead UI redesign of Tailride (presentation layer only).
**Working branch:** `trailhead-ui` (user-directed; the spec's READ FIRST item says `assistant/work`, but the user explicitly created `trailhead-ui` and the prompt's CI section names `foxyan-ru/tailscale:trailhead-ui`).
**Base commit:** `94cad5d` (`feat(report): rebuild ride report from the V1 spec direction`), the `assistant/work` HEAD at the start of this task.
**Spec bundle:** `docs/trailhead-spec/` (copied from `.artifacts/ui-demos/newspec/docs/trailhead-spec-clean/`).
**Authority order used:** `GAMEPLAY-GUARDRAILS.md` > `layout-spec.json` / `design-tokens.json` > `reference-analysis.md`; repo code verified over prose.

**Sources read for this recon:** GAMEPLAY-GUARDRAILS.md, CHANGELOG.md, layout-spec.json (all six screens, shared components, state matrix, acceptance checklist, implementation gaps, guardrails block, app shell), design-tokens.json (themes, semantic roles, typography scale, spacing, radii, shadows, motion, accessibility, invariants), reference-analysis.md, asset-inventory.md, sounds.md, AGENTS.md, README.md, core/Models.kt, core/RidePresentation.kt, core/PaperPosition.kt, game/RideSession.kt, game/Physics.kt, game/Tuning.kt, game/Stats.kt, data/SettingsDataStore.kt, data/RiskChipBuilder.kt, part of data/ProxyCourseRepository.kt, ui/TailrideApp.kt, ui/MainViewModel.kt, every file in ui/screens/, ui/components/, ui/share/, and the theme files.

---

## (a) Element mapping

Legend for **Action**: `KEEP` = restyle/preserve existing; `RESTYLE` = same data, new Trailhead presentation; `NEW-VISUAL` = static illustration/copy from the spec, no new data; `WIRE` = small UI plumbing needed; `GAP` = see section (b); `CONFLICT` = see section (c).

### Shell, navigation and attribution

| Spec element | Existing composable | Existing data source / binding | Action |
| --- | --- | --- | --- |
| Phone artboard 390x844, edge-to-edge, 16dp side padding, 13dp gap | `MainActivity.kt:29` edge-to-edge; screens use their own padding; `TailrideApp.kt:195` Scaffold | `WindowInsets.safeDrawing` | RESTYLE (responsive, not fixed width) |
| Dock: Trailhead, Journal, GO, Wallet, Guide | `TailrideApp.kt:200-249` Material3 `NavigationBar`; tabs at `106-129` | `currentRoute`; `navController` | RESTYLE + WIRE (GO/Wallet) |
| Dock active states | `TailrideApp.kt:210` `selected = currentRoute == tab.route` | route equality | KEEP semantics, restyle |
| GO raised centre action | none | daily completion `dailyStreak.lastCompletedDate`; `rideHistory`; Home search focus | WIRE (see D2 / b10) |
| Wallet dock item | `TailrideApp.kt:173` `handleWalletClick`; `WalletSheet`; `WalletNotInstalledSheet` | `walletState`, `connectedWalletState` | WIRE to existing wallet UI (D3) |
| Attribution strip (per screen copy) | `TailrideComponents.kt:524 AttributionFooter` | `R.drawable.cg_logo`, `R.drawable.gt_logo`, `TailrideConstants.*_ATTRIBUTION_URL` | RESTYLE; add where missing |
| CoinGecko / GeckoTerminal official marks | vector drawables `cg_logo.xml`, `gt_logo.xml` | `AttributionFooter`, About rows, share card | KEEP + extend to Journal / share card |
| Day / Dusk / System theme | `MainActivity.kt:37-46`; `Theme.kt:74 TailrideTheme`; `Color.kt:94 TailrideColors` | `appearance` StateFlow; stored `light`/`dark`/`system` | RESTYLE mapping Day=light, Dusk=dark |
| Reduce motion | `Motion.kt:53 LocalReduceMotion`; `Motion.kt:56 rememberEffectiveReduceMotion` | `reduceMotionEnabled` + system animator scale | KEEP default off |
| Typography (Bricolage / Inter / Caveat) | `Type.kt:60 TailrideTypography` (Inter + Space Grotesk + JetBrains Mono) | `R.font.*` | RESTYLE; Bricolage/Caveat missing (b6) |
| Motion tokens | `Motion.kt:17 MotionTokens` | fixed constants | RESTYLE to Trailhead durations/easings; keep Reduce Motion gates |
| Shapes | `Shape.kt:8 TailrideShapes` | Material shapes | RESTYLE to Trailhead radii |

### Home / Trailhead - `HomeScreen.kt`

| Spec element | Existing composable | Existing data source / binding | Action |
| --- | --- | --- | --- |
| appHeader: sun mark, `tailride`, `Pick a trail` | `HomeScreen.kt:123-144` Row; `TailrideGlyph` | `R.string.app_name`; wallet chip | RESTYLE |
| Wallet chip | `TailrideComponents.kt:562 ConnectWalletChip` | `WalletState` (`Models.kt:277`) | RESTYLE |
| Ticket card (hero, gradient, notches, barcode) | `HomeScreen.kt:436 DailyRideCard`; art `581 MysteryHeroScene` | `DailyChallenge` (`Models.kt:208`) | RESTYLE |
| Ticket badge `Today's expedition` | `HomeScreen.kt:492-514` badge | static copy | RESTYLE |
| Ticket `No. 014` | none | no edition field | GAP (b2: omit) |
| Ticket headline / sub / mystery rules | `HomeScreen.kt:515-528`; `daily.mystery` | `daily.asset.name`, `daily.range.label`, `daily.mystery` | RESTYLE + verify R5 |
| Ticket tear state + `Revealed` stamp | none (card navigates immediately, `HomeScreen.kt:466-474`) | local UI state only | WIRE/NEW-VISUAL |
| Torn route facts `{hazards} hazards · {camps} camps` | none on Home | needs a loaded `Course` (hazards/checkpoints) | GAP (b1) |
| Streak flame + `6 days streak` | `HomeScreen.kt:530-547` streak row; `TailrideApp.kt:140` dailyStreak | `DailyStreak.count` (`SettingsDataStore.kt:21`) | RESTYLE |
| Ticket art: sun, ridge, rider | `HomeScreen.kt:581-650` Canvas | static | RESTYLE (ridge SVG available) |
| Search field | `HomeScreen.kt:278 SearchBarField` | `uiState.searchQuery`, `onSearchQueryChanged` | RESTYLE |
| Search results / states | `HomeScreen.kt:159-204`; `335 SearchResultCard` | `uiState.searchState: RemoteState<List<AssetRef>>` | RESTYLE; keep inline (c4) |
| Section head `Trail markers` + hand note | `HomeScreen.kt:217-224` `featured_rides_title` | static | RESTYLE |
| Trail marker cards (real name, symbol, kind, mini) | `HomeScreen.kt:669 FeaturedRideCard` | `uiState.featuredState: RemoteState<List<AssetRef>>` | RESTYLE; neutral track mini (b3) |
| Loading / error / retry states | `HomeScreen.kt:226-269`; `TransportStateCard` | `RemoteState.*` | KEEP, restyle |
| Home attribution | `HomeScreen.kt:273` | `hasOnchainOnScreen` | KEEP |

### Garage / Base camp - `GarageScreen.kt`

| Spec element | Existing composable | Existing data source / binding | Action |
| --- | --- | --- | --- |
| pageHeader: back, `Base camp`, `Pack your ride`, wallet chip | `GarageScreen.kt:113-142` | `onBack`, `walletState` | RESTYLE |
| Identity row: avatar, name, sub, sticker | `GarageScreen.kt:207-248` | `loaded.asset` (`AssetRef`), `hideIdentity = isMystery \|\| loaded.isMystery` | RESTYLE |
| Mystery variant: `?`, `Mystery track`, reveal copy | `GarageScreen.kt:212-239` | `loaded.isMystery` | KEEP + verify R5 |
| `Volatile` sticker | none | no volatility classification on `LoadedCourse` | GAP (b4) |
| Map box: real course, hazard flags, checkpoint camps, you-dot at start | `GarageScreen.kt:192-269`; `CourseTerrainPreview` (`RideTerrainPreview.kt:25`) | `course.x/y`, `course.hazards`, `course.checkpoints` | WIRE (add checkpoints/marks; real terrain already) |
| Map note `{hazards} hazards · {camps} camps` | `GarageScreen.kt:253-262` headline copy | `course.hazards.size`; `course.checkpoints.size` | WIRE |
| Field notes: Return / Worst dip / Best move | `GarageScreen.kt:271-304` StatStripCell | `course.stats.returnPct`, `maxDrawdownPct`, `bestBinMovePct` (`Models.kt:119`) | RESTYLE |
| Route length chips 7D/30D/90D/1Y/MAX | `GarageScreen.kt:317-350` | `TimeRange.entries`; `selectedRange` | RESTYLE |
| Daily range lock | none | daily identity is in `uiState.dailyState` (`MainViewModel.kt:104`) | WIRE (c10) |
| Training wheels toggle | `GarageScreen.kt:352-391` Material3 `Switch` | `rookieAssist` StateFlow; `onRookieAssistChanged` | RESTYLE + rename string |
| Assist sub copy | `R.string.garage_rookie_assist_desc` | static | RESTYLE |
| Field tip card | none | static spec copy | NEW-VISUAL |
| Sticky `Head out` | `GarageScreen.kt:393-398` TailrideButton (in scroll) | `onStartRide` | RESTYLE + make sticky |
| Risk chips (tap to expand) | `GarageScreen.kt:306-315`; `TailrideComponents.kt:149 RiskChip` (tooltip) | `loaded.riskChips` from `RiskChipBuilder` | RESTYLE + change to tap-expand |
| Snapshot / offline banners | `GarageScreen.kt:185-190` `SampleSnapshotBanner` | `loaded.isSavedSnapshot`, `isSampleSnapshot`, `snapshotDateLabel` | KEEP |
| Loading / error / retry with range chips still visible | `GarageScreen.kt:144-170` | `CourseLoadResult.*` | RESTYLE (range chips are currently absent on error) |
| Garage attribution | `GarageScreen.kt:403-408` | `loaded.attributionText`, onchain text | KEEP |

### Ride / On trail - `RideScreen.kt`

| Spec element | Existing composable | Existing data source / binding | Action |
| --- | --- | --- | --- |
| Sky gradient | `RideScreen.kt:739-747` Canvas | progress-based blend | RESTYLE (fixed day/dusk gradient) |
| Stars (dusk only) | `RideScreen.kt:1320-1331` parallax stars | `renderCache.starXNorm/...` | RESTYLE |
| Sun | none | static | NEW-VISUAL |
| Clouds | `RideScreen.kt:1333-1342` | parallax | RESTYLE |
| Birds (day only) | none | static | NEW-VISUAL |
| Back hills | `RideScreen.kt:1344-1351` | parallax | RESTYLE |
| Chart grid (decorative, no labels) | none | static | NEW-VISUAL |
| Front terrain polyline + slope colours + ticks | `RideScreen.kt:145-310 CourseRenderCache`; drawn `778-821` | `course.x/y` via `TerrainLookup` (`Physics.kt:14`) | KEEP (R6 / R3) + restyle |
| Cliff / pump / mud / chasm / boost / checkpoint marks | `RideScreen.kt:253-269`, `823-885` | `course.hazards`, `course.checkpoints`, `terrain.chasm*` | KEEP |
| Rider sprite + poses | `RideScreen.kt:938-981` rider draw | `visualState.snapshot` (`RiderSnapshot`: px, py, angleDeg, grounded) | RESTYLE + add airborne/grounded/crashed poses |
| HUD exit button | `RideScreen.kt:1022-1036` | `onBack` | RESTYLE to Pause |
| HUD sign: symbol/range, %, progress, price, checkpoints | `RideScreen.kt:1041-1078`; `1282 RideProgressBar` | `hudTitleSymbol` (`loaded.isMystery`), `course.range.label`, `course.binPrices[hudBin]`, `Tuning.CHECKPOINT_FRACTIONS` | RESTYLE; hide price on mystery (R5) |
| HUD `day N of M` | none | `course.x.size`, `hudBin` (derivable) | OPTIONAL (c6) |
| Score card points + combo | `RideScreen.kt:1080-1108` | `hudPoints`, `hudCombo` | RESTYLE |
| Wood sign `sharp drop ahead` / hazard callouts (6 kinds) | `RideScreen.kt:1111-1131` dynamic callout | `course.hazards` near rider | CONFLICT (c3) |
| Rookie-saved banner | `RideScreen.kt:1133-1146` | `hudRookieSaved`, `session.lastRookieSaveTick` | KEEP + restyle |
| Speed card | `RideScreen.kt:1169-1186` | `hudSpeed` | RESTYLE |
| `camps {n} of 4` and `0 m travelled` | distance only at `RideScreen.kt:1180-1185` | `session.nextCheckpointIdx` (`RideSession.kt:61`), `hudDistance` | WIRE + RESTYLE |
| Hint `hold to dive · release to float` fade 2400ms after first press | `RideScreen.kt:1188-1203` always shown | local UI state | WIRE |
| Perfect landing feedback / combo pill / crash flash+shake | `RideScreen.kt:540-560`, `582-586`, `887-896`, `983-986`, `1093-1108` | session tick counters; `reduceMotion` | KEEP + restyle |
| Pause overlay (Resume / Quit, no engine calls while paused) | none | none | CONFLICT (c1) |
| End cards: <3%, finished, crash/chasm/stall, existing actions | `RideScreen.kt:1205-1277` | `finishedResult: RideResult`; `outcomeHeadline()`, `verdict`, `endMessage`, `pointCountLabel`, `perfectLandingLabel` | RESTYLE; keep test tags |
| Ride saved at end before tap | `RideScreen.kt:695` `onRidePersisted(completedRide)` | `MainViewModel.recordCompletedRide` | KEEP (R2 / guardrail 2.6) |
| Ride footer attribution | `RideScreen.kt:445-450` | `loaded.attributionText`, onchain text | RESTYLE into ride footer |
| Reduce motion: decorative only | `RideScreen.kt:469`, `526`, `546`, `563`, `750`, `940`, `984` | `LocalReduceMotion` | KEEP policy |
| Fixed-step loop | `RideScreen.kt:493-700` | `RideSession`, `Tuning` | FROZEN (d) |

### Report / Postcard - `ReportScreen.kt`

| Spec element | Existing composable | Existing data source / binding | Action |
| --- | --- | --- | --- |
| Postcard card shell | no single shell; sections `ReportScreen.kt:381-518` | `RideResult` (`Models.kt:238`) | RESTYLE/COMPOSE shell |
| Stamp number `62` + `Tailride post` | none | `result.survivalPct` | NEW-VISUAL + bind |
| Kicker `Ride report · {asset} · {range}` | `ReportScreen.kt:391-394 AssetRow` meta | `result.asset.name`, `result.range` | RESTYLE |
| Outcome headline | `ReportScreen.kt:559-583 ResultHeadline` | `result.outcomeHeadline()` (`RidePresentation.kt:3`) | KEEP helper; RESTYLE |
| Message | `ReportScreen.kt` has no message paragraph | `result.endMessage`, points, landings, hazard recap | WIRE |
| Signature `the tiny rider` | none | static spec copy | NEW-VISUAL |
| Terrain map + end marker | none | `result.terrainX/Y`, `result.endBinIndex` | WIRE (omit if terrain empty; c11) |
| Figure caption | none | static | NEW-VISUAL |
| `Sealed` sticker | none | `isSealed` local state | NEW-VISUAL + bind |
| Verdict badge + hand copy | `ReportScreen.kt:659-706 AssetRow` verdict chip | `result.verdict`, `verdictAccentFor` | RESTYLE |
| Field notes full range (4) | `ReportScreen.kt:708-821 StatsGrid` | `riddenReturnPct`, `maxDropPct`, `bestMovePct`, `daysUnderwaterPct`, `fullRangeStats` | RESTYLE; keep full-range separation |
| `Seal this ride` / `Connect to seal` / `Sealed` | `ReportScreen.kt:860-966 SealCard` | `walletState`, `isSealed`, `isSealing` | RESTYLE + resume-after-connect (c12) |
| Helper line (joins leaderboard, free, no SOL) | `R.string.report_seal_body` | static | RESTYLE |
| `Paper buy` trigger -> `PaperBuySheet` | `ReportScreen.kt:424-494`; `PaperBuySheet.kt:47` | `paperPriceState`, `selectedPaperUsd`, `onPaperBuy` | KEEP sheet; RESTYLE trigger |
| Pocket chip after confirmed paper buy | none | `PaperBuyOutcome.Success` (capture via wrapper) | WIRE (b12) |
| `Ride it again` | `ReportScreen.kt:407-412` | `onRideAgain` | KEEP + restyle |
| Leaderboard + `You` row only after seal | `ReportScreen.kt:507-511`; `LeaderboardPanel.kt:27` | `leaderboardState`, `walletState.address` | RESTYLE + gate You row (c13) |
| Fine print | `ReportScreen.kt:513-518` | `R.string.disclaimer_nfa` | KEEP |
| Early end <3% | `ReportScreen.kt:232-252` | `endedAtStart` | KEEP unchanged |
| Share action | `ReportScreen.kt:286-303`, `968-1006` | `ShareCardRenderer.renderAndShare` | KEEP; share card needs GeckoTerminal (b14) |
| Report attribution | `ReportScreen.kt:522` | `result.onchainDataPresent` | KEEP |

### Journal / My rides / Passport - `MyRidesAndAboutScreens.kt`

| Spec element | Existing composable | Existing data source / binding | Action |
| --- | --- | --- | --- |
| appHeader: clay mark, `Journal`, tagline, no wallet chip | `MyRidesScreen` header `MyRidesAndAboutScreens.kt:115-125` | static | RESTYLE |
| Summary pills Rides / Best / Points | `MyRidesAndAboutScreens.kt:376-400 RidesSummaryStrip` | `rides.size`, max survival, sum points | RESTYLE |
| Passport shell | none | static + `rides` | NEW-VISUAL |
| Stamp cards from real history | `MyRidesAndAboutScreens.kt:440 SavedRideRow` | `RideResult` fields, `EndReason` semantics, `fullRangeStats` | RESTYLE |
| `SEALED` badge on first sealed stamp | `MyRidesAndAboutScreens.kt:486-488` text | `ride.sealedSignature` | RESTYLE |
| `next trail?` empty slot / true zero-ride state | `MyRidesAndAboutScreens.kt:176-213` | `filteredRides.isEmpty()` | KEEP + restyle |
| Pocket tokens card | `MyRidesAndAboutScreens.kt:273 PaperPositionRow` | `PaperPosition` (`PaperPosition.kt:3`) | RESTYLE |
| Devnet badge only when memo signature exists, else Local | `MyRidesAndAboutScreens.kt:310-321` always "Devnet" | `position.signature` | FIX + RESTYLE |
| Tabs Rides / Paper positions | `MyRidesAndAboutScreens.kt:127-144` | `selectedTab` | KEEP + restyle |
| Filters at 5+ rides, Sealed only, sort | `MyRidesAndAboutScreens.kt:152-174` | local state; `rides` | KEEP |
| Journal CoinGecko footer | none | `AttributionFooter` | WIRE (b15) |
| Dock Journal active | `TailrideApp.kt` dock | route | RESTYLE |
| Attribution | none currently on Journal | - | WIRE |

### About / Field guide - `MyRidesAndAboutScreens.kt`

| Spec element | Existing composable | Existing data source / binding | Action |
| --- | --- | --- | --- |
| Guide hero: compass, `Field guide`, tagline | `MyRidesAndAboutScreens.kt:551-580` glyph header | static | RESTYLE + NEW-VISUAL compass |
| Guide card rows (CoinGecko, GeckoTerminal, Devnet, How to play) | `MyRidesAndAboutScreens.kt:583-645`; `769 AboutLinkRow` | real URLs from `TailrideConstants`; expandable scoring text | RESTYLE + expand How to play |
| Settings: Sound toggle | none | new `sound_enabled` (approved) | WIRE (b8) |
| Settings: Reduce motion toggle | `MyRidesAndAboutScreens.kt:657-694` | `reduceMotionEnabled` | KEEP + restyle |
| Settings: Appearance chips Day/Dusk/System | `MyRidesAndAboutScreens.kt:697-737` | `appearance` (`light`/`dark`/`system`) | RESTYLE labels, keep stored values |
| Wallet card address + Devnet balance | none in About (only global chip/sheet) | `walletState`; `MainViewModel.getDevnetBalanceLamports` | WIRE (b5) |
| Fine print + version from BuildConfig | `MyRidesAndAboutScreens.kt:753-760` | `BuildConfig.VERSION_NAME` | KEEP + restyle |
| About attribution | `MyRidesAndAboutScreens.kt:764` | `AttributionFooter(showGeckoTerminal = true)` | KEEP |
| Dock Guide active, GO sky | `TailrideApp.kt` dock | route | RESTYLE |

### Shared components

| Spec component | Existing composable | Notes | Action |
| --- | --- | --- | --- |
| appHeader / pageHeader | inline in Home/Journal/Garage | no shared header component | NEW shared composable |
| wallet chip | `ConnectWalletChip` (`TailrideComponents.kt:562`) | states disconnected/connecting/connected | RESTYLE |
| buttons primary/forest/clay/ghost/compact | `TailrideButton` (`TailrideComponents.kt:100`) | only one primary style | RESTYLE + add variants |
| ticket | `DailyRideCard` (`HomeScreen.kt:436`) | one-off | RESTYLE |
| sticker / verdict stamp / seal sticker / reveal stamp | verdict chip `AssetRow`; others none | local UI | NEW-VISUAL |
| route chips | Garage range row (`GarageScreen.kt:318`) | TimeRange entries | RESTYLE |
| toggle (real switch semantics, 44dp) | Material3 `Switch` in Garage/About | semantics already real | RESTYLE visuals, keep semantics |
| map box | `CourseTerrainPreview` (`RideTerrainPreview.kt:25`) | real course x/y + hazards | EXTEND (camp flags, you-dot, end marker) |
| field note | `StatStripCell` (`TailrideComponents.kt:871`) | label/value/supporting | RESTYLE |
| dock | `NavigationBar` (`TailrideApp.kt:204`) | 3 tabs | RESTYLE to 5-slot dock |
| transport/error card | `TransportStateCard` (`TailrideComponents.kt:349`), `CourseErrorCard` (`399`) | RemoteState / CourseLoadResult | RESTYLE |
| risk chip | `RiskChip` (`TailrideComponents.kt:149`) | tooltip on long-press | RESTYLE + tap-expand |
| search | `SearchBarField` (`HomeScreen.kt:278`) | BasicTextField | RESTYLE |
| summary pill | `SummaryCell` (`MyRidesAndAboutScreens.kt:403`) | rides/best/points | RESTYLE |
| stamp card | `SavedRideRow` (`MyRidesAndAboutScreens.kt:440`) | RideResult | RESTYLE |
| token card | `PaperPositionRow` (`MyRidesAndAboutScreens.kt:273`) | PaperPosition | RESTYLE |
| guide row | `AboutLinkRow` (`MyRidesAndAboutScreens.kt:769`) | title/sub/action | RESTYLE |
| appearance chips | `FilterChip` (`MyRidesAndAboutScreens.kt:728`) | light/dark/system | RESTYLE |
| log row | `LeaderboardPanel` rows (`LeaderboardPanel.kt:49`) | LeaderboardEntry | RESTYLE |
| sticky note | none | static stats | NEW-VISUAL |
| pocket chip | none | paper-buy success | NEW-VISUAL + bind |
| fine print | inline Texts | disclaimer | RESTYLE |
| rider sprite | `RiderEmblem` (`HomeScreen.kt:724`), Ride rider (`RideScreen.kt:938`) | two different riders | UNIFY/RESTYLE from spec CSS |
| garage toast | none (Garage navigates to Ride) | demo only | DO NOT SHIP |

---

## (b) Spec items with no existing data or behaviour behind them

These are items the spec asks for that the app cannot currently bind. Each has a proposed way forward; several need an owner decision.

1. **Home torn-ticket route facts (`{hazards} hazards · {camps} camps`).** Home only has `DailyChallenge` (`Models.kt:208`), which carries no course. The course is fetched in Garage. Options: (i) load the daily course on tear via the existing `loadCourse` (network work on Home), or (ii) show the route facts only in Garage and keep Home's torn sub generic. Recommendation: (i), because the spec explicitly wants route facts on the torn ticket, and the repository already caches the daily course (`ProxyCourseRepository.kt:39-75`).
2. **Ticket edition `No. 014`.** No edition field exists. The spec itself says "omit, or derive from the daily date only if the owner approves". Assumed: omit.
3. **Trail-marker mini terrain.** Home has only `AssetRef` for featured assets, not courses. The spec's production rule allows `track.svg` (neutral) instead of the real course shape. Assumed: neutral track.
4. **Garage `Volatile` sticker.** `LoadedCourse` has no volatility classification. `RiskSummary.volatilityLabel` exists but is only used as a tooltip subtitle inside `RiskChipBuilder` (`RiskChipBuilder.kt:132`). The spec says bind to the existing verdict title or remove. Recommendation: remove the sticker, or render a real risk-chip title instead.
5. **About wallet card balance.** `AboutScreen` receives no wallet state and no balance. `MainViewModel.getDevnetBalanceLamports` exists (`MainViewModel.kt:388`), so the card can be wired: pass `walletState`, fetch the Devnet balance when connected, otherwise show Connect. No new data layer needed.
6. **Fonts Bricolage Grotesque and Caveat.** The spec bundle contains no font binaries (asset inventory says none were found), but the task asks to bundle them with OFL licences. The repo has Inter, Space Grotesk and JetBrains Mono only. Without font files this cannot be done offline. Proposed: fetch the official OFL files from Google Fonts if the owner approves network retrieval, otherwise use the existing Space Grotesk as the display face and Inter for body, and drop Caveat (hand notes become italic Inter). This is a real blocker for exact typography.
7. **Ride rider poses (airborne / grounded / crashed).** The current rider (`RideScreen.kt:938-981`) is a circle + sled rotated by `snapshot.angleDeg`; `RiderSnapshot.grounded` exists (`Physics.kt:132-156`) but no pose variants. This is a visual gap, implementable from `RiderSnapshot` alone; no new data.
8. **Sound.** `SoundPool` infrastructure does not exist. Owner has approved one `sound_enabled` setting (`SettingsDataStore.kt:26`) with ViewModel plumbing and seven WAV assets. This is an approved addition, not a gameplay change.
9. **Dock GO / Wallet items and GO routing.** The current dock has three tabs. GO needs `dailyStreak.lastCompletedDate`, `rideHistory`, and a Home search focus request; Wallet needs `handleWalletClick`. All data/handlers exist, but the UI plumbing does not (FocusRequester, dock slots).
10. **Daily range lock in Garage.** The Garage route has no "launched from daily" flag (R10 forbids changing route arguments), but `uiState.dailyState` identifies the daily asset/range. Feasible UI wiring: pass a `dailyLocked` boolean into `GarageScreen`.
11. **Report terrain map.** No map exists in Report. `RideResult.terrainX/Y` and `endBinIndex` are persisted (`Models.kt:270-272`), and `loadRideResult` refills terrain from the course cache (`MainViewModel.kt:510-522`). Implement when terrain is non-empty; omit otherwise, as the spec allows.
12. **Pocket chip on Report.** `PaperBuySheet` owns the success state internally (`PaperBuySheet.kt:146-189`). Report cannot see it today. Feasible without changing the sheet's contract: Report wraps `onPaperBuy` in its own lambda that records `PaperBuyOutcome.Success` and returns it.
13. **GeckoTerminal on the share card.** `ShareCardRenderer.drawBitmap` draws only the CoinGecko logo/text (`ShareCardRenderer.kt:226-257`). `RideResult.onchainDataPresent` is available, so add the GeckoTerminal mark when true.
14. **CoinGecko footer on Journal.** `MyRidesScreen` has no attribution footer at all. Add the existing `AttributionFooter` (with GeckoTerminal when any ride is on-chain).

---

## (c) Ambiguities and conflicts (each with a proposed resolution)

1. **Pause vs the frozen ride loop (blocking).** The spec requires a Pause overlay: "While paused do NOT call stepFixed and do NOT call setHeld", and Phase 4 requires the frozen block diff to be empty or whitespace-only. The frozen block (`RideScreen.kt:493-700`) unconditionally calls `session.stepFixed()` every frame; there is no pause gate, and the only way to stop stepping is to change that block (or cancel/restart the coroutine, which also changes it). **Proposed resolution:** allow one narrowly scoped `if (!isPaused)` guard around the accumulator/substep portion (and around `setHeld` from the pointer handler), leaving every other line semantically identical. This preserves determinism while running but is not a whitespace-only diff. **Owner decision required.**
2. **Sound triggers from the HUD update vs the frozen loop.** R12/guardrail 11 allows sound "by reading RideSession fields in the existing HUD update", but that HUD update is inside the frozen block. **Proposed resolution:** do not touch the frozen block; add a separate UI-layer `LaunchedEffect` that polls `session.lastPerfectLandingTick`, `lastBoostTick`, `lastCrashTick`, `combo` and `isFinished` at frame cadence, edge-triggers sounds, and is gated by `sound_enabled`. This satisfies "never inside stepFixed, never from game/" without editing the loop.
3. **Wood sign static vs dynamic hazard callout.** The spec shows a static wood sign `sharp drop ahead`, but R6 requires all six hazard callouts, and the app already shows a dynamic plain-English callout for the nearest hazard (`RideScreen.kt:607-626`). **Proposed resolution:** keep the dynamic callout (all six kinds) and style it as the wood sign; hide the sign when no hazard is near instead of hardcoding "sharp drop ahead" (which could be wrong).
4. **Search flow.** The spec's search interaction says "production opens the asset search/selection flow", while Home already has an inline search with loading/empty/error states (`HomeScreen.kt:159-204`). **Proposed resolution:** keep the inline search (no new route, R10) and restyle it; treat the spec line as satisfied by the existing search/selection behaviour.
5. **Ride HUD `day N of M`.** Marked optional ("only if it can be derived from the course without exposing the asset"). It is derivable from `hudBin`/`course.x.size`, but adds little and risks implying dates. **Proposed resolution:** omit it; keep `{SYMBOL} · {range}` (or `MYSTERY · {range}`) and the progress percentage.
6. **Mystery headline range wording.** The ticket headline is `Mystery ride,` / `30 days.` while the daily range is server-provided (`daily.range`). **Proposed resolution:** use `Mystery ride,` / `{range.fullRangeLabel()}.` so the copy always matches the actual daily range; named rides use `{assetName},` / `{range}.`.
7. **Report action order.** The spec puts Seal + Paper side by side, then Ride again; the app currently shows Ride again first, then Seal, then Paper (`ReportScreen.kt:407-494`). **Proposed resolution:** adopt the spec order while keeping the existing test tags (`report_ride_again_button`, `report_seal_button`, `report_buy_button`) and all existing actions.
8. **Seal resume after connect.** `sealRide` currently connects and stops (`ReportScreen.kt:305-327`); only paper buy reopens after connect (`225-230`). **Proposed resolution:** mirror `reopenPaperBuyAfterConnect` with `resumeSealAfterConnect`, without touching wallet code (R7).
9. **Leaderboard `You` row.** `LeaderboardPanel` receives `userAddress` regardless of seal state (`ReportScreen.kt:507-511`). **Proposed resolution:** pass the address only when `isSealed` (or sealedRank returned), so `You` appears only after sealing.
10. **Daily range lock without route changes.** R10 keeps route strings/arguments. **Proposed resolution:** compute the lock in `TailrideApp` from `uiState.dailyState` (asset key + range + mystery) and pass a boolean to Garage; show a "Daily route" lock state on the chips.
11. **Report map for legacy rides.** `terrainX/Y` can be empty for old rows. **Proposed resolution:** omit the map when empty (spec allows) and keep the caption/other content.
12. **Attribution placement on Ride.** The app has an `AttributionFooter` below the canvas, while the spec shows a ride footer inside the play surface. R11 says do not remove existing footers. **Proposed resolution:** restyle the existing footer as the ride footer (same real logos/links) instead of adding a second one.
13. **Type floor (D5).** The spec's type scale is full of 6-8 px sizes; D5 says essential labels never below 10 sp, decorative micro-text may be 9 sp. Raising sizes changes composition. **Proposed resolution (assumed default):** apply 10 sp to essential labels (buttons, tabs, stats labels, wallet, attribution) and 9 sp to decorative micro-text (stamp sub-labels, barcode-adjacent text), keeping layout structure.
14. **Existing bottom navigation is Material3 `NavigationBar`, not the Trailhead dock.** It is shown only on Home, Journal and Guide, which matches the spec's dock screens. **Proposed resolution:** replace its visual with the five-slot Trailhead dock but keep the same NavHost routes and `nav_*` test tags; GO and Wallet are actions, not routes.

---

## (d) Frozen ride loop

`app/src/main/java/app/tailride/ui/screens/RideScreen.kt`, **lines 493-700** - the `LaunchedEffect(session)` block that begins with `// Fixed-timestep 1/120s simulation loop driven by display vsync` and ends with its closing brace before `val comboScale`. This includes the accumulator, `stepFixed`, `MAX_SUBSTEPS_PER_FRAME`, interpolation, transient session event reads, particle updates, HUD throttling, hazard callout selection, and the end-of-ride `RideResult` persistence call. It must remain semantically identical (see conflict c1 and c2 for the two features that seem to require edits).

The pointer input that calls `setHeld` is outside the frozen block at `RideScreen.kt:709-728`.

---

## (e) Pending owner decisions assumed

The four "Pending" lines in the prompt were left unchanged, so the defaults were assumed:

- **D1 Daily ticket routing (assumed):** ticket -> Garage, daily range fixed, then Ride.
- **D2 GO button (assumed):** opens the Garage for today's daily if it has not been completed today (`DAILY_LAST_COMPLETED`), otherwise the Garage for the most recent ride in history, otherwise focuses Home search. Disabled with a one-line reason if offline and nothing is cached.
- **D3 Wallet dock item (assumed):** opens the existing wallet UI (connect flow when disconnected, connected sheet when connected, not-installed sheet when no wallet). No new Wallet screen.
- **D5 Type floor (assumed):** essential labels never below 10 sp; purely decorative micro-text may be 9 sp.

Additional assumptions: omit `No. 014`; neutral track mini for featured markers; remove or rebind the Garage `Volatile` sticker; inline Home search stays; dynamic hazard sign over static wood-sign copy; omit `day N of M`; fonts blocked pending owner approval (b6).

---

## Gate

Sections (b) and (c) are non-empty, so per the task instructions **Phase 1 is on hold until the owner approves this recon**, in particular:

- the Pause approach (c1),
- the sound-trigger approach (c2),
- the font source decision (b6).

**Verification status:** code inspection only. No CI, no build, no emulator. Nothing in this phase claims to compile or run.

# Tailride — Trailhead (Direction C) Reference Analysis

> **CLEANED v2.1 — read `GAMEPLAY-GUARDRAILS.md` first.** This analysis was edited to remove behaviour that would break the real game. Removed: trail calls/forecasts (+250 scoring, fog, timer, Called/Missed stamps), the demo ride model and constants, the $-priced chart grid, identity reveal on Home, and the one-tap "Pocket $50". Where this document and `GAMEPLAY-GUARDRAILS.md` disagree, the guardrails win. See `CHANGELOG.md` for every change.


**Artifact:** `.artifacts/ui-demos/directions/c-trailhead.html`
**Title:** `Tailride · C · Trailhead v2`
**Size / lines:** 97,202 bytes / 1,561 lines
**SHA-256:** `1D1AA89A754CE818A5E416DA2DB53386C3F3A36505A22BC91738BEECAFB62DD3`
**Extracted:** 2026-12-15
**Companion files:** `layout-spec.json`, `design-tokens.json`, `asset-inventory.md`, `assets/`

This document reverse-engineers the chosen Trailhead direction so a separate implementation agent can rebuild it faithfully. It is a **UI specification**, not a Kotlin implementation. It describes what exists in the artifact and separates that from what production logic must supply.

---

## 1. What the artifact is

`c-trailhead.html` is a **design-direction review board**, not a single live app screen. It shows six 390 × 844 phone frames side by side on a warm paper background:

| Frame | Screen | Role in the product |
| --- | --- | --- |
| 01 | Home / Trailhead | Daily featured “mystery ride” ticket, search, trail markers |
| 02 | Garage / Base camp | Selected asset, route range, training wheels, start action |
| 03 | Ride / On trail | Full-bleed hold-to-dive ride and HUD |
| 04 | Report / Postcard | Ride outcome, full-range field notes, seal, paper buy, leaderboard |
| 05 | My rides / Passport | History summary, stamped runs, pocket tokens |
| 06 | About / Field guide | Data attribution, sound/motion/appearance settings, wallet |

The surrounding page (header, nav, theme/sound/motion tools, “sound kit”, “fun kit”) is **review scaffolding**. It exists to demonstrate states and assets. It is not part of the mobile product and should not be shipped. The phone frames are the source of truth.

The demo is also a **scripted prototype**, not the full game. Its ride is a hold-to-dive toy; it has no hazards, crash physics, stalling, wallet signing or real data loading. The UI language is complete; the mechanics are not. Section 10 lists every demo shortcut so the implementation does not mistake a visual state for a real feature.

**Design surface:** 390 × 844 CSS px per phone. At a 390 dp implementation width, 1 CSS px maps to 1 dp. All measurements below are in that artboard space.

---

## 2. Design thesis

> A market ride as a **national-park expedition**: a paper ticket, a folded trail map, a passport of stamps, a postcard report. The market is not a dashboard; it is terrain.

Five ingredients carry the whole direction:

1. **Paper, not glass.** Warm parchment surfaces (`#efe4cf`, `#fffaf0`), forest-green ink (`#1f3b2c`), clay stamps (`#c45a38`), sun-yellow actions (`#f2b84b`), moss positives (`#7e8f5b`) and sky accents (`#7fb7c9`). No dark-glass dashboards, no neon gradients, no soft floating cards.
2. **Ink outlines with offset shadows.** Almost every surface is a 2 px dark border plus a **hard, un-blurred offset shadow** (`3px 4px 0`). The only blurred shadow is the phone itself. This makes the UI feel printed and physical, like a field guide.
3. **Field-journal artifacts as UI.** The hero is a tearable ticket. The course preview is a topographic map. History is a passport of stamps. The report is a postcard. Handwritten Caveat notes annotate the page like a ranger’s margin notes.
4. **The market is the mountain.** On the ride screen the price line is literally the trail surface. the area below is forest, day dots mark D5–D25, and a pennant marks the finish. Grid lines and `$62 / $52 / $42` labels are chart and altitude at once. *(Implementation note: the trail surface is the engine's own terrain polyline drawn by the existing renderer. It is never a re-plotted price curve.)*
5. **Small physical motions.** The flame flickers, the scarf flutters, the rider bobs, the ticket tears with a spring, stamps press in, the score pops, the trail hint breathes. Nothing floats or parallaxes decoratively except the hills, clouds and stars. Motion is diegetic and short.

### Mood words

Warm · tactile · exploratory · optimistic · hand-made · slightly rugged · premium print · playful but not childish · trustworthy enough for money-adjacent content.

### Day / Dusk

The artifact ships a full second palette via `html[data-theme="dusk"]`. Dusk is not a dimmed day mode; it is a **night trail**:

- Page becomes near-black forest (`#0f1913`); surfaces become deep green (`#1b2a20`); ink becomes cream (`#f3ead6`); lines become dark moss (`#35473a`); the strong outline becomes cream (`#e9dcc0`).
- The ride sky becomes indigo → plum → dark rose; stars appear; birds disappear; clouds dim.
- Ride HUD signage stays deliberately **light and dark-inked** (`#fdf4e2`, `#1f3b2c`) in both themes. It reads as painted trail signage lit by the scene, not as a themeable panel.

All paired values are in `design-tokens.json`.

---

## 3. Information architecture

The app is a **five-destination trail journal** with a raised center “GO” action:

```
Home (Trailhead) ── GO ──> Garage (Base camp) ── Head out ──> Ride
   │                                                            │
   ├── Journal (My rides)                                       └── Report (postcard)
   ├── Wallet
   └── Guide (About)
```

- **Dock items:** Trailhead, Journal, [GO], Wallet, Guide.
- **GO** is the raised sun-yellow circle in the middle. In the artifact it is static; in the product it should be the start/continue action (usually the selected course → Garage → Ride).
- **Home** is the default. **Garage** is the pre-ride packing screen. **Ride** is immersive and has no dock. **Report** is the post-ride screen. **Journal**, **Wallet** and **Guide** are top-level destinations.
- The artifact has no Wallet screen frame, even though the dock includes Wallet. The implementation must supply it from the existing product, using the same visual language. Do not invent a new dashboard style.
- The artifact has no loading, empty or error frames for the six screens. The implementation must supply them in the same visual language (see §10).
- The primary journey is: **Home ticket → Garage → Ride → Report → Journal**. The emotional arc is anticipation → preparation → immersion → reflection → collection.

### Screen relationships and data intent

| Screen | Demo data | Production binding |
| --- | --- | --- |
| Home ticket | APEX-FIX, 30 days, “No. 014” | Daily featured course; real streak; route length; reveal state |
| Home markers | Steady Climber / CLMB, Calm Gold / GOLD | Real featured courses: real names, real course shape |
| Garage | APEX-FIX, 30D, −12% / −34% / +8.4%, 5 hazards / 4 camps | Selected course full-range stats; route range; hazard/camp counts |
| Ride | APEX-FIX daily closes; 70 s demo | Real course data; existing ride simulation (RideSession, Physics, Tuning). No prediction calls |
| Report | Crashed at 62%, 2,180 points, four landings | Actual `RideResult`; outcome copy; full-range stats; seal; paper position |
| Journal | Five stamped rides; APEX-FIX and CLMB paper tokens | Ride history; paper positions; real dates and P&L |
| Guide | 7xKX…AsU, 2.0 SOL; attribution rows | Real wallet, Devnet balance, attribution links, settings |

Demo values are **visual references**. Do not ship `APEX-FIX`, `7xKX…AsU`, `2.0 SOL`, `No. 014` or the fixed leaderboard as live data.

---

## 4. Board composition (review scaffolding — do not ship)

The page is 390 px phone frames on a 1080 px max-width board.

- **Body:** `#efe4cf`, two radial glows (`#fff9ec` at 10% / -10%, `rgba(242,184,75,.18)` at 95% / 0%), padding `40px 24px 90px`, `overflow-x: clip`.
- **Header (`harness`):** max-width 1080, bottom margin 30.
  - Eyebrow: `Tailride · UI directions · C / 4 · v2 polish` — 10 px, 600, uppercase, `.18em`.
  - H1: `C · Trailhead` — 32 px Bricolage 800, `-.02em`; inline Caveat `polish pass` — 22 px, clay, 600.
  - Paragraph: “Exploratory, tactile and full of personality. Every ride is an expedition: a ticket to tear, a map to fold, a passport to stamp. This pass adds a dusk theme, hand-built sprites, a playable hold-to-dive ride and a synthesized sound kit.”
  - Nav pills: `A · Arcade`, `B · Market story`, `C · Trailhead` (active), `D · Rider data`, `Index`. 10 px, uppercase, 1.5 px border, 20 px radius, forest fill when active.
  - Tools: theme button (`☾ Dusk` / `☀ Day`), `♪ Sound on` / `♪ Muted`, `✦ Motion on` / `✦ Motion off`. 10 px, 700, uppercase, 20 px radius, 1.5 px strong border.
  - “Sound kit” triggers: `tap blip`, `ticket tear`, `ride chime`, `combo coin`, `crash thud`, `passport stamp`, `departure whoosh`.
  - “Fun kit” chips: `tear the ticket`, `hold-to-dive ride`, `combo chimes`, `stamp presses`, `seal stamp`, `dusk trail`, `streak flame`, `campfire flicker`, `parallax hills`, `haptic cues (Android)`.
- **Frames:** flex-wrap, gap 40, centered; each `frame-wrap` 390 px. A 10 px frame label above each phone: bold index/title on the left, role on the right.
- **Phone:** 390 × 844, radius 34, 2 px strong border, `overflow: hidden`, background `--surf-2`, shadow `0 30px 70px var(--shadow-2), 6px 6px 0 var(--shadow)`.
- **Fixed demo toast** (outside the phones): “Route packed. Scroll to the Ride screen.” — fixed bottom 26, forest pill, 11 px, 20 px radius, 2 px border.

The board is useful as a visual contact sheet and for state demonstrations. The app implementation should ignore its layout and keep only the six screens.

---

## 5. Screen composition

### 5.1 01 · Home (Trailhead)

**Purpose:** make today’s ride feel like a limited expedition, not a watchlist. The ticket is the hero; everything else is support.

**Hierarchy, top to bottom**

1. **Status bar** — 32 px; `9:41`; four signal bars; battery.
2. **App header** — 34 px sun circle with a forest ▲, wordmark `tailride` (Bricolage 20/800, lowercase), micro-label `Pick a trail` (8/600 uppercase). Right: wallet chip with moss dot, `7xKX…AsU` (9/600, 20 px pill).
3. **Featured ticket card** — the hero. A 20 px-radius card with a cream-to-sand gradient, a top tear-away section, a perforation, an actions row, a barcode.
   - Strip: clay badge `Today's expedition` (8/800 uppercase, 4 px radius); label `No. 014` (8/700, `.16em`).
   - Headline: `Mystery ride,` / `30 days.` — Bricolage 29/800, line-height 1, `-.03em`; second line clay. The default state teases the reveal.
   - Sub: `No ticker. The reveal comes at the finish.` — 10/500, muted.
   - Art: 100 px tall; a 30 px sun with 2 px ink border at right 26/top 10; `#ridge-soft` across the bottom at 62 px; the CSS rider at left 32%, bottom 16, scaled .9.
   - Hidden `Revealed` stamp at right 12/top 44: 8/800 clay, 2 px clay border, 4 px radius, rotated 8°, scale 0 → 1 when torn.
   - Perforation: 2 px dashed line with two 16 px notch circles punched at the card edges. Turns clay when torn.
   - Actions: `Reveal & ride` (primary sun button, flex 1) + streak hand-note `6 days` with a flame and the small caps label `streak` (rotated -3°).
   - Barcode: 16 px high, repeating ink bars at 50% opacity.
   - **Torn state (cleaned):** top section lifts 5 px and rotates -.7°; perf turns clay; the stamp scales in with a back-out and now reads `Opened`; badge → `Trail opened`; sub → `{hazards} hazards · {camps} camps`; button → `Head out` (navigates to Garage). **For a mystery ride the headline stays `Mystery ride,` / `30 days.` and the asset is NOT revealed** (the reveal comes at the finish, as the ticket's own sub copy promises). If the daily is not a mystery, the real asset name is shown from the start. The second press only plays a whoosh.
4. **Search** — 2 px ink border, 16 px radius, 11/13 padding, 2 px × 3 px offset shadow. 13 px magnifier drawn in CSS. Placeholder: `Find your trail: coins, tokens, stocks…`.
5. **Trail markers** — label row `Trail markers` (8/700 `.18em`) and Caveat note `fresh today →`.
   - Two compact cards, 10 px gap. Each: mini track 42 px tall, Bricolage name 12/700, micro `CLMB · Coin` / `GOLD · Commodity`, clay `Explore →`.
   - Card 1 uses `track-up`; card 2 uses `track-dip` in clay.
6. **Dock** — dark forest, top 3 px ink border, radius 22 at the top only, 9/14/14 padding. Trailhead active in sun; Journal, GO, Wallet, Guide. Center GO is a 52 px sun circle lifted -26 px with a 2 px near-black border and `0 3px 0` shadow.
7. **Attribution** — `CoinGecko · market data` left, `Devnet` right; 8/600 uppercase.

**Layout behavior:** the screen is a vertical scroll container with 16 px side padding, 13 px gaps, and 4 px top padding. The dock uses `margin-top: auto`, so it sits at the bottom when content fits and at the end of the scroll when content overflows. Home and Journal place the attribution strip *after* the dock; About places it *before* the dock. In production, keep the dock as fixed bottom navigation outside the scroll area and keep the attribution visible as part of the bottom chrome; do not drop it when sealing the dock.

**Copy inventory (exact):**

`tailride` · `Pick a trail` · `7xKX…AsU` · `Today's expedition` · `No. 014` · `Mystery ride,` · `30 days.` · `No ticker. The reveal comes at the finish.` · `Reveal & ride` · `6 days` · `streak` · `Revealed` · `Find your trail: coins, tokens, stocks…` · `Trail markers` · `fresh today →` · `Steady Climber` · `CLMB · Coin` · `Explore →` · `Calm Gold` · `GOLD · Commodity` · `Trailhead` · `Journal` · `GO` · `Wallet` · `Guide` · `CoinGecko · market data` · `Devnet`

Torn-state copy (cleaned): `Trail opened` · `Mystery ride,` · `{hazards} hazards · {camps} camps` · `Head out` · stamp `Opened`.

**Why it works:** the ticket is a physical ritual (tear to reveal) that converts an abstract asset into a named destination. The streak flame and `No. 014` make return visits feel collected. The rest of the screen is deliberately quiet so the ticket owns the first screen.

---

### 5.2 02 · Garage (Base camp)

**Purpose:** pack the selected trail. Confirm the asset, understand its shape and risk, choose the range, set assistance, then head out.

**Hierarchy**

1. **Status bar** — same as Home.
2. **Page header** — 36 px round back button (`←`); title `Base camp` (Bricolage 19/800); small `Pack your ride` (8/600 uppercase); wallet chip right.
3. **Camp hero card** — 12 px padding.
   - Identity row: 40 px clay `AX` avatar (13 px radius, 2 px ink border); `Apex Layer` (Bricolage 15); `APEX-FIX is your trail` (8/600 uppercase); `Volatile` sticker in clay, rotated -2°.
   - Map box, 128 px tall: dashed 2 px border, 14 px radius, `--surf-3` base, 14 px dot grain; `#track` in map-ink; clay `X` marker at 24% / 26%; vertical dashed line at 58%; two flag pins at 40% / 34% and 72% / 46%; campfire at 70% / 52%; pulsing you-dot at 55% / 42%; Caveat note bottom-right: `5 hazards · 4 camps`.
   - Field notes: three equal tiles, 7 px gap. `Return` `−12%` (clay); `Worst dip` `−34%` (clay); `Best move` `+8.4%` (moss). Keys 7/700 uppercase; values Bricolage 15/800.
4. **Route length** — label `Route length`, then five chips: `7D`, `30D` (selected), `90D`, `1Y`, `MAX`. 9/700, 8 px vertical padding, 10 px radius; selected chip uses forest fill and cream ink.
5. **Training wheels card** — 11/12 padding. Title `Training wheels` (Bricolage 13), sub `Gentler landings and longer stall grace` (9). 40 × 23 sun toggle with a 15 px forest knob, 2 px ink border; off = line background and muted knob at the left.
6. **Field tip card** — 10/12 padding, 9 px gap, 30 px sun circle with `!`, text `**Field tip.** Hold anywhere to dive, release to float over the gap.` (10/1.5).
7. **Sticky action** — `pin-wrap` sticks to the bottom with an upward paper fade; full-width primary `⛰ Head out`.
8. **Attribution** — `CoinGecko · market data` / `No real money`.

**Copy inventory (exact):**

`←` · `Base camp` · `Pack your ride` · `7xKX…AsU` · `AX` · `Apex Layer` · `APEX-FIX is your trail` · `Volatile` · `5 hazards · 4 camps` · `Return` · `−12%` · `Worst dip` · `−34%` · `Best move` · `+8.4%` · `Route length` · `7D` · `30D` · `90D` · `1Y` · `MAX` · `Training wheels` · `Gentler landings and longer stall grace` · `Field tip.` · `Hold anywhere to dive, release to float over the gap.` · `⛰ Head out` · `CoinGecko · market data` · `No real money`

**Interaction:** route chips set the selected range (single-select) and blip. Training wheels toggles and blips. Head out plays a whoosh, changes to `Packing…` for 700 ms, restores, and shows the demo toast `Route packed. Scroll to the Ride screen.` for 2.2 s. The back button only blips and does not navigate in the demo. In production, back returns to Home; Head out navigates to Ride.

**Why it works:** the map is a miniature of the ride, the three stats answer “what happened here?”, and the sticky CTA makes the decision feel like leaving camp. The field tip is the only instruction, kept in the voice of a trail sign.

---

### 5.3 03 · Ride (On trail)

**Purpose:** immersive, one-thumb ride. The scene is the market. The HUD is painted signage.

**Scene stack, back to front**

1. **Sky** — full-bleed vertical gradient. Day: `#f8d9a0 → #f0b874 35% → #d98a5a 65% → #8a5a43`. Dusk: `#101c33 → #2a2547 35% → #5d3049 65% → #241626`.
2. **Stars** — dusk only; six 2 px cream dots, twinkling 2.6 s, staggered.
3. **Sun** — 58 px, right 18%, top 15%; day `#fff1c9` with a 40 px glow; dusk `#f4ecd2` with a softer glow.
4. **Clouds** — day: three rounded cream bars drifting 26/34/40 s; dusk: dimmed cream at 12% opacity.
5. **Birds** — day only; two small ink arcs at 22% / 18%, gently flying.
6. **Back hills** — 390 px tall, 55% opacity, `#terrain-soft` repeated twice, parallaxed at 35% of the trail offset; colors `--hills-back` (`#4c6b4f` day, `#1c2e26` dusk).
7. **Chart grid** — three faint dashed horizontal lines at bottom 110/78/46 px. **Decoration only: no price labels.** (The demo's `$62 / $52 / $42` labels sat on an invented linear price scale and are removed; they would also identify a mystery asset.)
8. **Front terrain** — 320 px tall in the demo. Style: area `--hills`; line `--trail-line` with a 3 px glow; day dots with `D5…D25` labels; finish pole and clay pennant. **Production:** draw the same terrain polyline the physics uses (`course.x/y` through `TerrainLookup`), with no smoothing or resampling, and keep today's slope colouring + direction ticks and all hazard marks (cliff, pump, mud, chasm, boost, checkpoint flags). The demo's `worst dip −34%` / `best day +8.4%` hand notes must not appear on the live course; show them only on the Report map or after the rider has passed that point.
9. **Rider** — 58 × 46 CSS sprite, left 30%, bottom computed from the terrain line, z 5. Bobs 1.6 s; scarf flutters .7 s; dive pose on hold.
10. **HUD** — z 10, full height, 10/14/14 padding.
    - Top row: 34 px cream round exit `←`; flex-1 trail sign; score card.
    - Trail sign: cream `#fdf4e2`, 2 px ink border, 10 px radius, 6/9 padding, `2px 3px 0` shadow. Row 1: `{SYMBOL} · {range}` (named rides; mystery rides read `MYSTERY · {range}`) and `0%` (8/700 uppercase). Progress: 6 px track `#e6d4b4`, clay fill, checkpoint ticks at 20/40/60/80%. Row 2: `$62.40` and `day 1 of 30` (8/700, muted).
    - **Mystery rides:** row 1 reads `MYSTERY · {range}`; row 2 shows no price. Named rides use the live price exactly as `RideScreen.kt` formats it today.
    - Score card: forest `#1f3b2c`, sun text, 2 px near-black border, 10 px radius, 5/8 padding, min-width 58. `0` (Bricolage 14), `x1 combo` (7/700).
    - Wood sign, below top row: cream, 2 px ink border, 8 px radius, 5/12 padding, Caveat 18 clay, rotate -1.5°, `sharp drop ahead`.
    - Bottom row: speed card (cream 92%, 2 px ink border, 14 px radius, 7/12 padding) with `0` (Bricolage 34, tabular) over `speed` (8/700 uppercase); right side `camp 1 of 4` / `0 m travelled` (9/700, cream with ink text-shadow).
    - Hint: Caveat 17 cream, bottom 40, centered: `hold to dive · release to float`; pulses 2 s, fades after the ride starts.
11. *(Removed from the product.)* The trail-call fog and card do not exist in Tailride. Numbering is kept so cross-references still work. See `GAMEPLAY-GUARDRAILS.md`.
13. **Footer** — full-width forest strip at the bottom, 7/600 uppercase: `CoinGecko · daily closes` / `Devnet`.
14. **End card** — replaces the demo's finish toast. Reuse the existing end cards from `RideScreen.kt`: finished, crash/chasm/stall ("Crashed / Dropped / Lost momentum at N%"), and the <3% early end. Actions are `See ride report` (or `Ride again` for <3%). Dock low and keep the end point visible. Restyle in Trailhead tokens; do not invent copy or actions. The ride is saved when it ends, before any tap.

**Demo ride math — deleted.** The demo's closes, pixel constants, price mapping, Catmull-Rom smoothing, speed lerp, distance/score/combo formulas and scripted calls were a toy and are intentionally not reproduced. Everything the rider does comes from `RideSession`, `Physics` and `Tuning`.

**Copy inventory (exact):**

`←` · `{SYMBOL} · {range}` or `MYSTERY · {range}` · `0%` · `{price}` (named rides only) · `0` · `x1 combo` · `sharp drop ahead` · `speed` · `camps {n} of 4` · `0 m` · `travelled` · `hold to dive · release to float` · `CoinGecko · daily closes` · `Devnet`

**Why it works:** the chart is not a widget beside the game; it is the game surface. The HUD reads as park signage, so the screen stays legible against a busy scene.

---

### 5.4 04 · Report (Postcard)

**Purpose:** turn the ride into a keepsake and a shareable story. Outcome first, then context, then next actions.

**Hierarchy**

1. **Status bar.**
2. **Postcard card** — 12 px padding; surf; 20 px radius; 2 px ink border; 3/4 offset shadow.
   - Top-right stamp: 58 × 68, dashed clay border, 3 px radius, rotated 3°, clay on a 6% clay wash. `62` (Bricolage 20) over `Tailride` / `post` (6/700 uppercase).
   - Kicker: `Ride report · Apex Layer · 30 days` (8/700 `.16em` uppercase, muted).
   - Headline: `Crashed at` / `62%.` — Bricolage 27/800, line-height 1.02, `-.03em`; percentage clay. Max-width 250.
   - Message: Caveat 18/1.15: `You rode 62% of it. 2,180 points, four perfect landings. The last drop came out of nowhere.` Max-width 260.
   - Signature: `— the tiny rider` (Caveat 17, clay, right).
   - Map box: 84 px, track, clay X at 62% / 40%; caption 8/1.5: `Your run against the whole course. The X is where you stopped; the rest of the trail is what you missed.`
   - Hidden `Sealed` sticker at right 14 / bottom 84: 9/800 clay, 2 px clay border, 4 px radius, rotated -9°, scale 0 → 1 after “Seal this ride”.
3. **Verdict row** — `Cliff diver` stamp (8/800 clay, 2 px clay border, 4 px radius, rotated -2°) plus Caveat `the market was wild` (16, muted).
4. **Field notes** — label `Field notes · full range`; 2 × 2 sticky grid, 8 px gap.
   - `Return` `−12%` `over 30 days` (butter).
   - `Worst dip` `−34%` `from the peak` (sage), rotated .6°.
   - `Best move` `+8.4%` `in one stretch` (peach), rotated -.7°.
   - `Below start` `62%` `of the range` (sky), rotated .4°.
   - Values Bricolage 18/800; keys 7/700 uppercase; sub 7.
5. **Actions** — `Seal this ride` (forest) and `Paper buy` (ghost dashed; opens the existing paper-buy sheet), side by side, 11 px padding. Then a full-width primary `↻ Ride it again`.
6. **Paper chip** — hidden until a paper buy is saved: `🪙 APEX-FIX · $50 paper position saved locally` (9/700 moss, dashed border, 10 px radius).
7. **Leaderboard card** — 5/11 padding. Header `Other travellers` (8/700 `.12em`) and Caveat `this trail` (15, muted). Rows: `1 7xKX…9fQm 100% · 4820`, `2 9WzD…WWM 91% · 4110`, `4 You · 7xKX…AsU 62% · 2180` (highlighted on `--surf-2`). Rank Bricolage 11/800 clay; address 9/600 muted; score 9/700.
8. **Fine print** — `Not financial advice. Past rides do not predict future prices.` (8, centered, muted).
9. **Attribution** — `CoinGecko · GeckoTerminal` / `Devnet`.

**Interaction (cleaned):** `Seal this ride` plays a stamp, reveals `Sealed` only after the proxy confirms, changes to `Sealed`, disables at 70% opacity. If the wallet is not connected it reads `Connect to seal`, connects, then resumes sealing automatically. `Paper buy` opens the existing paper-buy sheet; only a confirmed save plays the coin, reveals the paper chip and changes to `Paper buy saved`. `Ride it again` starts a fresh ride session on the same course.

**Copy inventory (exact):**

`62` · `Tailride` · `post` · `Ride report · Apex Layer · 30 days` · `Crashed at` · `62%.` · `You rode 62% of it. 2,180 points, four perfect landings. The last drop came out of nowhere.` · `— the tiny rider` · `Your run against the whole course. The X is where you stopped; the rest of the trail is what you missed.` · `Sealed` · `Cliff diver` · `the market was wild` · `Field notes · full range` · `Return` · `−12%` · `over 30 days` · `Worst dip` · `−34%` · `from the peak` · `Best move` · `+8.4%` · `in one stretch` · `Below start` · `62%` · `of the range` · `Seal this ride` · `Paper buy` · `↻ Ride it again` · `🪙 APEX-FIX · $50 paper position saved locally` · `Other travellers` · `this trail` · `1` · `7xKX…9fQm` · `100% · 4820` · `2` · `9WzD…WWM` · `91% · 4110` · `4` · `You · 7xKX…AsU` · `62% · 2180` · `Not financial advice. Past rides do not predict future prices.` · `CoinGecko · GeckoTerminal` · `Devnet`

Post-action copy: `Sealed` · `Paper buy saved`.

**Why it works:** the postcard makes a losing ride feel like a story worth keeping. Outcome is the headline, but the field notes keep the full-range market truth separate from the ridden percentage. The sticky notes are the most “human” data display in the artifact.

---

### 5.5 05 · My rides (Passport)

**Purpose:** make history feel collected and physical. A passport of stamps, not a transaction table.

**Hierarchy**

1. **Status bar.**
2. **Journal header** — 34 px clay circle with ▲; `Journal` (Bricolage 20/800); `Every trail you've taken` (8/600 uppercase).
3. **Summary row** — three equal pills, 2 px ink border, 12 px radius, 8 px padding. `5` / `Rides`; `100%` / `Best` (moss); `6.2K` / `Points` (clay). Values Bricolage 18/800; keys 7/700 uppercase.
4. **Passport** — 12 px padding; `#2f4a38` day / `#0c1611` dusk; cream ink; 18 px radius; 2 px near-black border. Header `Trail passport` (Bricolage 15, `.04em`) and `Stamped runs` (7, `.18em` uppercase) over a dashed rule.
   - 2 × 2 grid of stamp cards, 9 px gap, dashed cream-muted borders, 9 px radius, 7/8 padding.
   - Cards: `Apex Layer` / `Finished` / `100%` / `14 Dec · 4820 pts`; `Steady Climber` / `Crashed` / `62%` / `13 Dec · 2180 pts`; `Calm Gold` / `Dropped` / `41%` / `12 Dec · 1490 pts`; `Volatile Crash` / `Stalled` / `27%` / `11 Dec · 860 pts`; `Apex Layer` / `Saved stats` / `88%` (muted) / `07 Dec · 3405 pts`; plus a dotted empty cell with Caveat `next trail?`.
   - *Titles above are demo nicknames. Production uses the real asset names.*
   - The first card has a small rotated sun `SEALED` badge at its top-right.
   - Title 11/800 sun; status 7/600 uppercase muted; percentage Bricolage 16/800; date 7 muted.
5. **Pocket tokens card** — header `Pocket tokens` and count `2`; two rows separated by dashed rules.
   - `AX` sun circle / `APEX-FIX` / `$50 paper · Devnet memo` / `+$3.56` (moss).
   - `CL` sky circle / `CLMB` / `$10 paper · saved locally` / `+$0.38`.
   - Token mark 26 px circle, 1.5 px ink border; name Bricolage 11; meta 7; P&L 10/800.
6. **Dock** — Journal active.
7. **Attribution** — `CoinGecko · market data` / `Devnet`.

**Copy inventory (exact):**

`Journal` · `Every trail you've taken` · `5` · `Rides` · `100%` · `Best` · `6.2K` · `Points` · `Trail passport` · `Stamped runs` · `Apex Layer` · `Finished` · `100%` · `14 Dec · 4820 pts` · `Steady Climber` · `Crashed` · `62%` · `13 Dec · 2180 pts` · `Calm Gold` · `Dropped` · `41%` · `12 Dec · 1490 pts` · `Volatile Crash` · `Stalled` · `27%` · `11 Dec · 860 pts` · `Saved stats` · `88%` · `07 Dec · 3405 pts` · `next trail?` · `SEALED` · `Pocket tokens` · `2` · `AX` · `APEX-FIX` · `$50 paper · Devnet memo` · `+$3.56` · `CL` · `CLMB` · `$10 paper · saved locally` · `+$0.38` · `Trailhead` · `Journal` · `GO` · `Wallet` · `Guide` · `CoinGecko · market data` · `Devnet`

**Interaction:** stamp cards press down to 96% and play a stamp + stamp-in animation. They do not navigate. Production should open the ride report for that run. The demo’s top-level `Saved stats` card shows how a legacy row (pre full-range stats) should look muted; preserve that distinction rather than relabeling it.

**Why it works:** the passport turns a list into a collection. The stamp grid gives five runs more emotional weight than a table, and the pocket tokens make paper positions feel like souvenirs.

---

### 5.6 06 · About (Field guide)

**Purpose:** explain what the app is, credit the data, expose comfort settings and wallet state. It is the trust screen.

**Hierarchy**

1. **Status bar.**
2. **Guide hero** — centered. 58 px compass: 2 px ink circle, dashed inner ring, clay `N`, a two-tone needle rotated 20°. `Field guide` (Bricolage 24/800); Caveat `ride the shape of a real market` (18).
3. **Attribution / help card** — 2/12 padding; rows separated by dashed rules.
   - `CoinGecko` / `Market data for every course` / `Open ↗` (clay).
   - `GeckoTerminal` / `On-chain Solana data` / `Open ↗`.
   - `Solana Devnet` / `Wallet, seals and paper tokens` / `Connected` (moss).
   - `How to play` / `Controls, hazards, what a seal means` / `Read ⌄`.
4. **Settings card** — same row treatment.
   - `Sound` / `Chimes, stamps and trail ambience` / toggle (on).
   - `Reduce motion` / `Calmer particles and transitions` / toggle (on).
   - `Appearance` / `How the trail looks` / three chips `Day`, `Dusk`, `System`; selected uses forest fill.
5. **Wallet card** — 10/12 padding. Left: `Wallet` label, `7xKX…AsU` (11/700). Right: `Balance` label, `2.0 SOL` (12/800 moss).
6. **Fine print** — `Not financial advice. Past rides do not predict future prices.` / `Tailride v1.0 · made for Seeker` (8, centered).
7. **Attribution** — `CoinGecko` / `GeckoTerminal`.
8. **Dock** — Guide active; GO circle uses sky (`--sky`) instead of sun on this screen.

**Copy inventory (exact):**

`N` · `Field guide` · `ride the shape of a real market` · `CoinGecko` · `Market data for every course` · `Open ↗` · `GeckoTerminal` · `On-chain Solana data` · `Open ↗` · `Solana Devnet` · `Wallet, seals and paper tokens` · `Connected` · `How to play` · `Controls, hazards, what a seal means` · `Read ⌄` · `Sound` · `Chimes, stamps and trail ambience` · `Reduce motion` · `Calmer particles and transitions` · `Appearance` · `How the trail looks` · `Day` · `Dusk` · `System` · `Wallet` · `7xKX…AsU` · `Balance` · `2.0 SOL` · `Not financial advice. Past rides do not predict future prices.` · `Tailride v1.0 · made for Seeker` · `Trailhead` · `Journal` · `GO` · `Wallet` · `Guide`

**Interaction:** theme chips set the preference; sound and motion toggles persist. `Open ↗` and `Read ⌄` are static spans in the demo. In production they must be real links/expanders: CoinGecko and GeckoTerminal attribution links must open the correct sites, and How to play should expand a concise controls/hazards/seal explanation. The wallet row is a display, not a connect button, in this frame; use the product’s existing wallet sheet.

**Why it works:** it feels like the back page of a field guide: credits, settings, a compass, and a plain disclaimer. The compass is a strong, cheap identity object and a break from cards.

---

## 6. Component library

| Component | Anatomy | Key dimensions / states |
| --- | --- | --- |
| Phone frame | 2 px strong border, 34 px radius, 3-layer shadow | 390 × 844; `--surf-2` base; clips children |
| Status bar | Time, 4 bars (4/6/8/10 px), 18 × 9 battery | 32 px high; 22 px side padding; 10/600 |
| Screen | Vertical flex, 13 px gap, scroll | 4 px top, 16 px sides; hidden scrollbar |
| App header | Brand mark/wordmark/label + wallet chip | Mark 34 px; wordmark 20/800; chip 9/600 |
| Card | Surf, 2 px ink border, 20 px radius, `3px 4px 0` shadow | Some cards use 16/18 px radius locally |
| Micro label | 8/700, `.16em`, uppercase, muted | Frequently `.12em`/`.14em`/`.18em` |
| Hand note | Caveat 600, 15–18 px | Used for annotation, never body copy |
| Button | 2 px ink border, 16 px radius, 4 px bottom shadow, press translates 3 px | Primary sun; forest; clay; ghost dashed; disabled 70% |
| Ticket | Gradient cream/sand, tear top, perforation, notches, barcode | 20 px radius; torn state lifts top -5 px / -.7° |
| Sticker/stamp | 2 px border, 4 px radius, uppercase, rotated | Clay mostly; `SEALED` sun badge; scale-in |
| Search | 2 px ink border, 16 px radius, fake magnifier | 11/13 padding; 11 px placeholder |
| Trail card | Mini track + name + meta + clay link | Padding 10; mini 42; radius 16 |
| Dock | Forest bar, 3 px top border, 22 px top radius | 4 items + 52 px raised GO; active sun |
| Attribution | 8/600 uppercase, space-between | Always inside the screen, bottom |
| Map box | Dashed border, 14 px radius, dot grain, SVG track, pins | 128 px in Garage; 84 px in Report |
| Marker X | Two 2.5 × 20 px clay bars crossed | 20 × 20; Report 14 × 14 |
| Flag / campfire / you-dot | CSS-drawn map marks | Flag 3 × 14; fire 12; dot 8 + pulse |
| Field note tile | 1.5 px ink border, 10 px radius, key/value | 7/7/6 padding; value 15/800 |
| Route chip | Flex 1, 9/700, 8 px vertical padding | Selected forest/cream |
| Toggle | 40 × 23 track, 15 px knob, 2 px ink border | On sun, off line; knob right/left |
| Sticky CTA | Sticky bottom, paper fade | Full-width primary |
| Ride layer stack | Sky, stars, sun, clouds, birds, hills, grid, chart, rider, HUD | All absolute; terrain = engine polyline |
| HUD sign | Cream sign, ink border, progress ticks | 8 px rows; 6 px progress; 10 px radius |
| Score card | Forest, sun text, 2 px near-black border | Min-width 58; 14/7/6 type |
| Wood sign | Caveat clay sign, rotate -1.5° | 5/12 padding; 18 px |
| Speed card | Cream 92%, ink border | 34 px tabular value; 8 px label |
| Finish toast | Cream card, Bricolage 16/800 | Centered 44%; 12/18 padding |
| Postcard | Surf card, stamp, handwritten message | 27 px headline; 18 px Caveat |
| Sticky note | 4 px/12 px asymmetric radius, pastel | 2 × 2; slight rotations |
| Passport | Deep green, cream ink, dashed rules | 18 px radius; 2 × 2 stamps |
| Stamp card | Dashed cream border, 9 px radius | Title 11/800; percent 16/800 |
| Summary pill | 2 px ink border, 12 px radius | Value 18/800; key 7/700 |
| Token card | Circle mark, name/meta, P&L | Mark 26; row 9/10 padding |
| Guide row | Left title/sub, right action | 9/2 padding; dashed separators |
| Appearance chips | 8/700, 1.5 px border, 10 px radius | Selected forest |
| Compass | 58 px circle, dashed inner ring, needle | Clay N; needle rotated 20° |

---

## 7. Interaction and state model

### Persistent preferences (demo)

| Key | Values | Effect |
| --- | --- | --- |
| `tr-theme` | `day` / `dusk` / `system` | Sets `data-theme` on `<html>`; `system` resolves via `prefers-color-scheme` |
| `tr-sound` | `on` / `off` | Mutes the synthesized sound kit; all UI reflects the state |
| `tr-motion` | `on` / `off` | Sets `data-motion="full" / "reduced"`; reduced kills all animation/transition and hides clouds, birds, stars |

`?theme=day|dusk` writes the preference before the page resolves, for review screenshots.

### State matrix

| Trigger | Immediate visible change | Sound | Persistence / follow-up |
| --- | --- | --- | --- |
| Theme tool / chip | Root palette swaps; button label `☾ Dusk` ↔ `☀ Day`; chip `.on` | `blip` | `tr-theme` |
| Sound toggle | Button text / switch aria state | Forced `blip` when enabling | `tr-sound` |
| Motion toggle | Root `data-motion`; animations stop; sky decor hides | `blip` | `tr-motion` |
| Reveal ticket (first) | Torn state, stamp, route facts only for mystery rides | `tear`, then `chime` at 220 ms | None; second press whooshes |
| Reveal ticket (second) | None | `whoosh` | — |
| Route chip | Single selected chip | `blip` | Local state |
| Training wheels | Toggle knob/colour; `aria-checked` flips | `blip` | Local state |
| Head out | `Packing…` for 700 ms; demo toast 2.2 s | `whoosh` | Demo only |
| Ride first hold | Hint fades after 2.4 s; dive pose | `whoosh` | — |
| Hold / release | `setHeld(true/false)`; rider pose follows `RiderSnapshot` | — | — |
| Combo up | Score pop; `xN combo` | `coin` | — |
| Timer expires | `No call.` result; stamp `Missed` | `thud` | Auto-dismiss |
| Finish 100% | Existing end card | `chime` | “Ride it again” resets |
| Seal this ride | `Sealed` stamp; button disabled | `stamp` | Local state |
| Paper buy | Existing paper-buy sheet; paper chip after a confirmed save | `coin` | Existing paper-buy path |
| Ride it again (Report) | `Packing the trail…` for 900 ms | `whoosh` | Demo only |
| Stamp card | 96% press + stamp-in | `stamp` | Local state |
| Search / trail card / back / exit | Blip only | `blip` | Demo only |

### Transitions worth preserving

- Ticket top: `.5s cubic-bezier(.34,1.56,.64,1)`; stamp `.35s` same back-out.
- Button press: 80 ms, translate 3 px, shadow 4 px → 1 px.
- Toast in/out: `.3s`; paper chip `display`; theme palette `.35s`.
- Rider dive pose: `.15s`; wrapper `.18s`; hint fade `.4s`.
- Trail card press `.12s` scale .98; stamp card press `.12s` scale .96.

---

## 8. Motion language

All motion is short, physical and optional. It should never feel like a web landing page.

| Name | Duration / easing | Applies to |
| --- | --- | --- |
| `flicker` | 1.1 s ease-in-out infinite | Streak flame, campfire |
| `bob` | 1.6 s ease-in-out infinite | Rider |
| `flutter` | .7 s ease-in-out infinite | Rider scarf |
| `pulse` | 1.8 s ease-out infinite | You-dot |
| `drift` | 26/34/40 s linear infinite | Clouds |
| `birdfly` | 9 s ease-in-out infinite | Birds |
| `twinkle` | 2.6 s ease-in-out infinite | Dusk stars |
| `hintpulse` | 2 s ease-in-out infinite | Ride hint |
| `pop` | .3 s ease | Score card on combo |
| `stampin` | .3 s cubic-bezier(.34,1.56,.64,1) | Passport stamp press |

**Reduced motion:** `html[data-motion="reduced"]` disables every animation and transition with `!important`, and hides `.clouds`, `.birds`, `.ride-stars`. The ride itself still works; the hint stops pulsing. Keep this behavior in the implementation and respect the system animator setting.

---

## 9. Distinctive decisions to preserve

1. **The ticket is the home hero and a ritual.** Do not replace it with a standard card or carousel. The tear is the moment the asset becomes a destination.
2. **Paper ticket details:** perforation, punched notches, barcode, `No. 014`, reveal stamp. These are the identity, not decoration to trim.
3. **The market is the mountain.** The price line is the playable surface. Do not split the chart into a separate panel on the Ride screen.
4. **Real market texture in the terrain:** day dots, `D5…D25` labels, worst-dip and best-day notes, finish pennant. These make the course feel authored from data.
5. **Map preview as a miniature course** with X marker, flags, campfire and you-dot. Preserve the map marks, not just a sparkline.
6. **Passport as history.** Stamps, dashed borders, `SEALED`, muted `Saved stats` for legacy rows. Do not flatten My rides into a plain list.
7. **Postcard as report.** The stamp, handwritten message, signature and sticky field notes carry the outcome. Keep outcome first, then full-range stats.
8. **Hand annotations.** Caveat is used for margin notes (`fresh today →`, `the market was wild`, `this trail`, `next trail?`, `5 hazards · 4 camps`), never for primary data or long body copy.
9. **Hard ink borders + offset paper shadows.** No soft shadows, glass, or gradient glows on cards. Only the phone and the ride sun use blur.
10. **Semantic colour discipline.** Sun = primary action and highlights; clay = stamps, hazards, negative; moss = positive/connected; sky = secondary/info; forest = ink/identity. Do not use sun as a success colour.
11. **Raised GO.** The center dock action is physically lifted, with a near-black border and a hard bottom shadow. It is the one circular control in the dock.
12. **Light ride signage in both themes.** The ride HUD stays cream/ink in dusk; this is deliberate and important for readability.
13. **Physical micro-motion.** Flame, scarf, bob, stamp press, score pop. Keep them small and optional.
14. **The field-guide voice.** Plain, wry, human: “Pack your ride”, “the tiny rider”, “the market was wild”, “sharp drop ahead”. Do not turn it into trading-terminal language.

---

## 10. Demo shortcuts, gaps and implementation guardrails

### Demo shortcuts (do not ship as real behavior)

- **No real navigation.** The six frames are separate artboards. Back, dock items, trail cards and search do not route. Only visual active states exist.
- **No real loading/error/empty states.** Home, Garage, Ride, Report and Journal are fully populated. The implementation must design these in the same language.
- **Hard-coded demo data.** `APEX-FIX`, `7xKX…AsU`, `2.0 SOL`, `No. 014`, the five stamp rows, the token P&L and the leaderboard are static. Bind real data.
- **The ride is a toy.** No hazards, crash, stall, physics, jumps or finish logic beyond distance. `sharp drop ahead`, `5 hazards · 4 camps` and the crash report are UI promises, not simulated here.
- **Trail calls were removed from the product.** They added scoring, paused the simulation, asked a price-prediction question whose answer was already drawn on the terrain, and leaked prices on mystery rides.
- **Head out / Ride again are toasts or temporary labels**, not transitions. Wire real navigation.
- **Seal / Paper buy are local UI state.** Real sealing and paper positions must use the existing wallet, sealing and Room paths; never simulate a signature. The “Sealed” sticker is not proof of a chain action.
- **“Open ↗” and “Read ⌄” are static spans.** Make them real links/expanders; preserve CoinGecko and GeckoTerminal attribution.
- **The “Route packed” toast lives outside the phone** and is review scaffolding. Do not ship it.
- **No music.** Only seven one-shot synthesized effects. Do not add a soundtrack to this direction unless it is a deliberate product decision.
- **`?demo=finish` and `?theme=` are review hooks.** Do not expose them in production.

### Visual guardrails

- Many labels are 6–8 px in the 390 px artboard. At 390 dp they are physically tiny. Preserve the hierarchy, but verify legibility on a real AVD and prefer 9–10 sp for the smallest micro-labels where the layout allows. Do not globally scale the design; adjust the micro-type tokens and keep the composition.
- Several controls are smaller than 44 dp (toggle 40 × 23, route chips, stamp cards). Keep the visual geometry but extend the touch targets invisibly to at least 44 dp.
- `role="button"` on divs and `tabindex="0"` are demo affordances. Use real semantic buttons/switches, focus states and labels in the implementation.
- Contrast is generally strong on paper, but dusk muted text on deep green and 6–8 px type need device verification.
- The phone frame and board are presentation chrome. Implement the 390 × 844 screen, not the outer page.

### Data and product rules (from `AGENTS.md` / `rules.md`)

- Outcome before market-verdict language on Report and Journal.
- Full-range market statistics must be labelled and separated from ridden progress. The Report’s `Field notes · full range` and `You rode 62% of it` are the model.
- Use shared outcome copy helpers; do not reintroduce “Survived”, “Stopped at” or “track covered”.
- Preserve CoinGecko attribution; show GeckoTerminal when on-chain data is used.
- Devnet only; MWA/Seeker Connect only; no simulated signing; paper positions save locally even when the Devnet memo fails.
- The ride simulation must remain deterministic and use the real course/physics; this direction’s UI should not replace gameplay logic with the demo’s toy loop.

---

## 11. Reproduction acceptance checklist

- [ ] Six screens exist at 390 × 844 with the exact hierarchy and copy in this document.
- [ ] Day and Dusk palettes both render; Dusk ride shows stars and hides birds; ride HUD stays cream/ink.
- [ ] Ticket tears: top lift/rotate, clay perforation, `Revealed` stamp, cleaned torn-state copy (route facts only for mystery rides).
- [ ] Home dock, Garage map marks, Ride chart terrain, Report postcard/stamps, Journal passport and Guide compass are all present.
- [ ] Hard offset shadows and 2 px ink borders are consistent; no soft card shadows or glass.
- [ ] Bricolage / Inter / Caveat roles are correct; no hand font in body copy.
- [ ] Sun / clay / moss / sky semantics are respected; sun is not used as “success”.
- [ ] Sound kit, sound toggle, motion toggle and reduced-motion behavior match; no background music.
- [ ] Real end cards for finished, crash, chasm, stall and <3% exist (no toast-only finish); no trail calls, fog, timer, +250 or calls counter anywhere.
- [ ] Mystery rides never show the asset name, symbol, logo or price before the Report (Home, Garage, Ride).
- [ ] Ride visuals keep slope colouring + direction ticks and every hazard kind; the terrain drawn is the polyline the physics uses.
- [ ] No file under `game/`, `wallet/`, `data/`, `core/` or `tailride-proxy/` changed; existing unit tests pass unchanged.
- [ ] Paper buy opens the existing sheet; seal resumes after connect; nothing simulates a signature.
- [ ] Attribution is real, linked and complete; disclaimers remain.
- [ ] Demo shortcuts in §10 are replaced by real navigation, data, wallet and result behavior.
- [ ] The board/harness is not shipped; the “Route packed” toast and `?demo` hooks are removed.
- [ ] Touch targets are at least 44 dp without changing the visual geometry; tiny labels are legible on a real device.

# Cleaning changelog: bundle v2.0.0 → v2.1.0-clean

Every change is traceable to a finding in `trailhead-validation-report.md` (TH-xx). Original bundle is untouched in the uploaded zip.

| Finding | File(s) | Change |
|---|---|---|
| TH-01 trail calls | layout-spec.json, design-tokens.json, reference-analysis.md, asset-inventory.md, sounds.md | Deleted `ride.forecast`, fog and card layers, score-card `calls`, forecast tokens (20 keys), forecast sound triggers, forecast state-matrix rows, forecast copy |
| TH-02 toy ride model | layout-spec.json, reference-analysis.md | Deleted demo constants, motion formulas and demo course; replaced with allowed-only interactions that map to `setHeld` |
| TH-03 smoothed terrain | layout-spec.json, reference-analysis.md | Terrain must be the physics polyline; no smoothing/mapping |
| TH-04 rider on line | layout-spec.json | Rider pose from `RiderSnapshot` |
| TH-05 pause | layout-spec.json | Exit → Pause overlay; no engine calls while paused |
| TH-06 start gate | layout-spec.json | Start on first press from tick 0, no pre-roll |
| TH-07 identity reveal | layout-spec.json, reference-analysis.md | Torn ticket shows route facts only for mystery rides; mystery variants for Garage and Ride |
| TH-08 $ grid labels | layout-spec.json, reference-analysis.md | Removed price labels from the grid |
| TH-09 hazard notes | layout-spec.json, reference-analysis.md | `worst dip` / `best day` notes not on the live course |
| TH-10 nicknames | layout-spec.json, acceptance list | Real names and real mini terrain |
| TH-11 Pocket $50 | layout-spec.json, reference-analysis.md, sounds.md | `Paper buy`, opens the existing sheet |
| TH-12 leaderboard "You" | layout-spec.json | Only after sealing |
| TH-13 missing render layers | layout-spec.json, GAMEPLAY-GUARDRAILS.md | Added `rideRenderMustPreserve` |
| TH-14 end states | layout-spec.json, reference-analysis.md | Added `ride.endCard`; removed toast |
| TH-15 camp counter | layout-spec.json | `camps {n} of 4`, n = checkpoints passed |
| TH-17 contradictory acceptance list | layout-spec.json, reference-analysis.md | Rewrote both checklists |
| TH-19/20 defaults | layout-spec.json | Reduce motion default off; stored appearance values unchanged |
| TH-22 dropped features | layout-spec.json | Garage risk chips, Journal filters/tab, etc. made explicit requirements |
| TH-24 invented data | layout-spec.json | Marked `No. 014`, nicknames, static copy as demo-only |

Not changed (decisions for the owner): micro-type sizes, GO-button routing, sound feature approval, wallet destination vs sheet. See the report.

## v2.1.1: owner decisions applied

- Sound: **approved**. Seven WAVs rendered from the recipes (`assets/sounds/rendered/`). One new setting `sound_enabled` (default on) is the only permitted change under `data/`.
- Naming: **"Seal"** everywhere ("Seal this ride", "Connect to seal", "Sealed"). "Pin to log" retired.
- Renames are **UI-only**: Training wheels = Rookie assist; camps = checkpoints.
- The no-wallet sheet keeps the AGENTS.md content (install an MWA wallet; Mock MWA Wallet for testing; screen-lock PIN; return and tap Connect).

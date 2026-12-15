# Trailhead asset inventory

Source: `../directions/c-trailhead.html`  
Source size: 97,202 bytes, 1,561 lines  
Source SHA-256: `1d1aa89a754ce818a5e416da2db53386c3f3a36505a22bc91738beecafb62dd3`  
Exported folder: `assets/`  
Status: extraction complete; production logos and implementation wiring are not part of this export.

This manifest covers the reusable SVG and sound assets extracted from the Trailhead demo, plus the artwork that remains CSS-drawn. It does not include a Kotlin implementation. Use `layout-spec.json` for layout, geometry and copy, and `design-tokens.json` for colours, type, spacing, radii, shadows and motion.

## 1. Extraction rules

- Every SVG and CSS value below comes from `c-trailhead.html`. Do not treat the review board, phone frame, fake status bar, desktop tooling or demo query hooks as shippable assets.
- SVG tracks and icons use `currentColor`, so the consuming screen controls their colour. `rider-sprite.css` includes fallback values for standalone previews.
- No raster images, photographs, bitmap textures, font files or recorded audio files were found in the direction. The rider, map marks and stamps are CSS-drawn; the sound kit is generated with Web Audio.
- `preview.html` and `rider-sprite.html` are review aids, not product screens.
- The source contains no CoinGecko or GeckoTerminal logo files. Production must use the official attribution lockups and links required by the product; do not text-approximate those marks.

## 2. SVG files

| File | Bytes | ViewBox | Source | Used by | Notes |
| --- | ---: | --- | --- | --- | --- |
| `assets/sprites/sprite-sheet.svg` | 3,401 | symbols: 320×100, 390×390, 24×24 | lines 542–584 | Reference sheet | Hidden `width="0" height="0" aria-hidden` symbol container. Contains `track`, `track-up`, `track-dip`, `terrain-soft`, `ridge-soft`, `i-home`, `i-journal`, `i-wallet`, `i-guide`. Use as a single symbol source or replace with individual files. |
| `assets/sprites/track.svg` | 371 | 320×100, `preserveAspectRatio="none"` | symbol `track`, lines 543–545 | Home mini, generic trail marker | One open path, `fill="none"`, stroke 2.6, `currentColor`. Do not let the consumer distort the stroke or add a fill. |
| `assets/sprites/track-up.svg` | 310 | 320×100, `preserveAspectRatio="none"` | symbol `track-up`, lines 546–548 | Home `Steady Climber` mini | One open path, stroke 2.6, `currentColor`. |
| `assets/sprites/track-dip.svg` | 317 | 320×100, `preserveAspectRatio="none"` | symbol `track-dip`, lines 549–551 | Home `Calm Gold` mini | One open path, stroke 2.6, `currentColor`; the card overrides it to clay. |
| `assets/sprites/terrain-soft.svg` | 679 | 390×390 | symbol `terrain-soft`, lines 552–565 | Ride back terrain | Filled hill mass plus three trees, `fill="currentColor"`. Used twice side by side at 200% track width for seamless back terrain. |
| `assets/sprites/ridge-soft.svg` | 679 | 320×100 declared, `preserveAspectRatio="none"` | symbol `ridge-soft`, lines 566–579 | Home ticket ridge | Filled ridge plus three trees. The paths extend to x≈640 and y≈140, beyond the declared viewBox. Preserve the declared viewBox and clipping, or the visible ridge silhouette and tree positions change. |
| `assets/sprites/icon-home.svg` | 191 | 24×24 | symbol `i-home`, line 580 | Dock | Stroke only, stroke-width 2, `currentColor`, round join. |
| `assets/sprites/icon-journal.svg` | 254 | 24×24 | symbol `i-journal`, line 581 | Dock | Stroke only, stroke-width 2, `currentColor`; two ruled lines. |
| `assets/sprites/icon-wallet.svg` | 251 | 24×24 | symbol `i-wallet`, line 582 | Dock | Stroke only, stroke-width 2, `currentColor`. |
| `assets/sprites/icon-guide.svg` | 286 | 24×24 | symbol `i-guide`, line 583 | Dock | Stroke only, stroke-width 2, `currentColor`; open-book glyph. |

Source usage notes:

- Home ticket ridge is `<use href="#ridge-soft">` at line 605; the rider follows at lines 606–609.
- Home trail minis use `#track-up` at line 628 and `#track-dip` at line 632.
- Ride back terrain uses two `#terrain-soft` instances at lines 723–724. The front terrain is a dynamic 3600×320 SVG price chart, not a static extracted asset.
- Dock icons are SVG `<use>` references, not image files. The visible GO control is literal text, not the rider or a separate icon.

Implementation notes:

- For Android, import the paths as `ImageVector` or vector drawables. Keep `preserveAspectRatio="none"` behaviour for stretched track/mini assets; a normal aspect-fit conversion will change the design.
- Keep `currentColor` semantics. Do not bake a single palette into the SVG if the same asset appears in day and dusk themes.
- `terrain-soft` is a fill; `track*` are strokes. Do not swap those brush modes.
- `sprite-sheet.svg` wraps symbols in a zero-size SVG. Do not ship that wrapper as a visible Compose element; extract the individual paths.

## 3. CSS-drawn artwork

These are not standalone files. `preview.html` demonstrates the rider, compass, marker, flag and campfire. Production should recreate the same shapes with Compose Canvas or equivalent primitives and preserve the stated dimensions.

| Asset | Source | Dimensions / geometry | Notes |
| --- | --- | ---: | --- |
| Rider | lines 391–403; animations lines 484–485 | 58×46 base; scarf 13×6, helmet 14×14, torso 22×10, leg 3.5×12, board 44×5, wheels 9×9 | Seven spans: scarf, helm, torso, leg, board, two wheels. Board and wheels use forest ink with a sun highlight. `bob` is 1.6s; scarf `flutter` is .7s. Ride dive pose rotates torso to −20deg and leg to 26deg. |
| Compass | lines 466–471 | 58×58, radius 50%; inner ring inset 6px | Outer 2px border, dashed inner ring, clay/ink needle rotated 20deg, `N` at top in clay. |
| Map marker X | lines 199–201 | container 20×20; strokes 2.5×20 | Two clay strokes crossed at 45deg. The Report demo applies a 14×14 container override but does not scale the 20px pseudo strokes; normalise deliberately in production or reproduce the overflow. |
| Map flag | lines 277–278 | pole 3×14; flag 9×6 | Forest pole, clay triangular flag. Used for Garage hazards/camps. |
| Campfire | lines 279–283; animation line 483 | 12×12; flame 7×9 | Two crossed logs plus a sun-to-clay flame. `flicker` is 1.1s and should stop under reduced motion. |
| You dot | lines 284–285 | 8×8 plus 5px outer ring | Clay dot with 1.5px forest border and a pulsing 50%-opacity halo. |
| Reveal stamp | lines 238–239 | 8px type; padding 4×7; 2px clay border | Rotated 8deg, scale 0 to 1. Hidden until the Home ticket is torn. |
| Verdict stamp | line 428 | 8px type; padding 5×8; 2px clay border | Rotated −2deg. Report `Cliff diver` badge. |
| Seal sticker | lines 415–416 | 9px type; padding 4×7; 2px clay border | Positioned right 14px, bottom 84px, rotated −9deg, scale 0 to 1. |
| Postcard stamp | lines 407–409 | 58×68; dashed clay border | Contains `62` without `%` and the two-line `Tailride / post` label. |
| Passport stamp card | lines 444–451; animation line 492 | 1.5px dashed border; padding 7×8; radius 9 | Five filled cards plus a dotted `next trail?` slot. `SEALED` appears only on the first card. `stampin` is 220–300ms. |
| Toggle | lines 272–275 | 40×23; radius 20; knob 15×15 | Sun when on, line/ink2 when off. The knob translates 17px. |
| Report postcard seal | lines 415–416 | Same as seal sticker | Hidden until `Seal this ride` succeeds. |
| Clouds | lines 296–300 | 46×13, 34×13, 56×13 | CSS rounded bars with offset shadows and drift animations. Use dusk fills in dusk; hide under reduced motion. |
| Birds | lines 301–306 | 14×6 per bird | Two CSS strokes. Hidden in dusk and under reduced motion. |
| Ride stars | lines 292–294 | 2×2 dots | Only visible in dusk; generated positions. Hidden under reduced motion. |

The source's rider is the visual hero. Do not replace it with an emoji, generic icon or a rider name in text.

## 4. Sound kit

> **Cleaned v2.1.1.** Sound is **approved by the owner**. Use the pre-rendered WAVs in `assets/sounds/rendered/` (see `sounds.md`). It needs one new persisted setting (`sound_enabled`, default on), must never sit on the ride loop's critical path, and must never block signing or ride completion. Trail-call triggers were removed.

| File | Bytes | Purpose |
| --- | ---: | --- |
| `assets/sounds/audio-kit.js` | 3,819 | Exact Web Audio implementation, exposed as `window.TrailheadAudioKit.play(name, force)`. |
| `assets/sounds/sounds.md` | 3,488 | Synthesis parameters, trigger map and porting notes. |

The demo has no music track and no audio files. The seven effects are synthesized live:

| Name | Character | Main trigger |
| --- | --- | --- |
| `blip` | 640→520Hz square, 70ms | Generic taps, chips, toggles |
| `tear` | high-pass noise 500→3200Hz, 300ms | First ticket reveal |
| `chime` | 784+1175Hz sine pair, 220/280ms | Reveal confirmation and ride finish |
| `coin` | 1568+2093Hz triangle pair | Perfect landing or combo increase, confirmed paper buy |
| `thud` | 130→42Hz sine plus low-pass noise | Crash / chasm / stall end (optional) |
| `stamp` | low-pass noise plus 95→60Hz sine | Seal this ride (after the proxy confirms), passport stamp |
| `whoosh` | band-pass noise 300→1800Hz, 450ms | Ride start, CTA transitions |

Porting rules:

- Preserve relative timing and peak levels if moving to `SoundPool`, `AudioTrack`, Media3 or rendered WAV/OGG. Do not add background music unless that becomes a deliberate product decision.
- Sound is on by default and persisted under `tr-sound`. The sound toggle forces a blip when re-enabled.
- Never make wallet signing or ride completion depend on audio.

## 5. Review and preview files

| File | Bytes | Role |
| --- | ---: | --- |
| `assets/sprites/rider-sprite.html` | 355 | Clean rider markup with a comment describing the `.rider-wrap` dive wrapper. Review-only. |
| `assets/sprites/rider-sprite.css` | 2,100 | Extracted rider geometry, dive pose and bob/flutter keyframes. Reference implementation. |
| `assets/sprites/preview.html` | 5,623 | Browser preview of tracks, icons, rider, compass, marker, flag and campfire. Opens with Google Fonts Caveat/Inter. Review-only. |
| `../directions/_preview/c-trailhead-v2-day.png` | reference image | Day render of the six-screen board. Review-only. |
| `../directions/_preview/c-trailhead-v2-dusk.png` | reference image | Dusk render of the six-screen board. Review-only. |

`preview.html` is intentionally standalone and uses fallback colours. Do not derive production spacing from its 280px preview cells; use `layout-spec.json` and the source CSS.

## 6. Integrity manifest

| Path | Bytes | SHA-256 |
| --- | ---: | --- |
| `assets/sprites/sprite-sheet.svg` | 3,401 | `ef396c4b7ecacd9ef7e885dc72061d15acc2722db6434b1b066cbc2166646d31` |
| `assets/sprites/track.svg` | 371 | `3c5744fe6e8e59b1a6462726ee4225ab8d15ee1f200d91297669e83929e5ed2c` |
| `assets/sprites/track-up.svg` | 310 | `05c4167e26bb114f41421cb889b1173cc185f634400d1379ecd8a360fee54ad9` |
| `assets/sprites/track-dip.svg` | 317 | `b93e231d61b79b7419f19e9d837be4718f138ca7e517c9961733fb86a484960b` |
| `assets/sprites/terrain-soft.svg` | 679 | `a3679a04d8f52ed332cc211c10bfdb8200b7d81f617b2f714ffcda9d69da5dac` |
| `assets/sprites/ridge-soft.svg` | 679 | `788b071ae9dede7b9d2b2bbb9645e6d7de0061b12fe0d4f066ab474b414607bc` |
| `assets/sprites/icon-home.svg` | 191 | `3e6eff7e879fca789eda3b88ab598e04037be4eb6a60c0862052b44e29375409` |
| `assets/sprites/icon-journal.svg` | 254 | `5ac8f43edf19e0eaa1ecf4593a23543bcd7b1ed3d5882659476826a6c96749f5` |
| `assets/sprites/icon-wallet.svg` | 251 | `d0163a01cd68d7f14171a7cafb966251dcefe8318842b9e7e25b2de08b3dfd1f` |
| `assets/sprites/icon-guide.svg` | 286 | `a1efa01117b137c2b5eba512afeed0cbb2c60f460a9adb2996a273feaeccf7d2` |
| `assets/sprites/rider-sprite.html` | 355 | `e736b5329a0cab77906f6b5428f46080d8169fa5b7512a81e1b32bce901c0ee6` |
| `assets/sprites/rider-sprite.css` | 2,100 | `176dbf1f911fb804d9ce972e36ec2a019a71e5dde21a839c7a723c4b57f89196` |
| `assets/sprites/preview.html` | 5,623 | `a4a5615f460f7f7d27fa521d792f8c81a1d97b1002a72b03ffb4dc8040aa0c3d` |
| `assets/sounds/audio-kit.js` | 3,819 | `997f5f36755f1809858ac84de4e236be019fadcc4d14dbfcdbf9a9653e6bfca5` |
| `assets/sounds/sounds.md` | 3,488 | `9e198ab5b059d45d2deee15fa30831c147b5a1b60575c5cb220d643fe437341f` |

## 7. Production gaps and ownership

- **Attribution lockups:** add official CoinGecko and GeckoTerminal logos/links from the product's approved assets. The source uses text-only attribution; that is not a substitute for the required marks.
- **Fonts:** Bricolage Grotesque, Inter and Caveat are loaded from Google Fonts in the demo. Use the app's existing font resources or bundle fonts with the correct licences.
- **Rider animation:** Compose Canvas or a vector redraw must reproduce the board, scarf, helmet and dive pose. Stop bob/flutter/flicker under reduced motion.
- **Sound:** the Web Audio recipes are authoritative. If converting to files, render once and keep the documented timing/level relationship.
- **No logos, photographs or audio files are present in this export.** Do not imply otherwise in the finished app or submission materials.
- **Demo-only hooks:** `?demo=finish`, `?theme=` and the review board itself must not ship.

## 8. Related artifacts

- `design-tokens.json` — colours, themes, type, spacing, radii, shadows and motion.
- `layout-spec.json` — six-screen structure, exact copy, geometry, states and implementation gaps.
- `reference-analysis.md` — source review, hierarchy, interaction inventory and acceptance checklist.
- `../directions/c-trailhead.html` — authoritative visual source.

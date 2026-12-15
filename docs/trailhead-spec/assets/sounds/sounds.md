# Trailhead sound kit

Source: `c-trailhead.html` lines 999–1084. The demo has **no music track** and **no audio files**; all seven effects are synthesized live with Web Audio. The exact implementation is in `audio-kit.js` (`window.TrailheadAudioKit.play(name, force)`).

Each voice builds its own output gain of `0.5` straight into `AudioContext.destination`. Envelopes are exponential: 5–6 ms attack from 0.0001 to peak, then exponential decay to 0.0001. A missing `delay` means 0. Playback is skipped while `localStorage['tr-sound'] === 'off'` unless `force` is true. Audio unlocks on the first user gesture because the context is created lazily.

## Effects

| Name | Synthesis | Parameters | Used for |
| --- | --- | --- | --- |
| `blip` | square tone, 640 → 520 Hz | 70 ms, peak .07 | Generic taps: route chips, assist toggle, search, trail cards, theme/sound/motion controls |
| `tear` | high-pass filtered noise, 500 → 3200 Hz | 300 ms, peak .20, Q .8 (default) | First press of “Reveal & ride” |
| `chime` | two sine tones: 784 Hz + 1175 Hz | 220 ms peak .16; second starts 80 ms later, 280 ms, peak .12 | Ticket reveal confirmation (220 ms after tear); ride finish |
| `coin` | two triangle tones: 1568 Hz + 2093 Hz | 90 ms peak .12; second starts 70 ms later, 160 ms, peak .10 | Perfect landing / combo increase; confirmed paper buy |
| `thud` | sine 130 → 42 Hz + low-pass noise 420 → 120 Hz | tone 300 ms peak .22; noise 180 ms peak .16 | Crash / chasm / stall end (optional) |
| `stamp` | low-pass noise 900 → 300 Hz + sine 95 → 60 Hz | noise 80 ms peak .20; tone 160 ms peak .22 | “Seal this ride”; passport stamp cards |
| `whoosh` | band-pass filtered noise 300 → 1800 Hz, Q 1.1 | 450 ms, peak .18 | Ticket already revealed; start of the ride; “Head out”; “Ride it again”; paper-trade acknowledgement |

## Filter defaults

- Noise buffer is mono white noise at `AudioContext.sampleRate`.
- Biquad filter type defaults to `highpass`; frequency defaults 400 Hz; Q defaults `.8` when unspecified.
- Oscillator type defaults to `sine`; frequency defaults 440 Hz; duration defaults 150 ms; peak defaults `.16`.
- Delay is applied to `currentTime` for both tone and noise.

## Trigger map in the demo

| UI event | Sound |
| --- | --- |
| Any `.trail-card` / `.search` tap | `blip` |
| Route chip selection | `blip` |
| Training-wheels toggle | `blip` |
| Theme button, Day/Dusk/System chip, sound toggle, motion toggle | `blip` (sound toggle forces the blip when turning sound back on) |
| “Reveal & ride” first press | `tear`, then `chime` at +220 ms |
| “Reveal & ride” after torn | `whoosh` |
| “Head out” | `whoosh` |
| First hold on the ride | `whoosh` |
| Combo increment | `coin` |
| Ride finish | `chime` |
| “Ride it again” (finish toast) | `whoosh` |
| “Seal this ride” | `stamp` |
| Confirmed paper buy | `coin` |
| Passport stamp card | `stamp` |

## Porting note

The sounds are short, one-shot UI effects; a Kotlin port can either reproduce the Web Audio graph with an audio engine or render each recipe once to a small WAV/OGG asset. If assets are rendered, keep the same peak levels and relative timing so the mix does not change. Do not add background music to this direction unless it is a deliberate product decision; the artifact is intentionally effects-only.


## Rendered files (added in the cleaned bundle)

`assets/sounds/rendered/trailhead_*.wav` are the seven effects rendered once from the recipes above (mono, 44.1 kHz, 16-bit, seeded noise), with `manifest.json` (durations, peak and RMS levels, hashes). Copy them to `app/src/main/res/raw/` unchanged and play them with `SoundPool`. Levels are quiet by design because the demo's peaks are .07-.22 into a 0.5 master gain; apply one common playback volume to all of them, never per-sound boosts, so the relative mix stays as designed. **They have not been auditioned by ear; compare against the demo before shipping.**

Owner decision: sound is **approved**. It needs one new persisted setting (`sound_enabled`, default on) and a Sound toggle in the Guide.

<p align="center"><img src="artwork/tile.png" alt="Nyx CarPlay Ultra" width="600"></p>

**Your Kia. Your CarPlay.**

Independent Kia K5 Gen5W_M CarPlay Ultra integration built on HMG-API, SafariForest's CarPlay Ultra-Lite and LIVI.

**1.0.0 — published, permanently signed vehicle-testing candidate.** Reconstruction uses the historical RC5 foundation and selectively recovers verified later subsystem changes. CI does not establish vehicle compatibility.

## Scope and compatibility

| Item | Target |
|---|---|
| Vehicle | 2022 Kia K5 EX, DL322 USA, Gen5W_M |
| Firmware | DL322.USA.0000.V015.012.260507 |
| Android / display | 4.4.2 (API 19), 1920 × 720 |
| Framework | HMG-API 1.1.0; Nemesis 1.17.1 target |
| Package | nyx-carplay-ultra |
| Required companion | [Nyx Wireless Projection](https://github.com/Nyx-Asteria/Nyx-Wireless-Projection), 1.0 family |

Exact firmware fingerprints gate activation. Other firmware/vehicles are not supported by this reconstruction. Historical RC packages remain historical, not interchangeable with NCPU. Use only the published signed testing packages for parked acceptance; do not install disposable development artifacts.

## Development priorities

- Restore stable Ultra/Classic negotiation and Ultra Sidebars; virtual cluster for negotiation only, no new theme/wallpaper features in 1.0.
- Independent CarPlay Volume Panel with OEM presentation outside CarPlay and fail-open feedback policy.
- Climate, seats, heated steering wheel, vehicle information, radio FM/HD/SXM and Bose integration: reconstruction and vehicle verification in progress.
- Bounded session diagnostics and USB export; P1 projection loss investigation.
- PPS 1.0.1 coordinates INFO ownership; Standalone TBT remains separate and NWP owns wireless transport and original API v2 StartSession.
- Parked AirPlay and FileTransfer are archived research, inactive in stable 1.0. No new wallpaper or theme-selector claims.

See [roadmap](ROADMAP.md), [settings audit](SETTINGS_AUDIT.md), [handoff](HANDOFF.md), [projection-loss investigation](docs/projection-loss-investigation.md), and [CI](.github/workflows/development-regression.yml). No public RC train; stable release requires signed exact-source artifacts, paired companion validation and parked vehicle acceptance.

StartSession event-driven redesign is deferred to 1.1.0, first tested in matched internal 1.1.0-StS-log builds; the existing 1.0 consumer retains the historical optional request. No API v3.

## SPARK support

Add [this repository](https://github.com/Nyx-Asteria/carplay-ultra-k5) in [SPARK](https://github.com/Nyx-Asteria/HMG-API-Utilities)'s Repositories page, or download the root [Spark-Manifest.json](Spark-Manifest.json) and import it using Import file. SPARK exposes only Nyx CarPlay Ultra from this repository and identifies Nyx Wireless Projection as its required companion. Other packages are distributed independently. Manual installation remains supported.

## Distribution
- **NCPU Required Bundle**: NCPU and stable NWP.
- **Nyx Complete Bundle**: those two plus Comfort & Startup, Standalone TBT, Phone Projection Scaling, Firmware Dumper, and Engineering & Dealer Menus.
- Individual signed packages remain independently versioned. Comfort, STBT and PPS are optional. The SPP timing experiment is an internal NWP alternative, never in either stable bundle.

All archives must be independently signed and verified; HMG-API and Nemesis are external prerequisites. Extract the outer ZIP and install the individual mod archives through the supported manager. See [installation](docs/installation-1.0.md), [candidate changelog](CHANGELOG.md), [vehicle acceptance](docs/vehicle-acceptance-1.0.md), and [distribution pipeline](docs/coordinated-signing.md). Runtime source frozen for the [published 1.0.0 testing candidate](../../releases/tag/v1.0.0); no current vehicle pass is claimed.

## Credits

- **[SafariForest](https://github.com/SafariForest/carplay-ultra-lite-gen5w)** — original CarPlay Ultra-Lite implementation.
- **[lths](https://github.com/lths/carplay-ultra-lite-ev6)** — EV6 port and Kia-specific reference.
- **[LIVI / Lasse Heitgres](https://github.com/f-io/LIVI)** — vehicle-state protocol foundations.
- **[isaacwisdom](https://github.com/isaacwisdom/egmp-carplay-ev-routing)** — original E-GMP routing project underlying theme identification.
- **[Open-HMG](https://github.com/Open-HMG/HMG-API)** — head-unit mod framework and tooling.
- **[lemoyneiv](https://github.com/lemoyneiv/hmgapi-comfort)** — Comfort & Startup and threshold validation.
- **[CubbyNINJA / ParkCast](https://github.com/CubbyNINJA/g5w-parkcast)** — standalone AirPlay research reference; no receiver code incorporated yet.
- **[Nyx-Asteria](https://github.com/Nyx-Asteria)** — K5 port, development and testing.

Released under **[GPL-3.0-or-later](LICENSE)**. Applicable upstream notices and corresponding source must be retained.

---

<div align="center">

<sub>Unofficial project. Not affiliated with Apple, Hyundai or Kia. Head-unit modifications are performed at your own risk.</sub>

</div>

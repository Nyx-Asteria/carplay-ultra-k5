# Nyx CarPlay Ultra changelog

## 1.0.0 — reconstructed internal candidate (unreleased)

Target only Kia K5 DL322 USA Gen5W_M firmware 260507, HMG-API 1.1.0, Nemesis 1.17.1. These are implemented changes and planned acceptance criteria, not verified on-car functionality claims. Reconstructed from RC5 with selected evidence-backed later code; no public RC train. Historical upstream changelog is preserved at [docs/archive/upstream-changelog.md](docs/archive/upstream-changelog.md).

### Projection and integration
- New mod ID nyx-carplay-ultra, required nyx-wireless-projection; legacy incompatible mod conflicts. Preserve original NWP API v2 theme contribution and early StartSession policy, not API v3 or event-driven redesign.
- Explicit Classic, generic Ultra and themed Ultra profiles; preserve OEM SETUP features and existing view areas. Virtual cluster for negotiation only. Ultra sidebars prioritized, UI Sync opt-in, no new theme/wallpaper availability claims.
- PPS 1.0.1 INFO ownership: scale-only mode if vehicle, volume and Ultra are all disabled; standalone PPS when NCPU disabled. Strict startup flags and native schema requirements.
- Immutable VSP session ownership, bounded command queues, stale request/readback rejection, lifecycle service identity and bounded auxiliary stream workers. Early negotiation allowed only for its immediately following active epoch. Same-service delayed finalization still ambiguous.

### Climate and Vehicle app
- Retain K5 front heated/ventilated seat combined steps and OEM temperature unit conversions; guard stale commands, explicit off precedence and fresh DATC/BCM confirmation. No guessed alternative seat mapping or automatic retry.
- Home, vehicle settings and explicit HMG-API activity shortcuts where resolvable; remove Nemesis shortcut. Optional Comfort threshold integration with original session and fresh units. Odometer and fuel range readbacks fail closed when unavailable.
- Bose Centerpoint read-only feedback, source-scoped availability and raw state; no unverified write transaction.

### Audio and radio
- Independent volume panel toggle; first confirmed OEM readback before accepting phone writes, preserve native presentation outside CarPlay. Volume/media ownership checks, no autoplay.
- Retain FM direct tune and seek, guarded native source activation; optional bounded read-only cached catalog, observed current station, SIS/ID3/logo and RDS PI-validated station-name fallback. No proactive scan.
- Optional SiriusXM decoded catalog and opaque channel identity, guarded live eligible channel tune, passive live metadata and bounded local channel artwork. Require matching eligible channel/service; observe cached display number for later mapping without publishing it as confirmed. Radio readback retains originating session/request and is independent of OEM launch shortcut resolution. No guessed display number mapping or exhaustive channel scan. HD subchannel selection and Bose setter still unresolved.

### Diagnostics and settings
- Eight restart-applied settings with opt-in FM/HD discovery, SiriusXM, UI Sync and single Diagnostic Logging switch.
- Bounded asynchronous session/startup reports, private spool, SHA-256 verified USB export, monotonic/wall anchors and capped pre-session observation. Native INFO/SETUP/stream observations, VSP and cluster counters, OEM source/foreground, timeout/decoder callbacks and teardown window.
- No raw protocol descriptions, song names, phone addresses, credentials or keys in the NCPU diagnostic reports. Required private receiver identity and lane-key files remain runtime state, not diagnostic exports. Other system logs have separate privacy limits.
- AirPlay, iAPChannel and HID experiments disabled in production; historical FileTransfer helpers and six original tests retained outside production module. Unknown streams not newly advertised or admitted.

### Build and distribution
- Exact reviewed firmware recipe windows and rebuilt ARM payload, signed archive byte-comparison with compiled hooks/recipe, final HMG-API SDK pin. Permanent author migration to e3d2f300-2896-8a8b-ad51-107fa116267d; normal migration required for old author installations.
- Independently signed companion pins and checksums. Nyx Complete Bundle (seven stable mods), NCPU Required Bundle (NCPU/NWP), individual stable archives; NWP SPP Log alternative internal only. No companion rebuilding during assembly.

### Outstanding verification
- All final candidate behavior remains vehicle-unverified. Core acceptance covers Ultra/Classic, reconnect, physical control feedback, actual radio and volume behavior, optional compatibility, disconnect investigation, installation/migration and USB export.
- Unresolved HD multicast mapping, SiriusXM display numbering and service association, Bose writable route, intermittent seat/passenger feedback, optional UI Sync behavior. Withhold unsupported controls rather than claim completion.
- Final permanent NCPU signing, bundle assembly and vehicle acceptance are outstanding; publication requires separate authorization.

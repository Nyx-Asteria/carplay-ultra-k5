# NCPU 1.0.0 — parked vehicle acceptance

Status: **not run**. Record candidate source SHA, signed archive SHA-256, author UUID, firmware, HMG-API and Nemesis version, iOS version, pairing state, enabled settings, companion versions and session log IDs. Mark each item Pass / Fail / Not run / Not applicable; record expected vs observed result, timestamp and reproduction steps. Do not infer a pass from CI. Test while parked; do not operate the head unit while driving.

## A. Installation, migration and baseline
- [ ] Verify archive signatures and checksums; unpack outer ZIP. Back up settings/logs, normally remove old conflicting IDs or changed-author versions; apply/restart and install stable NWP then NCPU. Verify correct package ID/version and no duplicate hooks.
- [ ] NWP-only baseline: wireless pairing/connect, native audio and media controls, stop/reconnect, stock UI, no NCPU. Record result.
- [ ] Required bundle defaults: Ultra connect, sidebar visibility, native Vehicle/Radio apps, Siri, touch alignment, media/navigation/call audio, return to OEM and back; restart and reconnect.
- [ ] Existing pairing and fresh pairing separately; select Classic in iPhone settings and verify usable projection/audio without Ultra features; return to Ultra and confirm sidebars. Record any persistent opt-out. No automatic phone-setting manipulation.
- [ ] Test Ultra without sidebars, vehicle only, volume only, and all three disabled; restart after settings changes. Verify OEM behavior outside projection and no new vehicle/Ultra features in scaling-only mode. Diagnostics-only mode records startup and session without VSP services.

## B. Projection lifecycle and disconnect investigation
- [ ] Reconnect repeatedly, exit to native home, reenter, stop session, restart head unit, ensure previous state/commands not carried into new session. Check late callback handling and first fresh readings.
- [ ] Reproduce P1 parked idle issue with diagnostic logging enabled: phone audio playing vs paused, native FM vs silence, navigation active vs inactive, Classic vs Ultra; NWP-only and combined baseline; STBT optional independent. Keep test intervals comparable; record actual disconnect time/initiator if observable.
- [ ] Correlate NCPU/NWP/STBT reports by wall/monotonic anchors and observed generation. Screen timeout, decoder failure, VSP/cluster counts, OEM source and foreground are observations, not proof of cause. No forced playback or synthetic keepalive.
- [ ] If UI Sync explicitly enabled, check negotiation, reconnect, theme behavior and that old connection does not affect replacement. No wallpaper or cluster presentation promise.

## C. Climate and Vehicle
- [ ] Both driver/passenger temperature in °F and °C, change SYNC state and unit; phone→car and physical→phone, validate no stale/fake echo and record DATC/BCM traces.
- [ ] Both front seats Off, heat L1/L2/L3, vent L1/L2/L3; each heat→vent and vent→heat, including off; physical changes and repeated/rapid controls. Heated steering wheel on/off and physical feedback. Parked only; verify actual OEM indication, not just phone display.
- [ ] Climate power/fan and supported controls; unsupported/absent getters must not be presented as confirmed. Odometer/units/range compare to OEM.
- [ ] Home, vehicle settings, HMG-API shortcut and normal return; no Nemesis shortcut. Engineering menu activity access is separately tested only through ordinary OEM authorization.
- [ ] Add Comfort 1.2.0: standalone automation, manual override, six threshold adjustments with correct unit, persistence/restart, independent disable. No cross-session stale adjustment or duplicate automation ownership.

## D. Volume and media
- [ ] Media, Siri, navigation and calls: OEM readback, knob/steering wheel steps, phone level changes, mute/unmute; no initial jump. OEM popup outside CarPlay, CarPlay volume panel inside; disable independent volume setting and verify stock controls/OSD.
- [ ] Classic/Ultra without sidebars/full Ultra; return to native source and reconnect, no autoplay, verify FM/SXM media keys never forwarded incorrectly. Verify safe stock fallback if feedback unavailable.

## E. FM/HD, SiriusXM, Bose
- [ ] FM activate, direct tune and seek up/down, audio sustained, native source switching, station name vs title/artist/album, artwork. No BSM scan initiated merely by connection.
- [ ] Enable FM discovery separately; observe cached list/favorites, station selection, RDS PI fallback, SIS priority. Record HD primary and subchannel raw observations, do not claim HD2–HD4 selection until mapped.
- [ ] Enable SiriusXM separately: native source activation, decoded catalog, subscribed/unskipped/locked eligibility, channel selected vs actual OEM displayed number, playback, metadata/art, switch FM↔SXM↔phone. Record mismatches; no exhaustive scans.
- [ ] Bose Centerpoint availability and raw setting with different sources, compare stock Sound settings. Read-only; no phone setter test or invented value meaning.

## F. Optional packages and independent ownership
- [ ] STBT navigation prompts/cluster guidance, Apple Maps and supported phone apps as applicable; terminate route, reconnect, no stale prompts or competing publisher. Android Auto unverified.
- [ ] PPS 50/75/100% standalone, with NWP and NCPU, all NCPU features off, disable NCPU/restart; verify layout/touch and exactly one INFO owner.
- [ ] Firmware Dumper only on manual trigger, verify USB manifest/hashes, skip previously captured files, removal/reinsert. Engineering & Dealer Menus ordinary permitted activities only; verify normal back/home.
- [ ] Repeat stable required baseline after adding optional mods one at a time, then complete bundle. Optional utility failure not itself proof core fails; record and decide release scope.

## G. Logs, recovery and acceptance
- [ ] Default logging off; enable/restart and verify separate NCPU/NWP/STBT reports, startup without connection, session end/abrupt restart, automatic USB export and checksum readback. USB absent/removal/reinsert, no corruption or silent deletion; confirm no raw private protocol material in NCPU reports.
- [ ] Restore supported configuration and test uninstall/reinstall via normal manager; preserve logs and settings, no signature bypass. Confirm no old hook conflicts.
- [ ] Only after stable baseline: separately install internal NWP SPP Log alternative, same ID/version; enable logs, compare initial 3000/1500/500/0ms, USB recovery fixed 3000ms, keep every other package unchanged. No automatic merge or public release of experiment.

## Release decision
Core release requires stable pairing/reconnect, Classic fallback, supported advertised controls, safe volume/ownership, verified signed package, supported migration and logging. Record all failures; resolve or explicitly withhold unverified controls before release. Optional research (AirPlay, FileTransfer, new theme selector/wallpaper) is not a 1.0 release prerequisite. HD multicast mapping, SXM display numbering and writable Bose may remain withheld with accurate documentation if no safe evidence. No public release without owner's explicit approval after review.

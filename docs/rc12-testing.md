# RC12 — full runtime vehicle testing

Target: DL322 USA 260507, HMG-API RC10, Nemesis 1.17.1. Use the owner-key seven-package bundle only; a test-key CI bundle is not an in-place upgrade. Retain known-working rollback packages and export existing evidence before any upgrade. Do not uninstall or clear data just to collect logs.

## Preparation
- Check manifest versions and BUILD-PROVENANCE.txt / SHA256SUMS.txt; WCP must be 2.2.1-rc.9, CPU 1.0.0-rc.12, STBT RC4, PPS 1.0.0. Check signature with the existing author UUID.
- Park safely, use writable USB with space, leave head unit powered for export. Automatic Session Logging, Automatic USB Session Export and Detailed Session Diagnostics on; raw packet diagnostics off unless separately requested.
- WCP wireless bridge on, integrated TBT off with STBT, gasoline K5 identity on for the K5. Do not enable two publishers. PPS 100% for isolation; UI Sync, independent sync, widescreen, SXM discovery, parked video and discovery experiments off. Record any deviation.
- Keep existing phone pairing for first pass. Apply restart-required settings and restart normally between configurations; do not force re-pairing unless doing a separate controlled comparison.

## Primary matrix
| Test | Expected / record |
| --- | --- |
| CPU Ultra off, Sidebars off | Wireless standard projection, audio, stable reconnect; time from connection request to usable screen |
| Ultra on, Sidebars off | Generic virtual cluster path, stable projection; no themed bars expected |
| Ultra on, Sidebars on, UI Sync off | Visible native Sidebars, native apps, usable connection; record time, any crash/disconnect, screenshot if safe |
| Repeat themed cold start and disconnect/reconnect | At least three attempts each if stable; record failures individually, no repeated reconnect loop if head unit becomes unstable |
| Return to standard/generic mode | Fallback remains usable; compare same phone and settings |
| Optional later UI Sync | Only after base Sidebars stable; compare Center/Cluster evidence separately |

If themed startup fails, do not erase logs. Note whether iAP2 disappears, phone waits, screen remains blank, or audio continues. Preserve CPU INFO/SETUP, display registration, WCP identity generation/builder and component authentication/process lifetime evidence. A native registration event is not proof of visible Sidebars.

## Secondary parked checks
- Driver and passenger heat levels 3/2/1/off, vent 3/2/1/off and heat↔vent transitions. Compare actual physical response, BCM feedback and phone UI; stop any command that behaves unexpectedly. Keep the current legacy arbitration setting recorded, do not change multiple toggles simultaneously. No need to resolve seats before testing Sidebars.
- Steering wheel heat, climate temperature, FM, steering/knob volume, phone music/Siri, native apps, Apple Maps/Google Maps guidance; note regressions. Waze and Android Auto unverified. Do not use parked video while moving.

## Logs and rollback
End the session normally if possible. Leave USB connected for export retries; inspect CPUL-LOGS, WCP-LOGS and STBT output for finalized reports and COMPLETE.txt where applicable. Include startup-only reports, summaries and session logs even when no connection succeeded. CPU retains up to four idle reports under 20-session/64 MiB bounds; WCP has its own startup and process evidence. No guarantee of complete capture after a crash. Record configuration and approximate attempt times, but remove personal navigation addresses and secrets before sharing. If instability persists, return to the known-working package/configuration using normal HMG-API update/rollback procedures. Do not clear data before evidence export. 

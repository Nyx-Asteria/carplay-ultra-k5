# Ultra and sidebar profile reconstruction
RC5 source 2dec156; RC6 55b9ab7 was diagnostic switches, RC7 b3b4ca4 paired sidebar identity, optional StartSession and themed display IDs. RC12 retained this selection while adding API v3 and speculative theme options. Preserve RC5 core and RC7 sidebar profile, not RC12 API v3 or forced wallpaper.

| Requested profile | native mode | theme contribution | UI Sync |
|---|---:|---|---|
| Ultra off | 0 | No | No |
| Ultra on, sidebars off | 1 | No | No |
| Ultra on, sidebars on, provider probe absent | 1 | No | No |
| Ultra on, sidebars on, compatible provider | 2 | Yes, iAP2 process | Optional (default off) |

Mode 0 retains stock receiver version and clears added LIVI feature bits/display extras/enhanced RequestCarUI; ordinary VSP integration remains. Mode 1 retains virtual cluster with generic display IDs; mode 2 uses themed IDs. Both retain receiver 950.7.1 and RC7 Ultra features. Theme availability is not native activation confirmation. Native flag publication must succeed before patch request; rollback clears writable flags if publication fails. No new native hooks, theme selector, layout forcing, identity API expansion or unknown stream admission. RC5 UiSync remains unchanged, including existing cluster selection. RC7 forced center layout not imported.

Coverage: exhaustive 64 combinations of six profile inputs, exact file bytes, transitions themed→generic→Classic, repeated clear, stale experimental flags removed, blocked publication fail-closed. Existing host native tests cover INFO/SETUP and stream routing. Actual Classic, generic Ultra, and themed sidebars require parked vehicle testing with final NWP and both fresh/existing pairings. Early StartSession remains provider-owned. RC7 boot provider probe used as reference; NWP service visibility/timing and native arming need final integration verification. No cross-process atomicity claimed. Other historical settings remain temporarily while reconstructed, including parked video disabled by default.

Baseline exact-SHA CI: 46497863728 and 46498235003 both success; later run's ARM recipe generation and artifact upload verified. User confirmed PPS and other package updates ongoing; no need for speculative compatibility adapters. New-ID manifest remains pending final interface check, not a blocker for this work.

## Conservative native SETUP preservation
RC5 replaced enabledFeatures with a new list on every VSP offer. RC12 preserved the original OEM feature array and appended missing contributions. Port only that behavior: preserve OEM order and unknown values; no duplicate NCPU entries; leave malformed arrays and absent VSP untouched. Retain RC5/RC7 unconditional Ultra viewAreas behavior; do not import independent UI Sync or experimental wide-area negotiation. Host tests cover stock list retention, themed additions, repeat invocation, populated no-VSP response and malformed reply. Exact native payload must regenerate in CI. No evidence yet that this resolves historical exit-to-native projection loss.

Cycle 6 verifies the NWP 1.0 original API v2 overload against production registry; the consumer remains true for enabled sidebars, independent of the deferred event-driven 1.1.0-StS-log experiment. Provider is now nyx-wireless-projection. No 1.0 request toggle or change to display profile.

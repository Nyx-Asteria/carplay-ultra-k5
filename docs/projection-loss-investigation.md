# P1 projection loss — audio activity versus transport inactivity

Status: P1 high-priority cross-package investigation. Owner explicitly approved the documented parked test matrix, cross-package logging requirements, and acceptance criteria on 2026-11-30. Applies to the upcoming release family (owner referred to 3.0.n; current approved NCPU branch/version remains 1.0/1.0.0 unless explicitly changed). Do not infer a root cause or version rename.

## Observed and untested
- Historical projection loss when leaving CarPlay for Kia native UI without active iPhone media, including native radio or silence. Active phone media appeared to prevent it. Exact triggering component, duration and reproducibility not established.
- Owner suspects lack of phone-provided audio, or total transport inactivity after video is suspended, may look like a timeout. Active navigation sending cluster guidance while phone media is paused has not been tested.
- WCP/NWP transport or OEM resource management may be involved. NCPU is not established as the cause. Distinct from the VSP generation/ownership fix; do not mark fixed based on that change.

## Parked vehicle isolation matrix
Use identical phone, firmware, pairing and exact package commits. Start from a reproducible active session; mark exit to native UI, source transition, return attempt and any disconnect. Compare equal observation windows long enough to reproduce baseline; record time to failure, repeat each condition. Navigation can be initiated while parked; do not drive solely to generate traffic.
| Case | Phone media | Navigation | OEM source/UI |
|---|---|---|---|
| Control | Playing | Off | Exit to native home, phone audio retained |
| A | Paused | Off | Native home, silence |
| B | Paused | Off | Native FM |
| C | Paused | Active | Native home, silence |
| D | Paused | Active | Native FM |
| E | Playing then paused after exit | Off | Native home |
| F | Paused | Active | Remain in CarPlay |
| G | Paused | Off | Remain in CarPlay |

Repeat relevant cases for Classic vs Ultra, then NWP-only vs NWP+NCPU; add STBT independently where supported. If wired projection is supported, use as transport control. Active route alone does not prove cluster traffic: measure actual navigation deliveries/bytes and distinguish occasional instructions from continuous traffic. Log genuine traffic and route state; no fabricated or forced media/audio/navigation. Native radio audio is not phone audio. A navigation-only survival result supports inactivity or resource-liveness hypotheses but does not prove them. Failure despite navigation weakens a simple total-traffic explanation; check which channel is idle and which timer expires.

## Diagnostics requirements / ownership
- Correlate NCPU/NWP/STBT events using monotonic elapsed time, wall clock anchor, local session/generation IDs and package build identity. No permanent hardware identifiers, key material, addresses or raw media/route payloads.
- NCPU: DiPO session start/finalize, UI foreground/background, INFO/SETUP, VSP lane open/close and aggregate byte/packet counters, current audio source/stream/focus changes when verified hooks exist, mode transitions and resource borrow/unborrow. Explicitly distinguish projection session ended vs native UI simply in foreground.
- NWP: Wi-Fi/AP and BT handover state, control/heartbeat activity where supported, per-channel last RX/TX monotonic age and aggregate counters, socket EOF/error, timeout/watchdog reason, who initiated teardown and reconnection. Verify actual transport ownership and available instrumentation before implementing. No blind timer changes.
- STBT: navigation active/inactive and delivery counts/timestamps, not destinations or route text. Coordinate through its own workstream; do not modify companion repos from NCPU.
- Bounded periodic summaries and event-triggered snapshots near failure; preserve final records and USB export including abnormal termination. No packet flood, raw traffic or synthetic keepalive as a default workaround.
- Compare first event in teardown sequence rather than last disconnect message. Distinguish idle timeout, audio-route transition, network link loss, DiPO-initiated shutdown, and unexpected process death. Inspect exact firmware hooks and historical logs before changes.

## Acceptance
High-priority diagnostic and integration gate for upcoming stable development: reproduce or document non-reproduction on exact builds, isolate owner or explicitly document unresolved risk, ensure reliable return to CarPlay without phone media, and verify no regression with native FM/SXM, navigation and Classic fallback. No forced playback, artificial traffic or speculative watchdog bypass. If evidence points to NWP, hand off precise timeline and request fix in NWP workstream. No companion modifications in this documentation checkpoint.

NCPU implementation checkpoint: five-second VSP lane RX/TX byte/message counters and last observed ages, owned closure summaries; independent read-only audio mode/stream and foreground category samples. Native INFO/SETUP markers and 2s teardown window are also implemented. These distinguish VSP activity from source/foreground state; they do not establish phone media activity, whole-link idle, cluster traffic, audio focus or teardown initiator. NWP and STBT logs remain required for those. No synthetic traffic. Vehicle validation pending.

Cycle 14: DiPO screen-timeout and decoder-failure observation points verified in pinned HMG-API 1.1.0 maps; diagnostic-only hooks record raw numeric callback values and timeout occurrence on current service. Start/finalize raw ints retained without assigning a disconnect cause. Inactive/different-service finalization ignored by NCPU; same service reuse remains ambiguous. No force-key-frame, timeout changes or artificial traffic. Vehicle acceptance pending.

Cycle 17: virtual cluster sink now provides session-associated received byte totals and elapsed connection time, on active traffic at 5s cadence and on closure. No delay before drain; early bytes included; not STBT navigation count or phone audio state. UI Sync numeric closure summaries exclude raw bodies/choices/address; attribution observational. Actual NWP transport and STBT logs still necessary. No synthetic traffic.

Cycle 19: UI Sync and virtual cluster now each have one worker and latest pending connection; stale sockets closed on lifecycle change or replacement. Early negotiation allowed before start and only immediately following active epoch, no synthetic traffic or new timeout. Stale close may appear as local closure rather than peer teardown; preserve observed event attribution. Vehicle reconnect and early negotiation require testing.

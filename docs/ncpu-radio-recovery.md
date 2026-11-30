# NCPU radio recovery — first checkpoint

Source comparison (K5Radio.java): RC5 foundation 312 lines; RC9 4b70fcd 1033, RC10 7b9ad78 1106, RC12 0cace7ad 1149. Do not wholesale import the later radio implementation. Owner reports manual FM tuning and seek did not regress and newer source switching worked; historical metadata/cross-source issues remain.

| Area | Selection |
|---|---|
| FM tuning/seek | Existing known OEM directTune and seekUp/seekDown, unchanged arguments |
| Source selection | Preserve explicit mode2/stream38 and recover RC12 source/station request ownership and passive activation trace |
| FM discovery | Later cache retention and read-only OEM catalog/listener audit; separately opt-in; no scan at connect |
| FM/HD metadata | Compare RC9/RC10/RC12 station-bound callbacks, freshness, artwork and HD subchannel handling; not yet ported |
| SXM | Preserve later working source switch, catalog and tuning behavior only after channel ID vs number mapping verified; native list/cache/event updates preferred, avoid exhaustive probing/tuning |
| Bose | Separate getter/setter audit; no forced audio changes |

This checkpoint limits queue length to 16, checks generation and request/station tokens, rechecks actual mode/stream before dispatch, coalesces pending source activation and expires delayed tune. Pending older station/seek requests may be superseded by later requests (as RC12); an in-flight Binder call cannot be canceled. RadioActivationTrace distinguishes mode request acceptance from actual observed mode/stream acquisition. Production helper tests are not a full Android/Binder integration test. No new metadata/catalog behavior or source activation on connection. No new settings or scanning, no companion modifications. Vehicle tests required for actual source switching, rapid seek, reentry, native/phone audio coexistence and stale commands.

## Cycle 8 — discovery and producer audit
Recovered RC12 read-only cached list fields and item keys into a new bounded FmCatalog. Existing schema has 4118 mediaItems and 4119 notifier. Default off, 15s cached list poll only, no tuning scan; current-session observed frequencies are a fallback, not complete RF discovery. Cache invalidation on generation change; nonempty snapshot retained if OEM temporarily returns empty. No HD program mapping. RC12 VolumePanel.installLiveMetadata contains SIS name, program-1 ID3 tags and frequency-suffixed logo producer; RC5/current VolumePanel lacks it. Old producer samples current frequency up to 500ms after callback, not an authoritative station identity; may misattribute after rapid tuning. Separate producer from volume setting, verify callback signature/fingerprint, use bounded work and station-transition correlation before importing. No metadata producer added yet. No SiriusXM scanning introduced.

## Cycle 8 follow-up: primary metadata candidate
Direct embedded DEX table audit in K5FirmwareDump(3).zip confirms exact RadioService signatures and integer frequency/program fields, plus OEM cache API. See HANDOFF for fingerprints and Bose signatures. Separate radio producer uses same existing loader observer but not volume gate; bounded worker samples local fields at callback and checks current getter/fields before forwarding; consumer uses session/request/station epoch, callback age and order. SIS name and primary program title/artist/album restored, logo only frequency-matching PNG/JPEG. These are conservative candidate associations, not proof callback belongs to station; exact program meanings, general RDS, clear callback and HD subchannels require further evidence. No invented wire multicast mapping or speculative Bose setter. Vehicle testing pending.

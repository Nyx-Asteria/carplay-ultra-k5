# Sanitized evidence excerpts (selected, manually transcribed)

Relative intervals and technical fields only. No raw log archives, addresses, route text, session UUIDs, timestamps, packet data, personal device IDs or credentials.

## C01/C02 — startup-only
C01 session.log lines 27–30: initial contribution attempt → confirmed → generation=1 readiness=ARMED vehicleBuilt=false themeBuilt=false startRequested=true startArmed=false startSendCapability=false startReceiveCapability=false → same except startArmed=true (2.000s later).
C01 lines 41,53: phone-managed layout policy; cluster=true themedIds=true uiSync=true widescreen=0. Summary: cluster ready 5ms; UI Sync ready 26ms; no session observed at capture.
C02 lines 35,63–64: generation=1 ARMED, vehicleBuilt=false themeBuilt=false startRequested=true startArmed=false startSendCapability=false startReceiveCapability=false. Summary: cluster ready 32ms, UI Sync ready 26ms; no session observed at capture.

## C10/C12 — generic versus themed
C10 lines 59–61,69: offered VSP/altScreen/viewAreas/iAPChannel/videoPlayback/hevc, uiSync=0; enabled VSP/altScreen/viewAreas/videoPlayback; main=stock UUID alternate=virtual UUID originalCount=1; cluster first bytes=425.
C12 lines 39–41,49: same offered/enabled flags; main=Center_Display alternate=Cluster_Display originalCount=1; cluster first bytes=5667. SETUP→registration 560ms; registration→cluster data 2334ms.
C12 lines 128–132,134–137,149,169–179: repeated generation=2 ARMED vehicleBuilt=false themeBuilt=false, StartSession requested, armed varies, send/receive capability false. Initial contribution attempts recur; this does not identify their cause.

## WCP comparison
W1 standalone session.log: lines 2,13 SPP status 2→wireless start 8967ms; lines 26–34 comp5 connected→authentication success→route guidance requested.
W2 generic Ultra startup-dipo session.log: lines 3–8 SPP status 2, hotspot up, BT attached, comp4 connected, BT connected, comp4 connect success; line 16 wireless started (+15008ms from SPP status 2).
W3 themed early startup-dipo session.log: lines 3–9 SPP status 2, hotspot up, BT attached, comp4 connected, iAP2 server gone (+1194ms from comp4 connection), reinit success, BT connected.
W3 replacement startup-iap2 session.log lines 2–12: WCP 2.2.1-rc.8; identity installer entering; generation 1 armed; extension not requested; serializer installed; generation 2 armed; StartSession armed; vehicle values built=false theme value built=false; capability builder sent=false received=false; delivery unconfirmed.
W3 established session.log lines 3–9: created→started 778ms; wireless=true; total SPP-status-2-to-start from early startup=54757ms. Lines 11–19: SPP status 0; handover requested; comp5 connected; iAP2 server gone (+1195ms); Now Playing no iAP2 connection; reinit success. Lines 20–26: finalization type 1, duration 181610ms, wireless=true client=true connected=false, rxOverflow=0, rxAttempts=3, rxFailures=0; cause not stated.

## Seat command excerpts

| CPU / original lines | Side / trace | Binder requested / before | BCM result | Elapsed (logged) |
|---|---|---|---|---|
| C10 164–171 | driver #1 | 7 / 8 accepted | unconfirmed actual 8 | 3287ms |
| C10 172–178 | driver #2 | 7 / 8 accepted | superseded by #3 | — |
| C10 176–189 | driver #3 | 6 / 8 accepted | unconfirmed actual 2 | 3992ms |
| C10 195–204 | passenger #4 | 8 / 2 accepted | matched 8 | 1448ms |
| C10 208–216 | passenger #5 | 7 / 8 accepted | matched 7 | 720ms |
| C10 220–228 | passenger #6 | 6 / 7 accepted | matched 6 | 419ms |
| C10 232–242 | passenger #7 | 2 / 6 accepted | matched 2 | 1081ms |
| C10 247–255 | driver #8 | 8 / 2 accepted | unconfirmed actual 2 | 3569ms |
| C10 261–269 | driver #9 | 5 / 2 accepted | unconfirmed actual 2 | 3143ms |
| C10 275–285 | passenger #10 | 5 / 2 accepted | matched 5 | 1028ms |
| C10 290–303 | passenger #11 | 8 / 5 accepted | matched 8 | 439ms |
| C12 143–148 | driver #1 | 8 / 2 accepted | superseded by #2 | — |
| C12 148–153 | driver #2 | 8 / 2 accepted | unconfirmed actual 2 | 3051ms |
| C12 154–155 | driver #3 | 8 / 2 accepted | unconfirmed actual 2 | 3412ms |
| C12 161–168 | passenger #4 | 7 / 8 accepted | matched 7 | 400ms |

C10 lines 161–164: driver IID 1026 requested level 2, legacy=true separate=true, heatOn absent, queued transaction 213 raw 7. C10 lines 191–196: passenger IID 1030 requested level 3, legacy=true separate=true, queued transaction 214 raw 8. C10 lines 257–263 and 271–277: both vent level 3 optimistic pair withheld for inconsistent_level_power, but both commands queued with raw 5; only passenger BCM matched. C10 lines 287–303: passenger heating 3 from ventilation 3 reached raw 8 and subsequent feedback cleared ventilation level/power. C12 lines 139–155: repeated driver heating level 3 accepted, optimistic notification level 3, BCM unconfirmed, reconciled/notification level 0.

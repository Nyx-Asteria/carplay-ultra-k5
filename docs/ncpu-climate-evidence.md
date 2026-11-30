# Climate evidence and feedback correlation

Private archive audit 2026-11-30: read CPUL-LOGS session.log entries in logdump rc9(1).zip, rc10 logdump.zip and log dump latest rc.zip; deduplicated exact SHA256 bytes (20 distinct logs). This is a subset, not exhaustive archive analysis.

| Session local filename time | Evidence |
|---|---|
| Nov 26 22:46:12 | Driver requested raw 7 and 5, Binder accepted; BCM remained 8 at timeout |
| Nov 26 23:17:43 | Driver requested raw 8 and 5, Binder accepted; BCM remained 2 at timeout |
| Nov 27 18:56:17 | Nine seat requests matched BCM; driver raw 2/8/7/6/2, passenger 2/8, driver 5→8 |
| Nov 27 19:51:50 | Five matched and one superseded; heating on both sides confirmed |
| Nov 26 23:02:30 | Two passenger 24 C requests mapped to FRONT_PASSENGER_F 31/raw19 (75 F), Binder accepted, no fresh normal DATC callback and raw18 persisted; sync state differed |

These are logged observations, not direct physical measurements, not a new NCPU vehicle test. Later seat successes support existing combined raw 2=off, 3–5=vent and 6–8=heat; do not change OEM mappings without evidence. Some raw accepted commands did not produce observed feedback; root cause can include service state, vehicle state, stale callback, arbitration or command handling. Historical RC12 changed heat-off arbitration; no wholesale port. Passenger command mapping unchanged; investigate service callback and unit/readback before changing setter. 

Recovered original diagnostic trace classes from RC12 0cace7ad. Seat confirmation now excludes polls begun before command acceptance; no retry or extra USM call. The DATC callback snapshot is atomic and replacement registration uses its own Binder listener/token so late callbacks to old listener cannot alter new state. Correlation distinguishes timeout from actual feedback; no physical actuation guarantee. CI tests exercise trace behavior and snapshot replacement. Diagnostics ultimately must be gated by the planned single logging switch; current development logger not final. No raw private logs committed.

## Cycle 7 follow-up
Reopened 20 deduplicated session.log contents from same three zip archives. Found 46 seat-write log lines (includes both VSP and mapped write events, not 46 distinct commands), 40 seat-command lines (includes configuration and diagnostic lines), no detailed arbitration events. The four documented failed requests were individual level writes and generated correct OEM step 7/5/8/5. RC5/RC6 arbitration is identical; RC12 added explicit-off precedence. Recover only retained-level/off correction (both explicit off -> raw2), no legacy toggle, retain single-level behavior and raw mappings. Test both sides and all levels. Temperature setter now requires known unit and finite target, rereads unit before dispatch; drops stale-unit commands without retry. Missing Binder replies fail closed. This is a separate correctness fix, not diagnosis of historical passenger or seat failures. No raw logs committed. CI pending.

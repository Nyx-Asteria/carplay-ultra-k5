# FileTransfer / CarPlayUpdateData — isolated historical research

Imported unmodified from [WCP 3.0.0 at df77a38c648bf41976d22f12326003c9b904c67d](https://github.com/Nyx-Asteria/hmgapi-wireless-cp-aa/tree/df77a38c648bf41976d22f12326003c9b904c67d) (same source blobs on RC7-final and RC9-final). GPL-3.0-or-later; original package names and attribution preserved, including LIVI-derived OPACK semantics. See root GPL license and [original WCP license](https://github.com/Nyx-Asteria/hmgapi-wireless-cp-aa/blob/df77a38c648bf41976d22f12326003c9b904c67d/LICENSE).

This directory is **host-only research**, deliberately outside `source/mod`. No runtime callers, native hook, capability advertisement, acceptance of unknown type-130 streams, acknowledgement, archive extraction, installation or theme-version spoofing. NCPU owns native INFO/SETUP/type-130 and any future FileTransfer consumer; NWP retains original API v2 identity and serializer ownership. The historical integration documents discuss API v3; that architecture is **not** a 1.0 requirement or authorization.

## Preserved implementation

- ThemeArchiveCapture: bounded sequential decoded chunk capture with checksum.
- ThemeTransferSession: bounded decoded application-message adapter.
- ThemeOpack: narrow scalar-dictionary decoder.
- ThemeCaptureMetadata: private quarantine sidecar.
- ThemeQuarantinePair: reopen and validate quarantine pair.
- ThemeQuarantineBudget: admission limits with no automatic deletion.
- Six original synthetic host regression programs.

`bash research/filetransfer/run-tests.sh` runs the unchanged original tests outside the package build. No authentic Apple session or archive has been tested by this import. Checksum integrity is not authenticity or signature validation. No actual theme material is included.

## Research references

- [Historical FileTransfer v2 research](https://github.com/Nyx-Asteria/hmgapi-wireless-cp-aa/blob/df77a38c648bf41976d22f12326003c9b904c67d/docs/filetransfer-v2-research.md)
- [Historical disposition](https://github.com/Nyx-Asteria/hmgapi-wireless-cp-aa/blob/df77a38c648bf41976d22f12326003c9b904c67d/docs/filetransfer-disposition.md)
- [Historical CPUL integration proposal](https://github.com/Nyx-Asteria/hmgapi-wireless-cp-aa/blob/df77a38c648bf41976d22f12326003c9b904c67d/docs/cpul-filetransfer-integration.md)

The existing WCP research identifies a modern AirPlay remote-control path (stream type 130) rather than a verified legacy iAP2 FileTransfer translation. Do not reinterpret these historical findings as an implemented receiver. Future work must verify exact client UUID/transport/framing/authorization and use existing NCPU dispatcher, OPACK and cryptographic helpers where their verified semantics match. Do not ship a second decoder or crypto implementation in production. Retain this independent strict decoder only as a comparison fixture until a reviewed shared implementation can enforce equivalent bounds, duplicate-key checks and malformed-input rejection. Never weaken quarantine or authenticity requirements. No public setting or release gate in 1.0.

## Provenance

| File | Original Git blob SHA-1 |
|---|---|
| `wireless-carplay-aa/src/hmgapi/mods/wireless/ThemeArchiveCapture.java` | `590ec516a630bf8949d91611cd6381d4071892ae` |
| `wireless-carplay-aa/tests/ThemeArchiveCaptureTest.java` | `d9e03d3affaa05dc7c457cd316db15c1d16f3951` |
| `wireless-carplay-aa/src/hmgapi/mods/wireless/ThemeTransferSession.java` | `72e961b8efe6cac637d7a647d90e5c101da6267d` |
| `wireless-carplay-aa/tests/ThemeTransferSessionTest.java` | `8b0adf1e47e42bae06555d70401b21a4a2866766` |
| `wireless-carplay-aa/src/hmgapi/mods/wireless/ThemeOpack.java` | `4c1aee96a074d0d0adb1b2d12fd87d429288ba0d` |
| `wireless-carplay-aa/tests/ThemeOpackTest.java` | `a64a4954ac6a766e6dc2b2256e99623b7aae8bf9` |
| `wireless-carplay-aa/src/hmgapi/mods/wireless/ThemeCaptureMetadata.java` | `7998f076e834658d850f8f9d3ff3fbfe3b2dbfb6` |
| `wireless-carplay-aa/tests/ThemeCaptureMetadataTest.java` | `81c30ae0572408bd23bc9cac402516e62d4411be` |
| `wireless-carplay-aa/src/hmgapi/mods/wireless/ThemeQuarantinePair.java` | `62e4b2d773e333d34149441571c76ee4ea94daac` |
| `wireless-carplay-aa/tests/ThemeQuarantinePairTest.java` | `3dfab937d556d81d337cbbcf933c1c014bc44c00` |
| `wireless-carplay-aa/src/hmgapi/mods/wireless/ThemeQuarantineBudget.java` | `a15268761c6f0f295746988d64e58c75bf6f3b0f` |
| `wireless-carplay-aa/tests/ThemeQuarantineBudgetTest.java` | `5d90569165982d3e06a6f4c9bfc809a7cdb5ae61` |

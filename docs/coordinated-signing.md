# Independent signing and Nyx distribution
Current policy supersedes the temporary centralized signing handoff. Permanent signer: e3d2f300-2896-8a8b-ad51-107fa116267d. All seven companion archives independently verified by owner, pinned in release/companion-lock.json; actual Actions artifact names and IDs checked against run metadata. No companion rebuild, manifest changes or re-signing. NWP renamed to Nyx-Wireless-Projection. Original SDK pins preserved, including RC10 for PPS, Comfort and menus. Comfort APK signing belongs to its own repository.

NCPU development CI runs native and Java regressions, builds the exact ARM recipe, stages the recipe and built hooks into the SDK packager, verifies the signed archive and byte-compares payloads. Ordinary CI uses disposable keys for staging tests, never uploads disposable packages. The manual Development regression input sign_internal=true on 1.0 additionally signs NCPU with its existing secrets after all tests succeed. No publication job, no companion keys required. GitHub may require default-branch workflow registration before manual dispatch; use owner coordination, no default-branch edits here.

For an authorized internal build, download ncpu-SIGNED-INTERNAL-<exact SHA> into a local folder. On the exact same NCPU checkout, with Python 3.11+, Java and authenticated gh:

```sh
python3 source/tools/download-companions.py /path/to/companions
python3 source/tools/assemble-bundles.py --inputs /path/to/companions --ncpu /path/to/ncpu-artifact --sdk /path/to/final-sdk --output /path/to/verified-internal
```

If owner already has the seven verified archives, place each at inputs/<slot>/<signed_archive_filename> from lock; no download required. Artifact expiry requires preserved original bytes or explicit refreshed lock after verified rebuild. Never substitute a newer artifact or disposable archive. The assembler checks exact SHA-256, SDK pin, author signature, mod ID/version/name and NCPU source/payload provenance. It creates Nyx Complete Bundle (seven stable packages), NCPU Required Bundle (NCPU + stable NWP), individual stable archives and separate internal-experimental SPP archive. Original package bytes are not modified. No auto-publication; only stable downloads eligible for later release. No SPP in either stable bundle. Bundle readback verification and checksums included. Installation guide, candidate changelog, parked acceptance guide and compatibility manifest supplied; actual vehicle acceptance remains outstanding.

## Pinned artifacts
- nwp-stable: [149bac9](https://github.com/Nyx-Asteria/Nyx-Wireless-Projection/tree/149bac96248f88a6a55429aeb6bdb274ac998c6d), [signed run 46542289106](https://github.com/Nyx-Asteria/Nyx-Wireless-Projection/actions/runs/46542289106), [handoff](https://github.com/Nyx-Asteria/Nyx-Wireless-Projection/blob/149bac96248f88a6a55429aeb6bdb274ac998c6d/HANDOFF.md).
- nwp-spp-log: [a7ff505](https://github.com/Nyx-Asteria/Nyx-Wireless-Projection/tree/a7ff50557ff6bad7a935e4aa0fde6a100447104e), [signed run 46542306117](https://github.com/Nyx-Asteria/Nyx-Wireless-Projection/actions/runs/46542306117), [handoff](https://github.com/Nyx-Asteria/Nyx-Wireless-Projection/blob/a7ff50557ff6bad7a935e4aa0fde6a100447104e/HANDOFF.md).
- stbt: [c6703cf](https://github.com/Nyx-Asteria/Standalone_TBT/tree/c6703cf37f0b9d9f974f56216b9d28fa22cca030), [signed run 46542322646](https://github.com/Nyx-Asteria/Standalone_TBT/actions/runs/46542322646), [handoff](https://github.com/Nyx-Asteria/Standalone_TBT/blob/c6703cf37f0b9d9f974f56216b9d28fa22cca030/SIGNING_HANDOFF.md).
- pps: [b8bffca](https://github.com/Nyx-Asteria/Phone-Projection-Scaling/tree/b8bffcadd8286dd782f79d88b0dec749c9faf7bc), [signed run 46542399322](https://github.com/Nyx-Asteria/Phone-Projection-Scaling/actions/runs/46542399322), [handoff](https://github.com/Nyx-Asteria/Phone-Projection-Scaling/blob/b8bffcadd8286dd782f79d88b0dec749c9faf7bc/SIGNING_HANDOFF.md).
- comfort: [cd1edc5](https://github.com/Nyx-Asteria/hmgapi-comfort/tree/cd1edc5474847032660fa406f90c55adc30dc0f8), [signed run 46542338626](https://github.com/Nyx-Asteria/hmgapi-comfort/actions/runs/46542338626), [handoff](https://github.com/Nyx-Asteria/hmgapi-comfort/blob/cd1edc5474847032660fa406f90c55adc30dc0f8/SIGNING_HANDOFF.md).
- firmware-dump: [6fc9c7b](https://github.com/Nyx-Asteria/Firmware-Dump/tree/6fc9c7b3950927ca68e459283caac3bf20016095), [signed run 46542372768](https://github.com/Nyx-Asteria/Firmware-Dump/actions/runs/46542372768), [handoff](https://github.com/Nyx-Asteria/Firmware-Dump/blob/6fc9c7b3950927ca68e459283caac3bf20016095/SIGNING_HANDOFF.md).
- menus: [d74e80a](https://github.com/Nyx-Asteria/Engineering-and-Dealer-Menus/tree/d74e80ab76bcdbcf68dfc3d50a685176bade6f83), [signed run 46542354717](https://github.com/Nyx-Asteria/Engineering-and-Dealer-Menus/actions/runs/46542354717), [handoff](https://github.com/Nyx-Asteria/Engineering-and-Dealer-Menus/blob/d74e80ab76bcdbcf68dfc3d50a685176bade6f83/SIGNING_HANDOFF.md).

## Final freeze workflow
The exact 1.0 push commit message `Freeze NCPU 1.0.0 internal signed candidate` is an explicit one-time internal signing trigger. Ordinary pushes still run only disposable staging tests; permanent signer steps run after all native and Java regressions and synthetic assembly tests pass. No publication. The separate assembly job uses the read-only workflow token to try cross-repository artifact downloads; access is not assumed. If blocked, download the signed NCPU artifact and the `ncpu-bundle-sdk-<SHA>` verifier subset from that successful run, then use authenticated `gh` locally. From the exact freeze checkout:

```sh
bash source/tools/finalize-internal.sh <workflow-run-id> /path/to/output
```

This retrieves both artifacts, verifies their workflow SHA, obtains the seven pinned companion archives and verifies/assembles both bundles. The output directory must not exist. No private key material required or publication performed. If a run fails before signing, fix and revalidate before explicitly authorizing a new signed candidate.

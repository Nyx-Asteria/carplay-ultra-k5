# RC12 candidate build

RC12 uses the existing permanent author key for all seven packages. GitHub Actions reads the established repository signing secrets only in the signing step; it verifies the author UUID and signatures, package IDs/versions, checksums and provenance before publishing a normal Latest vehicle-testing release. Manual runs default to artifact only. No disposable key or PPS version substitution is used.

For a vehicle-installable bundle, use the same build script with your existing permanent author key and adjacent .pub, on a disposable clean Linux checkout. Requires JDK 17, Android SDK (ANDROID_HOME, build tools and platform 19), clang/lld/llvm, qemu-system-arm, zip/unzip, mksh and python3-pyelftools. Use the exact green candidate source SHA from the handoff/CI, not a moving branch. Keep key files outside the repository and never paste them into chat.

```bash
# From the root of a fresh, detached CPU candidate checkout:
git clone --no-checkout https://github.com/Open-HMG/HMG-API.git .hmgapi
git -C .hmgapi checkout --detach daa083717f07565ba16dc8a4d26291b7d68d3bf4
git clone --no-checkout https://github.com/Nyx-Asteria/hmgapi-comfort.git .comfort
git -C .comfort checkout --detach 2724ac576da1f05991efdd34a8182fb7651c86bb
git clone --no-checkout https://github.com/Nyx-Asteria/HMG-IconDump.git .collector
git -C .collector checkout --detach 55e8de065f32776ab9eb466207364e0bb66bf29b
git clone --no-checkout https://github.com/Nyx-Asteria/hmgapi-wireless-cp-aa.git .wireless
git -C .wireless checkout --detach a443285ae41c76fb48d9d867b1931f925a5b7c51
git clone --no-checkout https://github.com/Nyx-Asteria/Phone-Projection-Scaling.git .pps
git -C .pps checkout --detach bd57be364d95d9542b5aaf81269fa2b8dc1d35e2
git clone --no-checkout https://github.com/Nyx-Asteria/Standalone_TBT.git .tbt
git -C .tbt checkout --detach fac2ec367028a97334d548c53d5930d768ec2694
(cd .hmgapi && ./build.sh sdk)
mkdir -p out/sdk
unzip -q .hmgapi/out/dist/hmgapi-mod-sdk-*.zip -d out/sdk
bash source/tools/build-rc12-candidate.sh owner /absolute/path/to/your-existing.key
```

The script refuses incorrect dependency SHAs, tracked modifications, existing staging/package output and the wrong author UUID. It builds and verifies seven packages, regenerates native CPU/WCP payloads, and writes out/release/CarPlay-Ultra-Lite-K5-1.0.0-rc.12-testing-bundle.zip with hashes, provenance and test guide. Use a fresh checkout on retry; builds modify generated native outputs. Check the resulting bundle before installation. The local script never publishes; the rc12-final release workflow publishes only after the verified package job succeeds.

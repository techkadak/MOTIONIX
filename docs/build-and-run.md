# Build and Run Guide

See [`setup-and-build-guide.md`](setup-and-build-guide.md) for full prerequisites, `local.properties` setup, and local Termux / GitHub Actions Gradle commands:

```bash
# Local Termux ARM64 build (using local.properties sdk.dir + native aapt2 override)
./gradlew testDebugUnitTest assembleDebug -Pandroid.aapt2FromMavenOverride=/data/user/0/ai.antigem/files/usr/bin/aapt2

# Standard Desktop / GitHub Actions CI build
./gradlew testDebugUnitTest assembleDebug
```

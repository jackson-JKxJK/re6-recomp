# RE6 Opt Test

Experimental Android ARM64 build, separate package `io.github.jacksonjk.re6opttest`.

The ADPF change reduces thread membership scans to four per second while keeping per-frame CPU sampling, and retries refused session creation with bounded backoff. The `build` workflow produces `re6-opt-test.apk` and a SHA-256 checksum; the APK is debug-key signed in Release mode. Lua support is disabled in this experimental build. No game assets are included.

Test the same scene and settings against the original APK, after warming shader caches. Compare frame pacing, FPS, RAM and temperature. Back up saves and use a separate writable data directory when comparing installs. Graphics settings are unchanged by the native patch. If using Mali, test the existing ASTC texture option and empty-barrier optimization separately; revert any option causing visual artifacts or instability. No device benchmark has been performed.

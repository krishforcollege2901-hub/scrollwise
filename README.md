# Scrollwise (Milestones 1–3, ordered-signal hardening)

Independent short-form-video counter. Original code and naming; no third-party app code or assets.

## Build status: NOT built, NOT tested
The authoring sandbox has no Gradle, Kotlin compiler, Android SDK or network. Nothing here has been compiled and
no test has been executed. Treat the first sync as the first compile and expect to fix a few errors.

## Build & test (run these; this is the real acceptance gate)
```
sh scripts/bootstrap-gradle-wrapper.sh        # or: gradle wrapper --gradle-version 8.9, or just open in Android Studio
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug                  # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest      # Room duration assertions, needs a device/emulator
```
Toolchain pinned in `gradle/libs.versions.toml`: AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Hilt 2.52,
Room 2.6.1, Compose BOM 2024.12.01, JDK 17. Versions were chosen from memory; bump only if sync complains.

## Accessibility config (res/xml/accessibility_service_config.xml)
Events: window state/content changed, view scrolled, windows changed. Flags: report view IDs, retrieve interactive
windows, include not-important views. `canRetrieveWindowContent=true`, `canPerformGestures=true`,
`notificationTimeout=500`. No `packageNames` in XML; filtering is in `ScrollwiseAccessibilityService`.

## Device verification (debug build)
Open the app, tap **Open Accessibility settings**, enable the service. Use the **Diagnostics** tab: green banner
`ACCESSIBILITY CONNECTED`; a red `DETECTOR ERROR` banner means a detector threw (see rows with `ERROR`).
Each row: package, detector+version, `short`, `supp`, `ad`, NEW/SAME/RECENT, dwell, counted, key hash, reason, xN.
Tap **Copy log** to share (hashes and flags only; no captions, usernames or descriptions).

| # | Do this | Expect in Diagnostics / Today | If it fails |
|---|---|---|---|
| 1 | Open Instagram Home | no rows with `short=true`; no count | `short=true` on Home: pager ID visible outside Reels |
| 2 | Enter Reels | `short=true`, `key=ig:…`, `NEW`, `tracking-started` | `short=false` in Reels: `clips_viewer_view_pager` not matched. `pending-key` repeating: container description is null |
| 3 | Watch a reel > 1 s | `COUNTED` reason `dwell-timer` (dwell ≈ 750), Today +1, later `FINALIZED_COUNTED` | tracking started but never counted: timer not firing or a DB `ERROR` row |
| 4 | Swipe through in < 0.7 s | `DISCARDED` `below-threshold:next-reel`, no +1 | counted anyway: dwell timing bug |
| 5 | Stay on one reel | `SAME` / `same-reel` rows (collapsed ×N), no second `COUNTED` | second `COUNTED`: key unstable (compare key hashes) |
| 6 | Swipe back to a counted reel (< 5 min) | `RECENT` / `recent-skip`, no +1 | `NEW` instead: key changed between visits |
| 7 | Find a sponsored reel | `ad=true`, `ad-skipped`, no +1 | counted with `ad=false`: marker missing (tell me what the label looks like) |
| 8 | Open comments | `supp=true`, `suppressed-preserve`; no new `NEW` | `short=false` while comments open: pager hidden by the sheet (then tracking is finalized) |
| 9 | Close comments | same key, `SAME`, tracking continues, no double count | `RECENT`: tracking was finalized during comments |
| 10 | Switch to another app | `FINALIZED_COUNTED` or `DISCARDED` with reason `app-switch` | no finalize row: foreign-app detection too narrow |
| 11 | Lock the screen | finalize row with reason `screen-off` | none: SCREEN_OFF receiver not firing |
| 12 | Toggle the accessibility service off/on | rows `service-unbound`, then `service-connected`; banner returns; next reel `NEW`; no `COUNTED` from stale state | count right after reconnect without watching: stale `active` survived |

Most likely to need tuning on a real device: whether comment-editor / snackbar IDs are only visible while a sheet
is open (we require *visible*), sponsored/CTA markers, and whether the `clips_*` IDs match your Instagram version
(all centralized in `InstagramConstants.kt`).

## Service lifecycle (race-safe)
`ServiceLifecycleCoordinator` owns connect/disconnect. Startup is sequential and generation-guarded:
stop old engine -> generation++ -> await old loop -> flush tracker + reset detectors -> verify generation is
still current -> start exactly one `DetectionEngine`. Every connect/shutdown cancels the previous lifecycle job,
so a stale startup can neither clear a newer session nor start an engine after unbind/destroy. The screen-off
receiver is registered at most once per connection (guard flag) and always unregistered on shutdown.
Tracker persistence inside its mutex is wrapped in `NonCancellable`, so a cancelled lifecycle job can never
leave a half-applied count. Covered by `ServiceLifecycleCoordinatorTest` (7 cases).

## Ordered control signals (flush race fix)
Every event flush (`screen-off`, `app-switch`) now travels through the same ordered queue as package
evaluations: `lifecycle.flush(reason)` -> `DetectionEngine.offerFlush` -> `EngineSignalPump` (one coroutine).
The queue is UNLIMITED so a flush can never be conflated away; evaluations are coalesced to the latest
package; queued flushes run before the pending evaluation; and a flush arriving during the 200 ms rate-limit
wait runs immediately. The service no longer launches independent `appScope` flush coroutines.
Tests: `EngineSignalPumpTest` (app-switch then Reel B, screen-off then immediate event, flush during wait,
burst coalescing, flush ordering, stopped pump).

## Local Windows runbook
`.\scripts\local-verify.ps1` generates/validates the wrapper (needs Android Studio once, or Gradle 8.9 on PATH),
checks `Gradle 8.9`, runs `clean` + `:app:testDebugUnitTest`, prints Total/Passed/Failed/Skipped, runs
`:app:assembleDebug`, prints APK path/size/SHA-256, runs the instrumented tests if `adb devices` shows a
device, installs the APK, then captures logcat after you finish the manual Instagram run. Output goes to
`verify-output\`. Use `-SkipDevice` to stop after the APK.
If the build fails, send the first compiler error with its file/line. Hilt/KSP: only if the error is
Hilt's processor, switch Hilt to KAPT and keep KSP for Room; Room: only on a Kotlin 2/KSP error.

## Diagnostics health
- **CURRENT HEALTH**: result of the most recent evaluation only. A recovered detector turns green again.
- **TOTAL FAILURES**: cumulative history (reset only by Clear).

## Design notes
- Dwell uses the monotonic clock; dates use local `yyyy-MM-dd` keys (counts are never zeroed).
- A delayed count job carries an immutable start token and re-checks it under the tracker mutex.
- Dedup: `package|key`, 5-minute TTL, LRU-bounded (256). RECENT revisits are never tracked.
- Room durations are monotonic: `updateDuration` ignores any value that is not larger than the stored one.
- Room: initial count adds the first dwell to event/daily/hourly rows; on exit only the *delta*
  (final − initial) is added to daily/hourly, attributed to the event's own day and hour.
- Instagram ad scan (up to 800 nodes) is throttled to once per second per reel identity.
- Detector output carries only opaque hashes; diagnostics never store or display raw UI text.

---

## Full integrated build pass (2026-12-07)

This branch now wires the earlier Milestone 1-3 counter foundation into one product-shaped app. It is intentionally an independent implementation: no BrainPal source code, artwork, branding, private endpoints, or copied UI assets are included.

### Integrated in this pass

- Primary Accessibility counting with ordered evaluate/flush pipeline, 750 ms dwell, 5-minute dedup, Room daily/hourly/event storage and diagnostics.
- Detectors for Instagram Reels, YouTube Shorts, Facebook Reels, Snapchat Spotlight and an experimental TikTok detector. Ads are represented with stable opaque keys so they participate in limit decisions but never increment the counter.
- Five-state original brain mascot: HEALTHY (0-49), TIRED (50-99), STRESSED (100-149), FRIED (150-199), DESTROYED (200+).
- Draggable TYPE_APPLICATION_OVERLAY counter with mascot + today's total, persisted position, temporary tap-to-hide, screen/app-switch hiding and count updates.
- Daily limit engine for Instagram/YouTube. The currently allowed reel can finish; after the limit is reached the next new key opens the block activity. Strict-lock mode removes the pause option.
- Onboarding for Accessibility, overlay, Usage Access and notifications.
- UsageStats + audio-playback fallback service and a 15-minute fallback heartbeat worker.
- Permission-health worker, boot/package-replaced recovery and date/time/time-zone receiver.
- Today dashboard, hourly stats screen, blocks screen, settings screen, diagnostics screen, local streak calculation and social/battle-ready UI/model shell.
- Buddy AppWidget with current count and brain state, plus refresh hooks on count/date changes.
- Limit/permission notifications and a privacy-first aggregate sync interface (no backend endpoint is bundled).

### Important runtime caveats

This environment does not contain the Android SDK/Gradle wrapper, so the full Android project has **not** been compiled here. The existing Windows runbook (`scripts/local-verify.ps1`) remains the build gate. The first local build may expose normal Android/Hilt/KSP/API integration errors that must be fixed from real compiler output.

The cross-app detectors are based on static reverse-engineering evidence and resilient heuristics, but only Instagram had the earlier detailed implementation focus. YouTube/Facebook/Snapchat/TikTok must be verified against the currently installed versions of those apps on a real phone. Accessibility view IDs can change after target-app updates.

The fallback tier is intentionally approximate and privacy-limited. Public Android `AudioPlaybackConfiguration` does not expose a stable public player-interface ID, so the fallback uses the configuration object's hash only as a temporary identity hint. Muted playback can be missed.

Friends/battles and cloud sync have local interfaces/models but no copied BrainPal backend. A real account/social service must be implemented independently if those features are needed online.

### First real build

On Windows, generate/restore the official Gradle 8.9 wrapper, then run:

```powershell
.\scripts\local-verify.ps1 -SkipDevice
```

Once the APK builds, rerun without `-SkipDevice` with a phone attached and use the Diagnostics tab to validate each target app.

---

## Full integrated snapshot

This branch now contains the complete Scrollwise product shell in one project rather than only Milestones 1–3. It includes multi-app detectors, the original five-stage brain mascot, a foreground floating counter, daily-limit blocking, an approximate UsageStats/audio fallback tier, onboarding, recovery workers, stats/settings/blocks/friends screens, a widget, and basic notifications.

Important: these additions have been structurally checked but **not Android-compiled in the cloud container** because the Android SDK and Gradle wrapper binary are unavailable here. Run `scripts/local-verify.ps1` on the Windows development machine before treating the project as working.

### Recommended local gate

```powershell
.\scripts\local-verify.ps1 -SkipDevice
```

After that passes, connect a phone and run:

```powershell
.\scripts\local-verify.ps1
```

The highest-value runtime checks are current Instagram/YouTube detector IDs, foreground overlay behavior, and fallback reliability.

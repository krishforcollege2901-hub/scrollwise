# Scrollwise full integrated build status

## Integrated source coverage

- Race-safe counter state machine / Room / diagnostics: integrated
- Instagram + Instagram Lite detector: integrated (runtime tuning pending)
- YouTube Shorts detector: integrated (runtime tuning pending)
- Facebook + Facebook Lite detector: integrated heuristic (runtime tuning pending)
- Snapchat Spotlight detector: integrated heuristic (runtime tuning pending)
- TikTok detector: integrated experimental
- Ads skip / suppression / dwell / dedup: integrated
- 5-stage original brain mascot (0/50/100/150/200): integrated
- Floating live brain counter: foreground overlay service, draggable, edge snap, tap-to-open, long-press temporary hide, +1 and milestone feedback
- Per-app enable/disable toggles: integrated
- Daily limit + next-reel block activity: integrated for Instagram/YouTube
- UsageStats/audio fallback tier: foreground-service implementation, shared tracker/storage, periodic heartbeat; runtime reliability varies by OEM/Android background-start policy
- Onboarding / permission shortcuts: integrated
- Boot/date/permission/fallback recovery workers: integrated
- Home / stats / blocks / settings / diagnostics: integrated
- Local within-limit streak calculation: integrated
- Buddy widget: integrated
- Notifications: limit + permission-health basics integrated
- Friends/battles: local UI/model shell; private/social backend intentionally absent
- Sync: privacy-first interface only; backend intentionally absent

## Reliability hardening included

- Ordered Evaluate/Flush signal pump prevents stale app-switch/screen-off flushes from clearing newer sessions.
- Service lifecycle generation guard prevents stale reconnect startup.
- Reel durations are monotonic in Room.
- Foreground notifications added for long-running overlay/fallback services.
- Fallback service self-stops when primary Accessibility counting is healthy.
- Lite package symbols and detector routing are defined consistently.

## Verification performed in this container

- Android build: NOT RUN (Android SDK/Gradle wrapper unavailable here).
- Pure Kotlin smoke compile: PASS for BrainState/BattleRules/SupportedApps.
- XML well-formedness parse: PASS for manifest + resources.
- Structural delimiter sweep: PASS across Kotlin sources.
- SupportedApps symbol consistency: PASS.
- Test methods present: 66 total across JVM + instrumented sources.

## Still requires real Android verification

1. Gradle/Hilt/Room/KSP compilation on JDK 17 + Android SDK 35.
2. All JVM tests and Room instrumented tests.
3. Accessibility detector matrix against current Instagram/YouTube/Facebook/Snapchat/TikTok builds.
4. Overlay foreground-service behavior across Android 12-15 and OEM background restrictions.
5. Fallback audio/UsageStats accuracy, especially muted playback and OEM process killing.
6. Block-overlay relaunch/Back/Home behavior on physical devices.
7. Widget rendering on launcher variants.

Do not call this production-ready until those gates pass.

#!/usr/bin/env sh
# Fetches the official Gradle 8.9 wrapper files (gradlew, gradlew.bat, gradle-wrapper.jar) and verifies the jar.
# The jar is a binary produced by Gradle, so it cannot be authored by hand. Run from the project root.
set -eu
TAG="v8.9.0"
BASE="https://raw.githubusercontent.com/gradle/gradle/${TAG}"
mkdir -p gradle/wrapper
curl -fsSL "${BASE}/gradlew" -o gradlew
curl -fsSL "${BASE}/gradlew.bat" -o gradlew.bat
curl -fsSL "${BASE}/gradle/wrapper/gradle-wrapper.jar" -o gradle/wrapper/gradle-wrapper.jar
chmod +x gradlew
EXPECTED="$(curl -fsSL https://services.gradle.org/distributions/gradle-8.9-wrapper.jar.sha256 | tr -d ' \r\n')"
ACTUAL="$(sha256sum gradle/wrapper/gradle-wrapper.jar | cut -d' ' -f1)"
if [ "$EXPECTED" != "$ACTUAL" ]; then
  echo "wrapper jar checksum mismatch: expected $EXPECTED got $ACTUAL" >&2
  exit 1
fi
echo "Gradle wrapper ready. Next: ./gradlew :app:testDebugUnitTest && ./gradlew :app:assembleDebug"

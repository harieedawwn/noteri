#!/usr/bin/env bash
# Claude Code environment setup script (paste "bash tools/claude-setup.sh" into the environment's Setup script).
# Runs once when a session container starts: Android SDK + every Gradle dependency, slowly and with retries,
# so the agent can build with --offline and never hits HTTP 429 mid-task. Never fails the session.
cd "$(dirname "$0")/.." || exit 0
bash tools/setup-android.sh || true
for i in 1 2 3; do
  ./gradlew -q --no-daemon prefetch && break
  echo "prefetch attempt $i failed, waiting $((i*20))s"; sleep $((i*20))
done
# Warm the build itself (aapt2, kotlin compiler, test runtime) so the first offline build works.
./gradlew -q --no-daemon assembleDebug testDebugUnitTest -x lint >/dev/null 2>&1 || true
exit 0

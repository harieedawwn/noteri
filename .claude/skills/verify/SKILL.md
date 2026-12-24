---
name: verify
description: Checks a change by really running this project the way a person uses it. Run before committing code and before marking a phase DONE.
---
1. `scripts/check.sh` (returns at once if this exact code already passed).
2. Go through the part that changed as a user would, once: start the app in the background, drive it with a short script, include one thing that should fail or be refused.
3. Show evidence as text (assertion output, `tools/imgdiff.py`). Only for a new look: one contact sheet.
Commands for this repo: there is no emulator. Drive a screen in a Robolectric compose test (`./gradlew --offline -q testDebugUnitTest --tests "vn.noteri.XTest"`); look at it with `./gradlew --offline -q recordRoborazziDebug --tests "vn.noteri.XScreenshotTest"`, PNGs in `app/build/outputs/roborazzi/`, tiled with `tools/contact_sheet.py`.

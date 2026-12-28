#!/usr/bin/env bash
set -euo pipefail
ID=io.github.reisalexsander814_crypto.cobalto
./gradlew :app:connectedDebugAndroidTest --stacktrace
mkdir -p telas
./gradlew :app:installDebug
adb shell am start -W -n $ID/.MainActivity
sleep 4
adb exec-out screencap -p > telas/inicio.png

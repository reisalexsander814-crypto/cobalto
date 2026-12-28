#!/usr/bin/env bash
set -euo pipefail
ID=io.github.reisalexsander814_crypto.cobalto
mkdir -p telas
./gradlew :app:installDebug

# Toca no elemento com o texto indicado, como uma pessoa faria.
tocar() {
  local xy=""
  for _ in 1 2 3 4 5; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    xy=$(adb shell cat /sdcard/ui.xml | python3 -c '
import re, sys
m = re.search(r"text=\"" + re.escape(sys.argv[1]) + r"\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read())
if m:
    a, b, c, d = map(int, m.groups()); print((a + c) // 2, (b + d) // 2)
' "$1") || true
    [ -n "$xy" ] && break
    sleep 1
  done
  [ -n "$xy" ] || { echo "Não achei na tela: $1"; return 1; }
  # Toque um pouco mais longo, para aparecer na gravação.
  adb shell input swipe $xy $xy 150
  sleep 2
}
foto() { adb exec-out screencap -p > "telas/$1.png"; }

# Confirmações do próprio Android que cobririam a tela na demonstração.
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put system show_touches 1
adb shell input keyevent KEYCODE_HOME
sleep 3
adb shell screenrecord --time-limit 120 --bit-rate 6000000 --size 720x1600 /sdcard/demo.mp4 &
GRAVACAO=$!
sleep 2
adb shell am start -W -n $ID/.MainActivity
sleep 3; foto 1-inicio
tocar Aparelho; foto 2-aparelho
tocar Voltar
tocar Terminal; foto 3-terminal
tocar Voltar
tocar Sair; foto 4-depois-de-sair
sleep 1
adb shell pkill -INT screenrecord || true
wait $GRAVACAO || true
sleep 1
adb pull /sdcard/demo.mp4 telas/demonstracao.mp4

# A tela do Cobalto não pode continuar aberta depois de sair.
if adb shell dumpsys activity activities | grep -E "ResumedActivity" | grep -q "$ID"; then
  echo "O Cobalto continuou aberto depois de Sair"; exit 1
fi

./gradlew :app:connectedDebugAndroidTest --stacktrace

#!/usr/bin/env bash
set -euo pipefail
ID=io.github.reisalexsander814_crypto.cobalto
mkdir -p telas
./gradlew :app:assembleRelease
# A demonstração e as medidas usam a versão entregue, no formato de tela do Realme Note 60.
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell wm size 720x1600
adb shell wm density 320
MEDIDAS=telas/medidas.txt
medir() {
  echo "== $1" >> $MEDIDAS
  adb shell dumpsys meminfo $ID | grep -E "TOTAL PSS|TOTAL RSS|Native Heap|Dalvik Heap|Graphics:" | head -8 >> $MEDIDAS
}

# Toca no elemento com a etiqueta indicada, como uma pessoa faria.
tocar() {
  local xy=""
  for _ in 1 2 3 4 5; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    xy=$(adb shell cat /sdcard/ui.xml | python3 -c '
import re, sys
m = re.search(r"resource-id=\"" + re.escape(sys.argv[1]) + r"\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read())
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
adb shell cmd uimode night yes
adb shell getprop ro.build.version.release >> $MEDIDAS
adb shell cat /proc/meminfo | head -1 >> $MEDIDAS
ls -l app/build/outputs/apk/release/app-release.apk | awk '{print "tamanho do APK:", $5}' >> $MEDIDAS
echo "== abertura a frio" >> $MEDIDAS
for _ in 1 2 3 4 5; do
  adb shell am force-stop $ID; sleep 2
  adb shell am start -W -n $ID/.MainActivity | grep TotalTime >> $MEDIDAS
  sleep 2
done
adb shell am force-stop $ID
adb shell input keyevent KEYCODE_HOME
sleep 3
adb shell screenrecord --time-limit 170 --bit-rate 5000000 --size 720x1600 /sdcard/demo.mp4 &
GRAVACAO=$!
sleep 2
adb shell am start -W -n $ID/.MainActivity
sleep 6; foto 01-desktop; medir "só o desktop"
tocar menu; foto 02-menu
tocar menu-MONITOR; sleep 2; foto 03-monitor
tocar menu; tocar menu-CALCULADORA; foto 04-calculadora
tocar menu; tocar menu-TERMINAL; tocar terminal-3
adb shell input text 'ls%s/system'; adb shell input keyevent ENTER
sleep 2; foto 05-terminal
adb shell input keyevent BACK; sleep 1
medir "monitor, calculadora e terminal"
tocar menu; tocar organizar; foto 06-organizadas
tocar menu; tocar menu-NAVEGADOR; sleep 12; foto 07-navegador; medir "com o navegador aberto"
adb shell dumpsys meminfo | grep -m3 -iE "sandboxed_process|webview" >> $MEDIDAS || true
adb shell toybox | wc -w | xargs echo "comandos do toybox:" >> $MEDIDAS
tocar menu; tocar menu-ARQUIVOS; tocar local-celular; foto 08-arquivos-sem-permissao
tocar menu; tocar menu-APLICATIVOS; sleep 2; foto 09-aplicativos
tocar menu; tocar menu-CONFIGURACOES; tocar modo-CLARO; foto 10-claro
tocar avisos; foto 11-avisos; tocar avisos
# Queda forçada: o desktop precisa voltar sozinho.
sleep 4; adb shell am force-stop $ID; sleep 2
adb shell am start -W -n $ID/.MainActivity; sleep 5; foto 12-recuperado
tocar sair; foto 13-depois-de-sair
sleep 1
adb shell pkill -INT screenrecord || true
wait $GRAVACAO || true
sleep 1
adb pull /sdcard/demo.mp4 telas/demonstracao.mp4
adb logcat -d -s AndroidRuntime:E > telas/falhas-da-versao-entregue.txt
cat $MEDIDAS

# A tela do X-OS não pode continuar aberta depois de sair.
if adb shell dumpsys activity activities | grep -E "ResumedActivity" | grep -q "$ID"; then
  echo "O X-OS continuou aberto depois de Sair"; exit 1
fi

# Os testes automáticos usam a versão de depuração.
adb shell pm clear $ID
adb logcat -c
RC=0
./gradlew :app:connectedDebugAndroidTest --stacktrace || RC=$?
adb logcat -d -s XOS_LEITURA:I AndroidRuntime:E > telas/leituras-do-emulador.txt || true
exit $RC

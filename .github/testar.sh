#!/usr/bin/env bash
set -euo pipefail
ID=io.github.reisalexsander814_crypto.cobalto
LANCADOR=com.google.android.apps.nexuslauncher
mkdir -p telas
./gradlew :app:assembleRelease
# Instalar por cima da 0.4 não pode apagar nada. O arquivo é criado e lido pelo Terminal de cada versão.
provar_atualizacao() {
  git fetch -q --depth 1 origin resultados && git show FETCH_HEAD:cobalto.apk > /tmp/estavel.apk || { echo "Sem a versão estável para comparar"; return 1; }
  adb install -r /tmp/estavel.apk
  adb shell dumpsys package $ID | grep -m1 versionName | tee telas/atualizacao.txt
  adb shell appops set --uid $ID MANAGE_EXTERNAL_STORAGE allow
  adb shell am start -W -n $ID/.MainActivity; sleep 5
  tocar barra-TERMINAL; sleep 2; tocar terminal-1
  adb shell input text 'echo%sda04%s\>%sDocumentos/prova.txt'; adb shell input keyevent ENTER; sleep 2
  adb shell am force-stop $ID
  adb install -r app/build/outputs/apk/release/app-release.apk
  adb shell dumpsys package $ID | grep -m1 versionName | tee -a telas/atualizacao.txt
  adb shell am start -W -n $ID/.MainActivity; sleep 5
  # A janela do terminal volta sozinha, porque a versão anterior foi interrompida.
  foto 00-novidades; tocar fechar-novidades; tocar terminal-1; sleep 2
  adb shell input text 'cat%sDocumentos/prova.txt%s\>%s/sdcard/prova.txt'; adb shell input keyevent ENTER; sleep 2
  adb shell cat /sdcard/prova.txt | tee -a telas/atualizacao.txt
  adb exec-out screencap -p > telas/00-atualizacao.png
  adb shell cat /sdcard/prova.txt | grep -qx da04
  adb shell rm -f /sdcard/prova.txt; adb shell pm clear $ID
}
# A demonstração e as medidas usam a versão entregue, no formato de tela do Realme Note 60.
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
  for _ in $(seq 1 "${TENTATIVAS:-12}"); do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    xy=$(adb shell cat /sdcard/ui.xml | python3 -c '
import re, sys
m = re.search(r"resource-id=\"" + re.escape(sys.argv[1]) + r"\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read())
if m:
    a, b, c, d = map(int, m.groups()); print((a + c) // 2, (b + d) // 2)
' "$1") || true
    [ -n "$xy" ] && break
    # Aviso de que outro programa do emulador travou: fecha o programa e tenta de novo. O do X-OS fica na tela e reprova.
    if adb shell cat /sdcard/ui.xml | grep "aerr_" | grep -vq "X-OS"; then adb shell am force-stop $LANCADOR; fi
    sleep 1
  done
  [ -n "$xy" ] || { echo "Não achei na tela: $1"; adb exec-out screencap -p > "telas/faltou-$1.png"; return 1; }
  # Toque um pouco mais longo, para aparecer na gravação.
  adb shell input swipe $xy $xy 150
  sleep 2
}
foto() { adb exec-out screencap -p > "telas/$1.png"; }

adb shell settings put secure immersive_mode_confirmations confirmed
# O aviso de que outro programa do emulador travou cobriria a tela. Se quem travar for o X-OS, travou_o_xos acusa.
adb shell settings put global hide_error_dialogs 1
travou_o_xos() { if adb logcat -d -s ActivityManager:E | grep "ANR in $ID"; then echo "O X-OS parou de responder"; return 0; fi; return 1; }
adb logcat -G 16M
# O aviso pode ter aberto enquanto o emulador ainda ligava, antes do ajuste acima.
adb shell am force-stop $LANCADOR
provar_atualizacao
# Confirmações do próprio Android que cobririam a tela na demonstração.
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put system show_touches 1
adb shell cmd uimode night yes
adb shell settings put system time_12_24 24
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
# Arquivos de exemplo na memória do celular virtual, para o Explorador ter o que mostrar.
adb shell appops set --uid $ID MANAGE_EXTERNAL_STORAGE allow
adb push app/src/main/res/drawable-nodpi/papel_cobalto.webp /sdcard/Pictures/Papel_de_parede.webp
adb push README.md /sdcard/Documents/Leia-me.txt
adb push docs/arquitetura.md /sdcard/Documents/Plano.md
adb push .github/testar.sh /sdcard/Documents/testar.sh
adb shell mkdir -p /sdcard/Documents/Projetos /sdcard/Documents/Contratos

girar() { adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation "$1"; sleep 3; }
teclas() { adb shell input keycombination CTRL_LEFT ALT_LEFT "$1"; sleep 1.5; }
digitar() { adb shell input text "$1"; adb shell input keyevent ENTER; sleep 1; }

adb shell input keyevent KEYCODE_HOME
sleep 3
adb shell screenrecord --time-limit 175 --bit-rate 5000000 /sdcard/demo.mp4 &
GRAVACAO=$!
sleep 2
adb shell am start -W -n $ID/.MainActivity
sleep 6; medir "só o desktop"
tocar fechar-novidades || true
# Deita pela opção do próprio X-OS, como a pessoa faria.
tocar rapido; tocar quadro-Tela; sleep 2; tocar rapido; foto 01-desktop
tocar menu; foto 02-menu-iniciar; tocar menu
tocar barra-ARQUIVOS; tocar maximizar-1; tocar local-celular; sleep 1; foto 03-explorador
tocar minimizar-1
tocar barra-NAVEGADOR; sleep 12; foto 04-navegador; medir "com o navegador aberto"
tocar minimizar-2
tocar menu; tocar menu-TERMINAL; tocar terminal-3
digitar 'uname%s-sm'; digitar 'ls%s/sdcard/Documents'
sleep 1; foto 05b-terminal-com-teclado
# Fecha o teclado só se ele estiver aberto; sem ele, o botão Voltar minimizaria a janela.
if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent BACK; fi
sleep 2; foto 05-terminal
tocar barra-ARQUIVOS; teclas O; sleep 1; foto 06-duas-janelas
tocar menu; tocar menu-CONFIGURACOES; tocar categoria-PERSONALIZACAO; foto 07-configuracoes
medir "explorador, navegador, terminal e configurações"
tocar categoria-BACKUP; foto 07b-backup; tocar categoria-SISTEMA; foto 07c-modo-de-uso; { adb shell input swipe 600 600 600 250 400; sleep 1; TENTATIVAS=4 tocar categoria-REDE && { sleep 3; foto 07d-rede; }; adb shell input swipe 600 250 600 650 400; sleep 1; } || true; tocar categoria-PERSONALIZACAO
tocar visao-geral; sleep 1; foto 08-visao-geral; tocar visao-geral
tocar rapido; foto 09-ajustes-rapidos
tocar relogio; foto 10-calendario; tocar relogio
tocar rapido; tocar quadro-Tela; sleep 2; tocar rapido
teclas D; foto 11-em-pe-desktop
tocar menu; foto 12-em-pe-menu; tocar menu
tocar menu; tocar secao-TODOS; tocar menu-ARQUIVOS; foto 13-em-pe-explorador
tocar menu; tocar menu-TERMINAL; foto 14-em-pe-janelas
# Programas novos, no fim para não mudar o resto da demonstração.
# Se o programa estiver fora da parte visível da lista, fecha o menu para não atrapalhar o próximo.
abrir_novo() { tocar menu; tocar secao-TODOS; tocar "secao-${3:-SISTEMA}"; TENTATIVAS=4 tocar "menu-$1" || { adb shell input keyevent BACK; return 1; }; sleep 2; foto "$2"; }
abrir_novo DIAGNOSTICO 22-analise || true
abrir_novo PERIFERICOS 23-perifericos && { tocar testar-entrada; foto 24-teste-de-entrada; } || true
abrir_novo DIAGNOSTICO 22-analise && { tocar aba-da-analise-TESTES; foto 19-testes; } || true
tocar menu; tocar secao-TODOS; tocar secao-MULTIMIDIA; tocar menu-JOGOS; sleep 3; foto 20-jogos
tocar areas; foto 21-areas; adb shell input keyevent BACK
abrir_novo WINDOWS 17-windows || true
abrir_novo LOJA 27-loja INTERNET || true
tocar menu; tocar menu-CONFIGURACOES; sleep 1; foto 25-configuracoes-em-pe
abrir_novo LINUX 18-linux || true
# Queda forçada: o desktop precisa voltar sozinho.
sleep 4; adb shell am force-stop $ID; sleep 2
adb shell am start -W -n $ID/.MainActivity; sleep 5; foto 15-recuperado
tocar sair; foto 16-depois-de-sair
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

if travou_o_xos; then exit 1; fi

# Os testes automáticos usam a versão de depuração.
adb shell pm clear $ID
girar 0
adb logcat -G 16M; adb logcat -c
RC=0
./gradlew :app:connectedDebugAndroidTest --stacktrace || RC=$?
adb logcat -d -s XOS_LEITURA:I AndroidRuntime:E > telas/leituras-do-emulador.txt || true
adb logcat -d -s XOS_SAIDA:I ActivityTaskManager:I ActivityManager:W TestRunner:I > telas/saida.txt || true
grep XOS_SAIDA telas/saida.txt || true
if travou_o_xos; then RC=1; fi

# O X-OS se atualiza sozinho: a versão instalada anuncia, baixa e troca por uma de código 1000.
atualizar_por_dentro() {
  local S=/tmp/anuncio; mkdir -p $S
  cp app/build/outputs/apk/debug/app-debug.apk /tmp/atual.apk
  cp app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk /tmp/testes.apk
  ./gradlew -q :app:assembleDebug -PxosCodigo=1000
  cp app/build/outputs/apk/debug/app-debug.apk $S/nova.apk
  printf '{"codigo":1000,"versao":"teste","apk":"nova.apk","sha256":"%s","tamanho":%s,"novidades":["Teste"]}' "$(sha256sum $S/nova.apk | cut -d' ' -f1)" "$(stat -c %s $S/nova.apk)" > $S/versao.json
  python3 -m http.server 8099 --bind 127.0.0.1 --directory $S >/tmp/servidor.log 2>&1 &
  local SERVIDOR=$!
  adb uninstall $ID >/dev/null 2>&1 || true
  adb install -r /tmp/atual.apk; adb install -r /tmp/testes.apk
  adb reverse tcp:8099 tcp:8099
  adb shell appops set $ID REQUEST_INSTALL_PACKAGES allow
  adb shell "run-as $ID sh -c 'mkdir -p files/home/Documentos && echo da-antiga > files/home/Documentos/prova.txt'"
  adb shell am instrument -w -e atualizacaoReal sim -e class io.github.reisalexsander814_crypto.cobalto.AtualizacaoRealTest $ID.test/androidx.test.runner.AndroidJUnitRunner 2>&1 | tail -15 || true
  kill $SERVIDOR || true
  { echo "== atualização pelo próprio X-OS"; adb shell dumpsys package $ID | grep -m1 versionCode; adb shell run-as $ID cat files/home/Documentos/prova.txt; } | tee -a telas/atualizacao.txt
  cat /tmp/servidor.log
  adb shell am start -W -n $ID/.MainActivity; sleep 5; foto 26-depois-de-atualizar
  adb shell dumpsys package $ID | grep -m1 versionCode | grep -q "versionCode=1000 " && adb shell run-as $ID cat files/home/Documentos/prova.txt | grep -qx da-antiga
}
if ! atualizar_por_dentro; then echo "O X-OS não conseguiu se atualizar"; RC=1; fi
exit $RC

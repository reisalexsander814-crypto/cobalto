#!/usr/bin/env bash
# Prova a conversa do X-OS com o Termux e com o X_os.1 instalados de verdade.
# Não prova que programas do Windows rodam: isso só dá para ver no celular.
set -euo pipefail
mkdir -p telas
adb install -r termux.apk
adb install -r motor-1.apk
adb shell am start -W -n com.termux/.app.TermuxActivity
for _ in $(seq 1 60); do
  adb shell run-as com.termux ls files/usr/bin/pkg >/dev/null 2>&1 && break
  sleep 2
done
adb shell run-as com.termux ls files/usr/bin/pkg
# O mesmo que a pessoa faz uma vez, colando a linha no Termux.
adb shell "run-as com.termux sh -c 'mkdir -p files/home/.termux; echo allow-external-apps=true >> files/home/.termux/termux.properties'"
adb shell input keyevent KEYCODE_HOME
adb logcat -c
RC=0
T=io.github.reisalexsander814_crypto.cobalto
A=-Pandroid.testInstrumentationRunnerArguments
./gradlew :app:connectedDebugAndroidTest "$A.class=$T.IntegracoesTest#umToquePreparaAEmulacaoInteira" $A.preparo=sim --stacktrace || RC=$?
adb exec-out screencap -p > telas/depois-do-preparo.png || true
adb logcat -d -s XOS_INTEGRACAO:I XosPreparo ContainerManager:E AndroidRuntime:E > telas/preparo.txt || true
cat telas/preparo.txt
adb install -r xos-pc.apk
adb logcat -c
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.reisalexsander814_crypto.cobalto.IntegracoesTest --stacktrace || RC=$?
adb logcat -d -s XOS_INTEGRACAO:I AndroidRuntime:E > telas/integracoes.txt || true
cat telas/integracoes.txt
exit $RC

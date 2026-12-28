#!/bin/bash
# Confere só instalação e abertura. O emulador do GitHub não tem GPU Mali: nenhum jogo é testado aqui.
mkdir -p telas
adb install -r "$1" 2>&1 | tee telas/instalacao.txt
grep -q Success telas/instalacao.txt || exit 1
adb shell appops set io.xos.pc MANAGE_EXTERNAL_STORAGE allow
adb shell pm grant io.xos.pc android.permission.POST_NOTIFICATIONS
adb logcat -c
adb shell am start -W -n io.xos.pc/com.winlator.cmod.MainActivity
sleep 10; adb exec-out screencap -p > telas/1-abrindo.png
for i in $(seq 1 30); do
  sleep 10
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb shell cat /sdcard/ui.xml | grep -q "Bem-vindo" && break
done
adb exec-out screencap -p > telas/2-pronto.png
adb logcat -d -b crash > telas/falhas.txt
adb shell pidof io.xos.pc || { echo "O aplicativo fechou"; exit 1; }
adb shell cat /sdcard/ui.xml | grep -q "Bem-vindo" || { echo "Não chegou à tela de boas-vindas"; exit 1; }

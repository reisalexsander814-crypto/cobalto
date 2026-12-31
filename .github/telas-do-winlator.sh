#!/bin/bash
# Percorre as telas do Winlator e guarda imagem e textos. Uso: telas-do-winlator.sh APK PASTA
set -uo pipefail
P=io.xos.pc; D=$2; mkdir -p "$D"
ui() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml; }
toca() { local xy; for _ in 1 2 3; do xy=$(ui | python3 -c '
import re,sys,html
for m in re.finditer(r"<node [^>]*>",sys.stdin.read()):
    n=m[0]; g=lambda a:html.unescape(re.search(a+"=\"([^\"]*)\"",n)[1])
    if sys.argv[1].lower() in (g("text").lower(),g("content-desc").lower()):
        a,b,c,d=map(int,re.findall(r"\d+",g("bounds"))); print((a+c)//2,(b+d)//2); break' "$1"); [ -n "$xy" ] && break; sleep 1; done; [ -n "$xy" ] || { echo "sem: $1"; return 1; }; adb shell input tap $xy; sleep 3; }
foto() { adb exec-out screencap -p > "$D/$1.png"; ui | grep -oE 'text="[^"]+"' | sort -u > "$D/$1.txt"; echo "== $1"; cat "$D/$1.txt"; }
adb root; sleep 3; adb wait-for-device; adb uninstall $P >/dev/null 2>&1
adb install -r "$1"
adb shell appops set $P MANAGE_EXTERNAL_STORAGE allow
for q in WRITE_EXTERNAL_STORAGE READ_EXTERNAL_STORAGE POST_NOTIFICATIONS; do adb shell pm grant $P android.permission.$q; done
if adb shell pm dump $P | grep -q PrepararActivity; then
  adb shell am start -W -n $P/com.winlator.cmod.xos.PrepararActivity
  for i in $(seq 1 100); do sleep 5; adb shell content call --uri content://$P.ponte --method estado | grep -q 'ativo=false' && break; done
fi
adb shell am start -W -n $P/com.winlator.cmod.MainActivity
for i in $(seq 1 60); do sleep 5; ui | grep -qiE 'Bem-vindo|Welcome|X-OS|container|ambiente' && break; done
sleep 4; foto 1-ao-abrir
toca Depois || toca Later || true
foto 2-principal
menu() { adb shell input swipe 2 900 900 900 250; sleep 2; }
menu; foto 3-menu-lateral
n=4
for t in "${@:3}"; do toca "$t" && { foto "$n-$(echo "$t" | tr ' &' '__')"; adb shell input keyevent BACK; sleep 1; }; n=$((n+1)); menu; done
exit 0

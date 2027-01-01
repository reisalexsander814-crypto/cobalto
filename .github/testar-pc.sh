#!/bin/bash
# Prova o preparo automático: base, Proton e ambiente, sem ninguém tocar em nada. O emulador do GitHub não tem
# processador ARM nem GPU Mali: se um programa não abrir aqui, isso não diz nada sobre o celular.
set -uo pipefail
mkdir -p telas
P=io.xos.pc
adb root; sleep 3; adb wait-for-device
adb install -r "$1" 2>&1 | tee telas/instalacao.txt
grep -q Success telas/instalacao.txt || exit 1
if adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER $P | grep -q "$P/"; then echo "O motor ainda tem ícone próprio"; exit 1; fi
for q in WRITE_EXTERNAL_STORAGE READ_EXTERNAL_STORAGE POST_NOTIFICATIONS; do adb shell pm grant $P android.permission.$q || true; done
estado() { adb shell content call --uri content://$P.ponte --method estado; }
estado | tee telas/estado-antes.txt
grep -q 'ambiente=0' telas/estado-antes.txt || exit 1
# Outro aplicativo não pode mandar no motor: o usuário shell não tem a assinatura.
if adb shell su 2000 content call --uri content://$P.ponte --method estado 2>&1 | tee telas/sem-permissao.txt | grep -q 'ambiente='; then echo "A ponte aceitou quem não devia"; exit 1; fi
adb logcat -c
adb shell am start -W -n $P/com.winlator.cmod.xos.PrepararActivity
for i in $(seq 1 150); do
  sleep 6; E=$(estado); echo "$E"
  echo "$E" | grep -q 'ativo=false' && break
done | uniq | tee telas/preparo.txt
sleep 2; estado | tee telas/estado-depois.txt
adb logcat -d -s XosPreparo ContainerManager AndroidRuntime:E | tee telas/registro.txt | tail -60
adb shell du -sh /data/data/$P | tee telas/espaco.txt
grep -qE 'ambiente=[1-9]' telas/estado-depois.txt || { echo "O preparo não terminou"; exit 1; }
adb shell content call --uri content://$P.ponte --method programas | tee telas/programas.txt
grep -q 'nomes=' telas/programas.txt || exit 1
# Só para registro: tenta abrir o Bloco de Notas que vem com o Proton.
A=$(grep -oE 'ambiente=[0-9]+' telas/estado-depois.txt | cut -d= -f2)
N=/data/data/$P/files/imagefs/home/xuser-$A/.wine/drive_c/windows/notepad.exe
adb shell ls -la $N | tee telas/bloco.txt
adb logcat -c
adb shell am start -W -n $P/com.winlator.cmod.XServerDisplayActivity --ei container_id $A --es shortcut_path $N --es shortcut_name Bloco
sleep 100; adb exec-out screencap -p > telas/bloco-de-notas.png
adb shell ps -A | grep -iE 'wine|box|xos' > telas/processos.txt; cat telas/processos.txt
adb logcat -d > telas/programa.txt; grep -iE 'wine|exec|denied|fatal' telas/programa.txt | tail -40
# Navegador, loja e programas simples na área de trabalho do Windows virtual.
C=/data/data/$P/files/imagefs/home/xuser-$A/.wine/drive_c
adb shell ls $C/X-OS $C/users/xuser/Desktop | tee telas/area-de-trabalho.txt
for t in Navegador "Loja de programas" Arquivos "Bloco de notas" WordPad Calculadora "Campo minado"; do grep -q "^$t.lnk" telas/area-de-trabalho.txt || { echo "Faltou o ícone: $t"; exit 1; }; done
grep -q calc.exe telas/area-de-trabalho.txt || { echo "Faltou a calculadora"; exit 1; }
adb shell "for f in PaleMoon/palemoon.exe windows/wfm.exe windows/notepad.exe windows/system32/write.exe windows/system32/winemine.exe; do ls $C/\$f >/dev/null || echo FALTA \$f; done" 2>&1 | tee telas/alvos.txt
! grep -q FALTA telas/alvos.txt || { echo "Um ícone aponta para um programa que não existe"; exit 1; }
# As telas do Winlator, que devem ser as do original.
sleep 3; adb shell appops set $P MANAGE_EXTERNAL_STORAGE allow
adb shell am start -W -n $P/com.winlator.cmod.MainActivity; sleep 8; adb exec-out screencap -p > telas/winlator-1.png
# O botão das três linhas, no canto da barra.
adb shell uiautomator dump /sdcard/u.xml >/dev/null
xy=$(adb shell cat /sdcard/u.xml | python3 -c 'import re,sys; m=re.search(r"class=\"android.widget.ImageButton\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", sys.stdin.read()); a,b,c,d=map(int,m.groups()); print((a+c)//2,(b+d)//2)')
adb shell input tap $xy; sleep 3; adb exec-out screencap -p > telas/winlator-menu.png
adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -oE 'text="[^"]+"' | sort -u | tee telas/winlator-menu.txt
for t in Shortcuts Containers "Community Configs" "Input Controls" Contents; do grep -qi "text=\"$t\"" telas/winlator-menu.txt || { echo "Faltou no menu do Winlator: $t"; exit 1; }; done
exit 0

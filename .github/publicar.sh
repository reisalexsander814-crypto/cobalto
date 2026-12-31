#!/usr/bin/env bash
# Publica em "atualizacoes" o APK que passou nos testes. É de lá que o X-OS instalado se atualiza.
set -euo pipefail
R="resultados-${GITHUB_REF_NAME//\//-}"
CODIGO=$(grep -oP 'toInt\(\) \?: \K\d+' app/build.gradle.kts)
VERSAO=$(grep -oP 'versionName = "\K[^"]+' app/build.gradle.kts)
T=$(mktemp -d)
git fetch -q --depth 1 origin "$R"
git show FETCH_HEAD:ORIGEM.txt | tee "$T/origem.txt"
grep -q "$GITHUB_SHA (testes: success)" "$T/origem.txt" || { echo "O APK guardado não é deste envio, ou não passou nos testes"; exit 1; }
git show FETCH_HEAD:cobalto.apk > "$T/novo.apk"
F=$(ls -d "$ANDROID_HOME"/build-tools/* | tail -1)
"$F/aapt2" dump badging "$T/novo.apk" | sed -n 1p | tee "$T/dados.txt"
grep -q "versionCode='$CODIGO' versionName='$VERSAO'" "$T/dados.txt" || { echo "O APK não é a versão $VERSAO"; exit 1; }
git clone -q --depth 1 -b atualizacoes "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "$T/publico"
ANTIGO=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["codigo"])' "$T/publico/versao.json")
if [ "$CODIGO" -le "$ANTIGO" ]; then echo "A versão $ANTIGO já está publicada. Para publicar, aumente o versionCode."; exit 0; fi
# Outra assinatura faria todos os celulares recusarem a atualização.
chave() { "$F/apksigner" verify --print-certs "$1" | grep -m1 "certificate SHA-256"; }
[ "$(chave "$T/novo.apk")" = "$(chave "$T/publico/cobalto.apk")" ] || { echo "A assinatura mudou em relação à versão publicada"; exit 1; }
cd "$T/publico"
# Um nome por versão: o servidor guarda cópias por alguns minutos e poderia entregar o arquivo antigo. A anterior fica para quem já a anunciou.
for a in X-OS-*.apk; do [ -e "$a" ] && [ "$a" != "X-OS-$ANTIGO.apk" ] && git rm -q "$a" || true; done
cp "$T/novo.apk" cobalto.apk; cp "$T/novo.apk" "X-OS-$CODIGO.apk"
python3 - "$CODIGO" "$VERSAO" "$OLDPWD" <<'P'
import hashlib, json, os, re, sys
codigo, versao, projeto = sys.argv[1:]
nome = f"X-OS-{codigo}.apk"
fonte = open(os.path.join(projeto, "app/src/main/java/io/github/reisalexsander814_crypto/cobalto/TelaDeAtualizacao.kt"), encoding="utf-8").read()
notas = re.findall(r'^\s+"(.+)",$', re.search(r"val NOVIDADES = listOf\((.*?)\n\)", fonte, re.S)[1], re.M)
assert notas, "sem novidades"
dados = open(nome, "rb").read()
json.dump({"codigo": int(codigo), "versao": versao, "apk": nome, "sha256": hashlib.sha256(dados).hexdigest(), "tamanho": len(dados), "novidades": notas},
          open("versao.json", "w", encoding="utf-8"), ensure_ascii=False, indent=1)
P
cat versao.json
git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git add -A && git commit -qm "X-OS $VERSAO" && git push -q origin atualizacoes
echo "Publicada a versão $VERSAO, código $CODIGO"

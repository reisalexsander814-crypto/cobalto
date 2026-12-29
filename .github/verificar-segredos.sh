#!/usr/bin/env bash
# Falha se houver chave de API, chave privada ou arquivo de assinatura no que está versionado.
set -euo pipefail
PADRAO='sk-[A-Za-z0-9_-]{20,}|AIza[0-9A-Za-z_-]{35}|gh[pousr]_[0-9A-Za-z]{36}|github_pat_[0-9A-Za-z_]{40,}|xox[abp]-[0-9A-Za-z-]{10,}|AKIA[0-9A-Z]{16}|-----BEGIN [A-Z ]*PRIVATE KEY-----'
ruim=0
# Mostra só o arquivo e a linha, nunca o conteúdo: este registro é público.
if git grep -nIP "$PADRAO" -- . ':!.github/verificar-segredos.sh' | cut -d: -f1,2; then ruim=1; fi
arquivos=$(git ls-files | grep -iE '\.(jks|p12|pem|keystore)$|(^|/)\.env$|(^|/)google-services\.json$' | grep -vx 'app/testes.keystore' || true)
if [ -n "$arquivos" ]; then echo "$arquivos"; ruim=1; fi
[ "$ruim" = 0 ] && echo "Nenhum segredo encontrado." || { echo "Há segredos no repositório."; exit 1; }

"""Faz o remendo entre duas versões do motor. Uso: python3 -I remendo.py ANTIGO.apk NOVO.apk SAIDA.gz

Quase tudo no APK são arquivos grandes que não mudam. O remendo diz de onde copiar cada trecho do APK antigo,
que já está no celular, e leva só o que é novo. Quem monta confere o SHA-256 do resultado.
Formato, comprimido em gzip: uma linha com o número de trechos; uma linha por trecho, "C início tamanho" para
copiar ou "L tamanho" para ler do remendo; depois, os bytes novos em sequência.
"""
import gzip, struct, sys, zipfile


def dados(caminho):
    with open(caminho, "rb") as f, zipfile.ZipFile(caminho) as z:
        for i in z.infolist():
            f.seek(i.header_offset + 26)
            nome, extra = struct.unpack("<HH", f.read(4))
            yield i, i.header_offset + 30 + nome + extra


antigo, novo, saida = sys.argv[1:]
onde = {(i.CRC, i.compress_size, i.file_size, i.compress_type): p for i, p in dados(antigo) if i.compress_size > 4096}
trechos, pos = [], 0
for i, p in sorted(dados(novo), key=lambda x: x[1]):
    de = onde.get((i.CRC, i.compress_size, i.file_size, i.compress_type))
    if de is None:
        continue
    trechos += [("L", pos, p - pos), ("C", de, i.compress_size)]
    pos = p + i.compress_size
with open(novo, "rb") as n, open(antigo, "rb") as a, gzip.open(saida, "wb", 9) as s:
    n.seek(0, 2)
    trechos.append(("L", pos, n.tell() - pos))
    trechos = [t for t in trechos if t[2]]
    s.write((f"{len(trechos)}\n" + "".join(f"C {p} {t}\n" if q == "C" else f"L {t}\n" for q, p, t in trechos)).encode())
    for q, p, t in trechos:
        if q == "L":
            n.seek(p)
            s.write(n.read(t))
print("novo:", sum(t for q, _, t in trechos if q == "L"), "copiado:", sum(t for q, _, t in trechos if q == "C"))

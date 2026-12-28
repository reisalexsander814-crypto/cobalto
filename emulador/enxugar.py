"""Tira as fontes grandes em chinês e japonês do ambiente Windows inicial.

Uso: python3 -I enxugar.py ENTRADA.tar SAIDA.tar
Motivo: ocupam cerca de 70 MB e algumas são proprietárias (Microsoft YaHei, SimHei, PMingLiU).
Todo o resto passa sem mudança.
"""
import sys, tarfile

LIMITE = 2_000_000  # Nenhuma fonte ocidental do pacote chega a 2 MB.
tirados = total = 0
with tarfile.open(sys.argv[1], "r:", errors="surrogateescape") as a, \
     tarfile.open(sys.argv[2], "w:", format=tarfile.GNU_FORMAT, errors="surrogateescape") as b:
    for m in a:
        if m.isfile() and "/windows/Fonts/" in m.name and m.size > LIMITE:
            tirados += 1
            total += m.size
            continue
        b.addfile(m, a.extractfile(m) if m.isfile() else None)
print(f"{tirados} fontes tiradas, {total / 1e6:.0f} MB")
if not 5 <= tirados <= 12:
    sys.exit("Quantidade inesperada de fontes: o pacote de origem mudou")

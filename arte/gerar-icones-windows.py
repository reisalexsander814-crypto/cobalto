"""Ícones da Loja e da Calculadora do Windows virtual. Uso: python3 arte/gerar-icones-windows.py"""
import pathlib
from PIL import Image, ImageDraw
D = pathlib.Path(__file__).resolve().parent.parent / "emulador/programas"
T = [(s, s) for s in (16, 32, 48, 64, 128)]

def base(cor):
    i = Image.new("RGBA", (512, 512)); d = ImageDraw.Draw(i)
    d.rounded_rectangle((24, 24, 488, 488), 96, fill=cor)
    return i, d

i, d = base("#1c2634")
d.arc((176, 88, 336, 248), 180, 360, fill="#c5d0dc", width=26)
d.rounded_rectangle((116, 176, 396, 420), 34, fill="#16c8e8")
d.polygon([(222, 234), (222, 362), (326, 298)], fill="#ffffff")
i.resize((128, 128), Image.LANCZOS).save(D / "loja.ico", sizes=T)

i, d = base("#dfe7ee")
d.rounded_rectangle((92, 84, 420, 184), 20, fill="#22384c")
for y in range(3):
    for x in range(3):
        d.rounded_rectangle((92 + x * 118, 214 + y * 78, 184 + x * 118, 272 + y * 78), 14, fill="#0a9bb8" if x == 2 else "#5c7086")
i.resize((128, 128), Image.LANCZOS).save(D / "calc.ico", sizes=T)

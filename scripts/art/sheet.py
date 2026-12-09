"""Labelled contact sheet: sheet.py OUT KEYS_FILE DEST [--orig] [--cell=N] [--cols=N]"""
import sys, os
from PIL import Image, ImageDraw, ImageFont
args = [a for a in sys.argv[1:] if not a.startswith("--")]
out, keys_file, dest = args[0], args[1], args[2]
orig = "--orig" in sys.argv
def opt(name, d):
    for a in sys.argv:
        if a.startswith(name + "="):
            return int(a.split("=")[1])
    return d
cell, cols = opt("--cell", 200), opt("--cols", 6)
keys = [k.strip() for k in open(keys_file) if k.strip()]
have = [k for k in keys if os.path.exists(os.path.join(out, "_orig" if orig else "", k + ".webp"))]
try:
    font = ImageFont.truetype("DejaVuSans.ttf", 13)
except Exception:
    font = ImageFont.load_default()
lab = 18
rows = max(1, (len(have) + cols - 1) // cols)
im = Image.new("RGB", (cols * cell, rows * (cell + lab)), (16, 18, 28))
d = ImageDraw.Draw(im)
for i, k in enumerate(have):
    x, y = (i % cols) * cell, (i // cols) * (cell + lab)
    p = os.path.join(out, "_orig" if orig else "", k + ".webp")
    im.paste(Image.open(p).convert("RGB").resize((cell - 6, cell - 6), Image.LANCZOS), (x + 3, y + 3))
    d.text((x + 4, y + cell - 2), k.split("/", 1)[1] if "/" in k else k, fill=(225, 230, 240), font=font)
im.save(dest)
print(dest, len(have), "of", len(keys), "missing:", [k for k in keys if k not in have])

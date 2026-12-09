"""A review sheet of the test pictures with plain labels, plus one club emblem in four club colour pairs."""
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

out, dest = sys.argv[1], sys.argv[2]
items = [("char/lol/mage-1", "LoL-style mage"), ("char/hok/mage-1", "HoK-style mage"), ("char/dota2/strength-core-4", "Dota-style strength hero"),
         ("char/mlbb/marksman-2", "MLBB-style marksman *"), ("face/korea/m-1", "Player: Korea"), ("face/europe/f-1", "Player: Europe"),
         ("item/fantasy/physical-cleaver", "Item: ...Cleaver"), ("rune/keystone/onslaught", "Rune: Onslaught"),
         ("weapon/valorant/rifle-harrow", "Valorant gun: Harrow *"), ("logo/wolves", "Club emblem: ...Wolves")]
cell, lab, cols = 220, 26, 5
try:
    font = ImageFont.truetype("DejaVuSans.ttf", 15)
except Exception:
    font = ImageFont.load_default()
pairs = [((200, 30, 40), (245, 245, 245)), ((20, 40, 110), (240, 190, 40)), ((20, 140, 70), (230, 230, 230)), ((120, 60, 200), (80, 220, 230)), ((240, 120, 20), (30, 30, 30))]
rows = (len(items) + cols - 1) // cols + 1
im = Image.new("RGB", (cols * cell, rows * (cell + lab) + 34), (16, 18, 28))
d = ImageDraw.Draw(im)
for i, (k, name) in enumerate(items):
    x, y = (i % cols) * cell, (i // cols) * (cell + lab)
    im.paste(Image.open(f"{out}/{k}.webp").convert("RGB").resize((cell - 8, cell - 8), Image.LANCZOS), (x + 4, y + 4))
    d.text((x + 6, y + cell - 2), name, fill=(225, 230, 240), font=font)
y0 = (rows - 1) * (cell + lab)
d.text((6, y0 + 2), "The same emblem as five clubs would show it (each club's own two colours):", fill=(225, 230, 240), font=font)
g = np.asarray(Image.open(f"{out}/logo/wolves.webp").convert("L").resize((cell - 8, cell - 8), Image.LANCZOS), dtype=np.float32) / 255
lum = lambda c: (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255
for i, (c1, c2) in enumerate(pairs):
    dark = np.array(c1, dtype=np.float32) * 0.22 + 8
    light = np.array(c2) if lum(c2) - lum(dark) > 0.35 else (np.array(c1) if lum(c1) - lum(dark) > 0.35 else np.array(c1) * 0.4 + 153)
    pic = dark[None, None, :] * (1 - g[:, :, None]) + np.asarray(light, dtype=np.float32)[None, None, :] * g[:, :, None]
    im.paste(Image.fromarray(np.clip(pic, 0, 255).astype(np.uint8)), (i * cell + 4, y0 + 26))
im.save(dest)
print(dest, im.size)

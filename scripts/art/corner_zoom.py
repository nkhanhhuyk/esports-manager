"""Zoomed bottom corners (left and right) of drawn originals: corner_zoom.py OUT KEYS DEST_PREFIX"""
import sys, os
from PIL import Image, ImageDraw
out, keys_file, dest = sys.argv[1], sys.argv[2], sys.argv[3]
keys = [k.strip() for k in open(keys_file) if k.strip()]
CW, CH, lab, cols, per = 232, 84, 12, 2, 28
for s in range(0, len(keys), per):
    chunk = keys[s:s + per]
    rows = (len(chunk) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * (2 * CW + 12), rows * (CH + lab)), (60, 10, 60))
    d = ImageDraw.Draw(sheet)
    for i, k in enumerate(chunk):
        im = Image.open(os.path.join(out, "_orig", k + ".webp")).convert("RGB")
        w, h = im.size
        y0 = int(h * 0.855)
        bl = im.crop((0, y0, int(w * 0.38), h)).resize((CW, CH), Image.LANCZOS)
        br = im.crop((int(w * 0.62), y0, w, h)).resize((CW, CH), Image.LANCZOS)
        x, y = (i % cols) * (2 * CW + 12), (i // cols) * (CH + lab)
        sheet.paste(bl, (x, y + lab)); sheet.paste(br, (x + CW + 2, y + lab))
        d.text((x + 2, y), k.split("/", 1)[1], fill=(240, 240, 240))
    p = f"{dest}-{s // per + 1}.png"
    sheet.save(p); print(p, len(chunk), sheet.size)

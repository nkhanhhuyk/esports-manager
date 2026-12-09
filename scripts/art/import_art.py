#!/usr/bin/env python3
"""Copy drawn pictures into the app (assets/art/<key>.webp) and write assets/art/index.txt; or make a contact sheet.

Usage: import_art.py OUT_DIR ASSETS_DIR [--no-index] [--skip LIST]
         copy every OUT_DIR/<key>.webp (not _orig) and rewrite the index (--no-index: copy only; the app ignores
         pictures the index does not list; --skip: leave out the keys listed in LIST, e.g. ones waiting to be redrawn)
       import_art.py --sheet OUT_DIR SHEET.png [prefix ...]   a labelled grid of the pictures (for review)
"""
import os
import shutil
import sys

from PIL import Image, ImageDraw


def pictures(out):
    found = []
    for root, dirs, files in os.walk(out):
        dirs[:] = [d for d in dirs if not d.startswith("_")]
        for f in files:
            if f.endswith(".webp"):
                found.append(os.path.relpath(os.path.join(root, f), out).replace(os.sep, "/"))
    return sorted(found)


def copy(out, assets, index=True, skip=()):
    art = os.path.join(assets, "art")
    pics = [p for p in pictures(out) if p.removesuffix(".webp") not in skip]
    for p in pics:
        dst = os.path.join(art, p)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(os.path.join(out, p), dst)
    have = pictures(art)
    if index:
        with open(os.path.join(art, "index.txt"), "w") as f:
            f.write("\n".join(have) + "\n")
    size = sum(os.path.getsize(os.path.join(art, p)) for p in have)
    print(f"copied {len(pics)}; the app has {len(have)} pictures, {size // 1024} KB")


def sheet(out, dest, prefixes):
    pics = [p for p in pictures(out) if not prefixes or any(p.startswith(x) for x in prefixes)]
    cell, label, cols = 192, 16, 6
    rows = (len(pics) + cols - 1) // cols
    im = Image.new("RGB", (cols * cell, max(1, rows) * (cell + label)), (16, 18, 28))
    d = ImageDraw.Draw(im)
    for i, p in enumerate(pics):
        x, y = (i % cols) * cell, (i // cols) * (cell + label)
        pic = Image.open(os.path.join(out, p)).convert("RGB").resize((cell - 4, cell - 4), Image.LANCZOS)
        im.paste(pic, (x + 2, y + 2))
        d.text((x + 4, y + cell), p.removesuffix(".webp")[-30:], fill=(220, 225, 235))
    im.save(dest)
    print(f"{len(pics)} pictures -> {dest}")


if __name__ == "__main__":
    a = sys.argv[1:]
    if a and a[0] == "--sheet":
        sheet(a[1], a[2], a[3:])
    else:
        skip = set()
        if "--skip" in a:
            skip = {line.strip() for line in open(a[a.index("--skip") + 1]) if line.strip()}
        copy(a[0], a[1], index="--no-index" not in a, skip=skip)

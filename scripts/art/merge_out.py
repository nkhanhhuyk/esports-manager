"""Copy the pictures of a separate run (its OUT/<key>.webp, OUT/_orig/<key>.webp and index entries) into the main
OUT folder: merge_out.py FROM TO [KEY ...]  (no keys: every picture in FROM's index). Run while no batch writes to TO."""
import json, os, shutil, sys
src, dst = sys.argv[1], sys.argv[2]
si = json.load(open(os.path.join(src, "index.json")))
keys = sys.argv[3:] or sorted(si)
di_path = os.path.join(dst, "index.json")
di = json.load(open(di_path))
n = 0
for k in keys:
    for sub in ("", "_orig"):
        a, b = os.path.join(src, sub, k + ".webp"), os.path.join(dst, sub, k + ".webp")
        if not os.path.exists(a):
            sys.exit(f"missing {a}")
        os.makedirs(os.path.dirname(b), exist_ok=True)
        shutil.copyfile(a, b)
    di[k] = si[k]
    n += 1
tmp = di_path + ".tmp"
json.dump(di, open(tmp, "w"), indent=1, sort_keys=True)
os.replace(tmp, di_path)
print(f"merged {n} pictures into {dst}")

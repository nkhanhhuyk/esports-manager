#!/usr/bin/env python3
"""Draw pictures on the AI Horde (aihorde.net) from a job list and keep small WebP copies.

Usage: horde.py JOBS.json OUT_DIR [--parallel N] [--limit N] [--resume LOG] [--dry]
       horde.py JOBS.json OUT_DIR --reprocess [KEY_PREFIX]   rebuild the small copies from OUT_DIR/_orig
       horde.py JOBS.json OUT_DIR --forget LIST LOG          draw the keys in LIST afresh on the next run

JOBS.json: [{"key": "char/painted/mage-1", "prompt": "...", "negative": "...", "model": "DreamShaper XL",
             "w": 1024, "h": 1024, "steps": 6, "cfg": 2, "sampler": "k_dpmpp_sde", "karras": true,
             "clip_skip": 1, "size": 256}, ...]
Each picture is written to OUT_DIR/<key>.webp (skipped when it exists); OUT_DIR/index.json records the model, seed
and worker of every picture. The key is sent as the "apikey" header: the anonymous key unless the environment's
network secret for aihorde.net replaces it.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request
from io import BytesIO

from PIL import Image

API = "https://aihorde.net/api/v2"
HEADERS = {"apikey": "0000000000", "Client-Agent": "art-batch:1.0:anonymous", "Content-Type": "application/json", "User-Agent": "art-batch/1.0"}


def call(method, path, body=None, timeout=60):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(API + path, data=data, method=method, headers=HEADERS)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read() or b"{}")
        except Exception:
            return e.code, {}


def fetch(url, timeout=120):
    req = urllib.request.Request(url, headers={"User-Agent": "art-batch/1.0"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.read()


def submit(job, dry=False):
    params = {"sampler_name": job.get("sampler", "k_dpmpp_sde"), "cfg_scale": job.get("cfg", 2), "width": job.get("w", 1024),
              "height": job.get("h", 1024), "steps": job.get("steps", 6), "karras": job.get("karras", True), "n": 1}
    if job.get("clip_skip"):
        params["clip_skip"] = job["clip_skip"]
    if job.get("seed"):
        params["seed"] = str(job["seed"])
    prompt = job["prompt"] + (" ### " + job["negative"] if job.get("negative") else "")
    body = {"prompt": prompt, "params": params, "nsfw": False, "censor_nsfw": job.get("censor", True), "trusted_workers": False,
            "slow_workers": True, "models": job.get("models") or [job.get("model", "Dreamshaper")], "r2": True, "shared": False,
            "replacement_filter": True}
    if dry:
        body["dry_run"] = True
    return call("POST", "/generate/async", body)


def emblem(im):
    """A club emblem in grey for the app's two-colour filter (black -> the club's dark shade, white -> its light colour):
    the background (the flat area touching the edges) becomes black and the mascot runs from 25% grey to white, so its
    dark parts still stand out from the background. A mascot drawn dark on a light background is turned round first."""
    import numpy as np
    from PIL import ImageDraw, ImageFilter, ImageOps
    g = ImageOps.autocontrast(im.convert("L"), cutoff=1)
    w, h = g.size
    edge = [(x, 0) for x in range(w)] + [(x, h - 1) for x in range(w)] + [(0, y) for y in range(h)] + [(w - 1, y) for y in range(h)]
    px = g.load()
    bg = sorted(px[p] for p in edge)[len(edge) // 2]
    if bg > 140:
        g = ImageOps.invert(g); px = g.load(); bg = 255 - bg
    mark = g.convert("RGB")
    tol, flag = 26, (255, 0, 255)
    for p in edge[::3]:
        if abs(px[p] - bg) <= tol and mark.getpixel(p) != flag:
            ImageDraw.floodfill(mark, p, flag, thresh=tol * 3)
    a = np.asarray(mark)
    back = ((a[:, :, 0] == 255) & (a[:, :, 1] == 0) & (a[:, :, 2] == 255)).astype(np.uint8) * 255
    soft = np.asarray(Image.fromarray(back).filter(ImageFilter.GaussianBlur(1.2)), dtype=np.float32) / 255
    fg = 64 + np.asarray(g, dtype=np.float32) * (191 / 255)
    return Image.fromarray(np.clip(fg * (1 - soft), 0, 255).astype(np.uint8))


def _blur_row(row, rad):
    """A 1-D Gaussian blur of one row of pixels (w × 3), its ends extended."""
    import numpy as np
    if rad < 0.5:
        return row
    k = np.arange(-int(rad * 3), int(rad * 3) + 1, dtype=np.float32)
    k = np.exp(-0.5 * (k / rad) ** 2)
    k /= k.sum()
    p = np.pad(row, ((len(k) // 2, len(k) // 2), (0, 0)), mode="edge")
    return np.stack([np.convolve(p[:, c], k, mode="valid") for c in range(row.shape[1])], axis=1)


def square(im):
    """A wide picture (a gun) made square: the backdrop's top and bottom edges continue outwards, blurred more and
    darkened a little the further they go, so the padding reads as more of the same backdrop. (Repeating the edge
    pixels unblurred, as first done, drew vertical streaks wherever the edge had detail.)"""
    import numpy as np
    w, h = im.size
    if w == h:
        return im
    n = max(w, h)
    top = (n - h) // 2
    bottom = n - h - top
    a = np.asarray(im.convert("RGB"), dtype=np.float32)
    radii = [2, 6, 14, 30, 60, 110]

    def pad(edge, length):
        rows = [_blur_row(edge.mean(axis=0), r * w / 768) for r in radii]
        out = np.empty((length, w, 3), dtype=np.float32)
        for d in range(length):
            t = (d + 1) / length                      # from the seam (0) to the outer edge (1)
            x = min(t * 1.6, 1.0) * (len(radii) - 1)  # the widest blur from about 60 % of the way
            i = min(int(x), len(radii) - 2)
            f = x - i
            out[d] = (rows[i] * (1 - f) + rows[i + 1] * f) * (1 - 0.14 * t * t)
        return out

    k = max(2, h // 48)
    sq = np.concatenate([pad(a[:k][::-1], top)[::-1], a, pad(a[h - k:], bottom)], axis=0)
    return Image.fromarray(np.clip(sq, 0, 255).astype(np.uint8))


def finish(im, size, gray=False, pad=False):
    """The small picture the app ships, from a drawn original."""
    if gray:
        im = emblem(im)
    if pad:
        im = square(im)
    return im.resize((size, size), Image.LANCZOS)


def save(img_bytes, path, size, gray=False, pad=False):
    im = Image.open(BytesIO(img_bytes)).convert("RGB")
    orig = os.path.join(os.path.dirname(path).replace(OUT, os.path.join(OUT, "_orig"), 1), os.path.basename(path))
    os.makedirs(os.path.dirname(orig), exist_ok=True)
    im.save(orig, "WEBP", quality=92, method=4)
    write_small(finish(im, size, gray, pad), path)


def write_small(im, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = path + ".tmp"
    im.save(tmp, "WEBP", quality=82, method=6)
    os.replace(tmp, path)


OUT = ""


def main():
    global OUT
    args = sys.argv[1:]
    jobs_path, out = args[0], args[1]
    OUT = out
    parallel = int(args[args.index("--parallel") + 1]) if "--parallel" in args else 3
    limit = int(args[args.index("--limit") + 1]) if "--limit" in args else 10 ** 9
    jobs = json.load(open(jobs_path))
    if "--reprocess" in args:
        # Rebuild OUT/<key>.webp from OUT/_orig/<key>.webp for the listed jobs (optionally only keys with a prefix).
        prefix = args[args.index("--reprocess") + 1] if len(args) > args.index("--reprocess") + 1 else ""
        n = 0
        for j in jobs:
            o = os.path.join(out, "_orig", j["key"] + ".webp")
            if j["key"].startswith(prefix) and os.path.exists(o):
                write_small(finish(Image.open(o).convert("RGB"), j.get("size", 256), j.get("gray", False), j.get("pad", False)),
                            os.path.join(out, j["key"] + ".webp"))
                n += 1
        print(f"reprocessed {n}")
        return
    if "--forget" in args:
        # --forget LIST LOG: draw the listed keys afresh. Their pictures (and _orig) and index entries are removed, a
        # request still queued for them is cancelled, and "forget KEY" lines in LOG stop a later --resume of LOG from
        # collecting their earlier requests. Run it while no batch is writing to OUT.
        i = args.index("--forget")
        keys = [line.strip() for line in open(args[i + 1]) if line.strip()]
        log = args[i + 2]
        last = {}
        for line in open(log):
            p = line.split()
            if len(p) >= 3 and p[0] == "submitted" and p[2].startswith("id="):
                last[p[1]] = p[2][3:]
            elif len(p) == 2 and p[0] == "forget":
                last.pop(p[1], None)
        idx_path = os.path.join(out, "index.json")
        index = json.load(open(idx_path)) if os.path.exists(idx_path) else {}
        removed = cancelled = 0
        with open(log, "a") as f:
            for k in keys:
                for sub in ("", "_orig"):
                    p = os.path.join(out, sub, k + ".webp")
                    if os.path.exists(p):
                        os.remove(p); removed += 1
                index.pop(k, None)
                if k in last:
                    call("DELETE", f"/generate/status/{last[k]}", timeout=20); cancelled += 1
                f.write(f"forget {k}\n")
        with open(idx_path + ".tmp", "w") as f: json.dump(index, f, indent=1, sort_keys=True)
        os.replace(idx_path + ".tmp", idx_path)
        print(f"forgot {len(keys)} keys: {removed} files removed, {cancelled} earlier requests cancelled")
        return
    if "--dry" in args:
        for j in jobs[:limit]:
            code, r = submit(j, dry=True)
            print(j["key"], j.get("model"), code, json.dumps(r)[:160], flush=True)
        return
    idx_path = os.path.join(out, "index.json")
    index = json.load(open(idx_path)) if os.path.exists(idx_path) else {}
    todo = [j for j in jobs if not os.path.exists(os.path.join(out, j["key"] + ".webp"))][:limit]
    print(f"{len(todo)} to draw ({len(jobs)} in the list)", flush=True)
    # --resume LOG: requests an earlier run submitted (and that may still be queued) are collected, not sent again.
    resumed = {}
    if "--resume" in args:
        for line in open(args[args.index("--resume") + 1]):
            parts = line.split()
            if len(parts) >= 3 and parts[0] == "submitted" and parts[2].startswith("id="):
                resumed[parts[1]] = parts[2][3:]
            elif len(parts) == 2 and parts[0] == "forget":
                resumed.pop(parts[1], None)
    live = {}  # request id -> (job, submitted at)

    def stop(*_):
        # Stopped (time limit or by hand): cancel what is still queued, so no worker draws pictures nobody collects.
        for rid in list(live):
            call("DELETE", f"/generate/status/{rid}", timeout=20)
        print(f"stopped; cancelled {len(live)} waiting requests", flush=True)
        sys.exit(3)
    import signal
    signal.signal(signal.SIGTERM, stop)
    signal.signal(signal.SIGINT, stop)
    tries = {}
    done = failed = 0
    last_note = time.time()
    for job in list(todo):
        rid = resumed.get(job["key"])
        if rid:
            code, c = call("GET", f"/generate/check/{rid}")
            if code == 200 and not c.get("faulted"):
                live[rid] = (job, time.time()); todo.remove(job)
                print(f"resumed {job['key']} id={rid} (queue {c.get('queue_position')}, done {c.get('done')})", flush=True)
    while todo or live:
        while todo and len(live) < parallel:
            job = todo.pop(0)
            code, r = submit(job)
            if code == 202 and r.get("id"):
                live[r["id"]] = (job, time.time())
                print(f"submitted {job['key']} id={r['id']} kudos={r.get('kudos')}", flush=True)
            elif code == 429 or "TooMany" in json.dumps(r):
                todo.insert(0, job)
                print(f"busy ({code}): {r.get('message', '')[:120]}; waiting", flush=True)
                time.sleep(20)
                break
            else:
                failed += 1
                print(f"REFUSED {job['key']} ({code}): {json.dumps(r)[:300]}", flush=True)
        time.sleep(6)
        if time.time() - last_note > 180 and live:
            last_note = time.time()
            rid0 = next(iter(live))
            code, c0 = call("GET", f"/generate/check/{rid0}")
            print(f"... {len(live)} waiting; first: queue {c0.get('queue_position')}, wait {c0.get('wait_time')} s, processing {c0.get('processing')}", flush=True)
        for rid in list(live):
            job, t0 = live[rid]
            code, c = call("GET", f"/generate/check/{rid}")
            if code != 200:
                if code == 404:
                    print(f"LOST {job['key']}", flush=True); live.pop(rid); todo.append(job)
                continue
            if c.get("faulted") or c.get("is_possible") is False:
                print(f"FAULTED {job['key']}: {json.dumps(c)[:200]}", flush=True)
                call("DELETE", f"/generate/status/{rid}")
                live.pop(rid)
                tries[job["key"]] = tries.get(job["key"], 0) + 1
                if tries[job["key"]] < 3: todo.append(job)
                else: failed += 1
                continue
            if not c.get("done"):
                # Anonymous requests wait at the back of the queue (15-30 min is normal): give up only after 90 min
                # with nothing being drawn, then send it once more.
                if time.time() - t0 > 5400 and not c.get("processing"):
                    print(f"GAVE UP {job['key']} after 90 min: {json.dumps(c)[:160]}", flush=True)
                    call("DELETE", f"/generate/status/{rid}"); live.pop(rid)
                    tries[job["key"]] = tries.get(job["key"], 0) + 1
                    if tries[job["key"]] < 2: todo.append(job)
                    else: failed += 1
                continue
            code, s = call("GET", f"/generate/status/{rid}")
            live.pop(rid)
            gens = s.get("generations") or []
            if code != 200 or not gens:
                print(f"NO IMAGE {job['key']} ({code})", flush=True); todo.append(job); continue
            g = gens[0]
            if g.get("censored"):
                tries[job["key"]] = tries.get(job["key"], 0) + 1
                print(f"censored {job['key']} (try {tries[job['key']]})", flush=True)
                if tries[job["key"]] < 3: todo.append(job)
                else: failed += 1
                continue
            try:
                img = g["img"]
                data = fetch(img) if img.startswith("http") else __import__("base64").b64decode(img)
                save(data, os.path.join(out, job["key"] + ".webp"), job.get("size", 256), job.get("gray", False), job.get("pad", False))
            except Exception as e:
                print(f"SAVE FAILED {job['key']}: {e}", flush=True); todo.append(job); continue
            index[job["key"]] = {"model": g.get("model"), "seed": g.get("seed"), "worker": g.get("worker_name"),
                                 "secs": round(time.time() - t0)}
            with open(idx_path + ".tmp", "w") as f: json.dump(index, f, indent=1, sort_keys=True)
            os.replace(idx_path + ".tmp", idx_path)
            done += 1
            print(f"done {job['key']} in {round(time.time() - t0)} s ({done} done, {len(todo)} left, {len(live)} running)", flush=True)
    print(f"finished: {done} drawn, {failed} failed", flush=True)


if __name__ == "__main__":
    main()

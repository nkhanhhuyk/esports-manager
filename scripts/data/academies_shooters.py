#!/usr/bin/env python3
"""
Real academy (second) teams of the Counter-Strike 2 and VALORANT clubs in the game (development time only):

    python3 scripts/data/academies_shooters.py <cache dir> <counter-strike_regional_standings checkout>
        ->  src/data/real/academies.json (the "cs2" and "valorant" entries)

CS2: Valve's official Regional Standings, latest global file: teams whose name is a club in the game followed by
  an academy name (Academy, Junior, NXT, Ares, Talent, Youngsters, Up Next, Young Blud...), with the five
  players the standings list. A club with several academy entries gets one academy: the players are merged
  (the higher-ranked entry first). Women's teams are not academies and are left out.
VALORANT: vlr.gg team search for each club in the game; active teams named like the club with an academy name
  (Academy, Rising, Prodigy, Blue...; not the Game Changers teams), current roster from the vlr.gg team page and
  positions estimated from each player's agents over the last 90 days (as scripts/data/rosters_shooters.mjs).
Requests are spaced and cached.
"""
import glob
import hashlib
import html
import json
import os
import re
import subprocess
import sys
import time
import unicodedata
from datetime import datetime, timezone

CACHE = sys.argv[1] if len(sys.argv) > 1 else ".cache/shooter-academies"
VRS = sys.argv[2] if len(sys.argv) > 2 else "counter-strike_regional_standings"
os.makedirs(CACHE, exist_ok=True)
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
ROSTERS = os.path.join(ROOT, "src/data/real/rosters.json")
CHARS = os.path.join(ROOT, "src/data/real/characters.json")
OUT = os.path.join(ROOT, "src/data/real/academies.json")
UA = "EsportsManagerOfflineSnapshot/1.0 (personal non-commercial game; offline data snapshot)"
_last = [0.0]


def get(url):
    f = os.path.join(CACHE, hashlib.sha1(url.encode()).hexdigest()[:16])
    if os.path.exists(f):
        return open(f, encoding="utf-8").read()
    wait = _last[0] + 0.9 - time.time()
    if wait > 0:
        time.sleep(wait)
    _last[0] = time.time()
    try:
        body = subprocess.run(["curl", "-sS", "-L", "-m", "60", "--compressed", "-A", UA, url], capture_output=True, check=True).stdout.decode("utf-8", "ignore")
    except Exception as e:  # noqa: BLE001
        print("fetch failed", url, e, file=sys.stderr)
        return ""
    open(f, "w", encoding="utf-8").write(body)
    return body


def norm(s):
    return re.sub(r"[^a-z0-9]", "", unicodedata.normalize("NFKD", str(s or "")).lower())


def text(s):
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", "", s or ""))).strip()


# Teams named like an academy that are not one (a content creators' team).
NOT_ACADEMY = {"Sentinels Jr"}
SUFFIX = re.compile(r"^(academy|junior|juniors|jr|nxt|next|upnext|ares|talent|talents|youngsters|young|youngblud|youth|rising|prodigy|prodigies|blue|green|black|white|red|academygreen|force|future|2|b|ii)$")
WOMEN = re.compile(r"\b(fe|female|fem|women|ladies|gc|gozen|game ?changers|w|girls|valkyries|queens)\b", re.I)
ALIAS = {"natusvincere": ["navi"], "teamvitality": ["vitality"], "karminecorp": ["kc", "karmine"], "nongshimredforce": ["ns", "nongshim"], "leviatan": ["leviatan"],
         "paperrex": ["prx"], "rexregumqeon": ["rrq"], "globalesports": ["ge"], "edwardgaming": ["edg"], "bilibiligaming": ["blg"], "funplusphoenix": ["fpx"],
         "jdgaming": ["jdg"], "eternalfire": ["ef"], "futesports": ["fut"], "ulfesports": ["ulf"], "pcificesports": ["pcific"], "eintrachtfrankfurt": ["sge", "eintracht"],
         "100thieves": ["100t"], "cloud9": ["c9"], "sentinels": ["sen"], "ninjasinpyjamas": ["nip"], "virtuspro": ["vp"], "themongolz": ["mongolz"]}


def parent_of(name, parents):
    """The club an academy team belongs to: its name is the club's name (or a short form) and an academy word."""
    if WOMEN.search(name):
        return None
    n = norm(name)
    best = None
    for p in parents:
        for key in [norm(p)] + ALIAS.get(norm(p), []) + ([norm(p)[4:]] if norm(p).startswith("team") else []):
            if len(key) < 2 or not n.startswith(key) or n == key:
                continue
            rest = n[len(key):]
            if SUFFIX.match(rest) and (best is None or len(key) > best[1]):
                best = (p, len(key))
    return best[0] if best else None


snap = json.load(open(ROSTERS))
now = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
out = []

# ------------------------------------------------------------------------------------------- CS2
cs_parents = [t["name"] for t in snap["teams"] if t["title_id"] == "cs2"]
cs_taken = {norm(r["handle"]) for t in snap["teams"] if t["title_id"] == "cs2" for r in t.get("roster", []) if r.get("status") == "player"}
files = sorted(glob.glob(os.path.join(VRS, "live", "*", "standings_global_*.md")))
if files:
    latest = files[-1]
    date = re.search(r"(\d{4}_\d{2}_\d{2})", latest).group(1).replace("_", "-")
    groups = {}
    for line in open(latest, encoding="utf-8"):
        m = re.match(r"\|\s*(\d+)\s*\|\s*(\d+)\s*\|\s*([^|]+?)\s*\|\s*([^|]+?)\s*\|", line)
        if not m:
            continue
        name, players = m.group(3), [x.strip() for x in m.group(4).split(",") if x.strip()]
        p = parent_of(name, cs_parents)
        if p:
            groups.setdefault(p, []).append((int(m.group(1)), name, players))
    for p, entries in groups.items():
        entries.sort()
        roster, seen = [], set()
        for rank, name, players in entries:
            for h in players:
                if norm(h) in seen or norm(h) in cs_taken:
                    continue
                seen.add(norm(h))
                roster.append({"handle": h, "real_name": None, "nationality": None, "role": None, "status": "player", "starter": entries[0][1] == name and len(roster) < 5, "from": name})
        if len(roster) >= 3:
            out.append({"title_id": "cs2", "parent": p, "name": entries[0][1], "short": "", "merged_from": list(dict.fromkeys(e[1] for e in entries)), "roster": roster[:9],
                        "source_urls": ["https://github.com/ValveSoftware/counter-strike_regional_standings/blob/main/" + os.path.relpath(latest, VRS)],
                        "starters_from": date, "collected_at": now, "vrs_rank": entries[0][0]})
else:
    print("no Valve Regional Standings checkout at", VRS, file=sys.stderr)

# -------------------------------------------------------------------------------------- VALORANT
VLR = "https://www.vlr.gg"
chars = json.load(open(CHARS))["titles"]["valorant"]["characters"]
agent_role = {norm(c["name"]): c["classes"][0].lower() for c in chars}
val_parents = [t["name"] for t in snap["teams"] if t["title_id"] == "valorant"]
val_taken = {norm(r["handle"]) for t in snap["teams"] if t["title_id"] == "valorant" for r in t.get("roster", []) if r.get("status") == "player"}
cands = {}
for p in val_parents:
    for q in [p] + ALIAS.get(norm(p), [])[:1]:
        h = get(f"{VLR}/search/?q={q.replace(' ', '+')}&type=teams")
        for m in re.finditer(r'href="/search/r/team/(\d+)/idx"[\s\S]*?search-item-title">\s*([\s\S]*?)</div>', h):
            tid, block = m.group(1), m.group(2)
            if "inactive" in block:
                continue
            name = text(re.sub(r"<span[\s\S]*?</span>", "", block))
            if parent_of(name, [p]) == p and name not in NOT_ACADEMY:
                cands.setdefault(p, {})[tid] = name
for p, teams in cands.items():
    roster, seen, merged, srcs = [], set(), [], []
    for tid, name in teams.items():
        page = get(f"{VLR}/team/{tid}")
        # A team with no match this year is not an academy any more.
        dates = re.findall(r"(20\d\d)/(\d\d)/(\d\d)", page)
        if not any(y >= "2026" for y, _, _ in dates):
            continue
        merged.append(name)
        srcs.append(f"{VLR}/team/{tid}")
        for it in page.split('class="team-roster-item"')[1:]:
            handle = text((re.search(r'team-roster-item-name-alias">([\s\S]*?)</div>', it) or [None, ""])[1])
            label = text((re.search(r'team-roster-item-name-role">([\s\S]*?)</div>', it) or [None, ""])[1]).lower()
            if not handle or re.search(r"coach|manager|analyst|performance|director|ceo|owner|founder|scout|inactive|stand-?in", label):
                continue
            if norm(handle) in seen or norm(handle) in val_taken:
                continue
            seen.add(norm(handle))
            flag = (re.search(r"flag mod-([a-z]{2})", it) or [None, None])[1]
            link = (re.search(r'href="(/player/\d+/[^"]+)"', it) or [None, None])[1]
            role, src = None, None
            if link:
                ph = get(f"{VLR}{link}?timespan=90d")
                i = ph.find("Agents")
                tb = ph[ph.find("<table", i):ph.find("</table>", i)] if i >= 0 else ""
                by, tot = {}, 0
                for row in re.findall(r"<tr>([\s\S]*?)</tr>", tb):
                    a = re.search(r'alt="([^"]+)"', row)
                    u = re.search(r"\((\d+)\)", row)
                    if a and u and norm(a.group(1)) in agent_role:
                        r = agent_role[norm(a.group(1))]
                        by[r] = by.get(r, 0) + int(u.group(1))
                        tot += int(u.group(1))
                if tot:
                    role = max(by, key=by.get)
                    src = f"estimate from agents (last 90 days, {tot} maps)"
            roster.append({"handle": handle, "real_name": None, "nationality": flag.upper() if flag else None, "role": role, "role_source": src, "status": "player",
                           "starter": not label and len([r for r in roster if r["starter"]]) < 5, "from": name})
    if len(roster) >= 3:
        out.append({"title_id": "valorant", "parent": p, "name": merged[0], "short": "", "merged_from": merged, "roster": roster[:9], "source_urls": srcs,
                    "starters_from": now[:10], "collected_at": now})

prev = json.load(open(OUT)) if os.path.exists(OUT) else {"academies": []}
keep = [a for a in prev.get("academies", []) if a.get("title_id") not in ("cs2", "valorant")]
json.dump({"as_of": now[:10], "academies": keep + out}, open(OUT, "w"), ensure_ascii=False, indent=1)
for a in out:
    print(a["title_id"], a["parent"], "<-", a["merged_from"], [(r["handle"], r["role"], r["starter"]) for r in a["roster"]])

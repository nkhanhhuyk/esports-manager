#!/usr/bin/env python3
"""
Real academy (second) teams of League of Legends clubs (development time only):

    python3 scripts/data/academies_lol.py <cache dir>   ->  src/data/real/academies.json (the "lol" entries)

Riot LoL Esports gateway with the public website key, as scripts/data/rosters.mjs: the academy teams of the
clubs in the game's tier-1 leagues (LCK Challengers, the European regional leagues, Circuito Desafiante, LRN,
the LPL youth teams). Starters come from the official live-stats feed of each academy's most recent completed
game; the rest of its listed players are substitutes. A club with several real academies gets one academy in
the game: their players are merged (the academy that played most recently first). Players on the club's main
roster in rosters.json are left out (the gateway lists some organisations' players on both teams). Academies
with no completed game since 2025 are left out (old entries). Requests are spaced and cached.
"""
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import unicodedata
from datetime import datetime, timezone

CACHE = sys.argv[1] if len(sys.argv) > 1 else ".cache/lol-academies"
os.makedirs(CACHE, exist_ok=True)
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
ROSTERS = os.path.join(ROOT, "src/data/real/rosters.json")
OUT = os.path.join(ROOT, "src/data/real/academies.json")
KEY = "x-api-key: 0TvQnueqKa5mxJntVWt0w4LpLfEkrV1Ta8rQBb9Z"
UA = "EsportsManagerOfflineSnapshot/1.0 (personal non-commercial game; offline data snapshot)"
_last = [0.0]


def fetch(url, key=True):
    f = os.path.join(CACHE, hashlib.sha1(url.encode()).hexdigest()[:16])
    if os.path.exists(f):
        return json.load(open(f))
    wait = _last[0] + 0.6 - time.time()
    if wait > 0:
        time.sleep(wait)
    _last[0] = time.time()
    args = ["curl", "-sS", "-m", "90", "--compressed", "-A", UA] + (["-H", KEY] if key else []) + [url]
    try:
        body = subprocess.run(args, capture_output=True, check=True).stdout.decode()
        j = json.loads(body)
    except Exception as e:  # noqa: BLE001
        print("fetch failed", url[:120], e, file=sys.stderr)
        return None
    open(f, "w").write(body)
    return j


def gw(path):
    return fetch("https://esports-api.lolesports.com/persisted/gw/" + path)


def norm(s):
    return re.sub(r"[^a-z0-9]", "", unicodedata.normalize("NFKD", str(s or "")).lower())


ROLE = {"top": "top", "jungle": "jungle", "mid": "mid", "bottom": "bot", "support": "support"}
# Parent club (its name in rosters.json) -> the club's real academy teams on the gateway (most important first).
CLUBS = {
    "T1": ["T1 Esports Academy"],
    "Gen.G Esports": ["Gen.G Global Academy"],
    "Hanwha Life Esports": ["HLE Challengers", "HLE Academy"],
    "Dplus KIA": ["DK Challengers"],
    "kt Rolster": ["kt Challengers"],
    "BNK FEARX": ["BNK FEARX Youth"],
    "HANJIN BRION": ["BRO Challengers", "BRO Academy"],
    "NONGSHIM RED FORCE": ["NS Challengers", "NS REDFORCE Academy"],
    "KIWOOM DRX": ["KRX Challengers", "DRX Academy"],
    "DN SOOPers": ["DNS Challengers"],
    "BILIBILI GAMING": ["Bilibili Gaming Junior"],
    "EDWARD GAMING": ["Edward Gaming Youth Team"],
    "Team Vitality": ["Vitality.Bee", "Vitality Rising Bees"],
    "Movistar KOI": ["Movistar KOI Fénix"],
    "GIANTX": ["GIANTX ITERO"],
    "Team Heretics": ["Heretics Academy"],
    "G2 Esports": ["G2 NORD", "G2 Hel", "G2 Arctic"],
    "Karmine Corp": ["Karmine Corp Blue", "Karmine Corp Blue Stars"],
    "Fnatic": ["FnaticTQ"],
    "LYON": ["Lyon Academy"],
    "paiN Gaming": ["paiN Gaming Academy"],
    "RED Kalunga": ["RED Kalunga Academy"],
    "Vivo Keyd Stars": ["Vivo Keyd Stars Academy"],
    "FURIA": ["FURIA Academy"],
    "Fluxo W7M": ["Fluxo Academy"],
    "Team Liquid Alienware": ["Team Liquid Honda Challengers"],
    "Cloud9 Kia": ["Cloud9 Challengers"],
    "Dignitas": ["Dignitas Challengers"],
    "FlyQuest": ["FlyQuest NZXT Challengers"],
}
SINCE = "2025-01-01"

snap = json.load(open(ROSTERS))
lol_main = {norm(t["name"]): t for t in snap["teams"] if t["title_id"] == "lol"}
on_main = {norm(r["handle"]) for t in snap["teams"] if t["title_id"] == "lol" for r in t.get("roster", []) if r.get("status") == "player"}
leagues = {l["id"]: l for l in gw("getLeagues?hl=en-US")["data"]["leagues"]}
all_teams = gw("getTeams?hl=en-US")["data"]["teams"]
by_name = {}
for t in all_teams:
    by_name.setdefault(t["name"], []).append(t)
now = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
sched_cache = {}


def schedule(league_id):
    if league_id not in sched_cache:
        ev, page = [], None
        for _ in range(6):
            j = gw(f"getSchedule?hl=en-US&leagueId={league_id}" + (f"&pageToken={page}" if page else ""))
            s = ((j or {}).get("data") or {}).get("schedule") or {}
            ev += s.get("events", [])
            page = (s.get("pages") or {}).get("older")
            if not page:
                break
        sched_cache[league_id] = ev
    return sched_cache[league_id]


def latest_game(team):
    """The academy's most recent completed match in its home league (or any league the gateway lists for it)."""
    hl = team.get("homeLeague") or {}
    cands = [l for l in leagues.values() if l["name"] == hl.get("name")]
    best = None
    for lg in cands:
        for e in schedule(lg["id"]):
            if e.get("type") != "match" or e.get("state") != "completed":
                continue
            if not any(t.get("name") == team["name"] or (t.get("code") == team["code"] and norm(t.get("name")) == norm(team["name"])) for t in e["match"]["teams"]):
                continue
            if best is None or e["startTime"] > best[0]["startTime"]:
                best = (e, lg)
    return best


def starters_of(team, ev):
    det = gw(f"getEventDetails?hl=en-US&id={ev['match']['id']}")
    games = (((det or {}).get("data") or {}).get("event") or {}).get("match", {}) or {}
    for g in reversed(games.get("games", [])):
        if g.get("state") != "completed":
            continue
        win = fetch(f"https://feed.lolesports.com/livestats/v1/window/{g['id']}", key=False)
        md = (win or {}).get("gameMetadata")
        if not md:
            continue
        sides = [md["blueTeamMetadata"], md["redTeamMetadata"]]
        side = next((s for s in sides if s.get("esportsTeamId") == team["id"]), None) or \
            next((s for s in sides if any(p["summonerName"].startswith(team["code"] + " ") for p in s["participantMetadata"])), None)
        if side:
            return [{"handle": re.sub(r"^" + re.escape(team["code"]) + r"\s*(?=\S)", "", p["summonerName"]).strip(), "role": ROLE.get(p["role"]), "id": p.get("esportsPlayerId")}
                    for p in side["participantMetadata"]]
    return []


def person(p, role, starter, src):
    first = (p.get("firstName") or "").strip() or None
    last = (p.get("lastName") or "").strip() or None
    return {"handle": p["summonerName"].strip(), "real_name": " ".join(x for x in [first, last] if x) or None, "first_name": first, "last_name": last,
            "nationality": None, "role": role, "status": "player", "starter": starter, "from": src}


out = []
for parent, names in CLUBS.items():
    main = lol_main.get(norm(parent))
    if main is None:
        print("no parent", parent, file=sys.stderr)
        continue
    parts = []
    for n in names:
        for team in by_name.get(n, []):
            g = latest_game(team)
            if g is None or g[0]["startTime"] < SINCE:
                continue
            parts.append((g[0]["startTime"], team, g))
    if not parts:
        print("no recent academy games:", parent, names, file=sys.stderr)
        continue
    parts.sort(key=lambda x: x[0], reverse=True)
    roster, seen, merged, srcs, latest = [], set(), [], [], parts[0][0]
    for when, team, (ev, lg) in parts:
        merged.append(team["name"])
        srcs.append(f"https://lolesports.com/en-US/leagues/{lg['slug']}")
        fps = team.get("players", [])
        st = starters_of(team, ev)
        first_part = not roster
        for s in st:
            info = next((p for p in fps if p["id"] == s["id"]), None) or next((p for p in fps if norm(p["summonerName"]) == norm(s["handle"])), None)
            h = norm((info or {}).get("summonerName") or s["handle"])
            if h in seen or h in on_main:
                continue
            seen.add(h)
            roster.append(person(info or {"summonerName": s["handle"]}, s["role"], first_part, team["name"]))
        for p in fps:
            h = norm(p["summonerName"])
            if p.get("role") not in ROLE or h in seen or h in on_main:
                continue
            # Only players this academy fielded or listed with a position; the org-wide lists repeat main-team players.
            seen.add(h)
            roster.append(person(p, ROLE[p["role"]], False, team["name"]))
    roster = roster[:12]
    if len(roster) < 3:
        print("too few players:", parent, merged, file=sys.stderr)
        continue
    out.append({"title_id": "lol", "parent": main["name"], "name": merged[0], "short": next((t["code"] for _, t, _ in parts), ""), "merged_from": merged,
                "roster": roster, "source_urls": sorted(set(srcs)), "starters_from": latest, "collected_at": now})

prev = json.load(open(OUT)) if os.path.exists(OUT) else {"academies": []}
keep = [a for a in prev.get("academies", []) if a.get("title_id") != "lol"]
res = {"as_of": datetime.now(timezone.utc).strftime("%Y-%m-%d"), "academies": keep + out}
json.dump(res, open(OUT, "w"), ensure_ascii=False, indent=1)
for a in out:
    print(a["parent"], "<-", a["merged_from"], a["starters_from"][:10], [(r["handle"], r["role"], r["starter"]) for r in a["roster"]])

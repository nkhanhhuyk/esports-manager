#!/usr/bin/env python3
"""
Positions of well-known Counter-Strike players (development time only; no requests):

    python3 -I scripts/data/roles_cs2.py   ->  src/data/real/playerFacts.json (field "role" of the cs2 players)

The roster source (Valve's regional standings) lists no positions, so the game used to hand them out in the order of the
list: MOUZ's AWPer was Spinx, not torzsi. The table below was compiled by hand (22 December 2026) from commonly known
positions; public lists of AWPers and roles agree on the best-known ones. Everybody else still gets a position from the
game. The app says so on the player's data card. A club never has two players on one position here (checked below).
Repeatable: it only sets "role" and "roleSrc".
"""
import json
import os
import unicodedata

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../.."))
REAL = os.path.join(ROOT, "src/data/real")

ENTRY = """xertioN flameZ Wicadia tN1R kyousuke iM NertZ ryu nafany Boombl4 Krabeni YEKINDAR arT Swisher chelo Jeorge
Techno asap Vexite rain nilo FL1T jcobbb malbsMd"""
AWPER = """torzsi ZywOo woxic sh1ro zorte m0NESY cmtry khaN r1nkle ArtFr0st w0nderful phzy Jame MartinezSa regali device
jambo headtr1ck molodoy try nqz Jorko meyern slaxz- saadzin hallzerk saffee 910 s1mple aliStair sk0R Starry hypex afro
Lucky ultimate nicoodoz JW CeRq draken kaze XELLOW broky SunPayus deko syrsoN nawwk CYPHER HEN1 IceBerg hades degster
acoR oskar cadiaN Woro2k Jee oSee mantuu kyuubii"""
RIFLER = """xelex jL XANTARES donk NiKo makazze HeavyGod Staehr Ax1Le Magnojez xfl0ud Xant3r KSCERATO dumau insani EliGE Lake
decenty Sonic snow cobrazera Senzu jks poiii Brollan stavn zweih Twistzz blameF JamYoung coldzera electroNic Brehze"""
SUPPORT = """PR mezii Jimpphat magixx karrigan Aleksib MATYS siuhy BELCHONOKK d1Ledez dem0n FalleN latto JT s1n VINI nitr0
bLitz Magisk INS Gizmy Chr1zN sjuush xiELO apEX Snappi gla1ve"""
LURKER = """Spinx ropz kyxsan zont1x TeSeS b1t huNter- jabbi fame S1ren dziugss yuurih n1ssim NAF JBa noway Grim nin9 mzinho
nettik sirah susp HObbit frozen"""
TABLE = {"entry": ENTRY, "awper": AWPER, "rifler": RIFLER, "support": SUPPORT, "lurker": LURKER}


def norm(h):
    s = unicodedata.normalize("NFKD", h.lower())
    return "".join(c for c in s if c in "abcdefghijklmnopqrstuvwxyz0123456789")


def main():
    role = {}
    for r, names in TABLE.items():
        for n in names.split():
            assert norm(n) not in role, f"{n} is listed twice"
            role[norm(n)] = r
    rosters = json.load(open(os.path.join(REAL, "rosters.json"), encoding="utf-8"))
    clubs = [t for t in rosters["teams"] if t["title_id"] == "cs2"]
    awpers, seen = 0, set()
    for t in clubs:
        have = {}
        for p in t["roster"]:
            r = role.get(norm(p["handle"]))
            if r is None:
                continue
            seen.add(norm(p["handle"]))
            assert r not in have, f"{t['name']}: {have.get(r)} and {p['handle']} are both {r}"
            have[r] = p["handle"]
        awpers += "awper" in have
    path = os.path.join(REAL, "playerFacts.json")
    text = open(path, encoding="utf-8").read()
    facts = json.loads(text)
    players = facts["players"]
    for k, v in players.items():
        if k.startswith("cs2|") and v.get("roleSrc") == "compiled":
            v.pop("role", None)
            v.pop("roleSrc")
    new = 0
    for h, r in role.items():
        key = f"cs2|{h}"
        if key not in players:
            players[key] = {"src": ""}
            new += 1
        players[key]["role"] = r
        players[key]["roleSrc"] = "compiled"
    facts["sources"]["cs2roles"] = {"url": "", "name": "Compiled by hand: commonly known Counter-Strike positions", "matched": len(role)}
    compact = "\n" not in text.strip()
    out = json.dumps(facts, ensure_ascii=False, separators=(",", ":")) if compact else json.dumps(facts, ensure_ascii=False, indent=1)
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        f.write(out + ("\n" if text.endswith("\n") else ""))
    os.replace(tmp, path)
    left = sorted(h for h in role if h not in seen)
    print(f"{len(role)} positions ({new} players new to the facts); {awpers} of {len(clubs)} clubs have a known AWPer")
    print("not in a club of the snapshot (former players or free agents):", " ".join(left))


if __name__ == "__main__":
    main()

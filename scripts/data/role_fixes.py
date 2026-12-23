"""Positions in the League of Legends records (pastRosters.json, careers.json) that the sources give wrongly or not at all.

usage: python3 -I scripts/data/role_fixes.py [--check]      Edits both files in place; running it again changes nothing.

* Roster records name one position for a whole stay, the one a player joined with: Score came to KT Rolster as a bot laner
  and played jungle there from 2015 on; Perkz was G2's bot laner in 2019.
* The statistics site lists bot laners who took the jungle in the "funnel" line-ups of 2018 as junglers.
* Title rosters name no positions. A player gets the position they have in the nearest other year; if five players
  make up a team and one position is open, the player without one has it.
"""
import collections, json, os, re, sys, unicodedata

DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "data", "real")
ROLES = ("top", "jungle", "mid", "bot", "support")

# (start of the team's name, first year, last year, player, position)
KNOWN = [
    ("kt Rolster", 2015, 2019, "Score", "jungle"),
    ("Fnatic", 2012, 2014, "xPeke", "mid"),
    ("G2 Esports", 2019, 2019, "Perkz", "bot"),
    ("Cloud9", 2023, 2023, "Zven", "support"),
    ("Royal Never Give Up", 2018, 2018, "Uzi", "bot"),
    ("100 Thieves", 2018, 2018, "Cody Sun", "bot"),
    ("Royal Bandits", 2018, 2018, "HolyPhoenix", "bot"),
    ("Ascension Gaming", 2018, 2018, "Lloyd", "bot"),
    ("Royal Never Give Up", 2024, 2024, "Ming", "support"),
    ("Royal Never Give Up", 2024, 2024, "Iwandy", "support"),
    ("Suzhou LNG Esports", 2022, 2022, "Iwandy", "support"),
    ("T1", 2013, 2013, "Piglet", "bot"),
    ("Griffin", 2018, 2019, "Viper", "bot"),
    ("Griffin", 2018, 2019, "Tarzan", "jungle"),
    ("Griffin", 2018, 2019, "Sword", "top"),
    ("Griffin", 2019, 2019, "Doran", "top"),
    ("Misfits Gaming", 2017, 2017, "PowerOfEvil", "mid"),
    ("Misfits Gaming", 2017, 2017, "Maxlore", "jungle"),
    ("KT Rolster Bullets", 2013, 2013, "inSec", "top"),
    ("KT Rolster Bullets", 2014, 2014, "inSec", "jungle"),
    ("KT Rolster Bullets", 2014, 2014, "Leopard", "top"),
    ("Azubu Frost", 2012, 2013, "CloudTemplar", "jungle"),
    ("CJ Entus Frost", 2013, 2013, "CloudTemplar", "jungle"),
    ("MiG Frost", 2012, 2012, "CloudTemplar", "jungle"),
    ("Azubu Frost", 2012, 2013, "Woong", "bot"),
    ("CJ Entus Frost", 2013, 2013, "Woong", "bot"),
    ("MiG Frost", 2012, 2012, "Woong", "bot"),
    ("Azubu Blaze", 2013, 2013, "Helios", "jungle"),
    ("CJ Entus Blaze", 2013, 2013, "Helios", "jungle"),
    ("MiG Blaze", 2012, 2012, "Helios", "jungle"),
    ("Azubu Blaze", 2013, 2013, "Ambition", "mid"),
    ("CJ Entus Blaze", 2013, 2013, "Ambition", "mid"),
    ("MiG Blaze", 2012, 2012, "Ambition", "mid"),
    ("against All author", 2011, 2011, "Yellowstar", "bot"),
    ("SuperMassive", 2019, 2019, "Wolf", "support"),
    ("Invictus Gaming", 2014, 2014, "Zz1tai", "mid"),
    ("Unicorns of Love", 2021, 2021, "SaNTaS", "support"),
]
# Other people with a famous player's handle.
NAMESAKES = {("Ascension Gaming", "viper"), ("Saigon Fantastic Five", "uzi")}
# Listed only as staff because they became the head coach later that year: (team, year, entry)
PLAYED = [("TSM", 2020, ["Bjergsen", "mid", "DK", "", "2020-10", [0]])]
# careers.json: (player, team, from, position they mainly played there)
STAYS = [("score", "KT Rolster", "2014-12", "jungle"), ("xpeke", "Fnatic", "2011-03", "mid")]


def norm(s):
    s = unicodedata.normalize("NFKD", s)
    return re.sub(r"[^a-z0-9]", "", "".join(c for c in s if not unicodedata.combining(c)).lower())


def fix_rosters(teams, log):
    lol = {k: t for k, t in teams.items() if k.startswith("lol|")}
    for start, a, b, who, role in KNOWN:
        found = 0
        for t in lol.values():
            if not t["n"].startswith(start): continue
            for y in range(a, b + 1):
                for p in t["y"].get(str(y), {}).get("p", []):
                    if norm(p[0]) == norm(who):
                        found += 1
                        if p[1] != role: log["known"].append((t["n"], y, p[0], p[1], role)); p[1] = role
        if not found: sys.exit(f"nobody called {who} at {start} {a}-{b}")
    for team, year, entry in PLAYED:
        t = next(t for t in lol.values() if t["n"] == team)
        if not any(norm(p[0]) == norm(entry[0]) for p in t["y"][str(year)]["p"]):
            t["y"][str(year)]["p"].append(entry); t["y"][str(year)]["p"].sort(key=lambda p: p[0].lower()); log["played"].append((team, year, entry[0]))
    while fill(lol, log): pass


def fill(lol, log):
    """Positions that follow from the others; True when it found any (they can lead to more)."""
    before = len(log["near"]) + len(log["left"])
    # The same player's position in the nearest year that names one (the same handle with another flag is another person).
    seen = collections.defaultdict(list)
    for t in lol.values():
        for y, v in t["y"].items():
            for p in v["p"]:
                if p[1] in ROLES: seen[norm(p[0])].append((int(y), p[1], p[2]))
    for t in lol.values():
        for y, v in t["y"].items():
            for p in v["p"]:
                if p[1]: continue
                near = [(abs(int(y) - yy), yy, r) for yy, r, nat in seen[norm(p[0])] if not (p[2] and nat and p[2] != nat)]
                if not near or (t["n"], norm(p[0])) in NAMESAKES: continue
                if min(near)[0] <= (3 if len({r for _, _, r in near}) > 1 else 5): p[1] = min(near)[2]; log["near"].append((t["n"], y, p[0], p[1]))
    for t in lol.values():
        for y, v in t["y"].items():
            have = collections.Counter(p[1] for p in v["p"])
            open_ = [r for r in ROLES if not have[r]]
            blank = [p for p in v["p"] if not p[1]]
            if len(open_) == 1 and len(blank) == 1: blank[0][1] = open_[0]; log["left"].append((t["n"], y, blank[0][0], open_[0]))

    return len(log["near"]) + len(log["left"]) > before

def fix_careers(careers, log):
    for who, team, frm, role in STAYS:
        for s in careers["lol|" + who]:
            if s[0] == team and s[1] == frm and s[3] != role: log["stays"].append((who, team, frm, s[3], role)); s[3] = role


def main():
    log = collections.defaultdict(list)
    for name, key, fix in (("pastRosters.json", "teams", fix_rosters), ("careers.json", "careers", fix_careers)):
        path = os.path.join(DATA, name)
        old = open(path, encoding="utf-8").read()
        data = json.loads(old)
        if json.dumps(data, ensure_ascii=False, separators=(",", ":")) != old.rstrip("\n"): sys.exit(f"{name} is written in another form: not touched")
        fix(data[key], log)
        new = json.dumps(data, ensure_ascii=False, separators=(",", ":")) + ("\n" if old.endswith("\n") else "")
        if new != old and "--check" not in sys.argv:
            open(path + ".tmp", "w", encoding="utf-8").write(new); os.replace(path + ".tmp", path)
    for k, v in log.items(): print(k, len(v), v[:12])


if __name__ == "__main__":
    main()

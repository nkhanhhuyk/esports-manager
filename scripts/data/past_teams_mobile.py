#!/usr/bin/env python3
"""Real teams of the past for the three mobile MOBAs, by hand (23 Dec 2026).

careers.json, pastRosters.json, honours.json and history.json name almost no former team of Honor of Kings, Mobile Legends
and Wild Rift, so their leagues had made-up clubs only. This adds the teams that public articles name, with the first and
last year the articles show them; no players, no logos. Run it again after pastTeams.json was rebuilt: entries are
replaced, not doubled.

    python3 -I scripts/data/past_teams_mobile.py            # writes src/data/real/pastTeams.json
    python3 -I scripts/data/past_teams_mobile.py --check    # only says what would change

Sources (read on 23 Dec 2026):
  Honor of Kings, China: the 27 clubs of the first ten KPL seasons, season by season (voice.hupu.com/bbs/45249425), and the
    teams of every season to spring 2026 with their English names (baike.baidu.com/en/item/King Pro League/929171); renamed
    clubs: k.sina.cn/article_1403377667_53a5d80300101fiyt.html, news.qq.com/rain/a/20200611A00ALR00.
  Honor of Kings, Korea: the 2018 Korea King Pro League (hthgaming.com/honor-of-kings/2018-korea-king-pro-league-4348.html).
  Wild Rift, China: the teams of the first two WRL seasons and of WRL-Asia 2023 (Baidu Baike's pages of the WRL).
  Wild Rift, elsewhere: the teams of Icons 2022 (sportskeeda.com, esports.gg, afkgaming.com). The circuits outside Asia ended
    after that event.
  Mobile Legends: the champions and finalists of MPL MY/SG, MPL Singapore, MPL Malaysia (oneesports.gg, duniagames.co.id,
    esportsnesia.com, mplsg.gg), of MPL Philippines and MPL Indonesia (philstar.com, rappler.com, id-mpl.com); RSG's and
    Orange Esports' ends (esportsinsider.com, gosugamers.net); the teams of the M2, M3 and M4 World Championships
    (sg.news.yahoo.com, oneesports.gg, sportskeeda.com, gosugamers.net).

Left out on purpose: clubs that the snapshot has in the same game (ONIC, RRQ Hoshi, Smart Omega, AP Bren …), clubs that
still play the KPL (AG Super Play, eStarPro, WE …), clubs whose home nobody names (Tyrants, STMN, Game-Lord), and names that
are plain words of the app ("Selected" and "Game Over" of the Korean league).
"""
import json
import os
import re
import sys
import unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
REAL = os.path.join(HERE, "..", "..", "src", "data", "real")
FILE = os.path.join(REAL, "pastTeams.json")

# name, tag, home country, first and last known year, fame (0-100, as in the other games: titles first), and the name in
# history.json when it differs
TEAMS = {
    "hok": [
        ["QGhappy", "QG", "CN", 2017, 2021, 60],
        ["AS Xiange", "AS", "CN", 2016, 2017, 36],
        ["BA Black Pineapple", "BA", "CN", 2018, 2019, 34],
        ["XQ", "XQ", "CN", 2016, 2020, 33],
        ["TS", "TS", "CN", 2018, 2020, 32],
        ["JC", "JC", "CN", 2017, 2019, 28],
        ["GK", "GK", "CN", 2017, 2022, 27],
        ["YTG", "YTG", "CN", 2017, 2021, 25],
        ["Xiamen VG", "VG", "CN", 2019, 2024, 24],
        ["sViper", "SVP", "CN", 2016, 2018, 20],
        ["XYG", "XYG", "CN", 2021, 2024, 20],
        ["WF.D", "WFD", "CN", 2016, 2018, 18],
        ["TOPM", "TOPM", "CN", 2018, 2019, 15],
        ["MTG", "MTG", "CN", 2021, 2023, 13],
        ["DL Rocket", "DL", "CN", 2016, 2017, 11],
        ["SC", "SC", "CN", 2016, 2017, 9],
        ["BOA", "BOA", "CN", 2024, 2024, 8],
        ["Fire Leopard", "FLP", "CN", 2022, 2022, 7],
        ["BWS", "BWS", "CN", 2016, 2016, 6],
        ["MU", "MU", "CN", 2016, 2016, 6],
        ["LK", "LK", "CN", 2016, 2016, 5],
        ["VgHow", "VGH", "CN", 2016, 2016, 5],
        ["KING-ZONE DragonX", "KZ", "KR", 2018, 2018, 26],
        ["ROX Phoenix", "ROX", "KR", 2018, 2018, 20],
        ["MVP", "MVP", "KR", 2018, 2018, 15],
        ["Actoz Stars Gold", "ATZ", "KR", 2018, 2018, 13],
        ["ESC 729", "ESC", "KR", 2018, 2018, 9],
        ["Creative Value", "CV", "KR", 2018, 2018, 5],
    ],
    "wildrift": [
        ["FunPlus Phoenix", "FPX", "CN", 2022, 2023, 32],
        ["KeepBest Gaming", "KBG", "CN", 2022, 2023, 28],
        ["Nova Esports China", "NOVA", "CN", 2022, 2023, 27],
        ["Weibo Gaming", "WBG", "CN", 2022, 2023, 20],
        ["JD Gaming", "JDG", "CN", 2022, 2023, 19],
        ["Oh My God", "OMG", "CN", 2022, 2023, 14],
        ["EDward Gaming", "EDG", "CN", 2022, 2023, 13],
        ["ThunderTalk Gaming", "TT", "CN", 2022, 2023, 12],
        ["Royal Never Give Up", "RNG", "CN", 2022, 2022, 11],
        ["Rare Atom", "RA", "CN", 2022, 2023, 9],
        ["J Team", "JT", "TW", 2022, 2023, 24],
        ["KT Rolster Y", "KTY", "KR", 2022, 2022, 11],
        ["T1", "T1", "KR", 2022, 2022, 10],
        ["Kwangdong Freecs", "KDF", "KR", 2022, 2022, 8],
        ["Sengoku Gaming", "SG", "JP", 2022, 2022, 9],
        ["Donuts USG", "USG", "JP", 2022, 2022, 7],
        ["Buriram United Esports", "BRU", "TH", 2022, 2022, 10],
        ["Omegha Esports", "OMGH", "BR", 2022, 2022, 8],
        ["Keyd Stars", "KEYD", "BR", 2022, 2022, 9],
        ["Liberty", "LBR", "BR", 2022, 2022, 7],
        ["Leviatán", "LEV", "AR", 2022, 2022, 8],
        ["Furious Gaming", "FG", "AR", 2022, 2022, 6],
        ["Sentinels", "SEN", "US", 2022, 2022, 9],
        ["Immortals", "IMT", "US", 2022, 2022, 8],
        ["Team Queso", "QSO", "ES", 2022, 2022, 10],
        ["Rix.GG", "RIX", "GB", 2022, 2022, 7],
    ],
    "mlbb": [
        # Malaysia and Singapore
        ["EVOS SG", "EVSG", "SG", 2018, 2021, 36],
        ["TODAK", "TDK", "MY", 2019, 2025, 32],
        ["RSG SG", "RSG", "SG", 2021, 2025, 31],
        ["RSG MY", "RSG", "MY", 2021, 2025, 24],
        ["Geek Fam MY", "GEEK", "MY", 2019, 2020, 23],
        ["Saiyan Reborn", "SYN", "MY", 2018, 2018, 21],
        ["Resurgence", "RSGN", "SG", 2020, 2020, 21],
        ["Team HAQ", "HAQ", "MY", 2022, 2024, 20],
        ["IDNS SG", "IDNS", "SG", 2018, 2018, 19],
        ["AXIS Esports", "AXIS", "MY", 2019, 2020, 16],
        ["NIP Flash", "NIP", "SG", 2024, 2024, 16],
        ["Orange Esports", "OES", "MY", 2021, 2023, 15],
        ["ALMGHTY", "ALM", "SG", 2021, 2021, 8],
        ["Kingsmen", "KSM", "SG", 2021, 2021, 7],
        ["Notorious Villains", "NV", "SG", 2021, 2021, 6],
        ["Impunity SG", "IMSG", "SG", 2021, 2021, 6],
        ["Explorer SG", "EXSG", "SG", 2021, 2021, 5],
        # Philippines
        ["Bren Esports", "BREN", "PH", 2018, 2023, 44],
        ["ECHO", "ECHO", "PH", 2021, 2024, 43],
        ["Sunsparks", "SUN", "PH", 2019, 2020, 30],
        ["Execration", "XCTN", "PH", 2019, 2021, 23],
        ["Cignal Ultra", "CU", "PH", 2018, 2021, 22],
        ["ArkAngel", "ARK", "PH", 2019, 2019, 20],
        ["Aether Main", "AEM", "PH", 2018, 2018, 20],
        ["Omega Esports", "OMEG", "PH", 2020, 2021, 18],
        ["Nexplay EVOS", "NXPE", "PH", 2021, 2022, 14],
        ["Aura PH", "AURA", "PH", 2020, 2021, 12],
        ["Digital Devils Pro", "DDP", "PH", 2018, 2018, 12],
        ["Nexplay Esports", "NXP", "PH", 2020, 2021, 12],
        ["Work Auster Force", "WORK", "PH", 2021, 2021, 10],
        ["SxC Imbalance", "SXC", "PH", 2018, 2019, 9],
        ["Laus Playbook Esports", "LPB", "PH", 2021, 2021, 7],
        # Indonesia
        ["EVOS Legends", "EVLG", "ID", 2018, 2023, 44],
        ["Team NXL", "NXL", "ID", 2018, 2018, 22],
        ["RRQ O2", "RRQO", "ID", 2018, 2018, 22],
        ["Aerowolf", "WOLF", "ID", 2018, 2021, 17],
        ["AURA Fire", "AURF", "ID", 2021, 2023, 13],
        ["Rebellion Esports", "RBL", "ID", 2021, 2024, 13, "rbl"],
        ["Louvre Esports", "LVR", "ID", 2018, 2018, 11],
        ["Bigetron Player Kill", "BTPK", "ID", 2018, 2018, 9],
        ["SFI Esports", "SFI", "ID", 2018, 2018, 8],
        ["Saints Indo", "SNTS", "ID", 2018, 2018, 8],
        ["Team Rev Indo", "REV", "ID", 2018, 2018, 6],
        ["Pandora Esports", "PDR", "ID", 2018, 2018, 5],
        ["Elite 8 Critical Reborn", "E8", "ID", 2018, 2018, 5],
        # The world championships' other regions
        ["Burmese Ghouls", "BG", "MM", 2021, 2021, 31],
        ["Falcon Esports", "FCON", "MM", 2023, 2023, 14],
        ["SeeYouSoon", "SYS", "KH", 2021, 2021, 15],
        ["Impunity KH", "IMKH", "KH", 2021, 2021, 10],
        ["Burn x Flash", "BFC", "KH", 2023, 2023, 9],
        ["MDH Esports", "MDH", "VN", 2023, 2023, 7],
        ["10S Gaming Frost", "10S", "JP", 2021, 2021, 7],
        ["Unique Deus Vult", "UDV", "RU", 2021, 2021, 10],
        ["Bedel", "BDL", "TR", 2021, 2021, 8],
        ["Incendio Supremacy", "INS", "TR", 2023, 2023, 8],
        ["GX Squad", "GXSQ", "SA", 2021, 2021, 7],
        ["Occupy Thrones", "OCT", "SA", 2023, 2023, 7],
        ["BloodThirstyKings", "BTK", "US", 2021, 2021, 24],
        ["The Valley", "VLLY", "US", 2023, 2023, 11],
        ["RRQ Akira", "RRQA", "BR", 2023, 2023, 14],
        ["RED Canids", "RED", "BR", 2021, 2021, 13],
        ["Vivo Keyd", "VK", "BR", 2021, 2021, 11],
        ["DreamMax", "DMX", "BR", 2021, 2021, 10],
        ["Malvinas Gaming", "MVG", "PE", 2021, 2023, 10],
        ["S11 Gaming Argentina", "S11", "AR", 2023, 2023, 7],
    ],
}

# Tags of the list that read as a word of the tables ("TEAM" is a column's head).
TAGS = {("dota2", "Team Aureus"): "AUR"}


def norm(s):
    s = unicodedata.normalize("NFKD", s)
    return re.sub(r"[^a-z0-9]", "", "".join(c for c in s if not unicodedata.combining(c)).lower())


def dump(d):
    """The file's own layout: one entry a line."""
    def lists(m):
        return "{\n" + ",\n".join('"%s":[\n%s]' % (t, ",\n".join(json.dumps(e, ensure_ascii=False, separators=(",", ":")) for e in l)) for t, l in m.items()) + "}"
    return '{"as_of":%s,\n"about":%s,\n"teams":%s,\n"out":%s}\n' % (
        json.dumps(d["as_of"]), json.dumps(d["about"], ensure_ascii=False), lists(d["teams"]), lists(d["out"]))


def main():
    raw = open(FILE, encoding="utf-8").read()
    d = json.loads(raw)
    if dump(d) != raw:
        sys.exit("pastTeams.json has another layout than this script writes: look at it first")
    current = {t: set() for t in TEAMS}
    for x in json.load(open(os.path.join(REAL, "rosters.json"), encoding="utf-8"))["teams"]:
        if x["title_id"] in current:
            current[x["title_id"]].add(norm(x["name"]))
    for x in json.load(open(os.path.join(REAL, "wildrift.json"), encoding="utf-8"))["teams"]:
        if x.get("league"):  # (the four without a league are on the list already)
            current["wildrift"].add(norm(x["name"]))
    new = 0
    for title, rows in TEAMS.items():
        have = d["teams"].setdefault(title, [])
        mine = {norm(r[0]) for r in rows}
        if len(mine) != len(rows):
            sys.exit("%s: a name twice" % title)
        clash = mine & current[title]
        if clash:
            sys.exit("%s: a club of today has this name: %s" % (title, sorted(clash)))
        for r in rows:
            if not (len(r) in (6, 7) and 2010 <= r[3] <= r[4] <= 2026 and 0 <= r[5] <= 100 and re.fullmatch(r"[A-Z]{2}", r[2]) and 1 < len(r[1]) <= 5):
                sys.exit("%s: look at %s" % (title, r))
        before = {norm(e[0]) for e in have}
        new += len(mine - before)
        d["teams"][title] = sorted([e for e in have if norm(e[0]) not in mine] + rows, key=lambda e: -e[5])
        # (A name of the records that no club was known for has one now.)
        records = {norm(r[6]) for r in rows if len(r) > 6}
        if title in d["out"]:
            d["out"][title] = [e for e in d["out"][title] if norm(e[0]) not in records]
    for (title, name), tag in TAGS.items():
        for e in d["teams"][title]:
            if e[0] == name:
                e[1] = tag
    by_hand = " Honor of Kings and most of Mobile Legends and Wild Rift: public articles, see scripts/data/past_teams_mobile.py."
    if by_hand not in d["about"]:
        d["about"] += by_hand
    out = dump(d)
    print({t: len(l) for t, l in d["teams"].items()}, "in all", sum(len(l) for l in d["teams"].values()), "| new:", new)
    if "--check" in sys.argv or out == raw:
        return
    tmp = FILE + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        f.write(out)
    os.replace(tmp, FILE)


if __name__ == "__main__":
    main()

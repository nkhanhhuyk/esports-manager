#!/usr/bin/env python3
"""
Real logos of the teams of the past, and of current clubs that had none (the owner, 24 Dec 2026: "for all the past teams, can u add
all their real life logos and badges. allow me to download them also like how u did with all the logos right now"). Development-time
only: only LINKS go into src/data/real/images.json ("teams"); the app loads them from their sites, or keeps them for good after
Settings -> Pictures. Links that are there already stay as they are.

  python3 -I scripts/data/past_team_logos.py write <cache> <LoL Esports team list>   match the names, add the links
  python3 -I scripts/data/past_team_logos.py check <cache> [<LoL Esports team list>]   load the links once (1.3 s a site; not those of NOT_ASKED)

It reads pages that were saved into <cache> before (one request at a time, at least 1.3 s apart, robots.txt followed):
  gol/list-S<n>.html      https://gol.gg/teams/list/season-S<n>/split-ALL/tournament-ALL/   (seasons 3 to 16)
  gol/team-<id>.html      https://gol.gg/teams/team-stats/<id>/split-ALL/tournament-ALL/    (the teams that match a name)
  vlr/event-<id>.html     https://www.vlr.gg/event/<id>/<name>   (events 2020-2026: each team with its picture and its players' flags)
  ensi/<game>_<slug>.html https://ensigame.com/teams/<game>/<slug>
  d2-teams.json           Valve: https://www.dota2.com/webapi/IDOTA2Teams/GetSingleTeamInfo/v001?team_id=<id>  {id: [name, tag, country, created, logo, -]}
  kpl/teams.json          Tencent's match lists of the KPL: {team id: [[name, icon, [years]], ...]}
  (no file)               https://github.com/lootmarket/esport-team-logos: "a singular resource of team logos for active, and retired esports teams";
                          read as a clone on 24 Dec 2026, each picture looked at by eye before its link was put into LOOT below
  checked.json            what "check" found: {link: {"code": .., "size": ..}}
The LoL Esports team list is the one scripts/data/rosters_lol_tier2.py keeps in its own cache.

Not used: Leaguepedia, Liquipedia and Fandom (they ask for no automated access), sites that refuse it (escharts, tips.gg, bo3.gg) or
whose robots.txt excludes us (loltv.gg, OpenDota). Teams that only those sites know keep the logo the game draws for them.
"""
import collections, glob, html, json, os, re, subprocess, sys, time, unicodedata, urllib.parse

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
REAL = os.path.join(ROOT, 'src/data/real')
if len(sys.argv) < 3 or sys.argv[1] not in ('write', 'check'):
    sys.exit(__doc__)
MODE, CACHE = sys.argv[1], sys.argv[2]


def norm(s):
    return re.sub(r'[^a-z0-9]', '', unicodedata.normalize('NFKD', str(s or '').lower()))


def load(name, other=None):
    p = os.path.join(CACHE, name)
    return json.load(open(p, encoding='utf-8')) if os.path.exists(p) else other


def page(name):
    p = os.path.join(CACHE, name)
    return open(p, encoding='utf-8', errors='replace').read() if os.path.exists(p) else ''


past = json.load(open(os.path.join(REAL, 'pastTeams.json'), encoding='utf-8'))['teams']
images = json.load(open(os.path.join(REAL, 'images.json'), encoding='utf-8'))
teams = images['teams']
checked = load('checked.json', {})
gone = {u for u, e in checked.items() if e['code'] != 200}
new = {}


def put(game, name, url, *more):
    """The first link that is known to work; nothing if the club has one."""
    key = f'{game}|{norm(name)}'
    for u in (url, *more):
        if u and u not in gone and key not in teams and key not in new and norm(name):
            new[key] = re.sub(r'^http://', 'https://', 'https:' + u if u.startswith('//') else u)


# ---------------------------------------------------------------- League of Legends: gol.gg, then LoL Esports
GOL = 'https://gol.gg/_img/teams_icon/'
# Names our list writes differently from gol.gg.
ALIAS = {'SuperMassive Esports': 'SuperMassive', 'FC Schalke 04 Esports': 'FC Schalke 04', 'Cherry Esports': 'Cherry Gaming', 'FC Nantes Esports': 'FC Nantes',
         'KIYF eSports Club': 'KIYF', 'Domino esports': 'Domino Esport', 'Barrage': 'Barrage Esports', 'OKSavingsBank BRION': 'OK BRION'}
# Another team of the same name, or a stand-in picture instead of a badge.
NOT_THEIRS = {norm(n) for n in ('InFamouS Esport', 'Maze', 'Enclave', 'Hyperion Esports', 'TITANS ESPORTS', 'Nexus Gaming', 'Senshi eSports', 'Team Legion', 'No Team', 'No Org')}
# The club's page shows a later badge, or its picture is gone: the one of another season.
SEASON = {'MAD Lions': 'mad-lions-2021.png', 'DAMWON Gaming': 'damwon-gaming-2018.png', 'NASR eSports Turkey': 'nasr-esports-turkey-2021.png', 'Sandbox Gaming': 'sandbox-gaming-2019.png',
          'Team Dynamics': 'team-dynamics-2019.png', 'mousesports': 'mousesports-2019.png', 'Team AURORA': 'team-aurora-2017.png', 'Wildcard Gaming': 'wildcard-gaming-2021.png',
          'Dominus Esports': 'dominus-esports-2019.png', 'DragonX': 'DRX-2020.png', 'eXtatus': 'extatus-2019.png', 'QLASH Forge': 'qlash-2019.png'}


def lol(listing):
    gol = collections.defaultdict(dict)  # name -> {id: [seasons]}
    for f in glob.glob(os.path.join(CACHE, 'gol/list-S*.html')):
        s = int(re.search(r'S(\d+)\.html', f)[1])
        for i, n in re.findall(r'team-stats/(\d+)/[^"\']*["\'][^>]*>([^<]{1,80})<', open(f, encoding='utf-8', errors='replace').read()):
            gol[norm(html.unescape(n))].setdefault(i, []).append(s)
    listed = json.load(open(listing, encoding='utf-8'))['data']['teams']
    use = collections.Counter(t['image'] for t in listed if t['image'])  # (one picture on many teams is a stand-in)
    riot = collections.defaultdict(list)
    for t in listed:
        if t['image'] and not re.search('tbd|placeholder', t['image'].lower()) and 'LOLESPORTSICON' not in t['image'] and use[t['image']] <= 3:
            riot[norm(t['name'])].append(t)
    for e in past['lol']:
        name, record = e[0], e[6] if len(e) > 6 and isinstance(e[6], str) else ''
        if norm(name) in NOT_THEIRS or (record and f'lol|{norm(record)}' in teams):
            continue
        links = [GOL + SEASON[name]] if name in SEASON else []
        key = next((k for k in (norm(name), norm(record), norm(ALIAS.get(name, ''))) if k and k in gol), None)
        if key:
            # The page of the team's own years, the latest of them.
            a, b = e[3] - 2010, e[4] - 2010
            best = max(gol[key].items(), key=lambda x: (any(a <= s <= b for s in x[1]), max([s for s in x[1] if a <= s <= b] or [-1]), max(x[1])))
            icon = re.search(r'_img/teams_icon/([^"\'>]+)', page(f'gol/team-{best[0]}.html'))
            if icon:
                links.append(GOL + urllib.parse.quote(html.unescape(icon[1])))
        for k in (norm(name), norm(record)):
            if k and riot.get(k):
                links.append(sorted(riot[k], key=lambda t: t.get('status') != 'active')[-1]['image'])
        if links:
            put('lol', name, *links)


# ---------------------------------------------------------------- VALORANT: vlr.gg
VLR = {'Ninjas In Pyjamas': 7391, 'Luminosity Gaming': 642}  # (more than one team of the name, or another spelling)


def vlr():
    names, flags = collections.defaultdict(list), {}
    picture = collections.defaultdict(collections.Counter)
    for f in glob.glob(os.path.join(CACHE, 'vlr/event-*.html')):
        for x in re.split(r'(?=<a class="wf-module-item event-team-name")', open(f, encoding='utf-8', errors='replace').read())[1:]:
            n = re.match(r'<a class="wf-module-item event-team-name" href="/team/(\d+)/[^"]*">\s*([^<]+?)\s*<', x[:6000])
            if not n:
                continue
            if n[1] not in names[norm(html.unescape(n[2]))]:
                names[norm(html.unescape(n[2]))].append(n[1])
            p = re.search(r'<img src="(//[^"]+)" class="event-team-players-mask-team"', x[:6000])
            if p and '/img/vlr/tmp/' not in p[1]:
                picture[int(n[1])][p[1]] += 1
    return names, lambda i: (picture[int(i)].most_common(1) or [[None]])[0][0]


# ---------------------------------------------------------------- ensigame.com (looked through by hand: only pages of the same club and time)
ENSI = {
    'lol': {'All Combo': 'all-combo-ac', 'BISONS ECLUB': 'bisons-eclub-bso', 'Cyber Wolves': 'cyber-wolves-cw', 'DG Esports': 'dg-esports-dge', 'For The Win': 'for-the-win-esports-2',
            'Isurus Estral': 'isurus-estral-ie', 'Ji Jie Hao': 'ji-jie-hao-jjh', 'Liga del Mal': 'liga-del-mal-ldm', 'Partizan Esports': 'partizan-esports-par', 'PCS Taran': 'pcs-taran-pcst',
            'Phlox Gaming': 'phlox-gaming-phg', 'Royal Club': 'royal-club', 'Spear Gaming': 'spear-gaming-spear-3', 'TWELVE': 'twelve-twelve', 'Unicorns of Love CIS': 'unicorns-of-love-cis-uol-cis'},
    'valorant': {'Apeks': 'apeks-apeks', 'ONSIDE GAMING': 'onside-gaming-osg-2', 'BESTIA': 'bestia-bestia-2', 'TALON': 'talon-esports-tln', 'Gentle Mates': 'gentle-mates-gc-gmgc', 'VARREL': 'varrel-vrl', 'LA MASIA': 'la-masia-msa'},
    'cs2': {'Apeks': 'apeks', 'AVANGAR': 'avangar-avangar', '00NATION': '00nation-00nation', 'Evil Geniuses': 'evil-geniuses-eg-2', 'Entropiq': 'entropiq-ent', 'Rebels': 'rebels-gaming-rebels',
            'Sprout': 'sprout-sprout', 'Outsiders': 'outsiders-outsiders-2', 'Gambit Esports': 'gambit-esports-gambit-2', 'Team LDLC': 'team-ldlc-com-ldlc', 'GenOne': 'genone-gone', 'Phantom': 'phantom-phantom',
            'BRUTE': 'brute', 'aimclub': 'aimclub-ac', 'Misa': 'misa-misa', 'SportsBetExpert': 'sportsbetexpert-sbe', 'Without a Roof': 'without-a-roof-war', 'LAG': 'lag-gaming-lag-2',
            'Overtake Sector': 'overtake-sector-os', 'regain': 'regain-regain', 'Bounty Hunters': 'bounty-hunters-bountyh', 'Turma do Pagode': 'turma-do-pagode-tdg', 'Procyon': 'procyon-procyon',
            'Isurus': 'isurus-gaming-isg-2', 'Abyssal': 'abyssal-abyssal', 'Ground Zero': 'ground-zero-au-gz-au', 'Rooster': 'rooster', 'Mindfreak': 'mindfreak-mindfreak', 'Kaleido': 'kaleido-gaming-kg', 'Just Swing': 'just-swing-js-2'},
    'dota2': {'Team Aster': 'team-aster-aster', 'PuckChamp': 'puckchamp-pchamp', 'Team Zero': 'team-zero-tz-2', 'Gambit Esports': 'gambit-esports-gambit-5'},
}
FOLDER = {'lol': 'lol', 'valorant': 'valorant', 'cs2': 'cs-2', 'dota2': 'dota-2'}


def ensi(page_name):
    h = page(f'ensi/{page_name}.html')
    m = re.search(r'property="og:image"\s+content="([^"]+)"', h) or re.search(r'content="([^"]+)"\s+property="og:image"', h)
    return html.unescape(m[1]) if m and '/storage/logos/' in m[1] else None


# ---------------------------------------------------------------- Dota 2: Valve's own pictures by team number
VALVE = {'EHOME': 4, 'Vici Gaming': 726228, 'Newbee': 1375614, 'Wings Gaming': 1836806, 'Mineski': 543897, 'Team Secret': 1838315, 'Alliance': 111474, 'Digital Chaos': 2512249, 'VGJ Storm': 5228654,
         'VGJ Thunder': 5027210, 'CDEC Gaming': 1520578, 'KEEN GAMING': 2626685, 'Ninjas in Pyjamas': 6214973, 'Chaos EC': 7203342, 'TSM': 8260983, 'mTw': 30, 'SG e-sports team': 3715574, 'Evil Geniuses': 39, 'PSG.LGD': 15}
# ---------------------------------------------------------------- Honor of Kings: the KPL's own pictures by team number
KPL = {'BA Black Pineapple': 10004, 'GK': 10016, 'KING-ZONE DragonX': 10011, 'Xiamen VG': 10020, 'XYG': 10036, 'ROX Phoenix': 10012, 'TOPM': 10019, 'MVP': 10013, 'MTG': 10032, 'ESC 729': 10025}
KPL_URL = 'https://res.edata.qq.com/sgame/static/images/team/%d.png'
# ---------------------------------------------------------------- Mobile Legends: the MPL Philippines' own pictures
MPL = {'AP BREN': 'apbren', 'Aurora Gaming': 'aurora-gaming', 'ONIC PH': 'onicph-bw', 'Smart Omega': 'smart', 'Team Falcons': 'falcon', 'Team Liquid PH': 'tlph', 'TNC Pro Team': 'tnc', 'Twisted Minds PH': 'twistedminds'}
# ---------------------------------------------------------------- the same organisation's badge in another game
SAME = {
    # (Sister teams, academies and sponsors' names that wore their club's badge.)
    'lol': {'SK Telecom T1 1': 'lol|sktelecomt1', 'KT Rolster Bullets': 'lol|ktrolster', 'KT Rolster Arrows': 'lol|ktrolster', 'NaJin Sword': 'lol|najinemfire', 'Samsung Ozone': 'lol|samsunggalaxy',
            'DWG KIA Challengers': 'lol|dwgkia', 'Fredit BRION Challengers': 'lol|freditbrion', 'Beşiktaş Oyun Hizmetleri': 'lol|besiktasesports', 'KaBuM! Orange': 'lol|kabumesports', 'Ozone Rampage': 'lol|rampage',
            'DetonatioN RabbitFive': 'lol|detonationfocusme', 'Dire Cubs': 'lol|direwolves', 'Wayi Spider China': 'lol|wayispider', 'UCAM Tokiers': 'lol|ucamesportsclub', 'UCAM Penguins': 'lol|ucamesportsclub',
            'Wizards e-Sports Club': 'lol|wizards', 'Hong Kong Attitude Mage': 'lol|hongkongattitude', 'Avant Garde Ascension': 'lol|avantgaming', 'Machi 17': 'lol|machiesports', 'MachiX': 'lol|machiesports',
            'Renegades: Banditos': 'lol|renegades', 'Leviatan Esports': 'lol|leviatan', 'Sharks Esports Team': 'cs2|sharks', 'DreamMax Esports': 'mlbb|dreammax', 'Arctic Gaming Mexico': 'lol|arcticgaming', 'Vici Potential Gaming': 'lol|vicigaming'},
    'mlbb': {'RSG SG': 'lol|resurgence', 'RSG MY': 'lol|resurgence', 'RSG PH': 'lol|resurgence', 'Resurgence': 'lol|resurgence', 'EVOS Legends': 'mlbb|evos', 'EVOS SG': 'mlbb|evos', 'EVOS GLORY': 'mlbb|evos',
             'Geek Fam MY': 'mlbb|geekfam', 'RRQ O2': 'mlbb|rrqhoshi', 'RRQ Akira': 'mlbb|rrqhoshi', 'Omega Esports': 'wildrift|omegaesports', 'Nexplay Esports': 'wildrift|nexplayesports', 'RED Canids': 'valorant|redcanids',
             'Malvinas Gaming': 'lol|malvinasgaming', 'Impunity KH': 'lol|impunity', 'Impunity SG': 'lol|impunity', 'LIQUID AURA': 'mlbb|teamliquidid', 'Liquid Echo': 'mlbb|teamliquidid'},
    'wildrift': {'FunPlus Phoenix': 'lol|funplusphoenix', 'KeepBest Gaming': 'valorant|keepbestgaming', 'J Team': 'lol|jteam', 'Weibo Gaming': 'lol|weibogaming', 'JD Gaming': 'lol|beijingjdgesports', 'Oh My God': 'lol|ohmygod',
                 'EDward Gaming': 'lol|edwardgaming', 'ThunderTalk Gaming': 'lol|thundertalkgaming', 'Royal Never Give Up': 'lol|royalnevergiveup', 'KT Rolster Y': 'lol|ktrolster', 'T1': 'lol|t1', 'Team Queso': 'lol|teamqueso',
                 'Rare Atom': 'lol|rareatom', 'Sengoku Gaming': 'lol|sengokugaming', 'Sentinels': 'valorant|sentinels', 'Kwangdong Freecs': 'lol|kwangdongfreecs', 'Leviatán': 'valorant|leviatan', 'Donuts USG': 'lol|unsoldstuffgaming',
                 'Liberty': 'lol|liberty', 'Furious Gaming': 'lol|furiousgaming', 'GODSENT': 'lol|godsent', 'Team Secret': 'dota2|teamsecret', 'Alliance': 'cs2|alliance', 'Natus Vincere': 'cs2|natusvincere'},
}
SAME_VLR = {('lol', 'Fenerbahçe Esports'): 5310, ('mlbb', 'Bren Esports'): 6389, ('mlbb', 'TODAK'): 879, ('mlbb', 'Sunsparks'): 3718, ('mlbb', 'ArkAngel'): 1934, ('wildrift', 'Keyd Stars'): 4894, ('wildrift', 'Immortals'): 103, ('cs2', 'Immortals'): 103}
SAME_ENSI = {'Execration': 'dota-2_execration-xctn', 'Cignal Ultra': 'dota-2_cignal-ultra', 'Blacklist International': 'dota-2_blacklist-international-blkintl', 'DreamMax': 'lol_dreammax-esport-dme', 'Vivo Keyd': 'lol_vivo-keyd-stars-vks'}


# ---------------------------------------------------------------- the public collection lootmarket/esport-team-logos on GitHub (its website serves the pictures)
# past team: <game folder>/<team folder>. Names found in another game's folder are the same organisation (same country, same years); a name
# that several teams had is left out (Maze, Nexus Gaming, Enclave, LIT, Infamous, ...).
LOOT_URL = 'https://lootmarket.github.io/esport-team-logos/%s/%s/%s-logo.png'
LL, ML, HK, WR = 'league-of-legends', 'mobile-legends-bang-bang', 'honor-of-kings', 'league-of-legends-wild-rift'
LOOT = {
    'lol': {**{n: f'{LL}/{f}' for n, f in {
        'Vorax': 'vorax', 'Brion Blade': 'brion-blade', 'hyFresh Blade': 'hyfresh-blade', 'Joy Dream': 'joy-dream', 'Last Kings': 'last-kings', 'Prodigy Esports': 'prodigy-esports',
        'Victory Song Gaming': 'victory-song-gaming', 'Winners': 'winners', 'ESC Shane': 'esc-shane', 'ESports Connected': 'esc-shane', 'Moss Seven Club': 'moss-seven-club', 'No Team': 'no-team',
        'Oh My Dream': 'oh-my-dream', 'OZ Gaming': 'oz-gaming', 'Pampas': 'pampas', 'Percent Esports': 'percent-esports', 'SinoDragon Gaming': 'sinodragon-gaming', 'Sky Gaming': 'sky-gaming',
        'Szata Maga': 'szata-maga', 'Tainted Minds': 'tainted-minds', 'Triumphant Song Gaming': 'triumphant-song-gaming', 'WarKidZ E-Sports': 'warkidz-e-sports', 'Aethra Esports': 'aethra-esports',
        'Asura': 'asura', 'Dead Rabbits Club': 'dead-rabbits-club', 'Demise': 'demise', 'Diablo Chairs': 'diablo-chairs', 'Greek Regenesis': 'greek-regenesis', 'Howling eSports': 'howling-esports',
        'Hybrid Esports': 'hybrid-esports', 'Just Toys Havoks': 'just-toys-havoks', 'Komil and Friends': 'komil-and-friends', 'Legend Dragon': 'legend-dragon', 'Neronity': 'neronity',
        'RIFT Esports': 'rift-esports', 'RunAway': 'runaway', 'Team Regicide': 'team-regicide', 'Tropa XV': 'tropa-xv', 'V Gaming Adonis': 'v-gaming-adonis', 'X7 Esports': 'x7-esports',
        'Young Glory': 'young-glory', 'Undead Gaming': 'undead', 'Cruzeiro eSports': 'cruzeiro', 'Nocturns Gaming': 'nocturns', 'PÊEK Gaming': 'peek', 'Raizen E-Sports': 'raizen',
        'WanZhen Esports Club': 'wanzhen', 'OverPower Esports': 'overpower', 'Bencheados': 'bancheados', 'Friends Forever Gaming': 'friends-forever-qtv-gaming', 'Future Perfect': 'future-perfect-blue',
        'Team Dignitas EU': 'dignitas',
        # (The sister teams of Shadow Corporation wore its badge.)
        **{f'Shadow {x}': 'shadow-battlica' for x in ('Battlica', 'EK', 'Corp', 'Anyche', 'Cool', 'Dawn', 'Deeplol', 'LCPMM')}}.items()},
        'Absolute Legends': 'csgo/absolute-legends', 'Absolute Legends NA': 'csgo/absolute-legends', 'Absolute Legends SG': 'csgo/absolute-legends', 'g3nerationX': 'csgo/g3nerationx',
        'Team Immunity': 'csgo/team-immunity', 'Athletico Esports': 'csgo/athletico-esports', 'Big Gods': 'csgo/big-gods', 'CAG OSAKA': 'rainbow-6/cag-osaka', 'Cream Esports': 'rainbow-6/cream-esports',
        'Gamers2': 'csgo/gamers2', 'JAYOB e-Sports': 'hots/jayob-e-sports', 'Melty eSport Club': 'csgo/melty-esport-club', 'Mindfreak eSports': 'csgo/mindfreak', 'Naguara Team': 'free-fire/naguara-team',
        'No Tenemos Nada': 'csgo/no-tenemos-nada', 'Noble Esports': 'csgo/noble-esports', 'Playing Ducks': 'csgo/playing-ducks', 'Polar Ace': 'csgo/polar-ace', 'Quantic Gaming': 'csgo/quantic-gaming',
        'Redemption eSports Porto Alegre': 'csgo/redemption-esports-porto-alegre', 'Team DeftFox': 'csgo/deftfox', 'Team Forge': 'csgo/team-forge', '2Kill Gaming': 'csgo/2kill-gaming', '3DMAX': 'csgo/3dmax',
        '3sUP Enterprises': 'csgo/3sup-enterprises', '4Kings': 'csgo/4kings', 'Ad Finem': 'dota-2/ad-finem', 'Astral Authority': 'hots/astral-authority', 'Baskonia eSports': 'csgo/baskonia-esports',
        'BuzzKill': 'csgo/buzzkill-esports', 'COGnitive Gaming': 'hots/cognitive-gaming', 'Denial eSports': 'csgo/denial-esports', 'Divine Vendetta': 'csgo/divine-vendetta', 'Epsilon Esports': 'csgo/epsilon-esports',
        'ESC Gaming': 'csgo/esc-gaming', 'Exalty': 'csgo/exalty', 'Fact Revolution': 'csgo/fact-revolution', 'Fire Dragoon Esports': 'csgo/fire-dragoon-e-sports', 'Force Of Nature': 'csgo/force-of-nature',
        'Fraternitas': 'csgo/fraternitas', 'G-Pride': 'dota-2/g-pride', 'GameTV': 'csgo/gametv', 'GF-Gaming': 'csgo/gf-gaming', 'Hawks': 'csgo/hawks', 'Imaginary Gaming': 'csgo/imaginary-gaming',
        'Kraken E-Sports': 'csgo/kraken', 'Majestic Lions': 'csgo/majestic-lions', 'myRevenge': 'hots/myrevenge', 'RCTIC eSports': 'csgo/rctic-esports', 'Seven Wars e-Sports': 'csgo/seven-wars-e-sports',
        'Stand Point Gaming': 'call-of-duty-mobile/stand-point', 'TCM Gaming': 'csgo/tcm-gaming', 'Team ALTERNATE': 'hots/team-alternate', 'Team CC': 'overwatch/team-cc', 'Team Exile5': 'csgo/team-exile5',
        'Team Infused': 'csgo/team-infused', 'Team Innova': 'csgo/team-innova', 'Team Lioncast': 'csgo/team-lioncast', 'UTM Esports': 'csgo/utm-esports', 'Valencia CF eSports': 'arena-of-valor/valencia-cf',
        'w7m esports': 'csgo/w7m-esports', 'Western Wolves': 'csgo/western-wolves'},
    'mlbb': {**{n: f'{ML}/{f}' for n, f in {
        'ECHO': 'echo', 'Burmese Ghouls': 'burmese-ghouls', 'NIP Flash': 'nip-flash', 'SeeYouSoon': 'see-you-soon', 'Nexplay EVOS': 'nexplay-evos', 'AURA Fire': 'aura-fire', 'Aura PH': 'aura-fire',
        'The Valley': 'the-valley', 'Burn x Flash': 'burn-x-flash', 'ALMGHTY': 'almghty', 'GX Squad': 'gx-squad', 'Occupy Thrones': 'occupy-thrones', 'Minana Evos': 'minana-evos', 'BIGETRON ALPHA': 'bigetron-alpha',
        'Bigetron Player Kill': 'bigetron-era', 'Team HAQ': 'haq', 'Orange Esports': 'orange', 'Falcon Esports': 'falcon', 'Rebellion Esports': 'rebellion', 'Unique Deus Vult': 'deus-vult',
        'S11 Gaming Argentina': 's11-argentina'}.items()}, 'Team NXL': 'csgo/team-nxl', 'Louvre Esports': 'valorant/louvre', 'Kingsmen': 'valorant/kingsmen'},
    'hok': {'QGhappy': f'{HK}/qghappy', 'TS': f'{HK}/ts-gaming', 'YTG': f'{HK}/ytg-gaming', 'Fire Leopard': f'{HK}/fire'},
    'wildrift': {'Rix.GG': f'{WR}/rix.gg', 'Buriram United Esports': f'{WR}/buriram-united', 'Omegha Esports': f'{WR}/omegha'},
    'dota2': {'Astralis': 'dota-2/astralis', 'Team Kinguin': 'dota-2/team-kinguin', 'Wind and Rain': 'dota-2/wind-and-rain', 'Longinus': 'dota-2/longiunus'},
    'valorant': {'KOI': 'valorant/koi'},
    'cs2': {'Team EnVyUs': 'csgo/team-envyus', 'SK Gaming': 'csgo/sk-gaming', 'Galorys': 'csgo/galorys', 'KZG': 'csgo/kzg'},
}


def write(listing):
    # (Clubs that wore the LoL Esports site's own icon for want of a badge.)
    for k in [k for k, v in teams.items() if 'LOLESPORTSICON' in v]:
        del teams[k]
    lol(listing)
    names, pic = vlr()
    rosters = json.load(open(os.path.join(REAL, 'rosters.json'), encoding='utf-8'))
    for n, i in VLR.items():
        put('valorant', n, pic(i))
    current = [t['name'] for t in rosters['teams'] if t['title_id'] == 'valorant']
    for n, record in [(e[0], e[6] if len(e) > 6 and isinstance(e[6], str) else '') for e in past['valorant']] + [(n, '') for n in current]:
        ids = names.get(norm(n)) or names.get(norm(record)) or []
        if ids and not (record and f'valorant|{norm(record)}' in teams):
            put('valorant', n, pic(ids[0]))
    for g, l in ENSI.items():
        for n, slug in l.items():
            put(g, n, ensi(f'{FOLDER[g]}_{slug}'))
    valve = load('d2-teams.json', {})
    for n, i in VALVE.items():
        put('dota2', n, f'https://steamcdn-a.akamaihd.net/apps/dota2/images/team_logos/{i}.png', (valve.get(str(i)) or [None] * 5)[4])
    for n, i in KPL.items():
        put('hok', n, KPL_URL % i)
    put('hok', 'BOA', ((load('kpl/teams.json', {}).get('10302') or [[None, None]])[-1])[1])
    put('wildrift', 'Nova Esports China', KPL_URL % 10026)
    for n, s in MPL.items():
        put('mlbb', n, f'https://ik.imagekit.io/nloe8dhf7w/mplph/s18/teams/{s}-400.webp')
    for (g, n), i in SAME_VLR.items():
        put(g, n, pic(i))
    for n, p in SAME_ENSI.items():
        put('mlbb', n, ensi(p))
    for g, l in SAME.items():
        for n, key in l.items():
            put(g, n, teams.get(key) or new.get(key))
    for g, l in LOOT.items():
        for n, where in l.items():
            folder, slug = where.split('/')
            put(g, n, LOOT_URL % (folder, slug, slug))
    teams.update(new)
    images['sources']['pastteams'] = "Past teams' logos (and current clubs that had none): gol.gg and LoL Esports (LoL), vlr.gg (VALORANT), Valve (Dota 2), KPL and MPL Philippines (HoK, MLBB), ensigame.com, the public collection lootmarket/esport-team-logos; the same organisation's logo of another game where it played several"
    with open(os.path.join(REAL, 'images.json.new'), 'w', encoding='utf-8') as f:
        json.dump(images, f, ensure_ascii=False, separators=(',', ':'))
    os.replace(os.path.join(REAL, 'images.json.new'), os.path.join(REAL, 'images.json'))
    print('added', len(new), dict(collections.Counter(k.split('|')[0] for k in new)))
    for g, l in past.items():
        without = [e[0] for e in l if f'{g}|{norm(e[0])}' not in teams and not (len(e) > 6 and isinstance(e[6], str) and f'{g}|{norm(e[6])}' in teams)]
        print(f'{g}: {len(l) - len(without)} of {len(l)} past teams have their real logo')


# Links that were in images.json before and lead to the picture hosts of sites that ask for no automated requests: never loaded here.
NOT_ASKED = ('liquipedia.net', 'nocookie.net', 'fandom.com', 'bo3.gg', 'wikimedia.org', 'wikipedia.org')


def check():
    keys = {f'{g}|{norm(e[0])}' for g, l in past.items() for e in l}
    last = {}
    for u in dict.fromkeys(u for k, u in teams.items() if k in keys):
        if checked.get(u, {}).get('code') in (200, 404):
            continue
        host = urllib.parse.urlparse(u).netloc
        if host.endswith(NOT_ASKED):
            continue
        time.sleep(max(0.0, last.get(host, 0) + 1.3 - time.time()))
        r = subprocess.run(['curl', '-sS', '-L', '--max-time', '25', '-A', 'offline-roster-snapshot/1.0', '-o', os.devnull, '-w', '%{http_code} %{size_download}', u], capture_output=True, text=True)
        last[host] = time.time()
        code, size = (r.stdout.split() + ['0', '0'])[:2]
        checked[u] = {'code': int(code), 'size': int(size)}
        json.dump(checked, open(os.path.join(CACHE, 'checked.json'), 'w'))
        if code in ('403', '429', '503'):
            sys.exit(f'{host} answered {code}: stopped')
    print('links checked:', len(checked), 'not there:', [u for u, e in checked.items() if e['code'] != 200])


write(sys.argv[3]) if MODE == 'write' else check()

#!/usr/bin/env python3
"""
Picture links for the national and regional leagues added on 22 Dec 2026 (development-time only; only LINKS go into
src/data/real/images.json, nothing is copied; links of other clubs and players stay as they are).

  python3 -I scripts/data/lower_league_pictures.py <LoL cache> <VALORANT cache>

It reads the pages the roster scripts have cached and makes no request of its own:
  - LoL (scripts/data/rosters_lol_tier2.py): team logos and player photos of the LoL Esports team list
  - VALORANT (scripts/data/rosters_val_challengers.py): team logos and player photos of the vlr.gg team pages, league
    logos of the vlr.gg event pages
"""
import glob, html, json, os, re, sys, unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
REAL = os.path.join(ROOT, 'src/data/real')
if len(sys.argv) < 3 or sys.argv[1].startswith('-'):
    sys.exit(__doc__)
LOL, VAL = sys.argv[1], sys.argv[2]


def norm(s):
    return re.sub(r'[^a-z0-9]', '', unicodedata.normalize('NFKD', str(s or '').lower()))


# LoL Esports gives players without a photo a dark silhouette under many names. They have no picture (the game draws them a face).
STAND_IN = re.compile('|'.join([r'placeholder|silhouette|silhueta|[/_]download\.png|NoPlayer|darkimage|_Dammy\.|NeutralPortrait'] +
                               [re.escape(l.strip()) for l in open(os.path.join(ROOT, 'scripts/data/stand_ins.txt'), encoding='utf-8') if l.strip() and l[0] != '#']), re.I)


def https(u):
    u = 'https:' + u if u.startswith('//') else u
    return re.sub(r'^http://', 'https://', u)


rosters = json.load(open(os.path.join(REAL, 'rosters.json'), encoding='utf-8'))
images = json.load(open(os.path.join(REAL, 'images.json'), encoding='utf-8'))
added = {'teams': 0, 'players': 0, 'leagues': 0, 'replaced': 0}


def put(group, key, url, own=False):
    """[own]: the player's own photo from their club's page. It replaces a link found by the handle alone (a namesake's)."""
    if not url or not key.split('|')[1] or re.search(r'default|/vlr/tmp|/img/base', url, re.I) or STAND_IN.search(url):
        return
    if key not in images[group]:
        added[group] += 1
    elif not own or images[group][key] == https(url):
        return
    else:
        added['replaced'] += 1
    images[group][key] = https(url)


tier2 = {l['league_id']: l for l in rosters['leagues'] if l.get('tier') == 2}
teams = [t for t in rosters['teams'] if t['league_id'] in tier2]

# LoL: the gateway's team list (cached by its request's hash).
listed = []
for f in glob.glob(os.path.join(LOL, '*')):
    try:
        j = json.load(open(f, encoding='utf-8'))
    except (ValueError, UnicodeDecodeError, IsADirectoryError):
        continue
    if isinstance(j, dict) and isinstance((j.get('data') or {}), dict) and 'teams' in (j.get('data') or {}):
        listed = j['data']['teams']
        break
by = {}
for t in listed:
    by.setdefault(norm(t['name']), t)
for t in teams:
    if t['title_id'] != 'lol':
        continue
    g = by.get(norm(t['name'])) or by.get(norm(t['name']).replace('esports', 'eports'))
    if not g:
        continue
    put('teams', f"lol|{norm(t['name'])}", g.get('image'))
    for r in t['roster']:
        p = next((x for x in g.get('players', []) if norm(x['summonerName']) == norm(r['handle'])), None)
        if p:
            put('players', f"lol|{norm(r['handle'])}", p.get('image'), own=True)

# VALORANT: team pages (logo, a photo beside each name) and event pages (the league's logo).
for t in teams:
    if t['title_id'] != 'valorant':
        continue
    f = os.path.join(VAL, re.sub(r'[^A-Za-z0-9]+', '_', t['source_url'].split('vlr.gg')[1]).strip('_') + '.html')
    if not os.path.exists(f):
        continue
    h = open(f, encoding='utf-8').read()
    m = re.search(r'<img src="(//owcdn\.net/img/[^"]+)" alt="[^"]*team logo">', h)
    if m:
        put('teams', f"valorant|{norm(t['name'])}", m[1])
    for it in h.split('class="team-roster-item"')[1:]:
        a = re.search(r'team-roster-item-name-alias">(.*?)</div>', it, re.S)
        handle = html.unescape(re.sub(r'<[^>]+>', '', a[1])).strip() if a else ''
        photo = re.search(r'<img src="(//owcdn\.net/img/[^"]+)"', it)
        if photo and any(norm(r['handle']) == norm(handle) for r in t['roster']):
            put('players', f"valorant|{norm(handle)}", photo[1], own=True)
for l in tier2.values():
    m = re.search(r'/event/(\d+)', l.get('source_url') or '')
    f = os.path.join(VAL, f'event_{m[1]}.html') if m and l['title_id'] == 'valorant' else ''
    if f and os.path.exists(f):
        logo = re.search(r'<img src="(//owcdn\.net/img/[^"]+)" alt="[^"]*"', open(f, encoding='utf-8').read())
        if logo:
            put('leagues', f"valorant|{norm(l['name'])}", logo[1])

json.dump(images, open(os.path.join(REAL, 'images.json'), 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print('added', added)
for g in ('teams', 'players', 'leagues'):
    print(g, len(images[g]))
print('second-tier clubs without a logo:', [t['name'] for t in teams if f"{t['title_id']}|{norm(t['name'])}" not in images['teams']])
print('leagues without a logo:', [l['name'] for l in tier2.values() if f"{l['title_id']}|{norm(l['name'])}" not in images['leagues'] and f"{l['title_id']}|{norm(l['short'])}" not in images['leagues']])

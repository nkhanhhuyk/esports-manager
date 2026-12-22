#!/usr/bin/env python3
"""
Counter-Strike 2: regional second-tier leagues below the three top ones, for the offline roster snapshot
(development-time only).

  python3 -I scripts/data/rosters_cs2_regional.py <clone of ValveSoftware/counter-strike_regional_standings>
    -> merges into src/data/real/rosters.json (every other league and game stays as it is)

Source: Valve's public regional standings of the day the three top leagues were taken from (rank, points and the five
players of every roster). The standings know three regions only, so the country of a club and its league below are set
here by hand, from the known nationalities of its players (src/data/real/playerFacts.json), the organisation's home and
the opponents in its match list; clubs whose home was not clear are left out. The clubs that stay in the three top
leagues get their home country too (HOME): it says which league they drop to when they go down. The leagues are the game's own (no such
national leagues exist), the clubs and rosters are real. A nationality that is not known is marked as an estimate.
The script makes no request of its own.
"""
import json, os, re, sys, unicodedata
from datetime import datetime, timezone

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
REAL = os.path.join(ROOT, 'src/data/real')
if len(sys.argv) < 2 or sys.argv[1].startswith('-'):
    sys.exit(__doc__)
REPO = sys.argv[1]
SRC = 'https://github.com/ValveSoftware/counter-strike_regional_standings/blob/main/live'

EU, AM, AP = 'cs2-vrs-europe', 'cs2-vrs-americas', 'cs2-vrs-asia'
# id, name, short, region, upper league, standings file, clubs: name in the standings -> country (None: from its players).
LEAGUES = [
    ('cs2-nordic', 'CS2 Nordic League', 'CS NOR', 'EUW', EU, 'europe', {
        'Ninjas in Pyjamas': 'SE', 'HEROIC': 'NO', '100 Thieves': 'DK', 'Alliance': 'SE', 'Metizport': 'SE', 'EYEBALLERS': 'SE',
        'ENCE': 'FI', 'Johnny Speeds': 'SE'}),
    ('cs2-weu', 'CS2 Western Europe League', 'CS WEU', 'EUW', EU, 'europe', {
        'FaZe': None, 'BIG': 'DE', 'fnatic': 'GB', 'GamerLegion': 'DE', 'Luminosity': None, 'Envy': 'FR', 'FOKUS': 'DE',
        'Iberian Soul': 'ES', 'SAW': 'PT', 'GenOne': 'FR'}),
    ('cs2-ceu', 'CS2 Central Europe League', 'CS CEU', 'EUE', EU, 'europe', {
        'SINNERS': 'CZ', 'Betclic': 'PL', 'Phantom': 'PL', 'UNiTY': 'CZ', 'Nexus': 'RO', 'BRUTE': 'CZ', 'Acend': 'BG', 'aimclub': 'RO'}),
    ('cs2-eeu', 'CS2 Eastern Europe League', 'CS EEU', 'CIS', EU, 'europe', {
        'PARIVISION': 'RU', 'HOTU': 'RU', 'B8': 'UA', 'Inner Circle': 'UA', 'Virtus.pro': 'RU', 'K27': 'RU', 'Nemesis': 'RU',
        'magic': 'RU', 'PRIVATE': 'RU', 'Nuclear TigeRES': 'RU'}),
    ('cs2-mena', 'CS2 Türkiye & Middle East League', 'CS MENA', 'MENA', EU, 'europe', {
        'Eternal Fire': 'TR', 'BBL': 'TR', 'Sangal': 'TR', 'JiJieHao': None, 'Fire Flux': 'TR', 'Misa': 'TR'}),
    ('cs2-na', 'CS2 North America League', 'CS NA', 'NA', AM, 'americas', {
        'SportsBetExpert': 'US', 'Voca': 'US', 'Without a Roof': 'US', 'LAG': 'US', 'Marsborne': 'US', 'Overtake Sector': 'US',
        'regain': 'US', 'Desi Boyz': 'US'}),
    ('cs2-br', 'CS2 Brazil League', 'CS BR', 'BR', AM, 'americas', {
        'Fluxo': 'BR', 'BARCA': 'BR', 'Galorys': 'BR', 'Bounty Hunters': 'BR', 'Turma do Pagode': 'BR', 'Procyon': 'BR',
        'Tropa do KinGui': 'BR', 'Low Cortisol BR': 'BR'}),
    ('cs2-latam', 'CS2 Latin America League', 'CS LAT', 'AMER-LATN.LATS', AM, 'americas', {'ShindeN': 'AR', 'Isurus': 'AR'}),
    ('cs2-oce', 'CS2 Oceania League', 'CS OCE', 'OCE', AP, 'asia', {
        'Abyssal': 'AU', 'Off Chops': 'AU', 'Ground Zero': 'AU', 'Rooster': 'AU', 'KZG': 'AU', 'Mindfreak': 'AU', 'MARKandLARRY': 'AU'}),
    ('cs2-eas', 'CS2 East Asia League', 'CS EAS', 'APN-CN.KR.JP.PCS', AP, 'asia', {'Rare Atom': 'CN', 'Kaleido': 'CN', 'Just Swing': 'CN'}),
]
# A league of a few countries: the others of its region play in the region's other league; Mongolia (in the game's CIS
# region) plays in Asia, as in the standings.
SHARED = {'cs2-nordic': 'DK SE NO FI IS', 'cs2-eas': 'CN KR JP TW HK MO MN'}
# Organisations from another country than the club's own home here (their line-ups are European).
ORG = {'100 Thieves': 'US', 'FaZe': 'US', 'Luminosity': 'CA'}
# Homes of the clubs that stay in the top leagues: the organisation's, or its players' where the organisation has none of its own.
HOME = {
    'MOUZ': 'DE', 'Vitality': 'FR', 'Aurora': 'TR', 'Spirit': 'RU', 'BETBOOM': 'RU', 'Falcons': 'SA', 'FUT': 'TR', 'Nemiga': 'BY', 'G2': 'DE',
    '1win': 'RU', 'Natus Vincere': 'UA', 'Astralis': 'DK',
    'FURIA': 'BR', 'Legacy': 'BR', 'MIBR': 'BR', 'Liquid': 'US', '9z': 'AR', 'M80': 'US', 'DENDELE': 'BR', 'Imperial': 'BR', 'Wildcard': 'US',
    'NRG': 'US', 'BESTIA': 'AR', 'paiN': 'BR',
    'The MongolZ': 'MN', 'BC.Game': 'MN', 'FlyQuest': 'AU', 'Chinggis Warriors': 'MN', 'Lynn Vision': 'CN', 'TYLOO': 'CN', '5star': 'MN',
    'NEXVOID': 'MN', 'Alter Ego': 'ID', 'The Huns': 'MN',
}


def norm(s):
    return re.sub(r'[^a-z0-9]', '', unicodedata.normalize('NFKD', str(s or '').lower()))


def slug(s):
    s = ''.join(c for c in unicodedata.normalize('NFKD', s.lower()) if not unicodedata.combining(c))
    return re.sub(r'[^a-z0-9]+', '-', s).strip('-')


path = os.path.join(REAL, 'rosters.json')
data = json.load(open(path, encoding='utf-8'))
facts = json.load(open(os.path.join(REAL, 'playerFacts.json'), encoding='utf-8'))['players']
day = next(l['season'] for l in data['leagues'] if l['league_id'] == EU).replace('as of ', '')
stamp = day.replace('-', '_')

rows = []
for area in ('europe', 'americas', 'asia'):
    f = f'standings_{area}_{stamp}.md'
    for line in open(os.path.join(REPO, 'live', day[:4], f), encoding='utf-8'):
        if re.match(r'^\|\s*\d+\s*\|', line):
            c = [x.strip() for x in line.split('|')]
            rows.append({'area': area, 'file': f, 'rank': int(c[1]), 'points': int(c[2]), 'name': c[3], 'roster': [x.strip() for x in c[4].split(',') if x.strip()]})
rows.sort(key=lambda r: (-r['points'], r['area'], r['rank']))

ids = {l[0] for l in LEAGUES}
data['leagues'] = [l for l in data['leagues'] if l['league_id'] not in ids]
# A second run starts from the snapshot of the three top leagues again.
data['teams'] = [t for t in data['teams'] if not (t['title_id'] == 'cs2' and t['league_id'] in ids and not t.get('from_top'))]
for t in data['teams']:
    if t.pop('from_top', None):
        t['league_id'] = EU
at_top = {(t['league_id'], norm(t['name'])): t for t in data['teams'] if t['title_id'] == 'cs2'}
wanted = {}
for lid, name, short, region, upper, area, clubs in LEAGUES:
    for club in clubs:
        wanted[(area, norm(club))] = (lid, club)
staying = [t for (lid, n), t in at_top.items() if (lid.replace('cs2-vrs-', ''), n) not in wanted]
taken = {norm(p['handle']): t['name'] for t in staying for p in t['roster']}

now = datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%S.000Z')
league_at = {l[0]: l for l in LEAGUES}
done, found = {}, set()
for r in rows:
    key = (r['area'], norm(r['name']))
    if key not in wanted or key in found:
        continue
    found.add(key)
    lid, club = wanted[key]
    _, _, _, region, upper, _, clubs = league_at[lid]
    country = clubs[club]
    twice = [h for h in r['roster'] if norm(h) in taken]
    if twice or len(r['roster']) < 5:
        sys.exit(f"{club}: {len(r['roster'])} players, also elsewhere: {[(h, taken[norm(h)]) for h in twice]}")
    for h in r['roster']:
        taken[norm(h)] = club
    old = at_top.get((f"cs2-vrs-{r['area']}", norm(club)))
    if old:
        if [norm(p['handle']) for p in old['roster']] != [norm(h) for h in r['roster']]:
            sys.exit(f'{club}: another roster in rosters.json than in the standings of {day}')
        old.update(league_id=lid, country=ORG.get(club, country), home_country=country, from_top=True)
    else:
        data['teams'].append({
            'team_id': f'cs2-{slug(club)}', 'title_id': 'cs2', 'league_id': lid, 'name': club,
            'short': club.upper() if len(club) <= 5 else re.sub(r'[^A-Za-z0-9]', '', club)[:4].upper(), 'org': club, 'country': ORG.get(club, country), 'home_country': country,
            'region': region, 'vrs_rank': r['rank'], 'vrs_points': r['points'], 'source_url': f"{SRC}/{day[:4]}/{r['file']}", 'collected_at': now,
            'roster': [{'handle': h, 'real_name': None, 'nationality': None,
                        'nationality_estimate': None if (facts.get(f'cs2|{norm(h)}') or {}).get('countryCode', 'Unknown') != 'Unknown' else country,
                        'role': None, 'role_source': None, 'status': 'player', 'starter': True} for h in r['roster']]})
    done.setdefault(lid, []).append(f"{club} {r['points']}")
missing = [c for k, (l, c) in wanted.items() if k not in found]
if missing:
    sys.exit(f'not in the standings: {missing}')
homes = {norm(k): v for k, v in HOME.items()}
for t in staying:
    if norm(t['name']) not in homes:
        sys.exit(f"{t['name']}: no home country in HOME")
    t['home_country'] = homes.pop(norm(t['name']))
if homes:
    sys.exit(f'in HOME but not in a top league: {homes}')
for lid, name, short, region, upper, area, clubs in LEAGUES:
    data['leagues'].append({'league_id': lid, 'title_id': 'cs2', 'name': name, 'short': short, 'region': region, 'tier': 2, 'upper': upper,
                            **({'country': SHARED[lid]} if lid in SHARED else {}), 'real_league': False, 'season': f'as of {day}', 'source_url': f"{SRC}/{day[:4]}/standings_{area}_{stamp}.md"})

shorts = {}
for t in data['teams']:
    if t['title_id'] == 'cs2':
        shorts.setdefault(t['short'], []).append(t['name'])
print('same short name:', {k: v for k, v in shorts.items() if len(v) > 1})
tmp = path + '.new'
with open(tmp, 'w', encoding='utf-8') as f:
    json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
os.replace(tmp, path)
for lid, clubs in done.items():
    print(f'{league_at[lid][1]} ({len(clubs)}): ' + ', '.join(clubs))
print('top leagues:', {l: sum(1 for t in data['teams'] if t['league_id'] == l) for l in (EU, AM, AP)}, '· CS2 clubs', sum(1 for t in data['teams'] if t['title_id'] == 'cs2'))

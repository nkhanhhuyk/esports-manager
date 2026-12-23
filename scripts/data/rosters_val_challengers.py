#!/usr/bin/env python3
"""
VALORANT Challengers: the national leagues below the VCT, for the offline roster snapshot (development-time only).

  python3 -I scripts/data/rosters_val_challengers.py <cache dir> [--events]      (--events: only list each league's teams)
    -> merges into src/data/real/rosters.json (second-tier leagues; the VCT leagues and every other game stay as they are)

Source: vlr.gg event pages (a league's teams in the order of their final placement), team pages (rosters, flags) and
player pages (positions ESTIMATED from the agents a player has played; agent roles: src/data/real/characters.json).
Pages are cached; at least a second between requests; the first HTTP 429 ends the run (start it again later: the cache
keeps what is there).
"""
import html, json, os, re, sys, time, unicodedata, urllib.error, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, 'src/data/real/rosters.json')
VLR = 'https://www.vlr.gg'
UA = 'offline-roster-snapshot/1.0'
PER_LEAGUE = 8

# id, name, short, region, country, upper league, vlr.gg event ids (the season's last stage first; earlier stages add teams).
LEAGUES = [
    ('val-na', 'Challengers North America', 'VCL NA', 'NA', 'US', 'vct-americas', [2858, 2857, 2783]),
    ('val-latn', 'Challengers LATAM North', 'VCL LAN', 'LATN', None, 'vct-americas', [2779, 2777, 2919]),
    ('val-lats', 'Challengers LATAM South', 'VCL LAS', 'LATS', None, 'vct-americas', [2780, 2778, 2920]),
    ('val-br', 'Challengers Brazil', 'VCL BR', 'BR', 'BR', 'vct-americas', [2962, 2787]),
    ('val-fr', 'Challengers France', 'VCL FR', 'EUW', 'FR', 'vct-emea', [2842, 2803]),
    ('val-es', 'Challengers Spain', 'VCL ES', 'EUW', 'ES', 'vct-emea', [2921, 2865, 2792]),
    ('val-dach', 'Challengers DACH', 'VCL DACH', 'EUW', 'DE', 'vct-emea', [2908, 2781]),
    ('val-ne', 'Challengers NORTH//EAST', 'VCL N//E', 'EUE', None, 'vct-emea', [2884, 2834, 2791]),
    ('val-tr', 'Challengers Türkiye', 'VCL TR', 'MENA', 'TR', 'vct-emea', [2907, 2801]),
    ('val-mena', 'Challengers MENA', 'VCL MENA', 'MENA', None, 'vct-emea', [2922, 2923, 2800, 2799]),
    ('val-kr', 'Challengers Korea', 'VCL KR', 'KR', 'KR', 'vct-pacific', [2973, 2830]),
    ('val-jp', 'Challengers Japan', 'VCL JP', 'JP', 'JP', 'vct-pacific', [2974, 2847]),
    ('val-sea', 'Challengers Southeast Asia', 'VCL SEA', 'APS-VN.TH.ID.PH.MYSG.OCE', None, 'vct-pacific', [2825, 2823]),
    ('val-sa', 'Challengers South Asia', 'VCL SA', 'SA', None, 'vct-pacific', [2968, 2880]),
    ('val-cn', 'VALORANT China National League', 'VCL CN', 'CN', 'CN', 'vct-china', [2934]),
]

if len(sys.argv) < 2 or sys.argv[1].startswith('-'):
    sys.exit(__doc__)
cache = sys.argv[1]
only_events = '--events' in sys.argv[2:]
os.makedirs(cache, exist_ok=True)
last = [0.0]
stats = {'fetched': 0, 'cached': 0}


def get(path):
    p = os.path.join(cache, re.sub(r'[^A-Za-z0-9]+', '_', path).strip('_') + '.html')
    if os.path.exists(p):
        stats['cached'] += 1
        return open(p, encoding='utf-8').read()
    wait = 1.0 - (time.time() - last[0])
    if wait > 0:
        time.sleep(wait)
    for k in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(VLR + path, headers={'User-Agent': UA}), timeout=40) as r:
                s = r.read().decode('utf-8', 'replace')
            break
        except urllib.error.HTTPError as e:
            if e.code == 429:
                sys.exit('HTTP 429: stopped; run again later')
            if e.code == 404:
                s = ''
                break
            if k == 2:
                raise
        except (urllib.error.URLError, TimeoutError, ConnectionError):
            if k == 2:
                raise
        time.sleep(3 * (k + 1))
    last[0] = time.time()
    stats['fetched'] += 1
    with open(p, 'w', encoding='utf-8') as f:
        f.write(s)
    return s


def text(s):
    return re.sub(r'\s+', ' ', html.unescape(re.sub(r'<[^>]+>', '', s))).strip()


def slug(s):
    s = ''.join(c for c in unicodedata.normalize('NFKD', s.lower()) if not unicodedata.combining(c))
    return re.sub(r'[^a-z0-9]+', '-', s).strip('-')


def event_teams(eid):
    """An event's teams: by final placement (its prize table), then the others it lists."""
    s = get(f'/event/{eid}')
    title = text((re.search(r'<title>(.*?)</title>', s, re.S) or [None, ''])[1])
    order = []
    i = s.find('Prize Distribution')
    part = s[i:] if i >= 0 else ''
    for m in re.finditer(r'href="(/team/\d+/[^"]+)"', part):
        if m[1] not in order:
            order.append(m[1])
    for m in re.finditer(r'class="event-team-name" href="(/team/\d+/[^"]+)"', s):
        if m[1] not in order:
            order.append(m[1])
    for m in re.finditer(r'href="(/team/\d+/[^"]+)"', s):
        if m[1] not in order:
            order.append(m[1])
    return title, order


def initials(club):
    """A short name for a club the source gives no tag: "Team Spire" is SPIRE, not TEAM."""
    club = re.sub(r'(?i)^(team|the) ', '', club)
    return club if len(club) <= 5 else club[:4]


if only_events:
    for lid, name, short, region, cc, upper, events in LEAGUES:
        for e in events:
            title, ts = event_teams(e)
            print(f'{lid:9} {e} {len(ts):2} teams  {title[:80]}')
            print('          ', ', '.join(t.split('/')[-1] for t in ts))
    print(stats)
    sys.exit(0)

chars = json.load(open(os.path.join(ROOT, 'src/data/real/characters.json'), encoding='utf-8'))['titles']['valorant']['characters']
agent_role = {re.sub(r'[^a-z0-9]', '', c['name'].lower()): c['classes'][0].lower() for c in chars}


def role_of(link):
    """A player's position from the agents played: one class at 55 % or more, else flex; nothing under four maps."""
    for span in ('all',):
        s = get(f'{link}?timespan={span}')
        i = s.find('Agents')
        a, b = (s.find('<table', i), s.find('</table>', i)) if i >= 0 else (-1, -1)
        by, total = {}, 0
        for row in (s[a:b].split('<tr')[2:] if a >= 0 else []):
            ag = re.search(r'agents/([a-z0-9]+)\.png', row)
            n = re.search(r'\((\d+)\)', row)
            r = agent_role.get(ag[1]) if ag else None
            if not r or not n:
                continue
            by[r] = by.get(r, 0) + int(n[1])
            total += int(n[1])
        if total >= 4:
            top, k = max(by.items(), key=lambda x: x[1])
            share = k / total
            return (top if share >= 0.55 else 'flex'), round(share, 2)
    return None, None


mine = {l[0] for l in LEAGUES}
val = [t for t in json.load(open(OUT, encoding='utf-8'))['teams'] if t['title_id'] == 'valorant' and t['league_id'] not in mine]
new_leagues, new_teams = [], []


SECOND = re.compile(r'\s+(Global Academy|Academy|Junior|Juniors|Black|Passion|SPARK)$', re.I)


def academy_of(name):
    """The club a second team belongs to, when that club plays in the VCT ("T1 Academy", "Natus Vincere Junior")."""
    base = SECOND.sub('', name)
    if base == name:
        return None
    return next((t['name'] for t in val if slug(t['name']).replace('-esports', '') == slug(base).replace('-esports', '')), None)


def org_of(name):
    """The organisation: a second team whose club has no VCT team ("FURIA Academy") still belongs to its club."""
    return name if academy_of(name) else SECOND.sub('', name)


seen = {r['handle'].lower() for t in val for r in t['roster'] if r['status'] == 'player'}
urls = {t['source_url'].split('/team/')[1].split('/')[0] for t in val if '/team/' in t['source_url']}
names = {t['name'].lower() for t in val}
now = time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime())
for lid, name, short, region, cc, upper, events in LEAGUES:
    order = []
    for e in events:
        for t in event_teams(e)[1]:
            if t not in order and t.split('/')[2] not in urls:
                order.append(t)
    rows, thin = [], []
    for path in order:
        if len(rows) >= PER_LEAGUE:
            break
        h = get(path)
        m = re.search(r'<h1 class="wf-title"[^>]*>(.*?)</h1>', h, re.S)
        tname = text(m[1]) if m else path.split('/')[-1]
        m = re.search(r'class="[^"]*team-header-tag"[^>]*>([^<]*)<', h)
        tag = text(m[1]) if m else ''
        m = re.search(r'team-header-country">\s*<i class="flag mod-([a-z]{2})"', h)
        country = m[1].upper() if m else None
        roster = []
        for it in h.split('class="team-roster-item"')[1:]:
            m = re.search(r'team-roster-item-name-alias">(.*?)</div>', it, re.S)
            handle = text(m[1]) if m else ''
            if not handle:
                continue
            m = re.search(r'flag mod-([a-z]{2})', it)
            flag = m[1].upper() if m else None
            m = re.search(r'team-roster-item-name-real">(.*?)</div>', it, re.S)
            real = text(m[1]) if m else ''
            m = re.search(r'team-roster-item-name-role">(.*?)</div>', it, re.S)
            label = text(m[1]).lower() if m else ''
            if re.search(r'coach|manager|analyst|performance|director|ceo|owner|founder|scout', label):
                roster.append({'handle': handle, 'real_name': real or None, 'nationality': flag, 'role': 'head-coach' if 'head coach' in label else 'coach' if 'coach' in label else 'staff', 'status': 'staff', 'role_text': label})
                continue
            if re.search(r'inactive|stand-?in', label):
                continue
            if any(r['handle'].lower() == handle.lower() for r in roster):
                continue  # listed twice on the page
            if handle.lower() in seen:
                print(f'  {tname}: {handle} is on another roster already')
                continue
            m = re.search(r'href="(/player/\d+/[^"]+)"', it)
            role, share = role_of(m[1]) if m else (None, None)
            roster.append({'handle': handle, 'real_name': real or None, 'nationality': flag, 'role': role, 'role_source': 'estimate: agents played (all time)' if role else None, 'role_share': share, 'status': 'player', 'starter': not re.search(r'\bsub', label), 'role_text': label or None})
        players = [r for r in roster if r['status'] == 'player']
        # Off-season rosters can be incomplete: teams with three or more listed players come first, then those with one or
        # two (the game completes a lineup with real free agents); a team that lists nobody is left out (status unknown).
        if not players or tname.lower() in names:
            print(f'  skipped {tname}: {len(players)} players listed')
            continue
        names.add(tname.lower())
        seen.update(r['handle'].lower() for r in players)
        (rows if len(players) >= 3 else thin).append({'team_id': f'valorant-{slug(tname)}', 'title_id': 'valorant', 'league_id': lid, 'name': tname, 'short': (tag or initials(tname)).upper(), 'org': org_of(tname),
                     'country': country or cc, 'region': region, 'source_url': VLR + path, 'collected_at': now, 'roster': roster})
        if academy_of(tname):
            (rows if len(players) >= 3 else thin)[-1]['academy_of'] = academy_of(tname)
    rows = (rows + thin)[:PER_LEAGUE]
    # The strength order: the place in the league's last stage (best first).
    for i, r in enumerate(rows):
        r['place'] = i + 1
    # The game completes a league of three to five real teams with generated ones (at least six clubs a league).
    if len(rows) < 3:
        print(f'{lid}: only {len(rows)} teams with a roster, league left out')
        continue
    new_leagues.append({k: v for k, v in {'league_id': lid, 'title_id': 'valorant', 'name': name, 'short': short, 'region': region, 'tier': 2, 'upper': upper, 'season': 'Challengers 2026', 'source_url': f'{VLR}/event/{events[0]}', 'country': cc}.items() if v is not None})
    new_teams.extend(rows)
    print(f"{lid:9} {len(rows)} teams, {sum(len([r for r in t['roster'] if r['status'] == 'player']) for t in rows)} players: " + ', '.join(t['name'] for t in rows), flush=True)
data = json.load(open(OUT, encoding='utf-8'))
data['leagues'] = [l for l in data['leagues'] if l['league_id'] not in mine] + new_leagues
data['teams'] = [t for t in data['teams'] if t['league_id'] not in mine] + new_teams
with open(OUT, 'w', encoding='utf-8') as f:
    json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
print(stats)

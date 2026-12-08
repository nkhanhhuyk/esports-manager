"""Builds native-android/app/src/main/assets/names.json: name pools (from the Faker project's person providers, MIT, plus
hand-curated lists), each country's mix of pools, name patterns, and the IGN word bank.

Needs Faker 40.69.0 and anyascii 0.3.3 in a virtual environment (pip install faker==40.69.0 anyascii==0.3.3); run with -I:
    venv/bin/python -I scripts/names/build_names.py OUT.json native-android/app/src/main/assets/gamedata.json \
        venv/lib/python3.*/site-packages/faker-40.69.0.dist-info/licenses/LICENSE.txt
The output is deterministic (fixed seed); Faker's MIT licence text is copied into the file's "license" field."""
import importlib, json, random, re, sys, os, hashlib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from anyascii import anyascii
import cur_asia as A
import cur_rest as B
from ign_words import WORDS, FLAVOURS, ADJ

OUT = sys.argv[1]
GAMEDATA = sys.argv[2]
R = random.Random(20261203)


def P(loc):
    return importlib.import_module(f'faker.providers.person.{loc}').Provider


def raw(loc, attr):
    v = getattr(P(loc), attr, None)
    if v is None: return [], False
    if isinstance(v, dict):
        return [k for k, _ in sorted(v.items(), key=lambda kv: -kv[1])], True
    return list(v), False


def clean(names):
    out, seen = [], set()
    for n in names:
        n = n.strip()
        if not n or len(n) < 2 or len(n) > 24 or re.search(r'[0-9.,()/]', n) or n.lower() in ('doe', 'jane', 'john_doe'): continue
        if n in seen: continue
        seen.add(n); out.append(n)
    return out


def faker(loc, attr, n, translit=None):
    names, ordered = raw(loc, attr)
    if translit: names = [translit(x) for x in names]
    names = clean(names)
    if len(names) <= n: return names
    if ordered: return names[:n]
    idx = sorted(R.sample(range(len(names)), n))
    return [names[i] for i in idx]


def cur(s):
    """A curated string: words, "_" = space, "*n" = n copies (frequency)."""
    out = []
    for tok in s.split():
        m = re.match(r'^(.*)\*(\d+)$', tok)
        name, k = (m.group(1), int(m.group(2))) if m else (tok, 1)
        out += [name.replace('_', ' ')] * k
    return out


def uniq(*lists, cap=None):
    out, seen = [], set()
    for l in lists:
        for x in l:
            if x not in seen: seen.add(x); out.append(x)
    return out[:cap] if cap else out


def top(lst, n):
    return lst[:n]


# ---------------------------------------------------------------- transliteration
RU = dict(zip('абвгдезийклмнопрстуфхцчшщъыьэюя', ['a','b','v','g','d','e','z','i','y','k','l','m','n','o','p','r','s','t','u','f','kh','ts','ch','sh','shch','','y','','e','yu','ya']))
RU.update({'ж': 'zh', 'ё': 'yo'})
UK = dict(RU); UK.update({'г': 'h', 'ґ': 'g', 'є': 'ye', 'і': 'i', 'ї': 'yi', 'и': 'y', 'й': 'y', 'щ': 'shch', 'ь': '', "'": '', '’': '', 'е': 'e'})
BG = dict(RU); BG.update({'ъ': 'a', 'щ': 'sht', 'ь': 'y', 'ю': 'yu', 'я': 'ya', 'й': 'y'})
MK = dict(RU); MK.update({'ѓ': 'gj', 'ќ': 'kj', 'ѕ': 'dz', 'ј': 'j', 'љ': 'lj', 'њ': 'nj', 'џ': 'dzh', 'ц': 'c', 'ч': 'ch', 'ш': 'sh', 'ж': 'zh', 'х': 'h'})


def tr_table(t, ye_start=False):
    def f(s):
        out = []
        for i, ch in enumerate(s):
            lo = ch.lower()
            if lo in t:
                r = t[lo]
                if ye_start and lo == 'е' and (i == 0 or s[i - 1].lower() in 'аеёиоуыэюяьъ '): r = 'ye'
                if ch != lo and r: r = r[0].upper() + r[1:]
                out.append(r)
            else:
                out.append(ch)
        return ''.join(out)
    return f


ru_tr = tr_table(RU, ye_start=True)
uk_tr = tr_table(UK)
bg_tr = tr_table(BG)
mk_tr = tr_table(MK)


def any_tr(s):
    r = anyascii(s).replace("'", "").replace('`', '')
    return r[:1].upper() + r[1:] if r else r


def el_tr(s):
    for a, b in (('ου', 'ou'), ('Ου', 'Ou'), ('ού', 'ou'), ('γγ', 'ng'), ('αυ', 'av'), ('ευ', 'ev'), ('αύ', 'av'), ('εύ', 'ev')):
        s = s.replace(a, b)
    for a, b in (('Μπ', 'B'), ('Ντ', 'D'), ('Γκ', 'G')):
        if s.startswith(a): s = b + s[2:]
    s = s.replace('μπ', 'mb').replace('ντ', 'nd').replace('γκ', 'ng')
    return any_tr(s)


def hy_tr(s):
    r = any_tr(s)
    r = re.sub(r'^Ow', 'U', r); r = r.replace('ow', 'u'); r = re.sub(r'^Rr', 'R', r)
    return r


def fold(s):
    return anyascii(s)


# ---------------------------------------------------------------- composed pools
def compose(a, b, n, fmt, rng, avoid_same=True):
    out, seen, tries = [], set(), 0
    while len(out) < n and tries < n * 40:
        tries += 1
        x, y = rng.choice(a), rng.choice(b)
        if avoid_same and x.lower() == y.lower(): continue
        s = fmt(x, y)
        if s not in seen: seen.add(s); out.append(s)
    return out


rk = random.Random(7)
KO_FM = compose(cur(A.KO_M1), cur(A.KO_M2), 300, lambda x, y: f"{x}-{y}", rk)
KO_FF = compose(cur(A.KO_F1), cur(A.KO_F2), 150, lambda x, y: f"{x}-{y}", rk)
ZH_FM = compose(cur(A.ZH_M1), cur(A.ZH_M2), 260, lambda x, y: x + y.lower(), rk) + cur(A.ZH_ONE)
ZH_FF = compose(cur(A.ZH_F1), cur(A.ZH_F2), 150, lambda x, y: x + y.lower(), rk)
ZH_L = uniq(cur(A.ZH_SUR), [x for x in raw('zh_CN', 'last_romanized_names')[0]])
ZH_L = cur(A.ZH_SUR) + [x for x in raw('zh_CN', 'last_romanized_names')[0] if x not in set(cur(A.ZH_SUR))]


def tw_name(s):
    return '-'.join(p.capitalize() if i == 0 else p.lower() for i, p in enumerate(s.split('-')))


tw_m = [tw_name(x) for x in raw('zh_TW', 'first_romanized_names_male')[0]]
tw_f = [tw_name(x) for x in raw('zh_TW', 'first_romanized_names_female')[0]]
tw_a = sorted({x.split('-')[0] for x in tw_m}); tw_b = sorted({x.split('-')[1] for x in tw_m if '-' in x})
TW_FM = uniq(tw_m, compose(tw_a, tw_b, 300, lambda x, y: f"{x}-{y}", rk), cap=300)
tw_fa = sorted({x.split('-')[0] for x in tw_f}); tw_fb = sorted({x.split('-')[1] for x in tw_f if '-' in x})
TW_FF = uniq(tw_f, compose(tw_fa, tw_fb, 150, lambda x, y: f"{x}-{y}", rk), cap=150)
TW_L = [x.capitalize() for x in raw('zh_TW', 'last_romanized_names')[0]]
HK_FM = compose(cur(A.HK_M1), cur(A.HK_M2), 300, lambda x, y: f"{x}-{y}", rk)
HK_FF = compose(cur(A.HK_F1), cur(A.HK_F2), 150, lambda x, y: f"{x}-{y}", rk)
SG_FM = compose(cur(A.SG_M1), cur(A.SG_M2), 300, lambda x, y: f"{x} {y}", rk)
SG_FF = compose(cur(A.SG_F1), cur(A.SG_F2), 150, lambda x, y: f"{x} {y}", rk)
JA_FM = uniq(cur(A.JA_M), raw('ja_JP', 'first_romanized_names_male')[0])
JA_FF = uniq(cur(A.JA_F), raw('ja_JP', 'first_romanized_names_female')[0])
JA_L = cur(A.JA_SUR) + [x for x in raw('ja_JP', 'last_romanized_names')[0] if x not in set(cur(A.JA_SUR))]
TH_L = uniq(faker('en_TH', 'last_names', 100), compose(cur(A.TH_P1), cur(A.TH_P2), 230, lambda x, y: x + y.lower(), rk), cur(A.TH_SINO))
TH_FM = uniq(cur(A.TH_FM), [x for x in faker('en_TH', 'first_names', 100)])
MM_FM = [x for x in cur(A.MM_A)] + compose(cur(A.MM_A), cur(A.MM_A), 220, lambda x, y: f"{x} {y}", rk)
MM_L = cur(A.MM_B) + compose(cur(A.MM_B), cur(A.MM_B), 80, lambda x, y: f"{x} {y}", rk)
MM_FF = compose(cur(A.MM_FA), cur(A.MM_FB), 120, lambda x, y: f"{x} {y}", rk)


def lt_female(s):
    for a, b in (('as', 'aitė'), ('is', 'ytė'), ('ys', 'ytė'), ('us', 'ūtė'), ('a', 'aitė'), ('ė', 'ytė')):
        if s.endswith(a): return s[:-len(a)] + b
    return s + 'ienė'


def pl_female(s):
    for a, b in (('ski', 'ska'), ('cki', 'cka'), ('dzki', 'dzka')):
        if s.endswith(a): return s[:-len(a)] + b
    return s


def ov_female(s):
    if re.search(r'(ov|ev|yev|in)$', s): return s + 'a'
    return s


# ---------------------------------------------------------------- pools
P_ = {}


def pool(key, fm, ff, lm, lf=None, mm=None, mf=None, b=None, st='w', e=False):
    P_[key] = dict(fm=fm[:300], ff=ff[:150], lm=lm[:340], lf=(lf[:340] if lf else None), mm=(mm[:300] if mm else None),
                   mf=(mf[:150] if mf else None), b=(b[:300] if b else None), st=st, e=e)


def fk(loc, st='w', fm='first_names_male', ff='first_names_female', lm='last_names', lf=None, tr=None, mm=None, mf=None, e=False, extra_l=()):
    pool(loc.lower(), faker(loc, fm, 300, tr), faker(loc, ff, 150, tr), uniq(faker(loc, lm, 300, tr), list(extra_l)),
         faker(loc, lf, 300, tr) if lf else None, faker(loc, mm, 300, tr) if mm else None, faker(loc, mf, 150, tr) if mf else None, st=st, e=e)


EN_US = (faker('en_US', 'first_names_male', 300), faker('en_US', 'first_names_female', 150), faker('en_US', 'last_names', 300))
EN_GB = (faker('en_GB', 'first_names_male', 300), faker('en_GB', 'first_names_female', 150), faker('en_GB', 'last_names', 300))
pool('en_us', *EN_US)
pool('en_gb', *EN_GB)
fk('en_IE'); fk('en_NZ')
pool('in', faker('en_IN', 'first_names_male', 300), faker('en_IN', 'first_names_female', 150), faker('en_IN', 'last_names', 300),
     mm=cur(A.IN_MID), mf=cur("Kumari*3 Devi*2 Rani Bai Lakshmi Priya"), st='in')
pool('pk', uniq(cur('Muhammad*4 Ali*2 Ahmed*2 Hamza Usman Bilal Hassan Hussain Umar Abdullah Zain Saad Fahad Faisal Imran Kamran Asad Waqas Shahid Tariq Adeel Arslan Danish Ehsan Farhan Haris Junaid Kashif Mohsin Naveed Rizwan Salman Shoaib Talha Umair Waleed Yasir Zeeshan Babar Shaheen Fakhar Sarfraz Hasan Wasim Waqar Inzamam Shoaib Saqlain Mushtaq Abrar Naseem Haider Ahsan Atif Azhar Fawad Ghulam Hammad Irfan Khurram Nadeem Nauman Qasim Rehan Sami Shahzad Taimoor Uzair Wajahat Zubair Arham Ayaan Faizan Huzaifa Rayan Rohaan'), faker('en_PK', 'first_names', 9)) + cur('Muhammad*4 Ali*2 Ahmed*2 Hamza Usman Bilal Hassan Hussain Umar Abdullah Zain Saad Fahad Faisal Imran Kamran Asad Waqas Shahid Tariq Adeel Arslan Danish Ehsan Farhan Haris Junaid Kashif Mohsin Naveed Rizwan Salman Shoaib Talha Umair Waleed Yasir Zeeshan Babar Shaheen Fakhar Sarfraz Hasan Wasim Waqar Inzamam Shoaib Saqlain Mushtaq Abrar Naseem Haider Ahsan Atif Azhar Fawad Ghulam Hammad Irfan Khurram Nadeem Nauman Qasim Rehan Sami Shahzad Taimoor Uzair Wajahat Zubair Arham Ayaan Faizan Huzaifa Rayan Rohaan') + faker('en_PK', 'first_names', 40), cur("Ayesha Fatima Zainab Hira Sana Maryam Amna Mahnoor Iqra Saba Rabia Sadia Nida Kiran Sidra Alina Hania Mehwish Anum Bushra"),
     cur(A.PK_L), st='f2')
pool('ke', faker('en_KE', 'first_names_male', 300), faker('en_KE', 'first_names_female', 150), faker('en_KE', 'last_names', 300), st='af')
ng_fm = uniq(cur(B.NG_FM), *(faker(l, 'first_names_male', 100) for l in ('yo_NG', 'ig_NG', 'ha_NG', 'en_NG')))
ng_ff = uniq(cur(B.NG_FF), *(faker(l, 'first_names_female', 100) for l in ('yo_NG', 'ig_NG', 'ha_NG', 'en_NG')))
pool('ng', ng_fm, ng_ff, uniq(cur(B.NG_L), *(faker(l, 'last_names', 200) for l in ('yo_NG', 'ig_NG', 'ha_NG', 'en_NG'))), st='af')
pool('gh', uniq(cur(B.GH_EXTRA_FM), faker('tw_GH', 'first_names_male', 300)), faker('tw_GH', 'first_names_female', 150), faker('tw_GH', 'last_names', 300), st='af')
pool('za_zu', uniq(faker('zu_ZA', 'first_names_male', 60), cur(B.ZU_FM_EXTRA), top(EN_GB[0], 40)), uniq(faker('zu_ZA', 'first_names_female', 60), cur(B.ZU_FF_EXTRA), top(EN_GB[1], 20)),
     faker('zu_ZA', 'last_names_male', 300), st='af')
pool('af_za', cur(B.AFRIKAANS_FM), cur(B.AFRIKAANS_FF), cur(B.AFRIKAANS_L), st='nl')
pool('sotho', uniq(cur(B.SOTHO_FM), top(EN_GB[0], 30)), cur(B.SOTHO_FF), cur(B.SOTHO_L), st='af')
pool('namibia', uniq(cur(B.SOTHO_FM), top(EN_GB[0], 40)), uniq(cur(B.SOTHO_FF), top(EN_GB[1], 20)), cur(B.NAMIBIA_L), st='af')
pool('shona', cur(B.SHONA_FM), cur(B.SHONA_FF), cur(B.SHONA_L), st='af')
pool('zm_mw', cur(B.ZM_MW_FM), uniq(cur("Chisomo Thandiwe Chimwemwe Tiyamike Mwila Natasha Grace Mercy Memory Charity Precious Lusungu"), top(EN_GB[1], 10)), cur(B.ZM_MW_L), st='af')
fk('sw', st='af')
pool('ug', faker('en_KE', 'first_names_male', 200), faker('en_KE', 'first_names_female', 100), cur(B.UG_L), st='af')
AFFR = (cur(B.AFFR_FM), cur(B.AFFR_FF), cur(B.AFFR_L))
pool('rw', cur(B.AFFR_FM)[:60] + cur("Eric Olivier Jean_Claude Emmanuel Innocent Patrick Fabrice Thierry Yves Gilbert"), cur(B.AFFR_FF), cur(B.RW_L), st='af')
pool('affr', *AFFR, st='af')
pool('et', cur(B.ET_FM), cur(B.ET_FF), cur(B.ET_FM), st='fb')
pool('so', cur(B.SO_FM), cur(B.SO_FF), cur(B.SO_FM), st='so')
pool('ss', cur(B.SS_FM), cur("Mary Rebecca Grace Sarah Elizabeth Martha Achol Nyibol Ayen Abuk"), cur(B.SS_L), st='af')
FR_FR = (faker('fr_FR', 'first_names_male', 300), faker('fr_FR', 'first_names_female', 150), faker('fr_FR', 'last_names', 300))
pool('mg', FR_FR[0], FR_FR[1], cur(B.MG_L), st='w')
pool('km_com', cur(B.AR_GULF_FM), cur(B.AR_FF), cur(B.KM_L), st='w')
PT_PT = (faker('pt_PT', 'first_names_male', 300), faker('pt_PT', 'first_names_female', 150), faker('pt_PT', 'last_names', 300))
pool('pt_af', PT_PT[0], PT_PT[1], uniq(cur(B.PT_AF_L), PT_PT[2][:50]), st='pt')
for loc in ('es_ES', 'es_MX', 'es_CL', 'es_CO'): fk(loc, st='es')
fk('es_AR', st='esar')
pool('pt_br', faker('pt_BR', 'first_names_male', 300), faker('pt_BR', 'first_names_female', 150), uniq(faker('pt_BR', 'last_names', 300), PT_PT[2]), st='pt')
pool('pt_pt', *PT_PT, st='pt')
pool('fr_fr', *FR_FR, st='fr')
for loc in ('fr_CA', 'fr_CH', 'fr_BE'): fk(loc, st='fr')
pool('fr_lu', faker('de_LU', 'first_names_male', 300), faker('de_LU', 'first_names_female', 150), faker('de_LU', 'last_names', 300), st='fr')
pool('maghreb', faker('fr_DZ', 'first_names_male', 300), faker('fr_DZ', 'first_names_female', 150), uniq(faker('fr_DZ', 'last_names', 300), cur(B.MAGHREB_L)), st='f2')
for loc in ('de_DE', 'de_AT', 'de_CH', 'de_LI'): fk(loc, st='de')
fk('it_IT', st='it')
pool('mt', uniq(top(EN_GB[0], 120), faker('it_IT', 'first_names_male', 80)), uniq(top(EN_GB[1], 60), faker('it_IT', 'first_names_female', 40)), cur(B.MT_L), st='w')
for loc in ('nl_NL', 'nl_BE'): fk(loc, st='nl')
pool('cw', uniq(faker('es_CO', 'first_names_male', 120), top(EN_US[0], 80)), uniq(faker('es_CO', 'first_names_female', 80), top(EN_US[1], 40)), uniq(cur(B.CW_L), faker('nl_NL', 'last_names', 60), faker('es_CO', 'last_names', 60)), st='w')
for loc in ('sv_SE', 'no_NO', 'da_DK', 'fi_FI'): fk(loc, st='nd')
is_st = faker('is_IS', 'last_names_without_suffix', 300)
pool('is_is', faker('is_IS', 'first_names_male', 300), faker('is_IS', 'first_names_female', 150), [s + 'son' for s in is_st], [s + 'dóttir' for s in is_st],
     mm=faker('is_IS', 'middle_names', 142), mf=faker('is_IS', 'middle_names', 142), st='is')
pl_m = uniq(faker('pl_PL', 'male_last_names', 200), faker('pl_PL', 'unisex_last_names', 120))
pool('pl_pl', faker('pl_PL', 'first_names_male', 300), faker('pl_PL', 'first_names_female', 150), pl_m, [pl_female(x) for x in pl_m], st='sl')
for loc in ('cs_CZ', 'sk_SK'): fk(loc, st='sl', lm='last_names_male', lf='last_names_female')
fk('sl_SI', st='sl'); fk('hr_HR', st='sl')
pool('sr', cur(B.SR_FM), cur(B.SR_FF), cur(B.SR_L), st='sl')
pool('bs', cur(B.BS_FM), cur(B.BS_FF), cur(B.BS_L), st='sl')
pool('sq', cur(B.SQ_FM), cur(B.SQ_FF), cur(B.SQ_L), st='sl')
fk('hu_HU', st='hu', e=True)
pool('ro_ro', faker('ro_RO', 'first_names_male', 300), faker('ro_RO', 'first_names_female', 150), uniq(cur(B.RO_L), faker('ro_RO', 'last_names', 44)), st='sl')
pool('bg_bg', cur("Georgi*2 Ivan*2 Dimitar*2 Nikolay Petar Hristo Stoyan Todor Aleksandar Martin Kaloyan Viktor Daniel Boris Stefan Yordan Atanas Vasil Krasimir Plamen Svetoslav Emil Lyubomir Radoslav Valentin Kiril Angel Borislav Tsvetan Simeon Hristiyan Teodor Momchil Preslav Bozhidar Rumen Iliya Konstantin Nikola Mihail Anton Tihomir Zhivko Lachezar Deyan Ventsislav Galin Kristian Yavor Ognyan Asen Tsvetomir Veselin Dobromir Zdravko Pavel Velizar Miroslav Dragomir Spas Nayden Vladimir Denis Aleks"),
     cur("Maria Ivana Elena Desislava Gergana Viktoria Nikol Teodora Yana Kristina Radostina Petya Silvia Mila Raya Boryana Tsvetelina Simona Kalina Margarita"),
     faker('bg_BG', 'last_names_male', 109, bg_tr), faker('bg_BG', 'last_names_female', 39, bg_tr), st='sl')
fk('mk_MK', st='sl', lm='last_names_male', lf='last_names_female', tr=mk_tr)
pool('el_gr', cur('Georgios*3 Ioannis*2 Konstantinos*2 Dimitrios*2 Nikolaos*2 Panagiotis Vasileios Christos Athanasios Michail Evangelos Spyridon Angelos Alexandros Ilias Antonios Emmanouil Stavros Theodoros Petros Anastasios Charalampos Apostolos Stylianos Thomas Andreas Pavlos Sotirios Kyriakos Grigorios Dionysios Efstathios Marios Giannis Nikos Kostas Giorgos Stefanos Lefteris Thanos Manolis Vangelis Tasos Fotis Orestis Aris Achilleas Odysseas Rafail Filippos Lampros') * 2 + faker('el_GR', 'first_names_male', 80, el_tr), cur('Maria Eleni Aikaterini Vasiliki Sofia Angeliki Dimitra Konstantina Georgia Panagiota Ioanna Christina Eirini Anastasia Despoina Evangelia Chrysa Athina Danai Myrto') * 2 + faker('el_GR', 'first_names_female', 40, el_tr), faker('el_GR', 'last_names_male', 300, el_tr), faker('el_GR', 'last_names_female', 300, el_tr), st='sl')
lt_first = faker('lt_LT', 'first_names', 198)
lt_l = uniq(cur(B.LT_L), faker('lt_LT', 'last_names', 37))
pool('lt_lt', [x for x in lt_first if re.search(r'(as|is|us|ys)$', x)], [x for x in lt_first if re.search(r'(a|ė)$', x)], lt_l, [lt_female(x) for x in lt_l], st='sl')
fk('lv_LV', st='sl', lm='last_names_male', lf='last_names_female')
pool('et_ee', faker('et_EE', 'first_names_male_est', 30), faker('et_EE', 'first_names_female_est', 30), faker('et_EE', 'last_names_est', 300), st='nd')
def modern(pats, names):
    stems = {n[:4] for n in names}
    return [x for x in pats if x[:4] in stems]


pool('ru', cur(B.RU_FM), cur(B.RU_FF), faker('ru_RU', 'last_names_male', 250, ru_tr), faker('ru_RU', 'last_names_female', 250, ru_tr),
     mm=modern(faker('ru_RU', 'middle_names_male', 133, ru_tr), cur(B.RU_FM)), mf=modern(faker('ru_RU', 'middle_names_female', 80, ru_tr), cur(B.RU_FM)), st='ru')
pool('uk', cur(B.UA_FM), cur(B.UA_FF), faker('uk_UA', 'last_names_male', 300, uk_tr), faker('uk_UA', 'last_names_female', 300, uk_tr),
     mm=modern(faker('uk_UA', 'middle_names_male', 109, uk_tr), cur(B.UA_FM)), mf=modern(faker('uk_UA', 'middle_names_female', 112, uk_tr), cur(B.UA_FM)), st='ru')
by_l = cur(B.BY_L)
pool('by', cur(B.RU_FM), cur(B.RU_FF), uniq(by_l, faker('ru_RU', 'last_names_male', 60, ru_tr)),
     uniq([x for x in by_l if re.search(r'(ich|ka|uk|ko|ik)$', x)], [x[:-1] + 'ava' if x.endswith('ou') else x for x in by_l if x.endswith('ou')], faker('ru_RU', 'last_names_female', 40, ru_tr)),
     mm=modern(faker('ru_RU', 'middle_names_male', 133, ru_tr), cur(B.RU_FM)), mf=modern(faker('ru_RU', 'middle_names_female', 80, ru_tr), cur(B.RU_FM)), st='ru')
fk('ka_GE', st='sl', tr=any_tr)
fk('hy_AM', st='sl', tr=hy_tr)
pool('az_az', faker('az_AZ', 'first_names_male', 300), faker('az_AZ', 'first_names_female', 150),
     uniq(faker('az_AZ', 'last_names_male', 76), faker('az_AZ', 'last_names_unisex', 106)), uniq(faker('az_AZ', 'last_names_female', 31), faker('az_AZ', 'last_names_unisex', 106)), st='sl')
fk('uz_UZ', st='sl', lm='last_names_male', lf='last_names_female')
kz_l = cur(A.KZ_L)
pool('kz', cur(A.KZ_FM), cur(A.KZ_FF), kz_l, [ov_female(x) for x in kz_l], st='sl')
pool('mn', cur(A.MN_F), cur(A.MN_FF), cur(A.MN_F), st='fb')
pool('tr_tr', cur('Mehmet*3 Mustafa*2 Ahmet*2 Ali*2 Hüseyin Hasan İbrahim İsmail Osman Yusuf Murat Ömer Ramazan Halil Süleyman Abdullah Mahmut Recep Salih Fatih Kadir Emre Hakan Burak Emir Eymen Yiğit Kerem Arda Berat Mert Can Efe Kaan Baran Enes Furkan Onur Serkan Tolga Uğur Volkan Barış Cem Deniz Doruk Ege Erdem Gökhan Kemal Levent Oğuz Orhan Ozan Serdar Sinan Taner Tuncay Umut Yasin Zafer Alp Batuhan Berk Bora Çağan Emirhan Görkem Kağan Metehan Ozan Selim Tarık Yunus Alperen Anıl Berkay Buğra Cihan Ertuğrul Halil İlker Koray Melih Mücahit Oğuzhan Polat Sefa Ufuk') * 2 + faker('tr_TR', 'first_names_male', 90), cur('Zeynep Elif Ayşe Fatma Emine Hatice Merve Büşra Esra Ecem Defne Ece Asya İrem Selin Melis Duru Nehir Sude Beren') * 2 + faker('tr_TR', 'first_names_female', 40), uniq(cur(B.TR_L), faker('tr_TR', 'last_names', 61)), st='f2')
pool('ar_gulf', cur(B.AR_GULF_FM), cur(B.AR_FF), cur(B.AR_GULF_L), st='ar')
pool('ar_lev', cur(B.AR_LEV_FM), cur(B.AR_FF), cur(B.AR_LEV_L), st='ar')
pool('ar_eg', cur(B.AR_EG_FM), cur(B.AR_FF), cur(B.AR_EG_L), st='ar')
pool('fa', cur(B.FA_FM), cur(B.FA_FF), cur(B.FA_L), st='f2')
pool('afg', cur(B.AF_FM), cur(B.FA_FF), cur(B.AF_L), st='f2')
pool('he', cur(B.HE_FM), cur(B.HE_FF), cur(B.HE_L), st='w')
pool('ko', KO_FM, KO_FF, cur(A.KO_SUR), st='e', e=True)
pool('zh', ZH_FM, ZH_FF, ZH_L, st='e', e=True)
pool('tw', TW_FM, TW_FF, TW_L, st='e', e=True)
pool('hk', HK_FM, HK_FF, cur(A.HK_SUR), st='e', e=True)
pool('sg', SG_FM, SG_FF, cur(A.SG_SUR), st='e', e=True)
pool('ja', JA_FM, JA_FF, JA_L, st='e', e=True)
pool('vi', cur(A.VI_FM), cur(A.VI_FF), cur(A.VI_SUR), mm=cur(A.VI_MM), mf=cur(A.VI_MF), st='vi', e=True)
pool('kh', cur(A.KH_FM), cur(A.KH_FF), cur(A.KH_L), st='e', e=True)
pool('th', TH_FM, uniq(cur(A.TH_FF), faker('en_TH', 'first_names', 40)), TH_L, st='one')
pool('la', cur(A.LA_FM), cur(A.LA_FF), cur(A.LA_L), st='one')
pool('mm', MM_FM, MM_FF, MM_L, st='one')
pool('my', cur(A.MY_FM), cur(A.MY_FF), cur(A.MY_B), b=cur(A.MY_B), st='my')
pool('id', faker('id_ID', 'first_names_male', 300), faker('id_ID', 'first_names_female', 150), uniq(faker('id_ID', 'last_names_male', 106), cur(A.ID_EXTRA_L)),
     uniq(faker('id_ID', 'last_names_female', 69), cur(A.ID_EXTRA_L)), st='id')
ph_l = cur(A.PH_L)
pool('ph', cur(A.PH_FM), cur(A.PH_FF), ph_l, mm=ph_l, mf=ph_l, st='ph')
pool('bd', cur(A.BD_FM), cur(A.BD_FF), cur(A.BD_L), cur(A.BD_LF), st='f2')
pool('lk', cur(A.LK_FM), cur(A.LK_FF), cur(A.LK_L), st='w')
pool('np', cur(A.NP_FM), cur(A.NP_FF), cur(A.NP_L), st='w')
pool('bt', cur(A.BT_F), cur(A.BT_FF), cur(A.BT_F), st='fb')
pool('mv', cur(A.MV_F), cur(A.MV_FF), cur(A.MV_F), st='fb')
pool('pac_poly', cur(B.PAC_POLY_FM), cur(B.PAC_POLY_FF), cur(B.PAC_POLY_L), st='w')
pool('pac_mel', cur(B.PAC_MEL_FM), cur(B.PAC_POLY_FF), cur(B.PAC_MEL_L), st='w')
pool('ht', FR_FR[0], FR_FR[1], cur(B.HT_L), st='fr')
asam_l = uniq([x for x in cur(A.KO_SUR)], [x for x in ZH_L[:60]], [fold(x) for x in cur(A.VI_SUR)], JA_L[:40], ph_l[:40], cur(A.HK_SUR)[:20], TW_L[:20])
pool('asam', EN_US[0], EN_US[1], asam_l, st='w')

STYLES = {
    'w': "F L:83,F M L:11,F L-L:3,F M L-L:1,F F L:2",
    'fr': "F L:74,F-F L:12,F M L:9,F L-L:4,F-F L-L:1",
    'de': "F L:80,F M L:9,F-F L:5,F L-L:5,F-F L-L:1",
    'nl': "F L:86,F M L:10,F L-L:4",
    'nd': "F L:76,F M L:16,F L L:5,F L-L:3",
    'it': "F L:88,F M L:8,F L L:4",
    'es': "F L L:46,F L:30,F F L L:12,F F L:8,F L-L:2,F M L L:2",
    'esar': "F L:70,F F L:16,F L L:10,F M L:4",
    'pt': "F L:30,F L L:38,F F L L:14,F F L:12,F L L L:6",
    'sl': "F L:90,F M L:6,F L-L:4",
    'ru': "F L:86,F M L:14",
    'is': "F L:70,F F L:20,F M L:10",
    'ar': "F L:62,F B L:30,F B:8",
    'f2': "F L:86,F F L:14",
    'in': "F L:78,F M L:16,F B L:6",
    'af': "F L:78,F M L:14,F F L:6,F L-L:2",
    'ph': "F L:50,F M L:32,F F L:12,F F M L:6",
    'id': "F L:55,F F:20,F F L:25",
    'my': "F F B:50,F B:50",
    'fb': "F B:100",
    'so': "F B:65,F B B:35",
    'e': "F L:100",
    'vi': "M F L:90,M M F L:4,F L:6",
    'hu': "F L:88,F F L:12",
    'one': "F L:100",
}

# ---------------------------------------------------------------- countries
gd = json.load(open(GAMEDATA))
codes = {c['code']: c for c in gd['countries']}
EN_CARIB = "en_gb:50,en_us:40,in:10"
PAC_POLY = "pac_poly:85,en_nz:15"
MICRO = "pac_poly:40,pac_mel:20,en_us:25,ph:15"
AFFR_ONLY = "affr:100"
MIX = {
    'US': "en_us:74,es_mx:13,asam:5,en_gb:3,in:2,ng:1,ar_lev:1,ph:1", 'CA': "en_us:52,fr_ca:22,en_gb:8,asam:7,in:6,ar_lev:2,ph:2,it_it:1",
    'GB': "en_gb:82,in:5,pk:4,en_ie:3,ng:2,pl_pl:2,ar_lev:1,gh:1", 'IE': "en_ie:92,en_gb:5,pl_pl:3",
    'AU': "en_gb:55,en_nz:18,asam:10,in:4,ar_lev:3,it_it:3,el_gr:3,pac_poly:2,ph:2", 'NZ': "en_nz:75,pac_poly:12,en_gb:6,asam:4,in:3",
    'BZ': "es_mx:45,en_us:40,en_gb:15", 'GY': "en_gb:45,in:45,en_us:10", 'TT': "en_gb:45,in:40,en_us:15", 'JM': "en_gb:55,en_us:45",
    'FJ': "pac_mel:60,in:35,en_gb:5", 'PG': "pac_mel:85,en_gb:15", 'SB': "pac_mel:85,en_gb:15", 'VU': "pac_mel:85,fr_fr:5,en_gb:10",
    'NF': "en_gb:60,en_nz:40", 'PN': "en_gb:60,en_nz:40", 'CC': "en_gb:50,my:50", 'CX': "sg:60,my:20,en_gb:20",
    'GI': "en_gb:60,es_es:35,mt:5", 'IL': "he:75,ar_lev:18,ru:7",
    'MX': "es_mx:100", 'CO': "es_co:100", 'PE': "es_co:50,es_mx:30,es_cl:20", 'EC': "es_co:50,es_mx:30,es_cl:20", 'BO': "es_co:50,es_mx:30,es_cl:20",
    'VE': "es_co:70,es_mx:20,it_it:5,pt_pt:5", 'DO': "es_co:60,es_mx:30,es_es:10", 'CU': "es_co:60,es_mx:30,es_es:10", 'PR': "es_co:55,es_mx:25,en_us:10,es_es:10",
    'AR': "es_ar:85,it_it:12,es_es:3", 'CL': "es_cl:100", 'UY': "es_ar:80,it_it:15,pt_br:5", 'PY': "es_ar:70,es_co:25,de_de:5",
    'ES': "es_es:95,maghreb:3,ro_ro:2", 'AD': "es_es:60,fr_fr:20,pt_pt:20", 'GQ': "affr:70,es_es:30",
    'BR': "pt_br:92,it_it:3,de_de:2,ja:1,ar_lev:2", 'PT': "pt_pt:95,pt_br:5", 'TL': "pt_af:60,id:40",
    'FR': "fr_fr:84,maghreb:9,affr:4,pt_pt:2,it_it:1", 'GF': "fr_fr:55,ht:45", 'GP': "fr_fr:55,ht:45", 'MQ': "fr_fr:55,ht:45", 'HT': "ht:100",
    'LU': "fr_lu:75,pt_pt:15,fr_fr:10", 'MC': "fr_fr:60,it_it:40", 'MU': "in:60,fr_fr:30,affr:10", 'NC': "fr_fr:50,pac_mel:50",
    'PF': "pac_poly:70,fr_fr:30", 'WF': "pac_poly:70,fr_fr:30", 'RE': "fr_fr:60,in:20,mg:10,affr:10", 'SC': "fr_fr:50,en_gb:20,affr:30", 'YT': "km_com:70,fr_fr:30",
    'DE': "de_de:88,tr_tr:6,pl_pl:3,ru:3", 'AT': "de_at:90,sr:4,tr_tr:3,bs:3", 'CH': "de_ch:62,fr_ch:23,it_it:8,sq:4,pt_pt:3", 'LI': "de_li:100",
    'IT': "it_it:95,ro_ro:3,sq:2", 'MT': "mt:100", 'SM': "it_it:100", 'VA': "it_it:100",
    'NL': "nl_nl:88,tr_tr:4,maghreb:4,cw:2,in:2", 'BE': "nl_be:55,fr_be:38,maghreb:5,tr_tr:2", 'SR': "nl_nl:50,in:35,id:15",
    'AW': "cw:60,nl_nl:25,es_co:15", 'BQ': "cw:60,nl_nl:25,es_co:15", 'CW': "cw:60,nl_nl:25,es_co:15", 'SX': "cw:60,nl_nl:25,es_co:15",
    'DK': "da_dk:92,pl_pl:3,tr_tr:3,ar_lev:2", 'SE': "sv_se:90,ar_lev:4,fi_fi:3,sr:3", 'NO': "no_no:92,sv_se:3,pl_pl:3,so:2", 'FI': "fi_fi:94,sv_se:4,ru:2",
    'AX': "sv_se:80,fi_fi:20", 'FO': "da_dk:60,is_is:25,no_no:15", 'GL': "da_dk:70,no_no:20,is_is:10", 'IS': "is_is:96,pl_pl:4", 'BV': "no_no:100", 'SJ': "no_no:80,ru:20",
    'PL': "pl_pl:100", 'CZ': "cs_cz:97,sk_sk:3", 'SK': "sk_sk:95,hu_hu:5", 'HU': "hu_hu:100", 'RO': "ro_ro:97,hu_hu:3", 'MD': "ro_ro:75,ru:20,uk:5",
    'BG': "bg_bg:100", 'RS': "sr:95,hu_hu:5", 'HR': "hr_hr:100", 'SI': "sl_si:95,hr_hr:5", 'BA': "bs:50,sr:30,hr_hr:20", 'AL': "sq:100",
    'ME': "sr:80,bs:10,sq:10", 'MK': "mk_mk:75,sq:25", 'XK': "sq:92,sr:8", 'GR': "el_gr:100", 'CY': "el_gr:78,tr_tr:20,en_gb:2",
    'LT': "lt_lt:95,ru:5", 'LV': "lv_lv:70,ru:30", 'EE': "et_ee:75,ru:25", 'RU': "ru:95,uk:5", 'UA': "uk:90,ru:10", 'BY': "by:75,ru:25",
    'KZ': "kz:70,ru:25,uz_uz:5", 'UZ': "uz_uz:90,ru:5,kz:5", 'KG': "kz:55,uz_uz:30,ru:15", 'TJ': "uz_uz:50,fa:50", 'TM': "uz_uz:60,kz:40",
    'GE': "ka_ge:100", 'AM': "hy_am:100", 'AZ': "az_az:100", 'MN': "mn:100", 'TR': "tr_tr:100",
    'SA': "ar_gulf:100", 'AE': "ar_gulf:60,in:15,pk:10,ar_lev:10,ph:5", 'QA': "ar_gulf:70,in:10,ar_eg:10,pk:10", 'KW': "ar_gulf:90,ar_eg:10",
    'BH': "ar_gulf:90,in:10", 'OM': "ar_gulf:90,in:10", 'YE': "ar_gulf:100", 'EG': "ar_eg:100", 'SD': "ar_eg:80,ar_gulf:20", 'LY': "ar_eg:50,maghreb:50",
    'JO': "ar_lev:100", 'LB': "ar_lev:100", 'SY': "ar_lev:100", 'PS': "ar_lev:100", 'IQ': "ar_lev:100",
    'MA': "maghreb:100", 'DZ': "maghreb:100", 'TN': "maghreb:100", 'EH': "maghreb:100", 'MR': "maghreb:70,affr:30",
    'IR': "fa:100", 'AF': "afg:70,fa:30",
    'ZA': "za_zu:45,af_za:20,sotho:15,en_gb:15,in:5", 'BW': "sotho:100", 'LS': "sotho:100", 'NA': "namibia:60,af_za:25,sotho:15", 'SZ': "za_zu:100", 'ZW': "shona:100",
    'NG': "ng:100", 'GH': "gh:100", 'LR': "ng:40,gh:30,en_us:30", 'SL': "affr:40,gh:30,ng:30", 'GM': "affr:80,ng:20",
    'KE': "ke:90,so:5,in:5", 'ET': "et:100", 'ER': "et:100", 'BI': "rw:80,affr:20", 'RW': "rw:80,affr:20", 'DJ': "so:80,ar_gulf:20", 'KM': "km_com:100",
    'MG': "mg:100", 'MW': "zm_mw:100", 'ZM': "zm_mw:100", 'SO': "so:100", 'SS': "ss:100", 'TZ': "sw:70,ke:20,ar_gulf:10", 'UG': "ug:70,ke:30",
    'KR': "ko:100", 'KP': "ko:100", 'CN': "zh:100", 'SG': "sg:70,my:14,in:9,zh:5,en_gb:2", 'TW': "tw:100", 'HK': "hk:100", 'MO': "hk:97,pt_pt:3",
    'JP': "ja:100", 'VN': "vi:100", 'TH': "th:100", 'LA': "la:100", 'ID': "id:100", 'PH': "ph:100", 'MY': "my:62,sg:25,in:8,id:5", 'BN': "my:85,sg:15",
    'KH': "kh:100", 'MM': "mm:100", 'IN': "in:100", 'NP': "np:100", 'LK': "lk:80,in:20", 'BT': "bt:100", 'MV': "mv:100", 'PK': "pk:100", 'BD': "bd:100",
    'AO': "pt_af:70,pt_pt:30", 'MZ': "pt_af:70,pt_pt:30", 'CV': "pt_af:70,pt_pt:30", 'GW': "pt_af:70,pt_pt:30", 'ST': "pt_af:70,pt_pt:30",
}
for c in ('AG', 'AI', 'BB', 'BM', 'BS', 'DM', 'GD', 'KN', 'KY', 'LC', 'MS', 'TC', 'VC', 'VG', 'VI'): MIX.setdefault(c, EN_CARIB)
for c in ('AS', 'WS', 'TO', 'CK', 'NU', 'TK', 'TV'): MIX.setdefault(c, PAC_POLY)
for c in ('FM', 'MH', 'PW', 'KI', 'NR', 'GU', 'MP'): MIX.setdefault(c, MICRO)
for c in ('FK', 'SH', 'GG', 'JE', 'IM', 'IO', 'HM', 'GS', 'AQ', 'UM'): MIX.setdefault(c, "en_gb:100")
for c in ('BL', 'MF', 'PM', 'TF'): MIX.setdefault(c, "fr_fr:100")
for c in ('GT', 'CR', 'HN', 'NI', 'PA', 'SV'): MIX.setdefault(c, "es_mx:70,es_co:30")
for c in ('SN', 'BF', 'BJ', 'CD', 'CF', 'CG', 'CI', 'CM', 'GA', 'GN', 'ML', 'NE', 'TD', 'TG'): MIX.setdefault(c, AFFR_ONLY)

missing = [c for c in codes if c not in MIX]
assert not missing, f"no mix: {missing}"
for c, m in MIX.items():
    assert c in codes, c
    for part in m.split(','):
        k = part.split(':')[0]
        assert k in P_, f"{c}: unknown pool {k}"

# ---------------------------------------------------------------- write (lists deduplicated)
lists, lid = {}, {}


def ref(lst):
    if not lst: return None
    s = '|'.join(x.replace('|', '') for x in lst)
    h = hashlib.sha1(s.encode()).hexdigest()[:10]
    if h not in lid:
        lid[h] = str(len(lists)); lists[lid[h]] = s
    return lid[h]


pools = {}
for k, p in P_.items():
    assert p['fm'] and p['ff'] and p['lm'], k
    o = {kk: ref(p[kk]) for kk in ('fm', 'ff', 'lm', 'lf', 'mm', 'mf', 'b') if p[kk]}
    o['st'] = p['st']
    if p['e']: o['e'] = 1
    pools[k] = o

FAKER_LICENSE = open(sys.argv[3], encoding='utf-8').read().strip() if len(sys.argv) > 3 else ''
assert 'Daniele Faraglia' in FAKER_LICENSE and 'Permission is hereby granted' in FAKER_LICENSE, 'pass the Faker LICENSE.txt as the third argument'
out = dict(
    source="Name lists from the Faker project's person providers (MIT License, Copyright (c) 2012 Daniele Faraglia) and hand-curated lists. "
           "Non-Latin names were romanised with anyascii (ISC License, Copyright (c) 2020-2025 Hunter WB) and hand-written rules.",
    license="Faker (https://github.com/joke2k/faker), whose name lists are used here:\n\n" + FAKER_LICENSE,
    styles=STYLES, pools=pools, countries=MIX, lists=lists,
    ign=dict(words='|'.join(WORDS), adj='|'.join(ADJ), flavours={k: '|'.join(v) for k, v in FLAVOURS.items()}),
)
json.dump(out, open(OUT, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print('pools', len(pools), 'lists', len(lists), 'bytes', os.path.getsize(OUT))
for k in ('el_gr', 'bg_bg', 'hy_am', 'ru', 'uk', 'by', 'en_us', 'ko', 'vi', 'ph', 'my', 'bg_bg', 'el_gr', 'ka_ge', 'hy_am', 'uk', 'th', 'is_is', 'lt_lt', 'tw', 'mm'):
    p = P_[k]
    print(k, len(p['fm']), len(p['ff']), len(p['lm']), p['fm'][:6], p['lm'][:6], (p['lf'] or [])[:3], (p['mm'] or [])[:3])

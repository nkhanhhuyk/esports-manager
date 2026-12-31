"""Make an offline contact sheet. No images other than matching renderer readbacks."""
from pathlib import Path
import base64, json, sys
lab = Path(sys.argv[1])
shots = json.loads((lab/'pre/shots.json').read_text())
assert shots == json.loads((lab/'post/shots.json').read_text())
names = ['Willow','Suri','Belt','Tide']
labels = [n+' · '+angle for angle in ['Front','Side','Back'] for n in names] + [
    'Belt · fire from cover','Belt · first person','Belt · reload','Tide · shoulder',
    'Tide · first contact','Tide · contact from above','Belt · smoke edge','Cinnabar · planted',
    'Belt · blue view','Kite · wall passage','Belt · approach','Cinnabar · red view',
    'Willow · early lane','Willow · arc','Suri · lane attack','Willow · ice cast',
    'Suri · shot','Suri · river','Willow · pit fight','Winter Shoals · full fight',
    'Trees · cutaway','River · blue view','River · red view','Winter Shoals · lanes']
def image_url(tag,i):
    b=(lab/tag/f'{i:03}.jpg').read_bytes()
    assert b.startswith(bytes.fromhex('ffd8')) and len(b)>2500
    return 'data:image/jpeg;base64,'+base64.b64encode(b).decode()
assert len(labels)==len(shots)
records=[]
for i,(label,(game,mode,slot,tick,zoom,angle,vision,w,h)) in enumerate(zip(labels,shots)):
    scene=['lane','defuse','firefight','clash'][game-6]
    view=['Blue','Red','Observer'][vision]
    records.append(dict(label=label,game='Sundertide' if game in [6,9] else 'Breachwire',
        detail=f'{scene}   /   {mode} {slot}   /   tick {tick:g}   /   {zoom:g}×   /   R{angle}   /   {view}   /   {w} × {h}',
        before=image_url('pre',i),after=image_url('post',i)))
html="""<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src data:">
<title>V3 · Replay comparisons</title><style>
*{box-sizing:border-box}body{margin:auto;background:#0a1118;color:#eff3f3;font:15px/1.5 system-ui;max-width:1520px;padding:clamp(14px,3vw,43px)}
header,nav,.row,footer{display:flex;flex-wrap:wrap;align-items:center;gap:10px}
header,footer{justify-content:space-between}header{border-bottom:1px solid #30404a;padding-bottom:12px}
.tag,figcaption,small{font:700 11px system-ui;letter-spacing:1.75px;text-transform:uppercase}
.tag{color:#ffc981}h1{font-size:clamp(24px,4vw,40px);font-weight:640;letter-spacing:-1px;margin:20px 0 4px}
p{margin:0 0 20px;color:#abbac9}button,select{font:inherit;background:#15232f;color:inherit;padding:9px 13px;border:1px solid #3a525f;border-radius:7px;cursor:pointer}
button:hover,button[aria-pressed=true]{background:#a1ded7;color:#17272b}select{max-width:100%}
.row{display:grid;grid-template-columns:1fr 1fr;align-items:stretch;gap:18px;margin:18px 0}
figure{margin:0;background:#101d28;border-radius:10px;overflow:hidden}figcaption{padding:10px 14px;background:#1b2c39;color:#c2d4db}
figure+figure figcaption{color:#a1ded7}img{display:block;width:100%;height:auto;object-fit:contain;max-height:64vh}
footer{margin:12px 0}#detail{font:13px/1.6 ui-monospace,monospace;word-spacing:3px}small{color:#9db0c2}
@media(max-width:700px){.row{grid-template-columns:auto;gap:10px}figcaption{padding:6px 10px}img{max-height:48vh}#detail{font-size:12px}button,select{font-size:14px}}
</style>
<header><div class="tag">UEM &nbsp; / &nbsp; V3 &nbsp; • &nbsp; Replay lab</div><nav><button>Sundertide</button><button>Breachwire</button></nav></header>
<h1 id="label"></h1><p id="detail"></p>
<main class="row"><figure><figcaption>01 &nbsp; Current studio</figcaption><img id="before" alt="Current renderer"></figure>
<figure><figcaption>02 &nbsp; Rigged study</figcaption><img id="after" alt="Benchmark renderer"></figure></main>
<footer><select aria-label="Scene"></select><nav><button id="prev">← Previous</button><small id="pos"></small><button id="next">Next →</button></nav></footer>
<p>Captured from the same Kotlin replay at the same camera settings. Only Willow, Suri, Belt and Tide use the new bodies. Other actors retain their current art. Chromium software rendering, high detail. R is the rotation setting in eighth turns. Use the arrow keys to step between shots.</p>
<script>const data=RECORDS;
const el=id=>document.getElementById(id),choices=document.querySelector('select'),tabs=document.querySelectorAll('header button');
let group=[],at=0;
function show(i){
 at=(i+group.length)%group.length;
 const r=group[at];
 choices.selectedIndex=at;for(const k of ['label','detail'])el(k).textContent=r[k];
 for(const k of ['before','after'])el(k).src=r[k];
 el('pos').textContent=(at+1)+' / '+group.length;
}
function load(game){
 for(const b of tabs)b.setAttribute('aria-pressed',b.textContent===game);
 group=data.filter(r=>r.game===game);choices.replaceChildren(...group.map(r=>new Option(r.label)));
 show(game==='Sundertide'?7:9);
}
tabs.forEach(b=>b.onclick=()=>load(b.textContent));choices.onchange=()=>show(choices.selectedIndex);
el('prev').onclick=()=>show(at-1);el('next').onclick=()=>show(at+1);
document.onkeydown=e=>{if(e.target===choices)return;if(e.key==='ArrowLeft')show(at-1);if(e.key==='ArrowRight')show(at+1)};
load('Sundertide');</script></html>"""
(lab/'comparison.html').write_text(html.replace('RECORDS',json.dumps(records)))

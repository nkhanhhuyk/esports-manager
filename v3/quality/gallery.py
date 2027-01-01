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
previous=(lab/'previous.html').exists()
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
.views{justify-content:center;margin:12px 0}
.row[data-mode=slide]{display:grid;grid-template-columns:minmax(0,1fr);max-width:1080px;margin:auto;position:relative}
.row[data-mode=slide] figure{grid-area:1/1;position:relative}
.row[data-mode=slide] figure:last-of-type{clip-path:inset(0 0 0 var(--split,50%))}
.row[data-mode=slide] figcaption{position:absolute;top:0;left:0;z-index:1;background:#0a1118df;border-radius:6px}
.row[data-mode=slide] figure:last-of-type figcaption{left:auto;right:0}
.row[data-mode=slide]::after{position:absolute;left:var(--split,50%);height:100%;width:2px;background:#fff;box-shadow:0 0 3px #17272b;content:'';pointer-events:none}
#reveal{display:none}.row[data-mode=slide] #reveal{display:block;position:absolute;inset:0;width:100%;height:100%;margin:0;opacity:0;cursor:ew-resize;touch-action:pan-y;z-index:2}
.row[data-mode=slide]:focus-within{outline:2px solid #a1ded7}
.row[data-mode=slide]::before{content:'‹  ›';position:absolute;z-index:1;left:var(--split,50%);top:78%;transform:translate(-50%,-50%);background:#0b151f;border:1px solid #fff;border-radius:18px;line-height:29px;width:33px;text-align:center;font-weight:700;pointer-events:none}
.row[data-mode=latest]{display:block;max-width:1080px;margin:auto}.row[data-mode=latest] figure:first-child{display:none}
.row[data-mode=latest] img,.row[data-mode=slide] img{max-height:74vh}
@media(max-width:420px){.views{gap:4px}.views button{padding:9px;font-size:13px}figcaption{font-size:10px;letter-spacing:.9px}}
@media(max-height:460px){h1{font-size:20px;margin:5px 0}#detail{margin:0}.views{margin:5px 0}.views button{padding:5px 10px}}
</style>
<header><div class="tag">UEM &nbsp; / &nbsp; V3 &nbsp; • &nbsp; Replay lab</div><nav><button>Sundertide</button><button>Breachwire</button></nav></header>
<h1 id="label"></h1><p id="detail"></p>
<nav class="views" aria-label="Comparison mode"><button data-view="pair" aria-pressed="true">Side by side</button><button data-view="slide" aria-pressed="false">Drag to reveal</button><button data-view="latest" aria-pressed="false">Latest</button></nav>
<main class="row"><figure><figcaption>01 &nbsp; EARLIER</figcaption><img id="before" alt="Previous capture"></figure>
<figure><figcaption>02 &nbsp; Rebuilt study</figcaption><img id="after" alt="Benchmark renderer"></figure>
<input type="range" min="0" max="100" value="50" id="reveal" aria-label="Percentage showing previous version"></main>
<footer><select aria-label="Scene"></select><nav><button id="prev">← Previous</button><small id="pos"></small><button id="next">Next →</button></nav></footer>
<p>Captured from the same Kotlin replay at the same camera settings. Focus on Willow, Suri, Belt and Tide. Other player models are unchanged. Chromium software rendering, high detail. R is the rotation setting in eighth turns. Use the arrow keys to step between shots.</p>
<script>const data=RECORDS;
const el=id=>document.getElementById(id),choices=document.querySelector('select'),tabs=document.querySelectorAll('header button');
const board=document.querySelector('main'),views=document.querySelectorAll('[data-view]');
el('reveal').oninput=()=>board.style.setProperty('--split',el('reveal').value+'%');
for(const view of views)view.onclick=()=>{
 board.dataset.mode=view.dataset.view;
 for(const button of views)button.setAttribute('aria-pressed',view===button);
 if(view.dataset.view==='slide'){
   el('reveal').value=50;el('reveal').oninput();
 }
};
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
 show(game==='Sundertide'?7:16);
}
tabs.forEach(b=>b.onclick=()=>load(b.textContent));choices.onchange=()=>show(choices.selectedIndex);
el('prev').onclick=()=>show(at-1);el('next').onclick=()=>show(at+1);
document.onkeydown=e=>{if(e.target===choices||e.target===el('reveal'))return;if(e.key==='ArrowLeft')show(at-1);if(e.key==='ArrowRight')show(at+1)};
load('Sundertide');</script></html>"""
(lab/'comparison.html').write_text(html.replace('EARLIER','Previous study' if previous else 'Current studio').replace('RECORDS',json.dumps(records)))

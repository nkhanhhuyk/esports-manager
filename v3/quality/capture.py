"""Capture V3 studio's own GL + HUD at exact replay times in an offline context."""
import base64, json, sys, time, shutil
from pathlib import Path
from playwright.sync_api import sync_playwright

output = Path(sys.argv[2])
output.mkdir(exist_ok=True, parents=True)
slices = [(6,4),(6,9),(7,5),(7,8)]
shots = [(game,'model',slot,7,1,angle,-1,400,480) for angle in [0,2,4] for game,slot in slices]
shots += [
 (7,'third',5,40.15,1),(7,'first',5,40.15,1),(7,'pose',5,50.5,1),
 (8,'third',8,17.6,1),(8,'first',8,18.12,1),(8,'follow',8,18.1,1.6),
 (7,'follow',5,49.5,1.5),(7,'map',5,34,1),(7,'third',5,30.3,1,7,0),
 (8,'follow',1,33,1.35),(7,'third',5,2,1),(7,'follow',5,45,1,7,1),
 (6,'follow',4,16,1.35),(6,'follow',4,43.6,1.55),(6,'follow',9,60.45,1.4),
 (9,'pose',4,16.95,1),(9,'pose',9,16.65,1),(9,'follow',9,23.2,1.18),
 (9,'follow',4,23.6,1.38),(9,'map',4,23,1),(9,'follow',1,43,1.28),
 (9,'follow',4,13,1.25,7,0),(9,'follow',9,19,1.3,7,1),(6,'map',4,64,1)]
def scene(x):
    return list(x)+[7,-1,800,460][len(x)-5:]
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=shutil.which('chromium'),args=[
        '--disable-accelerated-2d-canvas','--disable-background-networking','--disable-dev-shm-usage',
        '--enable-unsafe-swiftshader','--use-angle=swiftshader','--ignore-gpu-blocklist'])
    page=browser.new_page(viewport=dict(width=800,height=820),offline=True)
    errors=[]
    page.on('pageerror',lambda e: (print(str(e)[:240],flush=True),errors.append(str(e))))
    page.on('console',lambda m:print(m.text[:650],flush=True) if m.type in ('error','warning') else None)
    page.on('request',lambda r: errors.append(r.url[:80]) if not r.url.startswith('data:') else None)
    start=time.monotonic()
    page.set_content(Path(sys.argv[1]).read_text(), timeout=420000)
    page.wait_for_function('paintReady && portraitReady && (!window.pilot || pilot.ready)',timeout=420000)
    print('ready',time.monotonic()-start,errors,flush=True)
    page.evaluate('''()=>{toggle(false);window.viewport=()=>[window.vw,window.vh];
        window.vw=800;window.vh=460;window.take=([g,mode,id,t,zoom,rotation,vision,w,h])=>{
        window.vw=w;window.vh=h;
        if(which!==g)throw new Error('wrong chapter');
        seek(t,{mode,id,rotation,zoom,vision,names:true,size:1,quality:2,details:false,sight:false});
        const out=document.createElement('canvas');out.width=w;out.height=h;
        const c=out.getContext('2d');c.drawImage(gfx.domElement,0,0,w,h);c.drawImage(canvas,0,0,w,h);
        return [out.toDataURL("image/jpeg",.96).split(",")[1],gfx.info.render.calls,gfx.info.memory,window.pilot?.active?.()];
    }}''')
    plan=list(map(scene,shots))
    if len(sys.argv)>3:
        plan=json.loads(Path(sys.argv[3]).read_text())
    (output/'shots.json').write_text(json.dumps(plan))
    for i,shot in sorted(enumerate(plan), key=lambda pair:pair[1][0]):
        frame=output/f'{i:03}.jpg'
        if frame.exists(): continue
        start=time.monotonic()
        page.evaluate("g=>{if(which!==g)launch(g)}",shot[0])
        page.wait_for_function("!window.pilot || pilot.ready",timeout=420000)
        pic,*metrics=page.evaluate('s=>take(s)',shot)
        print(i,shot,metrics,round(time.monotonic()-start,3),errors[:2],flush=True)
        frame.write_bytes(base64.b64decode(pic))
    if len(sys.argv)==3 and page.evaluate('!!window.pilot'):
        metrics = page.evaluate(Path(__file__).with_name('audit.js').read_text())
        (output/'audit.json').write_text(json.dumps(metrics,indent=2))
    assert not errors,errors
    browser.close()

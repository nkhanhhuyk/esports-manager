"""Exercise the self-contained viewer with local Chromium and Python Playwright.
Usage: python3 tools/studio-check.py V3-Match-Studio.html [capture-directory]
No network or phone needed. This does not test Android event delivery.
"""
import shutil
import sys
import time
from pathlib import Path
from playwright.sync_api import sync_playwright

html = Path(sys.argv[1]).read_text()
out = Path(sys.argv[2]) if len(sys.argv)>2 else None
if out:
    out.mkdir(exist_ok=True, parents=True)
with sync_playwright() as p:
    browser = p.chromium.launch(executable_path=shutil.which('chromium'), headless=True,
        args=['--disable-accelerated-2d-canvas','--disable-background-networking', '--disable-dev-shm-usage',
              '--enable-unsafe-swiftshader', '--use-angle=swiftshader', '--ignore-gpu-blocklist'])
    page = browser.new_page(viewport=dict(width=400, height=920), offline=True, has_touch=True)
    # Inspect every recorded tick without spending a full WebGL draw per
    # layout. Use a separate page to avoid changing any playback state.
    audit = browser.new_page(offline=True)
    prefix, split, _ = html.partition('const by=id=>document')
    assert split
    audit.set_content(prefix+'function viewport(){return [sw,sh]}</script></body></html>', timeout=125000)
    print("Whole map labels", audit.evaluate(Path(__file__).with_name("studio-labels.js").read_text()))
    print("Player cameras", audit.evaluate(Path(__file__).with_name("studio-sight.js").read_text()))
    print("Model transforms", audit.evaluate(Path(__file__).with_name("studio-rigs.js").read_text()))
    print("Replay motion", audit.evaluate(Path(__file__).with_name("studio-motion.js").read_text()))
    audit.close()
    errors = []
    page.on("pageerror", lambda e: errors.append(str(e)))
    page.on("console", lambda m: errors.append(m.text) if m.type == "error" else None)
    page.set_content(html, timeout=125000)

    def run(js):
        result = page.evaluate('()=>{'+js+'}')
        assert not errors, errors
        return result

    def capture(name):
        if out:
            page.screenshot(path=out/(name+'.png'), timeout=180000)

    page.wait_for_function("paintReady", timeout=120000)
    assert run("""return paintSheet.naturalWidth===1254 && paintSheet.naturalHeight===1254 &&
        floor.material.map.image.width>=D.width && floor.material.map.image.height>=D.height &&
        floor.material.map.colorSpace===T.SRGBColorSpace""")
    if run("return openAtPlant"):
        assert run("const f=D.frames[current];return D===replays[7] && f.bomb==='PLANTING' && taskBar(f,current,bombInfo(f)).fraction===.5")
        capture("start-plant")
        run("by('district').selectedIndex=4;launch(6)")
    assert run("return D===replays[6] && opts.mode==='map' && opts.details")
    assert run("return infantry.length>=10 && infantry.some(p=>p.hp<p.life) && footSize()*px>=6.5")
    capture("lane-cards")
    assert run("""const f=D.frames[48], all=f.p.filter(p=>p[1]===3);
        return all.length===16 && all.filter(p=>p[10]).length===4 &&
            f.wards.every((n,i)=>n>=0&&wardVisible(f,i)&&D.sight[f.eyes[i]].includes(n))""")
    # At phone scale both mirrored approaches to each lane should have
    # actual blade geometry, including the lowest-detail setting.
    for detail in (0,1):
        assert run(f"by('quality').selectedIndex={detail};update();"+"""
            const centres=new Set();
            for(const m of Object.values(actors.list))if(m.material===sedgeLeaf){
                const a=m.instanceMatrix.array;
                for(let i=0;i<m.count;i++){
                    centres.add(Math.floor(a[16*i+12])+W*Math.floor(a[16*i+14]));
                }
            }
            return [[14,15],[17,12],[24,24],[27,21]].every(([x,y])=>{
                const n=y*W+x;
                return centres.has(n)&&centres.has(W*H-1-n);
            })""")
    assert run("""const plant=()=>Object.values(actors.list).find(m=>m.material===sedgeLeaf&&m.count).instanceMatrix.array.slice(0,16);
        const now=slider.valueAsNumber,m=plant(),stamp=stampKey;
        slider.value=now+.25;update();const moved=plant();
        slider.value=now;update();const again=plant();
        return m[12]===moved[12]&&m[14]===moved[14]&&m.some((v,i)=>v!==moved[i])&&
            m.every((v,i)=>v===again[i])&&stamp===stampKey""")
    assert run("""return cuts.filter(c=>c.game===6&&c.zoom===2.6).length===3""")
    for bank in range(3):
        assert run(f"const bank={bank};"+"""
            const c=cuts.filter(c=>c.game===6&&c.zoom===2.6)[bank];
            moments.value=cuts.indexOf(c);moments.onchange();
            const plants=Object.values(actors.list).filter(m=>m.material===sedgeLeaf);
            return !running && opts.mode==='free' && D.maps[D.frames[current].map][c.center]==='*' &&
                plants.some(m=>m.count>0 && m.geometry.attributes.color.count>0)""")
        capture(("river-mid","river-top","river-bottom")[bank])
    run("moments.value=cuts.findIndex(c=>c.game===6&&c.center!==undefined&&c.zoom===2.65);moments.onchange()")
    assert run("return !running&&opts.mode==='free'&&D.frames[current].p.filter(p=>p[10]&&p[4]>0).length===4")
    capture("buff-camp")
    run("moments.value=cuts.findIndex(c=>c.game===6&&c.center!==undefined&&c.zoom===2.32);moments.onchange()")
    assert run("""const packs=D.frames[current].p.filter(p=>p[1]===3&&p[4]>0);
        return !running && packs.some(p=>p[10]) && packs.some(p=>!p[10])""")
    run("moments.value=cuts.findIndex(c=>c.game===6&&c.start===48&&c.center!==undefined);moments.onchange()")
    capture("ward-bank")
    run("launch(6)")
    assert run("return new Set(rigs.map(p=>p.form)).size===12 && lens.querySelector('[value=first]').hidden")
    run("by('cast').click()")
    capture("lane-roster")
    run("by('focus').selectedIndex=4;by('model').click()")
    assert run("return opts.mode==='model' && opts.id===4 && !running && faceInk.map.image.width===1024")
    page.wait_for_function("portraitReady",timeout=120000)
    assert run("return portraitSource.naturalWidth===1254 && portraitSource.naturalHeight===1254")
    capture("lane-model")
    assert run("const tick=nextBeat(4,current);by('beat').click();return opts.mode==='pose'&&Math.abs(current-tick)<.001&&!running")
    capture("lane-pose")
    run("lens.value='model';lens.onchange()")
    run("by('more').click();by('rotate').click()")
    assert run("return opts.zoom===2 && opts.rotation===1")
    capture("lane-turn")
    run("by('vision').selectedIndex=2;update()")
    assert run("return opts.id===6 && by('focus').options[4].disabled")
    run("by('focus').selectedIndex=11;by('model').click()")
    assert run("return opts.id===6")
    run("by('less').click();by('vision').selectedIndex=0;update()")
    assert run("return opts.zoom===1 && !by('focus').options[4].disabled")
    run("fitMap()")
    run("slider.value=slider.max;update()")
    capture("lane-end")
    run("slider.value=46.63;update()")
    run("by('details').checked=false;update()")
    capture("lane-fit")
    run("lens.value='follow';by('focus').selectedIndex=2;update()")
    capture("lane-follow")
    run("by('details').checked=true;fitMap()")
    assert run("return opts.details && overviewCards.length===12")
    capture("lane-actions")
    run("lens.value='follow';by('focus').selectedIndex=4;slider.value=43.52;lens.onchange()")
    assert run("return overviewTags[4].fixed && overviewTags[4].info.action==='Bronze Circuit'")
    capture("lane-cast")
    run("by('basin').value='9';by('basin').onchange()")
    assert run("return D===replays[9] && D.width===61 && D.height===55 && D.venue===replays[6].venue && D.frames[12].u.every(u=>u[2]>0)")
    capture("clash-map")
    # Use actual GPU colour reads. Suppressing only the hidden material
    # leaves the same terrain depth, visible meshes and shadows in place.
    assert run("""const f=D.frames[12],gl=gfx.getContext(),target=cached;
        if(!target?.depthTexture||!gl.getContextAttributes().stencil)return false;
        const pixels=()=>{
            composite(f);
            const w=gl.drawingBufferWidth,h=gl.drawingBufferHeight;
            const data=new Uint8Array(w*h*4);
            gl.readPixels(0,0,w,h,gl.RGBA,gl.UNSIGNED_BYTE,data);
            return data;
        };
        const full=pixels();
        behindCover.colorWrite=false;
        let plain;
        try{plain=pixels()}finally{behindCover.colorWrite=true}
        const again=pixels();
        return cached===target&&full.some((v,i)=>Math.abs(v-plain[i])>12)&&
            full.every((v,i)=>v===again[i])&&gl.getError()===gl.NO_ERROR""")
    run("by('rotate').click()")
    assert run("return az===0&&opts.rotation===0&&opts.mode==='map'")
    run("fitMap()")
    run("by('details').checked=false;update()")
    for i, game in enumerate(['river', 'wire', 'cinnabar', 'lantern_row', 'opening', 'return']):
        if i == 1:
            run("by('wire').click()")
            assert run("""return D===replays[8] && D.events.some(e=>e[10]==='ONE TAP'&&e[4]===100)
                && D.events.some(e=>e[14]&&e[15]==='CHEST')""")
            capture("firefight")
            run("by('district').selectedIndex=0;by('district').onchange()")
        elif i in (2,3):
            run("by('district').selectedIndex="+str(i-1)+";by('district').onchange()")
        else:
            if i == 4:
                run("by('river').click()")
            run("by('basin').value='"+str(i)+"';by('basin').onchange()")
        assert run("return lens.value==='map' && D===replays["+str(i)+"]")
        assert run("return overviewCards.length>0 && badgeSheet.width===256 && modelSize()*px>=18.99")
        capture(game+'-fit')
        if i==1:
            run("by('details').checked=true;update()")
            assert run("return bombInfo(D.frames[29]).id===9")
            assert run("return overviewCards.some(c=>c.info.i===0&&c.info.target==='Krait')")
            assert run("const e=finishingShot(D.frames[29],29.2);return e[1]===9&&e[10]==='ONE TAP'&&e[11]===1&&e[13]===1")
            capture("wire-actions")
            assert run("return !lens.querySelector('[value=first]').hidden && by('focus').selectedIndex===0")
            # Same operator and shot through both real perspective projections.
            for lens in ("first","third"):
                run("lens.value='"+lens+"';lens.onchange()")
                assert run("""return following===0 && opts.vision===-1 && current===29.2 &&
                    eyes.isPerspectiveCamera && !hard(D.maps[0],eyes.position.x,eyes.position.z) &&
                    actorsAt[6] && actorsAt.every((a,i)=>!a||(D.frames[29].vision[0]&(1<<i))) &&
                    (opts.mode==='first'?!actorsAt[0]:actorsAt[0]&&shoulderDistance>0)""")
                assert run("""return stucco && stucco.map.image.width===512 &&
                    Object.values(land.list).some(m=>m.visible && m.material===stucco && m.count>0)""")
                capture("wire-"+lens)
            run("moments.value=cuts.findIndex(c=>c.game===1&&c.actor===9&&c.start===23);moments.onchange();toggle(false)")
            assert run("return opts.mode==='first'&&following===9&&current===23")
            run("slider.value=25.18;update()")
            assert run("""const f=D.frames[25],e=lensHit(f,25,9);
                if(e?.[2]!==4||e[10]!=='ONE TAP'||actorsAt[4])return false;
                const p=screen(...cell(e[7]),1.48);
                return p&&Math.abs(p[0]-sw/2)<.01&&Math.abs(p[1]-sh/2)<.01""")
            capture("one-tap")
            run("by('vision').selectedIndex=2;update()")
            assert run("return following>=6 && by('focus').options[0].disabled && opts.vision===1")
            run("by('vision').selectedIndex=0;fitMap()")
            run("slider.value=0;update()")
            # Attackers spawn south. Round 15 starts after the side switch.
            assert run("""const f=D.frames[0],south=6*Math.floor(f.relay[0]/6);
                const y=i=>project(f.u[i][0]/32,f.u[i][1]/32)[1];
                return f.relay[0]>=0&&[0,1,2,3,4,5].every(i=>y(south+i)>y(6-south+i))""")
            capture("wire-start")
            run("slider.value=29.2;update()")
            run("by('details').checked=false;update()")
        print(game, run("return [D.venue,current,opts.mode,sw,sh,px,by('feed').innerText]"))
        if i >= 2:
            continue
        page.touchscreen.tap(225, 420)
        assert run("return opts.mode==='free' && opts.zoom>3")
        run("by('fit').click();by('more').click();pan(17,76);by('less').click()")
        assert run("return opts.mode==='map' && opts.zoom===1 && !anchor")
        run("by('cast').click()")
        assert run("return opts.mode==='lineup' && new Set(rigs.map(r=>r.form)).size===12")
        capture(game+'-team')
        run("by('cast').click();by('rotate').click();by('restart').click()")
        end = time.monotonic()+60
        while time.monotonic()<end and not run("return current>0"):
            page.wait_for_timeout(250)
        assert run('toggle(false);return current>0 && current<D.frames.length')
        for w, h in [(920,400),(860,946),(946,860),(400,920)]:
            page.set_viewport_size(dict(width=w, height=h))
            info = run("""fitMap();
                const angles=[az===7*Math.PI/4];
                for(let r=0;r<8;r++){
                    opts.rotation=r;
                    camera(D.frames[0],0,0);
                    angles.push(Math.abs(az-r*Math.PI/4)<.001);
                    angles.push([...D.maps[0]].every((c,n)=>{
                        const [x,y]=project(...cell(n));
                        return c==='#'||(x>=0&&x<=sw&&y>=0&&y<=sh);
                    }));
                    // Same normalised displacement sent by the Android host.
                    const x=cx,z=cz;
                    Object.assign(opts,{zoom:4,mode:'free',panX:.125,panY:0});
                    camera(D.frames[0],0,0);
                    const [sx,sy]=project(x,z);
                    // A narrow rotated district can still fit across the entire
                    // width at 4x on a landscape phone. It must stay centred.
                    const fit=bounds(az,tilt,D.frames[0].map);
                    const travel=Math.min(sw/2,Math.max(0,(fit.width*px-sw)/2));
                    angles.push(Math.abs(sx-(sw/2-travel))<.1 && Math.abs(sy-sh/2)<.1);
                    delete opts.panX;delete opts.panY;
                    opts.zoom=1;opts.mode='map';
                }
                update();
                return [sw,sh,document.body.scrollWidth,document.body.scrollHeight,angles.every(Boolean)]""")
            if w == 920:
                run("by('details').checked=true;slider.value=D.tide?44.17:29.2;update()")
                capture(game+'-landscape')
                if game=='wire':
                    run("by('focus').selectedIndex=0;slider.value=29.2;lens.value='third';lens.onchange()")
                    capture('wire-shoulder-wide')
                    run("lens.value='first';lens.onchange()")
                    capture('wire-first-wide')
                    run("fitMap()")
                else:
                    run("launch(6);lens.value='follow';by('focus').selectedIndex=4;slider.value=43.52;lens.onchange()")
                    capture('lane-arc-wide')
                    run("launch(0)")
                run("by('details').checked=false;update()")
            print(game, info)
            assert info[0]==w and info[2]<=w and info[3]<=h and info[4]

        run("by('fit').click();slider.value=D.frames.length-1;update()")
        assert run("return current===D.frames.length-1")
        run("by('vision').selectedIndex=1;slider.value=D.tide?44.17:29.2;update()")
        assert run("return actorsAt.every((v,i)=>!v||sent(D.frames[Math.floor(current)],i))")
        run("by('vision').selectedIndex=0;rotation=1;update()")
        capture(game+'-combat')
    run("by('details').checked=true;by('district').selectedIndex=3;by('district').onchange()")
    assert run("return D===replays[7] && D.frames[current].bomb==='DEFUSING' && bombInfo(D.frames[current]).id===11")
    def half_bar(rgb):
        assert run("""const f=D.frames[current],bar=taskBar(f,current,bombInfo(f));
            if(!bar||bar.fraction!==.5)return false;
            const pixel=x=>Array.from(ctx.getImageData(x,bar.y+31,1,1).data).slice(0,3).join(',');
            return pixel(sw/2-25)==='%s'&&pixel(sw/2+25)==='68,83,101'""" % rgb)
    half_bar("128,237,190")
    capture("defusing")
    run("lens.value='third';by('focus').selectedIndex=11;lens.onchange()")
    half_bar("128,237,190")
    capture("defuse-shoulder")
    run("lens.value='follow';by('focus').selectedIndex=11;update()")
    assert run("return overviewCards.some(c=>c.i===11&&c.detailed&&c.info.bomb==='Defusing'&&c.info.action===D.frames[current].u[11][12])")
    half_bar("128,237,190")
    capture("defender-follow")
    run("by('model').click();slider.oninput()")
    assert run("return opts.mode==='pose' && opts.id===11")
    half_bar("128,237,190")
    capture("defender-pose")
    run("fitMap()")
    run("slider.value=D.frames.findIndex(f=>f.bomb==='PLANTING'&&f.relay[4]===2);update()")
    half_bar("255,209,107")
    capture("planting")
    run("lens.value='first';by('focus').selectedIndex=4;lens.onchange()")
    half_bar("255,209,107")
    capture("plant-eyes")
    run("fitMap()")
    run("slider.value=D.frames.findIndex(f=>f.bomb==='PLANTED');update()")
    assert run("return bombInfo(D.frames[current]).id===-1")
    capture("planted")
    run("slider.value=slider.max;update()")
    assert run("return D.frames[current].bomb==='DEFUSED'")
    capture("defused")
    assert not errors, errors
    browser.close()
    print('Verified offline replay controls and bounds')

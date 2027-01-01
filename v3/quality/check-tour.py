"""Exercise the real offline lab controls and canvas through four device layouts."""
from pathlib import Path
import json,shutil,sys
from playwright.sync_api import sync_playwright

lab=Path(sys.argv[1])
images=lab/'layouts'
images.mkdir(exist_ok=True)
errors=[]
checks=[]
with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=shutil.which('chromium'),args=[
        '--disable-accelerated-2d-canvas','--disable-background-networking','--disable-dev-shm-usage',
        '--enable-unsafe-swiftshader','--use-angle=swiftshader','--ignore-gpu-blocklist'])
    page=browser.new_page(offline=True,viewport=dict(width=400,height=920))
    page.set_default_timeout(360000)
    page.on('pageerror',lambda e: errors.append(str(e)))
    page.on('request',lambda r: errors.append(r.url[:80]) if not r.url.startswith('data:') else None)
    page.set_content((lab/'tour.html').read_text())
    for game,mode,actor in [(6,'follow','Willow'),(7,'third','Belt')]:
        if game==7:
            page.locator('#wire').click()
        page.wait_for_function('pilot.ready && paintReady && portraitReady')
        for w,h in [(400,920),(920,400),(860,946),(946,860)]:
            page.set_viewport_size(dict(width=w,height=h))
            state=page.evaluate("""async()=>{
                await new Promise(done=>requestAnimationFrame(()=>requestAnimationFrame(done)));
                const gl=gfx.getContext();
                const box=canvas.getBoundingClientRect();
                const studyRect=study.getBoundingClientRect();
                const shot=which===6?tracks[opts.id][Math.floor(current)].act:null;
                const ends=shot?[shot[6],shot[7]].map(n=>project(...cell(n),1.22)):[];
                return {ends, game:which, mode:lens.value, active:pilot.active(), time:current,
                    canvas:[box.width,box.height], ratio:sw/sh,
                    fits:document.body.scrollWidth<=innerWidth+1 && studyRect.right<=innerWidth+1 &&
                        studyRect.top>=0 && studyRect.bottom<=innerHeight+1 && studyRect.width>0,
                    error:gl.getError()};
            }""")
            state['screen']=[w,h]
            print(state,errors,flush=True)
            if (state['error'] or errors or state['game']!=game or state['mode']!=mode
                or actor not in state['active'] or not state['fits'] or min(state['canvas'])<100
                or abs(state['ratio']-state['canvas'][0]/state['canvas'][1])>.03):
                raise RuntimeError(state)
            if game==6 and (len(state['ends'])!=2 or any(not(15<=x<=w-15 and 15<=y<=state['canvas'][1]-15)
                          for x,y in state['ends'])):
                raise RuntimeError('Cast out of view')
            page.screenshot(path=images/f'{actor}-{w}.jpg',quality=94)
            checks.append(state)
    page.evaluate("openStudy('Belt · sight')")
    assert page.evaluate("lens.value==='first' && Math.abs(current-40.15)<.01")
    page.locator('#fit').click()
    assert page.evaluate("lens.value==='map'")
    for actor in ['Belt','Tide','Willow','Suri']:
        page.evaluate("name=>openStudy(name+' · portrait')",actor)
        page.wait_for_function("pilot.ready")
        page.evaluate('update()')
        state=page.evaluate('()=>[opts.mode,opts.zoom,pilot.active().join(),current]')
        assert state==['model',2,actor,7],state
        page.screenshot(path=images/(actor+'-portrait.jpg'),quality=95)
        box=page.locator('#hud').bounding_box()
        page.mouse.move(box['x']+.3*box['width'],box['y']+.5*box['height'])
        page.mouse.down()
        page.mouse.move(box['x']+.61*box['width'],box['y']+.5*box['height'])
        page.mouse.up()
        assert page.evaluate('Math.abs(opts.rotation-2.48)<.04 && current===7')
        print(actor,'portrait and drag OK',flush=True)
    browser.close()
if errors:raise RuntimeError(errors)
(lab/'layouts.json').write_text(json.dumps(checks,indent=2)+'\n')

"""Exercise the offline replay shortcuts. Provide a generated review HTML file."""
from pathlib import Path
import shutil
import sys

from playwright.sync_api import sync_playwright

html = Path(sys.argv[1]).read_text()
with sync_playwright() as playwright:
    browser = playwright.chromium.launch(
        executable_path=shutil.which("chromium"), headless=True,
        args=['--disable-background-networking', '--disable-dev-shm-usage',
              '--enable-unsafe-swiftshader', '--use-angle=swiftshader', '--ignore-gpu-blocklist'])
    page = browser.new_page(viewport={"width":400, "height":920}, offline=True, has_touch=True)
    errors = []
    page.on('pageerror', lambda ex: errors.append(str(ex)))
    page.on('console', lambda m: errors.append(m.text) if m.type == 'error' else None)
    page.set_content(html, timeout=185000)
    for w, h in [(400,920), (920,400), (860,946), (946,860), (360,740)]:
        page.set_viewport_size(dict(width=w, height=h))
        assert page.evaluate("""()=>{
          const h=document.querySelector('header');
          return h.clientWidth>=h.scrollWidth && document.body.scrollHeight<=innerHeight && area.offsetHeight>=210;
        }"""), (w, h)
    print('5 headers fit')
    page.set_viewport_size(dict(width=400, height=920))
    for name in ('Bronze Circuit', 'Snow Cleave', 'Shoulder', 'First person', 'Cover reload', 'Plant', 'Defuse', '100 HP one-tap', 'Chest hit · shoulder view', '6v6 · River clash', 'Corner peek · eyes', 'Corner peek · chase', 'Cinders · paths open', 'Behind the trees', 'Behind the wall'):
        result = page.evaluate("""name=>{
          const choice=Array.from(moments.options).find(o=>o.text.includes(name));
          if(!choice)throw Error('Missing '+name);
          moments.value=choice.value;
          const c=cuts[Number(choice.value)];
          moments.dispatchEvent(new Event('change'));
          const played=running;
          toggle(false);
          if(!played || which!==c.game || opts.id!==c.actor || current!==c.start || opts.mode!==c.mode || moments.value!=='')
            throw Error('Wrong jump '+name);
          if(name.startsWith('Behind the')&&(opts.rotation!==7||opts.mode!=='follow'||!actorsAt[c.actor]))
            throw Error('Wrong diagonal lens '+name);
          if(name==='100 HP one-tap'||name==='Chest hit · shoulder view'){
            const tick=c.start+2;
            slider.value=tick+.18;update();
            const hit=lensHit(D.frames[tick],tick,c.actor),full=name==='100 HP one-tap';
            if(!hit?.[14]||hit[15]!== (full?'HEAD':'CHEST')||full&&(hit[4]!==100||hit[11]!==1))
              throw Error('Wrong impact '+name);
            const p=screen(...contactPoint(hit),contactHeight(hit));
            if(!p||Math.hypot(p[0]-sw/2,p[1]-sh/2)>.01)throw Error('Impact out of view');
            return [c.actor,c.mode,current,hit[15]];
          }
          slider.value=c.start+1.45;
          update();
          if(name==='Cinders · paths open'){
            if(by('bankState').textContent||D.maps[D.frames[current|0].map][c.center]!=='#')throw Error('Early shortcut');
            slider.value=c.start+4;update();
            if(!by('bankState').textContent||D.maps[D.frames[current|0].map][c.center]!=='.')throw Error('Closed shortcut');
            return [current,shortcuts.length];
          }
          if(name==='6v6 · River clash'&&(which!==9||!by('bankState').textContent||D.width!==replays[6].width||D.height!==replays[6].height||D.venue!==replays[6].venue))
            throw Error('Wrong island');
          if(name==='Bronze Circuit'){
            const event=D.events.find(e=>e[9]===name&&e[0]===Math.floor(current));
            for(const id of [event[1],event[2]]){
              const [x,y]=project(...actorsAt[id],.84);
              if(x<25||x>sw-25||y<50||y>sh-30)throw Error('Clipped cast '+id+' at '+x+','+y+' on '+sw+'×'+sh);
            }
          }
          return [c.actor,c.mode,current];
        }""", name)
        print(name, result)
        if len(sys.argv)>2 and name in ('Bronze Circuit', 'Cover reload'):
            page.screenshot(path=Path(sys.argv[2])/(name.split()[0]+'.png'), timeout=180000)
        assert not errors, errors
    page.evaluate("""()=>{
      for(const side of [1,0]){
        by('vision').selectedIndex=side+1;
        by('vision').dispatchEvent(new Event('change'));
        if(!cuts.length||cuts.some(c=>Math.floor(c.actor/6)!==side))throw Error('Opposing view');
      }
      by('vision').selectedIndex=0;
      listMoments();
      fitMap();
    }""")
    assert not errors, errors
    browser.close()
    print('Passed cue and camera tests')

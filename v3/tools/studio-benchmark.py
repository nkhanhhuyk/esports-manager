"""Optional host diagnostic, not part of the app. Requires Python Playwright,
Chromium and the exported chapters from StudioTest. Run alongside neither
Gradle nor another benchmark. This does not measure an Android GPU.
"""
import json
import re
import shutil
from pathlib import Path
from playwright.sync_api import sync_playwright

app = Path(__file__).resolve().parents[1] / 'app'
stage = app / 'src/main/assets/studio'
folder = app / 'build/studio'
html = (stage/'index.html').read_text().replace("script-src 'self'", "script-src 'unsafe-inline'")
html = re.sub(r'<script src="([^"]+)"></script>',
              lambda m: '<script>' + (stage/m[1]).read_text() + '</script>', html)
with sync_playwright() as p:
    browser = p.chromium.launch(executable_path=shutil.which('chromium'), headless=True,
        args=['--disable-background-networking', '--disable-dev-shm-usage',
              '--enable-unsafe-swiftshader', '--use-angle=swiftshader', '--ignore-gpu-blocklist'])
    page = browser.new_page(viewport=dict(width=640, height=360), offline=True)
    page.set_content(html)
    for name in ['river', 'wire']:
        data = json.loads((folder/(name+'.json')).read_text())
        result = page.evaluate('''d=>{
            function done(){
                const gl=gfx.getContext();
                gl.readPixels(0,0,1,1,gl.RGBA,gl.UNSIGNED_BYTE,new Uint8Array(4));
            }
            const start=performance.now();
            loadGame(d);opts.mode="map";draw(0);done();
            const load=performance.now()-start,ms=[],calls=[],triangles=[];
            for(let k=0;k<d.frames.length;k++){
                const a=performance.now();draw(k);done();ms.push(performance.now()-a);
                calls.push(gfx.info.render.calls);triangles.push(gfx.info.render.triangles);
            }
            const gl=gfx.getContext(),info=gl.getExtension("WEBGL_debug_renderer_info");
            return {ms,load,calls,triangles,heap:performance.memory.usedJSHeapSize,
                    mem:gfx.info.memory,gpu:info?gl.getParameter(info.UNMASKED_RENDERER_WEBGL):"unknown"};
        }''', data)
        (folder/(name+'-perf.json')).write_text(json.dumps(result))
        for key in ['ms','calls','triangles']:
            values=sorted(result[key])
            print(name, key, len(values), values[len(values)//2], values[len(values)*95//100], max(values))
        print({key:v for key,v in result.items() if not isinstance(v,list)}, flush=True)
    browser.close()

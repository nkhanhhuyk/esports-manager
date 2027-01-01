"""Assemble a scratch-only, offline pilot. Never modify the WebView or Android assets."""
import json,sys,base64,hashlib,re
from pathlib import Path
lab=Path(sys.argv[1])
here=Path(__file__).resolve().parent
npm=lab/'node_modules/three'
assert json.loads((npm/'package.json').read_text())['version']=='0.160.0'
stage=here.parent/'app/src/main/assets/studio'
assert (npm/'build/three.min.js').read_bytes()==(stage/'three.min.js').read_bytes()
src=(lab/'base.html').read_text()
def patch(s,old,new):
    assert s.count(old)==1,old
    return s.replace(old,new)
loader=(npm/'examples/jsm/loaders/GLTFLoader.js').read_text()
loader=patch(loader,"import {\n\tAnimationClip","const {\n\tAnimationClip")
loader=patch(loader,"} from 'three';","} = THREE;")
loader=patch(loader,"import { toTrianglesDrawMode } from '../utils/BufferGeometryUtils.js';",
    "function toTrianglesDrawMode(){throw Error('Expected TRIANGLES')}")
loader=patch(loader,'export { GLTFLoader };','')
# Force the CSP-safe image path. No blobs, fetches, workers or external URIs.
loader=patch(loader,'new ImageBitmapLoader( this.options.manager )','new TextureLoader( this.options.manager )')
loader=patch(loader,'isObjectURL = true;', 'isObjectURL = false;')
loader=patch(loader,'sourceURI = URL.createObjectURL( blob );',"""let str='';
                const bytes=new Uint8Array(bufferView);
                for(let i=0;i<bytes.length;i+=8192)str+=String.fromCharCode(...bytes.subarray(i,i+8192));
                sourceURI = 'data:'+sourceDef.mimeType+';base64,'+btoa(str);""")
# Private review hooks, checked against the studio source in base.html.
src=patch(src,'if(quality&&px>23)for(let j=0;j<7;j++){','if(window.stoneBank(n,x,z,r,map))continue;\n    if(quality&&px>23)for(let j=0;j<7;j++){')
src=patch(src,'const steel=0x35414f,shell=0x948364;', 'if(window.freight(n,x,z,map,street,close))continue;\n   const steel=0x35414f,shell=0x948364;')
for before,after in [
 ('gfx.render(dynamic,eyes);','window.drawSun(eyes);gfx.render(dynamic,eyes);'),
 ('gfx.render(dynamic,cam);','window.drawSun(cam);gfx.render(dynamic,cam);'),
 ('swatch(2,512,false)','window.steelTile()'),
 ('[20,34,44,54][quality]','[20,42,62,66][quality]'),
 ('#edc97d38','#edc97d12'),('#ffda8729','#ffda8710'),('#1244405a','#12444026'),
 ('industrial?0xb6cfeb','industrial?(r>.38?0xffede1:0xf9faff)'),
 ('-.504+.047*kick','-.585+.047*kick'),
 ('-.139-.102*rise','-.098-.102*rise'),
 ("for(let j=0;j<11;j++)oval(j*.09-.52,sign*(1.199+.421*rnd(s+j)),.078,.023,j%3?'#bfd75e61':'#1a3c3587',sign*(.282+j*.184));",
  "window.laneGrass(g,s,sign);"),
 ('#19294a41','#19294a03'),
 ('#486929f3','#48692985'),
 ('#b2aa5666','#b2aa5622'),
 ('#887c50b3','#887c507c')]:
    src=patch(src,before,after)
sheets={n:'data:image/webp;base64,'+base64.b64encode((here/'textures'/(n+'.webp')).read_bytes()).decode()
        for n in ('fronds','paving','port')}
environment='const paints='+json.dumps(sheets)+';\n'+(here/'biome.js').read_text()
payload={}
for r in json.loads((lab/'validation.json').read_text()):
    assert r['file'] in ('Willow','Suri','Tide','Belt') and not r['numErrors']
    raw=(lab/(r['file']+'.glb')).read_bytes()
    assert hashlib.sha256(raw).hexdigest()==r['sha256']
    meta=json.loads(raw[20:20+int.from_bytes(raw[12:16],'little')])
    assert all('uri' not in a for a in meta['images']+meta['buffers'])
    assert all(i['mimeType']=='image/png' for i in meta['images'])
    payload[r['file']]=base64.b64encode(raw).decode()
script='(()=>{\n/* '+(npm/'LICENSE').read_text()+'*/\n'+loader+'\nconst bundle='+json.dumps(payload)+';\n'+environment+'\n'+(here/'surfaces.js').read_text()+'\n'+(here/'pilot.js').read_text()+'\n})();\n'
src=patch(src,"const by=id=>document",script.replace('</script>',r'<\/script>')+"const by=id=>document")
src=patch(src,'<title>V3 · Match studio','<title>V3 · Four-character study')
src=patch(src,"new ResizeObserver(",(here/"controls.js").read_text()+"\nnew ResizeObserver(")
(lab/'pilot.html').write_text(src)

# Keep the reviewed pilot immutable for the timing and paired capture runs.
# This second entry point changes only the initial camera and study shortcuts.
tour=(here/'tour.js').read_text()
framed=patch(src,' width=min(fit.span,width/opts.zoom);',
    ' width=min(fit.span,width/opts.zoom);\n if(window.frameExchange)[x,z,width]=window.frameExchange(f,k,t,x,z,width);')
(lab/'tour.html').write_text(patch(framed,'</body></html>','<script>'+tour+'</script></body></html>'))

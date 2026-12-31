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
payload={}
for r in json.loads((lab/'validation.json').read_text()):
    assert r['file'] in ('Willow','Suri','Tide','Belt') and not r['numErrors']
    raw=(lab/(r['file']+'.glb')).read_bytes()
    assert hashlib.sha256(raw).hexdigest()==r['sha256']
    meta=json.loads(raw[20:20+int.from_bytes(raw[12:16],'little')])
    assert all('uri' not in a for a in meta['images']+meta['buffers'])
    assert all(i['mimeType']=='image/png' for i in meta['images'])
    payload[r['file']]=base64.b64encode(raw).decode()
script='(()=>{\n/* '+(npm/'LICENSE').read_text()+'*/\n'+loader+'\nconst bundle='+json.dumps(payload)+';\n'+(here/'surfaces.js').read_text()+'\n'+(here/'pilot.js').read_text()+'\n})();\n'
src=patch(src,"const by=id=>document",script.replace('</script>',r'<\/script>')+"const by=id=>document")
src=patch(src,'<title>V3 · Match studio','<title>V3 · Four-character study')
src=patch(src,"new ResizeObserver(",(here/"controls.js").read_text()+"\nnew ResizeObserver(")
(lab/'pilot.html').write_text(src)

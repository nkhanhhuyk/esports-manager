"""Audit captured sequences. Fails for missing frames, mismatched shots or a substituted replay."""
from pathlib import Path
import sys, hashlib, json, math, base64

lab=Path(sys.argv[1])
studio=Path(__file__).resolve().parents[1]/'app/build/studio'
def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
def require(condition,label):
    if not condition:raise ValueError(label)
results={}
for name in ('pre','post','Sundertide','Breachwire'):
    directory=lab/name
    plan=json.loads((directory/'shots.json').read_text())
    require(len(plan)==(36 if name in ('pre','post') else 241),name)
    if name=='post':
        require(plan==json.loads((lab/'pre/shots.json').read_text()),'capture plan changed')
    if name in ('Sundertide','Breachwire'):
        require(plan==json.loads((lab/(name+'.json')).read_text()),'wrong recording')
        require([s[3] for s in plan]==[i*.25 for i in range(241)],'non-linear playback')
    hashes=[]
    for i,shot in enumerate(plan):
        file=directory/f'{i:03}.jpg'
        require(file.stat().st_size>2500,'blank frame')
        hashes.append(digest(file))
    results[name]=dict(count=len(hashes),different=len(set(hashes)))
    if name in ('Sundertide','Breachwire'):
        require(len(set(hashes))>220,'static recording')
        results[name]['sha256']=digest(lab/(name+'.mp4'))
# Compare the complete ordered list. A reordered clip would silently change
# which match a numeric study cut displays, even if every JSON was present.
summary={}
clips=('river','wire','cinnabar','lantern_row','opening','return','lane','defuse','firefight','clash')
replays=[]
for clip in clips:
    path=studio/(clip+'.json')
    replay=json.loads(path.read_text())
    replays.append(replay)
    summary[clip]=dict(sha256=digest(path),venue=replay['venue'],chapter=replay['chapter'],
                       frames=len(replay['frames']),events=len(replay['events']))
pages=['base','pilot','tour']
results['guidedLabSHA256']=digest(lab/'tour.html')
if (lab/'previous.html').exists():
    pages.append('previous')
    results['previousLabSHA256']=digest(lab/'previous.html')
for page in pages:
    text=(lab/(page+'.html')).read_text()
    embedded,_=json.JSONDecoder().raw_decode(text.split('const replays=',1)[1])
    require(embedded==replays,page+' changed replay data or ordering')
    if page in ('pilot','tour'):
        bundle,_=json.JSONDecoder().raw_decode(text.split('const bundle=',1)[1])
        expected=json.loads((lab/'validation.json').read_text())
        sheets,_=json.JSONDecoder().raw_decode(text.split('const paints=',1)[1])
        require(set(sheets)=={'fronds','paving','port'},'terrain swatches')
        for name,uri in sheets.items():
            kind,data=uri.split(',',1)
            source=Path(__file__).resolve().parent/'textures'/(name+'.webp')
            require(kind=='data:image/webp;base64' and base64.b64decode(data,validate=True)==source.read_bytes(),
                    'surface mismatch '+name)
        require(set(bundle)=={r['file'] for r in expected}=={'Willow','Suri','Belt','Tide'},'roster')
        for row in expected:
            raw=base64.b64decode(bundle[row['file']],validate=True)
            require(hashlib.sha256(raw).hexdigest()==row['sha256'],row['file']+' changed')
results['replays']=summary
results['gallerySHA256']=digest(lab/'comparison.html')
measurements=json.loads((lab/'post/audit.json').read_text())
require(measurements['viewport']==[400,580],'timing viewport changed')
results['timingViewport']=measurements['viewport']
results['order']=measurements['order']
for name in ('legacyCast','candidate'):
    rows=measurements[name]
    def percentile(p):
        return round(sorted(r['ms'] for r in rows)[math.ceil(p*len(rows))-1],2)
    results[name]=dict(samples=len(rows),p50=percentile(.5),p95=percentile(.95),p99=percentile(.99),
                       peak={k:max(r[k] for r in rows) for k in ('geometries','textures','calls','triangles')})
results['labSHA256']=digest(lab/'pilot.html')
results['baselineSHA256']=digest(lab/'base.html')
print(json.dumps(results,indent=2))

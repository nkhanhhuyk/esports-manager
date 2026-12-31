"""Audit captured sequences. Fails for missing frames, mismatched shots or a substituted replay."""
from pathlib import Path
import sys, hashlib, json, math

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
    require(len(plan)==(36 if name in ('pre','post') else 121),name)
    if name=='post':
        require(plan==json.loads((lab/'pre/shots.json').read_text()),'capture plan changed')
    if name in ('Sundertide','Breachwire'):
        require(plan==json.loads((lab/(name+'.json')).read_text()),'wrong recording')
        require([s[3] for s in plan]==[i*.5 for i in range(121)],'non-linear playback')
    hashes=[]
    for i,shot in enumerate(plan):
        file=directory/f'{i:03}.jpg'
        require(file.stat().st_size>2500,'blank frame')
        hashes.append(digest(file))
    results[name]=dict(count=len(hashes),different=len(set(hashes)))
    if name in ('Sundertide','Breachwire'):
        require(len(set(hashes))>110,'static recording')
        results[name]['sha256']=digest(lab/(name+'.mp4'))
summary={}
for clip in ('lane','clash','defuse','firefight'):
    path=studio/(clip+'.json')
    replay=json.loads(path.read_text())
    for page in ('base','pilot'):
        require(json.dumps(replay,separators=(',',':')).replace('<',r'\u003c') in (lab/(page+'.html')).read_text(),clip)
    summary[clip]=dict(sha256=digest(path),venue=replay['venue'],chapter=replay['chapter'],
                       frames=len(replay['frames']),events=len(replay['events']))
results['replays']=summary
measurements=json.loads((lab/'post/audit.json').read_text())
for name in ('legacyCast','candidate'):
    rows=measurements[name]
    def percentile(p):
        return round(sorted(r['ms'] for r in rows)[math.ceil(p*len(rows))-1],2)
    results[name]=dict(samples=len(rows),p50=percentile(.5),p95=percentile(.95),p99=percentile(.99),
                       peak={k:max(r[k] for r in rows) for k in ('geometries','textures','calls','triangles')})
results['labSHA256']=digest(lab/'pilot.html')
results['baselineSHA256']=digest(lab/'base.html')
print(json.dumps(results,indent=2))

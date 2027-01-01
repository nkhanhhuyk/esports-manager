"""Account for payload and GPU inputs. Check the exported animation, not only clip names."""
from pathlib import Path
import hashlib,json,struct,sys

lab=Path(sys.argv[1])
def check(ok,label):
    if not ok:
        raise ValueError(label)

def inspect(record):
    name=record['file']
    raw=(lab/(name+'.glb')).read_bytes()
    check(hashlib.sha256(raw).hexdigest()==record['sha256'],name+' GLB hash')
    length,=struct.unpack_from('<I',raw,12)
    doc=json.loads(raw[20:20+length])
    data=memoryview(raw)[28+length:]
    nodes=doc['nodes']
    def view(i):
        v=doc['bufferViews'][i]
        start=v.get('byteOffset',0)
        return data[start:start+v['byteLength']]
    def values(i):
        a=doc['accessors'][i]
        kind={5121:'B',5123:'H',5125:'I',5126:'f'}[a['componentType']]
        size={'SCALAR':1,'VEC2':2,'VEC3':3,'VEC4':4}[a['type']]
        unpack=struct.Struct('<'+kind*size)
        idx=a['bufferView']
        b=view(idx)
        stride=doc['bufferViews'][idx].get('byteStride',unpack.size)
        offset=a.get('byteOffset',0)
        for k in range(a['count']):
            yield unpack.unpack_from(b,offset+k*stride)
    textures=0
    for item in doc['images']:
        png=view(item['bufferView'])
        check(bytes(png[:8])==b'\x89PNG\r\n\x1a\n','embedded PNG')
        width,height=struct.unpack_from('>II',png,16)
        check((width,height) in [(1024,1024),(256,256)],'atlas dimensions')
        while width:
            textures+=width*height*4
            width//=2
            height//=2
    meshes={}
    for node in nodes:
        if 'mesh' not in node:continue
        lod=node['name']
        mesh=doc['meshes'][node['mesh']]['primitives'][0]
        attrs=mesh['attributes']
        joints=doc['skins'][node['skin']]['joints']
        count=doc['accessors'][attrs['POSITION']]['count']
        for j,w in zip(values(attrs['JOINTS_0']),values(attrs['WEIGHTS_0']),strict=True):
            check(max(j)<len(joints) and min(w)>=0 and abs(1-sum(w))<.001,name+' skin')
        views={doc['accessors'][i]['bufferView'] for i in [mesh['indices'],*attrs.values()]}
        meshes[lod]=dict(vertices=count,bufferBytes=sum(len(view(i)) for i in views))
    moving={}
    for clip in doc['animations']:
        key=clip['name']
        changed=set()
        for c in clip['channels']:
            if c['target']['path']!='rotation':continue
            out=clip['samplers'][c['sampler']]['output']
            turns=list(values(out))
            # q and -q encode the same rotation.
            if any(abs(sum(a*b for a,b in zip(turns[0],q)))<.99995 for q in turns[1:]):
                changed.add(nodes[c['target']['node']]['name'])
        if key in ('walk','strafe','run'):
            check({'ThighL','ThighR','ShinL','ShinR'}<=changed,key+' has no stride')
        if key in ('attack','cast','reload'):
            check('ForeR' in changed or 'UpperR' in changed,key+' arm action')
        check(changed,key+' static')
        moving[key]=len(changed)
    check(len(meshes)==3 and len(moving)==10,name+' missing LOD or clip')
    return dict(glbBytes=len(raw),levels=meshes,mipmappedRGBA8Bytes=textures,
                rotatingJoints=moving)

out={r['file']:inspect(r) for r in json.loads((lab/'validation.json').read_text())}
(lab/'rigs.json').write_text(json.dumps(out,indent=2)+'\n')
for name,obj in out.items():
    print(name,obj['glbBytes'],obj['levels']['Near'],obj['mipmappedRGBA8Bytes'],obj['rotatingJoints'])

// Run beside the pinned dependencies. No remote resources, codecs or textures.
import fs from 'node:fs';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { NodeIO } from '@gltf-transform/core';
import { dedup, prune } from '@gltf-transform/functions';
import validate from 'gltf-validator';

const io=new NodeIO();
const records=[];
for(const file of ['Belt','Tide','Willow','Suri']){
    const raw=fs.readFileSync('assets/'+file+'.glb');
    const doc=await io.readBinary(raw);
    // Blender parents the three skins to its identity armature object. glTF expects scene roots.
    const scene=doc.getRoot().listScenes()[0];
    for(const n of doc.getRoot().listNodes().filter(n=>n.getSkin())){
        const parent=n.getParentNode();
        assert.deepEqual(Array.from(parent.getMatrix()),[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]);
        parent.removeChild(n);scene.addChild(n);
    }
    await doc.transform(dedup(),prune({keepLeaves:true}));
    const root=doc.getRoot();
    const out=await io.writeBinary(doc);
    const result=await validate.validateBytes(out,{uri:file+'.glb'});
    const {numErrors,numWarnings,messages}=result.issues;
    console.log(file,numErrors,numWarnings,messages.slice(0,2));
    const names=root.listNodes().map(n=>n.getName());
    const clips=root.listAnimations().map(a=>a.getName());
    for(const key of ['Head','Support','Grip','Back','Near','Mid','Far'])assert(names.includes(key),key);
    for(const key of ['idle','walk','strafe','run','cast','attack','reload','objective','death','hit'])assert(clips.includes(key),key);
    assert(root.listMaterials()[0].getBaseColorTexture());
    assert(root.listMaterials()[0].getMetallicRoughnessTexture());
    const tris={};
    for(const node of root.listNodes().filter(n=>n.getMesh())){
        const prim=node.getMesh().listPrimitives()[0];
        assert.equal(node.getSkin().listJoints().length,20);
        assert(prim.getAttribute('WEIGHTS_0') && prim.getAttribute('TEXCOORD_0'));
        tris[node.getName()]=prim.getIndices().getCount()/3;
    }
    assert(tris.Far<tris.Mid&&tris.Mid<tris.Near);
    fs.writeFileSync(file+'.glb',out);
    records.push({file,sha256:createHash('sha256').update(out).digest('hex'),tris,raw:raw.length,
        bytes:out.length,clips,numErrors,numWarnings,images:result.info.images});
}
fs.writeFileSync('validation.json',JSON.stringify(records,null,2)+'\n');
assert(records.every(r=>!r.numErrors));

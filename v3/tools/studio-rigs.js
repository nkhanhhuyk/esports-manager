// Exhaust the renderer's supported ID and class combinations, including
// combinations absent from today's drafts. Geometry only. Chromium WebGL
// in studio-check.py exercises the real instanced drawing path separately.
()=>{
 if(!wardrobe.vertexColors)throw Error("Costume finish lost its painted vertex colours");
 const schools=['TANK','BRUISER','FIGHTER','MAGE','ASSASSIN','MARKSMAN','ENCHANTER'];
 const roles=['ASSAULT','RECON','CONTROL','SENTINEL','BREACH','UTILITY'];
 let models=0,parts=0;
 function validate(mesh){
  if(!mesh.attributes.position.count)throw Error("Empty costume part");
  for(const name of Object.keys(mesh.attributes)){
   const attr=mesh.getAttribute(name);
   if(!attr||!attr.array.every(Number.isFinite))throw Error('Invalid geometry '+name);
  }
  if(mesh.index&&mesh.index.array.some(i=>i>=mesh.attributes.position.count))throw Error('Invalid triangle');
 }
 for(const mesh of [...Object.values(geos),...Object.values(distant)])validate(mesh);
 const batch=batches,previous=rigs;
 rigs=null;
 batches={part(shape,color,tr,m){
  if(!geos[shape]||!Number.isInteger(color)||!tr.elements.every(Number.isFinite)||!m?.isMaterial)
    throw Error('Invalid '+shape+' in rig '+models);
  parts++;
 }};
 try{
  for(const scene of [true,false]){
   tide=scene;
   for(let id=0;id<(scene?120:72);id++)for(const role of scene?schools:roles){
    clearCast();
    const p=design([id,'Check',role],0),u=[0,0,20,20,0,0,0,id%5];
    for(const q of [0,3]){
     quality=q;
     px=q?69:6;
     opts={mode:q?'follow':'map',fx:.8};
     const act={type:scene?(q?'SLASH':'STORM'):'FIRE',release:.61,weight:.87,flash:.61};
     figure(p,id%12,u,4,3,.32,3.35,.72,.66,act,.21,0,1,0,1,-.72);
     if(depth!==0)throw Error('Unbalanced '+id+' '+role);
     models++;
    }
    const train=scene&&['medusa','manta','stag','fan'].includes(p.form);
    if(!Number.isInteger(p.face)||p.face<0||p.face>15||((p.face<8)!==scene)||
      design([id,'Other side',role],10).face!==p.face) throw Error('Portrait mismatch '+id);
    const expected=['visage0','cast0hair','cast0torso','cast0left','cast0right','cast0foot'];
    if(train)expected.push('cast0train');
    for(const k of expected)for(const lod of [0,1])if(!castMeshes.has(k+lod))throw Error('Missing '+k+lod);
    for(const k of castMeshes)validate(geos[k]);
   }
  }
  for(let i=0;i<5;i++)gun(i,.5,gold,true);
  for(const kind of [1,2,5,6])garrison(kind,blue,3);
  for(const bow of [true,false])retinue(bow,true,3,0,false,.42,red,.71,1);
  if(depth||!parts)throw Error('Unbalanced prop');
 }finally{clearCast();batches=batch;rigs=previous}
 return {models,parts};
}

// Isolated rig pass. Preserve the production contact, smoke, frustum and reveal decisions.
const actorsById=new Map(), original=figure, reset=people.begin;
const palette={Willow:0x3ad6c9,Suri:0xff8051,Tide:0x37cdda,Belt:0xf5a647};
const castIds={Willow:16,Suri:27,Belt:47,Tide:44};
const pending=new Map();
const pilot=window.pilot={ready:false,enabled:true,active:()=>[...actorsById].filter(([,v])=>v.root.visible).map(([name])=>name)};
const loader=new GLTFLoader();
async function prepare(name){
 const bytes=Uint8Array.from(atob(bundle[name]),c=>c.charCodeAt(0));
 const glb=await loader.parseAsync(bytes.buffer,'');
 const root=glb.scene, mixer=new T.AnimationMixer(root), actions={};
 const part=id=>root.getObjectByName(id);
 for(const clip of glb.animations){
   // Lower-body tracks remain distance-driven during a moving cast or reload.
   // Split at import. Both layers bind to the same skeleton with disjoint tracks.
   const leg=track=>/^(Thigh|Shin|Foot|Hem)/.test(track.name);
   for(const [suffix,filter] of [['',t=>!leg(t)],['Legs',leg]]){
    const layer=new T.AnimationClip(clip.name+suffix,clip.duration,clip.tracks.filter(filter));
    const action=actions[layer.name]=mixer.clipAction(layer);
    action.play();action.paused=true;
   }
 }
 const levels=['Near','Mid','Far'].map(part);
 for(const mesh of levels){
   mesh.frustumCulled=false;mesh.material.side=T.FrontSide;
   mesh.material.roughness=.91;weave(mesh.material);
 }
 root.visible=false;root.matrixAutoUpdate=false;
 stage.add(root);
 actorsById.set(name,{root,actions,mixer,levels,wrist:part('Grip'),head:part('Head'),
  mount:(name==='Belt'||name==='Tide')?supportRig(part):null});
}
function release(key){
 const entry=actorsById.get(key);
 if(!entry)return;
 const {root,mixer,levels}=entry;
 for(const mesh of entry.gloves||[]){hands.remove(mesh);mesh.geometry.dispose()}
 stage.remove(root);mixer.stopAllAction();mixer.uncacheRoot(root);
 const resources=new Set();
 for(const mesh of levels){
  const mat=mesh.material;
  for(const obj of [mat,mat.map,mat.metalnessMap,mat.roughnessMap,mesh.geometry,mesh.skeleton])if(obj)resources.add(obj);
 }
 for(const res of resources)res.dispose();
 actorsById.delete(key);
}
pilot.dispose=()=>{for(const key of actorsById.keys())release(key)};
let roster=null;
function sync(){
 const needed=D.cast.filter(c=>castIds[c[1]]===c[0]).map(c=>c[1]);
 const stamp=needed.join(',');
 if(roster===stamp)return;
 roster=stamp;pilot.ready=false;
 for(const key of actorsById.keys())if(!needed.includes(key))release(key);
 for(const name of needed)if(!actorsById.has(name)&&!pending.has(name)){
   const promise=prepare(name).catch(e=>console.error('GLB fallback',name,e.message)).finally(()=>pending.delete(name));
   pending.set(name,promise);
 }
 Promise.all([terrainReady,...pending.values()]).then(()=>{
  if(stamp!==roster)return;
  for(const key of actorsById.keys())if(!needed.includes(key))release(key);
  pilot.ready=true;draw(current);
 });
}
const oldLoad=loadGame;
loadGame=function(...args){oldLoad(...args);sync()};
people.begin=function(){for(const {root} of actorsById.values())root.visible=false;return reset.call(this)};
behindCover.vertexShader=behindCover.vertexShader.replace('void main(){',`
 #include <skinning_pars_vertex>
 void main(){`).replace('vec4 p=vec4(position,1.);',`
 #include <skinbase_vertex>
 #include <begin_vertex>
 #include <skinning_vertex>
 vec4 p=vec4(transformed,1.);`);
// Fit both arms to the same articulated receiver. The rig's joints use
// Blender Z-up local axes. Solve in model space so turns and LOD don't
// change either hand's contact point. Keep the mixer pose for restoration
// (an unchanged action time can make Three skip the next track write).
function supportRig(part){
 const basis=new T.Quaternion().setFromAxisAngle(new T.Vector3(1,0,0),-PI/2);
 const arms=[1,-1].map(sign=>{
  const id=sign===1?'R':'L';
  const bones=['Upper','Fore','Hand'].map(k=>part(k+id));
  const axes=bones.slice(1).map(b=>b.position.clone().applyQuaternion(basis));
  const lengths=axes.map(v=>v.length());
  return {sign,bones,axes:axes.map(v=>v.normalize()),lengths,pose:bones.map(()=>new T.Quaternion())};
 });
 const inverse=new T.Matrix4(),rotation=new T.Quaternion(),parent=new T.Quaternion();
 const axis=new T.Vector3(),bend=new T.Vector3(),toward=new T.Vector3();
 const jointPos=new T.Vector3(),target=new T.Vector3(),hand=new T.Quaternion(),gunTurn=new T.Quaternion();
 const origin=new T.Vector3(),turn=new T.Euler(),world=new T.Quaternion();
 let changed=false;
 function reset(){
  if(!changed)return;
  for(const {bones,pose} of arms)for(let i=0;i<3;i++)bones[i].quaternion.copy(pose[i]);
  changed=false;
 }
 function seat(root,model,flash,tilt,run){
  inverse.copy(root.matrixWorld).invert();
  world.setFromRotationMatrix(rotationFrame.extractRotation(root.matrixWorld));
  const pitch=-.17*flash-.43*tilt+.11*run,roll=.46*tilt;
  gunTurn.setFromEuler(turn.set(pitch,0,roll,'YXZ'));
  origin.setFromMatrixPosition(arms[0].bones[0].matrixWorld).applyMatrix4(inverse);
  origin.set(.057-.032*tilt,origin.y+.008-.085*tilt-.03*run,origin.z+.253+.018*run);
  for(const arm of arms){
   const {sign,bones,axes,lengths:[a,b],pose}=arm;
   const [shoulder,elbow,wrist]=bones;
   for(let i=0;i<3;i++)pose[i].copy(bones[i].quaternion);
   const support=sign<0,pistol=model===0;
   // The support hand leaves the fore-end for the magazine during the
   // same reload phase that removes the magazine from the gun mesh.
   if(!support)target.set(.021,-.076,.005);
   else if(pistol)target.set(-.035,-.108,.045);
   else target.set(-.049,-.017-.179*tilt,lerp(min(.207,barrels[model]*.34),.16,tilt));
   target.applyQuaternion(gunTurn).add(origin);
   hand.setFromEuler(turn.set(support?-1.31:-.81,sign*.11,support?-.25:.09,'YXZ')).premultiply(gunTurn);
   target.sub(axis.set(0,-.069,.017).applyQuaternion(hand));
   jointPos.setFromMatrixPosition(shoulder.matrixWorld).applyMatrix4(inverse);
   axis.copy(target).sub(jointPos);
   const d=clip(axis.length(),abs(a-b)+.001,a+b-.001);
   axis.normalize();
   const along=(d*d+a*a-b*b)/(2*d);
   bend.set(sign*(support?.23:.68),-1,-.33);
   bend.addScaledVector(axis,-bend.dot(axis)).normalize().multiplyScalar(sqrt(max(0,a*a-along*along)));
   shoulder.parent.getWorldQuaternion(parent);
   for(let i=0;i<3;i++){
    if(i===2)rotation.copy(hand);
    else {
     toward.copy(axis).multiplyScalar(i?d-along:along).addScaledVector(bend,i?-1:1);
     rotation.setFromUnitVectors(axes[i],toward.normalize());
    }
    rotation.multiply(basis).premultiply(world);
    bones[i].quaternion.copy(parent.invert()).multiply(rotation);
    parent.copy(rotation);
   }
   shoulder.updateMatrixWorld(true);
  }
  changed=true;
  return origin;
 }
 const rotationFrame=new T.Matrix4();
 return {reset,seat};
}
const gripPosition=new T.Vector3(), local=new T.Matrix4();
figure=function(p,i,u,x,z,yaw,time,stride,run,action,pain,fallen,scale,channel,spawn,travel=0,reload=0,lean=0,steer=0){
 const name=D.cast[i][1], rig=actorsById.get(name);
 if(!pilot.enabled||!rig||castIds[name]!==D.cast[i][0])return original(...arguments);
 const {root,mixer,actions,levels,head,wrist}=rig;
 const large=groundView()||['pose','model','lineup'].includes(opts.mode);
 const lod=quality===0?2:large||px*scale>56?0:px*scale>20?1:2;
 levels.forEach((mesh,j)=>mesh.visible=j===lod);
 joint(x,.011,z,0,PI/2-yaw,0,scale*spawn);
 shade(.94);
 root.visible=true;root.matrix.copy(joints[depth]);root.matrixWorldNeedsUpdate=true;
 const type=action?.type,phase=action?.phase||0;
 const casting=type&&!['FIRE','ARROW','SLASH','RELOAD','DISARM','PLANT','BOMB'].includes(type);
 const loading=reload>0&&reload<1;
 const side=smooth(clip((abs(sin(travel))-.34)/.58));
 const cycle=distance=>(distance%1+1)%1;
 const gait=cycle(stride/2.12*(cos(travel)<0?-1:1));
 const across=cycle(stride/1.62*(sin(travel)>0?-1:1));
 for(const a of Object.values(actions))a.weight=0;
 function sample(label,t,weight){
  const a=actions[label];a.time=t*a.getClip().duration;a.weight=weight;
 }
 const weight=fallen?0:channel||loading?1:action?min(1,Math.sin(PI*phase)*3):0;
 const hit=clip(pain,0,.72)*(1-weight);
 for(const suffix of ['','Legs']){
  const moving=suffix?clip(run)*.95:0;
  const effort=weight*(1-moving), flinch=hit*(1-moving);
  const base=(1-flinch-effort)*(1-fallen);
  const sprint=smooth(clip((run-.48)/.45));
  sample('idle'+suffix,(time/9+i*.37)%1,(1-run)*base);
  sample('walk'+suffix,gait,run*(1-sprint)*(1-side)*base);
  sample('run'+suffix,gait,run*sprint*(1-side)*base);
  sample('strafe'+suffix,across,run*side*base);
  if(effort)sample((channel?'objective':loading?'reload':casting?'cast':'attack')+suffix,
    channel?.5:loading?reload:phase,effort*(1-fallen));
  if(flinch)sample('hit'+suffix,.5,flinch*(1-fallen));
  if(fallen)sample('death'+suffix,fallen,fallen);
 }
 rig.mount?.reset();
 mixer.update(0);
 root.updateMatrixWorld(true);
 spellLight(rig,action,scale);
 if(!tide){
  local.copy(root.matrixWorld).invert().multiply(wrist.matrixWorld);
  gripPosition.setFromMatrixPosition(local);
  const tilt=loading?sin(reload*PI):0;
  const kick=action?.flash||0;
  const fitted=rig.mount&&!channel&&!casting&&!fallen&&scale*spawn>.001;
  const at=fitted?rig.mount.seat(root,u[7],kick,tilt,run):gripPosition;
  joint(at.x,at.y+(fitted?0:.069),at.z,
    -.17*kick-.43*tilt+(fitted?.11*run:0),0,.46*tilt);
  if(channel)terminal(D.frames[Math.floor(time)].bomb==='PLANTING',time,true);
  else if(casting)device(type,phase,palette[name]);
  else gun(u[7],(action?.flash||0)*opts.fx,palette[name],lod===0,tilt);
  end();
 }
 end();
};

// First-person hands are cut from the character's near UV mesh. Each hand
// is rigidly weighted to its own joint. Reuse the camera rig for the stock,
// trigger, reload magazine, equipment and two-handed relay poses.
function gloveMesh(rig,side){
 const body=rig.levels[0],g=body.geometry;
 const id=body.skeleton.bones.findIndex(b=>b.name==='Hand'+side);
 const acc=g.attributes,indices=[];
 for(let i=0;i<g.index.count;i+=3){
  const a=g.index.getX(i),b=g.index.getX(i+1),c=g.index.getX(i+2);
  if([a,b,c].every(j=>acc.skinIndex.getX(j)===id))indices.push(a,b,c);
 }
 if(!indices.length)throw Error('No glove bound to wrist');
 const geo=new T.BufferGeometry();
 for(const kind of ['position','normal','uv']){
   const src=acc[kind],data=[];
   for(const i of indices){
    data.push(src.getX(i),src.getY(i));
    if(src.itemSize===3)data.push(src.getZ(i));
   }
   geo.setAttribute(kind,new T.Float32BufferAttribute(data,src.itemSize));
 }
 geo.computeBoundingBox();
 geo.translate(...geo.boundingBox.getCenter(new T.Vector3()).negate().toArray());
 const mesh=new T.Mesh(geo,body.material);
 mesh.matrixAutoUpdate=false;mesh.frustumCulled=false;hands.add(mesh);
 return mesh;
}
let localHands=null,handIndex=0;
const standardGear=heldGear,standardGlove=glove;
heldGear=function(m,u,p,t){
 for(const rig of actorsById.values())for(const mesh of rig.gloves||[])mesh.visible=false;
 const slot=rigs.indexOf(p),name=D.cast[slot]?.[1];
 const rig=pilot.enabled&&actorsById.get(name);
 if(rig&&!rig.gloves)rig.gloves=['R','L'].map(side=>gloveMesh(rig,side));
 localHands=rig?.gloves;handIndex=0;
 try{standardGear(m,u,p,t)}finally{localHands=null}
};
glove=function(c,x,y,z,turn){
 if(!localHands)return standardGlove(c,x,y,z,turn);
 const mesh=localHands[handIndex++];
 mesh.visible=true;mesh.matrix.copy(pose(x,y,z,-.32,turn,.08,1.49,1.07,1.43));
 mesh.matrixWorldNeedsUpdate=true;
};

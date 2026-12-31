'use strict';
// Common orthographic stage. All world coordinates are simulation tiles.
// Batch hard surfaces by geometry and material. Near-view clothing uses
// the continuous joint surfaces in motion.js.
const T=THREE, PI=Math.PI, tau=2*PI, {sin,cos,abs,min,max,sqrt}=Math;
const clip=(v,a=0,b=1)=>max(a,min(v,b)), lerp=(a,b,t)=>a+(b-a)*t;
const wrap=a=>Math.atan2(sin(a),cos(a)), smooth=t=>t*t*(3-2*t);
const blue=0x459ce5, red=0xd95050, gold=0xd6b454, heal=0x5dba83, arcane=0x9d79ce, hot=0xde8b48;
const ink=0x202735, ivory=0xffedcb, brass=0xb97e3d, hide=0x624332, iron=0x53647a;
let D,W,H,tide,mapKey='',quality=1,team=[blue,red],opts={},gfx;
const cam=new T.OrthographicCamera(-1,1,1,-1,.1,260);
const world=new T.Scene(), sky=new T.HemisphereLight(0xe6edff,0x746a86,1.56);
const key=new T.DirectionalLight(0xffedd4,2.75),rim=new T.DirectionalLight(0x91cdff,2.09);
key.position.set(-5,9,4);rim.position.set(2,4,-8);world.add(key,rim,sky);
world.background=new T.Color(0x18272d);
const canvas=document.querySelector('#hud'),ctx=canvas.getContext('2d'), note=document.querySelector('#note');
const cell=n=>[n%W+.5,Math.floor(n/W)+.5];
const css=c=>'#'+c.toString(16).padStart(6,'0');
const rnd=n=>{const v=sin(n*145.43+3)*43758.545;return v-Math.floor(v)};
const geos={
 egg:new T.SphereGeometry(.5,9,6),rock:new T.DodecahedronGeometry(.5),
 cap:new T.CylinderGeometry(.39,.5,1,10),bell:new T.CylinderGeometry(.5,.33,1,10),
 spike:new T.ConeGeometry(.5,1,8),rod:new T.CylinderGeometry(.5,.5,1,10),
 slab:new T.BoxGeometry(),gem:new T.OctahedronGeometry(.55),disk:new T.CircleGeometry(.5,24).rotateX(-PI/2),
 halo:new T.TorusGeometry(.48,.022,6,32).rotateX(-PI/2)
};
function bevel(){
 const geo=new T.BoxGeometry(1,1,1,3,3,3),p=geo.attributes.position,n=geo.attributes.normal;
 for(let i=0;i<p.count;i++){
  const v=new T.Vector3().fromBufferAttribute(p,i),a=v.clone().clampScalar(-.32,.32);
  v.sub(a).normalize();n.setXYZ(i,v.x,v.y,v.z);a.addScaledVector(v,.18);p.setXYZ(i,a.x,a.y,a.z);
 }
 return geo;
}
geos.round=bevel();
const distant={
 egg:new T.SphereGeometry(.5,6,4),rock:new T.IcosahedronGeometry(.5),
 cap:new T.CylinderGeometry(.39,.5,1,6),bell:new T.CylinderGeometry(.5,.33,1,6),
 rod:new T.CylinderGeometry(.5,.5,1,6),halo:new T.RingGeometry(.449,.506,18).rotateX(-PI/2),
 disk:new T.CircleGeometry(.5,12).rotateX(-PI/2),round:geos.slab
};
const satin=new T.MeshLambertMaterial({vertexColors:true});
const clay=new T.MeshPhongMaterial({specular:0x151823,shininess:13}),sun=new T.MeshBasicMaterial();
// A small feathered footprint, shared by every shadow. UVs come from
// the disk in local XY before it is rotated to the ground plane.
function contactMap(){
 const size=48,rgba=new Uint8Array(size*size*4);
 for(let i=0;i<size*size;i++){
  const r=Math.hypot((i%size+.5)/size-.5,(Math.floor(i/size)+.5)/size-.5);
  rgba.fill(255,i*4,i*4+3);
  rgba[4*i+3]=Math.round(255*smooth(clip((.495-r)*3.12)));
 }
 const map=new T.DataTexture(rgba,size,size);
 map.magFilter=map.minFilter=T.LinearFilter;map.needsUpdate=true;
 return map;
}
const groundMark=new T.MeshBasicMaterial({transparent:true,opacity:.78,depthWrite:false});
const shadow=new T.MeshBasicMaterial({map:contactMap(),transparent:true,depthWrite:false,opacity:.55});
const soft=new T.MeshBasicMaterial({transparent:true,opacity:.35,depthWrite:false});
const mat=new T.Matrix4(),v=new T.Vector3(),q=new T.Quaternion(),sc=new T.Vector3(),euler=new T.Euler(),col=new T.Color();
const joints=Array.from({length:32},()=>new T.Matrix4());
let depth=0, batches, edge=null;
function pose(x,y,z,rx,ry,rz,w,h,d){
 q.setFromEuler(euler.set(rx,ry,rz,'YXZ'));
 mat.compose(v.set(x,y,z),q,sc.set(w,h,d));
 return mat.premultiply(joints[depth]);
}
function joint(x,y,z,rx=0,ry=0,rz=0,w=1,h=w,d=w){
 const a=pose(x,y,z,rx,ry,rz,w,h,d);
 joints[++depth].copy(a);
}
function end(){depth--}
class Pool{
 constructor(scene=world){this.list={};this.scene=scene}
 begin(){if(this===people)cloth.reset();batches=this;for(const m of Object.values(this.list))m.count=0}
 part(shape,color,tr,m){
  const reduced=quality===0||px<27&&quality<3&&opts.mode!=='lineup';
  const far=reduced&&distant[shape];
  if(reduced&&(m===clay||m===steel||m===jewel))m=satin;
  const k=shape+m.id+(far?'far':'');
  let pool=this.list[k];
  if(!pool || pool.count===pool.instanceMatrix.count){
   // A fitted costume is worn by one slot. Only shoes repeat.
   const size=pool?pool.count*2:castMeshes.has(shape)?2:64;
   const mesh=new T.InstancedMesh(far||geos[shape],m,size);
   mesh.frustumCulled=false;mesh.count=0;
   mesh.instanceMatrix.setUsage(T.DynamicDrawUsage);
   if(pool){
    mesh.setColorAt(0,col);mesh.instanceColor.array.set(pool.instanceColor.array);
    mesh.instanceMatrix.array.set(pool.instanceMatrix.array);mesh.count=pool.count;
    this.scene.remove(pool);pool.dispose();
   }
   this.scene.add(mesh);pool=this.list[k]=mesh;
  }
  pool.setMatrixAt(pool.count,tr);pool.setColorAt(pool.count++,col.setHex(color));
 }
 flush(){
  if(this===people)cloth.flush();
  if(depth)throw Error('Unbalanced bone hierarchy');
  for(const m of Object.values(this.list)){
   m.visible=m.count!==0;
   if(m.visible){m.instanceMatrix.needsUpdate=true;m.instanceColor.needsUpdate=true}
  }
 }
 clear(){for(const m of Object.values(this.list)){this.scene.remove(m);m.dispose()}this.list={}}
}
const stage=new T.Scene();
stage.add(key.clone(),rim.clone(),sky.clone());
const dynamic=new T.Scene();
dynamic.add(key.clone(),rim.clone(),sky.clone());
const land=new Pool(),actors=new Pool(dynamic),people=new Pool(stage);
// A cached colour image alone loses the height of every wall. Restore the
// same orthographic depth as the moving camera before drawing any units.
let cached=null,stampKey=null;
const backdropPass=new T.Scene();
const restore=new T.ShaderMaterial({
 uniforms:{terrain:{value:null},heights:{value:null}},
 depthFunc:T.AlwaysDepth,
 vertexShader:`varying vec2 point;
 void main(){point=uv;gl_Position=vec4(position.xy,0.,1.);}`,
 fragmentShader:`uniform sampler2D terrain,heights;
 varying vec2 point;
 void main(){
  gl_FragDepth=texture2D(heights,point).x;
  gl_FragColor=texture2D(terrain,point);
  #include <colorspace_fragment>
 }`
});
const sheet=new T.Mesh(new T.PlaneGeometry(2,2),restore);
sheet.frustumCulled=false;
backdropPass.add(sheet);
function releaseTerrain(){
 if(!cached)return;
 cached.dispose();cached=null;stampKey=null;
 restore.uniforms.terrain.value=restore.uniforms.heights.value=null;
}
// Hidden fragments only. Test against scenery before drawing the regular
// figures so a sleeve cannot turn the chest behind it into a silhouette.
// Stencil blends once across all overlapping parts of a single silhouette.
const behindCover=new T.ShaderMaterial({
 transparent:true,depthFunc:T.GreaterDepth,depthWrite:false,
 stencilWrite:true,stencilFunc:T.EqualStencilFunc,stencilRef:0,stencilZPass:T.IncrementStencilOp,
 uniforms:{density:{value:1}},
 vertexShader:`void main(){
  vec4 p=vec4(position,1.);
  #ifdef USE_INSTANCING
   p=instanceMatrix*p;
  #endif
  gl_Position=projectionMatrix*modelViewMatrix*p;
 }`,
 fragmentShader:`uniform float density;
 void main(){
  float band=fract((gl_FragCoord.x-gl_FragCoord.y)/(6.*density));
  float hatch=smoothstep(.55,.72,band)*(1.-smoothstep(.86,1.,band));
  gl_FragColor=vec4(.76,.91,1.,.25+.29*hatch);
 }`
});
const skippedParts=[];
function silhouettes(){
 // stage contains only the team-filtered cast. Omit shadows, floor
 // markings and the expanded outline mesh from the hidden pass.
 behindCover.uniforms.density.value=pp;
 for(const mesh of stage.children)if(mesh.visible&&mesh.isMesh&&
    (mesh.material.transparent||mesh.material===border||mesh.material===groundMark)){
  skippedParts.push(mesh);mesh.visible=false;
 }
 stage.overrideMaterial=behindCover;
 try{gfx.render(stage,cam)}
 finally{
  stage.overrideMaterial=null;
  for(const mesh of skippedParts)mesh.visible=true;
  skippedParts.length=0;
 }
}
function composite(f){
 gfx.info.reset();gfx.autoClear=true;
 if(opts.mode==='map'&&gfx.capabilities.isWebGL2){
  const w=gfx.domElement.width,h=gfx.domElement.height;
  const stamp=[mapKey,f.night,w,h,az,px,cx,cz].join('/');
  if(stamp!==stampKey){
   if(cached&&(cached.width!==w||cached.height!==h))releaseTerrain();
   if(!cached){
    cached=new T.WebGLRenderTarget(w,h,{generateMipmaps:false});
    cached.texture.colorSpace=T.SRGBColorSpace;
    cached.depthTexture=new T.DepthTexture(w,h,T.UnsignedIntType);
    restore.uniforms.terrain.value=cached.texture;
    restore.uniforms.heights.value=cached.depthTexture;
   }
   gfx.setRenderTarget(cached);gfx.render(world,cam);gfx.setRenderTarget(null);
   stampKey=stamp;
  }
  gfx.render(backdropPass,cam);
 }else{
  releaseTerrain();
  gfx.render(world,cam);
 }
 gfx.autoClear=false;
 gfx.render(dynamic,cam);
 if(gfx.getContext().getContextAttributes()?.stencil)silhouettes();
 gfx.render(stage,cam);
}
// The depth buffer keeps the near surfaces, leaving only the silhouette
// of the expanded back faces outside the model.
const border=new T.MeshBasicMaterial({side:T.BackSide});
function contour(shape,tr){
 const a=tr.elements, s=clip(.82/px,.006,.023);
 for(let k=0;k<12;k+=4){
  const r=1+2*s/max(.03,Math.hypot(a[k],a[k+1],a[k+2]));
  a[k]*=r;a[k+1]*=r;a[k+2]*=r;
 }
 people.part(shape,edge,tr,border);
}
function piece(s,c,x,y,z,w,h=w,d=w,rx=0,ry=0,rz=0,m=clay){
 batches.part(s,c,pose(x,y,z,rx,ry,rz,w,h,d),m);
 if(edge!==null&&m===clay&&max(w,h,d)>.26)contour(s,mat);
}
function ball(...args){piece('egg',...args)}
function block(...args){piece('round',...args)}
function disc(c,x,z,w,d=w,y=.025){piece('disk',c,x,y,z,w,1,d,0,0,0,soft)}
function ring(c,x,z,w,y=.047){piece('halo',c,x,y,z,w,w,w,0,0,0,sun)}
function shade(w){
 piece('disk',0x0e1728,.084,.018,-.018,w*1.34,1,w*.91,0,0,0,shadow);
 piece('disk',0x080d13,0,.024,.009,w*.822,1,w*.621,0,0,0,shadow);
}
// A bone between two arbitrary points in the current local coordinate system.
const up=new T.Vector3(0,1,0),dir=new T.Vector3();
function bone(c,a,b,r,shape='rod',d=r){
 dir.set(b[0]-a[0],b[1]-a[1],b[2]-a[2]);
 const len=dir.length();if(len<.0001)return;
 q.setFromUnitVectors(up,dir.normalize());
 mat.compose(v.set((a[0]+b[0])/2,(a[1]+b[1])/2,(a[2]+b[2])/2),q,sc.set(r,len,d));
 batches.part(shape,c,mat.premultiply(joints[depth]),clay);
 if(edge!==null&&r>.11)contour(shape,mat);
}

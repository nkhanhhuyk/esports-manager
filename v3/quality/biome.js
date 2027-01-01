// Original V3 material sheets. All coordinates come from the same tile and
// cover tests as the Kotlin replay. Nothing here creates gameplay geometry.
const portImage=new Image();
portImage.src=paints.port;
const pavingImage=new Image(),canopyImage=new Image();
pavingImage.src=paints.paving;
canopyImage.src=paints.fronds;
let terrainLoaded=false,leaves,granite,limestone,packing,horizon;
function dockTexture(x,y,width,height){
 const c=document.createElement('canvas');c.width=width;c.height=height;
 c.getContext('2d').drawImage(portImage,x,y,width,height,0,0,width,height);
 return c;
}
// Keep the headland distant as the camera moves. A turn through 360 degrees
// crosses exactly two reflected halves. Translation never moves the horizon.
const streetBackdrop=streetSky;
const direction=new T.Vector3();
streetSky=function(){
 if(!terrainLoaded)return streetBackdrop();
 eyes.getWorldDirection(direction);
 const angle=Math.atan2(direction.x,-direction.z);
 const span=2*Math.atan(Math.tan(eyes.fov*PI/360)*eyes.aspect)/PI;
 const rise=Math.asin(clip(direction.y,-1,1))/PI;
 horizon.repeat.set(span,1.46);
 horizon.offset.set(.547+angle/PI-span*.5,-.51+rise*1.19);
 return horizon;
};
function region(index,size,mirror=false){
 const c=document.createElement('canvas');
 c.width=c.height=size*(mirror?2:1);
 const ctx=c.getContext('2d');
 for(let i=0;i<c.width;i+=size)for(let j=0;j<c.height;j+=size){
  ctx.setTransform(i?-1:1,0,0,j?-1:1,2*i,2*j);
  ctx.drawImage(pavingImage,index%2*512+6,(index>>1)*512+6,500,500,0,0,size,size);
 }
 return c;
}
function skin(image){
 const tex=new T.Texture(image);tex.colorSpace=T.SRGBColorSpace;
 tex.anisotropy=4;tex.needsUpdate=true;return tex;
}
function spray(index){
 // Curved cutouts. Splay the foliage in depth and slope the tips out
 // from the stem, retaining the silhouette even from an elevated camera.
 const shape=new T.PlaneGeometry(1,1,5,4);
 const {uv,position:p}=shape.attributes;
 for(let i=0;i<uv.count;i++){
  const u=uv.getX(i),v=uv.getY(i);
  uv.setXY(i,(index%2+.012+.976*u)*.5,(1-(index>>1)+.014+.971*v)*.5);
  p.setZ(i,(.5-abs(u-.5))*.25+(index===1?(1-v)**2*.1:v*v*.145));
 }
 shape.computeVertexNormals();return shape;
}
const terrainReady=Promise.all([pavingImage.decode(),canopyImage.decode(),portImage.decode()]).then(()=>{
 leaves=new T.MeshBasicMaterial({map:skin(canopyImage),side:T.DoubleSide,alphaTest:.48});
 const stone=skin(region(2,512));
 granite=new T.MeshLambertMaterial({map:stone});
 limestone=new T.MeshLambertMaterial({map:skin(region(1,512))});
 const far=dockTexture(1,1,1022,436);
 const wash=far.getContext("2d"),mist=wash.createLinearGradient(0,88,0,362);
 mist.addColorStop(0,"#afd2f000");mist.addColorStop(.52,"#b2d4f44f");mist.addColorStop(1,"#b2cce7");
 wash.fillStyle=mist;wash.fillRect(0,0,1022,436);
 horizon=skin(far);
 horizon.wrapS=T.MirroredRepeatWrapping;
 packing=new T.MeshLambertMaterial({map:skin(dockTexture(2,444,507,578)),emissive:0x080703});
 geos.ridge=bevel();
 const p=geos.ridge.attributes.position;
 for(let i=0;i<p.count;i++){
  const x=p.getX(i),y=p.getY(i),z=p.getZ(i);
  const k=1+.111*sin(17*x+11*y+23*z);
  p.setXYZ(i,x*k-.104*y,y*k+.114*z+.044*x,z*k+.103*x);
 }
 geos.ridge.computeVertexNormals();
 for(const [i,n] of ['crown','vine','tuft','fern'].entries())geos[n]=spray(i);
 terrainLoaded=true;
 if(stucco){stucco.map.dispose();stucco.dispose();stucco=null}
 mapKey='';landKey=stampKey=null;
});
const originalPaving=paving;
paving=function(g,index,units,fallback){
 if(!terrainLoaded)return originalPaving(...arguments);
 const pattern=g.createPattern(region(index,384,true),'repeat');
 pattern.setTransform(new DOMMatrix().scale([4.7,3.46,3.12,2.91][index]/384));
 return pattern;
};
window.steelTile=()=>{
 if(!terrainLoaded)return swatch(2,512,false);
 const plaster=dockTexture(516,446,506,569);
 const c=plaster.getContext('2d');
 c.fillStyle='#fff8ee24';c.fillRect(0,0,512,512);
 // Drain marks stop at the foundation.
 const fade=c.createLinearGradient(0,0,0,512);
 fade.addColorStop(0,'#43546d32');fade.addColorStop(.26,'#edce8709');
 fade.addColorStop(.82,'#fdf7ea22');fade.addColorStop(1,'#14263455');
 c.fillStyle=fade;c.fillRect(0,0,512,512);return plaster;
};
cities.Keelwater=['#a69986',0xc1b6a0,0x334050,0x596978,0xecaf4d,'works'];
cities.Cinnabar=['#a5927f',0xdcc2a1,0x484045,0x626966,0xf3b653,'ridge'];
const oldBed=reedBed;
reedBed=function(n,x,z,map){
 if(!terrainLoaded||!quality||px<12)return oldBed(...arguments);
 const river=map[n]==='~',r=rnd(n+191);
 const height=river?.87:1.23+.22*r;
 for(let j=0;j<3;j++){
  const turn=j*2.094+r*2;
  piece('tuft',river?0x9fdcde:j?0x95d4c4:0xb9e6c3,x+.18*sin(turn),height*.41,z+.18*cos(turn),
    1.27,height,1.25,-.71,turn,.08*sin(n),leaves);
 }
};
// A weathered light marker on selected solid rocks beside the causeway.
// Keep the irregular ridge silhouette and let the ferns cover the plinth.
function channelLight(x,z){
 joint(x,0,z,0,PI*.25);
 piece('round',0xb7af9d,0,.83,0,.63,.58,.63,0,0,0,limestone);
 piece('round',0x988568,0,1.112,0,.61,.071,.61,0,0,0,steel);
 piece('round',0x41505b,0,1.154,0,.453,.088,.452);
 piece('gem',0x86dcca,0,1.314,0,.211,.418,.211,0,.42,0,sun);
 for(let j=0;j<4;j++){
  joint(0,0,0,0,j*PI/2);
  piece('quill',0xc39c64,0,1.234,.166,.091,.236,.061,.46,0,0,steel);
  piece('fern',0xc9cb93,0,.776,.348,.69,.433,.7,-.482,0,.07,leaves);
  end();
 }
 end();
}
window.stoneBank=(n,x,z,r,map)=>{
 if(!terrainLoaded||quality===0||px<12)return false;
 if(abs(x+z-W)<=5.25&&abs(x-z)<W*.68&&r>.31&&r<.54)channelLight(x,z);
 const high=r>.54?.87:.57;
 piece('ridge',0xa4b5bd,x,.27,z,1.118,high,1.116,.03,r*1.45,.11,granite);
 piece('ridge',0xe7dfc8,x-.041,.34+high*.39,z+.02,.997,.48,.918,-.066,r*5.88,-.136,granite);
 if(r>.36){
  piece('fern',0x9ec69e,x-.224,.626+high*.36,z+.237,1.11,.977,1,-.858,4*r,-.18,leaves);
 }
 if(r>.68){
  piece('bell',0x61402e,x,.96,z,.37,1.23,.38);
  for(let j=0;j<4;j++){
   const angle=2.4*j+r;
   piece('crown',j===3?0xebdfa6:0xb6d1bb,x+.24*sin(angle),1.28+j*.21,z+.24*cos(angle),
    1.63,1.48,1.5,-.76,angle,.099,leaves);
  }
 }
 for(const [off,dx,dz] of [[W,0,1],[-W,0,-1],[1,1,0],[-1,-1,0]]){
  if(map[n+off]==='#')continue;
  const a=Math.atan2(dx,dz)+r-.5;
  piece('ridge',0xbec8b7,x+.51*dx,.17,z+.51*dz,.62,.53,.57,.06,a,.2,granite);
  piece('fern',0xcae6ab,x+.58*dx,.31,z+.58*dz,.93,.84,1,-.84,a,.1,leaves);
  if(r<.64)piece('vine',0xc4cc93,x+.54*dx,.53+high*.21,z+.54*dz,.98,.73,1,0,a,0,leaves);
 }
 return true;
};
// Custom reinforced corners and inset diagonal faces on freight units. Every
// solid cell keeps the original depth and height in the street cameras.
window.freight=(n,x,z,map,street,close)=>{
 if(!terrainLoaded||!quality||(!street&&px<20))return false;
 const height=street?2.59:.443,section=height/(street?2:1);
 const dark=0x394250,band=0x525d68,trim=0xf5b75b;
 const color=[0xfdf9ed,0xfff4dd,0xe0f1ec][n%3];
 piece('slab',dark,x,height*.5,z,close?.84:1,height,close?.84:1);
 if(!street){
  piece('round',color,x,height+.014,z,.91,.051,.91);
  for(const s of [-1,1])piece('slab',band,x,height+.048,z,1.18,.023,.083,0,s*.785);
  piece('slab',trim,x,height+.071,z,.237,.033,.231,0,.785);
  return true;
 }
 if(!close)return true;
 // Solid corner posts and connecting webs keep adjoining units watertight.
 for(const i of [-1,1]){
  for(const j of [-1,1])piece('slab',dark,x+.45*i,height*.5,z+.45*j,.1,height,.1);
  if(['+','#'].includes(map[n+i]))piece('slab',dark,x+.45*i,height*.5,z,.1,height,1);
  if(['+','#'].includes(map[n+i*W]))piece('slab',dark,x,height*.5,z+.45*i,1,height,.1);
 }
 piece('slab',band,x,height-.027,z,1,.054,1);
 for(const [off,a] of [[W,0],[1,PI/2],[-W,PI],[-1,-PI/2]]){
  if(['+','#'].includes(map[n+off]))continue;
  for(let j=0;j<2;j++){
   joint(x,section*(j+.5),z,0,a,0,1,1,.829);
   piece('round',band,0,0,.509,.971,1.26,.039);
   // One painted panel bounded by physical metal rails. The central lock
   // and corner blocks project from the painted face and catch the sun.
   piece('slab',color,0,0,.556,.947,1.227,.043,0,0,0,packing);
   for(const u of [-1,1]){
    piece('slab',dark,.47*u,0,.551,.031,1.236,.06);
    piece('slab',band,0,.609*u,.551,.96,.028,.063);
    piece('slab',trim,0,.565*u,.578,.127,.013,.008,0,0,0,sun);
    for(const h of [-1,1]){
     piece('round',0x3b3c40,.416*u,.535*h,.576,.099,.119,.04);
     piece('rod',0x92908b,.418*u,.539*h,.603,.04,.02,.04,PI/2);
    }
   }
   piece('round',0x454348,0,0,.571,.174,.197,.067);
   piece('round',0x585656,0,0,.602,.117,.139,.028);
   piece('slab',trim,0,.022,.62,.068,.014,.012);
   end();
  }
 }
 return true;
};
// Flatten the lit cast in world space after skinning. Restrict caster list
// to the same team-filtered meshes as the normal stage pass. Single coverage
// per pixel, even where outfits, weapons and limbs overlap.
const castSun=new T.ShaderMaterial({
 transparent:true,depthWrite:false,side:T.DoubleSide,forceSinglePass:true,
 stencilWrite:true,stencilFunc:T.EqualStencilFunc,stencilRef:0,stencilZPass:T.IncrementStencilOp,
 vertexShader:`
 #include <skinning_pars_vertex>
 void main(){
  #include <skinbase_vertex>
  #include <begin_vertex>
  #include <skinning_vertex>
  vec4 p=vec4(transformed,1.);
  #ifdef USE_INSTANCING
   p=instanceMatrix*p;
  #endif
  p=modelMatrix*p;
  p.xz+=p.y*vec2(.59,-.48);
  p.y=.009;
  gl_Position=projectionMatrix*viewMatrix*p;
 }`,
 fragmentShader:'void main(){gl_FragColor=vec4(.037,.065,.148,.34);}'
});
window.drawSun=camera=>{
 if(quality<1||(!groundView()&&px<19)||!gfx.getContext().getContextAttributes()?.stencil)return;
 for(const m of stage.children)if(m.visible&&m.isMesh&&
    (m.material.transparent||m.material===border||m.material===groundMark||m.material===sun)){
  skippedParts.push(m);m.visible=false;
 }
 stage.overrideMaterial=castSun;
 try{gfx.render(stage,camera)}
 finally{
  stage.overrideMaterial=null;
  for(const m of skippedParts)m.visible=true;
  skippedParts.length=0;
  gfx.clearStencil();
 }
};
// Add raised masonry and a surveyor's compass under the existing sentry.
// All animation and removal still follow the original structure record.
const originalGarrison=garrison;
garrison=function(k,color,t){
 originalGarrison(...arguments);
 if(!terrainLoaded||!quality||px<21||!(k===1||k===6))return;
 for(let j=0;j<12;j++){
  joint(0,0,0,0,j*PI/6);
  piece('round',0xeee1bf,0,.094,.795,.428,.191,.313,0,0,0,limestone);
  piece('slab',0xdba252,0,.196,.776,.21,.011,.031);
  if(j%3===0){
   piece('slab',0x465964,0,.334,.766,.226,.343,.121,-.23);
   piece('gem',color,0,.379,.815,.12,.183,.068,0,0,0,sun);
  }
  end();
 }
 piece('halo',0xffcc6c,0,1.88,0,1.23,1,1.23,.367,.131*t,0,steel);
};
const oldWildlife=wildlife;
wildlife=function(seed,name,t,major){
 oldWildlife(...arguments);
 if(!terrainLoaded||!quality||px<20)return;
 joint(0,0,0,.021*sin(seed+t*.37),sin(seed)*.531,0,major?1.5:.781);
 for(const s of [-1,1]){
  for(let j=0;j<4;j++){
   joint(.34*s,1.087-j*.059,.275-j*.288,.28,.095,-.44*s);
   piece('ridge',0xbdc2cc,0,0,0,.611,.391,.553,0,0,0,granite);
   piece('quill',j%2?0xffdfa2:0xc9a86e,s*.123,.173,-.087,.164,.561,.17,-.83,0,-s*.54);
   end();
  }
 }
 end();
};
const oldCompany=retinue;
retinue=function(bow,march,t,i,hit,mix,hue,kick,size){
 oldCompany(...arguments);
 if(!quality||px*size<20)return;
 // Polished crest and swept shoulder plates. Colour stripes stay visible
 // above the head even when the march turns directly away from camera.
 joint(0,.8,-.01,-.18);
 if(!bow){
  piece('plate',0xc4c6be,0,.068,-.011,.413,.204,.447);
  piece('quill',hue,0,.209,-.091,.124,.389,.316,-.92);
  piece('quill',0xffdf91,0,.196,.061,.083,.267,.14,-.511);
 }
 for(const s of [-1,1]){
  piece('plate',0x424e65,s*.203,-.219,.017,.208,.114,.279,0,0,-s*.35);
  piece('plate',0xe3c996,s*.197,-.182,.024,.237,.071,.291,0,0,-s*.35);
  piece('plate',hue,s*.196,-.16,.019,.216,.084,.261,0,0,-s*.35);
 }
 end();
};
window.laneGrass=(g,s,sign)=>{
 if(!terrainLoaded)return;
 const a=rnd(s+45);
 if(a>.7)return;
 g.save();g.translate(a-.33,sign*(1.49+rnd(s+52)*.28));
 g.rotate(sign>0?PI:0);g.globalAlpha=.89;
 const span=.366+.563*a;
 g.drawImage(canopyImage,523,522,490,490,-.5*span,-.51*span,span,.671*span);
 g.restore();
};

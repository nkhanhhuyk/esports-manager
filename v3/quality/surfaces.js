// Detail layers built only in the review file. Every shadow and splash is
// anchored to the actual terrain tile or event, never a proxy collision wall.
const oldGround=ground;
ground=function(map,f){
 oldGround(map,f);
 const texture=floor.material.map, a=texture.image;
 const c=a.getContext('2d'), density=a.width/W;
 c.save();c.setTransform(density,0,0,density,0,0);
 c.globalCompositeOperation='source-atop';
 const silt=tide?'#16384844':'#30283940';
 for(let n=0;n<map.length;n++){
  if(!rimMask[n])continue;
  const [x,z]=cell(n),r=rnd(n+47);
  if(map[n]==='#'&&tide){
   // Offset leaf canopy, with open holes for shafts of sunlight.
   for(let j=0;j<8;j++){
    const d=rnd(n*37+j*2);
    c.fillStyle='#0a263426';
    c.beginPath();c.ellipse(x+.59+.94*d,z-.74+.94*rnd(n*38+j),.33+d*.34,.27,rnd(n+j)*4,0,tau);c.fill();
   }
  }
  if(map[n]==='~'&&tide){
   for(let j=0;j<4;j++){
    const h=x+rnd(19*n+3*j)-.5,v=z+rnd(11*n+j)-.5;
    c.strokeStyle=j===1?'#9ef7ce6b':'#5dedd539';
    c.lineWidth=.026;c.beginPath();c.moveTo(h-.13,v);c.quadraticCurveTo(h,v+.059,h+.22,v-.123);c.stroke();
   }
  }
  if(tide||map[n]==='#'||map[n]==='~')continue;
  if(n%W%5===1&&Math.floor(n/W)%3===1){
   c.save();c.translate(x,z);c.rotate(Math.PI/2*(n%2));
   c.fillStyle=silt;c.fillRect(-.31,-.15,.62,.3);
   for(let j=0;j<9;j++){
    c.fillStyle='#18232e80';c.fillRect(-.264+j*.06,-.121,.038,.234);
    c.fillStyle='#fff2c666';c.fillRect(-.227+j*.06,-.121,.015,.234);
   }
   c.restore();
  }
  if(map[n-1]==='#'||map[n+W]==='#'){
   c.save();c.translate(x,z);
   if(map[n+W]==='#')c.rotate(-PI/2);
   c.fillStyle='#332e3237';c.fillRect(-.5,-.5,.31,1);
   c.fillStyle='#ffdd887d';c.fillRect(-.17,-.485,.055,.973);
   c.restore();
  }
 }
 c.restore();texture.needsUpdate=true;
};
// Wrapped directional key and fine warm edge light at grazing views.
const oldFacade=facade;
facade=function(n,x,z,map,city){
 oldFacade(n,x,z,map,city);
 if(!quality||Math.hypot(x-cx,z-cz)>14)return;
 for(const [off,angle] of [[W,0],[1,PI/2],[-W,PI],[-1,-PI/2]]){
  if(map[n+off]==='#'||!map[n+off])continue;
  joint(x,0,z,0,angle);
  const bay=(angle===0||angle===PI?Math.floor(x):Math.floor(z))%5;
  if(bay===3){
   piece('slab',0x475567,0,1.54,.531,.626,.702,.051);
   for(let j=0;j<6;j++)piece('slab',0x8796a1,0,1.323+.087*j,.568,.534,.046,.079,-.33);
   piece('slab',0xeeb56d,.212,1.242,.565,.113,.023,.042);
  }
  if(bay===0){
   piece('slab',0x4c5159,-.133,.93,.536,.271,.402,.067);
   piece('slab',0xdeb275,-.133,1.01,.582,.211,.137,.027);
   for(let j=0;j<4;j++)piece('slab',0x242e3d,-.195+.042*j,1.01,.601,.018,.074,.02,.08,0,-.3);
   piece('rod',0x525e63,-.13,.592,.54,.054,.34,.059);
  }
  end();
 }
};
// First-person receiver gets blued metal, engraved rails and a moving
// action. Retain all production weapons, chamber/empty state and sights.
const oldGun=gun;
gun=function(model,flash,trim,close,removeMag){
 oldGun(...arguments);
 if(!close||batches!==grip)return;
 const brass=0xe2a052,alloy=0x6b7687;
 for(const s of [-1,1]){
  for(let i=0;i<4;i++)piece('slab',0x141d26,s*.069,.071,.049*i-.103,.009,.036,.021,.24,0,0);
  if(model!==0){
   piece('slab',alloy,s*.066,.059,-.16,.018,.066,.136);
   piece('slab',brass,s*.076,.054,-.177,.004,.018,.068);
   for(let j=0;j<6;j++)piece('slab',0x222739,s*.062,.063,.226+.031*j,.034,.083,.016);
  }
 }
 if(model!==0){
  piece('slab',0x333a50,0,.115,-.193,.099,.032,.153);
  for(let i=0;i<5;i++)piece('slab',alloy,0,.134,-.15-i*.022,.078,.014,.009);
  piece('slab',0x98939c,0,.109,-.269-.045*flash,.042,.02,.038);
 }
};
// A fine Fresnel highlight on the woven surfaces, kept subtle on skin.
function weave(material){
 material.onBeforeCompile=shader=>{
   shader.fragmentShader=shader.fragmentShader.replace('#include <opaque_fragment>',`
    // Face island receives a soft portrait bounce and retains the painted eye highlights.
    if(vMapUv.x < .499 && vMapUv.y < .499){
      outgoingLight = outgoingLight*.76 + diffuseColor.rgb*.89;
    }
    float glint=pow(1.0-max(0.,dot(normal,normalize(vViewPosition))),3.);
    outgoingLight+=(vec3(.058,.08,.11)+diffuseColor.rgb*.21)*glint;
    #include <opaque_fragment>`);
 };
}
// Hit and spell accents live only for the action's actual visible time.
// No paths, actor IDs or positions are inferred from unseen participants.
function spellLight(rig,action,scale){
 if(!action||!tide||!opts.fx||!['HEAL','ICE','STORM','ARC','ROOT'].includes(action.type))return;
 const color=parseInt(effectColor(action.type).slice(1),16);
 const size=action.weight*opts.fx*.28;
 if(size<.02)return;
 local.copy(rig.root.matrixWorld).invert().multiply(rig.wrist.matrixWorld);
 gripPosition.setFromMatrixPosition(local);
 joint(gripPosition.x,gripPosition.y,gripPosition.z);
 for(let i=0;i<5;i++){
   const theta=i*tau/5+action.phase*PI;
   piece('egg',color,cos(theta)*size,sin(theta)*size,.03,.022,.086,.02,0,0,theta,sun);
 }
 end();
}

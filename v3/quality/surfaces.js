// Detail layers built only in the review file. Every shadow and splash is
// anchored to the actual terrain tile or event, never a proxy collision wall.
const oldGround=ground;
ground=function(map,f){
 oldGround(map,f);
 const texture=floor.material.map, a=texture.image;
 const c=a.getContext('2d'), density=a.width/W;
 c.save();c.setTransform(density,0,0,density,0,0);
 c.globalCompositeOperation='source-atop';
 // Form one union of all the footprints. Per-tile alpha blending
 // otherwise produces black stripes under connected walls.
 c.beginPath();
 for(let n=0;n<map.length;n++){
  if(!rimMask[n]||(map[n]!=='#'&&(tide||map[n]!=='+')))continue;
  const [x,z]=cell(n);
  const bay=Math.floor(x/5)+Math.floor(z/5)*29;
  const h=tide?1.14+rnd(n+4)*.62:map[n]==='+'?2.59:2.87+Math.floor(rnd(bay+4)*4)*.84;
  const a=x+.59*h,b=z-.48*h;
  c.moveTo(x-.5,z-.5);c.lineTo(x-.5,z+.5);c.lineTo(x+.5,z+.5);
  c.lineTo(a+.5,b+.5);c.lineTo(a+.5,b-.5);c.lineTo(a-.5,b-.5);c.closePath();
 }
 c.fillStyle=tide?'#0d1b3648':'#19264b69';c.fill();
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
  if(terrainLoaded){
   const section=Math.floor(x/5)+Math.floor(z/5)*29;
   const height=2.87+Math.floor(rnd(section+4)*4)*.84;
   // Parapet pipe, brackets, rooftop vine trays and workstation markings.
   piece('slab',0x485569,0,height+.172,.476,1.01,.073,.158);
   piece('slab',0x41485b,0,height+.572,.481,1.01,.053,.044);
   piece('rod',0x596269,.439,height+.365,.485,.048,.428,.048);
   if(rnd(section)>.39&&bay!==0){
    const len=.777+1.014*rnd(n+24);
    piece('vine',0xc9d388,0,height+.243-.5*len,.649,1.302,len,1,0,0,.062,leaves);
    piece('fern',0xcdd482,.12,height+.275,.517,.94,.61,1,-.323,0,.161,leaves);
   }
   if(bay!==1&&bay!==2){
    piece('slab',0x585e62,0,.532,.516,1,.23,.033);
    piece('slab',0xc69040,0,.667,.521,1,.04,.027);
    piece('slab',0x353d4d,0,.197,.516,1,.189,.057);
   }
  }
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
 if(model!==0&&removeMag<.15){
  // Cuff stitched into the existing support-arm pose, clear of the reload.
  joint(.203,-.113,.171,0,-.67);
  for(let j=0;j<3;j++)piece('bell',j===1?0x8e7952:0x292e39,0,0,.038*j,.18,.057,.17,PI/2);
  piece('round',0x4e5560,0,.076,.033,.117,.046,.124);
  for(let j=0;j<3;j++)piece('slab',0x232d39,0,.101,.003+.026*j,.086,.013,.009);
  end();
 }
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
  // Porcelain receiver over an anodised slide. A low open reflex sight
  // leaves the true aim point visible. Keep Ledger's original telescopic optic.
  const glow=model===2?0xff8c35:0xffbb5b;
  for(const s of [-1,1]){
   piece('round',0xdacdb3,s*.086,.051,.118,.017,.072,.353,.058);
   piece('slab',0x1a2433,s*.095,.072,.09,.009,.018,.293,.058);
   for(let j=0;j<3;j++)piece('slab',j===0?glow:0x564f51,s*.098,.04,.002+.027*j,.009,.043,.012,.53,0,0,sun);
   piece('round',0xe3d1b0,s*.061,.063,-.159,.018,.097,.156,.127);
   for(let k=0;k<3;k++)piece('slab',0x332e32,s*.072,.063,-.134-k*.026,.009,.063,.011,-.35);
   piece('slab',glow,s*.069,.103,-.164,.008,.012,.135,0,0,0,sun);
  }
  if(model===1||model===2||model===4){
   piece('round',0x171f2b,0,.137,.027,.176,.059,.154);
   piece('slab',0xc38b4c,0,.156,-.036,.146,.016,.019);
   for(const s of [-1,1]){
    piece('round',0x2f3443,s*.073,.22,.028,.035,.145,.067,0,0,s*.058);
    piece('slab',glow,s*.055,.212,-.004,.005,.11,.008,0,0,s*.058,sun);
    piece('rod',0xa3a1a0,s*.068,.144,-.059,.01,.013,.01,PI/2);
   }
   piece('round',0x373b41,0,.281,.028,.163,.033,.074);
   piece('slab',glow,0,.263,-.004,.114,.005,.008,0,0,0,sun);
  }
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

'use strict';
// Paused inspection uses the same design, equipment and skeleton as the pitch.
// A restricted spectator cannot inspect the other team's loadout.
function fitting(f,t){
 const side=opts.vision;
 const id=side>=0?side*6+opts.id%6:opts.id,person=D.cast[id],u=f.u[id].slice();
 u[6]=u[5]=0;u[9]=-1;
 const close=opts.zoom>1.2;
 const k=min(sw/2.58,(sh-45)/2.56);
 px=max(8,close?min(sw/1.29,(sh-45)/1.16):k);
 const aim=close?1.466:.945;
 const yaw=.24+PI*.25*opts.rotation;
 cam.left=-sw/px/2;cam.right=-cam.left;cam.top=sh/px/2;cam.bottom=-cam.top;
 cam.position.set(0,aim+(close?5:12),100);cam.lookAt(0,aim,0);
 cam.updateProjectionMatrix();cam.updateMatrixWorld();
 ctx.clearRect(0,0,sw,sh);
 gfx.autoClear=true;gfx.info.reset();
 people.begin();
 if(!close){
  piece('rod',0x182437,0,-.079,0,2.26,.149,1.996);
  piece('rod',0x394762,0,-.011,0,2.18,.032,1.927);
  piece('halo',team[id<6?0:1],0,.008,0,2.137,1,1.847,0,0,0,sun);
 }
 figure(rigs[id],id,u,0,0,PI/2-yaw,t,0,0,null,0,0,1,0,1);
 people.flush();
 stage.background=world.background;gfx.render(stage,cam);stage.background=null;
 ctx.save();ctx.textAlign='center';
 ctx.fillStyle='#0b1523ef';ctx.fillRect(0,sh-45,sw,45);
 ctx.font='bold 17px system-ui';ctx.fillStyle='#fff9ec';ctx.fillText(person[1],sw/2,sh-24,sw-20);
 ctx.font='bold 10px system-ui';ctx.fillStyle=css(team[id<6?0:1]);
 ctx.fillText(person[2]+'   /   '+String(id+1).padStart(2,'0')+' OF 12',sw/2,sh-8);
 ctx.restore();
}

// Mesh painter for the cast. Each profile is baked into indexed geometry
// once per level of detail, then transformed on the live skeleton. All
// coordinates are in the local space of that joint, facing positive Z.
const castMeshes=new Set();
let faces=null,faceInk=null;
function clearCast(){
 people.clear();
 for(const k of castMeshes){geos[k].dispose();delete geos[k]}
 castMeshes.clear();
 if(faceInk){faceInk.map.dispose();faceInk.dispose();faces=faceInk=null}
}
function swatchColor(a,b,t){
 return new T.Color(a).lerp(new T.Color(b),t).getHex();
}
function workshop(near){
 const xyz=[],rgb=[],ix=[];
 function dot(x,y,z,c,a=1){
  xyz.push(x,y,z);
  col.setHex(c);
  rgb.push(col.r*a,col.g*a,col.b*a);
 }
 function join(n){
  const b=xyz.length/3-n;
  for(let j=0;j<n;j++){
   const a=b+j,r=b+(j+1)%n;
   ix.push(a-n,r-n,a,r-n,r,a);
  }
 }
 // Closed profiles. Y, half-width, half-depth, centre Z, colour, falloff, X.
 function cut(c,rings,n=12,power=1){
  if(!near)n=min(n,7);
  const curve=x=>Math.sign(x)*abs(x)**power;
  for(let k=0;k<rings.length;k++){
   const [y,w,d,z=0,co=c,a=1,x=0]=rings[k];
   for(let j=0;j<n;j++){
    const ang=tau*j/n;
    dot(x+w*curve(sin(ang)),y,z+d*curve(cos(ang)),co,a*(.87+.13*cos(ang*2)));
   }
   if(k)join(n);
  }
  const top=xyz.length/3-n,bot=top-n*(rings.length-1);
  for(let j=2;j<n;j++)ix.push(bot,bot+j,bot+j-1,top,top+j-1,top+j);
 }
 // A tapered sweep with a light-catching ridge. Parallel transport keeps
 // the edges continuous through a curl, including near vertical tangents.
 function strand(c,path,ratio=.59,n=7,axis=[0,0,1]){
  if(!near)n=min(n,4);
  const normal=new T.Vector3(...axis),t=new T.Vector3(),b=new T.Vector3();
  const start=xyz.length/3;
  for(let k=0;k<path.length;k++){
   const [x,y,z,w=0,a=1,co=c]=path[k],r=path[min(k+1,path.length-1)],l=path[max(k-1,0)];
   t.set(r[0]-l[0],r[1]-l[1],r[2]-l[2]).normalize();
   if(abs(normal.dot(t))>.994)normal.set(0,1,0);
   if(abs(normal.dot(t))>.994)normal.set(1,0,0);
   b.crossVectors(t,normal).normalize();
   normal.crossVectors(b,t).normalize();
   for(let j=0;j<n;j++){
    const u=tau*j/n,d=w*ratio*cos(u),s=w*sin(u);
    dot(x+d*normal.x+s*b.x,y+d*normal.y+s*b.y,z+d*normal.z+s*b.z,co,a*(.56+.44*abs(cos(u))));
   }
   if(k)join(n);
  }
  const last=xyz.length/3-n;
  for(let j=2;j<n;j++)ix.push(start,start+j,start+j-1,last,last+j-1,last+j);
 }
 function bead(c,x,y,z,w,h,d=w){
  cut(c,[[-1,.08,.5],[-.61,.813,.78],[0,1,1],[.71,.71,1.14],[1,.09,1]].map(([v,r,a])=>[y+h*v,w*r,d*r,z,c,a,x]),10);
 }
 function finish(){
  const g=new T.BufferGeometry();
  g.setAttribute('position',new T.Float32BufferAttribute(xyz,3));
  g.setAttribute('color',new T.Float32BufferAttribute(rgb,3));
  g.setIndex(ix);g.computeVertexNormals();
  return g;
 }
 return {strand,cut,bead,finish,near};
}
function costumePart(p,part,near,build){
 const k='cast'+p.slot+part+Number(near);
 if(!geos[k]){
  const kit=workshop(near);build(p,kit);
  geos[k]=kit.finish();castMeshes.add(k);
 }
 batches.part(k,0xffffff,joints[depth],clay);
}

// The 4×3 atlas is generated only for the active match. Coordinates in
// the painting correspond to a 300 × 340 mm frontal projection. The
// cheeks, nose, lips and eye sockets also have actual depth in profile.
function paintFace(g,p){
 const {skin,form:f,id}=p;
 const amber=css(skin),warm=css(swatchColor(skin,0xffc7a0,.28));
 const fine=['medusa','fan','falcon','climber','rigger','manta','wraith'].includes(f);
 const dark=css(swatchColor(skin,0x481629,.68));
 const eye=tide?['#63fff3','#a2e7ff','#f7c45f','#e19dff'][id%4]:['#a7764a','#44848e','#507e61','#7d6248'][id%4];
 const weather=['marshal','warden','raider','sapper'].includes(f);
 const line=(shape,paint)=>{g.fillStyle=paint;g.fill(new Path2D(shape))};
 const light=(x,y,w,h,c)=>{
  g.save();g.translate(x,y);g.scale(w,h);
  const v=g.createRadialGradient(0,0,0,0,0,1);v.addColorStop(0,c);v.addColorStop(1,c.slice(0,7)+'00');
  g.fillStyle=v;g.fillRect(-1,-1,2,2);g.restore();
 };
 g.fillStyle=amber;g.fillRect(-150,-170,300,340);
 light(-19,-27,122,190,warm+'a8');
 light(0,113,102,45,dark+'37');
 for(const side of [-1,1]){
  g.save();g.scale(side,1);
  light(72,35,50,28,'#b4404151');light(54,30,41,15,'#ffe1bc68');
  light(49,-1,58,37,dark+'81');
  line('M15 12L28 -8Q52 -15 90 -8L70 16 33 17Z',dark+'52');
  line('M21 9Q45 -4 78 3 Q46 -11 21 9',dark);
  line('M22 11Q45 -4 79 2 Q66 25 26 17Z','#ffead7');
  g.save();g.clip(new Path2D('M22 11Q45 -4 79 2 Q66 25 26 17Z'));
  for(const [r,c] of [[12,'#221222'],[10,eye],[5.5,'#1b1826']]){
   g.beginPath();g.arc(47,8,r,0,tau);g.fillStyle=c;g.fill();
  }
  light(47,16,8,5,tide?'#d6ffffdf':'#ffe8b778');
  g.beginPath();g.arc(44,5,2.8,0,tau);g.fillStyle='#fff';g.fill();g.restore();
  line('M20 12Q36 -6 68 -2L89 -6 73 6Q49 -3 20 12','#251321');
  line('M38 18Q61 23 77 6L72 14Q60 22 38 18','#5c3031');
  line('M13 -20L41 -24 67 -33 91 -22 70 -24 33 -10 17 -10Z',fine?'#452139':'#261c27');
  if(!fine)line('M17 -13L23 -26 48 -28 69 -36 77 -30 37 -16Z','#291e2a');
  if(weather)line('M33 24L58 28 78 19 62 30Z',dark+'99');
  if(tide){
   line(id%2?'M80 13L93 -3 84 26 55 45 72 28Z':'M83 10L66 32 79 26 60 60 91 24Z',css(p.coat)+'da');
   line('M68 37L88 18 77 34Z',css(p.trim));
  }else if(side===1&&id%3===0){
   line('M53 -48L60 -26 63 -22 70 20 72 42 69 40 62 5 55 -24Z',warm);
  }
  line('M6 9L18 41 23 49 8 52 13 44Z',dark+'4b');
  line('M4 53 Q17 46 21 51L13 54Z',dark);
  g.restore();
 }
 light(-2,42,10,8,'#ffe5bfba');
 if(weather){
  line('M-100 29L-73 65 -39 74 -27 65 29 65 40 74 79 59 101 28 94 117 0 165 -90 117Z','#37213655');
  for(let j=-9;j<=9;j++)light(j*4,114+2*sin(j),1.4,7,'#35222c58');
 }
 line('M-36 80L-11 72 0 74 10 72 36 79 9 92 -10 92Z',fine?'#b0454f':'#af614f');
 line('M-39 77Q-13 79 0 78L12 79 41 76 16 82 -12 83Z','#532433');
 light(-4,87,20,3,'#ffbf998e');light(-4,104,30,8,dark+'74');light(-5,119,28,12,'#ffd2a181');
}
function createFaces(){
 faces=document.createElement('canvas');faces.width=1024;faces.height=768;
 const g=faces.getContext('2d');
 for(const p of rigs){
  g.save();g.translate(256*(p.slot%4)+128,256*Math.floor(p.slot/4)+128);
  g.scale(256/300,256/340);paintFace(g,p);g.restore();
 }
 const map=new T.CanvasTexture(faces);map.colorSpace=T.SRGBColorSpace;
 faceInk=new T.MeshPhongMaterial({map,vertexColors:true,shininess:12,specular:0x1d120e});
}
function skull(p,near){
 const pos=[],uv=[],indices=[],paint=[],n=near?40:16;
 const narrow=['climber','medusa','lynx','fan','manta','falcon','rigger'].includes(p.form);
 const jaw=narrow?.83:1+(p.id%4)*.036;
 const profile=[[-144,21*jaw,75,33],[-134,44*jaw,88,26],[-108,73*jaw,103,15],
 [-85,89*jaw,109,12],[-63,100,121,4],[-48,106,127,2],[-33,111,131,1],
 [-15,112,131,0],[6,107,132,0],[26,109,137,-1],[62,112,135,-6],
 [99,100,112,-8],[131,71,79,-9],[151,18,20,-8]];
 const count=near?37:15;
 const fall=(x,r)=>Math.exp(-(x*x)/(r*r));
 for(let i=0;i<count;i++){
  const y=lerp(-144,151,i/(count-1)),k=max(1,profile.findIndex(q=>q[0]>=y));
  const l=profile[k-1],r=profile[k],t=(y-l[0])/(r[0]-l[0]);
  const [_,w,d,cz]=l.map((v,j)=>lerp(v,r[j],t));
  for(let j=0;j<n;j++){
   const a=tau*j/n,x=w*sin(a),side=abs(x),front=clip(cos(a)*3);
   const arch=fall(side-48,32),bridge=fall(x,14+(p.id%4));
   const brow=arch*(7*fall(y-12,12)-8*fall(y+8,14));
   const z=cz+d*cos(a)+front*(brow+11*fall(side-62,27)*fall(y+36,18)+
    bridge*(19*fall(y+24,38)+17*fall(y+43,10))+6*fall(x,36)*fall(y+83,11)+9*fall(x,34)*fall(y+119,18));
   pos.push(.001*x,.001*y,.001*z);
   const tx=front>0?x:(sin(a)>0?121:-121);
   uv.push((p.slot%4+.5+tx/300)/4,1-(Math.floor(p.slot/4)+.5-y/340)/3);
   const value=.54+.44*front+.1*fall(y+34,28)-.19*fall(y+137,11);
   paint.push(value,value,value+.017);
   if(i>0){
    const b=i*n+j,h=i*n+(j+1)%n;
    indices.push(b-n,h-n,b,h-n,h,b);
   }
  }
 }
 const geo=new T.BufferGeometry();
 for(const [key,attr,dim] of [['position',pos,3],['color',paint,3],['uv',uv,2]])geo.setAttribute(key,new T.Float32BufferAttribute(attr,dim));
 geo.setIndex(indices);geo.computeVertexNormals();return geo;
}

// Hair, ears and headwear are one mesh per wearer. The silhouette is
// shared between the live actor, card portrait and rotating model lens.
function styleHead(p,{cut,strand,bead,near}){
 const {skin,trim:b,coat:c,form:f,id}=p;
 const braid=['rigger','falcon','climber','medusa','fan','wraith','manta'].includes(f);
 const fur=['wolf','bear','stag'].includes(f),guard=f==='keep'||f==='crab';
 const hair=({medusa:0xd2f9ec,falcon:0x412044,lynx:0x170f32,fan:0x281844,stag:0x503429,crab:0xe3aa58,
  wolf:0xaab2cf,bear:0x6a2e22,raider:0x382328,scout:0x183346,climber:0xe2e4ed,courier:0xbd3320,
  diver:0x1d343d,warden:0xc2b29a,wraith:0xb6f1e8,rigger:0x5e2048,marshal:0x201d32}[f]||p.hair);
 const glint=swatchColor(hair,0xffe9c2,.22);
 const accent=tide?b:({welder:0xff9934,diver:0x81fffc,bulwark:0x91dcff,marshal:0xee9749,scout:0x76ffd4}[f]||b);
 const shadow=swatchColor(hair,0x190f24,.61);
 for(const s of [-1,1]){
  bead(skin,.108*s,-.018,-.009,.024,.046,.028);
  if(near){
   bead(0xb0573e,.118*s,-.019,.008,.009,.027,.009);
   bead(b,.122*s,-.051,.004,.009,.013,.009);
  }
 }
 // A swept undercut below the loose strands. The hairline sits above
 // the eyebrow. The cap wraps around the back, away from the face.
 cut(hair,[[-.096,.079,.049,-.072,shadow],[-.044,.113,.088,-.056,shadow],[.065,.121,.139,-.014,hair,.74],
  [.107,.114,.118,-.02],[.152,.077,.084,-.019,hair,1.16],[.17,.014,.027,-.031]],18);
 if(f==='bulwark'||f==='diver'||f==='welder'){
  // Clamshell communications rig with a separate curved lens.
  const diving=f==='diver',open=f==='welder';
  cut(ink,[[.053,.137,.152,-.007],[.071,.147,.167,-.009,c],[.13,.132,.143,-.024,c],[.165,.095,.115,-.019],[.187,.039,.069,-.022,c]],16);
  for(const s of [-1,1]){
   strand(c,[[.122*s,-.083,-.067,.02],[.131*s,.038,-.06,.041],[.089*s,.136,-.033,.036],[.044*s,.175,-.009,.012]]);
   strand(accent,[[.114*s,.095,.086,.008],[.096*s,.151,.045,.009],[.076*s,.171,-.048,.006]]);
   bead(ink,s*.143,-.007,-.021,.028,.076,.068);
   bead(c,s*.162,-.003,-.019,.014,.05,.046);
   strand(ink,[[s*.13,-.033,.003,.016],[s*.091,-.103,.062,.018],[s*.044,-.133,.12,.011]]);
  }
  const y=open?.098:0;
  for(const side of [-1,1]){
   strand(ink,[[side*.131,y+.012,.02,.045],[side*.091,y+.005,.13,.053],[0,y-.009,.165,.051]],.39);
   strand(diving?0x16627a:open?0x754421:0x28385c,[[side*.128,y+.009,.045,.028],[side*.091,y+.007,.142,.041],[0,y-.009,.176,.038]],.38);
   strand(accent,[[side*.122,y+.019,.081,.002],[side*.079,y+.025,.158,.009],[0,y+.009,.189,.004]],.37);
  }
  if(diving){
   cut(ink,[[-.153,.062,.051,.082],[-.095,.104,.071,.093],[-.041,.095,.064,.105],[-.027,.039,.061,.106]],12);
   for(const s of [-1,1])bead(0x33626c,.086*s,-.084,.117,.035,.041,.045);
  }
  return;
 }
 const bald=f==='sapper';
 const sweep=f==='marshal'||f==='warden'?-1:1;
 const strands=near?15:8;
 for(let j=0;j<strands;j++){
  const d=j/(strands-1),x=(d-.5)*.214*sweep,q=abs(2*d-1),k=rnd(j*17+id);
  const tint=j%4===0?glint:hair;
  const base=.177+.021*k-.061*q,tip=(bald?.103:braid?.019:.067)+.025*k-.062*q*q;
  const width=(near?.027:.039)*(1-.206*q);
  const fore=braid?.033:.068;
  if(bald)continue;
  const crest=f==='raider'||f==='courier'||f==='climber';
  const lift=crest?.108*(1-q):0;
  const lock=[
    [x*.72,.085,-.13,.027,.51,shadow],[x*.81-.031*sweep,base-.022,-.074,width*1.26,.8,hair],
    [x*.9-.009*sweep,base+lift,.021,width*1.32,1.13,tint],
    [x+.016*sweep,base*.831+lift*.78,.087-q*.049,width*1.17,1.04,hair],
    [x+.029*sweep,.055+tip*.73+lift*.46,.128-.079*q*q,width*.78,.86],
    [x+.063*sweep,tip,.144-.091*q*q,.001,.58,shadow]];
  if(crest){
   lock[4][2]-=.079*(1-q);lock[5][1]=base+lift+.021;lock[5][2]=-.116;lock[5][0]=x+.087*sweep;
   lock.splice(3,2,[x+.036*sweep,base+lift+.036,-.026,width,.83]);
  }else if(f==='medusa'||f==='manta'){
   const side=x>0?1:-1;
   lock[4][0]=x+.038*side;lock[5][0]=x*.65+.075*side;lock[5][2]=.113-q*.07;
   lock[5][1]=fore-.114*q;
  }
  strand(hair,lock,.84,near?8:5);
  if(near&&j%3===1)strand(glint,lock.slice(1,-1).map(([x,y,z,w],i)=>[x+.006,y+w*.73,z+.3*w,.003,i===2?1:.58]),.65,4);
 }
 for(const s of [-1,1]){
  if(fur||braid||guard){
   const n=near?6:3;
   for(let j=0;j<n;j++){
    const d=j/n,xx=.101+.08*d,tail=braid?.47:.246;
    strand(hair,[[s*.084,.129,-.092,.033],[s*.115,.041,-.104+.117*d,.05,.81],
     [s*xx,-.081,-.144+.157*d,.052,1.11,j%3?hair:glint],[s*(xx+.016),-.18,-.24+.178*d,.041,.92],
     [s*(xx+.025),-tail+.082*d,-.34+.126*d,.001,.69,shadow]]);
   }
  }
  if(fur){
   const ear=f==='wolf'?.281:.218;
   strand(hair,[[s*.091,.089,-.041,.062],[s*.128,.172,-.031,.052],[s*.161,ear,-.061,.001]],.81);
   strand(0xa7584a,[[s*.103,.126,.005,.014],[s*.128,.175,.009,.032],[s*.155,ear-.016,-.035,.001]]);
   if(f==='stag'){
    strand(b,[[s*.076,.112,-.026,.034],[s*.179,.208,-.046,.021],[s*.234,.297,-.153,.016],[s*.205,.413,-.186,.001]]);
    for(let j=0;j<3;j++)strand(b,[[s*(.13+j*.03),.166+.052*j,-.033-.046*j,.018],[s*(.156+.057*j),.257+.038*j,-.02-.042*j,.01],[s*(.152+.056*j),.3+.044*j,.046-.057*j,.001]]);
   }
  }
  if(guard){
   strand(b,[[s*.025,.044,.149,.011],[s*.1,.089,.104,.048],[s*.163,.131,.012,.036],[s*.215,.256,-.156,.019],[s*.172,.347,-.235,.002]],.91);
   strand(c,[[s*.146,.107,.008,.04],[s*.114,.024,.069,.027],[s*.088,-.083,.1,.012],[s*.043,-.134,.113,.001]]);
  }
  if(!tide){
   const pad=f==='scout'||f==='sapper'||f==='ghillie';
   if(pad)bead(ink,.138*s,.004,-.022,.03,.056,.055);
   if(pad)bead(accent,.163*s,.017,-.017,.008,.027,.028);
   if(s===-1&&near)strand(ink,[[-.127,-.019,.002,.007],[-.13,-.074,.072,.006],[-.052,-.093,.136,.006],[-.042,-.093,.139,.012]],1);
  }
 }
 if(f==='wolf'||f==='bear'){
  for(const s of [-1,1]){
   bead(f==='wolf'?0xccbed4:0xb67753,s*.031,-.072,.143,.047,.045,.044);
   strand(ivory,[[s*.046,-.099,.151,.013],[s*.045,-.121,.164,.004]]);
  }
  bead(ink,0,-.049,.178,.039,.023,.021);
 }
 if(f==='ranger'||f==='warden'){
  const brim=f==='ranger'?.256:.212;
  cut(c,[[.052,brim,brim,0,shadow],[.063,brim,brim,0,b],[.069,.149,.158,0,c],[.086,.14,.149,0,hide],[.139,.131,.149],[.192,.089,.095]],18);
  strand(b,[[.1,.093,.054,.014],[.186,.21,.016,.03],[.224,.243,-.179,.001]]);
 }else if(f==='lynx'||f==='scout'||f==='ghillie'||f==='wraith'){
  for(const s of [-1,1])strand(c,[[0,.156,.021,.081],[s*.102,.128,.012,.081],[s*.145,.032,-.015,.066],[s*.154,-.167,-.09,.089],[s*.21,-.207,-.136,.011]],1.74);
  if(f!=='wraith')cut(ink,[[-.144,.049,.052,.079],[-.092,.096,.063,.09],[-.05,.103,.06,.091],[-.032,.034,.034,.134]],12);
  if(f==='lynx')for(const s of [-1,1])strand(c,[[s*.109,.152,-.012,.051],[s*.161,.282,-.089,.003]]);
 }else if(tide&&!fur){
  const tiara=f==='medusa'||f==='fan'||f==='manta';
  for(let s of [-1,1]){
   strand(b,[[0,.041,.147,.01],[s*.065,.067,.13,.014],[s*.115,.091,.074,.012],[s*.146,.158,-.063,.001]]);
   if(tiara)for(let j=0;j<3;j++){
    const h=.223+j*.041;
    strand(j===1?c:b,[[s*.111,.055,.072-j*.048,.014],[s*(.142+.018*j),.151-j*.029,-.014-.052*j,.025],[s*(.118+.067*j),h,-.141-.054*j,.001]],.48);
   }
  }
  bead(b,0,.053,.154,.022,.036,.01);bead(0x42ddf2,0,.054,.165,.012,.024,.007);
 }
}
function headpiece(p,mark,detail=true){
 const near=detail&&(opts.mode==='model'||opts.mode==='lineup'||groundView()||px>60);
 const k='visage'+p.slot+Number(near);
 if(!geos[k]){geos[k]=skull(p,near);castMeshes.add(k)}
 if(!faceInk&&typeof Path2D!=='undefined'&&rigs?.length)createFaces();
 batches.part(k,faceInk?0xffffff:p.skin,joints[depth],faceInk||clay);
 costumePart(p,'hair',near,styleHead);
}

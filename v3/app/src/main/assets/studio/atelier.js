'use strict';
// Paused inspection uses the same design, equipment and skeleton as the pitch.
// A restricted spectator cannot inspect the other team's loadout.
let backdrop;
function cyclorama(){
 if(backdrop)return backdrop;
 const board=document.createElement('canvas');
 board.width=384;board.height=512;
 const g=board.getContext('2d');
 const fade=g.createRadialGradient(188,207,12,191,228,296);
 fade.addColorStop(0,tide?'#45656b':'#4d586d');
 fade.addColorStop(.48,tide?'#243f49':'#293446');
 fade.addColorStop(1,'#0a1220');
 g.fillStyle=fade;g.fillRect(0,0,384,512);
 if(tide){
  g.lineWidth=.65;
  g.translate(192,214);
  for(const r of [146,151,171]){
   g.strokeStyle='#bfeea120';g.beginPath();g.arc(0,0,r,0,tau);g.stroke();
  }
  g.fillStyle='#eedeb729';
  for(let i=0;i<60;i++){g.fillRect(-.55,151,1.1,i%5?4:16);g.rotate(tau/60)}
 }else{
  g.fillStyle='#9fc8ee0b';
  g.transform(1,0,-.32,1,0,0);
  for(const x of [123,142,381,410])g.fillRect(x,0,x%2?35:5,512);
 }
 backdrop=new T.CanvasTexture(board);backdrop.colorSpace=T.SRGBColorSpace;return backdrop;
}
// Model and Match pose share a pedestal. Match pose replays the exact
// skeleton at a fixed origin and view heading, including recoil and death.
function inspectedSlot(id,side){
 return side>=0?side*6+id%6:id;
}
function nextBeat(id,t){
 const frames=tracks[id];
 for(let n=1;n<=frames.length;n++){
  const k=(Math.floor(t)+n)%frames.length,e=frames[k].act;
  if(!e||e[0]!==k||!D.frames[k].u[id][2])continue;
  const hold={FIRE:.12,SLASH:.86,ARROW:.84}[e[3]]??.94;
  return min(D.frames.length-1,k+hold);
 }
 return null;
}
function describePose(id,k,m,u){
 if(!u[2])return 'Out';
 if(m.channel)return D.frames[k].bomb==='PLANTING'?'Planting':'Defusing';
 if(m.reload>0||u[6])return 'Reloading';
 if(u[5])return 'Stunned';
 if(m.act){
  const e=tracks[id][k].act;
  if(e[3]==='FIRE'&&e[11])return e[9]+' · '+(e[10]||e[11]+(e[11]===1?' round':' rounds'));
  return e[9]||({SLASH:'Melee attack',ARROW:'Ranged attack'}[m.act.type]||m.act.type);
 }
 if(m.pain>.1)return 'Hit';
 return m.run>.12?'Moving':'Ready';
}
function fitting(f,t){
 const id=inspectedSlot(opts.id,opts.vision),person=D.cast[id],u=f.u[id];
 const live=opts.mode==='pose',k=Math.floor(t);
 const m=live?movement(f,D.frames[min(D.frames.length-1,k+1)],k,t,id):null;
 const close=opts.zoom>1.2;
 const room=live?(tide?3.05:2.76):2.58;
 const fitSize=min(sw/room,(sh-45)/room);
 px=max(8,close?min(sw/1.29,(sh-45)/1.16):fitSize);
 const subject=rigs[id];
 const floating=['medusa','manta'].includes(subject.form);
 const height=close?1.39*lerp(1,subject.h,.773)*1.036+(floating?.112:0):live&&tide?1.117:.945;
 const aim=height-(live?(close?.91:.24)*m.fallen+(close?.37:.08)*m.channel:0);
 const yaw=(live?.91:.24)+PI*.25*opts.rotation;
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
 if(live){
  perform(subject,id,u,{...m,x:0,z:0,yaw:PI/2-yaw},1,t);
 }else{
  const standing=u.slice();standing[6]=standing[5]=0;standing[9]=-1;
  figure(subject,id,standing,0,0,PI/2-yaw,t,0,0,null,0,0,1,0,1);
 }
 people.flush();
 stage.background=cyclorama();gfx.render(stage,cam);stage.background=null;
 ctx.save();ctx.textAlign='center';
 ctx.fillStyle='#0b1523ef';ctx.fillRect(0,sh-45,sw,45);
 ctx.font='bold 17px system-ui';ctx.fillStyle='#fff9ec';ctx.fillText(person[1],sw/2,sh-24,sw-20);
 ctx.font='bold 10px system-ui';ctx.fillStyle=css(team[id<6?0:1]);
 const caption=live?describePose(id,k,m,u):person[2]+'   /   '+String(id+1).padStart(2,'0')+' OF 12';
 ctx.fillText(caption,sw/2,sh-8,sw-12);
 if(live){
  const w=min(206,sw*.6);
  ctx.fillStyle='#314058';ctx.fillRect((sw-w)/2,sh-46,w,3);
  ctx.fillStyle=css(team[id<6?0:1]);ctx.fillRect((sw-w)/2,sh-46,w*clip(u[2]/max(1,u[3])),3);
  if(m.channel)objectiveStrip(f,t);
 }
 ctx.restore();
}

// Mesh painter for the cast. Each profile is baked into indexed geometry
// once per level of detail, then transformed on the live skeleton. All
// coordinates are in the local space of that joint, facing positive Z.
const castMeshes=new Set();
let faces=null,faceInk=null;
function clearCast(){
 people.clear();
 if(backdrop){backdrop.dispose();backdrop=null}
 for(const k of castMeshes){geos[k].dispose();delete geos[k]}
 castMeshes.clear();
 if(faceInk){faceInk.map.dispose();faceInk.dispose();faces=faceInk=null}
}
function swatchColor(a,b,t){
 return new T.Color(a).lerp(new T.Color(b),t).getHex();
}
// Shading is driven by a small material parameter on the shared geometry.
// Bright trim gets a moving specular highlight, cloth keeps broad shading.
// Hair has its own softer reflecting band along the sweep of the locks.
const wardrobe=new T.MeshPhongMaterial({vertexColors:true,specular:0x110f18,shininess:14});
wardrobe.onBeforeCompile=s=>{
 s.vertexShader='attribute float finishType; varying float sheen;\n'+s.vertexShader.replace('#include <begin_vertex>',
  '#include <begin_vertex>\n sheen=finishType;');
 s.fragmentShader='varying float sheen;\n'+s.fragmentShader.replace('#include <opaque_fragment>',`
  vec3 view=normalize(vViewPosition);
  vec3 dir=normalize(mat3(viewMatrix)*vec3(-.6,.85,.58));
  vec3 reflection=reflect(-view,normal);
  float up=dot(dir,normal);
  float wrap=smoothstep(-.42,.44,up);
  float line=1.0-clamp(dot(normal,view),0.,1.);
  float metal=max(0.,sheen),hair=max(0.,-sheen);
  float roll=dot(reflection,normalize(vec3(.36,.92,.13)));
  float peak=smoothstep(.77,.89,roll)+.74*smoothstep(.957,.976,roll);
  float band=1.-smoothstep(.028,.20,abs(roll-.39));
  vec3 c=diffuseColor.rgb;
  vec3 paint=c*mix(vec3(.26,.26,.44),vec3(1.22,1.12,.99),wrap);
  paint+=vec3(.075,.17,.245)*line*line;
  paint+=metal*(.07+peak*.52+band*.27)*(.35+c);
  paint+=hair*(peak*.105+band*.078)*(.31+c);
  outgoingLight=mix(outgoingLight,paint,.73);
  #include <opaque_fragment>`);
};
function workshop(near,design,part){
 const xyz=[],rgb=[],ix=[],finishType=[];
 const hair=part==='hair',trim=design.trim;
 const metallic=part==='relic'||part==='shield';
 function dot(x,y,z,c,a=1){
  xyz.push(x,y,z);
  col.setHex(c);
  finishType.push(c===trim||c===brass||c===iron||c===ivory?1:c===design.skin?0:hair?-.6:metallic?.65:0);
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
  g.setAttribute('finishType',new T.Float32BufferAttribute(finishType,1));
  g.setIndex(ix);g.computeVertexNormals();
  return g;
 }
 return {strand,cut,bead,finish,near};
}
function costumePart(p,part,near,build){
 const k='cast'+p.slot+part+Number(near);
 if(!geos[k]){
  const kit=workshop(near,p,part);build(p,kit);
  geos[k]=kit.finish();castMeshes.add(k);
 }
 batches.part(k,0xffffff,joints[depth],near?wardrobe:clay);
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
  g.save();
  // Different set, tilt and lids for each face. Keep the orbit in the
  // same range as the relief on the skull, including in profile.
  g.translate(48,7);g.rotate((id%5-2)*.04+(weather?.071:0));
  g.scale(.93+.033*(id%4),weather?.84:fine?1.09:.97);g.translate(-48,-7);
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
  g.restore();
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
// The source sheet is four columns of original 3D face paint. Eyes and
// lips are registered separately by row. Extend the skin past the temples
// on a scratch canvas before projecting onto the curved head.
const portraitBases=[
 0xa65b38,0xd99367,0xca967d,0x7d432c,0xb7714e,0x9a5739,0xbf8460,0x81452f,
 0xd68d64,0x955438,0xb87b58,0x79402c,0xc07b53,0xde9c76,0xc78262,0x995432
];
function likeness(form,id){
 const choices=tide?{
  medusa:[0,1],manta:[2,3],fan:[1,2],falcon:[3,0],keep:[4,7],lynx:[2,1],
  wolf:[5,4],bear:[5,7],raider:[7,4],crab:[6,5],ranger:[4,6],stag:[6,7]
 }:{
  marshal:[8,10],courier:[12,14],scout:[13,8],wraith:[14,13],ghillie:[11,9],
  sapper:[10,9],bulwark:[11,10],diver:[9,8],welder:[9,11],climber:[13,14],
  rigger:[15,12],warden:[10,9]
 };
 const row=choices[form];
 return row[id>=12&&id%7===0?1:0];
}
let portraitReady=false;
const portraitSource=typeof Image==='undefined'?null:new Image();
function receivePortraits(){
 if(!portraitSource||portraitSource.src)return;
 portraitSource.onload=()=>{
  portraitReady=true;
  if(faces){
   paintCast();faceInk.map.needsUpdate=true;sheetKey=null;
   if(gfx)draw(current);
  }
 };
 portraitSource.src=visageURL;
}
function transfer(g,patch,p){
 const k=p.face,row=k>>2,s=portraitSource.width/4;
 const ly=[.243,.194,.203,.243][row],lip=[.778,.729,.718,.792][row];
 const width=[196,189,196,201,201,202,198,206,199,205,201,204,194,194,193,197][k];
 const h=76/(lip-ly),y=6-h*ly;
 const x=(k%4)*s+2,top=row*s+2;
 patch.save();
 patch.clearRect(0,0,300,340);
 patch.translate(150,170);
 patch.drawImage(portraitSource,x,top,s-4,s-4,-width/2,y,width,h);
 const blend=patch.createLinearGradient(0,y-23,0,y+2);
 blend.addColorStop(0,css(p.skin));blend.addColorStop(1,css(p.skin)+'00');
 patch.drawImage(portraitSource,x,top,s-4,5,-width/2,y-24,width,25);
 patch.fillStyle=blend;patch.fillRect(-width/2,y-24,width,27);
 patch.drawImage(portraitSource,x,top+s-10,s-4,5,-width/2,y+h-1,width,42);
 patch.globalCompositeOperation='destination-in';
 const feather=(a,b,c,d,edge)=>{
  const blend=patch.createLinearGradient(a,b,c,d);
  for(const [at,alpha] of [[0,0],[edge,1],[1-edge,1],[1,0]])blend.addColorStop(at,'rgba(0,0,0,'+alpha+')');
  patch.fillStyle=blend;patch.fillRect(-150,-170,300,340);
 };
 feather(-width/2,0,width/2,0,.111);
 feather(0,-71,0,151,.154);
 patch.restore();
 g.fillStyle=css(p.skin);g.fillRect(-150,-170,300,340);
 g.drawImage(patch.canvas,-150,-170);
}
function paintCast(){
 const g=faces.getContext('2d');
 let patch;
 if(portraitReady){
  const board=document.createElement('canvas');
  board.width=300;board.height=340;
  patch=board.getContext('2d');
 }
 for(const p of rigs){
  g.save();g.translate(256*(p.slot%4)+128,256*Math.floor(p.slot/4)+128);
  g.scale(256/300,256/340);
  if(patch)transfer(g,patch,p);else paintFace(g,p);
  g.restore();
 }
}
function createFaces(){
 receivePortraits();
 faces=document.createElement('canvas');faces.width=1024;faces.height=768;
 paintCast();
 const map=new T.CanvasTexture(faces);map.colorSpace=T.SRGBColorSpace;map.anisotropy=4;
 faceInk=new T.MeshPhongMaterial({map,vertexColors:true,shininess:18,specular:0x110c0a});
 // The atlas already has soft shadows. Use restrained moving light on
 // the sculpted surface so eyes stay legible from the high match camera.
 faceInk.onBeforeCompile=s=>{
  s.fragmentShader=s.fragmentShader.replace('#include <opaque_fragment>',`
    float edge=1.0-max(dot(normal,normalize(vViewPosition)),0.);
    outgoingLight=mix(outgoingLight,diffuseColor.rgb*vec3(1.04,.99,1.02),.58);
    outgoingLight+=vec3(.085,.108,.155)*edge*edge*.39;
    #include <opaque_fragment>`);
 };
}
function skull(p,near){
 const pos=[],uv=[],indices=[],paint=[],n=near?40:16;
 const narrow=p.face<4||p.face>=12;
 const jaw=narrow?.84+(p.id%5)*.018:1.042+(p.id%4)*.043;
 const profile=[[-145,19*jaw,71,37],[-134,44*jaw,88,26],[-108,73*jaw,103,15],
 [-85,86*jaw,109,12],[-63,narrow?95:106,121,4],[-48,106,127,2],[-33,111,131,1],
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
   const arch=fall(side-48,32),bridge=fall(x,16+(p.id%5));
   const brow=arch*(5*fall(y-12,14)-6*fall(y+8,15));
   const z=cz+d*cos(a)+front*(brow+8*fall(side-62,28)*fall(y+36,23)+
    bridge*(15*fall(y+24,34)+16*fall(y+44,13))+6*fall(x,36)*fall(y+83,11)+9*fall(x,34)*fall(y+119,18));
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
// Long ribbon-like locks use tapered spline sections. High detail adds
// thin coloured sweeps along the crest, without per-frame tessellation.
function curl(strand,c,points,ratio,near,accent){
 const smooth=[];
 for(let i=0;i<points.length-1;i++){
  const l=points[max(0,i-1)],a=points[i],b=points[i+1],r=points[min(i+2,points.length-1)];
  smooth.push(a);
  if(near)smooth.push([0,1,2,3].map(j=>(9*(a[j]+b[j])-l[j]-r[j])/16).concat([.5*((a[4]??1)+(b[4]??1)),a[5]??c]));
 }
 smooth.push(points[points.length-1]);
 strand(c,smooth,ratio,near?8:5);
 if(near&&accent)strand(accent,smooth.slice(2,-1).map(([x,y,z,w],i)=>
  [x-.006,y+w*(i<3?.69:.28),z+w*(i<3?.37:.81),i===0?.001:.0026,i<4?.87:.42]),.45,4);
}
function styleHead(p,{cut,strand,bead,near}){
 const {skin,trim:b,coat:c,form:f,id}=p;
 const braid=['rigger','falcon','climber','medusa','fan','wraith','manta'].includes(f);
 const fur=['wolf','bear','stag'].includes(f),guard=f==='keep'||f==='crab';
 const hair=({medusa:0xd2f9ec,falcon:0x412044,lynx:0x170f32,fan:0x281844,stag:0x503429,crab:0xe3aa58,
  wolf:0xaab2cf,bear:0x6a2e22,raider:0x382328,scout:0x183346,climber:0xe2e4ed,courier:0xbd3320,
  diver:0x1d343d,warden:0xc2b29a,wraith:0xb6f1e8,rigger:0x5e2048,marshal:0x201d32}[f]||p.hair);
 const glint=swatchColor(hair,0xffe9c2,.135);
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
 const strands=near?19:8;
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
   const rise=.055*(1-q),flight=.047*sin(j*4);
   lock.length=0;
   lock.push([x*.91,.049,.069,.029,.42,shadow],[x*.87,.121,.093-q*.036,width*1.1,.83],
    [x+.01,.163+rise,.042,width*1.45,1.21,tint],[x+.019,.174+rise+lift*.38,-.048,width*1.34,.96],
    [x+.066,.168+lift+flight,-.124,width*.74,.87],[x+.091,.118+lift+flight,-.221+k*.066,.001,.58,shadow]);
  }else if(f==='medusa'||f==='manta'){
   const side=x>0?1:-1;
   lock[4][0]=x+.038*side;lock[5][0]=x*.65+.075*side;lock[5][2]=.113-q*.07;
   lock[5][1]=fore-.114*q;
  }
  curl(strand,hair,lock,.82,near,j%3===1?glint:null);
 }
 for(const s of [-1,1]){
  if(f==='courier'||f==='climber'||f==='raider'||f==='marshal'){
   for(let j=0;j<(near?8:3);j++){
    const x=.078+.007*j,offset=.016*sin(j*3.2);
    curl(strand,hair,[[s*.084,.068,.062,.024],[s*.101,.107,.024,.022],[s*x,.095+.008*j,-.068,.022],
     [s*(x-.013),.076+.004*j,-.13,.019,.76],[s*(x-.017),.004*j+offset,-.158,.002,.46,shadow]],
     1.18,near,j%4===1?glint:null);
   }
  }
  if(fur||braid||guard){
   const n=near?6:3;
   for(let j=0;j<n;j++){
    const d=j/n,xx=.108+.084*d,tail=(braid?.48:.26)+.077*sin(j*2.4);
    curl(strand,hair,[[s*.084,.129,-.092,.033],[s*.115,.041,-.104+.117*d,.05,.81],
     [s*xx,-.081,-.144+.157*d,.052,1.11,j%3?hair:glint],[s*(xx+.016),-.18,-.24+.178*d,.041,.92],
     [s*(xx+.058),-.2-.09*d,-.277+.132*d,.031,.87],[s*(xx+.025),-tail+.082*d,-.34+.126*d,.001,.69,shadow]],.79,near,j%3?null:glint);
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
  for(const s of [-1,1]){
   curl(strand,ink,[[0,.173,.103,.014],[s*.086,.14,.128,.018],[s*.15,.03,.1,.021],[s*.165,-.079,.06,.013],[s*.216,-.204,-.07,.002]],.65,near,b);
   if(f==='ghillie'){
    for(let j=0;j<6;j++){
     const x=.04+j*.025;
     strand(j%2?0x827c46:0x475132,[[s*x,.191-j*.017,-.04,.003],[s*(x+.017),.176-j*.023,.044,.029],
      [s*(x+.032),.156-j*.025,.091,.019],[s*(x+.02),.097-j*.025,.137,.001]],.35);
    }
   }
  }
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

// Rings are placed on the spine, from the pelvis to the nape. The harness
// and seams follow the chest rather than sticking out as flat decals.
// Separate silhouette breaks at the head and at each shoulder help
// recognition when only the back of the model is visible.
function insignia(p,{cut,strand,bead,near},signal){
 const {form:f,coat:c,trim:b}=p;
 const light=swatchColor(c,ivory,.2),dark=swatchColor(c,ink,.8);
 const field=f==='marshal'||f==='scout'||f==='warden';
 const heavy=['welder','bulwark','sapper','diver'].includes(f);
 for(const s of [-1,1]){
  const draw=(col,path,d=.6)=>strand(col,path.map(([x,...r])=>[s*x,...r]),d);
  if(tide){
   if(['keep','crab','falcon','wolf','bear','fan'].includes(f))continue;
   const wing=f==='medusa'||f==='manta';
   for(let j=0;j<2;j++){
    const x=.221+.045*j,h=.558-j*.032;
    draw(dark,[[.133,h-.064,.01,.034],[x,h-.063,0,.095],[x+.082,h-.073,-.012,.034],[x+.125,h-.077,-.053,.001]],1.16);
    draw(j?c:light,[[.106,h-.067,.023,.009],[x,h-.014,.016,.052],[x+.074,h,-.032,.041],[x+(wing?.145:.113),h+(wing?.119:.043),-.139,.001,1.63,b]],1.78);
    draw(b,[[.114,h-.06,.082,.001],[x,h-.042,.103,.012],[x+.075,h-.032,.022,.008],[x+(wing?.145:.113),h+(wing?.119:.043),-.139,.001]]);
   }
   bead(b,.239*s,.5,.11,.024,.041,.013);
   bead(wing?0x3edfc9:c,.239*s,.505,.12,.014,.026,.009);
   if(near)for(let j=0;j<3;j++)draw(b,[[.056,.418+.011*j,.165,.003],[.097,.435+.012*j,.15,.005],[.159,.457+.012*j,.099,.002]]);
  }else{
   if(heavy)continue;
   if(f==='courier'||f==='climber'){
    // Offset shoulder pad, one bare bicep and a wide webbing strap.
    if(s<0){
     draw(dark,[[.154,.513,-.014,.034],[.201,.484,.02,.058],[.269,.435,.024,.045],[.286,.39,.017,.012]],1.96);
     draw(signal,[[.18,.521,.046,.005],[.227,.46,.132,.012],[.278,.407,.086,.003]]);
    }else draw(ink,[[.233,.355,.08,.015],[.209,.439,.094,.029],[.17,.503,.073,.031],[.174,.515,-.078,.033]]);
   }else{
    const upright=field&&s<0||f==='wraith';
    draw(dark,[[.12,.486,.016,.044],[.202,.488,0,.066],[.264,.453,0,.062],[.303,.39,0,.019]],1.87);
    draw(c,[[.131,.524,.016,.006],[.212,.515,0,.051],[.262,.487,-.01,.039],[.295,.442,-.014,.014]],2.32);
    draw(signal,[[.164,.508,.083,.005],[.237,.474,.123,.013],[.292,.412,.059,.005]]);
    if(upright)draw(light,[[.174,.503,.087,.019],[.223,.53,.057,.029],[.243,.596,-.049,.012],[.184,.648,-.154,.002]],1.31);
   }
   if(!near)continue;
   for(let j=0;j<3;j++){
    draw(j===0?signal:iron,[[.073,.247-.029*j,.176,.006],[.147,.28-.028*j,.177,.013],[.165,.321-.028*j,.143,.005]]);
   }
   draw(iron,[[.171,.412,.124,.003],[.182,.46,.122,.008],[.17,.507,.091,.003]]);
  }
 }
 if(near&&!tide&&field){
  for(let j=0;j<3;j++)strand(j===1?b:signal,[[-.055,.47-j*.021,.151,.003],[0,.442-j*.021,.171,.009],[.055,.47-j*.021,.151,.003]]);
 }
}
function tailor(p,kit){
 const {coat:c,trim:b,form:f,skin}=p,{cut,strand,near,bead}=kit;
 const mix=swatchColor,shade=mix(ink,c,.14),light=mix(c,ivory,.16);
 const plate=['keep','crab','bulwark','diver','welder','sapper'].includes(f);
 const thin=['medusa','manta','fan','wraith','rigger','climber','scout','lynx'].includes(f);
 const open=f==='bear'||f==='raider'||f==='wolf',bare=f==='courier'||f==='climber';
 const w=thin?.125:plate?.168:.146;
 const cloth=open?skin:bare?ink:c;
 cut(cloth,[[-.1,.136,.104,-.012,ink,.46],[-.064,.19,.132,-.009,shade,.79],
  [.019,.183,.13,-.007,shade],[.145,w,.108,0,cloth,.61],[.239,w+.017,.117,0,cloth,.83],
  [.313,.19,.138,.007],[.389,.211,.15,.01,cloth,1.12],[.45,.234,.128,.001],
  [.49,.21,.117,-.01,cloth,.89],[.522,.124,.088,-.015],[.535,.066,.066,0]],20,plate?.72:.94);
 cut(skin,[[.483,.096,.083,-.006],[.538,.074,.068,.004,skin,.48],
  [.599,.066,.063,.026,skin,.53],[.661,.079,.07,.038]],14);
 // Belt with rolled leather edges and a recessed clasp.
 cut(shade,[[-.008,.189,.146,-.005,ink,.4],[.002,.194,.15,-.006,ink],
  [.017,.189,.148,-.004],[.074,.173,.135,0],[.081,.172,.132,0,tide?b:iron,.83],
  [.087,.165,.128,0]],16,.81);
 if(tide)fantasySuit(p,kit,{open,plate,thin,w,shade,light});
 else fieldSuit(p,kit,{bare,plate,shade,light});
 if(tide)insignia(p,kit,b);
 if(!near)return;
 for(const s of [-1,1]){
  const x=.11*s;
  cut(tide?b:iron,[[.003,.011,.01,.122,b,.56,x],[.076,.01,.014,.114,tide?b:iron,1,x*.94]],6);
  for(let j=0;j<3;j++)bead(tide?b:iron,s*(.06+.017*j),.041,.146-j*.004,.005,.005);
 }
}
function fantasySuit(p,{cut,strand,bead,near},{open,plate,thin,w,shade,light}){
 const {form:f,coat:c,trim:b}=p;
 const sea=f==='manta'||f==='medusa',plume=f==='falcon'||f==='fan',wild=f==='wolf'||f==='bear';
 const jewelTone=({medusa:0x28e4d5,keep:0x45b3ff,fan:0xfa4770,manta:0xc986ff,
  wolf:0x72d3e5,crab:0xff6525,stag:0x94ef74,raider:0xc52139})[f]||0x3ad6a7;
 const velvet=f==='lynx'?0x932e52:open?0x662d32:swatchColor(c,ink,.53);
 function setting(y,z,s){
  const point=(col,off,r)=>cut(col,[[-1.45,.04,.02,.48],[-.25,.98,.5,.8],[.59,.79,.38,1.4],[1.18,.04,.02,1.9]]
   .map(([h,w,d,v])=>[y+s*r*h,s*r*w,s*r*d,z+off*s,col,v]),8);
  point(brass,0,1.11);point(b,.21,1);point(shade,.4,.82);point(jewelTone,.59,.69);
  if(near)bead(ivory,-.16*s,y+.44*s,z+.914*s,s*.088,s*.187,s*.057);
 }
 // Interleaved cuirass scales or laced bodice panels.
 const courses=plate?4:thin?2:3;
 for(let i=0;i<courses;i++){
  const y=.074+i*(plate?.056:.07),q=plate?.079:.099,r=w+i*.009;
  cut(c,[[y,r,.119,.004,shade,.46],[y+.009,r+.004,.124,.005,i%2?b:light,.69],
   [y+.017,r+.006,.125,.006,c,.72],[y+q,r+.014,.132,.009,i%2?c:light,.86]],16,plate?.71:.88);
 }
 if(!open)cut(velvet,[[.443,.13,.098],[.514,.105,.102],[.556,.087,.089,0,velvet,1.27],
  [.567,.088,.085,0,b],[.571,.077,.076]],16);
 for(const s of [-1,1]){
  const path=(col,points,ratio=.52,n=7)=>strand(col,points.map(([x,...rest])=>[s*x,...rest]),ratio,n);
  if(!open){
   const rim=plate?.23:sea?.178:.199;
   path(velvet,[[rim,.481,.021,.056],[.133,.418,.121,.064],[.07,.366,.158,.056],[.004,.344,.168,.013]]);
   path(b,[[rim,.52,.011,.007],[.156,.47,.134,.019],[.09,.416,.188,.011],[0,.391,.199,.006]]);
   path(light,[[.013,.234,.145,.005],[.069,.297,.152,.038],[.154,.382,.126,.054],[rim,.498,.021,.01]]);
   path(b,[[0,.215,.153,.003],[.09,.291,.168,.012],[.176,.373,.14,.022],[rim,.506,.026,.001]]);
   if(near){
    path(ivory,[[.046,.282,.18,.002],[.133,.363,.17,.006],[.18,.431,.128,.002]]);
    path(b,[[.015,.32,.177,.001],[.086,.337,.183,.011],[.117,.389,.157,.003]]);
   }
  }else{
   path(s<0?hide:velvet,[[.208,.485,.024,.065],[.147,.407,.132,.061],[.105,.342,.157,.047],[.001,.221,.142,.028]]);
   path(b,[[.181,.48,.093,.008],[.142,.413,.162,.012],[.077,.32,.181,.009],[.002,.248,.176,.002]]);
  }
  // Flared pauldrons, overlapping feathers or a mantle of tapered locks.
  if(wild){
   for(let j=0;j<(near?9:5);j++){
    const x=.129+.026*j,y=.517-.013*j+.024*sin(j*3),z=.078*cos(1.13*j);
    const h=f==='wolf'?0xbec9da:0xcb8657;
    path(h,[[x-.074,y-.049,z-.06,.042,.26],[x-.011,y+.03,z,.067,.78],
     [x+.042,y+.017,z+.018,.045,1.02],[x+.102,y-.093,z+.071,.002,1.3,ivory]],.79);
   }
  }else if(plate||plume){
   for(let i=0;i<3;i++){
    const a=.205+.034*i,y=.501-.039*i;
    path(i===1?light:c,[[.121,y,.006,.047],[a,y+.013,.007,.085],[a+.081,y+.054,.005,.058],
     [a+.16,y+(plume?.23:.14),-.085,.002,1.49,b]],1.27);
    path(b,[[.114,y-.017,.061,.002],[a,y-.042,.094,.014],[a+.084,y+.015,.082,.01],[a+.16,y+(plume?.23:.14),-.085,.001]]);
   }
  }else{
   path(b,[[.119,.467,.077,.027],[.186,.487,.063,.062],[.261,.454,.055,.058],[.319,.376,.013,.003]],1.5);
   path(light,[[.127,.504,.093,.01],[.219,.494,.126,.041],[.256,.467,.138,.026],[.298,.423,.079,.002]]);
  }
  if(!near)continue;
  // Side flutes and filigree below the ribs.
  path(b,[[.053,.056,.145,.005],[.091,.161,.127,.009],[.131,.268,.105,.015],[.188,.349,.1,.002]]);
  path(b,[[.026,.058,.155,.004],[.031,.128,.148,.005],[.08,.214,.142,.006],[.097,.221,.131,.002]]);
  for(let j=0;j<4;j++)bead(j===1?jewelTone:b,s*(.037+j*.028),.398+.015*j,.191-.003*j,.005,.007);
  for(let j=0;j<3;j++)path(open?hide:b,[[0,.088+.031*j,.148,.004],[.06,.113+.032*j,.145,.004],[.098,.131+.033*j,.121,.002]]);
 }
 setting(open?.268:.371,open?.158:.192,plate?.059:.046);
 setting(.048,.153,.037);
}

function fieldSuit(p,{cut,strand,bead,near},{bare,plate,shade,light}){
 const {form:f,coat:c,trim:b}=p;
 const signal=({marshal:0xf69048,diver:0x65f4c8,scout:0xa1f5db,wraith:0xbce7ff,bulwark:0xffbc41,
  rigger:0xef74a6,climber:0xf86c89,courier:0xfe5429,welder:0xffb94a,ghillie:0xc0d58d})[f]||b;
 insignia(p,{cut,strand,bead,near},signal);
 const front=f==='wraith'||f==='marshal'||f==='warden',fabric=f==='marshal'?0x982e3b:bare?signal:light;
 const rubber=0x161d2c,alloy=0x85949e;
 function panel(col,x,y,z,w,h,d){
  cut(col,[[-1,.79,.65],[-.83,1,1],[.83,1,1],[1,.84,1.22]].map(([v,k,l])=>[y+h*v,w*k,d*k,z,col,l,x]),8,.44);
 }
 cut(plate?rubber:shade,[[.074,.162,.131,0,ink,.54],[.269,.196,.151,.006],[.383,.212,.155,.01],
  [.435,.203,.141,.009],[.469,.176,.118,.003,ink]],12,.68);
 if(plate)cut(c,[[.215,.147,.141,.044,ink],[.245,.187,.15,.042,c,.82],[.407,.212,.154,.035],
  [.44,.193,.14,.03,light],[.482,.128,.094,.02]],10,.46);
 panel(alloy,0,.039,.151,.048,.034,.013);
 panel(rubber,0,.038,.163,.032,.021,.006);
 panel(signal,.009,.039,.17,.014,.005,.004);
 for(const s of [-1,1]){
  const path=(col,pts,r=.52,n=6)=>strand(col,pts.map(([x,...p])=>[s*x,...p]),r,n);
  if(front||bare){
   path(c,[[.115,.018,.082,.048,.42],[.142,.25,.124,.074,.74],[.161,.4,.094,.084],[.206,.491,.014,.075],[.111,.513,-.082,.053]]);
   path(light,[[.115,.253,.156,.003],[.14,.424,.15,.036],[.192,.504,.072,.041],[.152,.577,-.103,.011]]);
   path(signal,[[.106,.249,.164,.002],[.108,.417,.16,.007],[.173,.506,.106,.009],[.17,.555,-.058,.006]]);
  }
  if(!plate){
   path(rubber,[[.07,.068,.117,.022],[.122,.222,.139,.035],[.131,.397,.156,.036],[.143,.51,.044,.037],
    [.113,.505,-.078,.042],[.092,.35,-.171,.042]],.34);
   panel(iron,s*.131,.398,.168,.033,.032,.013);
   panel(rubber,s*.131,.4,.178,.018,.02,.005);
   panel(alloy,s*.131,.401,.182,.026,.006,.006);
  }
  if(!near)continue;
  path(iron,[[.05,.465,.123,.006],[.099,.412,plate?.194:.166,.01],[.112,.283,plate?.193:.158,.004]]);
  if(front)for(let j=0;j<3;j++){
   path(signal,[[.161,.453-j*.021,.155,.004],[.194,.468-j*.021,.121,.007],[.198,.464-j*.021,.099,.002]]);
  }
  const n=plate?2:1;
  for(let j=0;j<n;j++){
   const x=s*(.118-.075*j),z=plate?.171:.146;
   panel(rubber,x,.159,z,.038,.071,.029);
   panel(plate?c:iron,x,.169,z+.014,.033,.055,.03);
   panel(shade,x,.202,z+.031,.035,.026,.018);
   panel(alloy,x,.19,z+.05,.013,.007,.004);
  }
  if(plate)for(let j=0;j<3;j++)panel(j?iron:signal,.119*s,.407-j*.018,.193,.023,.005,.004);
 }
 if(f==='marshal'||f==='sapper'||f==='warden'||f==='ghillie'){
  strand(hide,[[-.19,.49,.08,.047],[-.123,.422,.192,.047],[0,.347,.208,.048],[.137,.247,.207,.048],[.178,.08,.077,.041]],.25);
  if(near)for(let j=-2;j<=2;j++){
   const x=.038*j,y=.338-x*.69;
   strand(brass,[[x-.022,y-.037,.226,.014,.51],[x+.018,y+.028,.226,.015,1.36],[x+.021,y+.033,.226,.015,.41],
    [x+.025,y+.041,.226,.011,1.02],[x+.032,y+.055,.226,.002,1.36]],1);
  }
 }else{
  panel(rubber,0,.333,.192,.069,.063,.016);
  panel(iron,0,.34,.202,.063,.048,.011);
  for(const s of [-1,1])strand(signal,[[0,.313,.218,.008],[s*.041,.36,.219,.01],[s*.05,.365,.219,.003]],.48);
 }
 // Wrapped scarf, low in front so the chin remains visible in motion.
 cut(fabric,[[.466,.11,.119,.016,fabric,.48],[.488,.14,.138,.014],[.524,.145,.123,0,fabric,1.18],
  [.547,.124,.117,-.008,fabric,.78],[.567,.129,.119,-.014],[.576,.094,.094,-.007]],16);
 strand(fabric,[[-.145,.52,-.01,.031],[-.104,.527,.108,.035],[.002,.49,.161,.032],[.116,.544,.074,.027],[.128,.556,-.011,.002]]);
 if(near)strand(f==='marshal'?signal:shade,[[-.142,.518,.062,.003],[-.065,.499,.151,.005],[.019,.472,.17,.004],[.11,.518,.117,.002]]);
}

// Finger wraps are in grip space. A free spell hand opens, a support
// hand cups the fore-end, and the trigger finger follows the barrel.
function costumeGlove(p,{cut,strand,near,bead},side,active){
 const s=side,leather=tide?0x4a2c29:0x1c2032;
 const guard=tide?p.trim:0x667184,open=tide&&!active;
 const glove=tide&&['fan','medusa','manta','falcon'].includes(p.form)?p.skin:leather;
 bead(glove,s*.019,0,-.016,.048,.057,.048);
 if(!near)return;
 const paler=swatchColor(glove,ivory,.085);
 for(let j=0;j<4;j++){
  const y=.039-j*.025,q=j===3?.011:0;
  const finger=!tide&&active&&j===0;
  const path=open?[[.044,y,-.002,.016],[.039+j*.009,y+.006,.043,.014],[.014+j*.024,y+.039,.097-q,.012],[j*.024,y+.049,.121-q,.004]]:
   [[.047,y,-.009,.017],[.044,y,.029,.016],[.028,y,.054-q,.014,1.1,paler],
    [finger?.024:-.007,y,finger?.089:.05-q,.013],[finger?.019:-.029,y,finger?.107:.029,.009,.75]];
  strand(glove,path.map(([x,...k])=>[s*x,...k]),.95,7,[0,1,0]);
  if(glove===leather)bead(j===0?guard:paler,s*.055,y,.018,.009,.011,.016);
 }
 strand(glove,[[-.029*s,.017,-.036,.026],[-.047*s,.04,-.003,.024],[-.043*s,.049,.034,.02],[-.021*s,.031,.056,.014]]);
}

// Flexible back panel. It hangs behind both hips, with the two ends
// flaring away from the centre of the stride.
function train(p,{cut,strand,near}){
 const {coat:c,trim:b}=p;
 cut(c,[[-.736,.357,.101,-.09,ink,.72],[-.709,.362,.11,-.084,b,.82],
  [-.691,.358,.107,-.081,c,.82],[-.59,.339,.107,-.058],[-.30,.27,.101,-.015,c,.75],
  [-.099,.209,.1,-.015],[-.006,.157,.072,0,c,.46]],18);
 for(const s of [-1,1]){
  strand(c,[[s*.123,0,.021,.061],[s*.161,-.136,.063,.083],[s*.241,-.346,.079,.069],
   [s*.304,-.611,.043,.064],[s*.39,-.789,.021,.001,1.54,b]],.85);
  if(near)strand(b,[[s*.127,0,.087,.003],[s*.162,-.143,.131,.012],[s*.247,-.35,.136,.009],
   [s*.306,-.614,.099,.006],[s*.39,-.789,.024,.002]]);
 }
}
function footwear(p,{cut,strand,near}){
 const trim=tide?p.trim:0x76869b,dark=0x131827;
 cut(dark,[[-.078,.078,.15,.055,dark,.61],[-.061,.084,.155,.055],[-.043,.083,.153,.056,0x404351],
  [-.038,.08,.149,.053,dark],[-.002,.079,.137,.051,0x303044],[.021,.074,.103,.032],
  [.049,.071,.078,0,ink],[.128,.079,.071,0,ink]],14,.75);
 if(!near)return;
 for(let j=0;j<3;j++){
  const y=.013+.024*j,z=.166-.036*j;
  strand(j===2?trim:0x515361,[[-.071,y-.027,z-.026,.008],[0,y,z,.009],[.071,y-.027,z-.026,.008]],.72);
 }
 for(const s of [-1,1])strand(trim,[[.082*s,-.037,.097,.003],[.075*s,.002,.048,.012],[.072*s,.069,-.012,.002]]);
}

// Weapons are built about the grip. The shoulder, elbow and wrist carry
// the whole assembly throughout a strike. Only the bowstring deforms.
function relic(p,{strand,cut,bead,near}){
 const {weapon:k,coat:c,trim:b,form:f}=p;
 const gild=swatchColor(b,ivory,.55),core=f==='manta'?0x9b7fff:f==='medusa'?0x5bf0de:f==='stag'?0xb4fb64:0x78c9fa;
 const dark=swatchColor(c,ink,.72);
 if(['lotus','bloom','orb','pole'].includes(k)){
  cut(dark,[[-.73,.002,.002,0,b],[-.623,.033,.033,0,gild],[-.573,.02,.02,0,c],
   [-.298,.017,.017],[-.084,.021,.021,0,b],[.086,.021,.021,0,hide],[.115,.023,.023,0,b],
   [.418,.019,.019,0,c],[.483,.036,.036,0,gild],[.512,.041,.041,0,b],[.576,.031,.031,0,c],[.636,.024,.024]],10);
  for(const s of [-1,1]){
   strand(b,[[0,.246,.021,.001],[s*.023,.405,.019,.009],[s*.013,.505,.041,.009],
    [s*.045,.589,.024,.023],[s*.113,.663,.021,.017],[s*.147,.786,-.013,.003]],.74);
   if(near)strand(gild,[[0,-.634,.027,.001],[s*.038,-.585,.014,.01],[s*.013,-.438,.019,.001]]);
  }
  if(k==='pole'){
   cut(0xcbd4da,[[.526,.032,.032],[.706,.088,.041],[.784,.061,.032],[.978,.001,.001]],6);
   for(const s of [-1,1])strand(b,[[s*.053,.593,0,.003],[s*.024,.678,.041,.016],[0,.913,.012,.001]]);
   return;
  }
  // Lotus, eclipse and sprout have different profiles even in shadow.
  const n=k==='lotus'?6:k==='orb'?3:4;
  for(let j=0;j<n;j++){
   const a=tau*j/n,x=sin(a),z=cos(a),r=j%2?.106:.135;
   const high=k==='orb'?.927:k==='lotus'?.805+.083*(j%2):.84+.128*x;
   strand(j%2?c:b,[[0,.485,0,.012],[x*.059,.588,z*.059,.034,.63],[x*r,.695,z*r,.032,1.04],
    [x*r*1.11,.766,z*r*1.11,.024,1.19],[x*r*(k==='orb'?.3:1.52),high,z*r,.001,1.6,gild]],.5,7,[x,0,z]);
   if(near)strand(gild,[[x*.031,.528,z*.031,.002],[x*.113,.637,z*.113,.008],[x*r*1.23,.734,z*r*1.23,.002]]);
  }
  cut(core,[[.589,.004,.004,0,dark],[.711,.077,.077,0,core,1.24],[.783,.063,.063,0,core,1.92],[.896,.001,.001,0,ivory,1.8]],7);
  return;
 }
 if(k==='bow'||k==='crossbow'){
  const h=k==='bow'?.67:.412;
  for(const s of [-1,1]){
   strand(c,[[0,0,0,.026],[0,s*h*.28,.079,.046],[0,s*h*.52,.106,.035],[0,s*h*.79,-.046,.021],[0,s*h,-.203,.002,1.38,b]],.86,9,[1,0,0]);
   for(const j of [-1,1]){
    strand(b,[[j*.016,s*.043,.026,.007],[j*.041,s*h*.283,.098,.011],[j*.031,s*h*.539,.113,.009],
     [j*.02,s*h*.81,-.043,.008],[0,s*h,-.207,.001]]);
   }
   if(near)for(let i=0;i<3;i++){
    strand(i?c:b,[[0,s*h*(.27+.09*i),.115,.003],[0,s*h*(.37+.07*i),.165-i*.019,.022],
     [0,s*h*(.51+.03*i),.202-.019*i,.002]],1,6,[1,0,0]);
   }
  }
  bead(core,0,0,.067,.027,.043,.026);
  return;
 }
 // Silver bevel, coloured fuller, guard swept away from the knuckles.
 const h=k==='knives'?.468:1.008;
 cut(hide,[[-.134,.002,.002,0,b],[-.101,.046,.046,0,gild],[-.074,.024,.024],[.102,.024,.024],[.137,.063,.048,0,b]],9);
 for(const s of [-1,1])strand(b,[[s*.004,.109,.004,.035],[s*.09,.137,.001,.025],[s*.14,.178,.012,.018],[s*.156,.235,.038,.001,1.35,gild]]);
 cut(0xcfe4f1,[[.146,.041,.021,0,iron],[.207,.083,.031,.008],[.145+h*.772,.045,.019,.05],[.145+h,.001,.001,.108]],6);
 for(const s of [-1,1]){
  strand(c,[[0,.148,.034*s,.026],[0,.221,.046*s,.027],[0,.14+h*.79,.058+.015*s,.001]]);
  bead(core,0,.153,s*.047,.021,.039,.014);
 }
}
function aegis(p,{cut,strand,bead,near}){
 const {trim:b,coat:c}=p;
 const inset=swatchColor(c,ink,.67);
 cut(b,[[-.457,.004,.01],[-.271,.171,.058],[.094,.286,.077],[.306,.237,.072],[.402,.074,.048],[.477,.002,.006]],12,.61);
 cut(inset,[[-.416,.005,.009,.043],[-.251,.157,.052,.046],[.094,.26,.062,.048],[.29,.209,.062,.044],[.401,.006,.011,.039]],12,.68);
 for(const s of [-1,1]){
  for(let i=0;i<3;i++){
   const q=.105*i;
   strand(i===1?c:b,[[0,-.241+q,.109,.006],[s*.14,-.026+q,.105,.031],[s*.19,.012+q,.117,.036],[s*(.254-.021*i),.146+q,.063,.002]]);
  }
  strand(b,[[0,-.405,.05,.001],[s*.06,-.068,.128,.013],[s*.098,.108,.128,.018],[0,.394,.081,.002]]);
  if(near)for(let i=0;i<4;i++)bead(ivory,s*.116,.038+.041*i,.143,.007,.009,.007);
 }
 cut(b,[[-.173,.002,.003,.131],[.042,.087,.046,.131],[.272,.001,.001,.131]],6);
 cut(0x3cacef,[[-.09,.002,.003,.169],[.042,.056,.036,.169],[.211,.001,.001,.169,ivory]],6);
}

'use strict';
// Shared by the WebView and the offline review. Only the active ground
// texture is retained. Wall paint is a small UV tile used in street view.
const paintSheet=typeof Image==='undefined'?null:new Image();
let paintReady=false,stucco=null;
if(paintSheet){
 paintSheet.onload=()=>{
  paintReady=true;
  // Covers an already paused frame, including the cached overview.
  if(D&&gfx){mapKey='';landKey=null;stampKey=null;draw(current)}
 };
 paintSheet.src=pigmentURL;
}
function swatch(index,size,mirror){
 const tile=document.createElement('canvas'),s=paintSheet.naturalWidth/2;
 tile.width=tile.height=size*(mirror?2:1);
 const g=tile.getContext('2d');
 for(let j=0;j<tile.height;j+=size)for(let i=0;i<tile.width;i+=size){
  g.setTransform(i?-1:1,0,0,j?-1:1,i*2,j*2);
  g.drawImage(paintSheet,index%2*s+5,(index>>1)*s+5,s-10,s-10,0,0,size,size);
 }
 return tile;
}
function paving(g,index,units,fallback){
 if(!paintReady)return fallback;
 const tile=swatch(index,256,true),pattern=g.createPattern(tile,'repeat');
 pattern.setTransform(new DOMMatrix().scale(units/256));
 return pattern;
}
function plaster(){
 if(!paintReady)return clay;
 if(!stucco){
  // Mirror at the edges of each multi-cell facade. Texture coordinates
  // continue along world axes instead of restarting on each grid cell.
  const map=new T.CanvasTexture(swatch(2,512,false));
  map.wrapS=map.wrapT=T.MirroredRepeatWrapping;map.colorSpace=T.SRGBColorSpace;
  stucco=new T.MeshLambertMaterial({map});
  stucco.onBeforeCompile=shader=>{
   shader.vertexShader=shader.vertexShader.replace('#include <uv_vertex>',`
    #include <uv_vertex>
    vec3 p=(instanceMatrix*vec4(position,1.)).xyz;
    vMapUv=vec2(dot(p.xz,vec2(1.)),p.y)*vec2(.18,.235);
   `);
  };
 }
 return stucco;
}
// One procedural ground texture per active grid. The path centres, pits,
// river cuts, sites, barrier cells and wall footprints come from Kotlin.
// Pavement, facing wall, coping, roof, service detail. The renderer only
// decorates existing collision cells, leaving every firing lane unobstructed.
const cities={
 'Keelwater':['#968c79',0xc78460,0x4f3944,0x376879,0xf2be6d,'port'],
 'Cinnabar':['#b89871',0x8c5b44,0x713f36,0xa7593b,0xe3bc7e,'bazaar'],
 'Lantern Row':['#77796b',0x755548,0x273d3e,0x416159,0xd17a4a,'garden'],
 'Helix':['#858981',0x5b6372,0x384452,0x687788,0x82bec4,'works'],
 'Tide Engine':['#627778',0x746558,0x314956,0x567180,0xdb834d,'port'],
 'Whitecap':['#8a9592',0x485562,0x566270,0x91a5ae,0xe6d7a8,'ridge'],
 'Aurora Relay':['#81979b',0x655446,0x485768,0x8899a5,0x8fcaba,'ridge'],
 'Downshaft':['#827569',0x604b47,0x382f34,0x715847,0xe3aa59,'works'],
 'Night Arcade':['#696c78',0x56516c,0x343247,0x514c65,0xc48380,'garden'],
 'Kiln':['#8b7662',0x756452,0x43393b,0x735544,0xd99252,'works'],
 'Rivet Works':['#7e7b73',0x5d6769,0x364047,0x66696b,0xc28f4b,'works'],
 'Hill Market':['#a18d75',0x795640,0x614838,0x926946,0xbaba72,'bazaar'],
 'Salt Crown':['#aa9d87',0x857361,0x525956,0x787869,0xc8b667,'bazaar'],
 'Prism Array':['#7a838c',0x484e63,0x313643,0x5f6a78,0x9ca2c7,'works'],
 'Glasshouse':['#809079',0x795e41,0x425044,0x53715d,0xc5ad7a,'garden'],
 'Fault Chamber':['#89796e',0x66574f,0x423b3a,0x644b44,0xc5754c,'ridge']
};
function roofDetail(n,x,z,r,city,map){
 const [,skin,edge,roof,accent,style]=city;
 const along=map[n+1]==='#'&&rimMask[n+1]||map[n-1]==='#'&&rimMask[n-1];
 const a=along?0:PI/2;
 joint(x,1,z,0,a);
 if(style==='garden'||style==='bazaar'){
  for(const s of [-1,1]){
   piece('slab',roof,0,.156,s*.263,1.019,.112,.671,s*.35);
   piece('slab',edge,0,.076,s*.571,1.036,.084,.076);
  }
  piece('cap',edge,0,.306,0,.166,1.022,.166,0,0,PI/2);
  if(style==='garden'&&r<.154){
   piece('rod',skin,0,.045,.622,.069,.335,.071);
   ball(accent,0,-.169,.632,.27,.332,.289);
   piece('rod',gold,0,-.168,.637,.28,.048,.28);
  }else if(style==='bazaar'&&r<.171&&quality){
   ball(0x587050,.159,.233,-.111,.572,.692,.655);
   ball(0x77844d,-.126,.131,.176,.491,.621,.515);
  }
 }else if(style==='port'){
  // Overhead cutaway of the same waterfront blocks as the player lens.
  const district=Math.floor(x/5)+29*Math.floor(z/5);
  if(rnd(district+4)>.31){
   const tiles=rnd(district+69)>.35?0xb95c45:0x466874;
   for(const s of [-1,1]){
    piece('slab',tiles,0,.129,.265*s,1.015,.124,.66,s*.281);
    piece('slab',edge,0,.012,.556*s,1.029,.064,.076);
   }
   piece('rod',edge,0,.247,0,.103,1.024,.103,0,0,PI/2);
   if(r>.89)piece('shale',0x578051,.165,.199,.367,.899,.565,.662,0,0,.293);
  }else if(r<.32){
   for(let i=-1;i<=1;i++)piece('slab',accent,.221*i,.059,0,.13,.049,.632,0,-.42);
  }else if(r>.87){
   piece('cap',edge,0,.109,0,.486,.301,.49);
   piece('rod',skin,0,.263,0,.417,.077,.417);
   piece('rod',edge,0,.3,0,.188,.138,.188);
  }
 }else if(style==='works'){
  for(let i=-1;i<=1;i+=2)piece('rod',i<0?accent:edge,0,.104,.177*i,.156,1.036,.155,0,0,PI/2);
  piece('slab',skin,.404,.153,0,.102,.18,.607);
 }else{
  piece('rock',roof,0,.112,0,1.41,.652,1.243,0,r*PI);
  if(r>.78)piece('rock',0xb1b7ad,.043,.282,0,.893,.421,.843);
 }
 end();
}
let floor,landKey,rimMask,city;
function shoreline(map){
 const keep=new Uint8Array(map.length);
 for(let n=0;n<map.length;n++)if(map[n]!=='#'){
  for(let dy=-1;dy<=1;dy++)for(let dx=-1;dx<=1;dx++)keep[n+dy*W+dx]=1;
 }
 return keep;
}
// Carved fans of river grass. The lower third is in contact shade and the
// upper folds catch warm light. One instance per tile, including on Low.
function sedge(blades){
 const xyz=[],colors=[];
 const tri=(a,b,c)=>{for(const p of [a,b,c]){xyz.push(...p.slice(0,3));colors.push(...p.slice(3))}};
 for(let j=0;j<blades;j++){
  const angle=j*2.4,u=cos(angle),v=sin(angle),r=sqrt((j+.4)/blades);
  const h=(1.19-.49*r)*(.79+.4*rnd(j+135));
  const w=(.19+.072*rnd(j*31))*(blades<12?1.16:1);
  const bend=.51*r+.09,dx=.13+.13*rnd(j+99);
  const tint=.58+.42*rnd(j*17+19);
  function point(reach,y,side,l){
   return [reach*u+v*w*side+dx*y,h*y,reach*v-u*w*side,
    (.12+.83*y*y)*l*tint,(.28+.68*y)*l*tint,(.075+.115*y)*l*tint];
  }
  const root=point(.21*r,-.04,0,.64),l=point(bend*.55,.41,-1,.87),
    fold=point(bend*.72,.54,0,1.06),right=point(bend*.55,.41,1,.58),
    tip=point(bend,1,0,1.14);
  tri(root,l,fold);tri(root,fold,right);tri(fold,l,tip);tri(fold,tip,right);
 }
 const g=new T.BufferGeometry();
 g.setAttribute('position',new T.Float32BufferAttribute(xyz,3));
 g.setAttribute('color',new T.Float32BufferAttribute(colors,3));
 g.computeVertexNormals();return g;
}
geos.sedge=sedge(19);distant.sedge=sedge(10);
const sedgeLeaf=new T.MeshLambertMaterial({side:T.DoubleSide,vertexColors:true});
function coverTile(map,f,n){
 return map[n]==='*'||(f.river==='GROVE'&&map[n]==='~'&&n%W>=7&&n%W<=W-8&&abs(n%W-Math.floor(W/2))>2);
}
// Only these wind and water accents bypass the stationary landscape cache.
// Build the visible tile list on a chunk change, never by scanning per frame.
const banks=[],brooks=[];
function riverMotion(f,t){
 const map=D.maps[f.map];
 for(const n of banks){
  const x=n%W+.5,z=Math.floor(n/W)+.5;
  const wave=sin(t*.83-x*.62-z*.39)+.44*sin(t*1.27+x*.36+z*.51);
  joint(x,0,z,.041*wave,0,-.093*wave);
  reedBed(n,0,0,map);
  end();
 }
 const forge=f.river==='FORGE';
 for(const n of brooks){
  const u=(t*.142+rnd(n+7))%1,crest=sin(PI*u)**2;
  if(crest<.04)continue;
  const x=n%W+.22+.56*u,z=Math.floor(n/W)+.19+.62*u;
  const span=(.32+.39*rnd(n))*crest;
  piece('egg',forge?0xffac5c:f.night?0x5c9bb6:0x8dcdd1,x,.027,z,span,.019,.052,0,.79+.22*sin(t+n),0,soft);
  if(quality&&crest>.28)piece('egg',forge?0xfdda80:0xb6eee3,x-.093,.026,z-.115,span*.66,.017,.036,0,.71,0,soft);
 }
}
function reedBed(n,x,z,map){
 const river=map[n]==='~',rot=rnd(n+51)*tau;
 const core=map[n-1]==='*'&&map[n+1]==='*'&&map[n-W]==='*'&&map[n+W]==='*';
 // Side and mid entrances keep a solid mass at six pixels per tile. At
 // higher magnification the same footprint resolves into folded blades.
 const s=river?.88:core?1.33:1.19;
 const h=river?.67:(core?1.27:.97)+rnd(n+88)*.26;
 piece('sedge',river?0x8ceba6:0xe9ff8c,x,0,z,s,h,s,0,rot,0,sedgeLeaf);
 if(core){
  // Twin seed heads distinguish a walkable bush from a row of firs.
  for(const side of [-1,1]){
   const dx=.19*side,dz=.24*side;
   piece('rod',0x8c9c42,x+dx,.77,z+dz,.047,1.53,.047,0,0,-.09*side);
   piece('saber',0xd28e42,x+dx*1.36,1.61,z+dz,.178,.501,.162,0,rot,-.16*side);
   piece('saber',0xffedb0,x+dx*1.49,1.74,z+dz,.132,.282,.142,0,rot,-.23*side);
  }
 }
}

function ground(map,f){
 const a=document.createElement('canvas'),size=min([20,34,44,54][quality],
  Math.floor(min(4096,gfx.capabilities.maxTextureSize)/max(W,H)));
 a.width=W*size;a.height=H*size;
 const g=a.getContext('2d');g.scale(size,size);
 g.fillStyle=tide?'#36593d':'#777b76';g.fillRect(0,0,W,H);
 function oval(x,z,w,h,c,rot=0){g.fillStyle=c;g.beginPath();g.ellipse(x,z,w,h,rot,0,tau);g.fill()}
 function line(path,color,width,offset=0){
  g.strokeStyle=color;g.lineWidth=width;g.lineJoin='round';g.lineCap='round';g.beginPath();
  for(const [x,z] of path)g.lineTo(x,z+offset);
  g.stroke();
 }
 rimMask=shoreline(map);city=cities[D.venue]||cities.Keelwater;
 world.background.setHex(tide?0x172b30:city[5]==='bazaar'?0x322a29:city[5]==='garden'?0x172728:0x172532);
 if(tide){
  // Grass broken by pools of sunlight. Paint only when the map changes.
  function wash(x,z,r,c){
   const v=g.createRadialGradient(x,z,0,x,z,r);
   v.addColorStop(0,c);v.addColorStop(1,c.slice(0,7)+'00');g.fillStyle=v;g.fillRect(x-r,z-r,r*2,r*2);
  }
  g.fillStyle=paving(g,0,5.77,'#446832');g.fillRect(0,0,W,H);
  g.fillStyle='#1244405a';g.fillRect(0,0,W,H);
  for(let i=0;i<W*H/8;i++){
   const x=rnd(i+201)*W,z=rnd(i+214)*H;
   wash(x,z,1+rnd(i+52)*4.53,i%3?'#b6a6403b':'#09283ec2');
  }
  const blocks=paving(g,1,4.46,'#958363');
  for(const path of D.sites){
   const pts=path.map(cell);
   line(pts,'#9ba93840',4.27);line(pts,'#b2aa5666',3.59);line(pts,'#887c50b3',3.11);
   line(pts,blocks,2.92);line(pts,'#edc97d38',2.76);line(pts,'#ffda8729',1.98);
   for(let i=0;i<pts.length;i++){
    const [x,z]=pts[i],[ax,az]=pts[max(0,i-1)],[bx,bz]=pts[min(pts.length-1,i+1)];
    g.save();g.translate(x,z);g.rotate(Math.atan2(bz-az,bx-ax));
    for(const sign of [-1,1]){
     const s=i+sign*45;
     wash(0,sign*(1.39+rnd(s+15)*.27),.72+rnd(s)*.42,'#486929f3');
     for(let j=0;j<11;j++)oval(j*.09-.52,sign*(1.199+.421*rnd(s+j)),.078,.023,j%3?'#bfd75e61':'#1a3c3587',sign*(.282+j*.184));
    }
    g.restore();
   }
  }
  // Harbour courts and nested masonry, centred on the actual hearts.
  for(const p of f.p)if(p[1]===2){
   const [x,z]=cell(p[3]);
   oval(x,z,4.41,4.41,'#414b46');oval(x,z,4.12,4.12,blocks);
   for(const j of [1.56,2.36,3.65,3.92]){
    g.strokeStyle=j>3.9?'#cdac71':'#635f4d';g.lineWidth=.087;
    g.beginPath();g.arc(x,z,j,0,tau);g.stroke();
   }
   for(let j=0;j<24;j++){
    const a=tau*j/24;
    line([[x+2.39*cos(a),z+2.39*sin(a)],[x+3.63*cos(a),z+3.63*sin(a)]],'#645b4c',.052);
    if(j%3===0)oval(x+3.06*cos(a+.13),z+3.06*sin(a+.13),.36,.17,'#bbb18b',a+.13);
   }
  }
  const forge=f.river==='FORGE';
  for(const [width,c] of [[1.322,'#163b35ad'],[1.117,forge?'#83553f':'#62b497bb'],[.994,forge?'#653f32':'#247976'],[.79,forge?'#5c3e39':'#12636d']]){
   for(let i=0;i<map.length;i++)if(map[i]==='~'){
    const [x,z]=cell(i);
    oval(x,z,width,width*.962,c,-.451);
   }
  }
  for(let i=0;i<map.length;i++)if(map[i]==='~'){
   const [x,z]=cell(i);
   wash(x,z,1.659,rnd(i)<.61?'#09294699':forge?'#ffa03c5e':'#30c2bb61');
   // Sand bars and long strands of light, strongest in the shallows.
   if(!forge&&rnd(i+88)>.56){
    g.save();g.translate(x,z);g.rotate(-.46+sin(i)*.245);
    for(let j=0;j<4;j++){
     const w=.37+rnd(i+6*j)*.552;
     g.beginPath();g.moveTo(-w,.088*j);
     g.bezierCurveTo(-.22,.054*j,.21,.078*j+.18,w,.076*j);
     g.quadraticCurveTo(.1,.093*j+.033,-w,.088*j);
     g.fillStyle=j%2?'#91eddb26':'#369fbe32';g.fill();
    }
    g.restore();
   }
   for(let n=0;n<4;n++){
    const u=x+rnd(i*7+n)-.5,v=z+rnd(i*7+n+33)-.5;
    line([[u,v],[u+.109,v-.072],[u+.153,v-.076],[u+.204,v-.12]],forge?'#ffc96955':'#8ae1cf4f',n%3?.014:.023);
   }
   for(const [offset,angle] of [[W,0],[1,PI/2],[-W,PI],[-1,-PI/2]])if(map[i+offset]!=='~'){
    g.save();g.translate(x,z);g.rotate(-angle);
    line([[-.459,.783],[-.136,.92],[.135,.934],[.418,.81]],'#98fcdc62',.022);
    for(let j=0;j<6;j++){
     const n=i*7+j,h=rnd(n)*.38;
     const dx=.17*j-.42;
     oval(dx,1.17+h,.147,.063,'#132c3485',n);
     oval(dx,1.13+h,.134,.073,j%2?'#3b6248':'#708540',n);
     oval(dx-.037,1.09+h,.081,.031,j%2?'#73a051':'#a1b858',n);
    }
    g.restore();
   }
  }
  // Overlap all the shadows before painting the leaves so adjacent
  // cells read as one patch, without erasing the open river channel.
  for(const [radius,tone] of [[.91,'#082e359a'],[.72,'#0d382ea6'],[.63,'#386a38'],[.52,'#678929']]){
   for(let n=0;n<map.length;n++)if(coverTile(map,f,n)){
    const [x,z]=cell(n);
    const y=z+.29*radius-.11;
    g.fillStyle=tone;g.beginPath();
    for(let j=0;j<21;j++){
     const a=tau*j/21,r=radius*(.72+.43*rnd(n*37+j));
     g.lineTo(x+r*cos(a),y+r*sin(a));
    }
    g.closePath();g.fill();
   }
  }
  for(let n=0;n<map.length;n++)if(map[n]==='*'){
   const [x,z]=cell(n);
   for(let j=0;j<17;j++){
    const a=j*2.4+n,r=.42+.31*rnd(n*41+j);
    oval(x+r*cos(a),z+r*sin(a),.19,.06,j%3===0?'#94aa37':j%2?'#547f25':'#244e31',a+.42);
   }
  }
  // Floating leaf clusters and tiny flowers at the water's edge.
  if(!forge)for(let n=0;n<map.length;n++)if(map[n]==='~'&&map[n+W]==='*'){
   const [x,z]=cell(n);
   for(let j=0;j<4;j++){
    const u=x+.43*cos(j*2.3),v=z+.34*sin(j*2.3),size=.1+.17*rnd(n+j);
    oval(u,v+.05,size,size*.82,'#132f36aa',j);
    oval(u,v,size,size*.82,j%2?'#61993c':'#419065',j);
    oval(u-.05,v-.07,size*.74,size*.29,'#a1c461',j);
   }
   for(let j=0;j<5;j++)oval(x+.115*cos(j*1.26),z+.115*sin(j*1.26),.139,.065,'#ffd7aa',j*1.26);
   oval(x,z,.1,.1,'#ec8e5e');
  }
  for(const p of f.p)if(p[1]===3){
   const [x,z]=cell(p[3]),large=p[10],r=large?1.89:1.13;
   const tint=large?(p[11]?'#e99750':'#72cde3'):'#baa06b';
   oval(x,z,r+.19,r+.19,'#2e3a34');
   oval(x,z,r,r,large?'#857560':'#766c52');
   oval(x,z,r-.18,r-.18,large?'#393945':'#46483e');
   for(let j=0;j<8;j++)oval(x+r*.90*sin(j*PI/4),z+r*.90*cos(j*PI/4),large?.32:.144,.082,tint,-j*PI/4);
  }
  for(const p of f.p)if(p[1]===4){
   const [x,z]=cell(p[3]);oval(x,z,2.04,2.04,'#303a3d');oval(x,z,1.9,1.9,'#968365');
   oval(x,z,1.82,1.82,'#384657');oval(x,z,1.48,1.48,'#465d69');
   for(let i=0;i<12;i++)oval(x+sin(i*PI/6)*1.65,z+cos(i*PI/6)*1.65,.126,.055,'#c3ad78',-i*PI/6);
  }
 }else{
  g.fillStyle=paving(g,3,3.22,city[0]);g.fillRect(0,0,W,H);
  for(let z=0;z<H;z+=2)for(let x=0;x<W;x+=2){
   const seed=x+z*W;
   g.fillStyle=city[0]+'46';g.fillRect(x,z,2,2);g.fillStyle=['#1818180a','#ece0b90a','#121a2106','#fff8db0a','#e2d7ca12'][Math.floor(rnd(seed)*5)];
   g.fillRect(x,z,2,2);
   for(let k=0;k<2;k++)oval(x+rnd(seed)*1.8,z+rnd(seed+k)*2,.32,.12,'#434b501c',k*2);
  }
  // Drain strips and hazard paint follow walls, including the added wings.
  for(let n=0;n<map.length;n++)if(map[n]==='.'){
   const [x,z]=cell(n);
   if(map[n-W]==='#'||map[n+W]==='#'){
    const y=z+(map[n-W]==='#'?-.36:.36);
    line([[x-.5,y],[x+.5,y]],'#4c5553',.14);
    if(n%7!==0)line([[x-.48,y],[x+.46,y]],'#bda579',.065);
   }
   if(map[n-1]==='#'||map[n+1]==='#'){
    const a=x+(map[n-1]==='#'?-.36:.36);
    line([[a,z-.5],[a,z+.5]],'#4c5152',.17);
    for(let i=-2;i<=2;i++)line([[a-.052,z+i*.186],[a+.052,z+i*.186]],'#979888',.06);
   }
  }
  for(const [i,id] of D.sites.entries()){
   const [x,z]=cell(id);g.save();g.translate(x,z);g.fillStyle='#b597634f';g.fillRect(-2,-2,4,4);
   g.strokeStyle='#eaca7a';g.lineWidth=.082;g.setLineDash([.45,.17]);g.strokeRect(-2,-2,4,4);
   g.restore();
  }
 }
 for(let j=0;j<W*H;j++)oval(rnd(j)*W,rnd(j+23)*H,.028+rnd(j+77)*.092,.032,j%3?'#15181823':'#ffffca29',j);
 for(let n=0;n<map.length;n++)if(map[n]==='#'){
  const [x,z]=cell(n);g.fillStyle='#0c192739';g.fillRect(x-.544,z-.48,1.27,1.25);
  g.fillStyle='#0e1c2929';g.fillRect(x-.653,z-.55,1.43,1.39);
 }
 // Bake dappled colour and contact shade into the single existing atlas.
 // A repeated tile bounds the scratch allocation even on Ultra.
 const grain=document.createElement('canvas');grain.width=grain.height=128;
 const brush=grain.getContext('2d'),dust=brush.createImageData(128,128);
 for(let n=0;n<dust.data.length;n+=4){
  const value=rnd(n+5)*255;
  dust.data[n]=value;dust.data[n+1]=value;dust.data[n+2]=value;dust.data[n+3]=255;
 }
 brush.putImageData(dust,0,0);
 g.save();g.resetTransform();g.globalCompositeOperation='overlay';
 g.fillStyle=g.createPattern(grain,'repeat');
 for(const [s,alpha] of [[1,.051],[4,.047],[14,.052]]){
  g.setTransform(s,0,0,s,0,0);g.globalAlpha=alpha;g.fillRect(0,0,a.width/s,a.height/s);
 }
 g.restore();
 for(let n=0;n<map.length;n++)if(map[n]==='#'&&rimMask[n]){
  const [x,z]=cell(n);
  const grad=g.createRadialGradient(x,z,.51,x,z,tide?2.1:1.314);
  grad.addColorStop(0,tide?'#0a152aba':'#201b3555');grad.addColorStop(1,'#0d132400');
  g.fillStyle=grad;g.fillRect(x-2.12,z-2.12,4.24,4.24);
  if(!tide){
   // Sunlit paving. Shadows fall across the street from solid walls only.
   g.beginPath();g.moveTo(x-.5,z+.5);g.lineTo(x+.5,z+.5);g.lineTo(x+2.05,z-.503);
   g.lineTo(x+2.05,z-1.521);g.lineTo(x+1.053,z-1.521);g.lineTo(x-.5,z-.5);g.closePath();
   g.fillStyle='#19294a41';g.fill();
  }
 }
 // Only the visible wall shell remains. Courtyards and the cliffs have
 // negative space, so a side route cannot be mistaken for a building roof.
 g.globalCompositeOperation='destination-in';g.beginPath();
 for(let i=0;i<map.length;i++)if(rimMask[i])g.rect(i%W,Math.floor(i/W),1.004,1.004);
 g.fillStyle='#fff';g.fill();
 const texture=new T.CanvasTexture(a);texture.colorSpace=T.SRGBColorSpace;texture.anisotropy=quality>0?min(4,gfx.capabilities.getMaxAnisotropy()):1;
 if(floor){world.remove(floor);floor.geometry.dispose();floor.material.map.dispose();floor.material.dispose()}
 floor=new T.Mesh(new T.PlaneGeometry(W,H),new T.MeshBasicMaterial({map:texture,alphaTest:.45}));
 floor.rotation.x=-PI/2;floor.position.set(W/2,0,H/2);world.add(floor);
}
function landscape(f){
 const id=[f.map,quality,f.river].join('-');
 const map=D.maps[f.map];
 if(mapKey!==id){ground(map,f);landKey=null;mapKey=id}
 // Refresh the edge band on chunk crossings, not on every camera move.
 const street=groundView();
 const chunk=[street,Math.floor(cx/4),Math.floor(cz/4),sw,sh,px,az].join('/');
 if(landKey===chunk)return;
 landKey=chunk;land.begin();banks.length=brooks.length=0;
 for(let n=0;n<map.length;n++){
  const [x,z]=cell(n),r=rnd(n+4),tile=map[n];
  if(!rimMask[n]||(street?(x-cx)**2+(z-cz)**2>36*36:!visible(x,z,10)))continue;
  if(street&&tile==='#'){facade(n,x,z,map,city);continue}
  if(tile==='#'){
   if(tide){
    if(quality&&px>23)for(let j=0;j<7;j++){
     const a=tau*j/7;
     piece('shale',j%2?0x57687b:0x567349,x+.547*sin(a),.263+.36*rnd(n+j),z+.581*cos(a),.61,.79,.531,.27,a,.349);
     piece('pine',j%3?0x325643:0x728545,x+.56*sin(a),.643+.36*rnd(n+j),z+.58*cos(a),.655,.819,.624,-.107,a,.136);
    }
    piece('rock',0x28373c,x,-.53,z,1.78,1.9+r,1.66,.14,r,.1);
    piece('shale',0x39404a,x,.36,z,1.55,1.51+r*.48,1.59,.03,r,.1);
    piece('shale',0x667368,x-.12,.693,z,1.34,.896,1.15,r*.11,r,.14);
    // Alternate dense fir stands and taller deciduous clusters.
    if(r>.804){
     piece('cap',0x4a3b31,x,1.312,z,.484,1.437,.429);
     for(let i=0;i<5;i++){
      const a=2.4*i+r*11,w=1.061-.082*i;
      const dx=x+sin(a)*.439,dz=z+cos(a)*.432,y=1.25+i*.195;
      piece('shale',0x154740,dx,y,dz,w*1.346,1.14,w*1.331,-.26,a,.24);
      piece('rock',i%2?0x498548:0x74953c,dx-.122,y+.284,dz,w*1.274,.885,w*1.244,a,.188,.181);
      if(px>21&&quality)for(let j=0;j<3;j++)piece('kite',j?0x3c7034:0x99b348,
       dx+.307*sin(j*2),y+.366,dz+.342*cos(j*2),.34,.754,.257,-.288,j*2,.57);
     }
    }else if(r>.44){
     piece('cap',0x644533,x,.891,z,.27,.896,.31);
     for(let k=0;k<3;k++)piece('pine', [0x143434,0x25514a,0x36715b][k],x,.957+k*.396,z,1.72-k*.252,1.486,1.67-k*.288,.09,r*3,.061);
     if(quality>0&&px>26)for(let k=0;k<4;k++)piece('rock',k<2?0x354f36:0x506349,x+.441*sin(k*1.63),1.151+.29*k,z+.374*cos(k*1.63),.651,.794,.714,.31,r,.13);
     piece('pine',0x588451,x,2.231,z,.745,.714,.694);
     if(r>.68)for(let i=-1;i<=1;i++){
      ball(0x385339,x+.31*i,1.48,z-.18,.937,.92,.996);
      ball(0x789249,x+.31*i,1.79,z-.14,.741,.57,.667);
     }
    }else if(quality>0)piece('rock',0x52654b,x+.151,.93,z+.09,.98,.684,.83,r);
   }else{
    // Low spectator cutaway and roof lip. Never generate a fake doorway.
    const [,skin,coping,roof]=city;
    piece('slab',0x25323c,x,-.13,z,1.02,1.38,1.02);
    piece('slab',0x30363e,x,.42,z,1,.84,1);
    piece('slab',skin,x,.506,z,1.01,.619,1.01);
    piece('slab',coping,x,.867,z,1.051,.16,1.051);
    piece('slab',roof,x,.97,z,.972,.054,.97);
    if(quality>0)roofDetail(n,x,z,r,city,map);
    if(map[n+W]!== '#'&&r<.4){
     block(0x253942,x,.586,z+.51,.71,.25,.056);
     piece('slab',0x9b8b72,x,.411,z+.52,.83,.053,.096);
    }
   }
  }else if(tide&&coverTile(map,f,n)){
   banks.push(n);
  }else if(tide&&tile==='~'&&r<.38){
   brooks.push(n);
  }else if(tide&&tile==='.'&&r<.129&&quality){
   for(let k=0;k<3;k++)piece('rock',k?0x818773:0x566449,x+.128*k,.02,z+sin(k)*.17,.093+r,.129,.206,r);
  }else if(!tide&&tile==='+'){
   // '+' is a solid sight blocker in Battlefield.Grid. Keep the overhead
   // cutaway, but build a full freight stack in the two player lenses.
   // The separate breakable directional shields still have their low lip.
   const close=street&&quality>0&&Math.hypot(x-cx,z-cz)<15;
   const steel=0x35414f,shell=0x948364;
   if(street){
    const panel=city[5]==='garden'?0x517167:city[5]==='works'?0x896147:0x586877;
    piece('slab',steel,x,1.255,z,1,2.51,1);
    for(let j=0;j<3;j++){
     const y=.794+.686*j;
     piece('slab',panel,x,y,z,1.014,.596,1.014);
     if(close)for(const angle of [0,PI/2]){
      joint(x,y,z,0,angle);
      for(const side of [-1,1]){
       piece('slab',steel,.36*side,0,0,.084,.663,1.033);
       piece('slab',shell,.36*side,-.19,0,.085,.066,1.041);
       piece('slab',0x293744,0,.075,.513*side,.386,.098,.018);
       if(j===1)piece('slab',0xdfb164,0,-.084,.513*side,.185,.071,.018);
      }
      end();
     }
    }
    piece('slab',shell,x,2.55,z,1,.08,1);
   }
   piece('slab',steel,x,.166,z,.921,.332,.931);
   piece('slab',shell,x,.379,z,.866,.09,.851);
   if(close){
    for(const side of [-1,1]){
     piece('slab',steel,x+.281*side,.44,z,.068,.044,.884);
     for(const face of [0,PI/2]){
      joint(x,0,z,0,face);
      piece('slab',0x59606a,0,.17,.466*side,.783,.218,.027);
      piece('slab',0x1f2c3a,0,.193,.49*side,.316,.109,.025);
      piece('slab',0xcdb489,0,.209,.509*side,.241,.032,.044);
      for(const lug of [-1,1])
       piece('slab',0x252e38,lug*.312,.249,.492*side,.057,.311,.053);
      end();
     }
    }
    piece('slab',0x493f37,x,.429,z,.251,.015,.261,0,.785);
    piece('slab',0xb7a57d,x,.44,z,.14,.013,.14,0,.785);
   }else piece('slab',0x746041,x,.44,z,.113,.044,.88);
  }
 }
 land.flush();
}
// Four swept stone fins close around the beacon. Their bright centre and
// enamel faces stay above the lane even at the minimum overhead scale.
function garrison(k,color,t){
 const sentry=k===1||k===6,home=k===2;
 const stone=color===team[0]?0x677988:0x896d68,base=0x353f4d,trim=0xc59f5e;
 const pulse=.038*sin(t*.339);
 shade(1.77);
 piece('plate',base,0,.134,0,1.659,.323,1.659);
 piece('plate',stone,0,.23,0,1.568,.223,1.568);
 piece('flute',base,0,.303,0,1.257,.166,1.257);
 piece('flute',trim,0,.37,0,1.255,.056,1.254,0,0,0,steel);
 if(sentry){
  // The watch is a carved winged oracle. The crystal is suspended between
  // the vanes, with a distinct metal silhouette around the team colour.
  const pale=color===team[0]?0xb2ccd2:0xe3baa4;
  piece('flute',stone,0,.75,0,.886,.92,.886);
  piece('bell',base,0,1.116,0,.92,.321,.92);
  piece('flute',trim,0,1.188,0,1.064,.099,1.064,0,0,0,steel);
  for(let i=0;i<4;i++){
   joint(0,0,0,0,i*PI/2+.056);
   piece('plate',base,0,.649,.446,.56,.804,.495,-.28);
   piece('kite',pale,0,.756,.552,.476,.844,.23,-.246);
   enamel(trim,0,.812,.654,.341,.606,.121);
   enamel(base,0,.855,.687,.281,.479,.127);
   piece('gem',color,0,.925,.766,.154,.298,.081,0,0,0,sun);
   end();
  }
  for(const s of [-1,1]){
   for(let j=0;j<3;j++){
    joint(s*(.32+.079*j),1.39-.052*j,.076-.165*j,-.23,0,-s*(.31+j*.348));
    const h=.967-j*.12;
    piece('quill',j===1?trim:pale,0,h*.296,0,.331,h,.289,0,0,0,steel);
    piece('saber',base,0,h*.27,.089,.153,h*.887,.091,-.37);
    piece('saber',color,0,h*.29,.148,.063,h*.619,.067,-.37,0,0,sun);
    end();
   }
   piece('saber',pale,.249*s,1.334,.412,.328,.683,.178,-.06,.19*s,-.92*s);
   piece('brow',color,s*.136,1.339,.49,.209,.067,.075,0,.24*s,s*.36,sun);
  }
  enamel(trim,0,1.294,.502,.188,.5,.19);
  crystal(color,1.828+pulse,.582,t);
  piece('halo',trim,0,1.779,0,1.103,1.103,1.103,1.32,.19*sin(t*.16),0,steel);
  piece('halo',color,0,1.779,0,.938,.938,.938,1.32,.19*sin(t*.16),0,sun);
 }else{
  piece('plate',base,0,.411,0,1.137,.241,1.133);
  for(let i=0;i<(home?6:4);i++){
   joint(0,0,0,0,i*tau/(home?6:4));
   piece('kite',stone,0,.644,.531,.356,.823,.343,.368);
   piece('saber',trim,0,.889,.541,.204,home?.981:.601,.196,.362,0,0,steel);
   if(home)piece('gem',color,0,.954,.661,.16,.313,.245,.28,0,0,jewel);
   end();
  }
  crystal(color,1.11+pulse,home?1.146:.832,t);
  ring(color,0,0,1.323,.513);
 }
}
function crystal(color,height,size,t){
 joint(0,height,0,0,.138*t,0,size);
 piece('gem',color,0,0,0,1,1.879,1,0,0,0,jewel);
 for(let j=0;j<4;j++){
  joint(0,0,0,0,j*PI*.5);
  piece('saber',color,0,.079,.441,.283,1.21,.241,-.367,0,0,sun);
  piece('saber',0xffefcf,0,.169,.441,.051,.754,.084,-.428,0,0,sun);
  end();
 }
 end();
}
function wildlife(seed,name,t,major){
 const size=major?1.5:.781,hue=[0x643875,0x934028,0x255958,0x41567b][seed%4];
 const light=[0xe8a8fd,0xff853c,0x66e4bd,0x85d5ff][seed%4],breath=sin(seed+t*.37);
 joint(0,0,0,.021*breath,sin(seed)*.531,0,size);shade(1.938);
 piece('cuirass',hue,0,.717,-.026,1.053,1.64,1.026,PI/2);
 for(const s of [-1,1]){
  for(const d of [-1,1]){
   const paw=[.51*s,.12,.479*d];
   bone(hue,paw,[.418*s,.759,.333*d],.396,'greave');
   piece('shoe',ink,...paw,.381,.26,.523);
   if(major)for(let n=-1;n<=1;n++)piece('saber',ivory,.51*s+.088*n,.115,.479*d+.238,.092,.264,.083,1.86);
  }
  if(major){
   joint(.434*s,.99,0,.24,-.19*s,-s*(.955+.07*breath));
   for(let i=0;i<4;i++)piece('saber',i===0?light:hue,0,.497,-.146*i,.419,1.673-.141*i,.377,-.329*i);
   end();
  }
  piece('plate',iron,s*.421,.791,.283,.451,.562,.602);
 }
 for(let j=0;j<4;j++)piece('quill',j%2?hue:light,0,1.156-j*.061,.184-.313*j,.262,.671-j*.079,.314,-.411);
 joint(0,.918+.05*breath,.651,.218,0,.03*breath);
 piece('plate',hue,0,0,0,.874,.669,.773);
 piece('kite',ink,0,-.186,.321,.479,.47,.598,1.184);
 for(const s of [-1,1]){
  bone(ivory,[s*.158,-.169,.488],[s*.206,-.391,.606],.087,'spike');
  piece('quill',gold,s*.349,.261,-.094,.17,.741,.227,-.359,.14,-s*.523);
  piece('brow',light,s*.19,.043,.353,.179,.054,.047,0,0,s*.353,sun);
 }
 enamel(light,0,.176,.314,.151,.287,.119);end();end();
}

// The flame keeper is a heavy, low-slung horned animal. The spring keeper
// hovers over a fan of fins. The colours and shapes identify their rewards.
function keeper(fire,t){
 const wave=sin(t*.56),c=fire?0xff803a:0x4ed8fc,core=fire?0xffff9f:0xc7ffff;
 const shell=fire?0x823a28:0x25618a,deep=fire?0x412735:0x192c4c;
 const lift=fire?0:.28+.11*wave;
 shade(2.46);ring(c,0,0,1.26);
 joint(0,lift,0,.04*wave,fire?.68:-.52);
 piece('cuirass',deep,0,.81,-.11,1.45,1.58,1.42,PI/2);
 piece('plate',shell,0,1.15,-.19,1.48,.98,1.49);
 for(const s of [-1,1]){
  if(fire){
   for(const d of [-1,1]){
    const x=s*(d>0?.84:.59),z=d*.53;
    bone(shell,[x,.89,z],[x,.14,z+.15],d>0?.65:.44,'greave');
    piece('shoe',deep,x,.166,z+.2,.587,.325,.683);
    piece('flute',brass,x,.46,z+.078,.656,.13,.646);
   }
   for(let i=0;i<3;i++){
    piece('plate',shell,s*.757,1.04,.47-i*.407,.832,.843,.838,.22,0,s*-.23);
    piece('quill',i===1?c:brass,.97*s,1.43,.47-i*.391,.36,.918,.395,-.35,0,s*-.49);
   }
  }else{
   for(let j=0;j<4;j++){
    const angle=-s*(1.08+j*.31+wave*.084);
    piece('fin',j%2?shell:c,.91*s,1.04-j*.155,-.68+j*.26,.53,1.71-j*.094,.508,-.53,s*.22,angle);
   }
   piece('saber',core,.713*s,1.472,-.661,.195,1.698,.26,-.814,0,s*-.495);
  }
  piece('quill',brass,s*.406,1.434,.553,.237,1.076,.268,-.28,0,-.74*s);
 }
 joint(0,1.11+wave*.047,.72,.065);
 piece('plate',shell,0,0,0,1.116,.904,.857);
 piece('kite',deep,0,-.21,.338,.692,.67,.64,1.22);
 for(const s of [-1,1]){
  piece('brow',core,s*.213,.043,.39,.245,.11,.114,0,s*.2,.18*s,sun);
  piece('quill',ivory,.35*s,-.142,.56,.118,.415,.121,fire?.61:2.82);
 }
 piece('gem',c,0,.311,.381,.294,.51,.257,.43,.13,.03,sun);
 end();
 for(let j=0;j<3;j++){
  const dir=j*tau/3+t*.144;
  piece('gem',j?c:core, .5*cos(dir),1.94+sin(dir)*.128,.5*sin(dir)-.21,.174,.519,.205,.31,dir,0,sun);
 }
 end();
}

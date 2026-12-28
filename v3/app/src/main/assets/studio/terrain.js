'use strict';
// One procedural ground texture per active grid. The path centres, pits,
// river cuts, sites, barrier cells and wall footprints come from Kotlin.
let floor,landKey,rimMask;
function shoreline(map){
 const keep=new Uint8Array(map.length);
 for(let n=0;n<map.length;n++)if(map[n]!=='#'){
  for(let dy=-1;dy<=1;dy++)for(let dx=-1;dx<=1;dx++)keep[n+dy*W+dx]=1;
 }
 return keep;
}
function ground(map,f){
 const a=document.createElement('canvas'),size=[20,34,44,54][quality];
 a.width=W*size;a.height=H*size;
 const g=a.getContext('2d');g.scale(size,size);
 g.fillStyle=tide?'#52654b':'#777b76';g.fillRect(0,0,W,H);
 function oval(x,z,w,h,c,rot=0){g.fillStyle=c;g.beginPath();g.ellipse(x,z,w,h,rot,0,tau);g.fill()}
 function line(path,color,width,offset=0){
  g.strokeStyle=color;g.lineWidth=width;g.lineJoin='round';g.lineCap='round';g.beginPath();
  for(const [x,z] of path)g.lineTo(x,z+offset);
  g.stroke();
 }
 rimMask=shoreline(map);
 if(tide){
  for(let n=0;n<W*H*2;n++){
   const x=rnd(n)*W,z=rnd(n+24)*H;
   oval(x,z,.6+rnd(n*5),.71,n%2?'#344d3b30':'#81877344',n);
  }
  for(const path of D.sites){
   const pts=path.map(cell);
   line(pts,'#344d3b99',3.23,.12);line(pts,'#818773',3);line(pts,'#79705d',2.58);
   for(let i=0;i<pts.length;i++)for(let k=-1;k<=1;k++){
    const [x,z]=pts[i];
    oval(x+(k*.38+rnd(i)*.12),z+k*.57,.46,.27,i%2?'#d6bc8a22':'#493e321c',-.46);
   }
  }
  // Harbour courts and nested masonry, centred on the actual hearts.
  for(const p of f.p)if(p[1]===2){
   const [x,z]=cell(p[3]);
   oval(x,z,4.41,4.41,'#414b46');oval(x,z,4.12,4.12,'#857c68');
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
  for(let i=0;i<map.length;i++)if(map[i]==='~'){
   const [x,z]=cell(i);oval(x,z,1.08,1.03,'#36535b');
  }
  for(let i=0;i<map.length;i++)if(map[i]==='~'){
   const [x,z]=cell(i);
   oval(x,z,.959,.925,f.river==='FORGE'?'#745746':'#465d69');
   oval(x,z,.793,.53,'#538488aa',-.58);
  }
  for(let i=0;i<map.length;i++)if(map[i]==='~'){
   const [x,z]=cell(i);oval(x,z,.805,.665,'#577e86',-.31);
  }
  for(let i=0;i<map.length;i++)if(map[i]==='~'){
   const [x,z]=cell(i);for(let n=0;n<3;n++)oval(x+rnd(i+n)-.5,z+rnd(i*n)-.5,.063+rnd(i-n)*.16,.023,'#bee7d963',-.49);
  }
  for(const p of f.p)if(p[1]===4){
   const [x,z]=cell(p[3]);oval(x,z,2.04,2.04,'#303a3d');oval(x,z,1.9,1.9,'#968365');
   oval(x,z,1.82,1.82,'#384657');oval(x,z,1.48,1.48,'#465d69');
   for(let i=0;i<12;i++)oval(x+sin(i*PI/6)*1.65,z+cos(i*PI/6)*1.65,.126,.055,'#c3ad78',-i*PI/6);
  }
 }else{
  for(let z=0;z<H;z+=2)for(let x=0;x<W;x+=2){
   const seed=x+z*W;
   g.fillStyle=['#777b76','#797a71','#787770','#7b7d75','#797971'][Math.floor(rnd(seed)*5)];
   g.fillRect(x,z,2,2);g.strokeStyle='#434b5059';g.lineWidth=.026;g.strokeRect(x,z,2,2);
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
   g.fillStyle='#f0d8a2';g.font='bold 2.1px sans-serif';g.textAlign='center';g.fillText('ABCD'[i],0,.72);g.restore();
  }
 }
 for(let j=0;j<W*H*6;j++)oval(rnd(j)*W,rnd(j+23)*H,.028+rnd(j+77)*.092,.032,j%3?'#15181823':'#ffffca29',j);
 for(let n=0;n<map.length;n++)if(map[n]==='#'){
  const [x,z]=cell(n);g.fillStyle='#0c192739';g.fillRect(x-.544,z-.48,1.27,1.25);
  g.fillStyle='#0e1c2929';g.fillRect(x-.653,z-.55,1.43,1.39);
 }
 // Only the visible wall shell remains. Courtyards and the cliffs have
 // negative space, so a side route cannot be mistaken for a building roof.
 g.globalCompositeOperation='destination-in';g.beginPath();
 for(let i=0;i<map.length;i++)if(rimMask[i])g.rect(i%W,Math.floor(i/W),1.004,1.004);
 g.fillStyle='#fff';g.fill();
 const texture=new T.CanvasTexture(a);texture.colorSpace=T.SRGBColorSpace;
 if(floor){world.remove(floor);floor.geometry.dispose();floor.material.map.dispose();floor.material.dispose()}
 floor=new T.Mesh(new T.PlaneGeometry(W,H),new T.MeshBasicMaterial({map:texture,alphaTest:.45}));
 floor.rotation.x=-PI/2;floor.position.set(W/2,0,H/2);world.add(floor);
}
function landscape(f){
 const id=[f.map,quality,f.river].join('-');
 const map=D.maps[f.map];
 if(mapKey!==id){ground(map,f);landKey=null;mapKey=id}
 // Refresh the edge band on chunk crossings, not on every camera move.
 const chunk=[Math.floor(cx/4),Math.floor(cz/4),sw,sh,px,az].join('/');
 if(landKey===chunk)return;
 landKey=chunk;land.begin();
 for(let n=0;n<map.length;n++){
  const [x,z]=cell(n),r=rnd(n+4),tile=map[n];
  if(!rimMask[n]||!visible(x,z,10))continue;
  if(tile==='#'){
   if(tide){
    piece('rock',0x28373c,x,-.53,z,1.78,1.9+r,1.66,.14,r,.1);
    piece('rock',0x393c46,x,.36,z,1.55,1.51+r*.48,1.59,.03,r,.1);
    piece('rock',0x65685d,x-.12,.693,z,1.34,.896,1.15,r*.11,r,.14);
    if(r>.44){
     piece('cap',0x644533,x,.891,z,.27,.896,.31);
     for(let k=0;k<3;k++)piece('spike', [0x223f35,0x344d3b,0x506546][k],x,.957+k*.396,z,1.72-k*.252,1.486,1.67-k*.288,.09,r*3,.061);
     if(quality>0&&px>26)for(let k=0;k<4;k++)piece('rock',k<2?0x354f36:0x506349,x+.441*sin(k*1.63),1.151+.29*k,z+.374*cos(k*1.63),.651,.794,.714,.31,r,.13);
     piece('spike',0x77884d,x,2.231,z,.745,.714,.694);
     if(r>.71)for(let i=-1;i<=1;i++){
      ball(0x385339,x+.31*i,1.48,z-.18,.937,.92,.996);
      ball(0x789249,x+.31*i,1.79,z-.14,.741,.57,.667);
     }
    }else if(quality>0)piece('rock',0x52654b,x+.151,.93,z+.09,.98,.684,.83,r);
   }else{
    // Low spectator cutaway and roof lip. Never generate a fake doorway.
    const skin=[0x695650,0x646c58,0x777b76,0x676561][(Math.floor(x/7)+Math.floor(z/7))%4];
    piece('slab',0x25323c,x,-.13,z,1.02,1.38,1.02);
    piece('slab',0x30363e,x,.42,z,1,.84,1);
    piece('slab',skin,x,.506,z,1.01,.619,1.01);
    piece('slab',0x434b50,x,.867,z,1.051,.16,1.051);
    piece('slab',0x5c6567,x,.97,z,.972,.054,.97);
    if(r>.92&&quality){
     piece('slab',0x30363e,x,1.04,z,.664,.113,.504);
     for(let i=-1;i<=1;i++)piece('slab',0x808788,x,1.113,z+i*.111,.579,.039,.044);
    }
    if(r<.11&&quality){
     piece('slab',0x30363e,x,1.014,z,.151,.068,.938);
     piece('slab',0x9b8b72,x,1.059,z,.063,.045,.917);
    }
    if(map[n+W]!== '#'&&r<.4){
     block(0x253942,x,.586,z+.51,.71,.25,.056);
     piece('slab',0x9b8b72,x,.411,z+.52,.83,.053,.096);
    }
   }
  }else if(tide&&(tile==='*'||f.river==='GROVE'&&tile==='~'&&n%W>=7&&n%W<=W-8&&abs(n%W-Math.floor(W/2))>2)){
   for(let k=0;k<6;k++)piece('spike',k%2?0x72915c:0x416445,x+sin(k)*.33,.322,z+cos(k)*.29,.366,.43+r*.6,.416,.21,r,.27*cos(k));
  }else if(tide&&tile==='.'&&r<.129&&quality){
   for(let k=0;k<3;k++)piece('rock',k?0x818773:0x566449,x+.128*k,.02,z+sin(k)*.17,.093+r,.129,.206,r);
  }else if(!tide&&tile==='+'){
   piece('slab',0x434b50,x,.166,z,.921,.332,.931);
   piece('slab',0x9b8b72,x,.379,z,.866,.09,.851);
   piece('slab',0x746041,x,.44,z,.113,.044,.88);
  }
 }
 land.flush();
}
function garrison(k,color,t){
 shade(1.5);
 piece('cap',0x393c46,0,.231,0,1.56,.42,1.56);
 piece('cap',0x818773,0,.417,0,1.433,.14,1.433);
 if(k===1||k===6){
  for(let a=0;a<6;a++){
   const r=a*PI/3;
   piece('cap',0x79705d,.517*sin(r),.637,.517*cos(r),.229,.836,.215);
  }
  piece('cap',0x666964,0,.94,0,1.015,.963,1.02);
  for(let j=0;j<4;j++){
   const a=j*PI/2;
   block(0x474c58,.46*sin(a),.933,.46*cos(a),.2,1,.236,0,a);
   block(brass,.518*sin(a),1.523,.518*cos(a),.231,.509,.259,0,a);
  }
  piece('bell',color,0,1.282,0,1.21,.236,1.206);
  piece('rod',brass,0,1.444,0,1.33,.137,1.333);
  piece('gem',color,0,1.793,0,.832,1.095,.819,0,t*.035);
 }else{
  for(let i=0;i<5;i++){
   const a=i*tau/5;
   piece('spike',brass,.53*cos(a),.862,.53*sin(a),.341,1.218,.338);
  }
  piece('gem',color,0,1.19+.079*sin(t*.152),0,1.063,1.844,1.06,0,t*.053);
  ring(gold,0,0,1.421,.79);
 }
}
function wildlife(seed,name,t,major){
 const size=major?1.17:.61,hue=[0x6a5581,0xb26b45,0x457264,0x5c7190][seed%4];
 joint(0,0,0,.025*sin(t*.281),sin(seed)*.531,0,size);shade(1.73);
 for(const s of [-1,1]){
  ball(iron,.541*s,.272,0,.472,.57,.707);
  if(major)for(let j=0;j<3;j++)piece('spike',hue,s*(.61+j*.181),.912,-.213,.497,1.04+j*.231,.544,-.43,.2,-s*.72);
 }
 ball(hue,0,.574,-.1,1.45,1.048,1.68);
 ball(ink,0,.347,.547,.866,.377,.552);
 ball(hue,0,.76,.459,1.19,.88,.895);
 for(const s of [-1,1]){
  piece('spike',ivory,s*.321,.396,.795,.143,.392,.178,.38);
  bone(gold,[s*.314,.896,.457],[s*.604,1.374,.221],.236,'spike');
  ball(0xffc868,s*.206,.784,.881,.154,.078,.083,0,0,s*.281,sun);
 }
 if(major)piece('gem',gold,0,1.171,.55,.312);
 end();
}

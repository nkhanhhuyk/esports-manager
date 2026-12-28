'use strict';
let px=1,cx=0,cz=0,sw,sh,pp=1,az=0,current=0,rigs,tracks,last=0,anchor=null,camIndex='';
const projected=new T.Vector3();
function project(x,z,h=0){
 projected.set(x,h,z).project(cam);
 return [(1+projected.x)*sw/2,(1-projected.y)*sh/2];
}
function visible(x,z,margin=2){
 const [a,b]=project(x,z);
 return a>-px*margin&&a<sw+px*margin&&b>-px*margin&&b<sh+px*margin;
}
function sent(f,i){return opts.vision<0 || !!(f.vision[opts.vision]&(1<<i))}
function signal(f,n){
 if(opts.vision<0)return true;
 const [x,z]=cell(n);
 return f.u.some((u,i)=>(i<6?0:1)===opts.vision&&u[2]>0&&
  (u[0]/32-x)**2+(u[1]/32-z)**2<=u[11]);
}
function camera(f,k,t){
 az=opts.rotation*PI/4;
 const vert=.78,diag=abs(sin(az)),ac=abs(cos(az));
 const span=max(W*ac+H*diag,(H*ac+W*diag)*vert*sw/sh)*1.03;
 let x=W/2,z=H/2,width=span;
 let shots=D.events.filter(e=>abs(e[0]-k)<=5&&sent(f,e[1])&&sent(f,e[2])&&e[1]!==e[2]);
 if(opts.mode==='follow' && sent(f,opts.id)){
  const i=opts.id,u=f.u[i],b=D.frames[min(k+1,D.frames.length-1)].u[i];
  const fade=sent(D.frames[min(k+1,D.frames.length-1)],i)?t-k:0;
  x=lerp(u[0],b[0],fade)/32;z=lerp(u[1],b[1],fade)/32;width=max(6,8*sw/sh);
 }else if(opts.mode==='objective'){
  const pits=f.p.filter(p=>p[1]===4);
  const n=tide?pits[opts.id%max(1,pits.length)]?.[3]:D.sites[opts.id%D.sites.length];
  if(n>=0){[x,z]=cell(n);width=max(10,10*sw/sh)}
 }else if(opts.mode==='auto'||opts.mode==='fight'){
  // Choose the densest visible exchange. Keep the lens on the same
  // encounter instead of averaging two fights on opposite sides of a wall.
  const pts=shots.map(e=>cell(e[7]));
  if(!pts.length)for(let i=0;i<12;i++){
   const u=f.u[i];
   if(u[2]&&sent(f,i))pts.push([u[0]/32,u[1]/32]);
  }
  let best=0;
  for(const [a,b] of pts){
   const group=pts.filter(([xx,zz])=>(a-xx)**2+(b-zz)**2<42);
   if(group.length>best){
    best=group.length;x=group.reduce((s,p)=>s+p[0],0)/best;z=group.reduce((s,p)=>s+p[1],0)/best;
   }
  }
  width=max(10,(opts.mode==='fight'?12:8.5)*sw/sh);
  if(!tide&&f.relay[3]>=0&&opts.mode==='auto')[x,z]=cell(D.sites[f.relay[2]]);
 }else if(opts.mode==='free'&&anchor){
  x=anchor[0];z=anchor[1];width=anchor[2];
 }
 width/=opts.zoom;
 if(['fight','auto'].includes(opts.mode)&&camIndex===opts.mode&&abs(t-current)<2){
  const weight=1-Math.exp(-abs(t-current)*.69);
  x=lerp(cx,x,weight);z=lerp(cz,z,weight);
 }
 cx=clip(x,0,W);cz=clip(z,0,H);camIndex=opts.mode;px=sw/width;
 cam.left=-width/2;cam.right=width/2;cam.bottom=-sh/(2*px);cam.top=-cam.bottom;
 cam.position.set(cx+sin(az)*61,78,cz+cos(az)*61);cam.lookAt(cx,0,cz);
 cam.updateProjectionMatrix();cam.updateMatrixWorld();
}
function nature(f,b,k,t){
 const mix=t-k;
 for(const p of f.p){
  const [id,kind,s,n,hp,limit,members,title]=p;
  let [x,z]=cell(n);
  if(!visible(x,z)||(!signal(f,n)&&kind!==1&&kind!==2&&kind!==5&&kind!==6))continue;
  if(kind===0){
   const after=b.p.find(p=>p[0]===id);
   let vx=s?-1:1,vz=-vx;
   if(after){
    const [xx,zz]=cell(after[3]);
    x=lerp(x,xx,mix);z=lerp(z,zz,mix);
    if(n!==after[3]){vx=xx-x;vz=zz-z}
   }
   joint(x,0,z,0,Math.atan2(vx,vz));
   for(let i=0;i<5;i++)if(members[i]){
    const ranged=i>2;
    joint((ranged?i-3.5:i-1)*.363,.04+.029*abs(sin(t*1.52+i)),ranged?-.378:.132);
    shade(.356);
    piece('cap',team[s],0,.154,0,.32,.248,.269);
    ball(iron,0,.291,0,.241,.23,.249);
    piece('cap',ranged?team[s]:brass,0,.383,0,.327,.116,.311);
    if(px>20)bone(ivory,[.127,.092,0],[.145,ranged?.614:.315,.231],.05);
    end();
   }
   end();continue;
  }
  if(hp<=0)continue;
  joint(x,0,z);
  if(kind===3||kind===4)wildlife(title.charCodeAt(0),title,t,kind===4);
  else garrison(kind,team[s],t);
  end();
 }
 for(const [n,face,hp,,owner,carried] of f.walls){
  if(hp<=0||carried||owner>=0&&!sent(f,owner))continue;
  const [x,z]=cell(n),[xx,zz]=cell(face);
  if(!visible(x,z))continue;
  joint(x,0,z,0,Math.atan2(xx-x,zz-z));
  block(iron,0,.305,0,1.12,.61,.24);block(owner<0?gold:team[owner<6?0:1],0,.616,0,1.079,.087,.217);end();
 }
 for(let i=0;i<f.wards.length;i++){
  const n=f.wards[i];if(n<0||opts.vision>=0&&opts.vision!==Math.floor(i/2))continue;
  const [x,z]=cell(n);piece('rod',brass,x,.295,z,.119,.58,.118);
  piece('gem',team[Math.floor(i/2)],x,.636,z,.371);
 }
 if(!tide)for(const [i,n] of D.sites.entries()){
  const [x,z]=cell(n);
  if(i===f.relay[2]&&f.relay[3]>=0){
   block(ink,x,.28,z,.623,.548,.46);block(gold,x,.56,z,.523,.072,.32);
   ring(gold,x,z,1+.25*sin(t));
  }
 }
}
const labels=[];
function bar(x,z,y,pct,col,name,flag,shield){
 let [a,b]=project(x,z,y);
 const full=px>26,sz=clip(px*.23,10,14)*opts.font;
 const len=clip(px*.86,full?26:12,62),h=full?4:2;
 if(!full)name='';
 if(name){
  ctx.font='700 '+sz+'px system-ui,sans-serif';
  const w=ctx.measureText(name).width+11;
  b=clip(b,sz+9,sh-7);a=clip(a,w/2+2,sw-w/2-2);
  const orig=b;
  if(labels.some(p=>abs(p[0]-a)<w/2+px*.24&&abs(p[1]-b)<px*.4&&p[3]))name='';
  for(let i=0;i<4&&labels.some(p=>abs(a-p[0])<(p[2]+w)/2&&abs(b-p[1])<sz+8);i++)b-=sz+10;
  if(name&&b>sz+6 && orig-b<px*.8){
   labels.push([a,b,w]);
   ctx.fillStyle='#101822e8';ctx.fillRect(a-w/2,b-sz-5,w,sz+5);
   ctx.textAlign='center';ctx.fillStyle='#fff';ctx.fillText(name,a,b-4);
  }else b=orig;
 }
 ctx.fillStyle='#101821';ctx.fillRect(a-len/2-1,b-1,len+2,h+2);
 ctx.fillStyle=css(col);ctx.fillRect(a-len/2,b,len*pct,h);
 if(shield) {ctx.fillStyle='#d0f2ff';ctx.fillRect(a-len/2,b+h,len*min(1,shield/60),2)}
 if(flag&&px>21) {ctx.fillStyle='#faf0cc';ctx.font='bold 10px system-ui';ctx.textAlign='center';ctx.fillText(flag,a,b+15)}
}
function beam(from,to,color,weight,ratio=1,arc=0){
 const [x,y]=project(...from),[a,b]=project(...to);
 const xx=lerp(x,a,ratio),yy=lerp(y,b,ratio)-arc*sin(PI*ratio);
 ctx.beginPath();ctx.moveTo(lerp(x,xx,.38),lerp(y,yy,.38));ctx.lineTo(xx,yy);
 ctx.strokeStyle=css(color);ctx.lineWidth=weight;ctx.stroke();
 ctx.beginPath();ctx.arc(xx,yy,weight*1.28,0,tau);ctx.fillStyle='#fff4c9';ctx.fill();
}
function effects(f,t,k){
 ctx.save();ctx.lineCap='round';
 for(const n of f.smoke){
  const [x,z]=cell(n);ctx.fillStyle='rgba(162,175,187,.48)';
  for(let i=0;i<9;i++){
   const [a,b]=project(x+sin(i*1.52+t*.14)*1.14,z+cos(i*1.52+t*.14)*1.16,.38);
   ctx.beginPath();ctx.arc(a,b,px*(1+.16*sin(t*.42+i)),0,tau);ctx.fill();
  }
 }
 for(const e of D.events){
  const [start,i,j,kind,dmg,shield,n,m,ult]=e,dt=t-start;
  if(dt<0||dt>2||n<0||m<0||!sent(f,i)||!sent(f,j))continue;
  const origin=cell(n),to=cell(m);
  const grenade=['FRAG','FLASH','DRONE','SMOKE','BREACH'].includes(kind);
  const c=kind==='HEAL'?heal:shield||kind==='SHIELD'?0x82cee7:kind==='FIRE'||kind==='FLAME'||kind==='FRAG'?hot:kind==='FLASH'?ivory:arcane;
  ctx.globalAlpha=clip(1-dt*.54)*opts.fx;
  if(kind==='DRONE'){
   const [a,b]=project(...to,1.54),r=clip(px*.085,3,9);
   ctx.fillStyle='#1f3345';ctx.fillRect(a-2*r,b-r*.4,r*4,r*.8);
   for(const s of [-1,1]){
    ctx.beginPath();ctx.ellipse(a+s*1.64*r,b-r*.45,r*.93,r*.5,0,0,tau);
    ctx.strokeStyle='#a0c3ce';ctx.lineWidth=2;ctx.stroke();
   }
   ctx.fillStyle='#ffce72';ctx.fillRect(a-2,b-2,4,4);
  }
  if(kind==='HEAL'){
   const [a,b]=project(...to,1.39);ctx.fillStyle=css(heal);
   ctx.fillRect(a-7,b-2,14,4);ctx.fillRect(a-2,b-7,4,14);
  }
  if(i!==j&&dt<1)beam([...origin,1],[...to,.86],c,clip(px*.06,1.5,5)*(ult?1.4:1),kind==='FIRE'?1:clip(dt*2+.25),grenade?px*.85:0);
  const [a,b]=project(...to,.69);
  ctx.lineWidth=ult?4:2;ctx.strokeStyle=css(c);ctx.beginPath();
  ctx.arc(a,b,px*(.14+dt*(grenade?.986:ult?.82:.38)),kind==='SLASH'?-.72:0,kind==='SLASH'?2.11:tau);
  ctx.stroke();
  if(dmg>0||shield>0)for(let r=0;r<5;r++){
   const dx=sin(r*1.257+i)*px,dy=cos(r*1.257+i)*px;
   ctx.beginPath();ctx.moveTo(a+dx*.23,b+dy*.23);ctx.lineTo(a+dx*.44,b+dy*.44);ctx.stroke();
  }
 }
 ctx.globalAlpha=.8*opts.fx;
 for(const [n,m,s,melee] of f.shots)if(signal(f,n)&&signal(f,m))
  beam([...cell(n),.47],[...cell(m),.49],s<0?hot:team[s],melee?2:1.42,.2+.8*(t-k));
 ctx.restore();
}
function draw(time){
 if(!D||!gfx)return;
 const t=clip(time,0,D.frames.length-1),k=Math.floor(t),f=D.frames[k],b=D.frames[min(k+1,D.frames.length-1)];
 quality=opts.quality;team=opts.alternate?[0x43b9c3,0xffad42]:[blue,red];
 const ratio=min(devicePixelRatio,[.78,1,1.45,2][quality]);
 const [vw,vh]=typeof viewport==='function'?viewport():[innerWidth,innerHeight];
 if(sw!==vw||sh!==vh||pp!==ratio){
  sw=max(1,vw);sh=max(1,vh);pp=ratio;
  gfx.setPixelRatio(pp);gfx.setSize(sw,sh,false);
  canvas.width=sw*pp;canvas.height=sh*pp;ctx.scale(pp,pp);
 }
 camera(f,k,t);current=t;
 landscape(f);
 sky.intensity=f.night?1.25:1.75;
 key.intensity=f.night?1.7:2.31;
 floor.material.color.setHex(f.night?0x99adce:0xffffff);
 actors.begin();nature(f,b,k,t);
 for(const [n,fire] of f.zones){const [x,z]=cell(n);disc(fire?hot:arcane,x,z,3,3,.037);ring(fire?hot:arcane,x,z,3)}
 for(const [,pattern,,cells] of f.warnings)for(const n of cells){
  const [x,z]=cell(n);piece('slab',pattern==='EYE'?arcane:hot,x,.033,z,.954,.017,.954,0,0,0,soft);
 }
 actors.flush();people.begin();
 const names=[];
 for(let i=0;i<12;i++){
  const u=f.u[i],v=b.u[i],a=tracks[i][k];
  if(!sent(f,i)||!u[2]&&(t-a.death>1.7||opts.vision>=0))continue;
  const mix=(sent(b,i)&&u[2]&&v[2]&&abs(u[0]-v[0])+abs(u[1]-v[1])<=192)?t-k:0;
  const x=lerp(u[0],v[0],mix)/32,z=lerp(u[1],v[1],mix)/32;
  if(!visible(x,z,3))continue;
  const scale=clip(opts.size*(tide?.86:.919),.53,1.32);
  const yaw=u[8]*.001+wrap((v[8]-u[8])*.001)*smooth(mix);
  const run=clip((tracks[i][min(k+1,D.frames.length-1)].dist-a.dist)*1.2);
  const stride=lerp(a.dist,tracks[i][min(k+1,D.frames.length-1)].dist,mix);
  const act=a.act&&t-a.act[0]<2.2?{type:a.act[3],weight:clip(1-(t-a.act[0])*.49)}:null;
  const pain=clip(1-(t-a.hit)*.752);
  const fallen=u[2]?0:smooth(clip((t-a.death)/1.6));
  const ch=(f.relay[5]===i||f.relay[4]&&f.relay[0]===i)?1:0;
  if(opts.rim){
   if(opts.alternate&&i>=6)for(let j=0;j<4;j++)
    piece('slab',team[1],x+.522*scale*cos(j*PI/2),.052,z+.522*scale*sin(j*PI/2),.113,.023,.113);
  }
  edge=opts.rim&&px>26&&quality>0?team[i<6?0:1]:null;
  figure(rigs[i],i,u,x,z,yaw,t,stride,run,act,pain,fallen,scale,ch,.5+.5*clip((t-a.born)/2));
  edge=null;
  if(u[2])names.push([i,u,x,z,scale,act,pain]);
 }
 people.flush();
 // The world is opaque. Only observed actors reach the cutaway pass.
 composite(f);
 ctx.clearRect(0,0,sw,sh);
 if(opts.vision>=0){
  ctx.save();
  ctx.fillStyle='rgba(5,13,26,.54)';ctx.fillRect(0,0,sw,sh);ctx.globalCompositeOperation='destination-out';
  f.u.forEach((u,i)=>{
   if(u[2]>0&&Math.floor(i/6)===opts.vision){
    const [x,y]=project(u[0]/32,u[1]/32);
    ctx.beginPath();ctx.ellipse(x,y,sqrt(u[11])*px,sqrt(u[11])*px*.787,0,0,tau);ctx.fillStyle='#000';ctx.fill();
   }
  });ctx.restore();
 }
 effects(f,t,k);labels.length=0;
 for(const [,u,x,z,scale] of names){
  const [a,b]=project(x,z,scale);
  labels.push([a,b,.6*px,true]);
 }
 for(const [i,u,x,z,scale,act,pain] of names){
  const side=i<6?0:1,col=team[side];
  if(opts.sight&&u[10]>=0)beam([x,z,.61],[...cell(u[10]),.15],gold,1);
  const status=u[5]?(tide?'BOUND':'FLASH'):u[6]?'↻':i===f.relay[5]?'CUT':i===f.relay[0]&&f.relay[3]<0?'◆':null;
  if(side||opts.alternate||pain>0){
   const [a,b]=project(x,z,.044);
   ctx.strokeStyle=css(pain>0?hot:col);ctx.lineWidth=pain>0?3.4:1.74;
   ctx.beginPath();
   if(side)for(let j=0;j<=4;j++)ctx.lineTo(a+px*.71*scale*sin(j*PI/2),b+px*.529*scale*cos(j*PI/2));
   else ctx.ellipse(a,b,px*.625*scale,px*.49*scale,0,0,tau);
   ctx.stroke();
  }
  bar(x,z,scale*rigs[i].h*1.98,u[2]/u[3],col,opts.names?D.cast[i][opts.characters?1:3]:'',status,u[4]);
 }
 for(const p of f.p)if(p[1]===4&&signal(f,p[3])&&p[4]>0){
  const [x,z]=cell(p[3]);if(visible(x,z,0))bar(x,z,2.07,p[4]/p[5],gold,p[7]);
 }
 if(!tide)for(const [i,n] of D.sites.entries()){
  const [a,b]=project(...cell(n));ctx.fillStyle='#ffe49d';ctx.textAlign='center';ctx.font='800 13px system-ui';
  ctx.fillText('ABCD'[i],a,b-5);
 }
}
function loadGame(data){
 D=data;W=D.width;H=D.height;tide=D.tide;
 if(!gfx){
  gfx=new T.WebGLRenderer({canvas:document.querySelector('#field'),antialias:true,alpha:false});
  gfx.info.autoReset=false;
  gfx.domElement.addEventListener('webglcontextlost',()=>{note.textContent='Graphics interrupted. Reopen 3D or switch to the map.'});
 }
 rigs=D.cast.map(design);mapKey='';stampKey=null;camIndex='';anchor=null;
 tracks=rigs.map((p,i)=>{
  let dist=0,death=-20,born=-20,hit=-20,act=null;
  return D.frames.map((f,k)=>{
   const u=f.u[i],b=D.frames[max(0,k-1)].u[i];
   if(!u[2]&&b[2])death=k;
   if(u[2]&&!b[2])born=k;
   if(u[2]+u[4]<b[2]+b[4])hit=k;
   if(u[2]&&b[2])dist+=Math.hypot(u[0]-b[0],u[1]-b[1])/32;
   for(const e of D.events)if(e[0]===k&&e[1]===i)act=e;
   return {dist,born,death,hit,act};
  });
 });
 note.textContent='';
 opts={mode:'auto',vision:-1,id:0,zoom:1,size:1,font:1,names:true,characters:true,fx:.87,quality:1,rotation:0,rim:true,alternate:false};
 draw(0);
}
function seek(t,settings){
 Object.assign(opts,settings);
 if(opts.mode!=='free')anchor=null;
 draw(t);
}
function pan(dx,dz){
 if(!anchor)anchor=[cx,cz,sw/px*opts.zoom];
 opts.mode='free';
 anchor[0]=clip(anchor[0]-(dx*cos(az)+dz*sin(az)/.787)/px,0,W);
 anchor[1]=clip(anchor[1]-(-dx*sin(az)+dz*cos(az)/.787)/px,0,H);
 draw(current);
}
let drag=null;
canvas.onpointerdown=e=>{canvas.setPointerCapture(e.pointerId);drag=[e.clientX,e.clientY]};
canvas.onpointermove=e=>{
 if(!drag||!D||opts.mode!=='free')return;
 pan(e.clientX-drag[0],e.clientY-drag[1]);drag=[e.clientX,e.clientY];
};
canvas.onpointerup=canvas.onpointercancel=()=>{drag=null};
window.onresize=()=>draw(current);
window.onerror=()=>{note.textContent='3D could not start. Check WebGL or return to the map.'};

'use strict';
// Replay time is in quarter seconds. Poses are pure functions of that clock,
// including mid-tick seeks, missed shots and interrupted actions.
function movement(f,b,k,t,i,contact=false){
 const u=f.u[i],a=tracks[i][k],path=pathFrame(f,b,k,t,i,contact);
 const e=a.act,age=e?t-e[0]:99,type=e?.[3];
 const shot=type==='FIRE',duration=shot?1.08:type==='SLASH'?2.06:2.56;
 const phase=clip(age/duration);
 const act=age<duration&&u[2]&&e[0]>=a.born?{type,phase,weight:sin(PI*phase)**2,
  age,flash:shot?clip(1-age/.54):0,release:smooth(clip(age/.94)),power:e[8]?1.25:1}:null;
 const pain=clip(1-(t-a.hit)*.752);
 const fallen=u[2]?0:smooth(clip((t-a.death)/1.6));
 const channel=f.bomb==='DEFUSING'&&f.relay[5]===i||f.bomb==='PLANTING'&&f.relay[0]===i?1:0;
 const reload=a.reload&&u[6]?clip((t-a.reload[0])/a.reload[1]):0;
 // Settle out of the ready pose over a few frames after losing a target.
 const guard=act||channel?1:lerp(D.frames[max(0,k-1)].u[i][9]>=0?1:0,u[9]>=0?1:0,smooth(t-k));
 return {...path,act,pain,fallen,channel,reload,guard,spawn:.5+.5*clip((t-a.born)/2)};
}
function perform(p,i,u,m,scale,t,ground=null){
 figure(p,i,u,m.x,m.z,m.yaw,t,m.stride,m.run,m.act,m.pain,m.fallen,scale,m.channel,m.spawn,m.travel,m.reload,m.lean,m.steering,m.guard,ground);
}
const elemental={
 SLASH:'#ffe1a3',ARROW:'#ffc15f',DASH:'#80e8ef',FLAME:'#ff853e',ARC:'#b79bff',STORM:'#92c7ff',
 NOVA:'#ed98db',HEAL:'#69edac',SHIELD:'#78d6ff',ROOT:'#aad45c',HOOK:'#ffbf86',ICE:'#97edff',SURGE:'#ffcd67',
 FRAG:'#ff9242',FLASH:'#fff3ab',SMOKE:'#d1e1ef',DRONE:'#73e4ec',BREACH:'#ffbf7c',BOMB:'#ffa340'
};
function effectColor(kind){return elemental[kind]||'#f1c688'}
function strokePath(points,c,w){
 ctx.strokeStyle=c;ctx.lineWidth=w;ctx.beginPath();
 for(const p of points)ctx.lineTo(p[0],p[1]);
 ctx.stroke();
}
function shard(x,y,a,r,w,c){
 ctx.save();ctx.translate(x,y);ctx.rotate(a);ctx.fillStyle=c;
 ctx.beginPath();ctx.moveTo(r,0);ctx.lineTo(0,w);ctx.lineTo(-r*.6,0);ctx.lineTo(0,-w);ctx.fill();ctx.restore();
}
function spark(x,y,r,c,intensity){
 const g=ctx.createRadialGradient(x,y,0,x,y,r);
 g.addColorStop(0,'#fffadf');g.addColorStop(.24,c);g.addColorStop(1,c+'00');
 ctx.save();ctx.globalAlpha*=intensity;ctx.fillStyle=g;ctx.fillRect(x-r,y-r,r*2,r*2);ctx.restore();
}
function shock(x,y,rx,ry,c,w,from=0,to=tau){
 ctx.strokeStyle=c;ctx.lineWidth=w;ctx.beginPath();ctx.ellipse(x,y,rx,ry,0,from,to);ctx.stroke();
}
// Luminous edges and tapered streaks drawn in screen space. All randomness
// is indexed by the cast and its age, so paused and rewound frames match.
function streak(x,y,u,v,w,c){
 const a=Math.atan2(v-y,u-x),nx=sin(a)*w,ny=-cos(a)*w;
 const g=ctx.createLinearGradient(x,y,u,v);
 g.addColorStop(0,c+'00');g.addColorStop(.67,c+'bb');g.addColorStop(1,'#ffffef');
 ctx.beginPath();ctx.moveTo(x,y);
 ctx.lineTo(u+nx,v+ny);ctx.lineTo(u-nx,v-ny);ctx.closePath();
 ctx.fillStyle=g;ctx.fill();
}
function pulse(x,y,r,c,p,seed){
 ctx.save();ctx.globalCompositeOperation='lighter';
 for(let n=0;n<(quality>1?12:6);n++){
  const d=rnd(seed+n),a=d*tau+p*.57;
  const dist=r*(d*.39+.173+p*(.46+rnd(n+18)*.61));
  const x1=x+cos(a)*dist,y1=y+sin(a)*dist*.83-p*.31*r;
  const len=r*(.104+d*.36);
  streak(x1-len*cos(a),y1-len*sin(a),x1,y1,(1-p*.67)*r*.034,c);
 }
 ctx.restore();
}
function arcStroke(points,c,w,level){
 ctx.save();ctx.globalCompositeOperation='lighter';ctx.globalAlpha*=.21;
 strokePath(points,c,w*3.31);ctx.restore();
 strokePath(points,c,w*1.21);
 strokePath(points,'#fffbff',w*.48);
 if(level)for(let n=2;n+2<points.length;n+=3){
  const [x,y]=points[n],[xx,yy]=points[n+2],sign=n%2?1:-1;
  const u=lerp(x,xx,.72)+sign*w*3,v=y+sign*w*4;
  arcStroke([[x,y],[u,v],[u-sign*w*3,v+sign*w],[xx,yy+sign*w*5]],c,w*.313,false);
 }
}
// A tilted seal at the caster's hand and an ionised channel along the
// logged strike. Neither is a target marker or an area-of-effect radius.
function conduit(x,y,u,v,r,c,p,w,storm){
 ctx.save();ctx.globalCompositeOperation='lighter';
 const d=Math.hypot(u-x,v-y),a=Math.atan2(v-y,u-x);
 ctx.translate(x,y);ctx.rotate(a);
 const light=ctx.createLinearGradient(0,0,d,0);
 light.addColorStop(0,c+'77');light.addColorStop(.38,c+'24');light.addColorStop(1,c+'97');
 for(const s of [-1,1]){
  ctx.beginPath();ctx.moveTo(0,0);
  const h=r*s*(.91-.47*p);
  ctx.bezierCurveTo(.32*d,h,.56*d,-h,d,0);
  ctx.bezierCurveTo(.56*d,-h*.51,.36*d,h*.61,0,0);
  ctx.fillStyle=light;ctx.fill();
 }
 if(!storm){
  ctx.scale(.51,1);ctx.rotate(p*2.66);
  const size=r*(.48+.24*sin(p*PI));
  shock(0,0,size,size,c,w*.55);
  for(let j=0;j<6;j++){
   ctx.rotate(PI/3);
   shock(0,0,size*.764,size*.764,'#ddefff',w*.26,.15,.72);
   shard(size,0,0,size*.312,w*.517,c);
  }
 }
 ctx.restore();
}
// Each family has a different motion and silhouette. Screen radii here are
// cosmetic strokes, not new hitboxes. AoE recipients are in the cast log.
function castEffect(e,t,from,to){
 const [at,i,j,kind,amount,absorb,,,ult]=e,dt=t-at;
 const [x,y]=from,[u,v]=to,angle=Math.atan2(v-y,u-x);
 const duration=kind==='FIRE'?1.15:ult?3.25:2.45;
 const p=clip(dt/duration),fly=clip(dt*1.48),burst=clip((dt-.24)/1.65);
 const c=effectColor(kind),r=clip(modelSize()*px*.61,11,39)*(ult?1.31:1);
 const w=clip(r*.138,1.7,4.4),glow='#fff5d7';
 ctx.save();ctx.lineCap='round';ctx.lineJoin='round';
 ctx.globalAlpha=opts.fx*clip((1-p)*2.1);
 const sx=lerp(x,u,fly),sy=lerp(y,v,fly);
 if(kind==='SLASH'){
  const reach=r*(.92+.56*p),a=angle+1.35*(p-.5);
  ctx.save();ctx.translate(u,v);ctx.rotate(a);
  for(let n=0;n<6;n++){
   const rot=-1.11+n*.371;
   streak(reach*.37*cos(rot),reach*.89*sin(rot),reach*1.137*cos(rot),reach*1.22*sin(rot),w*.398,c);
  }
  ctx.beginPath();ctx.moveTo(0,-reach*1.32);
  ctx.bezierCurveTo(reach*1.48,-reach*.6,reach*1.14,reach*.96,-.32*reach,reach*1.31);
  ctx.quadraticCurveTo(reach*1.05,0,0,-reach*1.32);
  const cutting=ctx.createLinearGradient(0,-reach,0,reach);
  cutting.addColorStop(0,c+'00');cutting.addColorStop(.46,'#fffbdf');cutting.addColorStop(.74,c);cutting.addColorStop(1,c+'12');
  ctx.fillStyle=cutting;ctx.fill();ctx.strokeStyle=cutting;ctx.lineWidth=w*.57;ctx.stroke();
  shock(0,0,reach*1.12,reach*1.32,cutting,w*.67,-.99,1.11);
  shock(0,0,reach*1.07,reach*1.22,css(team[i<6?0:1]),w*.68,-.73,.84);ctx.restore();
 }else if(kind==='HEAL'||kind==='SHIELD'||kind==='SURGE'){
  const size=r*(.86+.42*p);
  if(kind==='SHIELD'){
   const ward=ctx.createRadialGradient(u,v,0,u,v,size);
   ward.addColorStop(0,c+'02');ward.addColorStop(.78,c+'29');ward.addColorStop(1,c+'b7');
   ctx.fillStyle=ward;ctx.beginPath();ctx.arc(u,v,size,0,tau);ctx.fill();
   shock(u,v,size,size,c,w*.69);shock(u,v,size*.84,size*.86,glow,w*.58,3.6,4.5);
   strokePath([[u-.38*r,v-.24*r],[u,v-.44*r],[u+.38*r,v-.24*r],[u+.29*r,v+.2*r],[u,v+.48*r],[u-.29*r,v+.2*r],[u-.38*r,v-.24*r]],c,w);
  }else{
   shock(u,v+r*.51,size,size*.41,c,w);
   for(let j=0;j<8;j++){
    const theta=tau*j/8+p*2.45,xx=u+cos(theta)*size,yy=v+sin(theta)*size*.369;
    streak(xx,yy+r*.428,xx+r*.063,yy-r*(p+.044),w*.419,c);
   }
   for(let n=-1;n<=1;n++){
    const xx=u+n*r*.74,yy=v+r*(.28-1.08*p+.24*abs(n)),s=r*(n?.17:.28);
    if(kind==='HEAL')strokePath([[xx-s,yy],[xx+s,yy]],c,w);
    strokePath([[xx,yy+s],[xx,yy-s]],c,w);
    if(kind==='SURGE')strokePath([[xx-s,yy],[xx,yy-s],[xx+s,yy]],c,w);
   }
  }
 }else if(kind==='ROOT'||kind==='ICE'){
  shock(u,v+r*.44,r,r*.47,c,w);pulse(u,v,r,c,p,i);
  for(let n=-2;n<=2;n++){
   const h=r*(.73+.39*sin(n*4+1)+.52*sin(p*PI)),xx=u+n*r*.41,yy=v+r*(.63-.11*n*n);
   if(kind==='ICE')shard(xx,yy-h*.44,-PI/2+n*.21,h*.8,r*.18,c);
   else {
    ctx.beginPath();ctx.moveTo(xx,yy);ctx.quadraticCurveTo(xx-r*n*.26,yy-h*.7,xx+n*r*.09,yy-h);
    ctx.strokeStyle='#2e5732';ctx.lineWidth=w*2;ctx.stroke();ctx.strokeStyle=c;ctx.lineWidth=w;ctx.stroke();
    shard(xx+n*r*.09,yy-h,-1.45+n*.63,r*.34,r*.13,c);
   }
  }
 }else if(kind==='ARC'||kind==='STORM'){
  const startX=kind==='STORM'?u-r*.65:x,startY=kind==='STORM'?v-r*2.35:y;
  conduit(startX,startY,u,v,r,c,p,w,kind==='STORM');
  const points=[[startX,startY]];
  const span=Math.hypot(u-startX,v-startY),dx=(v-startY)/max(1,span),dy=(startX-u)/max(1,span);
  const steps=clip(Math.floor(span/18),5,21);
  for(let n=1;n<steps;n++){
   const f=n/steps,seed=n+i+Math.floor(dt*6)*31;
   const d=(rnd(seed)-.5)*r*.56+r*.37*sin(f*6.28+p*7)*sin(f*PI);
   points.push([lerp(startX,u,f)+dx*d,lerp(startY,v,f)+dy*d]);
  }
  points.push([u,v]);
  arcStroke(points,c,w,true);
  spark(startX,startY,r*.73,c,.79);
  ctx.save();ctx.globalCompositeOperation='lighter';
  shard(u,v,angle-.41,r*.856,w*.797,'#f2d8ff');
  shard(u,v,angle+1.16,r*.668,w*.469,c);ctx.restore();
  spark(u,v,r*(.58+.238*sin(dt*11)),c,.94);
  pulse(u,v,r,c,p,i);
  if(kind==='STORM')shock(u,v,r*(1+burst),r*.72,c,w,p*4,p*4+5.1);
 }else if(kind==='FLAME'){
  for(let n=6;n>=0;n--){
   const a=clip((dt-n*.068)*1.48),xx=lerp(x,u,a),yy=lerp(y,v,a)-sin(a*PI)*r*.68;
   if(fly<1||a<1)spark(xx,yy,r*(.79-n*.071),c,.97);
  }
  if(fly>.7)for(let n=-2;n<=2;n++){
   const h=.43+.22*cos(6*dt+n*3.7);
   shard(u+n*r*.32,v+r*(.32-.7*burst),-1.34+.16*n,r*h,r*.224,n%2?c:'#ffcc59');
  }
 }else if(kind==='HOOK'){
  const stop=fly-.35*clip(dt-1.38);
  const tx=lerp(x,u,stop),ty=lerp(y,v,stop);
  ctx.setLineDash([4,3]);strokePath([[x,y],[tx,ty]],c,w*1.4);ctx.setLineDash([]);
  shock(tx,ty,r*.51,r*.51,glow,w,angle-1,angle+3.5);
 }else if(kind==='NOVA'||kind==='FRAG'||kind==='BOMB'||kind==='FLASH'||kind==='BREACH'){
  const radius=r*(.32+1.5*Math.sqrt(p));
  spark(u,v,radius,c,.83);pulse(u,v,radius,c,p,i);
  shock(u,v,radius,radius*.81,c,w);
  for(let n=0;n<8;n++){
   const a=n*PI/4+.21;
   shard(u+radius*cos(a),v+.81*radius*sin(a),a,r*(n%2?.19:.47),w,glow);
  }
 }else if(kind==='ARROW'||kind==='DASH'){
  const a=kind==='DASH'?r*.64:r*.27;
  const back=clip(fly-.46);
  streak(lerp(x,u,back),lerp(y,v,back),sx,sy,.387*r,c);
  spark(sx,sy,r*.557,c,.8);
  ctx.save();ctx.translate(sx,sy);ctx.rotate(angle);
  for(let n=-1;n<=1;n++){
   const h=n*a;
   strokePath([[-r*(n?1.13:1.79),h],[0,h]],n?c:glow,n?w*.6:w);
  }
  shard(0,0,0,r*.56,r*.21,c);ctx.restore();
 }else if(kind==='FIRE'){
  // A miss still flashes at the gun, but has no hit spark.
  const offset=(amount||absorb)?0:min(8,Math.hypot(u-x,v-y)*.15);
  ctx.translate(-sin(angle)*offset,cos(angle)*offset);
  const front=clip(.36+dt*2.31),back=clip(dt*1.43);
  const line=[[lerp(x,u,back),lerp(y,v,back)],[lerp(x,u,front),lerp(y,v,front)]];
  if(front>back){strokePath(line,css(team[i<6?0:1]),w*1.94);strokePath(line,glow,w*.67)}
  if(dt<.65){
   spark(x,y,r*.94,'#ffaf41',1);
   shard(x,y,angle,r*.68,r*.13,glow);pulse(x,y,r*.763,c,p,i);
  }
 }
 if((amount||absorb)&&(i<6)!==(j<6)&&dt>.15){
  const hit=absorb&&!amount?'#81dcff':kind==='FIRE'&&highContact(e)?'#ffdf82':'#ffae55';
  spark(u,v,r*.58,hit,.76);
  for(let n=0;n<5;n++){
   const a=angle+n*tau/5+.23,d=r*(.21+.74*burst);
   shard(u+d*cos(a),v+d*sin(a),a,r*(.32-.19*burst),w*.62,n%2?glow:hit);
  }
 }
 ctx.restore();
}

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
// Work in projected units. Fit the occupied coast, including the wall lip,
// without counting a rectangular sheet of unreachable tiles behind it.
let tilt=.787,footprints,actorsAt=[];
function bounds(angle,vertical,map){
 const key=angle+'/'+vertical+'/'+map;
 let limits=footprints.get(key);
 if(!limits){
  const c=cos(angle),s=sin(angle),mat=D.maps[map];
  let l=Infinity,r=-Infinity,top=Infinity,base=-Infinity;
  for(let n=0;n<mat.length;n++)if(mat[n]!=='#'){
   const [x,z]=cell(n),u=c*x-s*z,v=s*x+c*z;
   l=min(l,u);r=max(r,u);top=min(top,v);base=max(base,v);
  }
  const u=(l+r)/2,v=(top+base)/2-.7*sqrt(1-vertical*vertical)/vertical;
  limits={x:c*u+s*v,z:c*v-s*u,width:r-l+3.6,height:(base-top+3.6)*vertical+2*sqrt(1-vertical*vertical)};
  footprints.set(key,limits);
 }
 if(opts.mode!=='map'&&opts.mode!=='free')return {...limits,span:max(limits.width,limits.height*sw/sh)*1.014};
 // On short screens allow for the tops of the models and, in Breachwire,
 // the centre objective banner. Reuse existing letterbox space first.
 const clear=min(sh*.18,tide?14:54);
 let span=max(limits.width,limits.height*sw/(sh-clear))*1.014;
 // Where the fit is just short of two roster margins, make space for
 // them outside the action. Never change zoom on a card toggle or a cast.
 if(sw>=330&&sh>=259){
  const bands=sh>302?limits.height*sw/(sh-302):Infinity;
  const rails=limits.width*sw/(sw-234);
  const framed=min(bands,rails)*1.002;
  if(framed<=span*1.15)span=max(span,framed);
 }
 const unit=span/sw;
 const shift=max(0,clear*unit-(sh*unit-limits.height)/2);
 // Include the extra space in the pan bounds so the near edge is still
 // reachable with touch, including after a manual rotation.
 return {span,width:limits.width,height:limits.height+2*shift,
  x:limits.x-sin(angle)*shift/vertical,z:limits.z-cos(angle)*shift/vertical};
}
function camera(f,k,t){
 const overview=opts.mode==='map'||opts.mode==='free';
 // Both viewers open facing north. A 45° elevation gives height and
 // ground depth equal weight. Keep this projection for tap, drag and zoom.
 tilt=overview?Math.SQRT1_2:.787;
 az=opts.rotation*PI/4;
 const fit=bounds(az,tilt,f.map);
 let x=fit.x,z=fit.z,width=fit.span;
 let shots=D.events.filter(e=>abs(e[0]-k)<=5&&sent(f,e[1])&&sent(f,e[2])&&(e[1]<6)!==(e[2]<6));
 if(opts.mode==='follow' && sent(f,opts.id)){
  const i=opts.id,u=f.u[i],b=D.frames[min(k+1,D.frames.length-1)].u[i];
  const fade=sent(D.frames[min(k+1,D.frames.length-1)],i)?t-k:0;
  x=lerp(u[0],b[0],fade)/32;z=lerp(u[1],b[1],fade)/32;width=max(6,8*sw/sh);
  // Keep both ends of a lane attack in the shot. Keep the hero in frame
  // between swings without looking ahead into a hidden part of the lane.
  if(tide){
   width=max(9,9*sw/sh);
   const attack=tracks[i][k].lane;
   if(attack&&t-attack[0]<4&&signal(f,attack[1])&&sent(D.frames[attack[0]],i)){
    const [tx,tz]=cell(attack[1]),bias=.38*clip(4-(t-attack[0]));
    if(Math.hypot(tx-x,tz-z)<=8){x=lerp(x,tx,bias);z=lerp(z,tz,bias)}
   }
  }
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
  width=opts.mode==='fight'?max(15,12*sw/sh):tide?max(11,9.3*sw/sh):max(9,8.5*sw/sh);
  if(!tide&&f.relay[3]>=0&&opts.mode==='auto')[x,z]=cell(D.sites[f.relay[2]]);
 }else if(opts.mode==='free'&&Number.isFinite(opts.panX)){
  // Android sends the displacement in fractions of the full map viewport.
  const du=opts.panX*fit.span,dv=opts.panY*fit.span*sh/sw/tilt;
  x+=du*cos(az)+dv*sin(az);z+=-du*sin(az)+dv*cos(az);
 }else if(opts.mode==='free'&&anchor){
  x=anchor[0];z=anchor[1];width=fit.span;
 }
 width=min(fit.span,width/opts.zoom);
 if(overview){
  if(width>=fit.span-.001){x=fit.x;z=fit.z;anchor=null}
  else {
   const c=cos(az),s=sin(az),du=max(0,(fit.width-width)/2),dv=max(0,(fit.height-width*sh/sw)/2/tilt);
   const u=clip((x-fit.x)*c-(z-fit.z)*s,-du,du),v=clip((x-fit.x)*s+(z-fit.z)*c,-dv,dv);
   x=fit.x+c*u+s*v;z=fit.z-s*u+c*v;
   if(anchor){anchor[0]=x;anchor[1]=z}
  }
 }
 if(['fight','auto'].includes(opts.mode)&&camIndex===opts.mode&&abs(t-current)<2){
  const weight=1-Math.exp(-abs(t-current)*.69);
  x=lerp(cx,x,weight);z=lerp(cz,z,weight);
 }
 cx=clip(x,0,W);cz=clip(z,0,H);camIndex=opts.mode;px=sw/width;
 cam.left=-width/2;cam.right=width/2;cam.bottom=-sh/(2*px);cam.top=-cam.bottom;
 const reach=sqrt(1-tilt*tilt)*100;cam.position.set(cx+sin(az)*reach,tilt*100,cz+cos(az)*reach);cam.lookAt(cx,0,cz);
 cam.updateProjectionMatrix();cam.updateMatrixWorld();
}
// The engine moves a five-member cohort along a lane. Lay out both ranks
// along its tangent, including while stopped. Every individual attack and
// every life bar below uses the same stable replay slot and rank.
const infantry=[];
function footSize(){return max(.69,clip(min(sw,sh)*.018,6.5,10)/px)}
function ranks(p,after,mix,at=p[3]){
 const lane=D.sites[p[9]],step=p[2]?-1:1;
 const j=lane.indexOf(at);
 const [ax,az]=cell(lane[max(0,j-2)]),[bx,bz]=cell(lane[min(lane.length-1,j+2)]);
 const length=Math.hypot(bx-ax,bz-az)||1;
 const dx=(bx-ax)*step/length,dz=(bz-az)*step/length;
 let [x,z]=cell(at);
 if(after){
  const [u,v]=cell(after[3]);
  x=lerp(x,u,mix);z=lerp(z,v,mix);
 }
 return {x,z,dx,dz,size:footSize()};
}
function foot(formation,i){
 const {x,z,dx,dz,size}=formation;
 const width=(i<3?i-1:i-3.5)*size*1.14;
 const back=(i<3?.12:1.42)*size;
 return [x+dz*width-dx*back,z-dx*width-dz*back];
}
function soldiers(f,b,p,t,mix){
 const [id,,s,n,,maxHp,members]=p;
 const after=b.p.find(o=>o[0]===id);
 const march=after&&after[3]!==n;
 const rank=ranks(p,after,mix),size=rank.size,angle=Math.atan2(rank.dx,rank.dz);
 const hue=team[s];
 for(let i=0;i<5;i++)if(members[i]){
  const bow=i>2,[x,z]=foot(rank,i),life=maxHp===208?(bow?32:48):(bow?19:30);
  const hit=f.shots.some(v=>v[7]===id&&v[8]===i);
  const swing=f.shots.some(v=>v[0]===n&&v[2]===s&&v[10]===i);
  const kick=swing?sin(mix*PI):0;
  const up=march?.09*abs(sin(t*1.62+i)):0;
  joint(x,0,z,0,angle,0,size);shade(.89);
  joint(0,.025+up,kick*.08,hit?-.18*(1-mix):kick*.28);
  piece('bell',hue,0,.34,0,.75,.59,.67);
  ball(ink,0,.62,.06,.64,.55,.64);
  piece('cap',hit&&mix<.55?ivory:hue,0,.82,0,.86,.46,.81);
  block(ivory,0,.63,.35,.32,.075,.06);
  if(bow){
   piece('gem',gold,0,1.05,0,.17,.35,.21);
   bone(brass,[.38,.13,.45],[.54,.56,.68],.095);
   bone(brass,[.54,.56,.68],[.38,.96,.45],.095);
  }else{
   piece('cap',brass,0,.86,0,.39,.34,.49);
   block(hue,-.36,.35,.36,.5,.56,.19);
   block(brass,-.36,.52,.47,.44,.09,.06);
   bone(ivory,[.4,.12,.12],[.48,.94-.39*kick,.51+kick*.56],.124);
  }
  end();end();
  infantry.push({id,i,x,z,size,hue,hp:members[i],life,hit});
 }
}
function soldierHealth(){
 ctx.save();
 for(const {x,z,size,hue,hp,life,hit} of infantry){
  const [a,b]=project(x,z,size*1.12);
  const w=clip(size*px*.96,6,25),h=w>13?2.75:1.65;
  const l=Math.round(a-w/2),top=Math.round(b-size*px*.36-1.4);
  ctx.fillStyle='#0a1119de';ctx.fillRect(l-1,top-1,w+2,h+2);
  ctx.fillStyle=hit?'#ffde8e':css(hue);ctx.fillRect(l,top,max(.7,w*hp/life),h);
 }
 ctx.restore();
}
function volley(f,k,t,v){
 const [n,m,s,melee,,,hero,id,index,last,member]=v;
 if(!signal(f,n)||!signal(f,m)||hero>=0&&!sent(f,hero))return;
 const mix=t-k;
 let from=hero>=0&&actorsAt[hero]||cell(n),to=cell(m);
 if(member>=0){
  const p=f.p.find(o=>o[1]===0&&o[2]===s&&o[3]===n);
  if(p)from=foot(ranks(p,null,0),member);
 }
 if(index>=0){
  const o=infantry.find(p=>p.id===id&&p.i===index);
  if(o)to=[o.x,o.z];
  else {
   const p=f.p.find(o=>o[0]===id)||D.frames[max(0,k-1)].p.find(o=>o[0]===id);
   if(p)to=foot(ranks(p,null,0,m),index);
  }
 }
 const col=s<0?hot:team[s],heavy=hero>=0;
 const high=index>=0?footSize()*.53:.55;
 const start=heavy?modelSize()*.91:member>=0?footSize()*.6:1.14;
 const [a,b]=project(...to,high);
 ctx.save();
 if(!heavy&&index>=0)ctx.globalAlpha*=.6;
 if(melee){
  const [u,w]=project(...from,start),dir=Math.atan2(w-b,u-a);
  ctx.beginPath();ctx.strokeStyle=heavy?'#ffe5b1':css(col);ctx.lineWidth=heavy?2.45:1.15;
  const r=clip(px*(heavy?.66:.29),heavy?6:3,heavy?30:10);
  ctx.arc(a,b,r,dir-1.3+mix*.46,dir+.26+mix*1.04);ctx.stroke();
 }else beam([...from,start],[...to,high],col,heavy?2.24:1.16,.22+.78*clip(mix*1.6));
 if(index>=0&&heavy&&mix>.34){
  ctx.strokeStyle=last?'#ffd56e':'#fff9dc';ctx.lineWidth=last?2:1.25;
  const r=(last?6:3.5)*(.67+mix);
  for(let i=0;i<4;i++){
   const d=i*PI/2+.43;
   ctx.beginPath();ctx.moveTo(a+r*cos(d)*.45,b+r*sin(d)*.45);ctx.lineTo(a+r*cos(d),b+r*sin(d));ctx.stroke();
  }
 }
 ctx.restore();
}
function nature(f,b,k,t){
 infantry.length=0;
 const mix=t-k;
 for(const p of f.p){
  const [id,kind,s,n,hp,limit,members,title]=p;
  let [x,z]=cell(n);
  if(!visible(x,z)||(!signal(f,n)&&kind!==1&&kind!==2&&kind!==5&&kind!==6))continue;
  if(kind===0){
   soldiers(f,b,p,t,mix);
   continue;
  }
  if(hp<=0)continue;
  joint(x,0,z,0,0,0,kind===1||kind===6||kind===5?fortressSize(kind):1);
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
 if(f.bomb==='DROPPED'&&signal(f,f.relay[1])){
  const [x,z]=cell(f.relay[1]);
  block(ink,x,.26,z,.62,.5,.46);block(gold,x,.53,z,.53,.09,.35);ring(gold,x,z,1.2);
 }
 if(!tide)for(const [i,n] of D.sites.entries()){
  const [x,z]=cell(n);
  if(i===f.relay[2]&&(f.bomb==='PLANTED'||f.bomb==='DEFUSING')){
   block(ink,x,.28,z,.623,.548,.46);block(gold,x,.56,z,.523,.072,.32);
   ring(gold,x,z,1+.25*sin(t));
  }
 }
}
const labels=[];
function bar(x,z,y,pct,col,name,flag,shield){
 let [a,b]=project(x,z,y);
 const full=px>22,sz=clip(px*.23,10,14)*opts.font;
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
 ctx.beginPath();ctx.moveTo(lerp(x,xx,.07),lerp(y,yy,.07));ctx.lineTo(xx,yy);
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
  if(dt<0||dt>2||n<0||m<0||!sent(f,i)||!sent(f,j)||!sent(D.frames[start],i)||!sent(D.frames[start],j))continue;
  const origin=actorsAt[i]||cell(n),to=['SMOKE','FRAG','FLASH','FLAME','NOVA'].includes(kind)?cell(m):actorsAt[j]||cell(m);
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
  // A shield or a heal has no muzzle, projectile or damaging hit spark.
  // Draw a positive sign or an aegis directly above the receiving ally.
  const allied=(i<6)===(j<6);
  if(allied && (kind==='HEAL'||kind==='SHIELD')){
   const [a,b]=project(...to,1.48),r=clip(px*.163,5,15);
   ctx.lineWidth=clip(r*.29,2,4);ctx.strokeStyle=css(c);ctx.fillStyle='#122935ca';
   ctx.beginPath();
   if(kind==='HEAL')ctx.arc(a,b,r,0,tau);
   else {ctx.moveTo(a,b-r);ctx.lineTo(a+r,b-.68*r);ctx.quadraticCurveTo(a+r,b+.51*r,a,b+r);ctx.quadraticCurveTo(a-r,b+.51*r,a-r,b-.68*r);ctx.closePath()}
   ctx.fill();ctx.stroke();
   if(kind==='HEAL'){
    ctx.beginPath();ctx.moveTo(a-r*.5,b);ctx.lineTo(a+r*.5,b);ctx.moveTo(a,b-r*.5);ctx.lineTo(a,b+r*.5);ctx.stroke();
   }
   continue;
  }
  if(allied && kind!=='BOMB')continue;
  if(!allied && dt<1 && kind!=='FLAME'){
   const tracer=kind==='FIRE',tint=team[i<6?0:1];
   const [a,b]=project(...origin,.95),[x,y]=project(...to,.95);
   const angle=Math.atan2(y-b,x-a),d=Math.hypot(x-a,y-b);
   const len=min(max(px*.42,5),d*.24);
   const src=[origin[0]+(to[0]-origin[0])*.09,origin[1]+(to[1]-origin[1])*.09,.95];
   if(tracer){
    ctx.save();ctx.translate(a,b);ctx.rotate(angle);ctx.fillStyle=css(tint);
    ctx.beginPath();ctx.moveTo(len,-len*.37);ctx.lineTo(len*1.96,0);ctx.lineTo(len,len*.37);ctx.fill();ctx.restore();
   }
   // Reciprocal shots would coincide exactly. Give each direction a
   // half-stroke of clearance and a travelling tip toward the actual target.
   ctx.save();
   if(tracer){
    const offset=min(2.7,d*.06);
    ctx.translate(-sin(angle)*offset,cos(angle)*offset);
   }
   beam(src,[...to,.95],tracer?tint:c,clip(px*.047,distantView()?2.4:1.4,4)*(ult?1.4:1),tracer?clip(.57+dt*2.4):clip(dt*2+.25),grenade?px*.85:0);
   ctx.restore();
  }
  if(kind==='FIRE'&&!dmg&&!shield)continue;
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
 for(const v of f.shots)volley(f,k,t,v);
 ctx.restore();
}
// Inspect the same rig and equipment in a neutral stance. No changes to the
// replay clock, targeting, position or visibility of the battlefield.
function lineup(f,t){
 const cols=sw/sh<1.14?3:6,rows=12/cols;
 const slotW=sw/cols,slotH=sh/rows;
 px=min(slotW/2.59,(slotH-31)/2.86);
 px=max(9,px);
 const angle=.344,up=Math.sqrt(1-angle*angle);
 cam.left=-sw/px/2;cam.right=-cam.left;cam.top=sh/px/2;cam.bottom=-cam.top;
 cam.position.set(0,angle*100,up*100);cam.lookAt(0,0,0);
 cam.updateProjectionMatrix();cam.updateMatrixWorld();
 ctx.clearRect(0,0,sw,sh);
 people.begin();
 for(let i=0;i<12;i++){
  const u=f.u[i],row=Math.floor(i/cols),s=i<6?0:1;
  const sx=(i%cols+.5)*slotW,sy=(row+.5)*slotH-16+px*.923;
  const x=(sx-sw/2)/px,z=(sy-sh/2)/(px*angle);
  const a=opts.rotation*PI/4+.34;
  joint(x,0,z);
  piece('cap',0x293a42,0,-.079,0,2.08,.152,1.52);
  ring(team[s],0,0,1.78,.012);end();
  const show=[...u];show[6]=show[5]=0;
  if(opts.vision>=0&&opts.vision!==s)show[7]=0;
  figure(rigs[i],i,show,x,z,PI/2-a,t,0,0,null,0,0,1,0,1);
  ctx.textAlign='center';
  ctx.fillStyle=css(team[s]);ctx.font='bold '+clip(px*.205,11,17)+'px system-ui';
  ctx.fillText((s?'◆ ':'● ')+D.cast[i][1],sx,sy+px*.381+10,slotW-4);
  ctx.fillStyle='#b4c6cb';ctx.font='600 '+clip(px*.124,9,12)+'px system-ui';
  ctx.fillText(D.cast[i][2],sx,sy+px*.381+25,slotW-4);
 }
 people.flush();
 gfx.info.reset();gfx.autoClear=true;
 stage.background=world.background;gfx.render(stage,cam);stage.background=null;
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
 if(opts.mode==='lineup'){
  camIndex='';current=t;lineup(f,t);return;
 }
 camera(f,k,t);current=t;
 if(opts.names&&opts.details&&distantView())badges();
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
 const names=[];actorsAt.fill(null);
 for(let i=0;i<12;i++){
  const u=f.u[i],v=b.u[i],a=tracks[i][k];
  if(!sent(f,i)||!u[2]&&(t-a.death>1.7||opts.vision>=0))continue;
  const mix=(sent(b,i)&&u[2]&&v[2]&&abs(u[0]-v[0])+abs(u[1]-v[1])<=192)?t-k:0;
  const x=lerp(u[0],v[0],mix)/32,z=lerp(u[1],v[1],mix)/32;
  actorsAt[i]=[x,z];
  if(!visible(x,z,3))continue;
  const scale=modelSize();
  const yaw=u[8]*.001+wrap((v[8]-u[8])*.001)*smooth(a.act?.[0]===k?clip((mix-.58)/.42):mix);
  const run=clip((tracks[i][min(k+1,D.frames.length-1)].dist-a.dist)*1.2);
  const stride=lerp(a.dist,tracks[i][min(k+1,D.frames.length-1)].dist,mix);
  const act=a.act&&t-a.act[0]<2.2?{type:a.act[3],weight:clip(1-(t-a.act[0])*.49)}:null;
  const pain=clip(1-(t-a.hit)*.752);
  const fallen=u[2]?0:smooth(clip((t-a.death)/1.6));
  const ch=(f.bomb==='DEFUSING'&&f.relay[5]===i||f.bomb==='PLANTING'&&f.relay[0]===i)?1:0;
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
    ctx.beginPath();ctx.ellipse(x,y,sqrt(u[11])*px,sqrt(u[11])*px*tilt,0,0,tau);ctx.fillStyle='#000';ctx.fill();
   }
  });ctx.restore();
 }
 if(tide)soldierHealth();
 effects(f,t,k);labels.length=0;
 const objective=bombInfo(f);
 for(const [,u,x,z,scale] of names){
  const [a,b]=project(x,z,scale);
  labels.push([a,b,.6*px,true]);
 }
 for(const [i,u,x,z,scale,act,pain] of names){
  const side=i<6?0:1,col=team[side];
  if(opts.sight&&u[10]>=0){
   const [a,b]=project(x,z,.61),[c,d]=project(...cell(u[10]),.15);
   ctx.save();ctx.strokeStyle='#cbd6bb99';ctx.setLineDash([3,5]);
   ctx.beginPath();ctx.moveTo(a,b);ctx.lineTo(c,d);ctx.stroke();ctx.restore();
  }
  const status=objective?.id===i?objective.tag:u[5]?(tide?'BOUND':'FLASH'):u[6]?'↻':null;
  if(!cardView())bar(x,z,scale*rigs[i].h*2.15,u[2]/u[3],col,opts.names?D.cast[i][opts.characters?1:3]:'',status,u[4]);
 }
 for(const p of f.p)if(p[1]===4&&signal(f,p[3])&&p[4]>0){
  const [x,z]=cell(p[3]);if(visible(x,z,0))bar(x,z,2.07,p[4]/p[5],gold,p[7]);
 }
 overview(f,t,names);
 if(!tide)for(const [i,n] of D.sites.entries()){
  const [a,b]=project(...cell(n)),sz=clip(px*.6,12,22);
  ctx.textAlign='center';ctx.font='800 '+sz+'px system-ui';
  ctx.lineWidth=3;ctx.strokeStyle='#473929';ctx.strokeText('ABCD'[i],a,b+sz*.34);
  ctx.fillStyle='#ffe49d';ctx.fillText('ABCD'[i],a,b+sz*.34);
 }
 if(!tide)highlightBomb(f,t);
}
function highlightBomb(f,t){
 const point=bombPoint(f);
 if(point){
  const [x,y]=point;
  inset(x-9,y-9,18,17,'#261d0ceb',4);bombIcon(x,y,'#ffde87');
 }
 objectiveStrip(f,t);
}
function loadGame(data){
 D=data;W=D.width;H=D.height;tide=D.tide;
 if(!gfx){
  gfx=new T.WebGLRenderer({canvas:document.querySelector('#field'),antialias:true,alpha:false});
  gfx.info.autoReset=false;
  gfx.domElement.addEventListener('webglcontextlost',()=>{note.textContent='Graphics interrupted. Reopen 3D or switch to the map.'});
 }
 footprints=new Map();sheetKey=null;rigs=D.cast.map(design);mapKey='';stampKey=null;camIndex='';anchor=null;
 tracks=rigs.map((p,i)=>{
  let dist=0,death=-20,born=-20,hit=-20,act=null,lane=null;
  return D.frames.map((f,k)=>{
   const u=f.u[i],b=D.frames[max(0,k-1)].u[i];
   if(!u[2]&&b[2])death=k;
   if(u[2]&&!b[2])born=k;
   if(u[2]<b[2] || D.events.some(e=>e[0]===k&&e[2]===i&&(e[1]<6)!==(i<6)&&e[5]>0))hit=k;
   if(u[2]&&b[2])dist+=Math.hypot(u[0]-b[0],u[1]-b[1])/32;
   for(const v of f.shots)if(v[6]===i){
    act=[k,i,-1,v[3]?'SLASH':'ARROW'];
    if(v[7]>=0)lane=[k,v[1]];
   }
   for(const e of D.events)if(e[0]===k&&e[1]===i&&!(e[3]==='ARC'&&e[1]===e[2]&&e[5]))act=e;
   return {dist,born,death,hit,act,lane};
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
 if(!anchor)anchor=[cx,cz];
 opts.mode='free';
 anchor[0]=clip(anchor[0]-(dx*cos(az)+dz*sin(az)/tilt)/px,0,W);
 anchor[1]=clip(anchor[1]-(-dx*sin(az)+dz*cos(az)/tilt)/px,0,H);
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

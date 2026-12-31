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
 if(tide&&f.eyes?.some((key,i)=>Math.floor(i/2)===opts.vision&&key>=0&&D.sight[key].includes(n)))return true;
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
 // With the bases aligned vertically, the back rank can be on the
 // very last row. Reserve its full body plus the fixed name mount / HUD.
 // Credit the clearance already built into the coast above the last tile.
 const lift=sqrt(1-vertical*vertical),font=opts.font??1;
 const body=clip(min(sw,sh)*.056,19,31)*(opts.size??1)*(tide?2.08:1.92)*lift;
 const hud=tide?3*min(18*font,sh*.03)+Math.ceil(14*font+4):52;
 const need=body+hud+2;
 const coast=(1.8*vertical+1.7*lift)*min(sw/limits.width,max(0,sh-need)/limits.height);
 const clear=min(sh*.36,max(min(sh*.18,54),need-coast));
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
 // A diagonal opening view with a 45° elevation gives height and
 // ground depth equal weight. Keep this projection for tap, drag and zoom.
 tilt=overview?Math.SQRT1_2:.787;
 az=opts.rotation*PI/4;
 const fit=bounds(az,tilt,f.map);
 let x=fit.x,z=fit.z,width=fit.span;
 let shots=D.events.filter(e=>abs(e[0]-k)<=5&&sent(f,e[1])&&sent(f,e[2])&&(e[1]<6)!==(e[2]<6));
 if(opts.mode==='follow' && sent(f,opts.id)){
  const i=opts.id,b=D.frames[min(k+1,D.frames.length-1)];
  const path=pathFrame(f,b,k,t,i);
  x=path.x;z=path.z;width=max(6,8*sw/sh);
  // Keep both ends of a lane attack in the shot. Keep the hero in frame
  // between swings without looking ahead into a hidden part of the lane.
  if(tide){
   width=max(8,7.5*sw/sh);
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
function ranks(p,after,mix,map,at=p[3]){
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
 return {x,z,dx,dz,map,size:footSize()};
}
function foot(formation,i){
 const {x,z,dx,dz,size}=formation;
 const width=(i<3?i-1:i-3.5)*size*1.14;
 const back=(i<3?.12:1.42)*size;
 const u=dz*width-dx*back,v=-dx*width-dz*back;
 const reach=groundReach(formation.map,x,z,u,v,.16);
 return [x+u*reach,z+v*reach];
}
function soldiers(f,b,p,t,mix){
 const [id,,s,n,,maxHp,members]=p;
 const after=b.p.find(o=>o[0]===id);
 const march=after&&after[3]!==n;
 const rank=ranks(p,after,mix,D.maps[f.map]),size=rank.size,angle=Math.atan2(rank.dx,rank.dz);
 const hue=team[s];
 for(let i=0;i<5;i++)if(members[i]){
  const bow=i>2,[x,z]=foot(rank,i),life=maxHp===208?(bow?32:48):(bow?19:30);
  const hit=f.shots.some(v=>v[7]===id&&v[8]===i);
  const swing=f.shots.some(v=>v[0]===n&&v[2]===s&&v[10]===i);
  const kick=swing?sin(mix*PI):0;
  const up=march?.029*(1-cos(t*5.78+2*i)):0;
  joint(x,0,z,0,angle,0,size);shade(.89);
  joint(0,.025+up,kick*.08,hit?-.18*(1-mix):kick*.28,march?.121*sin(t*2.89+i):0);
  if(quality<3&&size*px<12){
   piece('skirt',hue,0,.356,0,.678,.546,.559);
   piece('plate',bow?hue:iron,0,.79,0,.636,.531,.652);
   band(ink,0,.696,.237,.386,.132,.125);
   if(!bow){
    enamel(hue,-.264,.392,.241,.443,.627,.194);
    bone(ivory,[.302,.34,.153],[.432,.972-.393*kick,.449+kick*.358],.106,'saber');
   }else bone(brass,[.362,.138,.348],[.368,.863,.497],.074,'quill');
  }else{
   retinue(bow,march,t,i,hit,mix,hue,kick,size);
  }
  end();end();
  infantry.push({id,i,x,z,size,hue,hp:members[i],life,hit});
 }
}
function retinue(bow,march,t,i,hit,mix,hue,kick,size){
  const bright=hit&&mix<.55?ivory:hue;
  const gait=march?sin(t*2.89+i)*.146:0;
  const detail=quality>0&&size*px>13;
  // Vanguards have a split faceplate and kite shield. The rear rank
  // carries a recurved bow and wears a folded cowl.
  if(detail)for(const side of [-1,1]){
   const up=march?max(0,-side*cos(t*2.89+i)):0;
   const boot=[side*.106,.081+.105*up,side*gait],knee=[side*.101,.252+.049*up,.048+side*gait*.5];
   bone(ink,knee,[side*.091,.419,0],.153,'greave');
   bone(iron,boot,knee,.147,'greave');
   piece('shoe',hide,...boot,.162,.145,.234,.389*up);
  }
  // A folded coat, scale mantle, and a contrasting crest read from the
  // lane camera. Rear rank wears a pointed hood and a trailing veil.
  const dark=hue===team[0]?0x1b3358:0x56283a;
  const rim=hue===team[0]?0xbde8ff:0xffd097;
  piece('fold',dark,0,.362,0,.423,.369,.354);
  piece('cuirass',bow?bright:iron,0,.501,.01,.424,.405,.348);
  piece('flute',brass,0,.387,0,.433,.056,.377);
  for(const s of [-1,1]){
   joint(.087*s,.595,-.132,-.284-.18*sin(t*.747+i),.163*s,.315*s);
   piece('pennon',bright,0,-.252,-.023,.283,.552,.104);
   if(detail)piece('pennon',rim,s*.071,-.239,-.079,.035,.461,.037);
   end();
   piece('kite',bow?bright:iron,.195*s,.551,0,.203,.292,.292,0,0,-.39*s);
   if(detail)piece('plate',brass,.188*s,.569,0,.232,.077,.305,0,0,-.39*s,steel);
  }
  piece('face',ink,0,.744,.061,.344,.343,.334);
  piece('plate',bow?dark:0x405476,0,.798,-.002,.397,.349,.445,-.21);
  piece('flute',bow?bright:brass,0,.881,.007,.381,.062,.413,.149);
  if(bow){
   piece('quill',bright,0,.971,-.059,.392,.384,.386,-.66);
   piece('quill',rim,0,.986,-.069,.117,.376,.398,-.684);
   piece('kite',brass,0,.691,-.236,.197,.334,.067,-.21);
   if(detail){
    joint(.156,.477,-.212,0,0,.381);
    piece('rod',hide,0,-.037,0,.115,.32,.115);
    for(const j of [-1,0,1])piece('fin',ivory,.044*j,.181,.025,.039,.193,.074);
    end();
   }
  }else{
   piece('plate',bright,0,.920,-.023,.361,.139,.394,-.166);
   for(const s of [-1,1]){
    piece('kite',brass,s*.108,.766,-.161,.177,.358,.105,-.23,s*-.64,s*.163,steel);
    piece('quill',rim,s*.149,.916,-.071,.091,.247,.086,-.35,0,-s*.558);
   }
   piece('kite',dark,0,.721,-.208,.171,.226,.07,-.21);
   piece('gem',rim,0,.71,-.253,.087,.134,.058);
  }
  for(const d of [-1,1]){
   piece('brow',0xffedbe,d*.077,.739,.219,.108,.035,.03,0,.23*d,d*.241,sun);
   if(detail)piece('kite',bow?bright:brass,d*.141,.741,.156,.107,.257,.114,0,.461*d,-.183*d);
  }
  if(bow){
   piece('quill',bright,0,.941,-.113,.319,.429,.258,-1.21+.06*sin(t*.72+i));
   if(detail)piece('flute',rim,0,.867,-.012,.403,.026,.432,.152);
   bone(hide,[.233,.487,0],[.315,.48,.426],.101);
   for(const d of [-1,1]){
    bone(brass,[.312,.49,.456],[.347,.495+d*.34,.333],.046,'greave');
    if(detail)bone(ivory,[.347,.495+d*.34,.333],[.28,.48,.219-.208*kick],.014);
   }
  }else{
   piece('quill',bright,0,1.012,-.047,.138,.379,.246,-.577+.12*sin(t+i));
   if(detail)piece('quill',bright,0,.981,-.16,.135,.443,.209,-1.43+.127*sin(t+i));
   enamel(gold,0,.841,.241,.063,.299,.051);
   joint(-.223,.398,.273,-.123,-.28);
   enamel(brass,0,0,0,.529,.65,.16);
   enamel(bright,0,0,.023,.454,.558,.162);
   if(detail)enamel(ivory,0,.021,.115,.137,.297,.035);
   end();
   joint(.284,.418,.146,.307+kick*1.47,0,-.248);
   bone(hide,[0,-.117,0],[0,.165,0],.078);
   band(brass,0,.127,0,.224,.051,.068);
   piece('saber',0xd2e5e2,0,.408,0,.132,.534,.068,.074,.383,0,steel);
   end();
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
  if(p)from=foot(ranks(p,null,0,D.maps[f.map]),member);
 }
 if(index>=0){
  const o=infantry.find(p=>p.id===id&&p.i===index);
  if(o)to=[o.x,o.z];
  else {
   const p=f.p.find(o=>o[0]===id)||D.frames[max(0,k-1)].p.find(o=>o[0]===id);
   if(p)to=foot(ranks(p,null,0,D.maps[f.map],m),index);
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
 if(tide)riverMotion(f,t);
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
  if(kind===3&&p[10])keeper(p[11],t);
  else if(kind===3||kind===4)wildlife(title.charCodeAt(0),title,t,kind===4);
  else garrison(kind,team[s],t);
  end();
 }
 for(const [n,face,hp,,owner,carried] of f.walls){
  if(hp<=0||carried||owner>=0&&!sent(f,owner))continue;
  const [x,z]=cell(n),[xx,zz]=cell(face);
  if(!visible(x,z))continue;
  joint(x,0,z,0,Math.atan2(xx-x,zz-z));
  fieldShield(owner<0?gold:team[owner<6?0:1]);end();
 }
 for(let i=0;i<f.wards.length;i++){
  const n=f.wards[i];if(!wardVisible(f,i))continue;
  const [x,z]=cell(n);if(!visible(x,z))continue;
  joint(x,0,z,0,0,0,1.57);
  piece('rod',brass,0,.295,0,.119,.58,.118);
  const colour=team[Math.floor(i/2)];
  piece('flute',iron,0,.473,0,.198,.237,.194);
  piece('gem',colour,0,.681,0,.237,.328,.241,0,t*.12,0,sun);
  for(const d of [-1,1])piece('quill',brass,.117*d,.656,0,.09,.295,.073,0,0,-.21*d);
  end();
 }
 if(f.bomb==='DROPPED'&&signal(f,f.relay[1])){
  const [x,z]=cell(f.relay[1]);
  device(x,z,t,false);
 }
 if(!tide)for(const [i,n] of D.sites.entries()){
  const [x,z]=cell(n);
  if(i===f.relay[2]&&(f.bomb==='PLANTED'||f.bomb==='DEFUSING')){
   device(x,z,t,true);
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
 const c=css(color),a0=clip(ratio-.49);
 streak(lerp(x,a,a0),lerp(y,b,a0),xx,yy,weight*1.38,c);
 spark(xx,yy,weight*3.93,c,.871);
 ctx.beginPath();ctx.arc(xx,yy,weight*1.28,0,tau);ctx.fillStyle='#fff4c9';ctx.fill();
}
function effects(f,t,k){
 ctx.save();ctx.lineCap='round';
 for(const n of f.smoke){
  const [x,z]=cell(n),[a0,b0]=project(x,z,.32);
  const haze=ctx.createRadialGradient(a0,b0,px*.48,a0,b0,px*2.1);
  haze.addColorStop(0,'#373856e6');haze.addColorStop(.67,'#77618dc0');haze.addColorStop(1,'#c694c020');
  ctx.fillStyle=haze;
  for(let i=0;i<9;i++){
   const [a,b]=project(x+sin(i*1.52+t*.14)*1.14,z+cos(i*1.52+t*.14)*1.16,.38);
   ctx.beginPath();ctx.arc(a,b,px*(1+.16*sin(t*.42+i)),0,tau);ctx.fill();
   if(i%3===0)shock(a0,b0,px*(1.52+.11*sin(i+t)),px*(1.04+.091*cos(i+t)), '#ffd7ea92',1.14,t*.21+i,t*.21+i+1.76);
  }
 }
 for(const e of D.events){
  const [start,i,j,kind,,,n,m,ult]=e,dt=t-start;
  if(dt<0||dt>(ult?3.25:2.45)||n<0||m<0||!sent(f,i)||!sent(f,j)||!sent(D.frames[start],i)||!sent(D.frames[start],j))continue;
  if((i<6)===(j<6)&&!['HEAL','SHIELD','DASH','SURGE','DRONE','SMOKE','BOMB','BREACH','ICE'].includes(kind))continue;
  const scale=modelSize(),origin=actorsAt[i]||cell(n);
  const to=['SMOKE','FRAG','FLASH','BOMB','BREACH'].includes(kind)?cell(m):actorsAt[j]||cell(m);
  const target=project(...to,scale*(kind==='FIRE'&&e[15]?contactHeight(e)/.89:kind==='FIRE'&&e[13]?1.69:.88));
  if(kind==='DRONE'){
   const [a,b]=project(...to,scale*1.54),r=clip(px*.085,3,9);
   ctx.save();ctx.globalAlpha=opts.fx*clip(1-dt*.4);
   ctx.fillStyle='#1f3345';ctx.fillRect(a-2*r,b-r*.4,r*4,r*.8);
   for(const s of [-1,1])shock(a+s*1.64*r,b-r*.45,r*.93,r*.5,'#a0c3ce',2);
   ctx.fillStyle='#ffce72';ctx.fillRect(a-2,b-2,4,4);ctx.restore();
  }else if(kind==='SMOKE'||kind==='FRAG'||kind==='FLASH'){
   const [x,y]=project(...origin,scale),mix=clip(dt*1.8);
   const xx=lerp(x,target[0],mix),yy=lerp(y,target[1],mix)-sin(PI*mix)*clip(px,13,66);
   if(mix<1){shock(xx,yy,4,4,'#242e36',3);shock(xx,yy,3,3,effectColor(kind),2)}
   else castEffect(e,t,[x,y],target);
  }else{
   const previous=D.frames[max(0,start-1)];
   const src=kind==='DASH'&&sent(previous,i)?previous.u[i].slice(0,2).map(v=>v/32):origin;
   castEffect(e,t,project(...src,scale*1.06),target);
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
 if(opts.mode!=='map')releaseTerrain();
 if(groundView()){
  camIndex='';current=t;perspective(f,b,k,t);return;
 }
 if(opts.mode==='model'||opts.mode==='pose'){camIndex='';current=t;fitting(f,t);return}
 if(opts.mode==='lineup'){
  camIndex='';current=t;lineup(f,t);return;
 }
 camera(f,k,t);current=t;
 if(opts.names&&opts.details&&distantView())badges();
 landscape(f);
 sky.intensity=f.night?1.21:1.59;
 key.intensity=f.night?1.74:2.69;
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
  const m=movement(f,b,k,t,i),{x,z,act,pain}=m;
  actorsAt[i]=[x,z];
  if(!visible(x,z,3))continue;
  const scale=modelSize();
  if(u[2]){
   // Small horizontal team footprint anchored to the actual floor.
   const base=min(1.28,scale*1.07);
   piece('halo',team[i<6?0:1],x,.045,z,base,base,base,0,0,0,groundMark);
  }
  edge=opts.rim&&px>26&&quality>0?team[i<6?0:1]:null;
  perform(rigs[i],i,u,m,scale,t,D.maps[f.map]);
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
  });
  if(tide)wardGround(f,true);
  ctx.restore();
 }
 if(tide){wardGround(f,false);jungleSigns(f);soldierHealth()}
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
  const [x,z]=cell(p[3]);if(visible(x,z,0))bar(x,z,3.19,p[4]/p[5],gold,p[7]);
 }
 overview(f,t,names);
 if(!tide)for(const [i,n] of D.sites.entries()){
  const [a,b]=project(...cell(n)),sz=clip(px*.6,12,22);
  ctx.textAlign='center';ctx.font='800 '+sz+'px system-ui';
  ctx.lineWidth=3;ctx.strokeStyle='#473929';ctx.strokeText('ABCD'[i],a,b+sz*.34);
  ctx.fillStyle='#ffe49d';ctx.fillText('ABCD'[i],a,b+sz*.34);
 }
 if(!tide){highlightBomb(f,t);shotRibbon(f,t)}
}
function highlightBomb(f,t){
 const point=bombPoint(f);
 if(point){
  const [x,y]=point;
  inset(x-9,y-9,18,17,'#261d0ceb',4);bombIcon(x,y,'#ffde87');
 }
 objectiveStrip(f,t);
}
function motionTracks(){
 return rigs.map((p,i)=>{
  let dist=0,death=-20,born=-20,hit=-20,act=null,lane=null,reload=null;
  return D.frames.map((f,k)=>{
   const u=f.u[i],b=D.frames[max(0,k-1)].u[i];
   if(!u[2]&&b[2])death=k;
   if(u[2]&&!b[2])born=k;
   if(u[2]<b[2] || D.events.some(e=>e[0]===k&&e[2]===i&&(e[1]<6)!==(i<6)&&e[5]>0))hit=k;
   if(!tide && u[6] && (k===0 || !b[6] || u[6]>b[6]))reload=[k,u[6]];
   if(u[2]&&b[2]&&abs(u[0]-b[0])+abs(u[1]-b[1])<=192)dist+=Math.hypot(u[0]-b[0],u[1]-b[1])/32;
   for(const v of f.shots)if(v[6]===i){
    act=[k,i,-1,v[3]?'SLASH':'ARROW'];
    if(v[7]>=0)lane=[k,v[1]];
   }
   for(const e of D.events)if(e[0]===k&&e[1]===i&&e[3]!=='BOMB'&&!(e[3]==='ARC'&&e[1]===e[2]&&e[5]))act=e;
   return {dist,born,death,hit,act,lane,reload};
  });
 });
}
function loadGame(data){
 clearCast();D=data;W=D.width;H=D.height;tide=D.tide;
 if(!gfx){
  gfx=new T.WebGLRenderer({canvas:document.querySelector('#field'),antialias:true,alpha:false,stencil:true});
  gfx.info.autoReset=false;
  gfx.domElement.addEventListener('webglcontextlost',()=>{note.textContent='Graphics interrupted. Reopen 3D or switch to the map.'});
 }
 footprints=new Map();sheetKey=null;rigs=D.cast.map(design);mapKey='';stampKey=null;camIndex='';anchor=null;
 tracks=motionTracks();
 note.textContent='';
 opts={mode:'auto',vision:-1,id:0,zoom:1,size:1,font:1,names:true,characters:true,fx:.87,quality:1,rotation:7,rim:true,alternate:false};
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

// Active wards reveal precisely the cells supplied by the simulation. A
// swept ward is visible to the other team but supplies no sight.
function wardVisible(f,i){
 return f.wards[i]>=0&&(opts.vision<0||opts.vision===(i>>1)||!!(f.swept&(1<<i)));
}
function wardGround(f,cutFog){
 if(!f.eyes)return;
 ctx.save();
 f.eyes.forEach((key,i)=>{
  if(key<0||!wardVisible(f,i)||opts.vision>=0&&opts.vision!==(i>>1))return;
  const tiles=D.sight[key];
  if(!tiles.length||!visible(...cell(f.wards[i]),6))return;
  const c=css(team[i>>1]);
  ctx.fillStyle=cutFog?'#000':c+'16';ctx.beginPath();
  for(const n of tiles){
   const x=n%W,z=Math.floor(n/W);
   ctx.moveTo(...project(x,z));ctx.lineTo(...project(x+1,z));
   ctx.lineTo(...project(x+1,z+1));ctx.lineTo(...project(x,z+1));ctx.closePath();
  }
  ctx.fill();
  if(!cutFog&&opts.sight){
   ctx.strokeStyle=c+'9a';ctx.lineWidth=1;ctx.beginPath();
   for(const n of tiles){
    const x=n%W,z=Math.floor(n/W);
    for(const [off,a,b,u,v] of [[-1,0,0,0,1],[1,1,0,1,1],[-W,0,0,1,0],[W,0,1,1,1]]){
     if(tiles.includes(n+off))continue;
     ctx.moveTo(...project(x+a,z+b));ctx.lineTo(...project(x+u,z+v));
    }
   }
   ctx.stroke();
  }
 });
 ctx.restore();
}
function jungleSigns(f){
 ctx.save();ctx.textAlign='center';ctx.textBaseline='middle';
 const close=px>=17;
 for(const p of f.p){
  const [,kind,,n,hp,life,,name,wait,,buff,fire]=p;
  if(kind!==3&&kind!==4)continue;
  const [x,z]=cell(n);if(!visible(x,z)||!signal(f,n))continue;
  const [a,b]=project(x,z,0);
  const pit=kind===4;
  if(!pit&&!buff){
   if(hp>0&&hp<life){
    inset(a-8,b+3,16,3,'#101914',1);
    inset(a-7,b+4,14*hp/life,1.4,'#d4dc93',.6);
   }
   continue;
  }
  if(pit&&hp)continue;
  const c=pit?'#f1cc73':fire?'#ffa050':'#70ddff';
  const y=b-(hp?max(12,px*1.55):0);
  const text=hp?(close?(fire?'Ember buff':'Tide buff'):'BUFF'):Math.ceil(wait/4)+'s';
  ctx.font='800 '+(close?11:9)+'px system-ui';
  const w=Math.ceil(ctx.measureText(text).width)+19;
  inset(a-w/2,y-7,w,14,'#101924ee',5);
  ctx.fillStyle=hp?c:'#ebdfc8';ctx.fillText(text,a+5,y+.5);
  // A three-point flame and a water drop stay distinct without colour.
  ctx.save();ctx.translate(a-w/2+7,y);ctx.fillStyle=c;ctx.beginPath();
  if(pit){ctx.moveTo(-4,-3);ctx.lineTo(-2,0);ctx.lineTo(0,-4);ctx.lineTo(2,0);ctx.lineTo(4,-3);ctx.lineTo(3,3);ctx.lineTo(-3,3)}
  else if(fire){ctx.moveTo(-4,-2);ctx.lineTo(-1,0);ctx.lineTo(0,-5);ctx.lineTo(2,-1);ctx.lineTo(4,-3);ctx.quadraticCurveTo(4,5,0,4);ctx.quadraticCurveTo(-4,4,-4,-2)}
  else {ctx.moveTo(0,-5);ctx.bezierCurveTo(-11,7,11,7,0,-5)}
  ctx.fill();ctx.restore();
  if(hp&&hp<life)inset(a-w/2+3,y+6,(w-6)*hp/life,2,c,1);
 }
 f.wards.forEach((n,i)=>{
  if(!wardVisible(f,i))return;
  const [x,z]=cell(n);if(!visible(x,z))return;
  const [a,b]=project(x,z,1.3),c=css(team[i>>1]),off=f.swept&(1<<i);
  const seconds=Math.ceil((f.life?.[i]||0)/4);
  ctx.save();ctx.translate(a,b);const r=close?10:7.8;
  ctx.fillStyle='#091728';ctx.strokeStyle=c;ctx.lineWidth=1.6;
  ctx.beginPath();ctx.arc(0,0,r,0,tau);ctx.fill();ctx.stroke();
  ctx.fillStyle=off?'#ababb3':'#ffffff';
  ctx.beginPath();ctx.moveTo(-6,0);ctx.quadraticCurveTo(0,-7.2,6,0);ctx.quadraticCurveTo(0,7.2,-6,0);ctx.fill();
  ctx.fillStyle='#0d1623';ctx.beginPath();ctx.arc(0,0,2.5,0,tau);ctx.fill();
  if(off)strokePath([[-6,6],[6,-6]],'#ff9453',2.6);
  if(close&&seconds){
   inset(-15,r+2,30,13,'#101924ed',4);ctx.fillStyle=off?'#ffb977':c;
   ctx.font='bold 10px system-ui';ctx.fillText(off?'OFF':seconds+'s',0,r+9);
  }
  ctx.restore();
 });
 ctx.restore();
}

'use strict';
// Whole-map scale lives in CSS pixels. World positions, aim, collision and all
// event timestamps remain those from the recorded chapter.
function distantView(){
 return opts.mode==='map'||opts.mode==='free'&&px<25;
}
function cardView(){
 return opts.names&&(tide||distantView()||opts.details)&&sw>=180&&sh>=130;
}
function modelSize(){
 const base=tide?.82:.89;
 const floor=clip(min(sw,sh)*.056,19,31);
 return opts.size*(distantView()?max(base,floor/px):base);
}
function fortressSize(kind){
 const base=kind===5?.74:.64;
 return distantView()?max(base,clip(min(sw,sh)*.027,9,15)/px):base;
}
const badgeSheet=document.createElement('canvas');
badgeSheet.width=256;badgeSheet.height=192;
let sheetKey=null;
function badges(){
 // One 4 x 3 sheet per draft. Render the actual rig heads in a frontal pose
 // once, so a helmet or a hood is recognisable even directly overhead.
 if(sheetKey===team[0])return;
 const camera=new T.OrthographicCamera(-2.52,2.52,1.89,-1.89,.01,20);
 camera.position.set(0,0,6);camera.lookAt(0,0,0);
 people.begin();
 for(let i=0;i<12;i++){
  const s=i<6?0:1;
  joint((i%4-1.5)*1.26,(1-Math.floor(i/4))*1.26-.088,0,.08,s?-.24:.24,0,2.44);
  piece('bell',team[s],0,-.392,-.07,.94,.28,.6);
  headpiece(rigs[i],team[s]);end();
 }
 people.flush();
 gfx.autoClear=true;
 stage.background=new T.Color(0x23323f);
 gfx.render(stage,camera);stage.background=null;
 const atlas=badgeSheet.getContext('2d');
 atlas.filter='brightness(1.24)';atlas.drawImage(gfx.domElement,0,0,256,192);
 sheetKey=team[0];
}
function badge(i,x,y,r){
 ctx.save();ctx.beginPath();ctx.arc(x,y,r,0,tau);ctx.clip();
 ctx.drawImage(badgeSheet,i%4*64,Math.floor(i/4)*64,64,64,x-r,y-r,r*2,r*2);
 ctx.restore();ctx.lineWidth=1.5;ctx.strokeStyle=css(team[i<6?0:1]);ctx.stroke();
}
const titleOf=i=>D.cast[i][opts.characters?1:3];
function latest(f,t){
 // Work backwards through the four most recent ticks. A fan-out ability is
 // one cast with several recipients. Hidden targets and expiry bookkeeping
 // must not reveal an enemy, create fake outgoing fire or replace a cast.
 const entries=new Array(12).fill(null);
 for(let n=D.events.length-1;n>=0;n--){
  const e=D.events[n],[at,i,j,kind,amount,absorbed]=e;
  if(t<at)continue;
  if(t-at>4)break;
  if(!sent(f,i)||!sent(f,j)||!sent(D.frames[at],i)||!sent(D.frames[at],j))continue;
  const aid=kind==='HEAL'||kind==='SHIELD';
  const foe=(i<6)!==(j<6);
  if(!foe&&!aid&&!['PLANT','DISARM','RELOAD','DASH','DRONE','SMOKE','FLASH','BREACH','BOMB','SURGE','ICE'].includes(kind))continue;
  const addressed=foe&&(kind==='FIRE'||amount>0||absorbed>0||['ROOT','HOOK','FLASH'].includes(kind));
  const priority=(addressed?4:aid&&i===j?0:2)+(e[8]?1:0);
  let row=entries[i];
  if(row && row.at===at && row.event[9]===e[9] && row.event[3]===kind){
   if((addressed||aid&&i!==j)&&!row.targets.includes(j))row.targets.push(j);
  }else if(!row||row.priority<priority && (row.at===at || priority===4 && row.priority===0)){
   entries[i]={at,event:e,targets:addressed||aid&&i!==j?[j]:[],aid,priority};
  }
 }
 return entries;
}
function weaponsIcon(kind,x,y,color){
 ctx.save();ctx.translate(x,y);ctx.fillStyle=color;
 const rect=(a,b,w,h)=>ctx.fillRect(a,b,w,h);
 if(kind===0){rect(0,-3,12,3);rect(1,-1,3,6)}
 else{
  rect(0,-2,4,4);rect(4,-2,kind===1?6:9,3);
  rect(9,-1,kind===3?11:kind===1?4:8,1.5);
  rect(4,0,2,4);
  if(kind===3){rect(6,-5,7,2);rect(8,-4,2,3)}
  else if(kind===4)rect(10,1,7,1.5);
  else rect(8,0,2,5);
 }
 ctx.restore();
}
function skillIcon(kind,x,y,color){
 ctx.save();ctx.translate(x+6,y);
 ctx.strokeStyle=color;ctx.lineWidth=1.65;ctx.lineJoin='round';ctx.beginPath();
 if(kind==='FLAME'){
  ctx.moveTo(-4,0);ctx.lineTo(-2,-3);ctx.lineTo(-1,0);ctx.lineTo(1,-5);
  ctx.bezierCurveTo(9,4,0,5,0,5);ctx.quadraticCurveTo(-5,4,-4,0);
 }else if(kind==='SLASH'){
  ctx.moveTo(-5,3);ctx.quadraticCurveTo(3,1,4,-5);ctx.quadraticCurveTo(4,5,-5,3);
 }else if(kind==='ROOT'){
  ctx.moveTo(0,5);ctx.lineTo(0,-5);ctx.moveTo(-4,-3);ctx.lineTo(-3,0);ctx.lineTo(0,2);ctx.lineTo(3,0);ctx.lineTo(4,-3);
 }else if(kind==='HEAL'){ctx.moveTo(0,-5);ctx.lineTo(0,5);ctx.moveTo(-5,0);ctx.lineTo(5,0)}
 else if(kind==='SHIELD'){ctx.moveTo(0,5);ctx.lineTo(-4,2);ctx.lineTo(-4,-4);ctx.lineTo(4,-4);ctx.lineTo(4,2);ctx.closePath()}
 else if(kind==='STORM'||kind==='NOVA'){
  for(let i=0;i<8;i++){const a=i*PI/4,d=i%2?2.3:5;ctx.lineTo(d*cos(a),d*sin(a))}ctx.closePath();
 }else if(kind==='DASH'||kind==='ARROW'){
  ctx.moveTo(-4,4);ctx.lineTo(4,-4);ctx.lineTo(0,-4);ctx.moveTo(4,-4);ctx.lineTo(4,0);
 }else{
  ctx.moveTo(1,-5);ctx.lineTo(-4,1);ctx.lineTo(0,1);ctx.lineTo(-1,5);ctx.lineTo(4,-1);ctx.lineTo(1,-1);ctx.closePath();
 }
 ctx.stroke();ctx.restore();
}
function inset(x,y,w,h,fill,r=5){
 ctx.fillStyle=fill;ctx.beginPath();
 if(ctx.roundRect)ctx.roundRect(x,y,w,h,r);else ctx.rect(x,y,w,h);
 ctx.fill();
}
// The camera consumes the recorded objective transition, never the outcome
// of a later frame. A planter's ID stays in the replay even after a plant.
function bombInfo(f){
 if(tide||!f.bomb)return null;
 const [carrier,drop,pad,timer,plant,cutter,cut]=f.relay;
 const phase=f.bomb,site='ABCD'[pad],clock=(timer/4).toFixed(1)+'s';
 const visible=id=>id>=0&&f.u[id][2]&&sent(f,id);
 const name=id=>opts.names?titleOf(id):'';
 const join=(...parts)=>parts.filter(Boolean).join('  ·  ');
 const info=(message,id=-1,tag='',progress=0)=>({phase,message,id,tag,progress});
 if(phase==='CARRIED'||phase==='PLANTING'){
  if(!visible(carrier))return null;
  if(phase==='PLANTING')return info(join(name(carrier),'Planting at '+site),carrier,'Planting',plant/4);
  return info(join('Bomb',name(carrier)),carrier,'Bomb');
 }
 if(phase==='DROPPED')return signal(f,drop)?info('Bomb dropped'):null;
 if(phase==='EXPLODED')return info('Bomb exploded  ·  '+site);
 if(phase==='ENDED')return info('Round over');
 if(phase==='DEFUSED')return visible(cutter)?
  info(join('Bomb defused',site,name(cutter)),cutter,'Defused',1):info('Bomb defused  ·  '+site);
 if(phase==='DEFUSING'&&visible(cutter)){
  return info(join('Defusing '+site,name(cutter),clock),cutter,'Defusing',cut/6);
 }
 return info(join('Bomb planted',site,clock));
}
function bombPoint(f){
 const n=f.bomb==='DROPPED'&&signal(f,f.relay[1])?f.relay[1]:
  f.bomb==='PLANTED'||f.bomb==='DEFUSING'?D.sites[f.relay[2]]:-1;
 if(!(n>=0))return null;
 const [x,y]=project(...cell(n),.76);
 const lift=distantView()?max(15,modelSize()*px*1.3):15;
 return [x,y-lift];
}
// The interval between two consecutive replay samples belongs to a task
// only if the same actor advances its counter at the same site.
function taskBar(f,t,info){
 if(!info||info.id<0||!['PLANTING','DEFUSING'].includes(info.phase))return null;
 const plant=info.phase==='PLANTING',counter=plant?4:6;
 const k=Math.floor(t),next=D.frames[k+1]?.relay,r=f.relay;
 const advances=next&&next[2]===r[2]&&next[plant?0:5]===info.id&&next[counter]===r[counter]+1;
 const fraction=(r[counter]+(advances?t-k:0))/counter;
 const w=Math.floor(min(sw-12,clip(sw*.75,254,348)));
 return {x:(sw-w)/2,y:6,w,h:44,fraction,plant};
}
function drawTaskBar(f,info,bar){
 const {x,y,w,h,fraction,plant}=bar;
 const color=plant?'#ffd16b':'#80edbe';
 const left=x+11,right=x+w-11,mid=sw/2;
 const label=info.phase+' '+('ABCD'[f.relay[2]]);
 const pct=min(99,Math.round(100*fraction))+'%';
 const fuse=plant?'':'Fuse '+(f.relay[3]/4).toFixed(1)+'s';
 const size=clip(w*.043,11,13);
 ctx.save();
 inset(x,y,w,h,'#0c1724f5',7);
 ctx.textBaseline='middle';ctx.textAlign='left';
 ctx.font='800 '+size+'px system-ui';
 bombIcon(left+6,y+13,color);
 ctx.fillStyle=color;
 const titleW=min(w*.33,ctx.measureText(label).width);
 ctx.fillText(label,left+19,y+14,titleW);
 ctx.textAlign='right';
 ctx.fillStyle='#fffaf3';
 ctx.fillText(pct,right,y+14,38);
 const endText=right-ctx.measureText('99%').width-10;
 ctx.font='600 '+(size-.5)+'px system-ui';
 const fuseW=min(w*.21,ctx.measureText(fuse).width);
 if(fuse){
  ctx.fillStyle='#ffcf9f';
  ctx.fillText(fuse,endText,y+14,fuseW);
 }
 const start=left+29+titleW;
 if(opts.names){
  ctx.fillStyle='#f5f6ef';ctx.textAlign='left';
  ctx.fillText(titleOf(info.id),start,y+14,max(1,endText-fuseW-7-start));
 }
 const end=left+(right-left)*fraction;
 ctx.fillStyle='#445365';ctx.fillRect(left,y+26,right-left,10);
 ctx.fillStyle=color;ctx.fillRect(left,y+26,end-left,10);
 ctx.fillStyle='#0c1724bc';ctx.fillRect(mid-1,y+26,2,10);
 ctx.fillStyle='#fff';ctx.fillRect(end-1,y+25,2,12);
 ctx.restore();
}
function objectiveStrip(f,t){
 const info=bombInfo(f);
 if(!info)return;
 const bar=taskBar(f,t,info);
 if(bar)return drawTaskBar(f,info,bar);
 const {phase,progress}=info;
 const message='R'+D.chapter+'  ·  '+info.message;
 const color=progress&&phase!=='PLANTING'?'#82e5b0':phase==='EXPLODED'?'#ff936c':'#ffda7b';
 ctx.save();
 const size=clip(sw*.027,11.5,14);
 ctx.font='750 '+size+'px system-ui';
 const w=min(sw-12,Math.ceil(ctx.measureText(message).width)+39);
 const x=(sw-w)/2;
 inset(x,6,w,26,'#0c1724f2',6);
 bombIcon(x+15,18,color);
 ctx.textAlign='left';ctx.textBaseline='middle';ctx.fillStyle=color;
 ctx.fillText(message,x+28,18,w-35);
 ctx.restore();
}
function bombIcon(x,y,color){
 ctx.save();ctx.translate(x,y);ctx.strokeStyle=color;ctx.fillStyle=color;ctx.lineWidth=1.4;
 ctx.beginPath();ctx.moveTo(-3,-4);ctx.lineTo(-3,-6);ctx.lineTo(3,-6);ctx.lineTo(3,-4);ctx.stroke();
 ctx.strokeRect(-6,-3.5,12,8.5);ctx.fillRect(-3,-1,2,3);ctx.fillRect(1,-1,2,3);ctx.restore();
}

// A compact tag sits above the model on narrow screens. The optional
// third row shows the current ability or an objective task, never both
// a stale planter and the live defuser.
function floatingCard(info,x,y,w,h){
 const {i,name,u,target,action,aid,extra,status,kind,bomb}=info;
 const side=i<6?0:1,co=css(team[side]),at=x+w/2;
 const size=clip(sw*.016,11,13)*opts.font;
 const third=bomb||extra||status;
 const lines=1+Number(!!action)+Number(!!third);
 const pitch=(h-5)/lines,top=y+pitch*.5+1;
 const room=w-8;
 ctx.save();ctx.textAlign='center';ctx.textBaseline='middle';
 inset(x,y,w,h,side?'#301e26e6':'#0a2132e6',5);
 ctx.fillStyle='#fffaf3';ctx.font='750 '+size+'px system-ui';
 if(target){
  const other=(aid?'+ ':'→ ')+target;
  const own=min(ctx.measureText(name).width,room*.49);
  const tw=min(room-own-3,ctx.measureText(other).width);
  const l=at-(own+tw+3)/2;
  ctx.textAlign='left';ctx.fillText(name,l,top,own);
  ctx.fillStyle=aid?'#85e7b1':opts.alternate?(side?'#72dce1':'#ffce79'):(side?'#80c6ff':'#ff9692');
  ctx.fillText(other,l+own+3,top,tw);ctx.textAlign='center';
 }else ctx.fillText(name,at,top,room);
 ctx.font='650 '+max(10.5,size-.6)+'px system-ui';
 if(action){
  const color=tide?(aid?'#81e3ae':kind==='SLASH'||kind==='ARROW'?'#ffd094':'#e3c1ff'):'#f3dba6';
  const icon=tide?14:21,base=top+pitch;
  const width=min(room-icon,ctx.measureText(action).width),l=at-(width+icon)/2;
  if(tide)skillIcon(kind,l,base,color);else weaponsIcon(u[7],l,base,color);
  ctx.fillStyle=color;ctx.fillText(action,l+icon+width/2,base,width);
 }
 if(third){
  const color=bomb?bomb.startsWith('Defus')?'#88efbd':'#ffdb68':extra?'#dfbbff':'#ffb796';
  const width=min(room-15,ctx.measureText(third).width);
  const y3=top+pitch*(lines-1),l=at-(width+15)/2;
  if(bomb)bombIcon(l+6,y3,color);else if(extra)skillIcon(kind,l,y3,color);
  ctx.fillStyle=color;ctx.fillText(third,at+(bomb||extra?7:0),y3,width);
 }
 ctx.fillStyle='#526472';ctx.fillRect(x+4,y+h-3,w-8,2.4);
 ctx.fillStyle=co;ctx.fillRect(x+4,y+h-3,(w-8)*u[2]/u[3],2.4);
 if(u[4]){ctx.fillStyle='#b7edff';ctx.fillRect(x+4,y+h-4.5,(w-8)*min(u[4]/60,1),1.5)}
 ctx.restore();
}

function captionData(i,u,row,seen){
 const kind=row?.event[3],skill=row?.event[9];
 const status=u[5]?(tide?'Bound':'Flashed'):u[6]?'Reloading':'';
 const target=row?.targets.map(titleOf).join(' · ')||'';
 const action=tide?skill:seen?u[12]:'';
 const extra=!tide&&kind&&!['FIRE','RELOAD','DISARM','BOMB','PLANT'].includes(kind)?skill:'';
 const result=kind==='FIRE'?(row.event[10]||(!row.event[4]?(row.event[5]?'Blocked':'Miss'):'')):'';
 return {i,u,name:titleOf(i),target,kind,aid:row?.aid,action,extra,status,result,seen};
}
function caption(info,x,y,w,h,portrait,full=true){
 const {i,u,name,target,kind,aid,action,extra,status,bomb}=info;
 const side=i<6?0:1,color=css(team[side]);
 const active=target!=='',muted=!info.seen,out=!muted&&!u[2];
 const face=portrait?min(w<130?28:33,h-8):0;
 const left=x+(face?face+10:7),room=x+w-left-5;
 const two=full&&h>=32;
 const three=two&&(!!bomb||!!extra||h>=41&&(active||status));
 const size=min(clip(sw*.016,11.3,w<150?12:14)*opts.font,three?(h-4)/3:h*.42);
 const top=y+(three?h*.21:two?h*.32:h*.53);
 ctx.save();ctx.textAlign='left';ctx.textBaseline='middle';
 if(out||muted)ctx.globalAlpha=.72;
 inset(x,y,w,h,active?(side?'#371f28':'#102a40'):'#101e29f5');
 inset(x,y+4,2.7,h-8,color,1.3);
 if(face)badge(i,x+face/2+6,y+h/2-1,face/2);
 ctx.fillStyle='#fff8ed';ctx.font='750 '+size+'px system-ui';
 const label=target&&!muted&&two;
 const separate=three&&!bomb&&!extra;
 const nameW=label&&!separate?min(ctx.measureText(name).width,room*.47):room;
 ctx.fillText(name,left,top,nameW);
 if(label){
  const l=separate?left:left+nameW+2;
  ctx.fillStyle=aid?'#85e7b1':opts.alternate?(side?'#72dce1':'#ffce79'):(side?'#80c6ff':'#ff9692');
  ctx.font='700 '+size+'px system-ui';
  ctx.fillText((aid?'+ ':'→ ')+target,l,separate?y+h*.756:top,separate?room:room-nameW-2);
 }
 if(two){
  const base=y+h*(three?.485:.706);
  const secondary=muted?'Out of sight':out?'Out':bomb||extra||info.result||status;
  const desc=muted||out?'':action||'';
  const text=desc||secondary||D.cast[i][2].toLowerCase();
  const tint=muted||out?'#b5c0c8':aid?'#8fe3b7':kind&&tide?effectColor(kind):active?'#ffe0a0':'#bdd1df';
  let offset=0;
  if(desc&&!tide){weaponsIcon(u[7],left,base,tint);offset=22}
  if(desc&&tide){skillIcon(kind,left,base,tint);offset=15}
  ctx.fillStyle=tint;ctx.font='600 '+max(10.5,size-.8)+'px system-ui';
  ctx.fillText(text,left+offset,base,room-offset);
  if(three&&(!label||!separate)&&secondary&&desc){
   ctx.fillStyle=bomb?'#ffdc74':'#f8cc94';
   if(bomb)bombIcon(left+6,y+h*.756,ctx.fillStyle);
   ctx.fillText(secondary,left+(bomb?17:0),y+h*.756,room-(bomb?17:0));
  }else if(secondary&&desc){
   const mark=['ONE TAP','HEADSHOT','HEAD HIT'].includes(info.result)?'⊙':['MISS','Miss'].includes(info.result)?'×':info.result==='Blocked'?'◇':status?(u[6]?'↻':'!'):'';
   if(mark&&ctx.measureText(text).width<room-offset-12){ctx.fillStyle='#ffe5ab';ctx.fillText(mark,x+w-15,base,10)}
  }
 }
 if(!muted&&!out){
  const width=w-9;
  ctx.fillStyle='#41505a';ctx.fillRect(x+5,y+h-3,width,2.3);
  ctx.fillStyle=color;ctx.fillRect(x+5,y+h-3,width*clip(u[2]/u[3]),2.3);
  if(u[4]){ctx.fillStyle='#b3ecff';ctx.fillRect(x+5,y+h-5,width*min(u[4]/60,1),1.7)}
 }
 ctx.restore();
}

// Use the letterbox where possible. Otherwise lay labels out around the fight,
// avoiding actors, site markers and other tags. No simulated unit is displaced.
let overviewCards=[],overviewTags=[],lastLayout=null;
function overlap(a,b,pad=2){
 return max(0,min(a.x+a.w,b.x+b.w)+pad-max(a.x,b.x))*
        max(0,min(a.y+a.h,b.y+b.h)+pad-max(a.y,b.y));
}
function placeTag(pt,w,h,taken,side,prior,above=false){
 const [x,y]=pt;
 let best,lowest=Infinity;
 const old=prior?[prior.x+prior.w/2+x-prior.pt[0],prior.y+prior.h/2+y-prior.pt[1]]:null;
 function candidate(cx,cy){
  const c={x:clip(cx-w/2,3,sw-w-3),y:clip(cy-h/2,3,sh-h-3),w,h};
  const u=clip(x,c.x,c.x+w),v=clip(y,c.y,c.y+h);
  let cost=(x-u)**2+(y-v)**2+abs(x-c.x-w/2)*.8+
      (tide&&side===0&&cy>y||tide&&side===1&&cy<y?38:0);
  if(above)cost+=abs(cx-x)*8+abs(y-cy-34)*4+(cy>y?780:0);
  if(old)cost+=min(2000,((c.x+w/2-old[0])**2+(c.y+h/2-old[1])**2)*1.5);
  if(cost>=lowest)return;
  for(const ref of taken){
   const area=overlap(c,ref);
   if(area>0)cost+=ref.penalty?area*ref.penalty:1e6+area*140;
   if(cost>=lowest)return;
  }
  best=c;lowest=cost;
 }
 if(above)candidate(x,y-34);
 if(old)candidate(old[0],old[1]);
 for(let d=0;d<11;d++){
  const r=17+d*16;
  for(let j=0;j<16;j++){
   const a=j*PI/8;
   candidate(x+cos(a)*(r+w*.54),y+sin(a)*(r+h*.52));
  }
  if(lowest<r*r)break;
 }
 // Rare dense pile-ups need a free corner outside the radial candidates.
 if(lowest>=1e6)for(let v=h/2;v<sh;v+=10)for(let u=w/2;u<sw;u+=12)candidate(u,v);
 return best;
}
// Fixed mounting heights by roster slot. Different neighbouring roles get
// separate baselines on a small map. No per-frame collision or tracking.
const mounts=[0,0,2,1,0,1,1,0,3,0,2,2];
function plaqueLift(i){
 return distantView()?mounts[i]*min(18*opts.font,sh*.03):0;
}
function overview(f,t,names){
 const steady=lastLayout&&lastLayout.game===D&&lastLayout.size===sw+sh*10000&&lastLayout.angle===az&&
     lastLayout.scale===px&&t>lastLayout.time&&t-lastLayout.time<1.2;
 const previous=steady?overviewTags:[];
 lastLayout={game:D,size:sw+sh*10000,angle:az,scale:px,time:t};
 overviewCards=[];overviewTags=[];
 if(!cardView())return;
 const distant=distantView();
 const fit=bounds(az,tilt,f.map);
 const marginY=(sh-fit.height*px)/2, marginX=(sw-fit.width*px)/2;
 const bands=distant&&opts.details&&marginY>=151 && sw>=330;
 const rails=distant&&opts.details&&!bands&&marginX>=117&&sh>=259;
 const boxed=bands||rails;
 const rows=opts.details?latest(f,t):[],taken=[],tags=[];
 const objective=bombInfo(f);
 const meter=taskBar(f,t,objective);
 const info=f.u.map((u,i)=>captionData(i,u,rows[i],sent(f,i)));
 if(objective?.id>=0){
  const row=info[objective.id];
  row.bomb=objective.tag;
  // Offensive actions linger briefly for readability. Do not imply that
  // someone can still fire at the previous target while using the device.
  if(objective.phase!=='CARRIED'){row.target='';row.extra=''}
 }
 if(objective){
  const pos=bombPoint(f);
  if(pos)taken.push({x:pos[0]-10,y:pos[1]-10,w:20,h:20});
 }
 const compact=sw*sh<161000||min(sh,sw)<290;
 if(meter)taken.push(meter);
 else if(!tide&&objective)taken.push({x:sw/2-min(180,sw/2),y:0,w:min(360,sw),h:34});
 else if(typeof viewport==='function')taken.push({x:0,y:0,w:165,h:41});
 if(!distant&&typeof viewport==='function')taken.push({x:sw-222,y:sh-58,w:222,h:58});
 if(bands){
  // A lowered camera projects the back rank above the edge of the board.
  // Leave their heads and nameplates clear, even at the opening spawn.
  const w=min(192,(sw-10)/3),h=min(61,(marginY-(tide?47:62))/2),start=(sw-3*w)/2;
  const gap=clip(marginY-2*h-(tide?41:54),6,tide?49:48);
  for(let i=0;i<12;i++){
   const x=start+i%3*w+2,y=(i<6?marginY-2*h-gap:sh-marginY+gap)+Math.floor(i%6/3)*h;
   overviewCards.push({i,x,y,w:w-4,h:h-4,info:info[i]});
  }
 }else if(rails){
  const top=meter&&marginX>(sw-meter.w)/2?54:!tide||typeof viewport==='function'?40:0;
  const w=min(191,marginX-7),h=min(59,(sh-top-3)/6);
  for(let i=0;i<12;i++){
   const x=i<6?4:sw-w-4,y=(sh+top)/2+(i%6-3)*h+2;
   overviewCards.push({i,x,y,w,h:h-4,info:info[i]});
  }
 }
 for(const c of overviewCards)taken.push(c);
 if(!tide)for(const n of D.sites){
  const [x,y]=project(...cell(n));taken.push({x:x-11,y:y-11,w:22,h:22});
 }
 for(const [i,u,x,z,scale] of names){
  const [a,b]=project(x,z),r=clip(scale*px*.73,9,distant?36:sh*.29);
  const head=distant?project(x,z,scale*1.92)[1]:b-r*1.54;
  taken.push({x:a-r,y:head,w:r*2,h:b-head+r*.96,penalty:65});
 }
 for(const [i,u,x,z,scale] of names){
  if(tide){
   const [a,head]=project(x,z,scale*(distant?2.08:rigs[i].h*2.02)),b=head-plaqueLift(i);
   const sz=clip(sw*.016,11.5,14)*opts.font,h=Math.ceil(14*opts.font+4);
   ctx.font='750 '+sz+'px system-ui';
   const row=info[i],w=clip(ctx.measureText(row.name).width+9,34,94);
   // The baseline is tied only to this rig's resting height. Never search
   // for a free spot or move in response to other labels, actions or the HUD.
   const tag={x:a-w/2,y:b-h,w,h,i,pt:[a,b],info:row,fixed:true};
   if(a+w/2<0||a-w/2>sw||b<0||b-h>sh)continue;
   tags.push(tag);overviewTags[i]=tag;
   if(!boxed)overviewCards.push(tag);
   continue;
  }
  // Place Operative cards around the action.
  const pt=project(x,z,scale*(distant?.49:1.36));
  if(pt[0]<0||pt[1]<0||pt[0]>sw||pt[1]>sh)continue;
  const row=info[i],detailed=opts.details&&!boxed&&(!tide||row.action||row.status);
  const size=clip(sw*.016,11,13)*opts.font;
  ctx.font='bold '+size+'px system-ui';
  const width=s=>ctx.measureText(s||'').width;
  const third=row.bomb||row.extra||row.status;
  const lines=1+Number(!!row.action)+Number(!!third);
  const title=width(row.name+(detailed&&row.target?' → '+row.target:''));
  const line=detailed?max(title,width(row.action)+(tide?14:21),width(third)+15):title;
  const w=clip(Math.ceil(line)+11,36,detailed?(compact?95:min(143,sw*.32)):94);
  const h=detailed?Math.ceil((size+2)*lines+5):Math.ceil(14*opts.font+4);
  const pos=placeTag(pt,w,h,taken,i<6?0:1,previous[i],true);
  const item={...pos,i,pt,info:row,portrait:false,detailed};
  taken.push(item);tags.push(item);overviewTags[i]=item;
  if(!boxed)overviewCards.push(item);
 }
 for(const tag of tags){
  if(tag.detailed)floatingCard(tag.info,tag.x,tag.y,tag.w,tag.h);
  else nameplate(tag);
 }
 // Keep ability names out of the melee. The subject comes first when
 // following a hero. All other slots show the freshest visible casts.
 if(tide&&!boxed&&opts.details){
  const recent=tags.filter(o=>o.info.action).sort((a,b)=>{
   const score=o=>rows[o.i].at+(opts.mode==='follow'&&opts.id===o.i?5:0);
   return score(b)-score(a);
  });
  const count=min(4,Math.floor((sw-8)/119),recent.length);
  if(count){
   const width=min(159,(sw-8)/count),left=(sw-width*count)/2;
   for(let n=0;n<count;n++)caption(recent[n].info,left+n*width,sh-47,width-4,43,false);
  }
 }
 if(boxed)for(const c of overviewCards)caption(c.info,c.x,c.y,c.w,c.h,true);
}

// Leave the terrain visible through the names. A short, team-coloured
// health line follows the text when a crowded fight pushes a label aside.
function nameplate({info,x,y,w,h}){
 const {i,u,name}=info,mid=x+w/2;
 const len=min(w-3,49),left=Math.round(mid-len/2),base=Math.round(y+h-3);
 ctx.save();ctx.textAlign='center';ctx.textBaseline='middle';ctx.lineJoin='round';
 ctx.font='750 '+clip(sw*.016,11.5,14)*opts.font+'px system-ui';
 ctx.lineWidth=3.4;ctx.strokeStyle='#0a1119';ctx.fillStyle='#fff8ed';
 ctx.strokeText(name,mid,y+h*.37,w-5);ctx.fillText(name,mid,y+h*.37,w-5);
 ctx.fillStyle='#07101b';ctx.fillRect(left-1,base-1,len+2,5);
 const life=len*clip(u[2]/u[3]);
 ctx.fillStyle=css(team[i<6?0:1]);ctx.fillRect(left,base,life,3);
 ctx.fillStyle='#ffffff75';ctx.fillRect(left,base,life,1);
 if(len>=31){
  ctx.fillStyle='#07101b80';
  for(let n=1;n<4;n++)ctx.fillRect(left+Math.floor(len*n*.25),base,1,3);
 }
 if(u[4]){ctx.fillStyle='#b3ecff';ctx.fillRect(left,base-1,len*min(1,u[4]/60),1.5)}
 ctx.restore();
}

// A team may see its own confirmed kills even though a casualty disappears
// from the living vision mask on that tick. Never recover hidden coordinates.
function finishingShot(f,t,follow=-1){
 for(let n=D.events.length-1;n>=0;n--){
  const e=D.events[n],age=t-e[0];
  if(age<0||age>=4.4||!e[14]||e[3]!=='FIRE')continue;
  // Detailed locations go to the shooter's lens. Keep the overview for head finishes.
  if(!['ONE TAP','HEADSHOT'].includes(e[10])&&!(follow>=0&&e[15]))continue;
  if(follow>=0&&follow!==e[1])continue;
  if(opts.vision>=0&&Math.floor(e[1]/6)!==opts.vision)continue;
  return e;
 }
 return null;
}
function shotRibbon(f,t,follow=-1){
 if(!opts.details)return;
 const e=finishingShot(f,t,follow);
 if(!e)return;
 const y=bombInfo(f)?(taskBar(f,t,bombInfo(f))?56:37):7;
 const line=opts.names?titleOf(e[1])+'  ›  '+titleOf(e[2]):e[9];
 ctx.save();ctx.textBaseline='middle';ctx.textAlign='left';
 ctx.font='bold 11px system-ui';
 const w=min(sw-12,Math.ceil(ctx.measureText(line).width)+112),x=sw-w-6;
 inset(x,y,w,24,'#0c1522ed',6);
 const c=css(team[e[1]<6?0:1]);
 inset(x+1,y+3,3,18,c,1.5);
 const a=x+15,b=y+12;
 ctx.strokeStyle=highContact(e)?'#ffce7b':'#9ce1fb';ctx.lineWidth=1.5;ctx.beginPath();ctx.arc(a,b,5,0,tau);ctx.stroke();
 ctx.fillStyle=ctx.strokeStyle;ctx.fillRect(a-1.5,b-1.5,3,3);
 ctx.fillText(e[10],x+25,b,65);ctx.fillStyle='#f6f3eb';
 ctx.fillText(line,x+96,b,max(1,w-102));ctx.restore();
}

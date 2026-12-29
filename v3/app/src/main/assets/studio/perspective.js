'use strict';
function groundView(){return !tide&&(opts.mode==='first'||opts.mode==='third')}
// The two player lenses share the recorded tile grid, poses and weapons with
// the spectator stage. The street pass keeps depth across all three scenes.
const eyes=new T.PerspectiveCamera(68,1,.045,44);
const hands=new T.Scene(),grip=new Pool(hands),gearCam=new T.PerspectiveCamera(66,1,.018,4);
hands.add(sky.clone(),key.clone(),rim.clone());
const air=new T.Fog(0xd9dbcb,9,32);
let skyMap=null,following=-1,shoulderDistance=0;
function streetSky(){
 if(skyMap)return skyMap;
 const sheet=document.createElement('canvas');sheet.width=8;sheet.height=256;
 const paint=sheet.getContext('2d'),gradient=paint.createLinearGradient(0,0,0,155);
 gradient.addColorStop(0,'#6199b2');gradient.addColorStop(.66,'#c1dbe2');gradient.addColorStop(1,'#fff1c6');
 paint.fillStyle=gradient;paint.fillRect(0,0,8,256);
 skyMap=new T.CanvasTexture(sheet);skyMap.colorSpace=T.SRGBColorSpace;
 return skyMap;
}
// Only remodel the blocked perimeter cells. Windows are inset panels and
// vents, never a new line of sight. Neighbouring bays share a roofline.
function facade(n,x,z,map,city){
 const [,stone,edge,roof,accent,theme]=city,section=Math.floor(x/5)+Math.floor(z/5)*29;
 const r=rnd(section+4),height=2.62+Math.floor(r*3)*.81;
 piece('slab',stone,x,height/2-.08,z,1,height+.16,1);
 piece('slab',edge,x,.17,z,1.035,.35,1.035);
 piece('slab',roof,x,height-.16,z,1.12,.24,1.12);
 piece('slab',accent,x,2.16,z,1.04,.09,1.04);
 for(const [offset,angle] of [[W,0],[1,PI/2],[-W,PI],[-1,-PI/2]]){
  if(!map[n+offset]||map[n+offset]==='#')continue;
  joint(x,0,z,0,angle);
  const bay=(angle===0||angle===PI?Math.floor(x):Math.floor(z))%5;
  if(bay===0){
   piece('slab',edge,0,height*.48,.54,.21,height*.96,.18);
   for(const y of [.4,1.86])piece('slab',accent,0,y,.634,.232,.21,.034);
  }else if(bay===2||bay===3){
   piece('slab',edge,0,1.53,.507,1,.734,.06);
   piece('slab',r>.65?0x527282:0x344854,0,1.52,.542,.94,.61,.02);
   piece('slab',roof,0,1.15,.559,1,.078,.14);
   piece('slab',0x9fbec2,0,1.79,.56,.9,.046,.024);
   if(theme==='bazaar')piece('slab',accent,0,2.04,.618,1,.09,.41,.24);
   else if(quality>0)for(let j=-1;j<2;j++)piece('slab',roof,j*.3,1.54,.568,.032,.63,.032);
  }else if(bay===4){
   piece('slab',edge,0,.87,.515,.71,.63,.061);
   for(let j=-2;j<=2;j++)piece('slab',roof,0,.88+j*.101,.56,.642,.046,.07,.28);
   piece('slab',0xffdd93,0,1.95,.56,.39,.077,.119,0,0,0,sun);
  }
  if(height>3&&quality){
   piece('slab',edge,0,2.68,.513,1,.64,.06);
   piece('slab',0x70949c,0,2.68,.55,.92,.53,.02);
   piece('slab',0xb6d1c8,0,2.83,.567,.91,.07,.02);
  }
  end();
 }
 if(rnd(n+3)>.93){
  piece('rod',edge,x,height+.53,z,.162,1.27,.162);
  piece('rod',accent,x,height+1.08,z,.181,.13,.181);
 }
}
function hard(map,x,z){
 return x<0||z<0||x>=W||z>=H||map[Math.floor(x)+Math.floor(z)*W]==='#';
}
function blocked(f,x,z,xx,zz,wallsOnly=false){
 const dx=xx-x,dz=zz-z,len=dx*dx+dz*dz;
 if(!wallsOnly)for(const n of f.smoke){
  const [a,b]=cell(n),u=a-x,v=b-z;
  const k=len?clip((u*dx+v*dz)/len):0;
  if((u-k*dx)**2+(v-k*dz)**2<=3.25)return true;
 }
 const steps=Math.ceil(Math.sqrt(len)*6),map=D.maps[f.map];
 for(let n=1;n<steps;n++)if(hard(map,x+dx*n/steps,z+dz*n/steps))return true;
 return false;
}
function aimCamera(f,m,third){
 const {x,z,yaw}=m,dx=cos(yaw),dz=sin(yaw),map=D.maps[f.map];
 const target=f.u[following][9];
 const range=target>=0&&sent(f,target)?clip(Math.hypot(f.u[target][0]/32-x,f.u[target][1]/32-z),1.1,18):6;
 const sway=sin(m.stride*3.1)*m.run;
 let a=x,b=z,h=1.18+.019*sway-.29*m.channel;
 shoulderDistance=0;
 if(third){
  // Retract along the shoulder boom *before* a corner clips the near plane.
  const length=sw<sh?3.24:4.04;
  let best=-Infinity;
  // A boom can be clear behind the player while a pillar still hides
  // their opponent. Test both shoulders against the actual held angle.
  for(const offset of [.81,-.81,0]){
   let d=0;
   for(let j=1;j<=40;j++){
    const u=x-j/40*(dx*length+dz*offset),v=z-j/40*(dz*length-dx*offset);
    if(hard(map,u-.16,v)||hard(map,u+.16,v)||hard(map,u,v-.16)||hard(map,u,v+.16))break;
    d=j/40;
   }
   const u=x-d*(dx*length+dz*offset),v=z-d*(dz*length-dx*offset);
   let score=d+(offset?.12:0);
   for(const width of [0,-.33,.33]){
    if(blocked(f,u,v,x+range*dx-width*dz,z+range*dz+width*dx,true))score-=width?.38:2;
   }
   if(score>best){a=u;b=v;shoulderDistance=d*length;best=score}
  }
  h=2.56+.38*clip(1-shoulderDistance/2);
 }
 const dist=third?min(range,shoulderDistance*1.75):range;
 eyes.aspect=sw/sh;eyes.fov=clip(63/Math.sqrt(eyes.aspect),51,82);
 eyes.position.set(a,h,b);eyes.lookAt(x+dx*dist,(third&&dist<range?.56:.91)-.59*m.channel,z+dz*dist);
 eyes.updateProjectionMatrix();eyes.updateMatrixWorld();
}
function screen(x,z,h){
 projected.set(x,h,z).project(eyes);
 if(projected.z< -1||projected.z>1||abs(projected.x)>1.1||abs(projected.y)>1.1)return null;
 return [(1+projected.x)*sw*.5,(1-projected.y)*sh*.5];
}
function glove(c,x,y,z,turn){
 joint(x,y,z,-.23,turn);
 block(ink,0,0,0,.136,.125,.153);
 block(c,0,.034,-.012,.146,.073,.132);
 for(let i=0;i<4;i++)block(0x333b42,-.042+i*.029,.006,.065,.027,.098,.062,.32);
 ball(0x393b41,.066,.044,0,.064,.062,.122,-.43);
 end();
}
// Camera-local weapon pass. The hands and weapon stay ahead of the near
// plane and are not scaled when zooming the spectator overview.
function heldGear(m,u,p,t){
 const kick=m.act?.type==='FIRE'?m.act.weight:0,flash=m.act?.flash||0;
 const loading=u[6]?clip(u[6]/3):0;
 const toss=m.act&&['FLASH','SMOKE','FRAG','NOVA','ROOT','DRONE','ARC'].includes(m.act.type);
 const roll=m.run*sin(m.stride*3.1)*.02;
 gearCam.aspect=sw/sh;
 gearCam.fov=clip(64/Math.sqrt(gearCam.aspect),54,85);gearCam.updateProjectionMatrix();
 grip.begin();
 const hand=p.coat,accent=p.trim;
 const x=(sw>sh?.229:.18)+roll-.064*loading,y=-.231-.011*cos(t*.44)+.026*kick+roll*.6;
 if(m.channel){
  const down=.013*sin(t*7);
  joint(0,-.151,-.543,-.43,.05,down);
  block(ink,0,0,0,.378,.222,.108);
  block(iron,0,0,.031,.363,.21,.082);
  block(0x10282b,0,.03,.076,.28,.103,.016);
  const meter=m.channel&&u[2]?bombInfo(D.frames[Math.floor(t)]):null;
  for(let n=0;n<8;n++)block(n<8*(meter?.progress||0)?0x7fc6a7:0x547879,-.112+n*.032,.031,.086,.02,.048,.01);
  for(let n=-2;n<=2;n++)block(gold,n*.058,-.063,.078,.035,.027,.021);
  for(const s of [-1,1]){
   bone(hand,[s*.22,-.32,.34],[s*.164,-.061,.086],.159,'bell');
   glove(hand,s*.165,-.035,.07+down,s*.58);
  }
  end();
 }else{
  joint(x,y,-.504+.048*kick,-.139-.109*kick-.27*loading,PI+.205,.58*loading-.087,.833);
  if(toss){
   piece('egg',0x394f50,0,.094,.143,.176,.243,.176);
   piece('rod',accent,0,.163,.143,.155,.072,.155);
   block(ink,0,.237,.143,.085,.104,.094);
  }else{
   const model=u[7],long=model>0;
   gun(model,flash*opts.fx,accent);
   const length=[.32,.57,.82,1.09,.77][model];
   // Receiver bevels, ejection port, safety, sight glass and the team's tape.
   block(hand,0,.062,.076,.158,.093,.26);
   block(ink,0,.119,.089,.111,.027,.223);
   for(const s of [-1,1]){
    block(iron,.074*s,.06,.104,.017,.049,.126);
    block(accent,.058*s,.102,.12,.016,.016,.193);
    for(let n=0;n<5;n++)block(0x202634,s*.079,.056,.146+n*.024,.013,.061,.012,.18);
   }
   if(model===1||model===4){
    // Open reflex sight, hood, aperture and front post.
    for(const s of [-1,1])block(ink,.048*s,.169,.028,.015,.096,.036);
    block(iron,0,.213,.028,.114,.02,.043);
    piece('egg',0xff7959,0,.163,.073,.014,.014,.014,0,0,0,sun);
   }
   if(long){
    for(let n=0;n<4;n++)block(0x303a44,0,.119,.3+n*.048,.084,.016,.028);
    block(team[following<6?0:1],0,.05,-.176,.167,.141,.026);
    block(0x384657,0,.088,-.185,.134,.071,.184);
    for(let n=0;n<4;n++)block(0x25313b,0,.131,-.097-.046*n,.125,.018,.024);
    for(const side of [-1,1]){
     block(accent,side*.081,.08,-.123,.01,.017,.265);
     block(ink,side*.081,.041,-.138,.012,.031,.195);
    }
    block(0x17212b,0,.061,-.298,.147,.127,.033);
    for(let j=-1;j<=1;j++)block(j===0?0x75989f:accent,j*.033,.081,-.317,.016,.029,.009);
    if(model===2||model===3){
     const z=model===2?.062:-.042;
     piece('rod',0x518c9a,0,.176,z,.085,.016,.085,PI/2);
     piece('rod',0x9ed1c9,.018,.196,z-.009,.024,.011,.024,PI/2);
    }
   }else for(const s of [-1,1])block(iron,s*.047,.141,.017,.026,.041,.04);
   if(flash>.1)piece('spike',0xfff7db,0,.05,length+.017,.1*flash,.47*flash,.103*flash,PI/2,0,0,sun);
  }
  bone(hand,[-.236,-.135,-.51],[-.058,-.104,-.03],.144,'bell');
  block(ink,-.084,-.105,-.093,.161,.143,.07);
  block(accent,-.084,-.105,-.135,.159,.144,.02);
  glove(hand,-.018,-.084,.018,-.08);
  const handZ=(u[7]===0?.118:.318)-.203*loading;
  bone(hand,[.47,-.2,-.36],[.111,-.088-.132*loading,handZ],.151,'bell');
  joint(.158,-.095-.132*loading,handZ-.09,0,-.49);
  block(ink,0,0,0,.167,.162,.091);block(accent,0,0,.042,.171,.168,.02);
  block(iron,0,.091,0,.093,.038,.091);
  end();
  glove(hand,.059,-.066-.132*loading,handZ,.24);
  end();
 }
 grip.flush();gfx.clearDepth();gfx.render(hands,gearCam);
}
function streetProps(f,t){
 for(const [n,face,hp,,owner,carried] of f.walls){
  if(hp<=0||owner>=0&&!sent(f,owner)||carried&&owner===following)continue;
  const [x,z]=cell(n),[xx,zz]=cell(face),c=owner<0?gold:team[owner<6?0:1];
  joint(x,0,z,0,Math.atan2(xx-x,zz-z));
  block(0x38404a,0,.408,0,1.04,.816,.118);block(c,0,.82,0,1.07,.114,.16);
  for(const s of [-1,1])block(iron,.375*s,.43,0,.081,.8,.16);
  end();
 }
 for(const n of f.smoke){
  const [x,z]=cell(n);
  for(let j=0;j<12;j++){
   const a=tau*j/12;
   ball(j%2?0x838f9a:0x98a3a6,x+cos(a),1+.41*sin(a*3+t*.24),z+sin(a),1.73,2.34,1.72);
  }
 }
 for(const [n,fire] of f.zones){
  const [x,z]=cell(n);
  ring(fire?hot:arcane,x,z,3.1);
  for(let j=0;j<9;j++)piece('spike',fire?hot:arcane,x+sin(j*2.4),.29,z+cos(j*2.4),.29,.64+.42*sin(t*3+j),.26,0,0,0,sun);
 }
 const n=f.bomb==='DROPPED'?f.relay[1]:['PLANTED','DEFUSING'].includes(f.bomb)?D.sites[f.relay[2]]:-1;
 if(n>=0){
  const [x,z]=cell(n);
  block(ink,x,.232,z,.526,.461,.371);
  block(gold,x,.35,z,.54,.061,.387);
  piece('egg',0xffc34a,x,.51,z,.134, .132,.131,0,0,0,sun);
  ring(gold,x,z,1+.159*sin(t*1.5));
 }
 // Actual shots, including missed rounds. Use the depth buffer for tracers
 // and contacts so shots from the next room do not draw over a solid wall.
 for(const [start,i,j,kind,dmg,shield,n,m] of D.events){
  if(['FLASH','FRAG','SMOKE','ARC','NOVA','ROOT','DRONE'].includes(kind)&&t>=start&&t-start<1.6&&
   n>=0&&m>=0&&sent(f,i)&&sent(f,j)&&sent(D.frames[start],i)&&sent(D.frames[start],j)){
   const [x,z]=cell(n),[xx,zz]=cell(m),phase=clip((t-start)*1.9);
   const color=parseInt(effectColor(kind).slice(1),16);
   if(kind==='DRONE'){
    joint(xx,1.78+.06*sin(t*4),zz,0,t*.51);
    block(iron,0,0,0,.39,.14,.18);
    for(const s of [-1,1])ring(color,s*.21,0,.24,.06);
    end();
   }else if(phase<1){
    ball(ink,lerp(x,xx,phase),1+sin(phase*PI),lerp(z,zz,phase),.156);
   }else if(kind!=='SMOKE'){
    ring(color,xx,zz,.33+2.26*(t-start-.5));
    for(let j=0;j<7;j++)piece('gem',color,xx+.44*sin(j),.29+.58*rnd(j),zz+.44*cos(j),.086,.36,.086,0,t,j,sun);
   }
  }
  const age=t-start;
  if(age<0||age>1||kind!=='FIRE'||!sent(f,i)||!sent(f,j)||!sent(D.frames[start],i)||!sent(D.frames[start],j))continue;
  const [a,b]=cell(n),[x,z]=cell(m),dist=Math.hypot(x-a,z-b);
  const near=clip(.14+age*.82),far=clip(.57+age*1.85);
  if(dist>.2&&near<far){
   const mid=(near+far)/2;
   piece('rod',0xffdc92,lerp(a,x,mid),.94,lerp(b,z,mid),.022,dist*(far-near),.022,PI/2,Math.atan2(x-a,z-b),0,sun);
  }
  if((dmg||shield)&&j!==following){
   for(let l=0;l<7;l++){
    const a=l*tau/7;
    piece('gem',shield&&!dmg?0x87dcff:0xffac56,x+cos(a)*(.29+.36*age),.96+sin(a)*(.31+.51*age),z+.17*sin(a*3),.048,.16,.037,0,0,a-PI/2,sun);
   }
  }
 }
}
function playerHud(f,t,m,id,third){
 const u=f.u[id],alive=u[2]>0,tint=css(team[id<6?0:1]);
 const task=bombInfo(f),gear=captionData(id,u,latest(f,t)[id],true);
 const dark='#0a1422eb';
 ctx.save();ctx.textAlign='center';ctx.textBaseline='middle';ctx.lineCap='round';
 for(const [i,v] of actorsAt.entries()){
  if(!v||i===id||!f.u[i][2]||!opts.names)continue;
  const pos=screen(...v,1.83*rigs[i].h);
  if(!pos||pos[0]<30||pos[0]>sw-30||pos[1]<68||pos[1]>sh-70)continue;
  const [x,y]=pos;
  ctx.font='bold '+clip(12*opts.font,10,19)+'px system-ui';
  ctx.lineWidth=3;ctx.strokeStyle='#091524';ctx.fillStyle='#fffcf2';ctx.strokeText(titleOf(i),x,y-8);ctx.fillText(titleOf(i),x,y-8);
  ctx.fillStyle='#10131b';ctx.fillRect(x-22,y+1,44,5);
  ctx.fillStyle=css(team[i<6?0:1]);ctx.fillRect(x-21,y+2,42*f.u[i][2]/f.u[i][3],3);
 }
 if(alive&&m.pain>0){
  const g=ctx.createRadialGradient(sw*.5,sh*.5,min(sw,sh)*.23,sw*.5,sh*.5,Math.hypot(sw,sh)*.52);
  g.addColorStop(0,'#e0492600');g.addColorStop(1,'#f35435be');
  ctx.save();ctx.globalAlpha=m.pain*opts.fx;ctx.fillStyle=g;ctx.fillRect(0,0,sw,sh);ctx.restore();
 }
 if(alive&&!m.channel){
  const x=sw/2,y=sh/2;
  for(let n=0;n<4;n++){
   const a=n*PI/2,gap=5+5*(m.act?.flash||0);
   const line=[[x+cos(a)*gap,y+sin(a)*gap],[x+cos(a)*(gap+7),y+sin(a)*(gap+7)]];
   strokePath(line,'#16212acb',4);strokePath(line,'#fff8e8',1.75);
  }
  const hit=D.events.find(e=>e[1]===id&&e[3]==='FIRE'&&t>=e[0]&&t-e[0]<.94&&(e[4]||e[5])&&sent(f,e[2])&&sent(D.frames[e[0]],e[2]));
  if(hit)for(const s of [-1,1])for(const j of [-1,1])
   strokePath([[x+7*s,y+7*j],[x+12*s,y+12*j]],hit[4]?'#ffad69':'#7dddfa',2.6);
 }
 const wide=sw>sh*1.55,width=min(wide?264:337,sw-16),left=wide?10:(sw-width)/2,y=sh-59;
 inset(left,y,width,51,dark,9);
 inset(left+1,y+8,3,35,tint,2);
 ctx.fillStyle='#ffffff';ctx.font='750 14px system-ui';ctx.textAlign='left';
 ctx.fillText(opts.names?titleOf(id):'HP',left+13,y+16,width*.31);
 const hpW=width*.33;
 ctx.fillStyle='#42505d';ctx.fillRect(left+13,y+31,hpW,6);
 ctx.fillStyle=tint;ctx.fillRect(left+13,y+31,hpW*u[2]/u[3],6);
 if(u[4]){ctx.fillStyle='#93ebff';ctx.fillRect(left+13,y+40,hpW*clip(u[4]/60),2)}
 ctx.fillStyle='#fff0d5';ctx.fillText(String(u[2]),left+hpW+21,y+33);
 const half=left+width*.54;
 weaponsIcon(u[7],half,y+16,'#edd79b');
 ctx.fillText(gear.action,half+26,y+16,width*.22);
 ctx.textAlign='right';ctx.fillStyle='#ffdb82';ctx.fillText(String(u[13]),left+width-11,y+16);
 ctx.textAlign='left';ctx.font='650 11px system-ui';ctx.fillStyle='#a9c4d9';
 const state=!alive?'Out · switch agent':task?.id===id?task.tag:gear.status||gear.extra||(third?'Third person':'First person');
 ctx.fillText(state,half,y+35,width*.43);
 if(!alive){
  inset(sw/2-83,sh/2-16,166,32,dark);
  ctx.textAlign='center';ctx.fillStyle='#fbe8c4';ctx.fillText('OUT  ·  SWITCH AGENT',sw/2,sh/2);
 }
 ctx.restore();objectiveStrip(f,t);
}
function perspective(f,b,k,t){
 // A player lens always has at most this team's information. Selecting the
 // other team in the host constrains the available subjects as well.
 const prior=opts.vision;
 const id=opts.id>=0&&opts.id<12&&(prior<0||Math.floor(opts.id/6)===prior)?opts.id:max(0,prior)*6;
 const side=Math.floor(id/6),third=opts.mode==='third';
 following=id;opts.vision=side;
 const m=movement(f,b,k,t,id),u=f.u[id];
 cx=m.x;cz=m.z;az=0;px=47;aimCamera(f,m,third);
 actorsAt.fill(null);overviewCards=[];overviewTags=[];lastLayout=null;
 landscape(f);
 const old=world.background;
 world.background=streetSky();world.fog=stage.fog=dynamic.fog=air;
 dynamic.background=null;
 actors.begin();streetProps(f,t);actors.flush();
 people.begin();
 for(let i=0;i<12;i++){
  if(!sent(f,i)||!f.u[i][2])continue;
  const pose=i===id?m:movement(f,b,k,t,i);
  if(i===id&&!third)continue;
  if(i!==id&&(blocked(f,m.x,m.z,pose.x,pose.z)||blocked(f,eyes.position.x,eyes.position.z,pose.x,pose.z)))continue;
  if(i!==id&&!screen(pose.x,pose.z,.87))continue;
  actorsAt[i]=[pose.x,pose.z];
  perform(rigs[i],i,f.u[i],pose,.89,t);
  if(f.walls.some(w=>w[5]&&w[4]===i&&w[2]>0)){
   joint(pose.x,0,pose.z,0,PI/2-pose.yaw);
   block(iron,.211,.608,.352,.637,.676,.11);
   block(0x88d4db,.211,.88,.422,.566,.095,.043);
   block(team[i<6?0:1],.211,.46,.412,.599,.084,.041);end();
  }
 }
 people.flush();
 gfx.info.reset();gfx.autoClear=true;gfx.render(world,eyes);
 gfx.autoClear=false;gfx.render(dynamic,eyes);gfx.render(stage,eyes);
 if(!third&&u[2])heldGear(m,u,rigs[id],t);
 world.background=old;world.fog=stage.fog=dynamic.fog=null;
 ctx.clearRect(0,0,sw,sh);
 playerHud(f,t,m,id,third);
 opts.vision=prior;
}

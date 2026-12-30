'use strict';
function groundView(){return !tide&&(opts.mode==='first'||opts.mode==='third')}
// The two player lenses share the recorded tile grid, poses and weapons with
// the spectator stage. The street pass keeps depth across all three scenes.
const eyes=new T.PerspectiveCamera(68,1,.045,44);
const hands=new T.Scene(),grip=new Pool(hands),gearCam=new T.PerspectiveCamera(66,1,.018,4);
hands.add(sky.clone(),key.clone(),rim.clone());
const air=new T.Fog(0xacc5e3,6,35);
let skyMap=null,following=-1,shoulderDistance=0;
function streetSky(){
 if(skyMap)return skyMap;
 const sheet=document.createElement('canvas');sheet.width=768;sheet.height=384;
 const paint=sheet.getContext('2d'),gradient=paint.createLinearGradient(0,0,0,220);
 gradient.addColorStop(0,'#5795c9');gradient.addColorStop(.6,'#aedff0');gradient.addColorStop(1,'#ffeaca');
 paint.fillStyle=gradient;paint.fillRect(0,0,768,384);
 // Feather the horizon and break up the rows of cumulus with
 // illuminated tops and cool, flatter bases. Baked once per WebView.
 for(let i=0;i<19;i++){
  const x=rnd(i)*810-38,y=18+rnd(i+57)*134,w=24+68*rnd(i+44);
  const wash=paint.createLinearGradient(0,y-w*.4,0,y+w*.12);
  wash.addColorStop(0,'#fffceeec');wash.addColorStop(.63,'#e7f2ffc9');wash.addColorStop(1,'#9db5cc03');
  paint.fillStyle=wash;paint.beginPath();
  for(let j=0;j<11;j++){
   const u=j/10,h=w*(.024+.17*rnd(i*11+j)*sin(PI*u));
   paint.moveTo(x+w*u,y);
   paint.ellipse(x+w*u,y-h*.56,w*(.12+.07*rnd(j)),h+.025*w,0,0,tau);
  }
  paint.fill();
 }
 skyMap=new T.CanvasTexture(sheet);skyMap.colorSpace=T.SRGBColorSpace;
 return skyMap;
}
// Harbor streets are assembled into five-tile buildings. A continuous
// plaster wash, a shadow line, then hand-built detail only on exposed bays.
function facade(n,x,z,map,city){
 const [,paint,edge,roof,accent,theme]=city,section=Math.floor(x/5)+Math.floor(z/5)*29;
 const r=rnd(section+4),height=2.87+Math.floor(r*4)*.84;
 const industrial=theme==='works'||theme==='ridge', garden=theme==='garden';
 const wood=industrial?0x353f56:garden?0x583940:0x4d3643;
 const stone=industrial?0xb6cfeb:garden?0xffc7a5:[0xfff1df,0xf4baa6,0xfbfaff,0xffdbb7][Math.floor(r*4)];
 const shutters=industrial?roof:garden?0x35736b:r>.47?0x216073:0x42627a;
 piece('slab',paintReady?stone:paint,x,height/2-.08,z,1,height+.16,1,0,0,0,plaster());
 piece('slab',edge,x,.184,z,1.028,.376,1.028);
 piece('slab',wood,x,height-.13,z,1.148,.204,1.148);
 piece('slab',roof,x,height+.034,z,1.19,.15,1.19);
 for(const [offset,angle] of [[W,0],[1,PI/2],[-W,PI],[-1,-PI/2]]){
  if(!map[n+offset]||map[n+offset]==='#')continue;
  joint(x,0,z,0,angle);
  const bay=(angle===0||angle===PI?Math.floor(x):Math.floor(z))%5;
  const near=quality&&Math.hypot(x-cx,z-cz)<17;
  piece('slab',industrial?roof:0xa5715a,0,.399,.528,1,.067,.074);
  if(bay===0){
   piece('slab',wood,.347,height*.5,.533,.177,height,.087);
   piece('slab',edge,.347,.361,.582,.242,.761,.12);
   if(near){
    piece('rod',0x51606c,.19,height*.5,.589,.089,height,.09);
    for(let j=0;j<4;j++)piece('rod',accent,.19,.557+.72*j,.59,.109,.057,.111);
   }
  }else if(bay===1||bay===2){
   // A single paired shutter below an arch or a rolling steel door.
   const sign=bay===1?-1:1;
   piece('slab',wood,0,1.095,.512,1,1.806,.036);
   piece('slab',shutters,-sign*.036,1.057,.539,.888,1.72,.04);
   piece('slab',wood,0,2.05,.618,1,.128,.389);
   if(!industrial){
    piece('slab',roof,0,2.151,.67,1,.102,.511,.316);
    piece('slab',accent,0,2.038,.885,1,.037,.044);
   }
   if(near){
    for(let j=-3;j<=3;j++)piece('slab',edge,-.036*sign,1.077+.21*j,.566,.879,.029,.037,.184);
    piece('slab',wood,.428*sign,1.06,.594,.089,1.733,.141);
    piece('slab',accent,-.382*sign,1.064,.594,.057,.261,.073);
    if(!industrial)for(let j=0;j<5;j++)piece('rod',0xbe5741,j*.2-.4,2.194,.693,.147,.543,.142,1.898);
   }
  }else if(bay===4&&near){
   // Relief sign painted in local colours. No false site markings.
   piece('slab',wood,0,1.537,.511,.71,.898,.046);
   piece('slab',shutters,0,1.539,.54,.646,.831,.024);
   piece('slab',accent,0,1.567,.556,.319,.319,.026,0,0,.785);
   piece('slab',edge,0,1.566,.57,.154,.156,.029,0,0,.785);
   for(let j=-1;j<=1;j++)piece('slab',ivory,.118*j,1.248,.559,.078,.03,.027);
  }
  if(height>3.4&&bay!==0&&r>.27){
   const y=height-.95;
   piece('slab',wood,0,y,.524,.888,1.133,.081);
   piece('slab',0x285574,0,y,.569,.734,.967,.036);
   piece('slab',0x6ca8b1,0,y+.271,.59,.735,.351,.026);
   piece('slab',wood,0,y,.606,.062,1.022,.056);
   piece('slab',roof,0,y-.556,.647,1,.138,.313);
   if(near&&!industrial){
    piece('slab',wood,0,y-.606,.749,1,.104,.49);
    piece('slab',edge,0,y-.159,.951,1,.037,.039);
    for(let k=0;k<5;k++)piece('rod',edge,k*.2-.4,y-.372,.952,.023,.451,.023);
   }
  }
  if(near){
   // Fixed eave fittings stay attached even where a facade turns
   // a corner, or the neighbouring section uses a lower roofline.
   if(bay===0||bay===4&&r<.5){
    piece('slab',wood,-.23,2.39,.568,.133,.35,.14);
    piece('slab',edge,-.23,2.49,.692,.083,.064,.36);
    piece('cap',edge,-.23,2.43,.821,.242,.108,.241);
    piece('rod',industrial?0xcbe8ef:0xffdaa1,-.23,2.303,.821,.151,.161,.15,0,0,0,sun);
    piece('rod',wood,-.23,2.21,.821,.183,.044,.18);
   }
   if(!industrial&&(garden||rnd(n+73)>.54)){
    piece('slab',0x653f34,0,height-.158,.644,.92,.301,.298);
    for(let j=0;j<4;j++){
     const u=rnd(n*4+j),x0=j*.229-.348,h=height-.122-u*.197;
     piece('rock',0x1d503e,x0,h,.732,.604,.47+u*.3,.46,.3,j);
     piece('rock',j%2?0x5e8f44:0x87aa43,x0,h+.201,.763,.429,.301,.415,.26,j);
     for(let l=0;l<3;l++){
      const x1=x0+.086*(l%2?1:-1),y=h-.056-l*(.091+u*.107);
      piece('kite',l?0x317251:0x739e3e,x1,y,.911,.24-.023*l,.43-.051*l,.159,-.49,j*.62,l%2?.52:-.52);
     }
     if(u>.4)piece('rock',garden?0xd59593:0xf5bd6b,x0,h+.084,.971,.131,.101,.109,.6,j);
    }
   }
  }
  end();
 }
 if(rnd(n+3)>.943){
  piece('rod',edge,x,height+.53,z,.082,1.27,.082);
  piece('rod',accent,x,height+1.08,z,.127,.14,.129);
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
// End-of-tick vision contains survivors. Preserve just the shooter's direct
// contact on the firing tick, at the recorded impact, even if it was lethal.
// No look-ahead, live position tracking, team-wide reveals or sight through smoke.
function lensHit(f,k,id){
 if(opts.vision>=0&&Math.floor(id/6)!==opts.vision)return null;
 const e=D.events.find(e=>e[0]===k&&e[1]===id&&e[3]==='FIRE'&&(e[4]||e[5]));
 if(!e||e[6]<0||e[7]<0||!sent(f,id)||(!e[14]&&!sent(f,e[2])))return null;
 const [a,b]=cell(e[6]),[x,z]=cell(e[7]);
 return blocked(f,a,b,x,z)?null:e;
}
// The previous replay format only supplies a head count for the burst.
// v34 keeps the final contact separate, even if an earlier pellet hit high.
const contactHeights={HEAD:1.48,CHEST:1.09,ARM:1.03,STOMACH:.81,LEG:.39};
function contactHeight(e){
 return contactHeights[e[15]]??(e[13]?1.48:.96);
}
// V3 does not distinguish left and right. Use a small lateral offset
// within the recorded cell for the near edge of an arm or leg.
function contactPoint(e){
 const p=cell(e[7]),offset=e[15]==='ARM'?.178:e[15]==='LEG'?.085:0;
 if(!offset)return p;
 const [x,z]=cell(e[6]),dx=p[0]-x,dz=p[1]-z;
 const scale=offset/max(.01,Math.hypot(dx,dz));
 return [p[0]-dz*scale,p[1]+dx*scale];
}
function highContact(e){return e[15]?e[15]==='HEAD':!!e[13]}
function aimCamera(f,m,third,hit=null,age=0){
 const {x,z,yaw}=m,dx=cos(yaw),dz=sin(yaw),map=D.maps[f.map];
 const target=f.u[following][9];
 const range=target>=0&&sent(f,target)?clip(Math.hypot(f.u[target][0]/32-x,f.u[target][1]/32-z),1.1,18):6;
 const sway=sin(m.stride*2.84)*m.run;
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
 // Use the impact height at the shot, then ease back onto the held angle.
 let atX=x+dx*dist,atY=(third&&dist<range?.56:.91)-.59*m.channel,atZ=z+dz*dist;
 if(hit&&(hit[15]||hit[13])){
  const [u,v]=contactPoint(hit),w=1-smooth(clip((age-.22)/.78));
  atX=lerp(atX,u,w);atZ=lerp(atZ,v,w);atY=lerp(atY,contactHeight(hit),w);
 }
 eyes.aspect=sw/sh;eyes.fov=clip(63/Math.sqrt(eyes.aspect),51,82);
 eyes.position.set(a,h,b);eyes.lookAt(atX,atY,atZ);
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
 band(c,0,.034,-.012,.146,.073,.132);
 for(const s of [-1,1])band(iron,s*.036,.069,0,.028,.017,.053);
 band(0x25202c,0,.051,-.061,.14,.045,.048);
 for(let i=0;i<4;i++)block(0x333b42,-.042+i*.029,.006,.065,.027,.098,.062,.32);
 ball(0x393b41,.066,.044,0,.064,.062,.122,-.43);
 end();
}
// Camera-local weapon pass. The hands and weapon stay ahead of the near
// plane and are not scaled when zooming the spectator overview.
function heldGear(m,u,p,t){
 const [kick,rise,cant]=sampleClip('kick',m.act?.type==='FIRE'?m.act.phase:0),flash=m.act?.flash||0;
 const [loading,reach,insert]=sampleClip('load',m.reload);
 const [pitch,release]=sampleClip('toss',m.act?.phase||0);
 const toss=m.act&&['FLASH','SMOKE','FRAG','NOVA','ROOT','DRONE','ARC'].includes(m.act.type);
 const roll=m.run*sin(m.stride*2.84)*.019;
 const bob=m.run*(.009*cos(m.stride*5.68)+.004*sin(m.stride*2.84));
 gearCam.aspect=sw/sh;
 gearCam.fov=clip(64/Math.sqrt(gearCam.aspect),54,85);gearCam.updateProjectionMatrix();
 grip.begin();
 const hand=0x343846,accent=p.trim;
 const x=(sw>sh?.229:.18)+roll-.05*loading+.006*cant;
 const y=-.243-.006*cos(t*.44)+.025*kick+bob-.014*m.run+.025*loading;
 if(m.channel){
  const down=.013*sin(t*7);
  joint(0,-.151,-.543,-.43,.05,down);
  band(ink,0,0,0,.396,.234,.131);
  for(const s of [-1,1]){
   band(0x3d545e,s*.168,0,.046,.064,.248,.086);
   for(let j=-2;j<=2;j++)band(ink,s*.163,j*.038,.088,.043,.023,.014);
   band(accent,s*.182,.069,.094,.016,.116,.012);
  }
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
  joint(x,y+(toss?.104*pitch:0),-.504+.047*kick-(toss?.19*release:0),
   -.139-.102*rise-.238*loading+roll,PI+.219+roll*.61,.56*loading-.071+.056*cant,.84);
  if(toss){
   piece('egg',0x394f50,0,.094,.143,.176,.243,.176);
   piece('rod',accent,0,.163,.143,.155,.072,.155);
   block(ink,0,.237,.143,.085,.104,.094);
  }else{
   gun(u[7],flash*opts.fx,accent,true,reach);
  }
  bone(hand,[-.236,-.135,-.51],[-.058,-.104,-.03],.144,'bell');
  block(ink,-.084,-.105,-.093,.161,.143,.07);
  block(accent,-.084,-.105,-.135,.159,.144,.02);
  glove(hand,-.018,-.084,.018,-.08);
  const handZ=(u[7]===0?.118:.318)-.191*reach-.081*insert;
  const lower=.267*reach+.036*insert;
  if(reach>=.15&&u[7]!==0){
   band(ink,.061,-.123-lower,handZ,.082,.201,.103);
   band(accent,.065,-.218-lower,handZ,.091,.025,.111);
  }
  bone(hand,[.47,-.2,-.36],[.111,-.088-lower,handZ],.151,'bell');
  joint(.158,-.095-lower,handZ-.09,0,-.49);
  block(ink,0,0,0,.167,.162,.091);block(accent,0,0,.042,.171,.168,.02);
  block(iron,0,.091,0,.093,.038,.091);
  end();
  glove(hand,.059,-.066-lower,handZ,.24);
  end();
 }
 grip.flush();gfx.clearDepth();gfx.render(hands,gearCam);
}
// Opaque rolling smoke keeps the replay's full obstruction radius at
// eye level. Double sided for the subject entering the cloud.
geos.mist=new T.SphereGeometry(.5,26,18);
const hazeDome=new T.ShaderMaterial({
 side:T.DoubleSide,uniforms:{tick:{value:0}},
 vertexShader:`varying vec3 ray;
 void main(){
  ray=position*2.;
  gl_Position=projectionMatrix*modelViewMatrix*instanceMatrix*vec4(position,1.);
 }`,
 fragmentShader:`uniform float tick;varying vec3 ray;
 void main(){
  vec3 p=normalize(ray);
  float v=dot(p,vec3(2.1,7.,-1.7))+tick*.27;
  float curl=sin(8.*p.x+sin(4.*p.y+tick*.2))+cos(5.*p.z+2.*p.y);
  float w=sin(v+curl*1.74);
  float lit=.32+.29*p.y+.087*w+.12*sin(v*2.+curl);
  vec3 c=mix(vec3(.019,.018,.085),vec3(.317,.245,.604),lit);
  c+=vec3(.089,.056,.191)*smoothstep(.35,.84,w);
  c+=vec3(.317,.235,.395)*smoothstep(.953,1.,w);
  c+=vec3(.189,.042,.129)*smoothstep(.8,1.,sin(v*1.92+curl*2.62));
  gl_FragColor=vec4(c,1.);
  #include <colorspace_fragment>
 }`
});
function fieldShield(c){
 band(0x263444,0,.376,0,.991,.749,.147);
 band(c,0,.754,0,1.021,.072,.158);
 for(const s of [-1,1]){
  band(iron,s*.414,.391,0,.096,.781,.212);
  for(let j=0;j<3;j++)band(c,s*.239,.269+j*.121,0,.243,.031,.16,0,s*.275);
 }
}
function device(x,z,t,planted){
 joint(x,0,z,0,.354);
 piece('plate',0x1b2531,0,.085,0,.667,.179,.533);
 piece('flute',iron,0,.259,0,.376,.39,.375);
 piece('rod',gold,0,.329,0,.389,.06,.391,0,0,0,sun);
 for(let i=0;i<4;i++){
  joint(0,0,0,0,i*PI/2);
  band(ink,0,.176,.199,.148,.337,.107);
  piece('saber',gold,0,.282,.244,.059,.323,.061,-.12,0,0,sun);end();
 }
 piece('gem',planted?0xff8756:gold,0,.509,0,.173,.232,.163,0,t,0,sun);
 ring(gold,0,0,planted?1+.159*sin(t*1.5):1.19);
 end();
}
function streetProps(f,t,hit){
 for(const [n,face,hp,,owner,carried] of f.walls){
  if(hp<=0||owner>=0&&!sent(f,owner)||carried&&owner===following)continue;
  const [x,z]=cell(n),[xx,zz]=cell(face),c=owner<0?gold:team[owner<6?0:1];
  joint(x,0,z,0,Math.atan2(xx-x,zz-z));
  fieldShield(c);
  end();
 }
 for(const n of f.smoke){
  const [x,z]=cell(n);
  hazeDome.uniforms.tick.value=t;
  piece('mist',0xffffff,x,.646,z,3.61,3.797,3.61,0,0,0,hazeDome);
 }
 for(const [n,fire] of f.zones){
  const [x,z]=cell(n);
  ring(fire?hot:arcane,x,z,3.1);
  for(let j=0;j<9;j++)piece('spike',fire?hot:arcane,x+sin(j*2.4),.29,z+cos(j*2.4),.29,.64+.42*sin(t*3+j),.26,0,0,0,sun);
 }
 const n=f.bomb==='DROPPED'?f.relay[1]:['PLANTED','DEFUSING'].includes(f.bomb)?D.sites[f.relay[2]]:-1;
 if(n>=0){
  const [x,z]=cell(n);
  device(x,z,t,f.bomb!=='DROPPED');
 }
 // Actual shots, including missed rounds. Use the depth buffer for tracers
 // and contacts so shots from the next room do not draw over a solid wall.
 for(const e of D.events){
  const [start,i,j,kind,dmg,shield,n,m]=e;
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
  const age=t-start,contact=hit&&hit[0]===start&&hit[1]===i&&hit[2]===j;
  if(age<0||age>1||kind!=='FIRE'||!sent(f,i)||!sent(D.frames[start],i))continue;
  if(!contact&&(!sent(f,j)||!sent(D.frames[start],j)))continue;
  const [a,b]=cell(n),[x,z]=contactPoint(e),dist=Math.hypot(x-a,z-b);
  const near=clip(.14+age*.82),far=clip(.57+age*1.85);
  if(dist>.2&&near<far){
   const mid=(near+far)/2;
   const rise=dmg||shield?contactHeight(e)-.94:.99;
   piece('rod',0xffdc92,lerp(a,x,mid),.94+mid*rise,lerp(b,z,mid),.022,Math.hypot(dist,rise)*(far-near),.022,Math.atan2(dist,rise),Math.atan2(x-a,z-b),0,sun);
  }
  if((dmg||shield)&&j!==following){
   const h=contactHeight(e),high=highContact(e);
   const glint=shield&&!dmg?0x87dcff:high?0xffe68c:0xffac56;
   const shards=quality===0?4:high?10:7;
   // Radial sparks face the lens at any street angle. Short trails
   // fall away from the point of impact over this single tick.
   const yaw=Math.atan2(eyes.position.x-x,eyes.position.z-z);
   joint(x,h,z,0,yaw);
   for(let l=0;l<shards;l++){
    const a=l*tau/shards+start*.77;
    const r=.18+age*(.35+.36*rnd(start*7+l));
    const len=(.16+.16*rnd(l+17))*(1-age);
    piece('gem',l%3?glint:0xfff5d6,cos(a)*r,sin(a)*r-.24*age*age,.18+.11*rnd(l),.038*(1-age),len,.035,0,0,a-PI/2,sun);
   }
   end();
  }
 }
}
function playerHud(f,t,m,id,third,hit){
 const u=f.u[id],alive=u[2]>0,tint=css(team[id<6?0:1]);
 const task=bombInfo(f),gear=captionData(id,u,latest(f,t)[id],true);
 const dark='#0a1422eb';
 ctx.save();ctx.textAlign='center';ctx.textBaseline='middle';ctx.lineCap='round';
 // A second agent behind the fallen target must not lend them a nameplate.
 const finish=hit?.[14]&&opts.names&&t-hit[0]<.76?cell(hit[7]):null;
 const label=finish&&screen(...finish,1.91*rigs[hit[2]].h);
 if(label&&label[1]>70&&label[1]<sh-70){
  ctx.font='bold '+clip(12*opts.font,10,19)+'px system-ui';
  ctx.lineWidth=3;ctx.strokeStyle='#091524';ctx.fillStyle='#ffdc89';
  const text=titleOf(hit[2])+' · Out';
  ctx.strokeText(text,label[0],label[1]);ctx.fillText(text,label[0],label[1]);
 }
 for(const [i,v] of actorsAt.entries()){
  if(!v||i===id||!f.u[i][2]||!opts.names)continue;
  const pos=screen(...v,1.83*rigs[i].h);
  if(!pos||pos[0]<30||pos[0]>sw-30||pos[1]<68||pos[1]>sh-70)continue;
  const [x,y]=pos;
  if(label&&abs(x-label[0])<89&&abs(y-label[1])<min(sh*.29,145))continue;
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
  if(hit&&t-hit[0]<.94)for(const s of [-1,1])for(const j of [-1,1])
   strokePath([[x+7*s,y+7*j],[x+12*s,y+12*j]],!hit[4]?'#7dddfa':highContact(hit)?'#ffe080':'#ffad69',2.6);
 }
 const wide=sw>sh*1.35,width=min(wide?264:337,sw-16),left=wide?10:(sw-width)/2,y=sh-59;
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
 ctx.restore();objectiveStrip(f,t);shotRibbon(f,t,id);
}
function perspective(f,b,k,t){
 // A player lens always has at most this team's information. Selecting the
 // other team in the host constrains the available subjects as well.
 const prior=opts.vision;
 const id=opts.id>=0&&opts.id<12&&(prior<0||Math.floor(opts.id/6)===prior)?opts.id:max(0,prior)*6;
 const side=Math.floor(id/6),third=opts.mode==='third';
 following=id;opts.vision=side;
 const m=movement(f,b,k,t,id),u=f.u[id];
 const hit=lensHit(f,k,id);
 cx=m.x;cz=m.z;az=0;px=47;aimCamera(f,m,third,hit,t-k);
 actorsAt.fill(null);overviewCards=[];overviewTags=[];lastLayout=null;
 landscape(f);
 const old=world.background;
 world.background=streetSky();world.fog=stage.fog=dynamic.fog=air;
 dynamic.background=null;
 actors.begin();streetProps(f,t,hit);actors.flush();
 people.begin();
 if(hit?.[14]){
  const i=hit[2],[x,z]=cell(hit[7]),age=t-k;
  if(!f.u[i][2]&&!blocked(f,eyes.position.x,eyes.position.z,x,z)&&screen(x,z,.87)){
   // One quarter second of the fall. Do not add a live label or a target.
   const pose={...movement(f,b,k,t,i),x,z,fallen:smooth(clip((age-.13)/.87))};
   perform(rigs[i],i,f.u[i],pose,.89,t);
  }
 }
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
 playerHud(f,t,m,id,third,hit);
 opts.vision=prior;
}

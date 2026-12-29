'use strict';
// Width, height, mantle, accent, head silhouette and main hand. Designs
// in the Glass Caldera test draft are assigned by hero ID, independent of side.
const profiles={
 96:[1.18,1.08,0x953e38,0xffcc75,'mane','cleaver'],
 61:[.99,1.04,0x436577,0xdfa841,'knot','pole'],
 116:[.94,.99,0x544273,0x89e0d0,'wings','sabre'],
 9:[.91,1.04,0x347262,0xe1b98c,'hood','bow'],
 52:[.83,1.03,0x28607a,0x8fd9d4,'crown','lotus'],
 47:[1.29,1.05,0x76503f,0xee973b,'horn','hammer'],
 6:[1.35,1.14,0x3a4e63,0xf0c261,'crest','tower'],
 7:[.83,.89,0x6e3442,0xe5ba93,'scarf','knives'],
 38:[.87,1.08,0x493976,0xc484dc,'spire','orb'],
 15:[.98,1,0x475e4a,0xdfb074,'brim','crossbow'],
 64:[.91,1.04,0x42706d,0xd5f7cf,'antlers','bloom'],
 107:[1.12,1,0x995834,0xf0c863,'hawk','axes']
};
const coats=[0x466658,0x53536c,0x2b5360,0x724938,0x505a4b,0x806844];
const agents={
 12:["phones",.91,1.08],61:["quiff",1.08,1.03],14:["helmet",1.2,1.09],
 9:["visor",1.18,.96],10:["braid",1.05,1.15],47:["brim",.94,1.03],
 30:["hood",.944,1.13],1:["knot",.87,.98],44:["mask",1.06,.92],
 45:["beret",1.28,1.05],52:["hawk",1.16,1.104],65:["wrap",.89,1.04]
};
const styles=['phones','wrap','beret','visor','helmet','quiff','brim','hood','hawk','mask','braid','knot'];
const types=['tower','hammer','cleaver','orb','knives','bow','lotus'];
function design(c,i){
 const [id,name,role]=c,skin=[0xb56c48,0xcc845a,0x864532,0xe3a275,0xac6037,0xf1b789][id%6];
 const hair=[0x302534,0x5e3122,0xe7bd83,0x9f4225,0x242237,0xc5b6a9][(id*5+Math.floor(id/6))%6];
 const n=['TANK','BRUISER','FIGHTER','MAGE','ASSASSIN','MARKSMAN','ENCHANTER'].indexOf(role);
 const spec=tide?heraldry[id]||profiles[id]||[n<2?1.23:.95,.95+.04*(id%5),coats[id%6],gold,styles[id%12],types[n]]:
 [1+([.03,-.12,-.04,.16,.24,-.08][id%6]),.95+.033*((id*7)%5),coats[(id+2)%6],
 [0xe3b87a,0xaaceaf,0xd29061,0x95c0ca,0xeab557,0xb3accb][id%6],styles[(id+Math.floor(id/6))%12],'gun'];
 if(!tide && agents[id]) [spec[4],spec[0],spec[1]]=agents[id];
 if(!tide && duty[id]) [spec[6],spec[0],spec[1],spec[2]]=duty[id];
 return {id,skin,hair,role,form:spec[6]||formFor(role,id),w:spec[0],h:spec[1],coat:spec[2],trim:spec[3],style:spec[4],weapon:spec[5]};
}
function crown(p,accent,detail){
 const {style:k,hair,skin,coat:c,trim:b}=p;
 const helm=['helmet','horn','crest','wings','visor','mask'].includes(k);
 // Jaw, swept brows and chin read as a face even at high camera elevations.
 ball(skin,0,0,0,.54,.57,.51);block(skin,0,-.108,.069,.415,.325,.392);
 ball(skin,0,-.09,.267,.122,.108,.089);
 if(detail)for(const s of [-1,1]){
  ball(skin,.253*s,-.034,0,.107,.14,.095);
  ball(ink,.098*s,-.022,.238,.067,.087,.039);
  block(hair,.105*s,.037,.234,.155,.045,.052,0,0,.18*s);
 }
 if(detail&&!helm){
  for(const s of [-1,1]){
   ball(ivory,s*.103,-.014,.242,.098,.074,.032);
   ball(ink,s*.098,-.009,.259,.051,.069,.022);
   ball(ivory,s*.096-.01,.008,.27,.016);
   block(hair,s*.111,.05,.236,.164,.046,.045,0,0,s*.27);
  }
  block(0x653531,0,-.146,.269,.117,.019,.017);
 }
 if(helm){
  ball(c,0,.095,-.035,.65,.57,.63);piece('cap',iron,0,.092,0,.66,.14,.66);
  piece('rod',b,0,.078,0,.665,.043,.665);
  for(const s of [-1,1])block(c,s*.251,-.064,.105,.12,.26,.27,.16);
  if(k==='visor'||k==='mask'){block(ink,0,0,.252,.51,.147,.15);block(0x82bac9,0,.02,.315,.42,.061,.04)}
  if(k==='crest'||k==='helmet'){
   block(ink,0,.151,.31,.215,.125,.106);
   if(k==='crest'){
    ball(accent,0,.384,-.1,.146,.379,.68);
    ball(b,0,.34,.034,.185,.175,.49);
   }
  }
  if(k==='horn'||k==='wings')for(const s of [-1,1]){
   bone(brass,[.23*s,.16,0],[.406*s,.228,0],.136);
   bone(k==='horn'?ivory:b,[.39*s,.22,0],[.515*s,.5,-.085],.173,'spike');
   if(k==='wings')bone(ivory,[.27*s,.16,0],[.53*s,.294,-.24],.13,'spike');
  }
 }else if(k==='hood'||k==='scarf'){
  ball(c,0,.063,-.094,.7,.73,.59);
  piece('bell',c,0,.118,-.02,.66,.202,.64,.19);
  block(c,0,-.146,.206,.493,.178,.166);
  bone(c,[0,.275,-.15],[0,.308,-.427],.264,'spike');
 }else{
  ball(hair,0,.112,-.058,.599,.425,.58);
  if(k==='hawk'||k==='mane'){
   for(let j=0;j<5;j++)ball(k==='hawk'?b:hair,0,.265+.072*sin(j*.96),.16-.115*j,.122+.035*j,.29,.214,.41);
   if(k==='mane')for(const s of [-1,1])for(let n=0;n<3;n++)ball(hair,.215*s,.17-.14*n,-.148,.235,.3,.37,-.4);
  }else if(k==='brim'||k==='spire'){
   piece('cap',c,0,.182,.008,k==='spire'?1:.842,.072,.87,-.12);
   piece('cap',c,0,.289,0,.52,.244,.53,-.13);
   piece('rod',b,0,.244,0,.523,.057,.524);
   if(k==='spire'){piece('spike',c,0,.504,-.065,.49,.49,.48,-.32);piece('gem',gold,0,.725,-.151,.12)}
  }else if(k==='beret'||k==='wrap'){
   ball(k==='beret'?0x903e34:b,.04,.224,0,.718,.261,.593,0,0,.207);
   piece('gem',gold,-.13,.185,.257,.143);
  }else{
   for(let j=-1;j<=1;j++)ball(hair,j*.142,.23,.054,.24,.235,.477,-.34,.18,.31);
   if(k==='braid'||k==='knot'){
    piece('rod',b,0,.32,-.13,.208,.12,.19);
    ball(hair,0,.426,-.15,.29);
    if(k==='braid')for(let n=0;n<4;n++)ball(hair,0,.356-n*.14,-.36,.194-n*.021);
   }
   if(k==='crown'||k==='antlers'){
    piece('bell',b,0,.234,0,.62,.139,.602);
    for(let i=-1;i<=1;i++)piece('spike',b,.217*i,.361,.159,.16,.288,.126,0,0,-.38*i);
    piece('gem',0x57c2bd,0,.287,.26,.172);
    if(k==='antlers')for(const s of [-1,1]){
     bone(ivory,[s*.219,.169,0],[s*.42,.56,-.121],.11,'cap');
     bone(ivory,[s*.32,.34,0],[s*.562,.38,.02],.11,'spike');
    }
   }
  }
 }
 if(!tide){
  for(const s of [-1,1])block(ink,s*.284,-.01,-.02,.107,.205,.18);
  if(k==='phones')piece('halo',ink,0,.04,0,.636,.804,.61,PI/2);
  if(k==='mask'||p.id%3===0)block(iron,0,-.152,.179,.344,.193,.221);
 }else if(p.w>1.08)ball(hair,0,-.23,.118,.46,.317,.34);
}
function gun(model,t,trim){
 // Muzzle is +Z. Five distinct firing rigs with optics, stock and magazine.
 const len=[.32,.57,.82,1.09,.77][model], body=model===4?hide:iron;
 block(ink,0,.023,len*.27,.137,.139,len*.74);
 block(body,0,.08,len*.27,.161,.112,len*.54);
 block(ink,0,-.046,0,.105,.227,.119,-.21);
 if(model>0){
  block(body,0,.044,-.142,.162,.181,.299);
  block(ink,0,-.086,len*.27,.105,.195,.147,-.21);
  block(trim,0,.055,len*.57,.152,.044,.198);
  piece('rod',ink,0,.035,len*.796,.086,len*.4,.086,PI/2);
  if(model===3||model===2)piece('rod',ink,0,.176,.163,.116,model===3?.397:.19,.116,PI/2);
  if(model===4)piece('rod',brass,0,-.051,len*.81,.069,len*.35,.069,PI/2);
 }
 if(t>0)piece('spike',0xffda85,0,.054,len,.24*t,.53*t,.24*t,PI/2,0,0,sun);
}
function weapon(p,s){
 const k=p.weapon,b=p.trim;
 if(k==='claw'){
  ball(0xbc5233,0,.097,0,.424,.516,.493);
  for(const d of [-1,1])bone(b,[0,.159,d*.13],[0,.55,d*.087],.228,'spike');
 }else if(k==='bow'||k==='crossbow'){
  if(k==='crossbow')joint(0,0,.15,0,0,PI/2);else joint(0,0,.03);
  for(const z of [-1,1]){
   bone(brass,[0,0,.12],[0,z*.458,-.008],.092);
   bone(b,[0,z*.458,-.008],[0,z*.56,-.228],.081,'spike');
  }
  bone(ivory,[0,-.554,-.21],[0,.554,-.21],.017);
  bone(hide,[0,0,-.28],[0,0,.424],.051);end();
 }else if(['orb','bloom','lotus','pole'].includes(k)){
  piece('rod',hide,0,.061,0,.064,1.356,.064);
  piece('bell',brass,0,.6,0,.208,.227,.208);
  if(k==='pole')piece('spike',ivory,0,.891,0,.166,.471,.09);
  else{
   ball(b,0,.85,0,.275);
   for(const z of [-1,1])piece('spike',gold,z*.136,.771,0,.126,.358,.139,0,0,-.39*z);
   if(k==='lotus')piece('halo',b,0,.854,0,.51,.51,.51,PI/2);
  }
 }else if(k==='tower'&&s<0){
  piece('bell',brass,0,0,0,.768,.112,.872,PI/2);
  piece('rod',p.coat,0,0,.06,.665,.069,.785,PI/2);
  piece('gem',gold,0,0,.135,.338,.4,.17);
 }else if(['hammer','axes','cleaver'].includes(k)){
  piece('rod',hide,0,.038,0,.093,1.012,.093);
  block(brass,0,.432,0,.243,.296,.4);
  if(k==='hammer')block(iron,0,.432,0,.379,.435,.576);
  for(const z of [-1,1])block(k==='hammer'?b:ivory,0,.422,z*.249,.147,.462,.117,0,.19);
 }else{
  block(brass,0,.168,0,.339,.078,.093);
  piece('cap',0xbcd5df,0,.424,0,.147,.463,.079);
  piece('spike',0xe7f7ff,0,.711,0,.118,.227,.074);
 }
}
// Pelvis > torso > neck and two arm chains. Feet follow distance travelled,
// so idling has breathing only. Separate shoulder yaw lets players strafe.
function figure(p,i,u,x,z,yaw,time,stride,run,action,pain,fallen,scale,channel,spawn,travel=0){
 const side=i<6?0:1,mark=team[side],w=p.w,h=p.h,b=p.trim,c=p.coat;
 const heavy=w>1.12, detail=quality>0&&scale*px>22;
 const kick=action?.weight||0,shoot=action?.type==='FIRE',throwing=!tide&&action&&!shoot&&action.type!=='RELOAD';
 const cast=tide&&p.weapon!=='bow'&&(p.weapon==='orb'||p.weapon==='lotus'||p.weapon==='bloom');
 const sweep=action?.type==='SLASH',dash=action?.type==='DASH',draw=action?.type==='ARROW';
 const magic=tide&&action&&!sweep&&!draw&&!dash;
 const release=action?.release||0;
 const swingYaw=sweep?(.92-1.93*release)*kick:draw?-.55*kick:magic?.35*kick:0;
 const recoil=shoot?kick:0;
 const reload=clip(u[6]/3),frozen=u[5]?1:0,phase=stride*(heavy?3.1:4.1)+p.id;
 const step=sin(phase)*run,breath=sin(time*.109+p.id)*.019;
 const floating=['medusa','manta'].includes(p.form);
 const hunched=['lynx','wolf','scout','climber','courier'].includes(p.form);
 const bob=(floating?.104+.067*sin(time*.393):p.form==='stag'?.166:hunched?-.083:0)+.077*run*abs(cos(phase))+breath-.21*channel-.09*frozen-.086*pain
   +(magic?.088:sweep?-.097:dash?-.11:0)*kick;
 joint(x,.024,z,0,PI/2-yaw,0,scale*spawn);shade(1.03);
 joint(0,0,0,-fallen*1.46,0,fallen*.17,w,h,w);
 joint(0,0,0,0,travel,0);
 if(!lower(p,time,phase,run,bob))for(const s of [-1,1]){
  const lift=max(0,cos(phase)*s)*.195*run;
  const hip=[s*.128,.58+bob,0],knee=[s*.176,.318+lift*.64,.057+s*step*.087+.112*channel];
  const ankle=[s*.184,.108+lift,step*s*.327];
  bone(ink,hip,knee,.225,'cap');bone(c,knee,ankle,.205,'bell');
  if(detail)block(tide?brass:iron,knee[0],knee[1],knee[2]+.046,.164,.157,.144);
  block(0x332b2a,ankle[0],ankle[1],ankle[2]+.044,.216,.19,.333,.11*run);
 }
 end();
 const drive=kick*(sweep?.23:dash?.31:magic?.115:0);
 joint(.062*step,.551+bob,(p.form==='stag'?.15:0)+drive,
   (hunched?.156:0)+.183*run+.43*channel-.31*pain-.135*recoil+.153*frozen+drive,

   (tide?-.12:-.37)+.132*step+swingYaw,.26*pain+.086*step+.19*reload+.24*swingYaw);
 signature(p,mark,time,step,kick,detail);
 if(tide){
  // Scalloped two-tone mantle with a moving hem.
  joint(0,.39,-.126,-.22-.32*run+.06*sin(time*.28));
  piece('cap',c,0,-.29,-.066,.593,.62,.168);
  for(const s of [-1,1])piece('spike',c,s*.13,-.66,-.08,.286,.215,.161,PI,0,s*.21);
  block(b,0,-.437,-.148,.468,.053,.032);end();
 }else{
  block(ink,0,.238,-.189,.421,.491,.245);
  block(c,0,.259,-.276,.304,.347,.181);
  if(detail)for(const s of [-1,1])block(hide,s*.148,.274,-.371,.046,.295,.032);
  if(detail){
   // Backpack flap, twin webbing loops and an enamel team patch. These
   // silhouettes are prominent from the over-shoulder lens.
   block(ink,0,.258,-.374,.321,.328,.077);
   block(c,0,.231,-.418,.267,.236,.043);
   block(b,0,.296,-.449,.132,.038,.023);
   for(const s of [-1,1]){
    block(hide,s*.107,.251,-.449,.031,.269,.018);
    block(iron,s*.107,.242,-.466,.056,.048,.018);
    piece('cap',mark,s*.344,.375,-.032,.357,.157,.423,0,0,s*.31);
    block(ink,s*.364,.365,-.206,.199,.103,.042,0,0,s*.29);
    block(mark,s*.367,.381,-.233,.156,.044,.028,0,0,s*.29);
    block(b,s*.34,.344,-.234,.07,.018,.022,0,0,s*.29);
   }
   block(mark,0,.135,-.451,.093,.08,.025,0,0,side?.785:0);
  }
  if(p.role==='RECON'||p.role==='UTILITY'){
   bone(iron,[.197,.309,-.213],[.269,.94,-.382],.034);ball(b,.269,.94,-.382,.083);
  }
  if(p.role==='BREACH')for(const s of [-1,1])piece('cap',brass,s*.156,.276,-.322,.138,.448,.146);
  if(p.role==='SENTINEL')block(iron,-.295,.137,-.25,.211,.451,.271);
 }
 piece('bell',c,0,.242,0,.613,.568,.408);
 block(ink,0,.057,0,.526,.119,.434);
 block(b,0,.063,.217,.128,.096,.042);
 if(detail){
  block(tide?brass:iron,0,.329,.139,.431,.322,.153);
  for(const s of [-1,1])block(tide?c:ink,s*.107,.267,.226,.162,.207,.067,0,0,s*.168);
 }
 piece('rod',mark,0,.495,0,.523,.128,.466);
 if(detail&&!tide){
  // Load-bearing straps, spare shells, signal pack and individual optics.
  if(p.style==='beret'||p.style==='phones')for(let j=-2;j<=2;j++)
   block(brass,j*.079,.303-j*.033,.228,.053,.136,.079,.04,.06,-.35);
  if(p.style==='hood'||p.style==='wrap')for(let s of [-1,1])
   piece('bell',c,.148*s,.421,-.225,.366,.276,.315);
  if(p.style==='visor'||p.style==='braid')block(c,.125,.297,-.377,.283,.387,.181);
  if(p.style==='mask')for(const s of [-1,1])piece('cap',b,s*.191,.331,-.291,.148,.461,.136);
 }
 joint(0,.768,0,-.075+.28*channel+.153*frozen, (tide?.126:.34)-.48*swingYaw-.1*step,.15*pain-.12*swingYaw,1/w,.99,1/w);
 headpiece(p,mark);end();
 for(const s of [-1,1]){
  const active=s>0||['knives','tower','axes','claw'].includes(p.weapon);
  const swing=active&&tide?kick:0;
  const shoulder=[.315*s,.402,0];
  const elbow=[s*(.407+swing*.049),.139+.19*swing,.091+.073*s*step];
  const hand=tide?[.396*s,.047+.361*swing+.215*cast+.177*channel,.205+.169*swing+.118*s*step]:
   s===1?[.113,.341+.238*reload-.063*kick,.288-.064*kick]:
   [-.092,.317-.234*reload,.501-.288*reload];
  if(tide){
   hand[2]+=.114*s*step;
   if(magic){hand[1]+=(.22+.22*abs(s))*kick;hand[2]+=.26*kick;hand[0]+=.11*s*kick}
   if(sweep&&active){hand[1]+=(.3-.45*release)*kick;hand[2]+=.28*release*kick}
   if(draw){hand[1]=lerp(hand[1],.42,kick);hand[2]+=kick*(s>0?.39:-.19)}
  }else{
   hand[1]+=.042*step*s-.28*channel;
   hand[2]+=.078*step*s-.098*recoil;
   if(throwing&&s>0){hand[1]+=.574*kick;hand[2]+=(.88*release-.34)*kick}
   elbow[1]+=.16*reload-.086*channel;
  }
  bone(c,shoulder,elbow,.213,'bell');
  ball(tide?brass:ink,...shoulder,heavy?.457:.339,.28,.369);
  ball(pain>.45?hot:mark,shoulder[0],.458,.014,heavy?.405:.316,.243,.331);
  if(heavy&&tide)piece('spike',b,.438*s,.571,.011,.125,.223,.117,0,0,-s*.5);
  bone(iron,elbow,hand,.18,'bell');ball(tide?hide:ink,...hand,.194);
  if(active){
   joint(...hand,tide?.23+(magic?-.43:sweep?2.1*release:draw?-.24:1.05)*swing:
    -.81*reload-.21*recoil+.35*channel,tide?.37*swingYaw:.37-.132*step,tide?-s*(.17+.196*run)+.55*swingYaw:.68*reload);
   if(tide){
    weapon(p,s);
    if(magic&&swing>.06)piece('gem',parseInt(effectColor(action.type).slice(1),16),0,cast?.82:.42,.24,.385*swing,.49*swing,.385*swing,0,time,0,sun);
   }else if(throwing||channel)ball(b,0,.04,0,.176);else gun(u[7],(action?.flash||0)*opts.fx,b);
   end();
  }
 }
 end();end();end();
}

// Each assembly is attached to the skeleton, in its local coordinates.
// Shape as well as shade survives the distant camera's reduced poly budget.
const heraldry={
 // Winter Shoals. Give the current draft twelve different assemblies even
 // when the draft selects multiple bruisers or fighters on the same side.
 37:[1.31,.93,0x27536c,0xe3bd67,'crest','tower','keep'],
 92:[.82,1.04,0x372c54,0x88e0d3,'scarf','knives','lynx'],
 21:[.96,1.05,0x286058,0xe8bd70,'wings','bow','falcon'],
 16:[.94,1.03,0x45757c,0xffaf91,'crown','lotus','medusa'],
 47:[1.25,.89,0xb0442b,0xf3cb82,'horn','claw','crab'],
 96:[1.1,1.09,0x774059,0xe9bb67,'mane','cleaver','wolf'],
 43:[1.12,1.06,0x82512a,0xffcd85,'hawk','axes','raider'],
 116:[.94,.99,0x544273,0x89e0d0,'wings','sabre','fan'],
 27:[.92,1.02,0x60456b,0xffbd67,'brim','crossbow','ranger'],
 118:[1.11,1.08,0x315d4d,0xe7c284,'antlers','pole','stag'],
 101:[.96,1.1,0x494b85,0x67d6d2,'spire','hammer','manta'],
 66:[1.22,1.03,0x703c2a,0xe6af66,'mane','cleaver','bear'],
 91:[.81,.91,0x36304c,0xe2a663,'scarf','knives','lynx'],
 56:[.85,1.04,0x47336b,0x84e3da,'spire','orb','manta'],
 3:[.94,1,0x325f54,0xe4bd72,'wings','bow','falcon'],
 106:[.91,1,0x397b86,0xe8ba9c,'crown','lotus','medusa'],
 35:[1.27,.85,0x8d3f25,0xfdad4e,'horn','claw','crab'],
 102:[1.02,1.07,0x365649,0xe4c58f,'antlers','pole','stag'],
 67:[.92,.98,0x3e516c,0x9ccbee,'mane','sabre','wolf'],
 110:[.96,1.12,0x8b394a,0xf8c476,'knot','sabre','fan'],
 33:[.94,1.07,0x4e4366,0xc9b483,'brim','crossbow','ranger'],
 94:[1.29,1.11,0x355764,0xe8c578,'crest','tower','keep'],
 71:[1.12,1.08,0x683b32,0xeb994a,'hawk','axes','raider']
};
const duty={
 12:['scout',.84,1.18,0x386b73],61:['courier',.95,.93,0xa05830],14:['bulwark',1.31,1.08,0x3d556d],
 9:['welder',1.15,.89,0x8f4828],10:['rigger',.91,1.14,0x433e50],47:['warden',1.03,1.06,0x685942],
 30:['ghillie',.94,1.1,0x475742],1:['climber',.81,.92,0x794b67],44:['diver',1.12,.91,0x28707a],
 45:['marshal',1.27,1.12,0x455066],52:['sapper',1.14,1.05,0x736234],65:['wraith',.87,1.12,0x89989c]
};
function formFor(role,id){
 if(!tide)return Object.values(duty)[(id*5+Math.floor(id/6))%12][0];
 const sets={BRUISER:['crab','bear','raider'],TANK:['keep','bear','crab'],MAGE:['medusa','manta','fan'],
  FIGHTER:['wolf','stag','raider','fan'],MARKSMAN:['ranger','falcon'],ENCHANTER:['medusa','manta','stag'],ASSASSIN:['lynx','wolf','fan']};
 const list=sets[role]||['raider'];return list[(id+Math.floor(id/6))%list.length];
}
function lower(p,time,phase,run,bob){
 const c=p.coat,b=p.trim,form=p.form;
 if(form==='stag'){
  // Hoof pairs move on opposite diagonals, offset along a long deer body.
  const fur=0x7a482f;
  ball(fur,0,.523+bob,-.285,.679,.64,1.31);
  piece('cap',c,0,.58,-.31,.721,.354,.793);
  for(const s of [-1,1])for(const leg of [-1,1]){
   const swing=sin(phase)*leg*s*run,z=leg*.417-.293;
   const knee=[s*.203,.258,z-.091*leg+swing*.115],foot=[s*.212,.088+max(0,cos(phase)*leg*s)*.123*run,z+swing*.239];
   bone(fur,[s*.163,.567+bob,z],knee,.189,'cap');bone(hide,knee,foot,.12);
   block(ink,...foot,.154,.131,.19);
  }
  piece('spike',ivory,0,.52,-.983,.252,.56,.165,-2.64+.19*run);return true;
 }
 if(form==='crab'){
  ball(c,0,.409,0,1.154,.689,1.02);
  for(const s of [-1,1])for(let i=-1;i<=1;i++){
   const beat=phase*1.46+i*2.1,j=[.579*s,.365+bob,.32*i];
   bone(0xb95b31,[s*.278,.279,i*.21],j,.205,'bell');
   bone(b,j,[s*.746,.054+max(0,s*sin(beat))*.138*run,.414*i+.125*cos(beat)*run],.174,'spike');
  }
  return true;
 }
 if(form==='manta'||form==='medusa'){
  const veil=form==='medusa';
  piece('cap',c,0,.5+bob,0,veil?.964:.594,.429,.608);
  for(let i=0;i<(veil?7:4);i++){
   const a=i*tau/(veil?7:4),dx=.341*sin(a),dz=.32*cos(a);
   const ty=.183+.059*sin(time*.55+i);
   bone(i%2?b:c,[dx*.71,.45+bob,dz*.71],[dx*1.37,ty,dz-run*.23],.132,'cap');
   bone(i%2?c:b,[dx*1.37,ty,dz-run*.23],[dx*1.16,ty-.117,dz-.134-run*.35],.081,'spike');
  }
  return true;
 }
 return false;
}
function signature(p,mark,time,step,kick,detail){
 const {coat:c,trim:b,form:k}=p;
 for(const s of [-1,1]){
  if(k==='manta'||k==='falcon'){
   const feather=k==='falcon';
   joint(.21*s,.437,-.19,0,s*.46,-s*(.22*sin(time*.36)+.27*kick));
   for(let j=0;j<5;j++){
    const tip=[s*(1.105-j*.127),.655-j*.244,-.258];
    bone(feather?(j%2?ivory:b):j%2?0x665697:0x65aaad,[0,.058,-.026],tip,.256,'spike',.112);
   }
   bone(brass,[0,0,0],[s*.808,.442,-.187],.109,'cap');end();
  }else if(k==='fan'){
   for(let i=0;i<4;i++){
    const a=(i+1)*.42;
    bone(i%2?0xe18e65:c,[.12*s,.218,-.21],[s*.917*sin(a),.41+.799*cos(a),-.46],.279,'bell',.085);
    if(detail)bone(b,[.12*s,.218,-.262],[s*.951*sin(a),.435+.82*cos(a),-.522],.043);
   }
  }else if(k==='keep'){
   block(0x293943,s*.346,.443,-.069,.514,.53,.658);
   piece('cap',c,s*.346,.636,-.069,.675,.252,.755);
   piece('cap',b,s*.346,.742,-.069,.54,.059,.604);
   for(let i=-1;i<=1;i++)block(c,s*.442,.831,-.087+i*.173,.14,.163,.113);
  }else if(k==='bear'||k==='wolf'){
   for(let j=0;j<4;j++)piece('spike',j%2?c:p.hair,s*(.233+.068*j),.548,-.066-j*.052,.297,.588,.324,-.43,.1,-s*(.49+j*.32));
  }else if(k==='lynx'||k==='raider'){
   joint(.199*s,.48,-.18,.6+.29*step,0,-s*.14);
   block(k==='lynx'?0xad3d4c:b,.12*s,-.325,-.095,.201,.936,.055,.282,0,s*.14);end();
  }else if(k==='medusa'){
   for(let n=0;n<3;n++){
    const a=tau*n/3+time*.23;
    piece('gem',n===1?b:0x8dded5,s*.69,.34+.31*sin(a),.334*cos(a),.153,.31,.132,0,a);
   }
  }else if(k==='ghillie'||k==='wraith'||k==='warden'){
   const leafy=k==='ghillie';
   joint(s*.22,.344,-.23,-.23+.19*step,0,s*.15);
   piece('cap',c,0,-.219,-.06,.539,.921,.375);
   if(leafy)for(let j=0;j<7;j++){
    piece('spike',[0x687445,0x485a31,0x927c43][j%3],s*(.173+.094*sin(j*1.2)),.209-j*.106,-.13,.36,.53,.33,2.7,.23,s*.49);
   }
   if(k==='wraith')block(ivory,s*.128,-.189,-.243,.048,.736,.054);
   end();
  }else if(k==='bulwark'||k==='marshal'){
   block(k==='marshal'?c:iron,s*.389,.412,-.046,.367,.391,.54,0,0,-s*.21);
   block(mark,s*.453,.496,-.018,.262,.08,.52,0,0,-s*.21);
   if(k==='marshal')for(let n=0;n<3;n++)bone(brass,[.27*s,.511,.127],[s*.488,.439,.225-n*.055],.048);
  }else if(k==='diver'||k==='rigger'){
   const pipe=k==='diver'?0xdeac46:0xc26738;
   piece('rod',ink,s*.253,.3,-.293,.261,.835,.26);
   piece('rod',pipe,s*.253,.327,-.293,.277,.606,.277);
   ball(pipe,s*.253,.647,-.293,.26);
   bone(ink,[.237*s,.683,-.281],[s*.39,.693,.129],.054);
  }
 }
 if(k==='raider'||k==='ranger'||k==='lynx'){
  // A knotted neck wrap with a pair of independently moving cloth tails.
  piece('bell',k==='lynx'?0xc14637:b,0,.51,-.017,.611,.194,.544);
  for(const s of [-1,1]){
   const flap=.25*sin(time*.56+s)+.37*kick+.38*abs(step);
   joint(s*.157,.482,-.222,.68+flap,.258*s,-s*.24);
   piece('spike',s<0?c:b,0,-.433,0,.215,.925,.084,PI);
   end();
  }
 }
 if(k==='ranger'){
  piece('cap',hide,-.221,.296,-.253,.255,.66,.262,0,0,.62);
  for(let j=0;j<5;j++)bone(j%2?b:ivory,[-.31,.479,-.291],[-.599+.049*j,.81+.081*cos(j),-.27],.07,'bell');
 }
 if(k==='scout'){
  block(c,-.202,.507,-.28,.259,.512,.262);
  for(let j=0;j<2;j++)bone(ink,[-.21,.578,-.33],[-.404-.129*j,1.333-.39*j,-.352],.049);
  ball(b,-.411,1.337,-.356,.112);
 }
 if(k==='courier'||k==='climber'){
  block(k==='courier'?0xca7137:0x566572,0,.294,-.325,.613,k==='courier'?.481:.73,.267);
  piece('halo',k==='courier'?ink:brass,-.274,.183,-.498,.486,.475,.484,PI/2);
  block(ivory,0,.38,-.474,.46,.055,.038);
 }
 if(k==='welder'||k==='sapper'){
  block(c,0,.325,-.341,.547,.518,.259);
  for(let j=-1;j<=1;j++)piece('rod',k==='welder'?0xba5429:0x707339,j*.203,.438,-.408,.19,.739,.183,0,0,-.203);
  for(let j=-1;j<=1;j++)block(b,j*.16,.228,.214,.112,.272,.091);
 }
}
function headpiece(p,mark){
 const {coat:c,trim:b,form:k}=p;
 const beast=k==='bear'||k==='wolf'||k==='lynx';
 if(beast){
  const fur=k==='bear'?0x794122:k==='lynx'?0xad7650:0x465478;
  ball(fur,0,.042,0,.757,.64,.613);
  for(const s of [-1,1]){
   if(k==='bear'){
    ball(fur,s*.255,.282,-.053,.249);ball(hide,s*.267,.286,.015,.144);
   }else{
    piece('spike',fur,s*.23,.318,0,.307,.484,.189,-.23,0,-s*.38);
    piece('spike',b,s*.232,.337,.051,.136,.244,.141,-.1,0,-s*.42);
   }
   ball(ivory,s*.133,.043,.298,.122,.078,.057,0,0,s*.32);
   ball(ink,s*.125,.049,.321,.047,.06,.036);
   ball(0xc39569,s*.076,-.107,.273,.27,.204,.283);
   piece('spike',ivory,s*.146,-.189,.339,.069,.138,.086,PI);
   block(ink,s*.137,.107,.289,.193,.052,.049,0,0,s*.279);
  }
  ball(ink,0,-.052,.403,.166,.105,.094);
  if(k==='lynx')piece('rod',0x8c3041,0,-.24,0,.732,.132,.59);
  return;
 }
 if(k==='crab'){
  piece('cap',0xb14d2d,0,.068,0,.884,.487,.74);
  for(const s of [-1,1]){
   bone(c,[s*.134,.141,.061],[.237*s,.392,.12],.115);
   ball(ink,s*.237,.393,.116,.18);
   ball(b,s*.237,.42,.178,.114,.076,.09);
   ball(b,s*.093,-.093,.304,.228,.158,.202);
  }
  return;
 }
 crown(p,mark,true);
 if(k==='falcon'){
  piece('spike',b,0,-.092,.34,.214,.361,.204,1.96);
  for(const s of [-1,1])ball(ivory,.215*s,.136,-.208,.213,.285,.721,-.42,.35*s);
 }
 if(k==='medusa'){
  ball(0x69adac,0,.275,-.045,1.064,.481,.914);
  piece('bell',c,0,.214,-.049,1.123,.177,.96);
  for(let i=0;i<7;i++)ball(b,sin(i*tau/7)*.431,.267,cos(i*tau/7)*.391,.142);
 }
 if(k==='ranger'||k==='warden'){
  piece('cap',k==='ranger'?c:hide,0,.196,0,1.089,.067,1.018,-.073);
  if(k==='ranger')bone(0xe3a069,[-.184,.225,-.031],[-.679,.605,-.253],.231,'spike',.072);
 }
 if(k==='bulwark'||k==='welder'){
  block(k==='welder'?0xc37232:c,0,.072,-.002,.712,.603,.659);
  block(ink,0,.054,.327,.534,.268,.11);
  block(k==='welder'?0xebaf58:0x7aacbd,0,.068,.397,.433,.125,.06);
  block(0xd5f3ef,-.07,.102,.432,.179,.013,.008,0,0,-.08);
  block(ink,0,.051,-.323,.563,.171,.062);
  block(mark,0,.081,-.358,.456,.049,.026);
  block(b,0,.376,-.062,.081,.035,.419);
  for(const s of [-1,1]){
   block(iron,.35*s,.134,0,.1,.301,.411);
   piece('rod',ink,.396*s,.107,0,.212,.07,.212,0,0,PI/2);
   piece('rod',b,.434*s,.108,0,.128,.014,.128,0,0,PI/2);
   block(ink,s*.175,.006,-.359,.082,.031,.019);
   block(0x96b2c5,.217*s,.24,-.278,.042,.124,.068,.44);
  }
 }
 if(k==='ghillie'||k==='wraith'){
  piece('cap',c,0,.124,-.074,.831,.59,.778,-.162);
  ball(ink,0,0,.252,.508,.397,.289);
  block(b,0,.023,.389,.354,.057,.04);
  if(k==='ghillie')for(let i=0;i<10;i++){
   const a=i*PI/5;
   ball(i%2?0x65724a:0x889159,.27*sin(a),.329,.27*cos(a)-.094,.272,.229,.31);
   piece('spike',i%2?0x9c9e56:0x738b60,.348*sin(a),.27,.372*cos(a)-.071,.268,.482,.11,2.23,a,0);
  }
  for(const s of [-1,1]){
   block(ink,.142*s,.054,.381,.222,.143,.051,0,0,s*.21);
   block(k==='ghillie'?0xe09637:0x7ae0dd,.122*s,.047,.41,.187,.069,.037,0,0,s*.21);
   block(ivory,.091*s,.06,.43,.088,.016,.014,0,0,s*.2);
  }
 }
 if(k==='courier'||k==='scout'){
  piece('bell',k==='courier'?0xb4562a:c,0,.166,0,.675,.203,.671);
  block(ink,0,.171,.315,.52,.071,.327,.132);
  if(k==='scout')for(const s of [-1,1])piece('rod',brass,.287*s,0,0,.227,.131,.208,0,0,PI/2);
 }
 if(k==='climber'||k==='rigger'){
  ball(k==='climber'?0x603342:p.hair,-.069,.348,-.124,.43,.42,.44);
  block(ink,0,.034,.274,.497,.123,.112);
  for(const s of [-1,1])ball(0xbf9768,s*.12,.056,.318,.185,.122,.077);
 }
 if(k==='diver')for(const s of [-1,1]){
  piece('rod',ink,s*.156,-.121,.297,.193,.221,.195,PI/2);
  piece('rod',b,s*.156,-.121,.418,.157,.043,.157,PI/2);
 }
 if(k==='sapper')for(let i=0;i<6;i++)piece('spike',0x9f5627,0,.438-.03*i,.171-.099*i,.205,.327,.217,-i*.2);
}

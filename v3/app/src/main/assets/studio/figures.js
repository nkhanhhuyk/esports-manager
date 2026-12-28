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
 const spec=tide?profiles[id]||[n<2?1.23:.95,.95+.04*(id%5),coats[id%6],gold,styles[id%12],types[n]]:
 [1+([.03,-.12,-.04,.16,.24,-.08][id%6]),.95+.033*((id*7)%5),coats[(id+2)%6],
 [0xe3b87a,0xaaceaf,0xd29061,0x95c0ca,0xeab557,0xb3accb][id%6],styles[(id+Math.floor(id/6))%12],'gun'];
 if(!tide && agents[id]) [spec[4],spec[0],spec[1]]=agents[id];
 return {id,skin,hair,role,w:spec[0],h:spec[1],coat:spec[2],trim:spec[3],style:spec[4],weapon:spec[5]};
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
 if(k==='bow'||k==='crossbow'){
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
function figure(p,i,u,x,z,yaw,time,stride,run,action,pain,fallen,scale,channel,spawn){
 const side=i<6?0:1,mark=team[side],w=p.w,h=p.h,b=p.trim,c=p.coat;
 const heavy=w>1.12, detail=quality>0&&scale*px>22;
 const kick=action?.weight||0,shoot=action?.type==='FIRE',throwing=!tide&&action&&!shoot&&action.type!=='RELOAD';
 const cast=tide&&p.weapon!=='bow'&&(p.weapon==='orb'||p.weapon==='lotus'||p.weapon==='bloom');
 const reload=clip(u[6]/3),frozen=u[5]?1:0,phase=stride*(heavy?3.1:4.1)+p.id;
 const step=sin(phase)*run,breath=sin(time*.109+p.id)*.019;
 const bob=.046*run*abs(cos(phase))+breath-.17*channel-.06*frozen;
 joint(x,.024,z,0,PI/2-yaw,0,scale*spawn);shade(1.03);
 if(!side)ring(mark,0,0,1.063);
 if(opts.alternate&&side===1)for(let n=0;n<4;n++)piece('gem',mark,sin(PI/4+n*PI/2)*.54,.052,cos(PI/4+n*PI/2)*.54,.122,.071,.122,0,0,0,sun);
 joint(0,0,0,-fallen*1.46,0,fallen*.17,w,h,w);
 for(const s of [-1,1]){
  const lift=max(0,cos(phase)*s)*.139*run;
  const hip=[s*.128,.58+bob,0],knee=[s*.176,.318+lift*.64,.057+s*step*.087+.112*channel];
  const ankle=[s*.184,.108+lift,step*s*.237];
  bone(ink,hip,knee,.225,'cap');bone(c,knee,ankle,.205,'bell');
  if(detail)block(tide?brass:iron,knee[0],knee[1],knee[2]+.046,.164,.157,.144);
  block(0x332b2a,ankle[0],ankle[1],ankle[2]+.044,.216,.19,.333,.11*run);
 }
 joint(0,.551+bob,0,.113*run+.225*channel-.21*pain-(shoot?.063:0)*kick+.083*frozen,
   (tide?-.12:-.37)+.108*step+(tide?.38:0)*kick,.16*pain+.07*step);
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
 joint(0,.768,0,-.075+.28*channel+.153*frozen, tide?.126:.34,.15*pain,1/w,.99,1/w);
 crown(p,mark,detail);end();
 for(const s of [-1,1]){
  const active=s>0||['knives','tower','axes'].includes(p.weapon);
  const swing=active&&tide?kick:0;
  const shoulder=[.315*s,.402,0];
  const elbow=[s*(.407+swing*.049),.139+.19*swing,.091+.073*s*step];
  const hand=tide?[.396*s,.047+.361*swing+.215*cast+.177*channel,.205+.169*swing+.118*s*step]:
   s===1?[.113,.341+.238*reload-.063*kick,.288-.064*kick]:
   [-.092,.317-.234*reload,.501-.288*reload];
  if(throwing&&s>0){hand[1]+=.574*kick;hand[2]+=.236*kick}
  bone(c,shoulder,elbow,.213,'bell');
  ball(tide?brass:ink,...shoulder,heavy?.457:.339,.28,.369);
  ball(pain>.45?hot:mark,shoulder[0],.458,.014,heavy?.405:.316,.243,.331);
  if(heavy&&tide)piece('spike',b,.438*s,.571,.011,.125,.223,.117,0,0,-s*.5);
  bone(iron,elbow,hand,.18,'bell');ball(tide?hide:ink,...hand,.194);
  if(active){
   joint(...hand,tide?.23+(cast?-.43:1.35)*swing:-.58*reload,-(tide?0:.36),tide?-s*(.17+.196*run):.4*reload);
   if(tide)weapon(p,s);else if(throwing)ball(b,0,.04,0,.176);else gun(u[7],shoot?kick:0,b);
   end();
  }
 }
 end();end();end();
}

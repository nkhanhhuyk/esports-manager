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

// A sculpted jaw, hairline, cheek, nose and brow under separate head gear.
// This is also the source for the small portraits in the broadcast cards.
function headpiece(p,mark,detail=true){
 const {form:f,coat:c,skin,hair,trim:b,id}=p;
 const helm=['keep','bulwark','diver','welder','crab'].includes(f);
 const hood=['lynx','scout','wraith','ranger','ghillie'].includes(f);
 const beast=['bear','wolf','stag'].includes(f);
 const mask=['scout','lynx','wraith','rigger','ghillie'].includes(f);
 const metal=tide?0x665540:0x293542;
 const shade=beast?0x693932:skin;
 const mane=beast?f==='wolf'?0x7d7291:0x5a3727:f==='medusa'?0xd5ead5:hair;
 piece('face',helm?ink:shade,0,0,.003,.243+(id%4)*.009,.319,.291);
 if(!helm){
  if(detail){
   for(const s of [-1,1]){
    ball(shade,s*.122,-.012,-.009,.044,.085,.05);
    piece('brow',0x4f312b,.055*s,-.013,.136,.071,.024,.017,0,s*.24,s*.143);
    block(beast?gold:0xffebd8,.055*s,-.012,.142,.046,.012,.011,0,s*.22,s*.122);
    ball(ink,s*.05,-.011,.151,.012,.015,.007);
    piece('brow',mane,s*.058,.011,.141,.084,.022,.015,0,.27*s,s*.24);
   }
   piece('brow',shade,0,-.034,.151,.044,.079,.048,-.34);
   block(0x6f3b3a,0,-.088,.138,.071,.009,.012);
  }
  piece('face',mane,0,.04,-.04,.286,.304,.312);
  piece('plate',mane,0,.103,-.018,.304,.155,.335,-.14);
  if(!hood)for(let k=-2;k<=2;k++){
   const angle=.44*k;
   piece('quill',mane,.084*sin(angle),.151+.017*cos(angle),.049*cos(angle),.079,.166+.041*cos(angle),.175,-.87-.14*sin(id),angle,.28+.2*k);
  }
  if(beast){
   piece('face',mane,0,-.077,.122,.156,.114,.17);
   piece('brow',ink,0,-.048,.211,.085,.051,.04);
   for(const s of [-1,1]){
    piece('quill',mane,s*.103,.168,-.009,.105,.197,.101,-.04,0,-.367*s);
    piece('quill',mane,s*.12,-.046,-.027,.13,.304,.154,PI+.37,0,.36*s);
    if(f==='stag')for(let j=0;j<3;j++){
     bone(b,[s*(.09+j*.05),.12+j*.09,0],[s*(.146+j*.055),.25+j*.089,-.067],.044-j*.01,'greave');
     bone(ivory,[s*(.13+j*.05),.202+j*.091,-.028],[s*(.19+j*.068),.259+j*.093,.04],.034,'spike');
    }
   }
  }else if(f==='marshal'||f==='raider')piece('kite',mane,0,-.13,.099,.211,.166,.086,-.44);
  if(hood){
   piece('plate',c,0,.071,-.035,.347,.297,.392,-.37);
   for(const s of [-1,1])piece('pennon',c,s*.135,-.081,-.011,.12,.356,.227,.158,0,.151*s);
   piece('kite',c,0,.113,.125,.267,.142,.094);
   if(tide)enamel(b,0,.091,.177,.061,.098,.024);
  }
  if(mask){
   piece('kite',ink,0,-.103,.116,.239,.191,.086,.19);
   for(const s of [-1,1])band(c,s*.062,-.092,.15,.077,.014,.019,.32*s,.35*s);
  }
 }else{
  piece('plate',c,0,.035,-.028,.338,.353,.36,-.22);
  piece('receiver',ink,0,-.02,.097,.307,.156,.136);
  piece('receiver',0x3d6679,0,-.003,.131,.275,.076,.085,.08,0,0,steel);
  band(tide?b:0x77ddec,0,.012,.176,.217,.014,.009);
  for(const s of [-1,1])piece('kite',metal,.096*s,-.084,.122,.109,.189,.116,-.16,.21*s,-s*.28,steel);
  if(tide){
   enamel(b,0,.099,.148,.075,.252,.041);
   for(const s of [-1,1])piece('quill',b,s*.117,.151,0,.092,.321,.088,-.47,0,-s*.61,steel);
  }
 }
 if(tide&&!beast&&!helm){
  if(f==='medusa'||f==='fan'||f==='manta'){
   for(let j=-2;j<=2;j++){
    const k=abs(j);
    piece('quill',b,j*.058,.17,.096-k*.033,.064,.254-k*.055,.05,-.17,0,-j*.31,steel);
    piece('pennon',mane,j*.063,-.149,-.119,.124,.55-k*.053,.164,-.31,0,j*.16);
   }
   enamel(mark,0,.099,.153,.054,.106,.025);
  }
  if(f==='ranger')piece('plate',c,0,.116,0,.62,.052,.56,.08,0,.17);
  if(f==='falcon'||f==='raider')piece('quill',mane,.022,.18,-.142,.2,.557,.23,-1.66,.27);
 }else if(!tide&&!helm){
  if(f==='marshal'||f==='warden'){
   piece('plate',f==='marshal'?c:ink,0,.148,-.017,.362,.147,.373,.109,.077,.252);
   piece('receiver',ink,0,.093,.151,.274,.029,.134,.13);
   enamel(b,-.065,.144,.144,.058,.063,.015);
  }
  if(f==='courier'||f==='climber')piece('quill',mane,0,.117,-.143,.105,.578,.117,-2.477);
  if(f==='ghillie')for(let k=-3;k<=3;k++)piece('quill',k%2?c:0x747752,k*.046,.036,.148-.02*abs(k),.09,.232,.085,2.79,0,k*.109);
  for(const s of [-1,1]){
   piece('rod',ink,.147*s,.005,-.024,.096,.048,.112,0,0,PI/2);
   piece('rod',c,.175*s,.005,-.024,.071,.012,.086,0,0,PI/2);
  }
  if(f==='sapper'||f==='rigger'){
   band(ink,0,.001,.136,.244,.062,.044);
   band(0xffac52,0,.01,.16,.192,.019,.011);
  }
 }
}

// Same five silhouettes in the first-person, spectator and shoulder passes.
// Receiver, floating fore-end, grip, stock and moving muzzle all share +Z.
const barrels=[.32,.57,.82,1.09,.77];
function gun(model,t,trim,close=false){
 const len=barrels[model],pistol=model===0,marksman=model===3,pump=model===4;
 const shell=[0x465364,0x455563,0x3f4957,0x596066,0x645047][model],dark=0x171c26;
 const rear=pistol?-.064:-.136,fore=pistol?.25:len*.566;
 band(dark,0,.022,.053,.097,.101,pistol?.201:.286);
 band(shell,0,.068,(rear+fore)/2,pistol?.097:.134,.088,fore-rear);
 band(0x191f2a,0,.115,.083,.076,.012,pistol?.216:.339);
 piece('receiver',dark,0,-.077,0,.081,.191,.102,.289);
 if(!pistol){
  const stock=model===1?.147:.246;
  band(dark,0,.047,rear-stock*.43,.091,.096,stock);
  band(shell,0,.071,rear-stock*.49,.123,.078,stock*.83);
  band(ink,0,.014,rear-stock,.104,.153,.041);
  piece('receiver',dark,0,-.081,.201,.083,model===1?.24:.162,.118,-.183);
  band(pump?0x836146:dark,0,.039,fore-.041,.147,.13,len*.279);
  for(const s of [-1,1]){
   band(0x536270,s*.068,.061,fore-.035,.013,.076,.161);
   if(close)for(let n=0;n<5;n++)band(ink,s*.076,.053,fore-.104+.033*n,.008,.044,.017,0,-.14);
  }
 }
 const tube=pistol?.223:fore;
 piece('rod',dark,0,.049,(len+tube)*.5,.049,len-tube,.049,PI/2,0,0,steel);
 piece('flute',shell,0,.049,len-.029,.072,pistol?.06:.104,.072,PI/2,0,0,steel);
 if(pump)piece('rod',iron,0,-.017,len*.719,.057,len*.438,.057,PI/2);
 if(marksman||model===2){
  band(ink,0,.141,.047,.066,.057,.137);
  piece('flute',dark,0,.192,.071,.128,marksman?.335:.21,.128,PI/2,0,0,steel);
  const lens=marksman?-.099:-.037;
  piece('rod',0x286073,0,.192,lens-.003,.099,.009,.099,PI/2,0,0,jewel);
  if(close){
   piece('halo',0x627586,0,.192,lens-.009,.112,.112,.112,PI/2,0,0,steel);
   band(0x72d4ce,0,.158,lens-.01,.039,.003,.009);
  }
  piece('rod',0x8cdadc,.018,.213,lens-.006,.031,.006,.026,PI/2);
  band(ink,0,.263,.076,.056,.035,.046);
 }else{
  for(const s of [-1,1]){
   band(dark,s*.031,.137,-.027,.019,.047,.043);
   band(trim,s*.031,.145,-.052,.011,.012,.006);
  }
  band(ink,0,.126,fore-.043,.019,.072,.028);
  band(0xffc464,0,.153,fore-.064,.012,.022,.006);
 }
 if(close){
  for(let j=0;j<9;j++)band(0x353a47,0,.119,.136-j*.027,.085,.012,.012);
  for(const s of [-1,1]){
   band(dark,s*.067,.071,.079,.01,.044,.131);
   band(trim,s*.073,.078,.041,.009,.014,.046);
   for(let j=0;j<4;j++)band(dark,s*(pistol?.049:.067),.067,-.034-j*.017,.009,.056,.009,0,-.26);
   if(!pistol){
    band(trim,.059*s,.062,-.206,.008,.014,.139);
    band(dark,s*.047,-.023,-.187,.021,.024,.238,0,.096);
   }
  }
 }
 if(t>0)for(let j=0;j<5;j++){
  joint(0,.052,len,0,0,j*tau/5);
  piece('spike',j?0xffb54b:0xfffbd8,0,.046*t,len*.15*t,(j?.054:.112)*t,(j?.262:.437)*t,.072*t,1.24,0,0,sun);
  end();
 }
}

function weapon(p,s){
 const k=p.weapon,b=p.trim;
 if(k==='claw'){
  for(let j=-1;j<=1;j++)piece('quill',j?b:ivory,j*.072,.042,.223,.088,.442,.092,1.22,0,j*.28,steel);
 }else if(k==='bow'||k==='crossbow'){
  joint(0,0,.05,0,0,k==='crossbow'?PI/2:0);
  for(const sign of [-1,1]){
   const l=k==='bow'?.67:.412;
   bone(hide,[0,0,.052],[0,sign*l*.48,.143],.062);
   bone(b,[0,sign*l*.48,.143],[0,sign*l*.91,-.114],.057,'greave');
   bone(ivory,[0,sign*l*.91,-.114],[0,sign*l,-.203],.049,'spike');
   bone(0xd2eada,[0,sign*l,-.203],[0,0,-.311],.012);
  }
  bone(hide,[0,0,-.311],[0,0,.451],.026);enamel(b,0,0,.091,.091,.243,.078);end();
 }else if(['orb','bloom','lotus','pole'].includes(k)){
  piece('rod',hide,0,.047,0,.048,1.489,.048);
  piece('flute',brass,0,.52,0,.081,.407,.081,0,0,0,steel);
  piece('saber',b,0,-.692,0,.077,.207,.05,PI);
  if(k==='pole')piece('saber',ivory,0,.857,0,.162,.51,.089,0,0,0,steel);
  else{
   for(const d of [-1,1])piece('quill',b,.097*d,.784,0,.094,.406,.108,0,d*PI/2,-d*.28,steel);
   piece('gem',0x81fdff,0,.851,0,.137,.23,.137,0,0,0,sun);
   piece('halo',b,0,.842,0,.364,.424,.375,PI/2,.12,0,steel);
  }
 }else if(k==='tower'&&s<0){
  joint(-.073,.092,.125,.022,-.55);
  enamel(brass,0,0,0,.597,.965,.259);
  enamel(p.coat,0,0,.046,.545,.901,.217);
  enamel(b,0,.079,.133,.15,.54,.086);end();
 }else if(['hammer','axes','cleaver'].includes(k)){
  piece('rod',hide,0,.059,0,.067,1.027,.067);
  piece('flute',brass,0,.418,0,.163,.417,.168);
  for(const d of [-1,1]){
   if(k==='hammer')band(d>0?b:iron,0,.479,.135*d,.221,.311,.271);
   else{
    piece('kite',iron,0,.455,.152*d,.311,.405,.102,0,d*PI/2,d*1.57,steel);
    bone(ivory,[0,.34,.221*d],[0,.605,.301*d],.073,'saber');
   }
  }
 }else{
  const len=k==='knives'?.482:1.037;
  piece('flute',hide,0,0,0,.053,.35,.053);
  for(const d of [-1,1])bone(b,[0,.118,0],[d*.18,.19,.024],.063,'saber');
  piece('saber',0xc3e0df,0,len*.5+.119,0,.146,len,.077,.53,0,0,steel);
  piece('saber',b,0,len*.353+.122,.032,.032,len*.655,.033,.53);
 }
}

function regalia(p,mark,t,run,phase,detail){
 const {form:f,coat:c,trim:b}=p;
 const swing=.089*sin(.37*t+p.id)+.11*sin(phase)*run;
 const robes=['manta','fan','medusa','ranger'].includes(f);
 if(robes){
  joint(0,-.178,-.06,-.08-.3*run);
  piece('skirt',c,0,0,0,.579,.81,.51);
  piece('skirt',b,0,-.361,-.073,.566,.046,.511);end();
 }
 for(const s of [-1,1]){
  const roll=.28*s+swing;
  joint(.079*s,.514,-.128,-.35-run*.52+swing,.15*s,roll);
  const h=robes?1.206:f==='lynx'?.788:.988;
  piece('pennon',c,0,-h*.51,-.078,.415,h,.126);
  piece('pennon',b,.145*s,-h*.47,-.13,.023,h*.739,.04);end();
  if(f==='falcon'||f==='manta'||f==='fan'||f==='keep'){
   const n=f==='keep'?2:f==='fan'?5:3;
   for(let j=0;j<n;j++){
    const angle=s*(.54+j*.329+.098*sin(.39*t));
    joint(.146*s,.431,-.114,-.62,s*-.19,-angle);
    const h=f==='keep'?.339:f==='falcon'?.645-.108*j:.787-.067*j;
    piece('saber',j%2?b:c,0,h*.43,-.125,.175,h,.134,-.338,0,0,steel);
    if(detail)piece('saber',b,.031*s,h*.468,-.183,.043,h*.856,.074,-.338);
    end();
   }
  }
  if(f==='bear'||f==='wolf'||f==='crab'){
   for(let j=0;j<4;j++)piece('quill',f==='crab'?b:j%2?c:0x8d6956,
    s*(.169+j*.054),.504-.026*j,-.097,.149,.327,.201,-.23,-s*.41,-s*(.67+j*.364));
  }
  if(f==='stag'||f==='raider'||f==='lynx'||f==='ranger'){
   joint(s*.086,.601,-.148,-.49-.31*run+.14*cos(t*.31),s*.73,-s*.24);
   piece('pennon',f==='raider'?mark:b,0,-.057,-.32,.112,.962,.045,1.6);end();
  }
  if(f==='medusa'){
   for(let j=0;j<2;j++){
    const x=.36+j*.15,a=t*.34+j*2;
    piece('gem',j?b:0x8eeaea,s*x,.45+sin(a)*.131,-.138,.073,.274,.074,.34,t,-s*.386, jewel);
   }
  }
  if(detail){
   enamel(b,s*.113,.394,.148,.154,.304,.079,.36*s,-s*.59);
   enamel(c,s*.11,.417,.159,.125,.26,.074,.36*s,-s*.59);
  }
 }
 piece('flute',b,0,.488,0,.318,.077,.322,0,0,0,steel);
 piece('gem',mark,0,.428,.211,.107,.169,.063,0,0,0,jewel);
}

function webbing(p,mark,detail){
 const {coat:c,trim:b,form:f}=p;
 const bag=f==='bulwark'||f==='rigger'||f==='sapper';
 band(ink,0,.307,-.134,.334,.419,.153);
 band(c,0,.303,-.199,.298,.313,.122);
 band(ink,0,.394,-.247,.257,.022,.041);
 band(mark,0,.334,-.261,.158,.029,.022);
 for(const s of [-1,1]){
  band(ink,s*.147,.345,.092,.066,.367,.099,.21*s,.119*s);
  if(detail){
   band(iron,s*.14,.446,.145,.061,.045,.026);
   band(ink,s*.117,.298,-.254,.029,.343,.034);
   band(b,s*.112,.224,-.271,.022,.021,.012);
   for(let n=0;n<2;n++){
    const x=s*(.048+.078*n);
    band(ink,x,.181,.139,.066,.159,.076);
    band(0x474856,x,.185,.151,.061,.127,.074);
    band(ink,x,.22,.191,.054,.019,.012);
   }
  }
  if(bag||f==='diver')piece('flute',bag?b:0x64c6ce,.158*s,.312,-.221,.068,.316,.077,0,0,0,steel);
  if(f==='courier'||f==='scout'||f==='warden'||f==='wraith')
   piece('pennon',c,.092*s,-.097,-.156,.244,.731,.102,-.214,.18*s,.31*s);
  if(f==='ghillie')for(let j=0;j<5;j++)
   piece('quill',j%2?0x686441:0x5d7046,s*(.058+j*.045),.413,-.158,.161,.476,.142,2.91,0,.21*s*j);
 }
 if(p.role==='RECON'||p.role==='UTILITY'||f==='rigger'){
  bone(iron,[-.159,.379,-.172],[-.225,.761,-.201],.019);
  piece('rod',ink,-.165,.484,-.182,.067,.157,.077);
 }
 if(f==='marshal'||f==='sapper')for(let j=-2;j<=2;j++)
  piece('rod',brass,j*.049,.328-j*.029,.179,.035,.103,.037,0,0,-.455,steel);
 if(f==='climber'||f==='welder')piece('halo',b,-.122,.193,-.279,.18,.183,.184,PI/2);
 if(f==='scout'||f==='courier')piece('flute',c,0,.533,0,.404,.134,.346,0,.17,.17);
 if(detail)band(b,.093,.126,-.246,.067,.048,.024);
}

// Hip, knee and ankle have separate walk, push-off and landing positions.
// The chest turns independently so the off hand stays on the fore-end.
function figure(p,i,u,x,z,yaw,time,stride,run,action,pain,fallen,scale,channel,spawn,travel=0){
 const mark=team[i<6?0:1],{coat:c,trim:b,form:f,weapon:k}=p;
 const w=lerp(1,p.w,tide?.9:.7),h=lerp(1,p.h,.73);
 const heavy=p.w>1.1,detail=quality>0&&(groundView()||px*scale>=24||opts.mode==='lineup');
 const kick=action?.weight||0,release=action?.release||0,kind=action?.type;
 const slash=kind==='SLASH',arrow=kind==='ARROW',dash=kind==='DASH',cast=tide&&action&&!slash&&!arrow&&!dash;
 const recoil=kind==='FIRE'?kick:0,throwing=!tide&&action&&kind!=='FIRE'&&kind!=='RELOAD';
 const phase=stride*(heavy?3.4:3.98)+p.id,step=sin(phase)*run;
 const ready=['lynx','wolf','climber','ghillie','ranger','scout'].includes(f);
 const floating=tide&&['manta','medusa'].includes(f);
 const reload=clip(u[6]/3),cc=u[5]?1:0;
 const squat=channel*.259+cc*.09+pain*.068+(ready?.047:0)+kick*(dash?.179:slash?.1:0)+.028*run;
 const rise=floating?.136+.055*sin(time*.396):.069*run*abs(cos(phase));
 const hip=.817+rise-squat+.012*sin(time*.23+p.id);
 const twist=tide?(slash?1.2-2.46*release:arrow?-.54:cast?.47:0)*kick:0;
 const drive=(dash?.324:slash?.233:cast?.151:0)*kick;
 joint(x,.011,z,0,PI/2-yaw,0,scale*spawn);
 shade(.863);
 joint(0,0,0,-fallen*1.47,0,fallen*.14,w,h,w);
 // Side steps turn the knees partway, backpedalling reverses the gait.
 const legYaw=clip(travel>PI/2?travel-PI:travel< -PI/2?travel+PI:travel,-.63,.63);
 joint(0,0,0,0,legYaw+.053*step,0);
 for(const s of [-1,1]){
  const lift=max(0,cos(phase)*s)*.184*run;
  const pelvis=[s*.099,hip,0],knee=[s*.137,hip*.559+lift*.41,.072+s*step*.183+.63*squat+.13*channel];
  const ankle=[s*(.156+(heavy?.033:0)),.094+lift+(floating?rise:0),s*((cos(travel)<0?-step:step)*.375+.087)-.103*channel-.066*run];
  bone(ink,knee,pelvis,.189,'greave',.209);
  bone(tide?0x434654:0x353743,ankle,knee,.139,'greave',.169);
  piece('shoe',0x252332,ankle[0],ankle[1]-.014,ankle[2]+.041,.149,.146,.284,run*.32*s*cos(phase),.151*s);
  enamel(tide?b:0x52616b,knee[0],knee[1],knee[2]+.073,.133,.182,.061,s*.15);
  if(detail){
   bone(tide?c:0x252831,ankle,knee,.144,'greave',.171);
   bone(tide?b:0x52535b,ankle.map((q,k)=>lerp(q,knee[k],.71)),ankle.map((q,k)=>lerp(q,knee[k],.79)),.158);
   if(!tide)band(s<0?c:ink,s*.199,hip-.124,-.036,.094,.193,.137);
  }
 }
 end();
 joint(.042*step,hip,drive,.145*run+.495*channel-.267*pain-.073*recoil+drive+(ready?.134:.057),
  (tide?-.152:-.34)+.105*step+twist,.178*pain+.066*step+.18*reload+.153*twist);
 piece('cuirass',c,0,.241,0,.456,.652,.331);
 piece('flute',ink,0,.015,0,.389,.104,.325);
 band(tide?b:iron,0,.024,.153,.104,.072,.037);
 if(tide)regalia(p,mark,time,run,phase,detail);else webbing(p,mark,detail);
 piece('rod',ink,0,.561,.012,.169,.146,.162);
 joint(0,.748,.042,-.052+.23*channel+.084*cc,(tide?.152:.34)-.52*twist-.098*step,.073*pain-.16*twist,1/w,1,1/w);
 headpiece(p,mark,detail);end();
 for(const s of [-1,1]){
  const active=s>0||['knives','tower','axes','claw'].includes(k);
  const swing=active?kick:0,shoulder=[.221*s,.458,0];
  const elbow=[s*(.276+.085*swing),.177+.071*kick,.055+s*.085*step];
  const hand=[.301*s,.048+.06*abs(step),.213+.205*s*step];
  if(tide){
   if(['orb','lotus','bloom','pole'].includes(k))hand[1]+=.134;
   hand[1]+=(cast?.553:slash?.492-.51*release:.3)*kick;
   hand[2]+=swing*(cast?.351:slash?.419*release:.269);
   elbow[1]+=.211*kick;
   if(arrow){hand[1]=lerp(hand[1],.478,kick);hand[2]=lerp(hand[2],s>0?.561:.048,kick)}
  }else{
   const grip=s>0,hold=grip?.311:u[7]===0?.362:.551;
   hand[0]=grip?.074:u[7]===0?.038:.128;
   hand[1]=.413-(grip?0:.068)+.052*step*s-.326*channel+(grip?.128:-.223)*reload;
   hand[2]=hold+.047*step*s-.066*recoil-(grip?.072:.209)*reload;
   if(throwing&&grip){hand[1]+=.419*kick;hand[2]+=(.646*release-.354)*kick}
   elbow[1]+=.084*reload;
   // Bring the support hand back to the pistol or under the rifle stock.
   elbow[0]=grip?.296:-.129;
   if(!grip)elbow[2]=.247;
  }
  bone(c,elbow,shoulder,.149,'greave',.162);
  bone(ink,hand,elbow,.122,'greave',.141);
  const pad=tide?(heavy?.298:.225):f==='bulwark'||f==='marshal'?.237:.174;
  piece('plate',tide?b:ink,...shoulder,pad,.175,.216,0,0,s*.312,steel);
  piece('plate',pain>.46?hot:tide?c:s===1?c:mark,shoulder[0],.493,.006,pad*.94,.142,.221,0,0,s*.381);
  if(!tide){
   band(mark,s*.269,.416,-.031,.104,.044,.189,.135*s,s*.298);
   if(detail)band(0x233444,s*.284,.461,-.101,.096,.028,.03,.158*s,.179*s);
  }
  if(tide&&heavy)piece('fin',b,s*.323,.548,-.035,.115,.257,.096,0,s>0?0:PI,-s*.34,steel);
  if(detail){
   bone(tide?b:c,hand,elbow,.124,'greave',.145);
   enamel(tide?mark:iron,s*.248,.465,-.116,.083,.118,.034,PI);
  }
  piece('receiver',tide?hide:ink,...hand,.105,.115,.12);
  if(active){
   joint(...hand,tide?.211+(cast?-.523:slash?2.13*release:arrow?-.22:.932)*swing:
    -.766*reload-.18*recoil+.468*channel,tide?.327*twist:.34-.103*step,tide?-s*(.178+.203*run)+.46*twist:.634*reload);
   if(tide){
    weapon(p,s);
    if(cast&&swing>.06)piece('gem',parseInt(effectColor(kind).slice(1),16),0,.52,.181,.247*swing,.397*swing,.226*swing,0,time,0,sun);
   }else if(throwing||channel)piece('flute',b,0,.061,0,.092,.171,.094);
   else gun(u[7],(action?.flash||0)*opts.fx,b);
   end();
  }
 }
 end();end();end();
}

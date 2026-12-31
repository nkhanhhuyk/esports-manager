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
 const [id,name,role]=c;
 const hair=[0x302534,0x5e3122,0xe7bd83,0x9f4225,0x242237,0xc5b6a9][(id*5+Math.floor(id/6))%6];
 const n=['TANK','BRUISER','FIGHTER','MAGE','ASSASSIN','MARKSMAN','ENCHANTER'].indexOf(role);
 const spec=tide?heraldry[id]||profiles[id]||[n<2?1.23:.95,.95+.04*(id%5),coats[id%6],gold,styles[id%12],types[n]]:
 [1+([.03,-.12,-.04,.16,.24,-.08][id%6]),.95+.033*((id*7)%5),coats[(id+2)%6],
 [0xe3b87a,0xaaceaf,0xd29061,0x95c0ca,0xeab557,0xb3accb][id%6],styles[(id+Math.floor(id/6))%12],'gun'];
 if(!tide && agents[id]) [spec[4],spec[0],spec[1]]=agents[id];
 if(!tide && duty[id]) [spec[6],spec[0],spec[1],spec[2]]=duty[id];
 const form=spec[6]||formFor(role,id),face=likeness(form,id);
 return {slot:i,id,face,skin:portraitBases[face],hair,role,form,w:spec[0],h:spec[1],coat:spec[2],trim:spec[3],style:spec[4],weapon:spec[5]};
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

// Same five silhouettes in the first-person, spectator and shoulder passes.
// Receiver, floating fore-end, grip, stock and moving muzzle all share +Z.
const barrels=[.32,.57,.82,1.09,.77];
function gun(model,t,trim,close=false,removeMag=0){
 const len=barrels[model],pistol=model===0,marksman=model===3,pump=model===4;
 const shell=[0x465364,0x455563,0x3f4957,0x596066,0x645047][model],dark=0x171c26;
 const inlay=[0xc5a777,0x58c5bd,0xe96f47,0xe4b062,0xb9bad3][model];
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
  if(removeMag<.15)piece('receiver',dark,0,-.081,.201,.083,model===1?.24:.162,.118,-.183);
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
   // Machined lens housing with concentric rings, glass, and reflection.
   for(const d of [lens+.014,.122,marksman?.194:.141]){
    piece('flute',d===.122?inlay:0x495067,0,.192,d,.153,.028,.153,PI/2,0,0,steel);
   }
   piece('rod',ink,0,.192,lens-.012,.138,.036,.138,PI/2);
   piece('rod',inlay,0,.192,lens-.031,.116,.01,.116,PI/2,0,0,steel);
   piece('rod',0x12233c,0,.192,lens-.039,.103,.013,.103,PI/2,0,0,jewel);
   piece('rod',0x1485a6,0,.19,lens-.047,.086,.006,.086,PI/2,0,0,steel);
   piece('rod',0x163760,0,.198,lens-.051,.071,.006,.069,PI/2,0,0,steel);
   piece('brow',0x85edff,.017,.214,lens-.055,.047,.008,.006,0,0,-.36,sun);
   piece('rod',dark,0,.265,.073,.057,.034,.057);
   piece('rod',inlay,0,.276,.073,.06,.008,.06);
   piece('rod',iron,0,.286,.073,.066,.015,.066);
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
  if(!pistol){
   for(const side of [-1,1]){
    piece('shroud',0x33415c,side*.067,.065,.129,.037,.104,.318,.071,0,0,steel);
    for(let j=0;j<3;j++){
     piece('slab',j===2?0x82efff:inlay,side*.089,.067,.046+j*.031,.009,.064,.017,.516,0,0,sun);
    }
    piece('slab',0x9caab1,side*.072,.094,.214,.029,.014,.147,.047,0,0,steel);
    band(inlay,side*.072,.053,fore-.026,.019,.011,.239);
    band(iron,side*.048,.093,-.194,.031,.031,.146);
   }
  }
  for(let j=0;j<9;j++)band(0x353a47,0,.119,.136-j*.027,.085,.012,.012);
  for(const s of [-1,1]){
   band(dark,s*.067,.071,.079,.01,.044,.131);
   band(inlay,s*.073,.078,.041,.009,.014,.046);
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

function spellFocus(k,kind,lift,time){
 // Track the actual socket while the wrist recoils.
 const tint=parseInt(effectColor(kind).slice(1),16);
 const center=k==='lotus'||k==='bloom'||k==='orb'?.745:k==='pole'?.725:.289;
 const strength=clip(lift)*opts.fx;
 if(strength<.035)return;
 joint(0,center,.016,0,time*.18,0);
 const r=.442*strength;
 piece('halo',tint,0,0,0,r,1,r,.55,0,time*.56,sun);
 piece('gem',tint,0,0,0,.13*strength,.21*strength,.13*strength,0,time*.57,0,sun);
 for(let j=0;j<5;j++){
  const a=tau*j/5+time*.42;
  piece('gem',j%2?tint:ivory,r*.43*cos(a),r*.39*sin(a),.056*sin(a*2),.026,.06*strength,.027,0,0,a,sun);
 }
 end();
}
// The planting charge and the disarm terminal have different housings.
// Their lights are driven by recorded quarter-seconds on the device.
function terminal(plant,t,near){
 const glow=plant?0xffc751:0x77edd1;
 joint(-.076,.038,.018,-.132,.213,.03);
 piece('shroud',ink,0,0,0,.242,.149,.093);
 piece('shroud',iron,0,.027,.009,.229,.116,.099);
 piece('slab',0x0a1b2d,0,.03,-.043,.159,.082,.011);
 piece('slab',glow,-.023,.046,-.05,.089,.01,.006,0,0,0,sun);
 for(const d of [-1,1]){
  piece('rod',plant?brass:0x556b7c,.103*d,0,0,.058,plant?.207:.156,.058);
  piece('slab',glow,d*.071,.013,.061,.029,.097,.009,0,0,0,sun);
 }
 if(near){
  for(let i=0;i<5;i++)piece('slab',i<3+sin(t*2)?glow:iron,-.058+.024*i,.019,-.05,.013,.016,.006,0,0,0,sun);
  piece('rod',ink,.068,.107,0,.014,.102,.014);
  piece('rod',glow,.068,.16,0,.015,.013,.015,0,0,0,sun);
 }
 end();
}
function device(type,release,b){
 if(release>.86)return;
 const accent=parseInt(effectColor(type).slice(1),16);
 const disc=type==='SHIELD'||type==='DRONE';
 if(disc){
  piece('rod',ink,0,.092,0,.144,.054,.144);
  piece('rod',accent,0,.118,0,.106,.009,.106,0,0,0,sun);
  for(const s of [-1,1])piece('slab',b,.078*s,.085,0,.055,.024,.073);
 }else{
  piece('flute',ink,0,.042,0,.106,.169,.103);
  piece('rod',accent,0,.082,0,.112,.033,.113,0,0,0,sun);
  piece('rod',iron,0,.139,0,.046,.046,.045);
  piece('halo',b,-.033,.16,0,.053,.058,.061,PI/2);
 }
}
function weapon(p,s,draw,near){
 const k=p.weapon,b=p.trim;
 if(k==='claw'){
  for(let j=-1;j<=1;j++)piece('quill',j?b:ivory,j*.072,.042,.223,.088,.442,.092,1.22,0,j*.28,steel);
 }else if(k==='bow'||k==='crossbow'){
  joint(0,0,.05,0,0,k==='crossbow'?PI/2:0);
  costumePart(p,'relic',near,relic);
  const h=k==='bow'?.67:.412;
  for(const sign of [-1,1])bone(0xd2eada,[0,sign*h,-.203],[0,0,-.249-.225*draw],.009);
  bone(hide,[0,0,-.249-.225*draw],[0,0,.451],.023);end();
 }else if(['orb','bloom','lotus','pole'].includes(k)){
  costumePart(p,'relic',near,relic);
 }else if(k==='tower'&&s<0){
  joint(-.073,.092,.125,.022,-.55);
  costumePart(p,'shield',near,aegis);end();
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
  joint(0,0,0,.29,.06*s);
  costumePart(p,'relic',near,relic);end();
 }
}

function fieldPack(p,mark,detail){
 const {coat:c,trim:b,form:f}=p;
 const bag=f==='bulwark'||f==='rigger'||f==='sapper';
 band(ink,0,.307,-.134,.334,.419,.153);
 band(c,0,.303,-.199,.298,.313,.122);
 band(ink,0,.394,-.247,.257,.022,.041);
 band(mark,0,.334,-.261,.158,.029,.022);
 for(const s of [-1,1]){
  if(bag||f==='diver')piece('flute',bag?b:0x64c6ce,.158*s,.312,-.221,.068,.316,.077,0,0,0,steel);
  if(f==='ghillie')for(let j=0;j<5;j++)
   piece('quill',j%2?0x686441:0x5d7046,s*(.058+j*.045),.413,-.158,.161,.476,.142,2.91,0,.21*s*j);
 }
 if(p.role==='RECON'||p.role==='UTILITY'||f==='rigger'){
  bone(iron,[-.159,.379,-.172],[-.225,.761,-.201],.019);
  piece('rod',ink,-.165,.484,-.182,.067,.157,.077);
 }
 if(f==='climber'||f==='welder')piece('halo',b,-.122,.193,-.279,.18,.183,.184,PI/2);

}

function tails(p,time,run,phase,detail,near){
 const {form:f,coat:c,trim:b}=p;
 const swing=.064*sin(time*.47+p.id)+.141*sin(phase-.59)*run;
 if(tide){
  const robe=['medusa','manta','stag','fan'].includes(f);
  const hull=f==='keep'||f==='crab';
  // Layered tabards and fitted riding coats hide the hip seam.
  if(robe){
   joint(0,.01,-.095,.14+.456*run+swing);
   costumePart(p,'train',near,train);end();
   joint(0,-.003,.127,-.368-run*.67+.16*swing);
   piece('sash',b,0,-.249,.029,.166,.555,.073);
   piece('sash',c,0,-.246,.042,.133,.52,.068);
   end();
  }else{
   piece('fold',hull?iron:0x4c2d2a,0,-.095,0,.44,.228,.346);
   piece('kite',c,0,-.182,.162,.167,.38,.07,-.23+.1*swing);
   for(const s of [-1,1]){
    const trim=hull?b:hide;
    piece('kite',trim,.179*s,-.101,.059,.176,.34,.254,-.153,s*.494,s*.287,steel);
    piece('kite',c,.179*s,-.084,.081,.15,.312,.243,-.153,s*.494,s*.287);
   }
  }
  if(f==='falcon'||f==='ranger'){
   joint(-.088,.274,-.199,.052,.058,.332);
   piece('rod',hide,0,.045,0,.14,.571,.14);
   piece('flute',b,0,.317,0,.151,.065,.15);
   if(detail)for(let j=0;j<4;j++){
    const h=.53+.037*sin(j*2);
    bone(hide,[0,.295,0],[(j-1.5)*.049,h,0],.017);
    piece('fin',j%2?b:ivory,(j-1.5)*.049,h,0,.053,.118,.045);
   }
   end();
  }

 }else{
  const coat=['scout','warden','marshal','wraith'].includes(f);
  if(coat){
   for(const s of [-1,1]){
    joint(.127*s,.044,-.102,.13+.246*run+swing*s,.13*s,.207*s);
    piece('fold',c,0,-.194,0,.216,.51,.307);
    piece('fold',b,0,-.377,0,.225,.041,.32);
    end();
   }
  }

 }
}

// Dress the camera-facing back as carefully as the front. Each assembly
// follows the moving spine, with a second clock for the hanging cloth.
function mantle(p,time,run,phase,detail){
 const {form:f,coat:c,trim:b}=p;
 const wind=.075*sin(time*.42+p.id)+.166*run*sin(phase-.79);
 if(tide){
  const water=f==='manta'||f==='medusa',hunter=f==='lynx'||f==='ranger';
  const crest=f==='falcon'||f==='fan',shell=f==='keep'||f==='crab';
  if(water){
   // A suspended crescent, seed pearls and a veil that streams out
   // behind the shoulders. Its colour stays separate from team marks.
   const sea=f==='manta'?0x4630a4:0x126578,foam=f==='manta'?0x70cafa:0x77f5d0;
   joint(0,.649,-.241,-.21,0,wind);
   for(const s of [-1,1]){
    for(let j=0;j<3;j++){
     const base=1.66-.64*j;
     joint(.367*s*sin(base),.379*cos(base),-.052,-.41,s*.091,s*(1.66-base));
     piece('crest',j===1?foam:b,0,.009,0,.077,.344,.11,0,0,0,jewel);
     if(detail)piece('gem',sea,0,.029,-.039,.047,.201,.063);
     end();
    }
    piece('gem',foam,s*.406,.033+.05*sin(phase+time*.5),.04,.106,.183,.112,0,time*.26,0,jewel);
   }
   end();
   for(let j=-2;j<=2;j++){
    const a=.47*j+wind,h=1.12-.093*abs(j);
    joint(.026*j,.53,-.184,.483+.352*run+.141*cos(time*.453+j),a*.29,a*.66);
    piece('sash',j===0?b:j%2?sea:c,0,-h*.51,-.052,.327,h,.159);
    if(detail)piece('sash',foam,0,-h*.526,-.106,.079,h*.873,.108);
    end();
   }
  }else if(shell){
   // Raised overlapping fossil shell with a crest along the spine.
   for(let j=0;j<4;j++){
    const h=.49-.121*j,w=.614-.056*j;
    piece('kite',b,0,h,-.164,w,.416,.241,-.23,0,0,steel);
    piece('kite',c,0,h+.043,-.192,w*.92,.389,.228,-.231);
    if(detail)piece('gem',0x98edff,0,h+.098,-.32,.081,.138,.05,0,0,0,jewel);
   }
   for(const s of [-1,1]){
    joint(.304*s,.548,-.036,-.321,.061,-.752*s);
    piece('crest',b,0,.113,0,.21,.493,.292,0,0,0,steel);
    piece('crest',c,0,.14,-.038,.168,.43,.303);
    end();
   }
  }else if(crest){
   for(const s of [-1,1])for(let j=0;j<4;j++){
    const len=(f==='falcon'?.872:1.014)-j*.067;
    joint(.138*s,.429,-.177,-.38-.42*run+wind,s*-.17,-s*(.51+.366*j+.09*sin(time*.43)));
    piece('vane',j%2?c:b,0,len*.377,0,.187,len,.147,0,s>0?0:PI,0,steel);
    if(detail)piece('saber',j%2?b:ivory,.03*s,len*.39,-.097,.041,len*.88,.046,-.197);
    end();
   }
  }else if(hunter){
   for(let j=0;j<3;j++){
    joint(-.107,.519,-.179,1.07+.321*run+.119*cos(time*.5+j),-.36,.249*j+.174+wind);
    piece('sash',j===1?b:0xb52849,0,-.54,0,.18,1.161-.14*j,.073);end();
   }
  }else{
   const fur=f==='wolf'||f==='bear';
   for(let s of [-1,1]){
    joint(.179*s,.46,-.105,.508+.582*run+wind,s*.08,s*.331);
    piece('sash',fur?0x542635:c,0,-.377,-.085,.446,1.022,.168);
    if(detail)piece('sash',b,-.131*s,-.398,-.142,.045,.986,.161);
    end();
    for(let j=0;j<3;j++){
     const mane=f==='wolf'?0xadb5d1:f==='bear'?0xe6ab6d:b;
     piece('crest',j===0?ivory:mane,s*(.196+j*.076),.53-j*.036,-.136,.167,.447,.168,-1.08-j*.39,0,-s*.651);
    }
   }
  }
 }else{
  const tech=f==='sapper'||f==='bulwark'||f==='diver'||f==='welder';
  const cape=f==='scout'||f==='wraith'||f==='warden'||f==='marshal';
  if(tech){
   const stripe=f==='bulwark'?0xf4b955:f==='diver'?0x4df6df:b;
   piece('shroud',ink,0,.493,-.088,.562,.249,.449);
   for(const s of [-1,1]){
    joint(.269*s,.447,-.038,.128,0,-s*.32);
    piece('shroud',iron,0,0,0,.214,.25,.37);
    piece('shroud',c,0,.031,0,.226,.214,.374);
    piece('shroud',stripe,0,.071,0,.192,.044,.377);
    end();
    band(stripe,s*.102,.319,-.281,.038,.169,.026,0,.402*s);
   }
   band(c,0,.197,-.28,.297,.083,.046);
   if(f==='sapper')for(let j=0;j<3;j++)piece('flute',j===1?iron:b,.188,.236+j*.102,-.261,.088,.202,.088,0,0,.94);
  }else if(cape){
   const lining={wraith:0xacebe0,warden:0xfdd386,marshal:0xe19057,scout:0x80dabc}[f];
   const long=f==='warden'||f==='wraith';
   joint(-.119,.531,-.18,.173+.36*run+wind,.26,-.298);
   piece('sash',lining,0,-.36,-.058,.466,long?1.208:.786,.137);
   piece('sash',c,0,-.326,-.093,.415,long?1.154:.722,.136);
   end();
  }else if(f==='ghillie'){
   for(let j=-4;j<=4;j++){
    const a=j*.293;
    piece('sash',j%2?0x455638:0x83833a,.358*sin(a),.323,-.241*cos(a),.213,.48+.211*cos(j*4),.099,.41,-a,a*.5);
   }
  }else{
   const scarf=f==='courier'?0xff6237:f==='climber'?0xde4169:0x97bdff;

   for(const s of [-1,1]){
    joint(.099*s,.508,-.153,.628+.331*run+wind,.278*s,.325*s);
    piece('sash',scarf,0,-.312,-.077,.152,s>0?.566:.918,.123);
    end();
   }
  }
 }
}

// One phase clock per athlete. The foot cycle is distance-driven, the
// spine balances above the planted leg, and the arms can independently
// interrupt their swing with a recorded play.
function figure(p,i,u,x,z,yaw,time,stride,run,action,pain,fallen,scale,channel,spawn,travel=0,reloadPhase=0,lean=0,steering=0,alert=u[9]>=0?1:0,ground=null){
 const mark=team[i<6?0:1],{coat:c,trim:b,form:f,weapon:k}=p;
 const w=lerp(1,p.w,tide?.87:.66)*(tide?.914:.831),h=lerp(1,p.h,.773)*1.036;
 const heavy=p.w>1.1,detail=quality>0&&(groundView()||px*scale>=24||opts.mode==='lineup');
 const near=detail&&(opts.mode==='model'||opts.mode==='lineup'||groundView()||px*scale>=60);
 const kind=action?.type,t=action?.phase??action?.release??0;
 const slash=kind==='SLASH',arrow=kind==='ARROW',dash=kind==='DASH';
 const cast=tide&&action&&!slash&&!arrow&&!dash,throwing=!tide&&action&&!['FIRE','RELOAD','PLANT','DISARM','BOMB'].includes(kind);
 const [push,twist,arc]=sampleClip('cut',slash?t:0);
 const [lift,reach,spellRoll]=sampleClip('spell',cast?t:0);
 const [raise,draw,arch]=sampleClip('loose',arrow?t:0);
 const [pull,climb,roll]=sampleClip('kick',kind==='FIRE'?t:0);
 const [load,mag,catchMag]=sampleClip('load',reloadPhase);
 const [pitch,extend,wind]=sampleClip('toss',throwing?t:0);
 const kick=action?.weight||0,rush=dash?kick:0;
 const actionBlend=tide?max(raise,lift,reach,kick,abs(push)):max(kick,load,channel);
 const ready=['lynx','wolf','climber','ghillie','ranger','scout'].includes(f);
 const floating=tide&&['manta','medusa'].includes(f),bow=k==='bow'||k==='crossbow';
 const tank=f==='keep'||f==='crab'||f==='bulwark';
 const breath=sin(time*(.33+.038*(p.id%5))+p.id*5);
 const cc=u[5]?1:0;
 // The feet stay planted. Transfer weight across the pelvis, with the
 // shoulders counterbalancing and the head leading into a change of aim.
 const quiet=1-clip(run+actionBlend+cc+pain+fallen);
 const pendulum=time*(heavy?.277:ready?.434:.346)+p.id*2.41;
 const settle=quiet*(1-.64*alert),shift=settle*(.71*sin(pendulum)+.29*sin(pendulum*1.87));
 const scan=settle*sin(.69*pendulum+.53*cos(pendulum))*sin(.48*pendulum);
 const bankTurn=steering*(1-clip(actionBlend+channel+fallen));
 // Quicker footwork on narrow frames, longer push-off for heavy builds.
 const strideLength=(heavy?2.58:2.32)*h,cycle=(stride/strideLength+p.id*.317)%1;
 const phase=tau*cycle,step=sin(phase)*run;
 const [side,bob,counter]=sampleClip('balance',cycle);
 const lateral=sin(travel),forward=cos(travel);
 const duck=(ready?.069:tank?.057:!tide?.043:.015)+channel*.25+.084*cc+.051*pain+.135*rush+.07*push;
 const rise=floating?.124+.05*sin(time*.46+p.id):run*bob;
 const hip=.848+rise-duck+.016*breath-.035*abs(shift);
 const sway=side*run+.064*shift+.024*breath*(1-run)+.034*push;
 const drive=.18*rush+.109*push+.075*reach;
 const ease=1-clip(run+actionBlend+load+pain+(opts.mode==='lineup'?0:alert));
 const inspecting=opts.mode==='model'||opts.mode==='lineup';
 const rest=tide?0:inspecting?1:ease*({bulwark:.39,marshal:.83,courier:.64,warden:.51,sapper:.71,diver:.36,rigger:.925,wraith:.47}[f]||.24);
 const bladed=tide?(bow?-.54:heavy?-.265:-.201):inspecting?-.296:-.397-.38*rest;
 const waist=bladed+counter*run*(tide?1:.48)+twist+.49*spellRoll-.48*arch+.68*wind+.123*shift+.153*bankTurn;
 const pitchBody=(ready?.129:tank?.158:.059)+run*forward*.189+.062*lean+
  .566*channel-.194*pain-.065*pull+drive-.06*lift+.024*breath+.044*scan;
 const bank=.066*step+.136*pain+.13*load+.18*twist+.16*run*lateral-.072*shift+.113*bankTurn;
 joint(x,.011,z,0,PI/2-yaw,0,scale*spawn);
 shade(.878);
 joint(0,0,0,-fallen*1.47,0,fallen*.14,w,h,w);
 for(const s of [-1,1]){
  const at=(cycle+(s<0?.5:0))%1;
  const [advance,up,toe]=sampleClip('step',at);
  const [short,low,flat]=sampleClip('creep',at);
  const walk=clip(1-run+.33*abs(lateral));
  const motion=floating?.33*run:run,progress=lerp(advance,short*.6,walk)*motion*strideLength/w/(ground?max(1,scale):1);
  const footLift=lerp(up,low,walk)*motion;
  const heel=lerp(toe,flat,walk)*motion*forward;
  const width=heavy?.19:ready?.17:.136;
  const spread=lerp(floating?.088:width,.1+.124*lateral*lateral,run);
  const stance=floating?.159:tide?(ready?.213:tank?.131:bow?.192:.107):.154+(p.id%3)*.023;
  const ankle=[s*spread-lateral*progress,.087+footLift+(floating?rise:0)+.042*abs(heel),
   progress*forward+s*stance*(1-run)+s*.108*channel];
  if(ground&&!fallen){
   // Fit the ankle before solving the knee. The display scale can be
   // several tiles per player on a folded phone.
   const a=joints[depth].elements;
   const dx=a[0]*ankle[0]+a[8]*ankle[2],dz=a[2]*ankle[0]+a[10]*ankle[2];
   const reach=groundReach(ground,x,z,dx,dz,.112);
   ankle[0]*=reach;ankle[2]*=reach;
  }
  const pelvis=[s*.107+sway,hip,drive-s*.04*step];
  const knee=hinge(pelvis,ankle,[s*(floating?.069:.24)-.34*lateral*run,.04,1],.414,.405);
  const trouser=tide?(floating?0x203045:0x322535):({courier:0x334870,rigger:0x5a3854,warden:0x71554a,scout:0x205357,
   ghillie:0x4b5c3b,wraith:0x555877,marshal:0x253651,sapper:0x64442a,climber:0x432854}[f]||0x2c3141);
  limb(pelvis,knee,ankle,heavy?.099:.083,trouser,tide?c:0x222538,detail);
  if(detail&&!tide){
   const a=pelvis.map((q,j)=>lerp(q,knee[j],.52)),b=pelvis.map((q,j)=>lerp(q,knee[j],.624));
   bone(ink,a,b,heavy?.24:.212);
   if(s>0){
    piece('shroud',0x202538,a[0]+.079,a[1]+.043,a[2]-.018,.117,.237,.169,.064);
    band(c,a[0]+.136,a[1]+.083,a[2],.019,.063,.157);
   }
  }
  joint(...ankle,heel,.17*s-.386*lateral*run);
  costumePart(p,'foot',near,footwear);
  end();
  if(!floating)piece('disk',0x0d121d,ankle[0],.02,ankle[2],.324,1,.514,0,0,0,shadow);
  const guard=tide?c:0x30384a;
  const kneeHeight=tide?.167:.142;
  piece('shroud',guard,knee[0],knee[1],knee[2]+.069,.141,kneeHeight,.093,.16,0,.07*s);
  if(detail){
   const low=ankle.map((q,j)=>lerp(q,knee[j],.15));
   const high=ankle.map((q,j)=>lerp(q,knee[j],.71));
   const above=ankle.map((q,j)=>lerp(q,knee[j],.803));
   bone(ink,low,high,.181,'greave',.183);
   bone(tide?b:0x525b6a,high,above,.188);
   if(tide){
    enamel(b,knee[0],knee[1]+.014,knee[2]+.116,.106,.139,.034,s*.08);
    enamel(guard,knee[0],knee[1]+.019,knee[2]+.126,.082,.1,.032,s*.08);
    bone(b,[low[0],low[1],low[2]+.094],[high[0],high[1],high[2]+.094],.018,'saber');
   }else{
    for(let j=-1;j<=1;j++)band(j?0x596273:b,knee[0],knee[1]+j*.034,knee[2]+.116,.087,.009,.016);
   }
   if(!tide)band(s<0?c:ink,s*.196+sway,hip-.114,drive,.096,.198,.144);
  }
 }
 joint(sway,hip,drive,pitchBody,waist,bank);
 costumePart(p,'torso',near,tailor);
 tails(p,time,run,phase,detail,near);
 mantle(p,time,run,phase,detail);
 if(!tide)fieldPack(p,mark,detail);
 joint(0,.729,.052,-pitchBody*.67+.54*channel+.12*cc+.014*cos(time*.41+p.id),
  -.78*waist+.067*breath-.049*step+.238*scan-.239*bankTurn,-.65*bank,.904/w,.943,.904/w);
 headpiece(p,mark,detail);end();
 // Weapon placement relative to the relaxed shoulder, including the
 // support hand on a rifle. Do not rotate the fired barrel with the gait.
 const grip=[(inspecting?.163:.102)+.036*step,.435+.018*step-.308*channel+.096*load-(inspecting?.21:.165)*rest,.331-.068*pull-.09*load-(inspecting?.015:.061)*rest];
 const gunX=-pitchBody-.183*climb-.52*load+.48*channel+.51*rest,gunY=-waist-(inspecting?1.77:.99)*rest,gunZ=-bank+.64*load-.083*roll;
 const [tap,drag,press]=sampleClip('link',(time*.32)%1);
 const support=u[7]===0?.054:u[7]===1?.222:u[7]===3?.396:.328;
 for(const s of [-1,1]){
  const active=s>0||['knives','tower','axes','claw'].includes(k);
  const shoulder=[.217*s,.452+.03*breath-.031*load*s+.019*shift*s,.013];
  const [out,high,far]=sampleClip('sprint',(cycle+(s<0?.5:0))%1);
  const swing=run*(1-clip(actionBlend));
  let hand,rx,ry,rz;
  if(tide){
   const staff=['orb','lotus','bloom','pole'].includes(k);
   const guard=k==='tower'&&s<0;
   const idle=staff?.221:guard?.311:bow?.188:ready?.146:heavy?.193:.096;
   const guardZ=guard?.321:staff?.226:bow?.246:ready?.275:.169;
   hand=[(lerp(.318,out,swing)+.059*abs(twist))*s,
    lerp(idle,high,swing)+.035*breath+.041*s*step+.065*shift*s,
    lerp(guardZ,far,swing*(active?.66:1))+.054*scan*s];
   if(slash){
    hand[1]+=(s>0?.341:.156)*kick-.132*arc;
    hand[2]+=(s>0?.329:-.164)*push;
   }
   if(arrow){
    hand[0]=lerp(hand[0],s>0?.192:.121,raise);
    hand[1]=lerp(hand[1],s>0?.476:.521,raise);
    hand[2]=lerp(hand[2],s>0?.536:.329,raise)-(s<0?.218*draw:0);
   }
   if(!active){
    if(staff){hand[0]-=.091*ease;hand[1]+=.159*ease;hand[2]+=.139*ease}
    if(bow){hand[0]+=.212*ease;hand[1]+=.076*ease}
    if(f==='bear'||f==='wolf'){hand[1]+=.253*ease;hand[2]+=.123*ease}
   }
   if(active&&heavy)hand[1]+=.093*ease;
   hand[1]+=lift*(s>0?.493:.274)+.083*rush;
   hand[2]+=reach*(s>0?.236:.31)+.094*rush;
   rx=(staff?.042:bow?.19:ready?.893:guard?.18:.462)-.42*ease*(heavy&&s>0?1:0)+arc+.31*step*s-.55*lift+.132*shift+.68*reach-.27*raise;
   ry=bow?-.86*waist:.362*twist+.143*s;
   rz=-s*(guard?.11:staff?.23:.41)-.116*ease*sin(p.id*1.379)-.14*step+.518*twist+.37*spellRoll+.037*breath+.107*scan;
  }else{
   if(s>0){
    hand=grip.slice();hand[1]+=.406*pitch;hand[2]+=.494*extend;
   }else{
    const fore=new T.Vector3(inspecting?.048:-.029,-.04,support).applyEuler(euler.set(gunX,gunY,gunZ,'YXZ'));
    hand=[grip[0]+fore.x-.205*mag,grip[1]+fore.y-.299*mag-.056*catchMag,grip[2]+fore.z-.167*mag-.113*catchMag];
    if(channel||throwing)hand=[-.166,.137+.169*pitch,.274];
   }
   rx=gunX;ry=gunY;rz=gunZ;
   if(channel){
    hand=s>0?[.1,.211+.028*press,.378]:[-.096+.085*drag,.223+.079*tap,.327+.045*press];
    rx=-pitchBody+.27;ry=-waist;rz=-.13*s;
   }
   if(s<0&&mag>.18&&!channel&&!throwing){
    piece('receiver',ink,hand[0],hand[1]+.035,hand[2],.071,.152,.078,-.13,.17,-.077);
    piece('slab',brass,hand[0],hand[1]+.106,hand[2],.066,.022,.076);
   }
  }
  const elbow=hinge(shoulder,hand,[s*(heavy?.819:.54),-.87,-.71],.298,.302);
  limb(shoulder,elbow,hand,heavy?.081:.071,!tide&&['courier','climber'].includes(f)?p.skin:c,tide?hide:ink,detail);
  if(tide){
   const pad=heavy?.194:.138;
   piece('plate',c,...shoulder,pad,.124,.139,0,0,s*.312,steel);
   piece('plate',pain>.46?hot:c,shoulder[0],.467,.006,pad*.94,.121,.142,0,0,s*.381);
  }else{
   const a=shoulder.map((v,j)=>lerp(v,elbow[j],.22));
   const mid=shoulder.map((v,j)=>lerp(v,elbow[j],.366));
   bone(pain>.46?hot:s<0?c:mark,a,mid,.159,'greave',.161);
   if(s===1&&detail)bone(mark,mid,shoulder.map((v,j)=>lerp(v,elbow[j],.421)),.157);
  }

  if(near){
   const seg=t=>hand.map((v,j)=>lerp(v,elbow[j],t));
   bone(tide?c:ink,seg(.141),seg(.635),.146,'greave',.147);
   for(const j of [.214,.58])bone(tide?b:iron,seg(j),seg(j+.055),.15);
   bone(tide?iron:c,seg(.399),seg(.493),.156);
  }
  if(detail){
   const endBand=hand.map((v,j)=>lerp(v,elbow[j],.254));
   bone(tide?b:0x414b59,hand,endBand,.128,'greave',.147);
   if(!near)enamel(tide?mark:iron,s*.248,.465,-.116,.083,.118,.034,PI);
  }
  joint(...hand,rx,ry,rz);
  costumePart(p,s>0?'right':'left',near,(d,kit)=>costumeGlove(d,kit,s,active));
  if(active){
   if(tide){
    weapon(p,s,draw,near);
    if(cast&&s>0)spellFocus(k,kind,lift,time);
   }else if(channel)terminal(D.frames[Math.floor(time)].bomb==='PLANTING',time,near);
   else if(throwing)device(kind,action.phase,b);
   else gun(u[7],(action?.flash||0)*opts.fx,b,near,mag);
  }
  end();
 }
 end();end();end();
}

// Offline layout audit. These are the real projection and caption functions
// on a 2D canvas. The separate studio-check captures exercise WebGL.
()=>{
 const phases=new Set();
 let meters=0,checked=0,frames=0,hidden=0,actions=0,farming=0,dual=0,abilities=0;
 for(const rotation of [7,0])for(const d of replays){
  D=d;W=d.width;H=d.height;tide=d.tide;rigs=d.cast.map(design);footprints=new Map();
  for(const [w,h] of [[400,703],[920,299],[860,756],[946,715],[400,296]]){
   sw=w;sh=h;canvas.width=w;canvas.height=h;lastLayout=null;
   opts={mode:'map',rotation,vision:-1,size:1,zoom:1,names:true,characters:true,font:1};
   for(const [k,f] of d.frames.entries()){
    function ensure(pass,issue){
     if(!pass)throw Error(D.venue+' '+w+'x'+h+' at '+k+' · '+issue);
    }
    camera(f,k,k);
    const size=modelSize();
    ensure(size*px>=18.99,'full map actor scale');
    // A screen resize must not rotate the fight. Check the actual projection,
    // including how much of a standing rig shows between head and feet.
    const [x,y]=project(cx,cz);
    const [east,ey]=project(cx+1,cz),[sx,south]=project(cx,cz+1);
    if(rotation===7)ensure(east>x&&ey<y&&sx>x&&south>y&&Math.abs(east-sx)<.01,'diagonal');
    else ensure(east>x&&south>y&&Math.abs(ey-y)+Math.abs(sx-x)<.01,'north up');
    ensure(y-project(cx,cz,size*1.6)[1]>21,'body visible in profile');
    if(tide){
     const lane=d.sites[0];
     const [bx,by]=project(...cell(lane[0])),[rx,ry]=project(...cell(lane.at(-1)));
     if(rotation===7)ensure(by>y&&ry<y,'diagonal bases');
     else ensure(bx<x&&by>y&&rx>x&&ry<y,'base orientation');
    }else{
     const sites=d.sites.map(n=>{const [a,b]=project(...cell(n));return rotation===7?a-b/tilt:a});
     ensure(sites.every((s,i)=>!i||s>sites[i-1]),'site order');
    }
    ensure(fortressSize(1)*px>=8.99,'tower scale');
    const visibleActors=f.u.map((u,i)=>[i,u,u[0]/32,u[1]/32,size]).filter(v=>v[1][2]>0);
    for(const detailed of [false,true]){
     opts.details=detailed;
     overview(f,k,visibleActors);frames++;
     const objective=bombInfo(f);
     if(detailed&&w===400&&h===703){
      ensure(overviewCards.length===12&&overviewCards.every(c=>c.i<6?c.y+c.h<h/2:c.y>h/2),'portrait roster rows');
      ensure(overviewTags.filter(Boolean).every(c=>!c.detailed),'simple names on field');
     }
     for(const p of visibleActors){
      const [,head]=project(p[2],p[3],size*1.92);
      ensure(head>=(tide?0:52)&&project(p[2],p[3])[1]<sh,'room for bodies and bomb meter');
      if(tide){
       const tag=overviewTags[p[0]],pt=project(p[2],p[3],size*2.08);
       ensure(tag?.fixed&&Math.abs(tag.x+tag.w/2-pt[0])<.001&&Math.abs(tag.y+tag.h+plaqueLift(p[0])-pt[1])<.001,'drifting hero tag');
      }
      checked++;
      const card=overviewCards.find(a=>a.i===p[0]);
      ensure(card&&card.info.name===titleOf(p[0]),'identity');
      if(!detailed)ensure(!card.detailed&&!card.portrait&&card.h<=21,'compact mode');
      if(!tide)ensure(card.info.action===p[1][12]&&!!card.info.action,'equipped gun');
      if(card.info.bomb){
       ensure(card.i===objective.id,'obsolete holder');
       if(f.bomb!=='CARRIED')ensure(!card.info.target,'shooting during a bomb task');
      }
     }
     if(objective?.id>=0)ensure(overviewCards.some(c=>c.i===objective.id&&c.info.bomb===objective.tag),'missing bomb task');
     const slots=[...new Set([...overviewCards,...overviewTags.filter(Boolean)])];
     const bar=taskBar(f,k,objective);
     if(bar){
      meters++;
      ensure(Math.abs(bar.x+bar.w/2-w/2)<.01&&bar.y+bar.h<=52,'meter position');
      ensure(bar.fraction===objective.progress,'meter value');
      ensure(slots.every(c=>overlap(c,bar,0)<=1),'label over meter');
     }
     for(const [i,c] of slots.entries()){
      // Fixed hero text may intersect a neighbour when two heroes overlap.
      // Check the exact anchor above. Continue to audit every action card.
      if(c.fixed)continue;
      ensure(c.x>=0&&c.y>=0&&c.x+c.w<=w&&c.y+c.h<=h,'card outside screen');
      for(let j=i+1;j<slots.length;j++)if(!slots[j].fixed)ensure(overlap(c,slots[j],0)<=1,'overlap '+c.i+' and '+slots[j].i);
     }
    }
    if(w!==400||h!==703)continue;
    if(tide){
     for(const p of f.p)if(p[1]===0){
      ensure(p[6].length===5&&p[6].reduce((a,b)=>a+b,0)===p[4],'individual HP');
      ensure(D.sites[p[9]].includes(p[3]),'road');
      const rank=ranks(p,null,0,D.maps[f.map]);
      for(let i=0;i<5;i++)ensure(foot(rank,i).every(Number.isFinite),'formation');
     }
     for(const v of f.shots)if(v[6]>=0&&v[7]>=0){
      ensure(v[5]>0&&v[8]>=0&&v[8]<5,'hero hitting a minion');farming++;
     }
    }
    if(!tide){
     const state=bombInfo(f);
     phases.add(state.phase);
     const [carrier,drop,site,fuse,ready,cutter,cut]=f.relay;
     const bar=taskBar(f,k+.5,state);
     if(bar){
      const next=d.frames[k+1]?.relay;
      const n=bar.plant?4:6;
      const advances=next && next[n]===f.relay[n]+1 && next[bar.plant?0:5]===state.id;
      ensure(bar.fraction===(f.relay[n]+(advances?.5:0))/n,'progress during interruption or seek');
     }
     if(f.bomb==='CARRIED')ensure(state.id===carrier&&state.tag==='Bomb','carrier');
     if(f.bomb==='PLANTING')ensure(state.id===carrier&&state.progress===ready/4,'planting');
     if(f.bomb==='PLANTED')ensure(state.id===-1&&state.message.includes('Bomb planted'),'plant');
     if(f.bomb==='DEFUSING')ensure(state.id===cutter&&state.progress===cut/6,'defusing');
     if(f.bomb==='DEFUSED')ensure(cut===6&&state.id===cutter,'defused');
     if(f.bomb==='DROPPED')ensure(drop>=0&&state.id===-1,'dropped');
     if(f.bomb==='EXPLODED')ensure(fuse===0&&state.id===-1,'exploded');
    }
    if(d===replays[1]&&k===29){
     dual++;
     for(const [i,gun,foe] of [[6,'Talon','Saber'],[0,'Vale','Krait']]){
      const row=overviewCards.find(c=>c.i===i).info;
      ensure(row.action===gun&&row.target===foe,'return fire');
     }
    }
    if(d===replays[5]&&k===8){
     abilities++;
     const caster=overviewCards.find(c=>c.i===3).info;
     ensure(caster.action==='Snow Wake'&&caster.target==='Croma','caster and target');
    }
    opts.details=false;
    for(let side=-1;side<2;side++){
     opts.vision=side;
     const objective=bombInfo(f);
     if(!tide){
      const acting=f.bomb==='PLANTING'?f.relay[0]:f.bomb==='DEFUSING'?f.relay[5]:-1;
      ensure(!!taskBar(f,k,objective)===(acting>=0&&sent(f,acting)),'meter through fog or after task');
     }
     if(objective?.id>=0)ensure(sent(f,objective.id),'hidden carrier or defender');
     const records=latest(f,k);
     for(const item of records)if(item){
      const ev=item.event;
      ensure(ev[0]<=k&&k-ev[0]<=4,'action time');
      ensure(sent(f,ev[1])&&sent(f,ev[2])&&item.targets.every(j=>sent(f,j)),'hidden target');
      ensure(item.targets.every(j=>((ev[1]<6)===(j<6))===item.aid),'friendly attack');
      ensure(ev[9]!=='Aegis ends','shield expiry');
      if(item.targets.length)actions++;
     }
     for(let i=0;i<12;i++)if(side>=0&&!sent(f,i)){
      hidden++;ensure(!records[i],'unseen actor');
     }
    }
    opts.vision=-1;
   }
  }
 }
 if(!dual||!abilities||farming<20||phases.size!==8)throw Error('Missing fixture coverage');
 return {meters,checked,frames,hidden,actions,farming,phases:[...phases]};
}

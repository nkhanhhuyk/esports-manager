// Offline layout audit. These are the real projection and caption functions
// on a 2D canvas. The separate studio-check captures exercise WebGL.
()=>{
 let checked=0,frames=0,hidden=0,actions=0;
 for(const d of replays){
  D=d;W=d.width;H=d.height;tide=d.tide;footprints=new Map();
  for(const [w,h] of [[400,703],[920,299],[860,756],[946,715],[400,296]]){
   sw=w;sh=h;canvas.width=w;canvas.height=h;lastLayout=null;
   opts={mode:'map',rotation:0,vision:-1,size:1,zoom:1,names:true,characters:true,font:1};
   for(const [k,f] of d.frames.entries()){
    function ensure(pass,issue){
     if(!pass)throw Error(D.venue+' '+w+'x'+h+' at '+k+' · '+issue);
    }
    camera(f,k,k);
    const size=modelSize();
    ensure(size*px>=18.99,'full map actor scale');
    ensure(fortressSize(1)*px>=8.99,'tower scale');
    const visibleActors=f.u.map((u,i)=>[i,u,u[0]/32,u[1]/32,size]).filter(v=>v[1][2]>0);
    overview(f,k,visibleActors);frames++;
    for(const p of visibleActors){
     checked++;
     const card=overviewCards.find(a=>a.i===p[0]);
     ensure(card&&card.info.name===titleOf(p[0]),'identity');
     if(!tide)ensure(card.info.action===p[1][12]&&!!card.info.action,'equipped gun');
    }
    const slots=[...new Set([...overviewCards,...overviewTags.filter(Boolean)])];
    for(const [i,c] of slots.entries()){
     ensure(c.x>=0&&c.y>=0&&c.x+c.w<=w&&c.y+c.h<=h,'card outside screen');
     for(let j=i+1;j<slots.length;j++)ensure(overlap(c,slots[j],0)<=1,'overlap '+c.i+' and '+slots[j].i);
    }
    if(w!==400||h!==703)continue;
    if(d===replays[1]&&k===76){
     for(const [i,gun,foe] of [[5,'Rumble','Krait'],[6,'Crane','Gaze'],[2,'Bolt','Krait']]){
      const row=overviewCards.find(c=>c.i===i).info;
      ensure(row.action===gun&&row.target===foe,'return fire');
     }
    }
    if(d===replays[5]&&k===46){
     const caster=overviewCards.find(c=>c.i===2).info;
     ensure(caster.action==='Dawn Circuit'&&caster.target==='Glain','caster and target');
    }
    for(let side=-1;side<2;side++){
     opts.vision=side;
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
 return {checked,frames,hidden,actions};
}

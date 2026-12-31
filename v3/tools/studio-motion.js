// Run against exported game recordings without a WebGL draw per sample.
()=>{
 const ensure=(v,label)=>{if(!v)throw Error('Motion · '+label)};
 let units=0,constrained=0,continuous=0,positions=0,stops=0,steps=0,reloads=0,meshes=0;
 const kinds=new Set();
 for(const name of ['balance','step','sprint','creep','link']){
  const begin=sampleClip(name,0),end=sampleClip(name,1);
  ensure(begin.every((v,i)=>v===end[i]),name+' loop');
 }
 for(const name of ['loose','spell','cut','load','toss','kick']){
  for(const t of [0,1])ensure(sampleClip(name,t).every(v=>v===0),name+' must return to rest');
 }
 const ground=sampleClip('step',0)[0];
 let slip=0;
 for(let j=0;j<=30;j++){
  const phase=j/100,[advance,rise]=sampleClip('step',phase);
  slip=max(slip,abs(advance+phase-ground));
  ensure(rise<.001,'grounded foot');
 }
 ensure(slip<.007,'sliding foot '+slip);
 for(const d of replays){
  clearCast();
  D=d;W=d.width;H=d.height;tide=d.tide;rigs=d.cast.map(design);
  tracks=motionTracks();px=65;quality=2;
  opts={mode:'follow',vision:-1,fx:1,size:1};
  for(let i=0;i<12;i++){
   if(inspectedSlot(i,0)>=6||inspectedSlot(i,1)<6||inspectedSlot(i,-1)!==i)throw Error('Vision');
   const acts=tracks[i].flatMap(({act},k)=>act&&act[0]===k&&d.frames[k].u[i][2]?[k]:[]);
   for(const t of [0,d.frames.length-1,...acts]){
    const beat=nextBeat(i,t);
    ensure(acts.length?Math.floor(beat)===(acts.find(v=>v>t)??acts[0]):beat===null,'Jumping action');
   }
  }
  for(const [k,f] of d.frames.entries()){
   const b=d.frames[min(k+1,d.frames.length-1)];
   const map=d.maps[f.map],open=(x,z)=>x>=0&&z>=0&&x<W&&z<H&&!'#+'.includes(map[Math.floor(x)+Math.floor(z)*W]);
   if(tide)for(const p of f.p)if(p[1]===0){
    const q=b.p.find(other=>other[0]===p[0]);
    for(const mix of [0,.25,.5,.75]){
     const group=ranks(p,q,mix,map);
     for(const size of [.69,1.2,1.95]){
      group.size=size;
      for(let i=0;i<5;i++)if(p[6][i]){
       const [x,z]=foot(group,i);
       ensure(open(x,z),'minion inside scenery');
       if(Math.hypot(x-group.x,z-group.z)<size*(i<3?.115:1.42))constrained++;
       units++;
      }
     }
    }
   }
   for(const [i,u] of f.u.entries()){
    const v=b.u[i],start=movement(f,b,k,k,i);
    ensure(start.x===u[0]/32&&start.z===u[1]/32,'recorded tile');
    if(start.reload>0)reloads++;
    ensure(start.act?.type!=='BOMB','bomb treated as a throw');
    if(start.channel&&!start.fallen&&u[2])ensure(['Planting','Defusing'].includes(describePose(i,k,start,u)),'interaction label');
    if(!u[2]||!v[2])continue;
    const end=movement(f,b,k,k+1,i);
    ensure(abs(wrap(end.yaw-(abs(u[0]-v[0])+abs(u[1]-v[1])>192?start.yaw:v[8]*.001)))<1e-6,'missed final bearing');
    if(k&&d.frames[k-1].u[i][2]&&abs(start.steering)>.01){
     const incoming=pathFrame(d.frames[k-1],f,k-1,k,i);
     ensure(abs(incoming.steering-start.steering)<1e-6,'jerk at turn');
     continuous++;
    }
    let dist=start.stride;
    for(const blend of [.1,.5,.97]){
     const m=movement(f,b,k,k+blend,i);
     ensure(abs(wrap(m.yaw-start.yaw))<=abs(wrap(end.yaw-start.yaw))+1e-6,'bearing overshoot');
     ensure(Number.isFinite(m.travel+m.yaw+m.stride+m.run+m.x+m.z),'non-finite pose');
     ensure(m.stride>=dist-.00001,'backward clock');dist=m.stride;
     ensure(abs((m.x*32-u[0])*(v[1]-u[1])-(m.z*32-u[1])*(v[0]-u[0]))<.0001,'cut corner');
     if(u[0]===v[0]&&u[1]===v[1]){ensure(!m.run,'running in place');stops++}else steps++;
     positions++;
    }
    if(start.act)kinds.add(start.act.type);
   }
  }
  // Execute the continuous surface path for an entire visible roster.
  for(const k of [0,Math.floor(d.frames.length/2)]){
   const f=d.frames[k],b=d.frames[k+1];people.begin();
   for(let i=0;i<12;i++){
    const m=movement(f,b,k,k+.4,i);
    perform(rigs[i],i,f.u[i],m,modelSize(),k+.4);
   }
   people.flush();
   const surface=stage.children.find(c=>c.isMesh&&!c.isInstancedMesh);
   ensure(surface?.visible&&surface.geometry.drawRange.count>0,'clothing missing');
   for(const attr of Object.values(surface.geometry.attributes))ensure(attr.array.every(Number.isFinite),'broken clothing');
   meshes++;
  }
  people.begin();people.flush();
  ensure(!stage.children.some(c=>c.isMesh&&c.visible),'stale character after a camera change');
 }
 ensure(groundReach('.#....',.5,.5,2,0,.1)<.25,'offset crossed a thin wall');
 ensure(units&&constrained&&continuous&&stops&&steps&&reloads&&kinds.has('SLASH')&&kinds.has('FIRE'),'missing action coverage');
 return {units,constrained,continuous,positions,steps,stops,reloads,meshes,slip,actions:kinds.size};
}

// Lens geometry for every live Operative, including halfway between ticks.
// Exercise the thin-wall check in addition to selected WebGL captures.
()=>{
 let samples=0,retracted=0,smoke=0,blockedViews=0,finishes=0,aimed=0,approaches=0,obscured=0,previews=0;
 for(const d of replays.filter(d=>!d.tide)){
  D=d;W=d.width;H=d.height;tide=false;
  rigs=d.cast.map(design);tracks=motionTracks();
  for(const [k,f] of D.frames.entries()){
   const map=D.maps[f.map],b=D.frames[Math.min(k+1,D.frames.length-1)];
   for(const n of f.smoke){
    const [x,z]=cell(n);
    if(!blocked(f,x-1,z,x+1,z))throw Error('Smoke failed to obscure contact');
    smoke++;
   }
   for(const [i,u] of f.u.entries()){
    if(u[2]<=0)continue;
    following=i;opts.vision=Math.floor(i/6);
    const hit=lensHit(f,k,i),v=b.u[i];
    if(hit){
     if(lensHit({...f,smoke:[hit[7]]},k,i))throw Error('Shot exposed through smoke');
     opts.vision=1-opts.vision;
     if(lensHit(f,k,i))throw Error('Opposing camera learned a shot position');
     opts.vision=1-opts.vision;
     if(hit[14]&&!sent(f,hit[2]))finishes++;
    }
    const next=lensHit(b,k+1,i);
    if(next?.[14]&&!sent(f,next[2])){
     const j=next[2],seen=[false,false];
     sw=740;sh=414;
     for(let n=0;n<20;n++){
      const t=k+n/20,m=movement(f,b,k,t,i);
      const p=approach(f,b,k,t,i,j,m,next);
      if(!p)continue;
      if(n===0||!exposed(f,m.x,m.z,p.x,p.z)||!exposed(b,m.x,m.z,p.x,p.z))
       throw Error('Premature sighting');
      const cell=Math.floor(m.x)+W*Math.floor(m.z);
      if(approach({...f,smoke:[cell]},b,k,t,i,j,m,next))throw Error('Approach in smoke');
      if(approach(f,b,k,t,i,j,m,null))throw Error('Unconfirmed casualty');
      opts.vision=1-opts.vision;
      if(approach(f,b,k,t,i,j,m,next))throw Error('Opposing lens leaked contact');
      opts.vision=1-opts.vision;
      for(const third of [false,true]){
       const lead=n/20>.57?{x:p.x,z:p.z,y:contactHeight(next)}:null;
       aimCamera(f,m,third,hit,n/20,lead);
       if(!blocked(f,eyes.position.x,eyes.position.z,p.x,p.z)&&screen(p.x,p.z,.87)){
        seen[Number(third)]=true;previews++;
       }
      }
     }
     if(f.smoke.some(n=>!b.smoke.includes(n))&&blocked(f,...cell(next[6]),...cell(next[7]))){
      if(seen.some(Boolean))throw Error('Saw through departing smoke');
      obscured++;
     }else{
      if(!seen.every(Boolean))throw Error('Missing approach '+d.venue+' '+k+' player '+i);
      approaches++;
     }
    }
    for(const alpha of [0,.5]){
     const blend=!v[2]||!sent(b,i)||abs(u[0]-v[0])+abs(u[1]-v[1])>192?0:alpha;
     const x=lerp(u[0],v[0],blend)/32,z=lerp(u[1],v[1],blend)/32;
     const pose={x,z,yaw:u[8]*.001+wrap((v[8]-u[8])*.001)*blend,run:0,stride:0,channel:0};
     for(const [w,h] of [[400,703],[920,299],[860,756],[946,715]]){
      sw=w;sh=h;
      for(const third of [false,true]){
       aimCamera(f,pose,third,hit,alpha);
       if(hit&&(hit[15]||hit[13])&&!alpha){
        const p=screen(...contactPoint(hit),contactHeight(hit));
        if(!p||abs(p[0]-w/2)>.01||abs(p[1]-h/2)>.01)throw Error('Lens missed recorded impact');
        aimed++;
       }
       const eye=eyes.position;
       const context=d.venue+' tick '+k+' operator '+i+' mix '+alpha+' '+w+'x'+h;
       if(!eyes.matrixWorld.elements.every(Number.isFinite))throw Error('Non-finite view '+context);
       if(hard(map,eye.x,eye.z)||blocked(f,x,z,eye.x,eye.z,true))throw Error('Wall crossing '+context);
       if(!third&&(eye.x!==x||eye.z!==z))throw Error('Detached eyes '+context);
       if(third&&shoulderDistance<3)retracted++;
       samples++;
      }
     }
    }
    if(u[9]>=0&&!sent(f,u[9]))blockedViews++;
   }
  }
 }
 if(!retracted||!samples||!smoke||!finishes||!aimed||!approaches||!obscured)throw Error('Missing camera fixtures');
 return {samples,retracted,smoke,blockedViews,finishes,aimed,approaches,obscured,previews};
}

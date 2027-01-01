// Test-only assertions, executed by the offline capture host. Readbacks here include
// synchronization with the software GPU. Never interpret these as phone FPS.
async () => {
 const stats={}, gl=gfx.getContext(), pixel=new Uint8Array(4);
 const check=(ok,reason)=>{if(!ok)throw Error(reason)};
 const before=JSON.stringify(replays);
 const measure=(mode,id,tick,vision,zoom=1)=>{
  const start=performance.now();
  seek(tick,{mode,id,zoom,vision,quality:1,rotation:7});
  gl.readPixels(0,0,1,1,gl.RGBA,gl.UNSIGNED_BYTE,pixel);
  check(gl.getError()===gl.NO_ERROR,'GL error');
  const ms=performance.now()-start;
  return {ms,calls:gfx.info.render.calls,triangles:gfx.info.render.triangles,...gfx.info.memory};
 };
 const game=async n=>{
   if(which!==n)launch(n);
   while(!pilot.ready)await new Promise(resolve=>requestAnimationFrame(resolve));
 };
 // Full-map fog cannot activate an unseen character even for the silhouette pass.
 window.vw=400;window.vh=580;
 await game(9);
 for(const side of [0,1]){
   for(const t of [4,19,40]){
     measure('map',4,t,side);
     for(const n of pilot.active()){
       const i=D.cast.findIndex(o=>o[1]===n);
       check(i>=0&&sent(D.frames[t],i),'visibility '+n);
     }
   }
 }
 const render=()=>window.take([9,'pose',4,23.625,1,0,-1,360,420])[0];
 const initial=render();
 measure('pose',4,14.29,-1);
 check(render()===initial,'pose changed on rewind');
 // take() sets the test viewport for the pose shot. Restore the intended
 // dimensions before timing, and alternate which cast goes first per tick.
 window.vw=400;window.vh=580;
 for(const enabled of [false,true]){
   pilot.enabled=enabled;
   measure('map',4,20,-1);
   stats[enabled?'candidate':'legacyCast']=[];
 }
 stats.viewport=[sw,sh];
 check(sw===400&&sh===580,'unexpected sample viewport');
 stats.order='alternating, legacy first on even samples';
 for(let i=0;i<16;i++){
  for(const enabled of (i%2?[true,false]:[false,true])){
   pilot.enabled=enabled;
   const row=measure('map',4,20+i*.25,-1);
   stats[enabled?'candidate':'legacyCast'].push(row);
  }
 }
 pilot.enabled=true;
 measure('map',4,23.75,-1);
 check(pilot.active().length===2,'missing candidate in clash');
 // Inspect skinned bounds in motion and validate wrist transforms.
 const live=stage.children.filter(o=>o.visible&&o.getObjectByName('Grip'));
 check(live.length===2,'root count');
 for(const root of live){
   check(root.getObjectByName('Grip').matrixWorld.elements.every(Number.isFinite),'bad socket');
   check(['Near','Mid','Far'].filter(id=>root.getObjectByName(id).visible).length===1,'LOD overlap');
 }
 const draws=stats.candidate;
 check(draws[0].textures===draws.at(-1).textures,'texture growth');
 pilot.dispose();
 check(live.every(obj=>!obj.parent)&&!pilot.active().length,'retained body');
 measure('map',4,23,-1);
 check(!pilot.active().length,'fallback not used');
 check(JSON.stringify(replays)===before,'changed replay');
 check(THREE.REVISION==='160','release');
 stats.jsHeap=performance.memory?.usedJSHeapSize;
 stats.context=gl.getParameter(gl.VERSION);
 stats.voidCalls=gfx.info.render.calls;
 return stats;
}

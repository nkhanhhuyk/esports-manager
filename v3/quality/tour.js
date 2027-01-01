// Optional first-open framing for the review copy. Retain the stock map,
// chapter selector, play, pause, camera gestures and observer visibility.
by('quality').selectedIndex=2;
const openStudy=label=>{
 const i=studyCuts.findIndex(c=>c[0]===label);
 if(i<0)throw Error('Unknown study shot '+label);
 study.value=String(i);
 study.onchange();
};
studyCuts.push(['Belt · approach',7,5,'third',2,1],
 ['Belt · sight',7,5,'first',40.15,1],['Willow · advance',6,4,'follow',16,1.35]);
// Inspect the near LOD in the real Three.js scene with the same replay loadout.
for(const [name,chapter,slot] of [['Willow',6,4],['Suri',6,9],['Belt',7,5],['Tide',7,8]]){
 studyCuts.push([name+' · portrait',chapter,slot,'model',7,2]);
}
for(const [i,[title]] of studyCuts.entries()){
 if(i+1>=study.options.length)study.add(new Option(title,i));
}
const previousWire=by('wire').onclick;
by('wire').onclick=()=>{
 by('wire').onclick=previousWire;
 openStudy('Belt · approach');
};
// A narrow follow view could show Willow but cut off the end of the arc.
// Use only an already visible impact cell. Never sample a future position.
window.frameExchange=(f,k,t,x,z,width)=>{
 if(!tide||opts.mode!=='follow'||!sent(f,opts.id))return [x,z,width];
 const event=tracks[opts.id][k].act;
 if(!event)return [x,z,width];
 const [at,actor,target,,,,from,to]=event, age=t-at;
 if(age<0||age>=4||actor!==opts.id||target<0||target>=12||target===actor||
    !sent(f,target)||!sent(D.frames[at],actor)||!sent(D.frames[at],target)||from<0||to<0)
    return [x,z,width];
 const [tx,tz]=cell(to);
 const dx=tx-x,dz=tz-z;
 if(Math.hypot(dx,dz)>8)return [x,z,width];
 const bias=smooth(clip(age/.5))*smooth(clip((4-age)/2));
 const right=abs(dx*cos(az)-dz*sin(az));
 const depth=abs(dx*sin(az)+dz*cos(az))*tilt;
 // Allow for the characters, health bars and HUD on a short landscape display.
 const required=max(right+2.15,(depth+2.29)*sw/sh);
 const lift=.56*sqrt(1-tilt*tilt)/tilt;
 return [x+(dx*.46-lift*sin(az))*bias,z+(dz*.46-lift*cos(az))*bias,
   lerp(width,max(width,required),bias)];
};
openStudy('Willow · lane arc');

// Drag only in the fitting room. Let existing pinch and field gestures through.
// Continuous yaw lives on the review camera and never becomes a map rotation.
let turnStart=null;
canvas.addEventListener('pointerdown',e=>{
 if(lens.value!=='model'&&lens.value!=='pose')return;
 turnStart=touches.size===1?{x:e.clientX,id:e.pointerId,yaw:rotation}:null;
});
canvas.addEventListener('pointermove',e=>{
 if(!turnStart||turnStart.id!==e.pointerId||touches.size!==1)return;
 if(lens.value!=='model'&&lens.value!=='pose')return;
 rotation=((turnStart.yaw+8*(e.clientX-turnStart.x)/canvas.clientWidth)%8+8)%8;
 update();
});
for(const event of ['lostpointercapture','pointercancel','pointerup']){
 canvas.addEventListener(event,e=>{if(turnStart?.id===e.pointerId)turnStart=null});
}
lens.addEventListener('change',()=>{
 if(!Number.isInteger(rotation)&&lens.value!=='pose'&&lens.value!=='model'){
  rotation=7;update();
 }
});

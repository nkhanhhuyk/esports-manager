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

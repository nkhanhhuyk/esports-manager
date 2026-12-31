'use strict';
// Godot animations are sampled at authoring time. The same index is valid
// at 30 and 60 fps, during a scrub, or after resuming a hidden WebView.
function sampleClip(name,phase){
 const seq=motionClips[name],last=seq.length/3-1;
 const t=clip(phase)*last,i=min(Math.floor(t),last-1),a=3*i,f=t-i;
 return [lerp(seq[a],seq[a+3],f)*.0001,lerp(seq[a+1],seq[a+4],f)*.0001,lerp(seq[a+2],seq[a+5],f)*.0001];
}
// cosines solve for a bend toward the pole in the plane normal to the
// shoulder-wrist / hip-heel vector, independent of facing or body width.
function hinge(a,b,pole,upper,lower){
 const dx=b[0]-a[0],dy=b[1]-a[1],dz=b[2]-a[2],l=max(.001,Math.hypot(dx,dy,dz));
 const x=dx/l,y=dy/l,z=dz/l,d=x*pole[0]+y*pole[1]+z*pole[2];
 const px=pole[0]-d*x,py=pole[1]-d*y,pz=pole[2]-d*z;
 const t=clip((upper*upper-lower*lower+l*l)/2/l,0,l);
 const r=sqrt(max(.0004,upper*upper-t*t))/max(.00001,Math.hypot(px,py,pz));
 return [a[0]+x*t+px*r,a[1]+y*t+py*r,a[2]+z*t+pz*r];
}
// Find the part of a display offset that fits on open ground. Walk
// through the crossed cells so a long offset cannot skip a narrow wall.
// This never moves a recorded unit or changes its simulated path.
function groundReach(map,x,z,dx,dz,pad){
 const sx=Math.sign(dx),sz=Math.sign(dz);
 let col=Math.floor(x),row=Math.floor(z);
 const endX=Math.floor(x+dx),endZ=Math.floor(z+dz);
 const solid=(c,r)=>c<0||c>=W||r<0||r>=H||map[r*W+c]==='#'||map[r*W+c]==='+';
 while(col!==endX||row!==endZ){
  const tx=col===endX?Infinity:(col+(sx>0?1:0)-x)/dx;
  const tz=row===endZ?Infinity:(row+(sz>0?1:0)-z)/dz;
  const crossX=tx<=tz,crossZ=tz<=tx;
  if(crossX&&solid(col+sx,row)||crossZ&&solid(col,row+sz)||
     crossX&&crossZ&&solid(col+sx,row+sz))
   return clip(min(tx,tz)-pad/Math.hypot(dx,dz));
  if(crossX)col+=sx;
  if(crossZ)row+=sz;
 }
 return 1;
}
// Stay on each recorded path segment, even in narrow corridors. Match
// scalar velocity at a shared waypoint. A stop or reversal has zero tangent.
// Shortest-arc monotone Hermite. Consecutive turns keep their angular
// velocity through a tick. A reversal or a held angle comes to rest.
function bearingSlope(a,b){
 return a*b>0?2*a*b/(a+b):0;
}
function pathFrame(f,b,k,t,i,contact=false){
 const u=f.u[i],v=b.u[i],p=D.frames[max(0,k-1)],n=D.frames[min(k+2,D.frames.length-1)];
 const delta=(a,b,observed=false)=>{
  const l=a.u[i],r=b.u[i],x=r[0]-l[0],z=r[1]-l[1];
  return l[2]&&(observed||r[2]&&sent(a,i)&&sent(b,i))&&abs(x)+abs(z)<=192?[x,z,Math.hypot(x,z)/32]:[0,0,0];
 };
 const before=delta(p,f),d=delta(f,b,contact),after=delta(b,n),s=t-k;
 const speed=(a,b)=>{
  if(!a[2]||!b[2])return 0;
  const dot=(a[0]*b[0]+a[1]*b[1])/(1024*a[2]*b[2]);
  return 2*a[2]*b[2]/(a[2]+b[2])*sqrt(clip((1+dot)*.5));
 };
 const l=speed(before,d),r=speed(d,after),len=d[2];
 const along=clip(smooth(s)*len+s*(1-s)*((1-s)*l-s*r),0,len);
 const a=tracks[i][k],mix=len?along/len:0;
 const x=(u[0]+d[0]*mix)/32,z=(u[1]+d[1]*mix)/32;
 const instant=max(0,6*s*(1-s)*len+(3*s*s-4*s+1)*l+(3*s*s-2*s)*r);
 const run=smooth(clip(instant/.94));
 const pace=lerp(clip(l),clip(r),smooth(s));
 const angle=(a,b)=>wrap((b.u[i][8]-a.u[i][8])*.001);
 const known=(a,b)=>a.u[i][2]&&b.u[i][2]&&sent(a,i)&&sent(b,i)&&
  abs(a.u[i][0]-b.u[i][0])+abs(a.u[i][1]-b.u[i][1])<=192;
 const turn=contact||known(f,b)?angle(f,b):0;
 const arrive=known(p,f)?bearingSlope(angle(p,f),turn):0;
 const leave=known(b,n)?bearingSlope(turn,angle(b,n)):0;
 const yaw=u[8]*.001+smooth(s)*turn+s*(1-s)*((1-s)*arrive-s*leave);
 const steering=clip(6*s*(1-s)*turn+(3*s*s-4*s+1)*arrive+(3*s*s-2*s)*leave,-1,1);
 // Rotate the gait progressively through corners without turning the weapon.
 const dir=Math.atan2(d[1],d[0]),other=s<.5?before:after;
 const travel=wrap(dir+(other[2]?wrap(Math.atan2(other[1],other[0])-dir)*.5*smooth(abs(2*s-1)):0)-yaw);
 return {x,z,yaw,steering,travel,run,stride:a.dist+along,lean:clip(instant-pace,-1,1)};
}

// All 48 sleeves and trouser legs share one indexed surface. In the hinge
// zone the sections use *both* bone frames. Clothing stays closed when
// the elbow folds or the player drops a knee. Reuse the buffers per draw.
function clothBatch(){
 const sides=10,limit=48;
 // Distance along both bones, radius, shade, mix toward cuff colour.
 const sections=[
  [0,.69,.53,0],[.13,1,.85,0],[.37,1.03,1,0],[.68,.94,.94,0],
  [.83,.84,.78,0],[.93,.81,.63,0],[1,.83,.55,.3],[1.085,.85,.74,.68],
  [1.21,.879,.94,1],[1.43,.811,1,1],[1.77,.633,.86,1],[1.98,.596,.6,1]
 ];
 const vertices=sides*sections.length,unit=(sections.length-1)*sides*6;
 const g=new T.BufferGeometry(),idx=[];
 for(const name of ['position','normal','color']){
  g.setAttribute(name,new T.BufferAttribute(new Float32Array(vertices*limit*3),3).setUsage(T.DynamicDrawUsage));
 }
 const {position,normal,color}=g.attributes;
 const radial=Array.from({length:sides},(_,i)=>[cos(tau*i/sides),sin(tau*i/sides)]);
 for(let j=0;j<limit;j++)for(let row=1;row<sections.length;row++)for(let s=0;s<sides;s++){
  const i=vertices*j+sides*row+s,h=i-s+(s+1)%sides;
  idx.push(i-sides,h-sides,i,h-sides,h,i);
 }
 g.setIndex(idx);
 const mesh=new T.Mesh(g,clay);mesh.frustumCulled=false;mesh.visible=false;
 stage.add(mesh);
 const vec=()=>new T.Vector3();
 const A=vec(),B=vec(),C=vec(),U=vec(),V=vec(),N=vec(),X=vec(),Y=vec(),D=vec(),M=vec(),P=vec();
 const low=new T.Color(),high=new T.Color(),c=new T.Color();
 let count=0;
 return {
  reset(){count=0;mesh.visible=false},
  add(start,bend,tip,radius,coat,trim){
   if(count>=limit)throw Error('Studio limb budget exceeded');
   const base=vertices*count++,matrix=joints[depth];
   A.fromArray(start).applyMatrix4(matrix);B.fromArray(bend).applyMatrix4(matrix);C.fromArray(tip).applyMatrix4(matrix);
   U.subVectors(B,A).normalize();V.subVectors(C,B).normalize();
   N.crossVectors(U,V);
   if(N.lengthSq()<1e-8)N.crossVectors(U,abs(U.x)<.85?X.set(1,0,0):X.set(0,0,1));
   N.normalize();X.crossVectors(U,N);Y.crossVectors(V,N);
   const size=radius*matrix.getMaxScaleOnAxis();
   low.setHex(coat);high.setHex(trim);
   let index=base;
   for(const [at,width,value,second] of sections){
    const blend=smooth(clip((at-.76)/.48));
    if(at<=1)M.lerpVectors(A,B,at);else M.lerpVectors(B,C,at-1);
    P.lerpVectors(X,Y,blend).normalize();
    c.copy(low).lerp(high,second).multiplyScalar(value);
    for(const [x,y] of radial){
     D.copy(N).multiplyScalar(x).addScaledVector(P,y);
     position.setXYZ(index,M.x+size*width*D.x,M.y+size*width*D.y,M.z+size*width*D.z);
     normal.setXYZ(index,D.x,D.y,D.z);
     color.setXYZ(index++,c.r,c.g,c.b);
    }
   }
  },
  flush(){
   mesh.visible=count>0;g.setDrawRange(0,count*unit);
   if(count)position.needsUpdate=normal.needsUpdate=color.needsUpdate=true;
  }
 };
}
const cloth=clothBatch();
function limb(start,bend,tip,radius,fabric,cuff,detail){
 if(detail&&batches===people)cloth.add(start,bend,tip,radius,fabric,cuff);
 else{
  bone(fabric,bend,start,2*radius,'greave',radius*2.04);
  bone(cuff,tip,bend,1.52*radius,'greave',radius*1.78);
 }
}

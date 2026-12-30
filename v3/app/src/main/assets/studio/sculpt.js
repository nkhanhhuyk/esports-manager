'use strict';
// Shared indexed meshes. A section is [height, width, depth, forward offset,
// lateral offset, value]. Half-tones in the vertices give recesses and
// hems a painted occlusion pass without another texture per costume.
function sculpt(name,sections,sides=10,crease=1,coarse=false){
 const points=[],paint=[],idx=[];
 const bend=x=>Math.sign(x)*Math.pow(abs(x),crease);
 for(let row=0;row<sections.length;row++){
  const [y,w,d,z=0,x=0,val=1]=sections[row];
  for(let i=0;i<sides;i++){
   const a=i*tau/sides,b=row*sides+i,n=row*sides+(i+1)%sides;
   points.push(x+.5*w*bend(sin(a)),y,z+.5*d*bend(cos(a)));
   paint.push(val,val,val+(1-val)*.085);
   if(row)idx.push(b-sides,n-sides,b,n-sides,n,b);
  }
 }
 const last=(sections.length-1)*sides;
 for(let i=2;i<sides;i++)idx.push(0,i,i-1,last,last+i-1,last+i);
 const g=new T.BufferGeometry();
 g.setAttribute('position',new T.Float32BufferAttribute(points,3));
 g.setAttribute('color',new T.Float32BufferAttribute(paint,3));
 g.setIndex(idx);g.computeVertexNormals();
 if(coarse){distant[name]=g;return}
 geos[name]=g;
 // Keep the outer rings, waist and pointed tip in the small projection.
 if(sides>5||sections.length>4){
  const rings=sections.filter((_,i)=>!i||i===sections.length-1||i===Math.floor((sections.length-1)/2));
  sculpt(name,rings,min(sides,5),crease,true);
 }
}
// One body under both sets of equipment. Forward is local positive Z.
sculpt('face',[
 [-.5,.34,.41,.17,0,.63],[-.41,.68,.75,.089],[-.23,.85,.894,.029],
 [-.016,.96,.979,0,0,.89],[.163,.952,1,.017],[.322,.89,.941],
 [.45,.62,.68,-.025],[.51,.28,.35,-.042]
],14,.79);
sculpt('cuirass',[
 [-.5,.77,.74,0,0,.59],[-.31,.69,.67],[-.17,.713,.76,0,0,.8],
 [.052,.89,.97,.03],[.24,1,1,.009],[.37,.989,.869],[.48,.54,.56],[.5,.45,.43]
],12,.76);
sculpt('greave',[[-.5,.63,.68],[-.36,.57,.62,0,0,.6],[.17,.963,1,-.03],[.422,1,.961],[.5,.85,.92]],8,.88);
sculpt('shoe',[[-.5,.92,.95,0,0,.62],[-.35,1,1],[.04,1,.94],[.46,.765,.578,-.181],[.5,.7,.532,-.187]],10,.68);
sculpt('plate',[[-.5,.84,.89,0,0,.65],[-.379,1,1],[.14,.87,.889],[.411,.673,.64],[.5,.44,.395]],8,.64);
sculpt('saber',[[-.5,.69,.94],[-.29,.876,1,0,0,.88],[.25,1,.75,.08],[.5,.02,.05,.24]],4);
sculpt('quill',[[-.5,.67,.75,0,0,.6],[-.28,.998,1],[-.02,.775,.84,-.084],[.269,.49,.48,-.275],[.5,.02,.05,-.69]],6);
sculpt('skirt',[[-.5,1,.98,-.161],[-.475,.998,1,-.143],[-.24,.806,.851,-.066],[.21,.611,.704],[.5,.529,.696,0,0,.59]],12,.92);
sculpt('pennon',[[-.5,.05,.34,-.59],[-.27,1,.923,-.29],[-.226,.956,.881,-.27,0,.66],[.19,.72,.77,-.03],[.5,.56,.526,0,0,.53]],6);
sculpt('brow',[[-.5,.22,.3,.23],[-.16,.97,.99],[.27,1,.9],[.5,.32,.5]],6,.75);
sculpt('receiver',[[-.5,.856,.96],[-.31,1,1],[.19,1,1],[.5,.681,.915]],8,.44);
sculpt('flute',[[-.5,1,1],[-.39,1,1],[-.31,.86,.86,0,0,.65],[.2,.79,.79],[.41,.91,.91],[.5,.97,.97]],8);
sculpt('kite',[[-.5,.035,.2,.11],[-.05,.91,.92],[.277,1,1],[.5,.39,.753]],6,.81);
sculpt('fin',[[-.5,.86,.71],[-.115,1,1,0,.092],[.21,.658,.661,0,.24],[.5,.016,.022,-.16,.76]],6);
sculpt('shale',[[-.5,1,.97],[-.15,.888,1,.042,-.062],[.32,.918,.784,-.042,.017],[.5,.69,.54,0,-.094]],7,.65);
sculpt('pine',[[-.5,.8,.82],[-.42,1,1,0,0,.71],[-.125,.67,.69],[.5,.035,.02,.05,.073]],7);
// Instanced tints multiply the baked values. Neutral material uses a
// cool grazing light on cloth. Blued steel has a much tighter reflection.
for(const shape of new Set([...Object.values(geos),...Object.values(distant)])){
 if(shape.attributes.color)continue;
 const a=shape.attributes.position,p=[];
 for(let j=0;j<a.count;j++){
  const h=clip(.85+.35*a.getY(j),.63,1);
  p.push(h,h,h+.014);
 }
 shape.setAttribute('color',new T.Float32BufferAttribute(p,3));
}
clay.vertexColors=true;
const steel=new T.MeshPhongMaterial({vertexColors:true,shininess:26,specular:0x697389});
const jewel=new T.MeshPhongMaterial({vertexColors:true,shininess:37,specular:0xb9d6d9,flatShading:true});
function enamel(c,x,y,z,w,h,d,ry=0,rz=0){
 piece('kite',c,x,y,z,w,h,d,0,ry,rz,jewel);
}
function band(c,x,y,z,w,h,d,ry=0,rz=0){
 piece('receiver',c,x,y,z,w,h,d,0,ry,rz,steel);
}
// Flared cloth panels with a folded hem and ambient shade under the belt.
sculpt('fold',[[-.5,.958,.965,0,0,.42],[-.456,1,1],[-.378,.969,.99,0,0,.83],[-.19,.947,.959],[.25,.806,.876],[.5,.791,.813,0,0,.71]],12,.895);
sculpt('lock',[[-.5,.025,.04,.36],[-.26,.57,.42,.093],[.033,1,.77,-.096],[.31,.95,1,-.1],[.5,.362,.29,0,0,.48]],8,.82);

// Sculpted light with a broad cool shadow terminator. Keep authored colours
// in the shadow instead of tinting everything the colour of the key light.
// Runs after the standard lights, before output conversion and distance fog.
function brushLight(material,metal){
 material.customProgramCacheKey=()=>metal?'hammered':'woven';
 material.onBeforeCompile=shader=>{
  shader.fragmentShader=shader.fragmentShader.replace('#include <opaque_fragment>',`
    vec3 eyeDir=normalize(vViewPosition);
    vec3 sunDir=mat3(viewMatrix)*normalize(vec3(-.68, .88, .36));
    float light=dot(normal,sunDir);
    float gate=smoothstep(-.14, .14,light);
    float bounce=smoothstep(-.88,.66,light);
    float rimLight=1.-max(0.,dot(normal,eyeDir));
    rimLight=rimLight*rimLight*smoothstep(-.84,.35,normal.y);
    vec3 shade=mix(vec3(.25,.27,.46),vec3(.68,.72,.89),bounce);
    vec3 lit=vec3(1.08,.98,.83)+.42*max(0.,light);
    vec3 wash=diffuseColor.rgb*mix(shade,lit,gate);
    outgoingLight=mix(outgoingLight,wash,.61);
    outgoingLight+=vec3(.24,.38,.56)*rimLight*(.19+diffuseColor.rgb);
    ${metal?`
      float glint=dot(reflect(-eyeDir,normal),normalize(vec3(-.5,.9,.16)));
      outgoingLight+=vec3(.54,.75,.93)*smoothstep(.84,.93,glint)*.36;
      outgoingLight+=vec3(1.,.82,.48)*smoothstep(.98,1.,glint)*.48;
    `:''}
    #include <opaque_fragment>`);
 };
}
brushLight(clay,false);brushLight(steel,true);brushLight(jewel,true);

// Long overlapping panels with recessed seams, lit shoulders and a
// narrow turned edge. Local Y runs from the trailing point to the clasp.
sculpt('sash',[[-.5,.024,.04,-.44,-.12,.57],[-.366,.656,.552,-.22,-.11,.8],
 [-.3,.928,.68,-.134,-.099,1.3],[-.27,1,.721,-.117,-.083,.53],
 [-.21,.997,.773,-.099,-.056,.82],[.027,.824,.88,-.17,.016,1.19],
 [.28,.649,1,.058,.036,.58],[.5,.382,.56,0,0,.73]],8,.74);
sculpt('vane',[[-.5,.212,.42,0,0,.48],[-.24,.94,.84,-.054,.123,.87],
 [-.1,1,1,-.114,.136,1.21],[.22,.432,.643,-.39,.261,.81],[.5,.018,.024,-.52,.59,1.34]],6,.73);
sculpt('crest',[[-.5,.256,.442,.26,0,.45],[-.28,1,.871,.115,0,.81],
 [.028,.83,1,0,0,1.25],[.26,.54,.61,-.3],[.5,.006,.012,-.86,0,.48]],8);
sculpt('shroud',[[-.5,.954,.869,0,0,.39],[-.38,1,1,0,0,.75],[-.11,.963,1,0,0,.94],
 [.18,.84,.97,-.02,0,.72],[.41,.539,.907,-.043,0,1.32],[.5,.389,.862,-.048]],8,.42);

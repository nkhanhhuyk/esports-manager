// Put the evaluated characters and real events within one tap. No match writes.
const studyCuts=[
 ['Willow · model',6,4,'model',7,1],['Willow · lane arc',6,4,'follow',43.6,1.55],
 ['Suri · model',6,9,'model',7,1],['Suri · bow',9,9,'pose',16.65,1],
 ['River · clash',9,4,'follow',23.6,1.38],['River · overview',9,4,'map',23,1],
 ['Belt · model',7,5,'model',7,1],['Belt · utility',7,5,'third',30.3,1],
 ['Belt · reload',7,5,'pose',50.5,1],['Tide · model',7,8,'model',7,1],
 ['Tide · shoulder',8,8,'third',17.6,1],['Tide · shot',8,8,'first',18.12,1],
 ['Behind cover',9,1,'follow',43,1.28]
];
const study=document.createElement('select');
study.id='study';study.setAttribute('aria-label','Four-character study');
study.add(new Option('Study shots',''));
studyCuts.forEach(([label],i)=>study.add(new Option(label,i)));
by('fit').before(study);
study.onchange=()=>{
 if(study.value==='')return;
 const [,game,id,mode,time,zoom]=studyCuts[Number(study.value)];
 study.value='';toggle(false);by('settings').hidden=true;
 if(game!==which)launch(game);
 by('focus').selectedIndex=id;lens.value=mode;
 rotation=mode==='model'||mode==='pose'?0:7;magnify=zoom;
 slider.value=time;update();
};

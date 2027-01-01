"""Paint the UV swatches and wraparound face for the four studio candidates."""
from pathlib import Path
import sys, subprocess
from math import cos, sin, pi
from PIL import Image, ImageColor, ImageDraw

OUT = Path(sys.argv[1])
OUT.mkdir(exist_ok=True,parents=True)
# face / hair / skin / underlay / coat / metal / lapel / piping / gem / boots / trim / velvet
colors = {
 'Willow':'bd7b55 284558 b87556 271e3e 167478 e6b062 fbe4b2 8cd9ba 77fdea 462939 664567 10354a',
 'Suri':'bf704d 77292d b3654a 301937 344266 f5ad5c fce7c1 f5794b 85e5ed 422131 672444 7d2128',
 'Belt':'9c6242 221e24 81412d 151f34 2c4660 a4aab7 e0c5a0 ff9828 ffa41d 24222f 80533b 54565d',
 'Tide':'e9ab86 cdd7f0 c88b78 1d2244 42628c 8699b6 e5edf6 32b4bd 69ede9 25223c 4c365e 292542'}
N=128
for name,pal in colors.items():
    colorset=[ImageColor.getrgb('#'+s) for s in pal.split()]
    sub=Image.new('RGB',(4*N,4*N))
    metal=Image.new('RGB',sub.size,(255,184,0))
    for index,color in enumerate(colorset):
        w=N*2 if index==0 else N
        origin=(0,0) if index==0 else ((index-1)%4*N, (index-1)//4*N+2*N) if index<9 else ((2+(index-9)%2)*N,(index-9)//2*N)
        cell=Image.new('RGB',(w,w))
        metal.paste((255,86,201) if index==5 else (255,118,44) if index in [1,7,8] else (255,182,0),(*origin,origin[0]+w,origin[1]+w))
        for y in range(w):
            for x in range(w):
                u=x/w-.5
                v=y/w
                lum=.94+.11*cos(2*pi*u)-.23*v+.16*sin(pi*v)+.03*cos(14*u)
                if index==0:
                    lum+=.1*cos(5*pi*u)-.17*max(0,1-5*abs(v-.47))-.22*max(0,1-5*abs(v-.94))
                if index==1:
                    lum+=.13*cos(92*u+sin(v*4))+.18*sin(7*v)-.17*v
                if index in (4,6,10,11):
                    lum+=.045*sin(46*u+5*v)+.045*cos(31*u-6*v)
                if index==5:
                    lum+=.18*cos(24*u+v)+.16*sin(v*15)
                cell.putpixel((x,y),tuple(max(0,min(255,round(c*lum))) for c in color))
        d=ImageDraw.Draw(cell,'RGBA')
        if index in [4,6,11]:
            ink=colorset[7]+(115,)
            d.line([(0,116),(127,116)],ink,2)
            d.line([(0,111),(127,111)],ink,1)
            for x in range(0,129,16):
                if name in ('Willow','Suri'):
                    d.line([(x-8,107),(x,92),(x+8,107)],ink)
                    d.line([(x-6,106),(x,99),(x+6,106)],ink)
                else:
                    d.line([(x,114),(x+8,114)],(255,255,255,144),1)
            for x in (33,94):
                d.line([(x,0),(x,127)],(20,13,31,100),2)
                d.line([(x+1,0),(x+1,127)],(255,215,191,100))
        if index==5:
            d.line([(1,7),(126,7)],(255,247,197,210),3)
            d.line([(1,113),(126,113)],(65,32,30,80),4)
        sub.paste(cell,origin)
    target=OUT/(name+'.png')
    sub.save(target)
    # The first 768 pixels are a pair of orthographic paint projections.
    # Bleed neighbouring colour across the key to avoid pink seams in coarse mips.
    q=list(colors).index(name)
    src=Path(__file__).with_name('textures')/('court.webp' if q<2 else 'unit.webp')
    cmd=['convert', str(src),'-crop',f'768x1024+{q%2*768}+0','+repage',
         '-fuzz','29%','-transparent','#ff00ff','-write','mpr:body','+delete',
         'mpr:body','-channel','RGBA','-blur','0x6','+channel','-background','#27283a','-alpha','remove','-alpha','off',
         'mpr:body','-compose','over','-composite','-background','#232237','-extent','1024x1024',
         '(',str(target),'-resize','256x256',')','-geometry','+768+0','-composite','PNG24:'+str(target)]
    subprocess.run(cmd,check=True)
# Same layout for PBR. A quarter resolution suffices for the broad lobes.
metal.save(OUT/'metal.png')
subprocess.run(['convert','-size','256x256','xc:rgb(255,174,7)','(',str(OUT/'metal.png'),
                '-resize','64x64',')','-geometry','+192+0','-composite',
                'PNG24:'+str(OUT/'metal.png')],check=True)

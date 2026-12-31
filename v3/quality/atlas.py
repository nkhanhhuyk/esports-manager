"""Paint the UV swatches and wraparound face for the four studio candidates."""
from pathlib import Path
import sys
from math import cos, sin, pi
from PIL import Image, ImageColor, ImageDraw

OUT = Path(sys.argv[1])
OUT.mkdir(exist_ok=True,parents=True)
# face / hair / skin / underlay / coat / metal / lapel / piping / gem / boots / trim / velvet
colors = {
 'Willow':'cd8a64 191932 b87556 271e3e 137273 d9a657 fbe4b2 8cd9ba 77fdea 462939 664567 10354a',
 'Suri':'bf704d c43c27 b3654a 301937 344266 f5ad5c fce7c1 f5794b 85e5ed 422131 672444 7d2128',
 'Belt':'854836 201828 743e2d 151f34 26415c 8295ab e0c5a0 ff9828 ffa41d 24222f 80533b 434455',
 'Tide':'e9ab86 e8eaf5 c88b78 1d2244 42628c 8699b6 e5edf6 32b4bd 69ede9 25223c 4c365e 292542'}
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
        if index==0:
            for side in [-1,1]:
                def poly(coords,col):
                    d.polygon([(128+side*x,y) for x,y in coords],fill=col)
                poly([(4,126),(8,117),(16,113),(25,117),(20,130),(8,134)],'#432338')
                poly([(6,125),(12,120),(22,118),(17,128),(10,129)],'#fae1c7')
                x=128+side*13
                d.ellipse((x-4,117,x+4,128),'#202338')
                d.ellipse((x-2,122,x+2,126),colorset[8])
                d.ellipse((x-2,119,x,121),'white')
                poly([(4,114),(5,107),(19,97),(26,102),(18,102)],'#432638')
                poly([(5,136),(16,134),(29,129),(20,147)],(185,58,49,49))
                if name=='Tide':poly([(19,132),(27,127),(16,159)],'#1b5671')
                if name=='Suri':poly([(16,141),(30,131),(21,148)],'#ffe5af')
                if name=='Belt':poly([(0,218),(15,206),(29,159),(36,145),(23,201),(13,229),(0,238)],'#271721')
            d.polygon([(116,179),(126,175),(139,178),(129,184)],'#6a2935')
            d.line([(123,185),(131,185)],'#f4ad89',2)
            d.line([(124,157),(128,160),(133,157)],'#6f3532',2)
        sub.paste(cell,origin)
    sub.save(OUT/(name+'.png'))
metal.save(OUT/'metal.png')

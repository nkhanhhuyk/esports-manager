"""Bake the two full arenas from their collision grids. Run with Python and Pillow."""
import math
import draw_stages as art
from draw_stages import out, rect, ball, line, poly, bush, pick, r
from PIL import Image, ImageDraw

source=(out.parents[1]/'java/dev/uem/v3/Battlefield.kt').read_text()
width,height=496,368
def start(name,color):
    art.canvas=Image.new('RGB',(width,height),color)
    art.d=ImageDraw.Draw(art.canvas,'RGBA')
    if name in ("caldera","shoals"):
        return source.split('val '+name+' by lazy { Grid(')[1].split(chr(34)*3)[1].strip().splitlines()
    return source.split('val '+name+' = Grid("""')[1].split('"""')[0].strip().splitlines()

def blocks(grid):
    for j,row in enumerate(grid):
        for i,tile in enumerate(row):
            if tile in '#+':
                yield i*16,j*16,tile

def crest(x,y,c):
    poly(c,x,y-5,x-4,y,x,y+5,x+4,y)
    poly('#fffecc',x,y-3,x-2,y,x,y+2)

def tide(name='tide'):
    grid=start(name,'#31664c')
    for _ in range(4500):
        ball(r(0,width),r(0,height),r(3,15),r(2,8),pick(['#6d9e462e','#10334329','#68a73b19']))
    for _ in range(4200):
        x,y=r(0,width),r(0,height)
        rect(x,y,r(1,4),1,pick(['#e2ff7941','#24294344','#65a95060']))
        if r(0,8)==0: line('#a4cf5c77',x,y,x-1,y-2,x+2,y,x+3,y-3)
    for x,y in [(40,328),(456,40)]:
        for i,col in [(63,'#293f3a'),(61,'#a09c72'),(59,'#3b5450'),(53,'#2c3e42'),(50,'#566565')]:
            ball(x,y,i,i,col)
        for a in range(16):
            z=a*math.pi/8
            line('#253942',x,y,x+math.cos(z)*59,y+math.sin(z)*59,w=2)
    # Broken flagstones set into the three roads.
    for points in [(40,328,40,40,456,40),(40,328,456,328,456,40),(40,328,456,40)]:
        for w,c in [(49,'#1e3d3552'),(43,'#63854a'),(37,'#878d53'),(31,'#ada266'),(26,'#afa474')]:
            line(c,*points,w=w)
        for i in range(0,len(points)-2,2):
            x,y,x1,y1=points[i:i+4]
            n=int(math.hypot(x1-x,y1-y))
            for step in range(n*2):
                a=r(0,n)/n
                u,v=x+a*(x1-x)+r(-14,14),y+a*(y1-y)+r(-14,14)
                w,h=r(2,7),r(1,4)
                rect(u,v,w,h,'#594e3747')
                rect(u,v-1,w,h,pick(['#e4cc8977','#a39b6e','#cbbb8f','#d3c89977']))
    # White-water estuary with a deeper pool for the Leviathan.
    for w,c in [(49,'#234638'),(45,'#628e66'),(41,'#9cd39c'),(37,'#44ae9f'),(31,'#118c99'),(22,'#146d85')]:
        if name=="caldera":line(c,0,24,184,139,302,223,496,345,w=w)
        elif name=="shoals":line(c,103,0,247,183,400,368,w=w)
        else:line(c,0,0,136,98,211,132,342,257,496,368,w=w)
        px,py={"tide":(200,120),"caldera":(184,136),"shoals":(216,152)}[name]
        ball(px,py,w//2+12,w//2+8,c)
    for _ in range(1250):
        x=r(0,495)
        y=r(0,367)
        if art.canvas.getpixel((x,y))[2]>=120:
            rect(x,y,r(2,8),1,pick(['#b1efcc89','#c1fff778','#133f7877']))
    for x,y in [(40,32),(248,180),(456,336)]:
        for i in range(-4,5):
            a=x+i*4
            b=y-i*3
            line('#513c35',a-11,b-14,a+11,b+14,w=6)
            line('#dba55b',a-11,b-14,a+11,b+14,w=4)
            line('#875838',a-11,b-12,a+11,b+15,w=2)
    for x,y in [(px,py),(496-px,368-py)]:
        for i in range(18):
            a=i*math.pi/9
            u,v=x+math.cos(a)*23,y+math.sin(a)*19
            rect(u-3,v-2,6,5,'#143236')
            rect(u-3,v-4,6,5,'#859589','#384853')
            if i%3==0: rect(u-1,v-3,2,2,'#ffdb74')
    for x,y,_ in blocks(grid):
        rect(x-2,y+2,21,18,'#0d2535ad')
    for x,y,_ in blocks(grid):
        rect(x,y,16,16,'#18313b')
        for i in range(3):
            rect(x,y+i*5,16,3,'#2c4648')
        rect(x,y-3,16,13,'#486153','#162d38')
        rect(x+1,y-3,13,2,'#829763')
        if x%48==0 or y%32==0: bush(x+8,y+6,9,0 if r(0,10) else 1)
    for x,y,col in [(40,328,'#47ffda'),(456,40,'#ff6e67')]:
        ball(x,y,31,26,'#284149',col)
        ball(x,y,26,21,'#283841','#daaf66')
        for a in range(8):
            crest(x+31*math.cos(a*.785),y+26*math.sin(a*.785),col)
    for j,row in enumerate(grid):
        for i,t in enumerate(row):
            if t=='*':bush(i*16+8,j*16+8,10,0)
    canvas=art.canvas
    red,green,blue=canvas.split()
    if name=='caldera':canvas=Image.merge("RGB",(green,red,blue))
    if name=='shoals':canvas=Image.merge("RGB",(blue.point(lambda x: min(255,x+26)),green,green.point(lambda x: min(255,x+44))))
    canvas.save(out/(('estuary' if name=='tide' else name)+'.png'))

def wire():
    grid=start('wire','#455363')
    for y in range(0,height,16):
        for x in range(0,width,16):
            rect(x,y,16,16,pick(['#526170','#566475','#566878','#566474']),'#495969')
            rect(x+1,y+1,14,1,'#627180')
            for i in [2,13]:rect(x+i,y+13,1,1,'#394858')
    for x in [36,460]:
        for a in [-6,5]:line('#293646',x+a,0,x+a,368,w=3)
        for j in range(30):rect(x-7,j*13,14,2,'#2a3949')
    for y in [56,160,265,328]:
        for x in range(0,width,10): rect(x,y,7,1,'#f5d274aa')
    for x,c in [(88,'#ffb33e'),(408,'#bf98ff')]:
        rect(x-33,64,66,65,'#1e2f3e',c)
        rect(x-29,68,58,57,c+'50',c)
        for a in range(-24,25,6):
            line(c,x+a,66,x+a+3,69,w=2)
            line(c,x+a,122,x+a+3,125,w=2)
        ball(x,104,21,21,'#243445',c)
        ball(x,104,18,18,c+'33',c)
        for i in range(4):
            a=math.pi*i*.5
            line(c,x+math.cos(a)*16,104+math.sin(a)*16,x+math.cos(a)*26,104+math.sin(a)*26,w=2)
    for _ in range(4200):
        rect(r(0,width),r(0,height),r(1,3),1,pick(['#1829421c','#ecebdf1d']))
    for x,y,_ in blocks(grid):
        rect(x+4,y+6,17,16,'#060e1c88')
    for x,y,t in blocks(grid):
        if t=='+':
            rect(x,y,16,16,'#582e26','#192337')
            rect(x,y-3,16,16,'#bf6133','#152738')
            for i in [2,13]:
                line('#633834',x+i,y-1,x+15-i,y+10,w=3)
                line('#ffb34d',x+i,y-1,x+15-i,y+10,w=1)
            continue
        rect(x,y,16,16,'#111e32')
        rect(x+1,y+8,14,6,'#263957')
        rect(x,y-3,16,15,'#273145','#09182b')
        rect(x+1,y-2,14,1,'#91a3af')
        rect(x+2,y,12,10,'#344557')
        i,j=x//16,y//16
        if j<22 and grid[j+1][i]=='.':
            rect(x+2,y+12,12,2,'#ffe289' if j>9 else '#7be4ff')
            rect(x+1,y+14,14,4,'#66f4ff27')
        if (i+j)%3==0:
            rect(x+3,y,10,10,'#17253a')
            for a in range(4):rect(x+4,y+1+2*a,8,1,'#52637a')
        elif (i+j)%2:
            line('#152535',x+3,y+1,x+12,y+8,w=2)
            line('#566571',x+2,y+1,x+12,y+9)
    for x in (132,364):
        for i in range(3):
            y=320+6*i
            line('#6de8ce',x-5,y+3,x,y,x+5,y+3,w=2)
    art.canvas.save(out/'exchange.png')

tide()
wire()

tide("caldera")
tide("shoals")

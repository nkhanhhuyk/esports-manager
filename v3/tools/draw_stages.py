"""Bake original pixel arenas in world coordinates. Pillow 13. No outside art."""
from pathlib import Path
from PIL import Image, ImageDraw
from random import Random
import math
out=Path(__file__).resolve().parents[1]/'app/src/main/res/drawable-nodpi'
out.mkdir(exist_ok=True,parents=True)
rng=Random(1751)
r=rng.randint
pick=rng.choice
def start(base):
    global canvas,d
    canvas=Image.new('RGB',(600,320),base)
    d=ImageDraw.Draw(canvas,'RGBA')
def rect(x,y,w,h,c,o=None):d.rectangle((x,y,x+w-1,y+h-1),c,outline=o)
def ball(x,y,w,h,c,o=None):d.ellipse((x-w,y-h,x+w,y+h),c,outline=o)
def line(c,*p,w=1):d.line(p,c,width=w)
def poly(c,*p,o=None):d.polygon(p,fill=c,outline=o)
dark='#132835'
def water():
    for _ in range(420):
        x,y=r(0,600),r(0,320)
        ball(x,y,r(4,36),r(4,19),pick(['#072e4955','#42cccc22','#14717166']))
    for _ in range(3200):
        x,y=r(0,599),r(0,319)
        c=pick(['#259eac66','#6bebd344','#03394066','#18718888'])
        line(c,x,y,x+r(1,12),y)
        if r(0,30)==0: line('#aafcec95',x,y,x+4,y)
def bush(x,y,size,palette):
    colors=('#0c3430','#114d39','#1f704b','#4d9350','#86b936','#c6d64a') if palette==0 else (
        ('#663427','#9a4530','#c9731d','#f4a52a','#ffd547','#fff092') if palette==1 else
        ('#482234','#7b2854','#c42d6b','#ec4894','#ff79ac','#ffc8cc'))
    ball(x+5,y+5,size+4,int(size*.83),'#07142977')
    for j in range(3):
        yy=y-j*size//4
        for i in range(size*3):
            dx=r(-size+2*j,size-2*j)
            dy=r(-size//2,size//2)
            if dx*dx+dy*dy*3>size*size:continue
            s=r(2,5)
            ball(x+dx,yy+dy,s,s,colors[j])
            rect(x+dx-s,yy+dy-3,r(3,6),r(2,4),colors[j+1])
            rect(x+dx-2,yy+dy-3,2,2,colors[r(j+1,j+3)])
def stones(x,y):
    rect(x,y,28,19,'#394447',dark)
    rect(x+1,y+1,26,10,'#888877')
    rect(x+1,y+1,26,2,'#c4bb95')
    rect(x+1,y+11,25,5,'#555e58')
    for _ in range(8): rect(x+r(2,23),y+r(4,10),r(1,4),1,pick(['#afa980','#6e776a']))
    if r(0,3)==1: line('#425458',x+10,y+1,x+14,y+5,x+12,y+8,x+16,y+13)
def lamp(x,y):
    ball(x,y,16,7,'#0d223c89')
    rect(x-6,y-25,13,26,'#625047',dark)
    rect(x-4,y-23,4,21,'#ad8764')
    rect(x-9,y-5,19,6,'#695846',dark)
    rect(x-9,y-34,18,16,'#dc8138',dark)
    rect(x-6,y-32,12,11,'#ffe684')
    for a in (-5,0,5):rect(x+a,y-32,1,13,'#8e5724')
    poly('#6c4137',x-13,y-33,x,y-43,x+13,y-33,o=dark)
    line('#ffc052',x-10,y-34,x,y-41,x+9,y-34)
    rect(x-2,y-46,5,5,'#ffd15e',dark)
    for i in range(29,0,-3):ball(x,y-27,i,i,'#ffbc3211')
def terrain(region):
    start('#095567')
    water()
    if region==3:
        for i in range(56):
            x=int(303+256*math.cos(math.pi*i/28))
            y=int(157+136*math.sin(math.pi*i/28))
            if abs(y-158)>86: stones(x-14,y)
        for x in range(254,347,9):
            rect(x,0,9,r(27,41),'#4ce1ec')
            rect(x+1,0,4,r(31,44),'#c1f9fe')
            ball(x,42,9,r(3,6),'#7ffcff')
        for i in range(115):
            x,y=r(0,600),r(32,295)
            if 100<x<500 and 72<y<250: continue
            ball(x,y,6,3,'#275e39')
            ball(x,y-2,5,2,'#64a43c')
            if i%8==0:
                ball(x,y-3,3,3,'#ee75a7')
                rect(x,y-6,2,2,'#fff0b7')
    else:
        for j in range(900):
            x,y=r(0,600),r(0,320)
            if abs(y-160+int(12*math.sin(x*.024)))<105:
                ball(x,y,r(9,32),r(16,34),pick(['#487645','#548a49','#577940']))
        for j in range(18):
            for k in range(32):
                x=k*21-r(0,4)-j%2*10
                y=j*15+36
                if abs(y-158+int(13*math.sin(x*.024)))>76+r(0,19): continue
                col=pick(['#93896e','#848774','#a69a77','#898672','#89836b','#999075'])
                rect(x,y,22,15,'#5a6656')
                rect(x+1,y+1,20,12,col)
                rect(x+2,y+1,17,1,'#bab48f')
                for _ in range(4):rect(x+r(1,17),y+r(3,11),r(1,3),1,'#685f6055')
        for j in range(900):
            x= r(0,600); y=pick([r(42,90),r(236,277)])
            line(pick(['#294838','#8fb457','#a2b246','#698a2e']),x,y,x+r(-3,3),y-r(2,5))
        for x in (0,470):
            for i in range(5):
                stones(x+i*27,40);stones(x+i*27,259)
    for x in range(0,625,24):
        if region!=3 or not (220<x<380): bush(x,r(2,26),r(18,36),int((x//123+region)%3==0))
        bush(x,r(308,335),r(15,30),int((x//127+region)%3==0))
    for y in range(0,320,30):
        for x in (6,594):bush(x,y,r(14,28),int(region==0))
    for x,y in [(88,56),(508,56),(65,300),(535,300)]:
        stones(x-14,y-10)
        lamp(x,y-2)
    for i in range(2600):
        x,y=r(0,599),r(0,319)
        rect(x,y,r(1,2),1,pick(['#0d203411','#ffdd7710']))
    canvas.save(out/('reef%d.png'%region))

def crate(x,y,steel=False):
    wood=['#704328','#ab6940','#d59555','#efb768','#552f29'] if not steel else ['#29434e','#347192','#619abe','#a7dbed','#222e40']
    rect(x+6,y+7,41,37,'#1b1c3950')
    rect(x,y,39,39,wood[4],dark)
    rect(x+2,y+3,35,33,wood[1])
    for i in range(x+3,x+35,6):
        rect(i,y+2,1,32,wood[0]);rect(i+1,y+2,1,32,wood[2])
    for i in (0,9,34):
        rect(x+1,y+i,37,4,wood[0])
        rect(x+1,y+i,37,2,wood[2])
        rect(x+2,y+i,33,1,wood[3])
    if not steel:
        for x1,x2 in [(x+2,x+35),(x+35,x+2)]:
            line(wood[0],x1,y+12,x2,y+35,w=5)
            line(wood[2],x1,y+11,x2,y+34,w=2)
    for i in (3,33):
        rect(x+i,y+10,2,2,dark);rect(x+i,y+34,2,2,dark)
def roof(x,y,w):
    rect(x,y,w,47,'#5c3941',dark)
    for j in range(4):
        for i in range(x+1,x+w-5,7):
            yy=y+j*11
            rect(i,yy,6,10,pick(['#d16242','#b04b33','#dc643d','#c74d34']))
            rect(i+1,yy,2,9,'#f68b5d')
            rect(i,yy,6,1,'#ef9572')
            rect(i,yy+10,6,1,'#6b3627')
def warehouse(site):
    start('#177284')
    water()
    rect(41,0,518,320,'#523e44')
    for j in range(18):
        for i in range(25):
            x=45+i*21
            y=j*18
            if x>542: continue
            tint=pick(['#bea386','#caad92','#c5ae96','#ccaf8d','#cfb69a']) if site==0 else pick(['#828897','#9291a0','#8a92a2','#9a9caa'])
            rect(x,y,21,18,tint)
            line('#fbe7cd55',x,y+17,x,y,x+20,y)
            line('#573d4933',x+20,y,x+20,y+17,x,y+17)
            if r(0,5)==2:rect(x+3,y+r(2,12),r(2,8),2,'#66473917')
    for i in (0,1):
        x=36 if i==0 else 554
        for y in range(0,320,21):
            rect(x,y,11,21,'#725a55',dark)
            rect(x+1,y+1,8,17,'#b0aca3')
            if y%4==0:rect(x-4,y,18,8,'#484346',dark)
    for x in (0,335):
        rect(x,0,265,68,'#210e2c44')
        rect(x,0,265,57,'#ac7756',dark)
        rect(x+1,0,262,55,'#dfb887')
        for u in (55,104,182,224):
            rect(x+u,15,27,29,'#734637',dark)
            rect(x+u+2,17,23,25,'#243340')
            for a in (0,15):
                rect(x+u+a,18,10,23,'#275b56')
                for v in range(5):rect(x+u+a,19+4*v,10,1,'#4d8877')
            rect(x+u-3,44,33,4,'#e4cfb4',dark)
        roof(x,-29,265)
    for i in range(4):
        ball(300,7,47-i*6,45-i*5,['#654239','#d5aa82','#ffdeac','#332e3b'][i])
    rect(274,0,52,41,'#2f303d')
    for x in range(276,325,7):rect(x,0,2,39,'#534b4e')
    rect(243,100,114,120,'#ffc42624')
    for i in (0,1):
        for j in (0,1):
            x,y=243+114*i,100+120*j
            line('#ffdb64',x+26-52*i,y,x,y,x,y+24-48*j,w=5)
    for x in (151,410):
        for y in (93,198):
            crate(x,y,site==1)
    for x in (0,438):
        rect(x,279,162,58,'#3c2d39')
        roof(x,284,162)
        bush(x+10,274,21,2)
        bush(x+145,279,19,0)
    for x in [3,217,380,586]: bush(x,14,21,2 if site==0 else 0)
    for x in [69,477]:
        crate(x,255);crate(x+36,260,True)
    for x in (6,565):
        ball(x+14,131,16,48,'#153443')
        ball(x+14,128,14,42,'#f1cc8f')
        ball(x+14,128,11,36,'#91563d')
        for y in (102,116,142,155): rect(x+5,y,20,4,'#cd8c52')
    for _ in range(4600):
        rect(r(0,600),r(0,320),1,1,pick(['#1f182518','#fffdcf22']))
    canvas.save(out/('quay%d.png'%site))
if __name__=="__main__":
    for i in range(4):terrain(i)
    for i in range(2):warehouse(i)

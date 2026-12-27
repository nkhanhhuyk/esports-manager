"""Bake the three Breachwire districts directly from their gameplay tiles. Pillow only."""
import math
import re
from pathlib import Path
from PIL import Image, ImageDraw
from random import Random

main=Path(__file__).resolve().parents[1]/"app/src/main"
levels=(main/"java/dev/uem/v3/District.kt").read_text()
out=main/"res/drawable-nodpi"
pads=['#ffb84c','#bf96ff','#74f5fc','#fc6e9a']
dark='#102036'

def box(x,y,w,h,c,b=None):
    d.rectangle((x,y,x+w-1,y+h-1),c,b)
def dot(x,y,r,c,b=None):
    d.ellipse((x-r,y-r,x+r,y+r),c,b)
def line(c,*xy,w=1):
    d.line(xy,c,width=w)
def vine(x,y):
    for j in range(r(3,6)):
        box(x+r(-2,2),y+j*2,3,2,pick(['#a4bf42','#38855a','#558337','#6eb733']))

def paving():
    if index==0:
        for y in range(0,H,8):
            for x in range(-8 if y%16 else 0,W,16):
                box(x,y,16,8,pick(['#be8e64','#b4825f','#ac7750','#c58f63']),'#a47559')
                box(x+1,y+1,14,1,'#e4b378')
        # Glazed walkways through the central market, patterned mosaic edges.
        for x in (50,W//2-16,W-82):
            box(x,0,32,H,'#306c78','#ffce80')
            for y in range(0,H,10):
                box(x+4,y,24,8,'#417884','#3c6168')
                line('#8eb8a9',x+11,y+4,x+16,y,x+21,y+4,x+16,y+8,x+11,y+4)
        for y in (42,H-38):
            box(0,y-10,W,21,'#904842','#723e3b')
            for x in range(0,W,12):
                line('#cc8052',x,y-4,x+5,y+4,x+10,y-4)
    elif index==1:
        for _ in range(2200):
            dot(r(0,W),r(0,H),r(2,14),pick(['#38997740','#0b333733','#8aaa6033']))
        for y in range(8,H,16):
            for x in range(8,W,16):
                if abs(x-W/2)<26 or y in (40,H-40,232,264) or min(x,W-x)<50:
                    box(x-8,y-8,16,16,pick(['#446461','#536b62','#5f7862']),'#1b4545')
                    box(x-7,y-7,13,1,'#91a56b')
                else:
                    for _ in range(6):
                        a,b=x+r(-6,6),y+r(-6,6)
                        line('#6caa7399',a-2,b-2,a,b,a+1,b-3)
        for x in (120,W-120):
            for y in range(0,H,4):
                line('#c09965',x-14,y,x+14,y)
                line('#654d41',x-14,y+1,x+14,y+1,w=2)
    else:
        for _ in range(1400):
            dot(r(0,W),r(0,H),r(3,24),pick(['#8fc9e333','#d7fbff39','#32608644']))
        for y in (42,246,392,H-42):
            box(0,y-16,W,32,'#364a66','#a8daeb')
            for x in range(0,W,10):
                box(x,y-11,4,22,'#243848')
            for j in (-8,8):
                box(0,y+j,W,3,'#9bb3ce','#77879f')
            for x in range(0,W,28):
                box(x,y,13,1,'#fed56c')
        for x in (42,W//2,W-42):
            for y in range(0,H,12):
                line('#315981',x-4,y+4,x,y,x+4,y+4,w=2)
    for _ in range(12000):
        box(r(0,W),r(0,H),r(1,4),1,pick(['#09192f22','#fcfee51d']))

def solid(x,y,kind):
    box(x,y,16,16,dark)
    if kind=='+':
        box(x+1,y-2,14,16,'#592f26')
        box(x+1,y-3,14,14,'#b65829','#37283c')
        for i in [2,13]:
            line('#ffb548',x+i,y-1,x+15-i,y+8,w=2)
        return
    if index==0:
        box(x+1,y-3,15,15,'#703d3f')
        box(x,y-3,16,13,'#cf7241','#4a3339')
        for j in range(4):
            box(x+1,y+j*3-3,14,2,'#ef9a55')
        if (x+y)%80==0:
            dot(x+8,y+3,8,'#10424e',dark)
            dot(x+7,y+2,6,'#29848d','#5cbdb9')
            dot(x+6,y,2,'#b1e7d8')
        box(x+1,y+11,14,2,'#ffbb71')
    elif index==1:
        box(x,y-2,16,14,'#213846',dark)
        box(x+1,y-2,14,8,'#445562')
        box(x+2,y-1,11,1,'#8fab88')
        box(x+4,y+11,8,1,'#37eedb')
        for _ in range(16):
            a,b=x+r(1,15),y+r(-4,5)
            dot(a,b,3,pick(['#1c5240','#2c684a','#32854e']))
            box(a-1,b-3,3,2,pick(['#72b85a','#68a747','#4f9662']))
            if r(0,20)==0:dot(a,b,2,'#f887bc')
        if r(0,2)==0:vine(x+8,y+4)
    else:
        tone=pick(['#2e446b','#434e81','#34627c','#2c4654'])
        box(x,y-3,16,15,tone,dark)
        for j in range(4):
            box(x+2+3*j,y,1,10,'#132844')
        box(x,y-3,16,3,'#c3efff')
        for j in range(4):
            box(x+r(0,14),y-1,2,r(1,4),'#d6f6ff')
        box(x+1,y+12,14,1,'#80aabb')
        if (x+y)%48==0:box(x+3,y+13,9,2,'#ff643b')

for index,(name,layout) in enumerate(re.findall(r'([A-Z]+)\("[^"]+",[234],"""([^"]+)"""',levels)):
    rng=Random(710+index)
    r,pick=rng.randint,rng.choice
    rows=layout.strip().splitlines()
    W,H=len(rows[0])*16,len(rows)*16
    canvas=Image.new('RGB',(W,H),['#ce9b67','#285948','#739cb3'][index])
    d=ImageDraw.Draw(canvas,'RGBA')
    paving()
    for j,row in enumerate(rows):
        for i,tile in enumerate(row):
            x,y=i*16,j*16
            if tile in '#+':
                box(x+4,y+5,18,17,'#0b143c74')
            if tile in "ABCD":
                color=pads[ord(tile)-65]
                a,b=x+8,y+8
                box(a-35,b-35,71,71,'#142138',color)
                box(a-30,b-30,61,61,color+'50',color)
                for k in range(-24,25,6):
                    line(color,a+k,b+30,a+k+3,b+33,w=2)
                    line(color,a+k,b-33,a+k+3,b-30,w=2)
                dot(a,b,25,dark,color)
                dot(a,b,22,color+'35',color)
                for k in range(4):
                    u,v=math.cos(k*math.pi/2),math.sin(k*math.pi/2)
                    line(color,a+17*u,b+17*v,a+29*u,b+29*v,w=2)
            if tile in 'abcd0123':
                color=pads[ord(tile)-ord('a') if tile.isalpha() else int(tile)]
                for k in (4,10):
                    line('#151e38',x+2,y+k+4,x+8,y+k,x+14,y+k+4,w=4)
                    line(color,x+2,y+k+4,x+8,y+k,x+14,y+k+4,w=2)
    for j,row in enumerate(rows):
        for i,tile in enumerate(row):
            if tile in '#+': solid(i*16,j*16,tile)
    canvas.save(out/(name.lower()+'.png'))

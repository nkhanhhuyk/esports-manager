"""Draw the Estuary's original monsters, in Creature order. No font or image inputs."""
from pathlib import Path
from PIL import Image, ImageDraw
out=Path(__file__).resolve().parents[1]/'app/src/main/res/drawable-nodpi'
sheet=Image.new("RGBA",(48,1344))
ink='#101c31'
snow='#f7ffff'
sun='#fff295'
for index,(shadow,body,lit) in enumerate([
    ('#9b3245','#ff6531','#ffd448'),('#323d9f','#3db9fc','#9dffff'),
    ('#812b89','#f585d1','#ffddff'),('#346143','#96cb3d','#fff5ab'),
    ('#5e3594','#b287ff','#fbd5ff'),('#9f4225','#ff9133','#ffe690'),
    ('#126264','#21c699','#a5ffc4'),('#9c303c','#ff6044','#ffd459'),
    ('#684539','#daa961','#fff5d3'),('#254ba4','#48b6ff','#bbfcff'),('#9b3433','#fc755e','#ffcb6f')]):
    icon=Image.new("RGBA",(48,48))
    d=ImageDraw.Draw(icon)
    def oval(x,y,w,h,c,b=ink): d.ellipse((x-w,y-h,x+w,y+h),c,outline=b,width=1)
    def poly(c,*xy): d.polygon(xy,c,outline=ink)
    def head(x,y,r):
        oval(x,y,r,r-1,shadow)
        oval(x,y-3,r-1,r-3,body,body)
        d.rectangle((x-r+3,y-1,x+r-3,y+4),ink)
        for s in [-1,1]:
            a=x+s*(r//2)
            d.rectangle((a-1,y,a+1,y+2),sun)
            d.line((a,y-3,a-s*3,y-6),lit,2)
        d.rectangle((x-1,y+4,x+1,y+5),lit)
    if index==4:
        for x,y in [(13,16),(34,16),(24,30)]:
            for s in [-1,1]:
                poly(lit,x+s*5,y,x+s*11,y-13,x+s*8,y+2)
                oval(x+s*9,y+4,3,3,body)
            head(x,y,9)
    else:
        for s in [-1,1]:
            def side(x,y): return (24+s*x,y)
            if 7<=index<=9:
                poly(shadow,side(4,35),side(13,32),side(23,6),side(0,16))
                poly(body,side(7,28),side(21,10),side(4,16))
                poly(lit,side(7,19),side(18,12),side(8,15))
            elif index==10:
                for i in (0,1,2):
                    d.line((side(8,18+i*5),side(21,22+i*6)),ink,5)
                    d.line((side(8,18+i*5),side(21,22+i*6)),body,3)
                oval(*side(16,13),7,8,body)
                poly(lit,side(13,14),side(16,7),side(20,14))
            elif index in [2,1]:
                oval(*side(13,17),9,12,body)
                oval(*side(13,15),5,6,lit)
                oval(*side(15,30),7,7,shadow)
                oval(*side(16,32),3,3,lit)
            elif index==6:
                for i in range(3):
                    poly(shadow,side(9,16+i*6),side(22,11+i*10),side(18,25+i*6),side(6,31))
                    d.line((side(10,18+i*6),side(20,13+i*10)),lit,2)
            else:
                oval(*side(13,29),8,9,shadow)
                oval(*side(13,25),6,6,body)
                poly(lit,side(5,20),side(19,4),side(19,15),side(9,25))
        if 7<=index<=9:
            poly(shadow,21,23,19,37,25,47,24,39,28,23)
            poly(lit,19,13,24,2,29,13)
        elif index==6:
            for s in [-1,0,1]:
                poly(body,19+s*8,20,24+s*13,2+abs(s)*4,29+s*8,20)
        elif index==0:
            poly(lit,11,18,16,6,18,10,24,0,30,13,34,9,37,22)
        head(24,23,9 if 7<=index<=9 or index==2 else 13)
        if index in [3,5]:
            for s in [-1,1]:
                poly(snow,side(7,31),side(14,24),side(13,34))
            oval(24,30,5,3,lit)
        if index==5:
            poly(lit,20,19,24,3,28,19)
        if index in [1,2,6] or 7<=index<=9:
            poly(lit,21,17,24,11,27,17,24,21)
    sheet.paste(icon,(0,48*index))
import re
src=(out.parents[1]/"java/dev/uem/v3/Wilds.kt").read_text()
for index,body in enumerate(re.findall(r"0xff([a-f0-9]{6})",src)):
    if index<11:continue
    icon=Image.new("RGBA",(48,48))
    d=ImageDraw.Draw(icon)
    c="#"+body
    w=10+index%6
    d.ellipse((5,32,43,41),fill="#0b1b39a0")
    for sign in [-1,1]:
        x=24+sign*w
        d.polygon((x,26,x+sign*6,8+index%11,24,16),fill=c,outline=ink,width=2)
        d.ellipse((x-4,28,x+4,38),fill=c,outline=ink,width=2)
    d.ellipse((24-w,10,24+w,38),fill=c,outline=ink,width=2)
    d.rectangle((14,22,34,28),fill=ink)
    for x in [18,29]:d.rectangle((x,23,x+2,25),fill=snow)
    for x in range(18,31,6):d.polygon((x-4,15,x,3+index%9,x+3,15),fill=sun,outline=ink)
    if index>=20:d.polygon((24,10,28,15,24,20,20,15),fill=snow,outline=ink)
    sheet.paste(icon,(0,48*index))
sheet.save(out/'wilds.png')

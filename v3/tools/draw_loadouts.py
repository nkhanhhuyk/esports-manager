"""Original 24 px item and Spell emblems. Ordinals match TideKit.kt."""
from PIL import Image, ImageDraw
from pathlib import Path
atlas=Image.new("RGBA",(192,600))
cols=["#ff915c","#da93ff","#83caff","#76efbd","#fee077","#66f6ff"]
for n in list(range(22))+list(range(24,40)):
    tile=Image.new("RGBA",(24,24),"#0e1729")
    d=ImageDraw.Draw(tile)
    k=(list(range(6))+[0,0,0,1,1,1,2,2,2,3,3,3,4,4,5,5])[n] if n<22 else (n*5)%6
    c=cols[k]; w="#fff6d6"; b="#263656"
    d.rounded_rectangle((1,1,22,22),4,b,c if n>=6 else "#4b698c")
    def line(*p,color=w,width=2): d.line(p,color,width)
    def disk(x,y,r,color=c): d.ellipse((x-r,y-r,x+r,y+r),color)
    def poly(*p): d.polygon(p,c)
    # Distinct silhouettes and secondary colours for full builds at phone scale.
    if n==6:
        line(4,20,17,7,color="#853d67",width=4)
        line(4,20,16,8,color="#ffb862")
        poly(19,3,9,7,13,9,15,15)
        line(8,11,15,17,color="#ff5835");line(19,4,13,10)
        line(4,6,9,4,6,9,10,8,color="#89f3ff",width=1)
    elif n==7:
        poly(6,3,16,5,20,10,19,16,10,21,14,15,14,10)
        line(6,4,12,9,15,16,10,20)
        line(4,16,5,12,10,8,color="#6debbb",width=3)
    elif n==8:
        line(4,20,15,9,color="#e77b43",width=4)
        poly(8,7,12,3,21,12,17,16)
        line(7,7,12,2,15,5,width=3)
        line(16,15,20,11,width=3)
        line(11,7,16,12,color="#9d4750")
    elif n==9:
        poly(4,19,7,9,14,4,21,3,17,13,9,17)
        line(6,17,9,8,19,4,color="#81e5ff",width=3)
        line(3,21,17,7)
        line(14,14,20,15,color="#86edff")
    elif n==10:
        disk(12,12,6);disk(15,10,5,b)
        d.ellipse((2,9,21,15),outline="#77faff")
        disk(18,9,2,w)
    elif n==11:
        poly(5,11,9,13,13,3,18,9,19,14,16,20,8,20,5,16)
        poly(4,8,6,4,8,10)
        disk(12,16,4,"#fc528d")
        line(11,17,14,11,15,17,width=2)
    elif n==12:
        poly(3,7,8,4,12,7,16,4,21,7,17,12,16,19,7,19,6,12)
        line(4,7,8,5,12,9,16,5,20,7)
        line(6,12,12,14,18,12,color=b)
        line(12,10,12,18,color="#5280b1")
    elif n==13:
        poly(7,6,11,3,16,5,17,11,21,19,13,17,9,20,3,18,6,12)
        disk(12,9,4,"#343064")
        line(4,18,9,12,15,12,20,18,color="#ce9bff",width=3)
        line(7,7,11,4,15,6)
    elif n==14:
        disk(12,12,9);disk(12,12,7,b);disk(12,12,5,"#d7924f")
        line(6,12,12,5,18,12,12,19,6,12);disk(12,12,2,"#95eded")
    elif n in (0,24):
        line(5,19,17,7,color="#e59c54",width=3)
        poly(7,14,14,5,20,3,17,11,10,16)
        line(9,14,19,4,width=1)
        line(5,11,13,19)
        if n==24: line(5,4,19,18,color="#fa8661",width=4)
    elif n in (1,39):
        disk(12,12,7,b)
        poly(12,3,18,10,12,20,6,10)
        line(12,4,10,11,12,18)
        if n==39: line(8,11,16,11)
    elif n in (2,28,37):
        poly(4,6,12,3,20,6,18,15,12,21,6,15)
        line(6,8,12,6,18,8,16,14,12,18,8,14,6,8,color=b)
        if n==28: line(12,6,12,18)
        if n==37: line(6,15,6,8,9,8,9,11,14,11,14,8,17,8,17,15)
    elif n in (3,15,16,17,27):
        if n==16: poly(4,16,7,12,8,6,12,4,16,6,17,12,20,16);disk(12,18,2,w)
        elif n==17: poly(4,13,12,3,20,13,16,19,8,19);line(7,13,10,16)
        else:
            for a,z in ((7,11),(17,11),(12,7),(12,16)): disk(a,z,4)
            disk(12,12,3,w)
            if n==27: line(4,12,20,12);line(12,4,12,20)
            if n==15: disk(12,12,5,b);disk(12,12,2)
    elif n in (4,18,19,30):
        for a in (4,9,14): poly(a,7,a+4,4,a+3,12,a-1,18,a+1,11)
        if n==18: line(5,18,19,13)
        if n==19: disk(16,15,4);disk(16,15,2,w)
        if n==30: line(4,5,19,20,width=3)
    elif n in (5,20,21,36):
        poly(3,12,9,6,15,6,21,12,15,17,9,17)
        disk(12,12,4,b);disk(12,11,2,w)
        if n==20: line(6,18,18,5)
        if n==21: line(12,2,12,7);line(12,17,12,21)
        if n==36: d.ellipse((3,3,20,20),outline=w)
    elif n==25: poly(14,3,5,13,11,13,8,21,19,9,13,9)
    elif n==26:
        for x in (5,12): line(x,5,x+6,12,x,19,width=3)
    elif n==29: line(4,10,10,17,19,6,width=4)
    elif n==31: line(4,8,12,16,20,8,width=3);line(4,19,20,19)
    elif n==32:
        d.ellipse((4,3,19,20),outline=c,width=3);line(4,12,17,12,12,7)
    elif n==33: poly(4,19,6,8,10,11,13,3,17,11,20,9,18,19);disk(12,14,3,w)
    elif n==34: poly(4,19,6,10,9,14,13,3,15,14,19,10,20,19)
    elif n==35: line(5,5,18,5,6,18,18,18,5,5)
    elif n==38: d.ellipse((5,5,18,18),outline=c,width=3);line(4,20,19,4,width=3)
    atlas.paste(tile,(n%8*24,n//8*24))
# Stable indexes for new equipment following the Spell tiles.
import re
src=(Path(__file__).resolve().parents[1]/"app/src/main/java/dev/uem/v3/TideKit.kt").read_text()
for row in re.findall(r'R(\d+)\("[^"]+",\d+,(\d+),\d+,"[^"]+","([^"]+)"',src):
    item,fam,group=row
    n=int(item)+18
    tile=Image.new("RGBA",(24,24),"#121e34")
    d=ImageDraw.Draw(tile)
    c=cols[int(fam)]
    edge="#fffac9"
    d.rounded_rectangle((0,0,23,23),4,outline=c)
    if group in ("Magic","Vision","Basic"):
        d.polygon((5,10,12,4,19,10,12,19),fill=c,outline=edge)
        d.line((6,10,18,10,12,18,10,10,12,4),fill="#184b76")
    elif group in ("Tempo","Physical","Hybrid"):
        d.polygon((6,16,15,4,20,3,19,9,8,18),fill=c,outline=edge)
        d.line((4,12,12,20),fill=edge,width=2)
        d.line((4,20,8,16),fill=c,width=3)
    elif group in ("Jungle","Boots"):
        d.polygon((6,4,13,4,14,12,20,15,19,18,5,18),fill=c,outline=edge)
        d.line((6,9,14,9,9,11),fill="#214461",width=2)
    elif group in ("Consumable","Aid"):
        d.ellipse((5,8,18,19),fill=c,outline=edge)
        d.rectangle((9,4,14,10),fill=c)
        d.line((8,4,15,4),fill=edge,width=2)
        d.line((9,12,9,14),fill=edge,width=2)
    else:
        d.polygon((5,6,12,3,19,6,18,15,12,20,6,15),fill=c,outline=edge)
        d.polygon((8,8,16,8,12,17),fill="#213650")
    for j in range(5):
        if n>>j&1:d.rectangle((2+j*4,20,3+j*4,21),fill=edge)
    atlas.paste(tile,(n%8*24,n//8*24))
atlas.save(Path(__file__).resolve().parents[1]/"app/src/main/res/drawable-nodpi/loadouts.png")

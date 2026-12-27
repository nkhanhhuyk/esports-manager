"""Breachwire wall materials and first person silhouettes for the five launch-slice weapons."""
from pathlib import Path
from PIL import Image,ImageDraw
from random import Random

out=Path(__file__).resolve().parents[1]/"app/src/main/res/drawable-nodpi"
themes=[("#68778b","#a4b3c6","#ffaa51"),("#706581","#d5b6ac","#ff8ed6"),("#708fab","#b3d1d8","#56fff7"),
        ("#b76447","#ecba77","#60ece5"),("#527888","#b2beae","#ffce5d"),("#ba7064","#f2be95","#82fee8"),
        ("#7592ac","#deeffd","#62ecdb"),("#504658","#ab7a60","#ff8333")]
navy="#0c172a"
mat=Image.new("RGB",(256,8*64))
r=Random(300)
for theme,(base,trim,accent) in enumerate(themes):
    for style in range(4):
        b=Image.new('RGB',(64,64),base)
        d=ImageDraw.Draw(b,"RGBA")
        def rect(x,y,w,h,col,edge=None):d.rectangle((x,y,x+w-1,y+h-1),col,edge)
        if theme in (1,3,5,7):
            for v in range(0,64,6):
                for u in range(-10 if v%12 else 0,64,20):
                    rect(u,v,20,6,r.choice(["#ffffff10","#ffffff05","#00000008"]),"#170b2522")
        else:
            for u in range(0,64,16):
                rect(u,0,1,64,"#0e192842");rect(u+1,0,1,64,"#ffffff38")
        for _ in range(150):
            rect(r.randrange(64),r.randrange(64),r.randrange(1,4),1,r.choice(["#00000014","#ffffff18"]))
        rect(0,0,64,4,navy);rect(0,4,64,2,trim)
        rect(0,54,64,10,navy);rect(0,55,64,4,base)
        if style==0:
            rect(9,13,46,18,navy,trim)
            for x in range(12,50,10):
                rect(x,15,8,14,"#1f3d5a");rect(x,16,8,4,accent+"88")
            rect(6,31,52,2,navy)
            if theme in (1,3,5): # striped awning
                for x in range(4,60,8):rect(x,10,8,6,accent if x%16==4 else trim,navy)
        elif style==1:
            rect(5,5,6,49,navy);rect(6,6,3,48,trim)
            rect(19,16,30,39,navy,trim)
            for y in range(19,54,3):rect(21,y,26,2,base)
            rect(25,10,16,3,accent,navy)
        elif style==2:
            rect(0,37,64,6,navy);rect(0,39,64,2,accent)
            rect(23,12,18,18,navy,trim)
            for k in range(-5,6):
                rect(31+abs(k),21+k,4,1,accent)
            rect(25,20,9,3,accent)
        else:
            rect(0,0,64,64,navy)
            rect(4,4,56,56,base,trim)
            for y in range(9,60,6):rect(6,y,52,2,navy+"66")
            for a in [7,56]:d.line((a,7,63-a,56),accent,4)
            rect(23,25,18,14,navy,trim);rect(26,29,12,3,accent)
        mat.paste(b,(style*64,theme*64))
mat.save(out/"facades.png")
# Weapons are drawn towards the vanishing point. The left hand holds the fore-end.
sheet=Image.new("RGBA",(160,100*5))
for i,color in enumerate(["#ffac52","#5fe9e8","#fe7551","#b39cff","#b9f562"]):
    gun=Image.new("RGBA",(160,100))
    d=ImageDraw.Draw(gun)
    def p(c,*pts):d.polygon(pts,c,navy)
    def l(c,*pts,w=1):d.line(pts,c,w)
    x=14 if i==0 else 4
    y=26 if i==0 else 12
    # sleeve and glove
    p("#23344f",0,100,35,63,60,56,85,83,68,100)
    p("#121d33",6,100,36,68,53,78,37,100)
    l(color,12,96,34,74,45,79,w=3)
    p("#3b5065",26,69,36,48,57,40,79,61,53,92)
    for a in range(4):p("#233145",31+a*4,58+a*5,43+a*5,48+a*6,49+a*5,55+a*6,38+a*4,65+a*5)
    if i!=0:
        p("#23324a",x,y,x+7,y-4,53,34,43,55,x,y+9)
        l("#95afc4",x+3,y,x+12,y+1,44,31,w=2)
    start=12 if i!=0 else 14
    p("#334861",start,y+9,start+9,y+4,80,28,148,97,70,110,start,y+22)
    p("#142338",start,y+10,66,41,93,104,71,102,start,y+23)
    p("#577084",start,y+8,start+13,y+4,93,30,58,45)
    for a in range(6):
        z=19+a*6
        l(navy,z,24+a*4,z+7,36+a*4,w=3)
    p("#192739",46,37,72,25,104,42,159,87,159,100,74,100)
    p("#435872",48,37,70,30,94,45,160,97,160,100,112,100)
    p("#192a42",47,41,88,66,112,100,74,100)
    l(color,53,47,93,74,105,98,w=3)
    p("#344963",48,32,75,24,104,41,77,51)
    for a in range(6):l("#a9bfd0",54+a*4,33+a*2,75+a*4,27+a*2)
    if i in (1,2,3):
        x=68 if i==1 else 75
        rad=[0,10,13,18][i]
        d.ellipse((x-rad,25-rad,x+rad,25+rad),navy,"#57789e",2)
        d.ellipse((x-rad+4,29-rad,x+rad-4,21+rad),"#20405d",color)
        l(color,x-4,25,x+4,25);l(color,x,21,x,29)
        if i==3:l("#bdd8fc",x-10,21,x-4,15,w=2)
    elif i==4:
        p("#6e522f",10,27,32,30,62,61,52,73,30,54)
        for a in range(5):l(navy,21+a*6,38+a*5,34+a*6,33+a*5,w=2)
    else:
        p("#202b44",47,35,57,28,70,29,79,40,71,48)
        l(color,57,32,58,35,w=2);l(color,69,36,70,39,w=2)
    p("#101c2e",78,62,99,53,128,75,106,87)
    l(color,92,66,99,62,115,75,w=3)
    sheet.paste(gun,(0,i*100))
sheet.save(out/"hands.png")

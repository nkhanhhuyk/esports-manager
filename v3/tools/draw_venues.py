"""Bake original district blueprints into identical collision, sight and terrain data.
Each wing lists its pad, primary gate, connector and approach. Hand-authored crosslinks
create a common mid, a ring, or separate flanks. Only decorative noise uses randomness.
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageColor
import math, random
main=Path(__file__).resolve().parents[1]/"app/src/main"
out=main/"res/drawable-nodpi"
# name, theme, briefing, attack/defence spawns, wings, additional connections
blueprints=[
("Keelwater",4,"A long pier looks over the cargo yard. Slip around the ferry to contest the north dock.",
(29,32),(29,5),[(8,12,8,21,17,13,13,30),(42,9,48,17,37,19,42,27)],
[[8,12,5,9,6,6,16,6,17,13],[13,30,24,20,37,19],[17,13,24,16,24,20],[48,17,51,24,42,27]]),
("Cinnabar",3,"The middle shrine sits above two canyon mouths. Trade a long flank for a short approach through the bazaar.",
(23,34),(24,5),[(7,17,10,24,14,12,16,27),(29,10,22,16,32,20,25,24),(46,14,42,22,37,11,39,30)],
[[7,17,5,11,12,7,14,12,22,16],[16,27,25,24,32,20,42,22],[37,11,32,20],[46,14,49,25,39,30]]),
("Kiln",0,"Four foundries span staggered yards. Cut through the casting hall or use the outer conveyors.",
(32,33),(26,5),[(7,12,6,19,14,16,12,28),(21,17,19,24,24,11,25,29),(35,9,32,17,39,16,34,24),(50,16,48,24,43,11,40,29)],
[[7,12,14,16,21,17],[12,28,19,24],[24,11,32,17,34,24,40,29],[39,16,50,16],[43,11,46,6,35,9]]),
("Night Arcade",1,"The elevated plaza overlooks a crooked service street. A switchback below B conceals a late push.",
(17,30),(21,5),[(6,11,10,18,17,11,8,25),(38,16,31,21,39,9,25,28)],
[[6,11,5,6,15,5,17,11,23,15,31,21],[38,16,43,24,34,30,25,28],[8,25,19,19,23,15]]),
("Helix",2,"The ring corridor circles two labs. A third pad guards the east service airlock.",
(31,31),(26,5),[(8,10,6,19,16,14,13,24),(24,18,21,24,28,11,26,27),(44,10,44,21,37,17,40,27)],
[[16,14,17,8,28,11,34,6,44,10],[13,24,21,24],[24,18,31,22,37,17,44,21],[6,19,16,14]]),
("Glasshouse",5,"Fight through a hotel courtyard and a walled garden. Both connect to the west gallery.",
(33,32),(20,6),[(9,15,13,22,17,11,20,29),(41,9,43,18,31,14,44,27)],
[[9,15,5,22,9,28,20,29],[13,22,24,19,31,14,41,9],[17,11,24,19,34,23,43,18],[34,23,33,32]]),
("Whitecap",6,"Separated ridge paths reach the relay towers. The lower weather station has a second entrance behind the ridge.",
(27,36),(22,5),[(8,12,13,20,17,9,7,27),(22,18,21,26,27,12,16,32),(36,12,33,21,42,9,30,29),(49,18,45,26,40,17,38,31)],
[[8,12,5,19,7,27],[13,20,22,18],[27,12,33,21,40,17,49,18],[21,26,30,29,38,31],[42,9,49,12,49,18]]),
("Downshaft",7,"Branching tunnels meet at the pump room. Break sight around the ore lifts to enter the deep vault.",
(24,30),(28,6),[(7,15,9,22,13,10,16,25),(23,10,21,17,29,15,21,23),(40,16,39,24,43,10,32,26)],
[[13,10,18,5,23,10],[9,22,14,17,21,17],[29,15,34,19,40,16],[21,23,32,26],[43,10,36,6,28,6]]),
("Rivet Works",0,"A fork at the smelter divides the pipe room from the loading docks.",
(31,33),(19,6),[(8,16,8,24,16,14,21,27),(34,10,29,18,41,15,29,26),(48,17,46,25,42,10,39,30)],
[[8,16,6,10,15,6],[16,14,29,18],[41,15,46,25],[8,24,14,30,21,27,29,26,39,30]]),
("Hill Market",1,"The tram station and market stalls offer diagonal approaches. A short passage links the two inner sites.",
(22,32),(33,6),[(6,17,9,25,14,13,16,29),(19,9,20,19,24,12,18,24),(33,17,31,24,38,11,28,29),(48,11,47,21,42,16,40,28)],
[[6,17,8,9,19,9],[14,13,20,19,33,17,42,16],[31,24,40,28]]),
("Prism Array",2,"Reach the reactor through the coolant loop or fight for the optics wing.",
(25,36),(27,5),[(12,9,7,17,20,13,11,28),(43,15,39,24,34,10,31,31)],
[[7,17,19,20,20,13],[19,20,27,26,39,24],[34,10,29,18,43,15,47,24,41,31,31,31]]),
("Salt Crown",3,"The cliff path loops behind a fort above two street sites.",
(18,34),(25,6),[(10,11,5,20,17,14,9,29),(28,18,24,25,32,11,20,28),(46,9,47,19,38,17,39,28)],
[[10,11,17,6,25,6],[17,14,24,25],[28,18,38,17,39,28],[9,29,18,23,20,28]]),
("Tide Engine",4,"Customs controls the centre of the dry docks. Watch the quay behind the ferry terminal.",
(23,33),(30,5),[(8,15,6,23,16,12,14,28),(25,11,25,21,20,16,26,27),(41,17,44,26,46,10,36,29)],
[[8,15,7,9,16,12,20,16,25,21],[25,11,35,11,41,17],[14,28,26,27,36,29]]),
("Lantern Row",5,"Split between residential alleys, the library and the gardens above the arcade.",
(28,34),(23,6),[(7,10,8,17,15,12,11,26),(20,16,20,25,26,11,25,29),(37,10,32,19,42,16,35,28),(49,15,50,22,44,10,44,30)],
[[8,17,20,16,32,19],[7,10,13,5,23,6],[42,16,44,30],[11,26,20,25,25,29]]),
("Aurora Relay",6,"Cross the glacier to reach a recessed station or rotate through the cabin trail.",
(30,32),(19,5),[(7,13,13,21,16,9,19,27),(38,11,43,21,31,17,39,27)],
[[7,13,5,21,11,29,19,27],[16,9,22,18,31,17,39,27],[38,11,29,5],[13,21,22,18,26,25,30,32]]),
("Fault Chamber",7,"The archive lies behind a circular access tunnel. Two side vaults offer tight corners.",
(24,34),(29,6),[(9,16,7,24,13,10,15,30),(26,10,20,18,32,17,24,26),(46,16,41,23,40,10,36,30)],
[[9,16,20,18,24,26,32,17,46,16],[13,10,23,5],[36,30,46,29,41,23]]),
]

# Ground, sealed roofs, trim, edge environment, landmark accent
palettes=[
("5c687c","28384e","aac6d3","192333","ff944d"),
("666080","2e314e","c8b1dd","201932","f38bc9"),
("51718c","283754","96deef","122438","70ffd7"),
("c68456","744244","ffdc9a","452935","74e6de"),
("477c8c","223950","8bd1dc","14374e","ffd064"),
("a66d69","552f47","f9b47d","22213b","f9e18e"),
("7795ba","364366","c1ecff","253654","97ffca"),
("66586c","332a40","cca999","141122","ffa357")]
def blueprint(row,index):
    name,theme,desc,attack,defence,wings,extra=row
    # Union of rooms, halls, service passages and outdoor paths.
    field=Image.new("L",(60,44))
    draw=ImageDraw.Draw(field)
    rng=random.Random(index+4242)
    points={}
    def hall(points,width=3):
        for a,b in zip(points,points[1:]):
            x,y=a;X,Y=b
            steps=max(abs(X-x),abs(Y-y),1)
            for k in range(steps+1):
                i=round(x+(X-x)*k/steps)
                j=round(y+(Y-y)*k/steps)
                r=width//2
                draw.rectangle((i-r,j-r,i+r,j+r),fill=1)
    def room(p,w,h):
        x,y=p
        draw.rounded_rectangle((x-w,y-h,x+w,y+h),radius=1 if theme in [0,1,2,5] else 3,fill=1)
    for spawn,token in [(defence,'!'),(attack,'@')]:
        room(spawn,5,2)
        points[spawn]=token
    mid=(sum(v[6] for v in wings)//len(wings),attack[1]-7)
    for i,(a,b,c,d,e,f,g,h) in enumerate(wings):
        pad=(a,b);gate=(c,d);turn=(e,f);entry=(g,h)
        points[pad]=chr(65+i)
        points[gate]=chr(97+i)
        points[turn]=str(i)
        room(pad,4,3);room(gate,2,2);room(entry,3,2)
        # Side paths have different elbow shapes. Leave space behind the site for retakes.
        elbow=(a,defence[1]) if (theme+i)%3==0 else ((a+defence[0])//2,min(b,defence[1])+1)
        hall([defence,elbow,pad])
        if theme in (0,2,5):
            hall([attack,(g,attack[1]),entry,(c,h),gate,(c,b),pad])
            hall([mid,(e,mid[1]),turn,(a,f),pad])
        else:
            hall([attack,entry,gate,pad],5 if i==(index%len(wings)) else 3)
            hall([mid,turn,pad])
        if i==0: hall([attack,mid],3)
    for route in extra: hall(list(zip(route[::2],route[1::2])))
    def connected():
        todo=[attack];seen=set(todo)
        for x,y in todo:
            for pt in ((x+1,y),(x-1,y),(x,y+1),(x,y-1)):
                if field.getpixel(pt)==1 and pt not in seen:
                    seen.add(pt);todo.append(pt)
        return len(seen)==field.histogram()[1]
    def crates(x,y,w,h):
        area=[(a,b) for a in range(x,x+w) for b in range(y,y+h)]
        if all(field.getpixel(pt)==1 and pt not in points and abs(pt[1]-attack[1])>1 and abs(pt[1]-defence[1])>1 for pt in area):
            for pt in area:field.putpixel(pt,2)
            if not connected():
                for pt in area:field.putpixel(pt,1)
    for i,(a,b,c,d,e,f,g,h) in enumerate(wings):
        crates(a-3,b+1,2,1);crates(a+2,b-2,1,2)
        crates(g+1,h-1,1,2)
        crates(e-1,f+1,1,1)
    for k in range(45):
        x=rng.randint(5,48);y=rng.randint(7,28)
        if sum(field.getpixel((x+a,y+b))==1 for a in [-1,0,1] for b in [-1,0,1])>=8:
            crates(x,y,1,1+k%2)
    assert connected()
    _,_,x1,y1=field.getbbox()
    width=x1+3;height=y1+2
    grid=[''.join(points.get((x,y),'#.+ '[field.getpixel((x,y))]) for x in range(width)) for y in range(height)]
    assert all(row[0]==row[-1]=='#' for row in grid)
    return grid

def bake(rows,theme,index,key):
    rng=random.Random(844+index)
    ground,roof,trim,sea,accent=['#'+s for s in palettes[theme]]
    W,H=len(rows[0])*16,len(rows)*16
    img=Image.new('RGB',(W,H),sea)
    d=ImageDraw.Draw(img,'RGBA')
    def rect(x,y,w,h,c,out=None): d.rectangle((x,y,x+w-1,y+h-1),c,out)
    def line(c,*p,w=1): d.line(p,c,width=w)
    def disk(x,y,r,c): d.ellipse((x-r,y-r,x+r,y+r),c)
    def free(i,j):return 0<=j<len(rows) and 0<=i<len(rows[0]) and rows[j][i]!='#'
    # Outside the venue: wharf water, rock strata, snow slopes or rooftops.
    for _ in range(2800):
        x,y=rng.randrange(W),rng.randrange(H)
        if theme in [3,6,7]:disk(x,y,rng.randint(1,15),rng.choice(['#ffffff06','#0000000d']))
        else:rect(x,y,rng.randint(3,20),rng.randint(1,2),trim+'24')
    # Silhouettes outside the play space. Tile painting below always takes precedence.
    decor=random.Random(index+7304)
    shadow='#080e27'
    for y0 in range(35,H,69):
        for x0 in range(30,W,73):
            x=x0+decor.randrange(-11,12); y=y0+decor.randrange(-11,12)
            if free(x//16,y//16) or decor.random()<(.55 if theme in (0,2,3) else .32): continue
            if theme==4: # Drift, buoys and moored pilot boats
                if decor.randrange(4):
                    disk(x,y,6,trim+'24');disk(x,y,3,roof);rect(x-1,y-4,2,3,accent)
                    line('#799abb',x-4,y+1,x+4,y+1)
                    continue
                for i in range(3):line(trim+'70',x-13-i*7,y+8,x-19-i*7,y+17)
                d.polygon([(x-23,y-9),(x+11,y-9),(x+28,y),(x+11,y+9),(x-23,y+9)],roof,trim)
                rect(x-17,y-7,17,14,'#a25346',shadow);rect(x-19,y-6,5,12,shadow)
                rect(x-1,y-6,9,12,trim,shadow);rect(x+4,y-4,3,8,sea)
                rect(x+13,y-2,5,4,accent)
            elif theme in (0,2): # Pipe racks and cooling towers, optics arrays
                line(roof,x,y,x+62,y,x+62,y-22,w=10)
                line(trim+'52',x,y-3,x+64,y-3,x+64,y-22,w=2)
                for i in (28,51):rect(x+i,y-6,5,12,roof,shadow)
                for r,c in [(23,shadow),(21,roof),(18,trim+'67'),(16,sea),(13,roof)]:
                    disk(x,y,r,c)
                if theme==0:
                    for t in range(-11,12,4):rect(x+t,y-8,2,16,shadow)
                    rect(x-4,y-21,8,3,accent)
                else:
                    disk(x,y,9,'#23609b');disk(x,y,5,accent+'85')
                    for a in (-1,1):line(trim,x+a*17,y-13,x,y,x-a*17,y-13,w=1)
            elif theme in (1,5): # Rooftop gardens and illuminated city blocks
                if theme==5 and decor.randrange(2):
                    for step in range(5):
                        a=x+decor.randrange(-25,26);b=y+decor.randrange(-25,26)
                        disk(a+3,b+4,13,shadow);disk(a,b,12,'#254455');disk(a-3,b-3,9,'#356665')
                        disk(a-5,b-4,5,'#4c7c6a')
                    continue
                rect(x-26,y-19,52,56,shadow)
                for yy in range(0,33,7):
                    for xx in range(-22,22,6):
                        rect(x+xx,y+yy,4,4,decor.choice([accent+'92',trim+'87',roof]))
                rect(x-27,y-22,54,35,roof,trim+'76')
                rect(x-20,y-14,21,19,sea,shadow)
                for i in range(-10,4,3):rect(x-17,y+i,15,1,trim+'77')
                rect(x+6,y-23,15,3,accent);rect(x+8,y+10,14,3,accent)
                line(trim,x+13,y-5,x+13,y-33);disk(x+13,y-33,2,accent)
            elif theme==3: # Weathered mesas and cacti
                for r,c in [(27,shadow+'70'),(23,'#743949'),(17,'#91504c'),(16,'#764044')]:
                    disk(x,y,r,c)
                line('#3b625a',x-9,y+7,x-9,y-13,w=6)
                line('#46746a',x-15,y-9,x-15,y-3,x-2,y-3,x-2,y-7,w=4)
                rect(x-11,y-13,2,17,'#94a46d');disk(x-9,y-14,2,'#ffc058')
            else:
                for i in range(5):
                    a=x+decor.randrange(-20,24); b=y+decor.randrange(-20,24)
                    if theme==6:
                        disk(a,b,11,shadow+'78')
                        for dy,r in ((0,11),(-8,9),(-14,6)):
                            d.polygon([(a-r,b+dy),(a+r,b+dy),(a,b+dy-16)],'#284154',shadow)
                            d.polygon([(a-r*.7,b+dy-6),(a+r*.55,b+dy-8),(a,b+dy-16)],'#809db6')
                    elif decor.randrange(4)==0:
                        d.polygon([(a,b+6),(a-5,b),(a-4,b-11),(a+1,b-20),(a+5,b-11),(a+6,b)],'#593960','#9262ad')
                        line('#d597ba',a,b+3,a-1,b-12,a+1,b-20)
                    else:disk(a,b,decor.randrange(3,10),roof+'a0')
    rect(0,0,W,H,'#050d232d')
    for j,row in enumerate(rows):
        for i,tile in enumerate(row):
            x,y=i*16,j*16
            if tile=='#' and not any(free(i+a,j+b) for a in (-1,0,1) for b in (-1,0,1)):continue
            if tile=='#':
                rect(x,y,16,16,roof)
                if theme in [0,1,2,5]:
                    rect(x+1,y+1,14,14,'#ffffff0b','#0000003a')
                    if (i*3+j)%9==1:
                        rect(x+3,y+3,10,10,'#091831',trim+'60')
                        for a in range(5,12,2):rect(x+4,y+a,8,1,trim+'70')
                elif theme==4:
                    for k in range(0,16,4):rect(x+k,y,1,16,trim+'30')
                    if (i+j)%6==0:disk(x+8,y+8,4,accent+'a0')
                else:
                    for k in range(7):
                        disk(x+rng.randint(3,13),y+rng.randint(3,13),rng.randint(2,4),rng.choice([trim+'1f','#00000025']))
                continue
            rect(x,y,16,16,ground)
            if theme==4:
                for a in range(0,16,4):rect(x,y+a,16,1,'#2523403d')
            elif theme in [2,5,0,1]:
                rect(x,y,16,16,'#ffffff08','#08132922')
                if (j*3+i)%7==0:rect(x+1,y+1,14,1,trim+'50')
            else:
                for _ in range(10):rect(x+rng.randrange(16),y+rng.randrange(16),2,1,rng.choice(['#080d2530','#ffefd820']))
            if not free(i,j-1):
                rect(x,y,16,6,roof);rect(x,y,16,1,trim);rect(x,y+6,16,3,'#00000055')
                if (i+j)%3==0:rect(x+3,y+2,10,2,accent)
            if not free(i,j+1):rect(x,y+14,16,2,trim)
            for a,offset in ((1,14),(-1,0)):
                if not free(i+a,j):rect(x+offset,y,2,16,trim+'bd')
            if tile=='+':
                rect(x,y+4,16,12,'#0d192e')
                rect(x,y,16,13,roof,accent)
                for a in (3,12):line(accent,x+a,y+2,x+15-a,y+10)
            if tile in '!@':
                col='#ff7370' if tile=='!' else '#73ffd7'
                for dx in (-20,0,20):
                    z=1 if tile=='!' else -1
                    line(col,x+dx,y+7,x+dx+7,y+7+z*5,x+dx+14,y+7,w=2)
    for j,row in enumerate(rows):
        for i,tile in enumerate(row):
            if tile not in 'ABCD':continue
            col=['#ffbc55','#d0a8ff','#85faff','#ff7688'][ord(tile)-65]
            x=i*16+8;y=j*16+8
            poly=[(x-30,y-18),(x-18,y-29),(x+18,y-29),(x+30,y-18),(x+30,y+18),(x+18,y+29),(x-18,y+29),(x-30,y+18)]
            d.polygon(poly,fill='#131b35bd',outline=col,width=2)
            d.ellipse((x-18,y-18,x+18,y+18),outline=col,width=1)
            for a in [-1,1]:rect(x+22*a,y-6,2,12,col)
    img.save(out/(key.lower()+'.png'),optimize=True)

source=main/'java/dev/uem/v3/VenueTiles.kt'
code='package dev.uem.v3\n\n// Baked by tools/draw_venues.py. Preserve these tiles for revision 10.\ninternal object VenueTiles {\n'
for idx,row in enumerate(blueprints):
    name,theme,description,a,b,wings,_=row
    grid=blueprint(row,idx)
    key=name.upper().replace(' ','_')
    print(name,len(grid[0]),len(grid),sum(c not in '#+' for line in grid for c in line))
    bake(grid,theme,idx,key)
    code+='    const val '+key+'="""\n'+'\n'.join(grid)+'\n"""\n'
source.write_text(code+'}\n')

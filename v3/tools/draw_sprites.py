"""Original 1px sprite designs. Regenerate from v3/ with Pillow 13. No external art inputs."""
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).resolve().parents[1]/'app/src/main/res/drawable-nodpi'
out.mkdir(parents=True,exist_ok=True)
ink = '#130f20'
light = '#fff6ca'
silver = '#bacadd'
metal = '#465370'
gold = '#f9b742'
black = '#222435'
# Hair, armour, light, skin. Row order matches Arsenal.
styles = [
('d88036','953638','ffd067','bd7240'),('9361de','46286d','ee9bfd','d79170'),
('58dcee','2971cd','aefcff','ffbb93'),('fff7d0','247766','fce067','a7654c'),
('ffe298','e7ecee','45ffe4','f6b389'),('203550','2d83a7','8efcfc','9a5c46'),
('e05140','a82f35','ffb950','754642'),('84c842','326544','e0fb74','da8c56'),
('f65892','9a234e','ffae4e','ffbf98'),('8596dc','393979','e5ccff','f8af8b'),
('f3f7eb','8c50be','ffe896','bb7554'),('249b87','275557','95ffca','efac7d')]
def tone(c,v):
    return tuple(max(0,min(255,int(int(c[i:i+2],16)*v))) for i in (1,3,5))
def box(x,y,w,h,c,rim=None):
    if w>0 and h>0: d.rectangle((x,y,x+w-1,y+h-1),c,outline=rim)
def oval(x,y,w,h,c,rim=None): d.ellipse((x,y,x+w-1,y+h-1),c,outline=rim)
def poly(c,*points,rim=ink): d.polygon(points,c,outline=rim)
def line(c,*points,w=1): d.line(points,c,width=w)
def gem(x,y,c):
    poly(c,x,y-4,x+3,y,x,y+4,x-3,y)
    box(x-1,y-1,2,2,'white')
def plate(x,y,w,h,c):
    box(x,y,w,h,ink)
    box(x+1,y+1,w-2,h-2,tone(c,.52))
    box(x+1,y+1,w-3,h-4,c)
    box(x+2,y+1,w-4,1,tone(c,1.42))
    box(x+1,y+2,1,h-5,tone(c,1.25))

def character(i,frame,wire):
    hair,coat,glow,skin=['#'+v for v in styles[i]]
    helmet = i in (0,1,5,6,9,11)
    if wire: coat=['#4b6061','#493664','#374765','#56553b','#476478','#445063',
                   '#8c393d','#3a5b45','#5b3752','#413e58','#9c7135','#27566a'][i]
    boots = [0,3,1,-3,0,-1][frame]
    bob = [0,1,0,1,-2,3][frame]
    leap = [-1,0,0,0,3,-2][frame]
    x,y=24+leap,30+bob
    if not wire:
        # Trailing cape, hem, tabs.
        poly(tone(coat,.57),x-5,y-2,x-20,y+10+boots,x-12,y+9,x-15,y+15,x+4,y+10,x+6,y)
        line(glow,x-17,y+10+boots,x-5,y+3)
        if i in (1,2,4,8,10,11):
            poly(tone(hair,.61),x-6,y-17,x-17,y-21,x-23,y-14,x-16,y-15,x-22,y-5+boots,x-11,y-7,x-16,y+1,x,y-3)
            line(hair,x-20,y-8+boots,x-14,y-14,x-7,y-11,w=2)
    # Bent knees, greaves, separate heels.
    for s in (-1,1):
        k=24+s*(6+boots)
        yy=41-(abs(boots) if s*boots>0 else 0)
        line(ink,x+s*3,y+5,k,yy+4,w=8)
        line(tone(coat,.72),x+s*3,y+5,k,yy+3,w=5)
        plate(k-3,yy,8,7,metal if wire else coat)
        plate(k-3,yy+5,11,5,black)
        box(k-1,yy+6,4,1,glow if not wire else metal)
    plate(x-8,y-6,17,14,coat)
    plate(x-7,y-4,13,9,metal if wire else coat)
    box(x-7,y+5,15,3,ink)
    plate(x-1,y+4,6,5,gold if not wire else silver)
    if wire:
        plate(x-12,y-7,7,15,black)
        for u in (-6,-1,4): plate(x+u,y-1,5,6,metal)
        box(x+1,y-4,6,2,glow)
    else:
        line(gold,x-6,y-3,x+1,y+3,x+7,y-3)
        gem(x+2,y,glow)
    # Far arm.
    plate(x+6,y-4,8,9,coat)
    plate(x+10,y+1,6,6,skin)
    # Face with deliberate dark outline, jaw shadow and eye light.
    oval(x-9,y-22,22,22,ink)
    oval(x-8,y-21,20,19,tone(skin,.65))
    oval(x-5,y-19,17,15,skin)
    box(x-8,y-11,5,6,ink)
    box(x-7,y-10,4,4,skin)
    for ex in (x+1,x+8):
        box(ex,y-13,4,6,ink)
        box(ex+1,y-10,2,2,tone(glow,.68))
        box(ex+1,y-12,1,1,'white')
    line(ink,x+6,y-6,x+8,y-6)
    if helmet:
        helm=hair if not wire or i in (1,6,11) else metal
        oval(x-11,y-24,25,21,ink)
        oval(x-10,y-23,23,19,tone(helm,.55))
        oval(x-8,y-23,20,14,helm)
        line(tone(helm,1.6),x-6,y-20,x-1,y-22,x+5,y-22,w=2)
        plate(x-3,y-15,17,10,black)
        box(x,y-13,12,3,tone(glow,.72))
        box(x+2,y-13,7,1,light)
        box(x+9,y-12,2,2,'white')
        plate(x+1,y-7,9,5,helm)
        for j in (3,6,8): box(x+j,y-6,1,3,ink)
        if not wire:
            poly(gold,x-9,y-12,x-17,y-18,x-16,y-27,x-13,y-21,x-6,y-18)
            poly(gold,x+9,y-16,x+16,y-25,x+15,y-15,x+10,y-11)
            gem(x+2,y-18,glow)
        else:
            plate(x-10,y-14,8,10,metal)
            box(x-9,y-12,4,4,glow)
            if i%2: line(ink,x-8,y-14,x-9,y-26,w=2)
    else:
        poly(tone(hair,.68),x-10,y-8,x-13,y-13,x-10,y-22,x-5,y-24,x+4,y-26,
             x+11,y-23,x+15,y-15,x+6,y-17,x+4,y-13,x,y-16,x-4,y-9,x-7,y-12)
        poly(hair,x-10,y-17,x-6,y-22,x+3,y-25,x+10,y-22,x+12,y-17,
             x+6,y-20,x+4,y-16,x+1,y-20,x-6,y-13,x-5,y-18,rim=None)
        line(tone(hair,1.45),x-6,y-20,x,y-23,x+6,y-22,w=2)
        if wire:
            line(black,x-8,y-10,x-10,y-20,x-5,y-25,x+2,y-26,w=3)
            plate(x-11,y-15,8,11,black)
            box(x-9,y-13,4,5,glow)
            line(ink,x-7,y-7,x-4,y-4,x+4,y-4,w=2)
            if i in (3,7): plate(x-10,y-21,22,5,coat)
        else:
            gem(x-8,y-14,glow)
            if i in (2,8):
                poly(coat,x-14,y-18,x-8,y-22,x-3,y-30,x+9,y-21,x+16,y-17)
                line(glow,x-13,y-18,x+15,y-17)
            if i in (4,10):
                oval(x-10,y-30,22,7,None,gold)
                line(light,x-6,y-30,x+6,y-30)
            if i in (3,7):
                poly(coat,x-8,y-8,x-14,y-18,x-3,y-28,x+10,y-23,x+15,y-16,x+3,y-20)
                line(glow,x-10,y-17,x-2,y-25,x+9,y-22)
    # Shoulder, glove, forearm. Weapons rotate separately at runtime.
    plate(x-11,y-6,11,10,coat)
    plate(x-8,y+1,12,6,metal if wire else coat)
    box(x-9,y-4,6,2,glow)
    plate(x+1,y+1,7,6,black if wire else skin)

def weapon(i):
    if i<5:
        end=[23,32,41,49,36][i]
        col=[silver,'#6096b6','#ac8958','#5a9c81','#d87546'][i]
        if i: plate(0,12,15,7,metal)
        plate(8,11,13,9,black)
        plate(10,11,end-12,6,col)
        plate(end-6,12,8,4,metal)
        plate(9,16,6,8,black)
        if i in (1,2,3): poly(black,16,16,22,16,24,23,18,23)
        if i==3:
            plate(13,6,16,6,metal)
            box(26,7,2,3,'#a7ffff')
        elif i==4: plate(19,16,12,4,'#ae563e')
        elif i!=0: plate(12,8,6,4,metal)
        return
    n=i-5
    glow='#'+styles[n][2]
    if n in (0,6):
        plate(7,14,27,5,'#99532a')
        plate(25,4,13,24,metal)
        plate(23,9,17,13,gold)
        gem(32,15,glow)
    elif n in (3,9):
        line(ink,17,1,27,8,29,15,27,22,17,29,w=5)
        line(gold,17,1,27,8,29,15,27,22,17,29,w=3)
        line(light,17,1,9,15,17,29)
        line(glow,5,15,40,15,w=2)
        poly(glow,34,10,44,15,34,20)
    elif n in (2,4,8,10):
        plate(4,14,31,4,gold)
        oval(25,7,17,17,metal,gold)
        oval(27,9,13,13,glow,ink)
        oval(29,10,5,5,'white')
    else:
        poly(silver,7,17,23,12,41,5,35,14,25,18,9,19)
        line(glow,13,16,35,10,w=2)
        plate(10,10,4,13,gold)

sheet = Image.new('RGBA',(6*52,24*52))
for row in range(24):
    for frame in range(6):
        cell=Image.new('RGBA',(52,52))
        d=ImageDraw.Draw(cell)
        character(row%12,frame,row>=12)
        sheet.paste(cell,(frame*52,row*52))
sheet.save(out/'contestants.png')
weapons=Image.new('RGBA',(52,17*32))
for row in range(17):
    cell=Image.new('RGBA',(52,32))
    d=ImageDraw.Draw(cell)
    weapon(row)
    weapons.paste(cell,(0,row*32))
weapons.save(out/'armory.png')

# Front, front quarter, profile, rear quarter and rear for each Breachwire player.
# Mirror around the camera axis for the other three bearings. Guns draw at runtime.
def turn(i,frame,view):
    if view==2:
        character(i,frame,True)
        return
    hair,_,glow,skin=['#'+v for v in styles[i]]
    coat=['#4b6061','#493664','#374765','#56553b','#476478','#445063',
          '#8c393d','#3a5b45','#5b3752','#413e58','#9c7135','#27566a'][i]
    helmet=i in (0,1,5,6,9,11)
    back=view>=3
    turn=view%2
    x=25
    y=29+[0,1,0,1,1,3][frame]
    # Alternating feet, belt, vest and vambraces
    for s in (-1,1):
        lift=(frame==1 and s==1 or frame==3 and s==-1)
        foot=46-3*lift
        k=x+6*s+turn*(2 if lift else -2)
        line(ink,x+s*4,y+6,k,foot,w=9)
        line(coat,x+s*4,y+6,k,foot,w=6)
        plate(k-4,foot-5,9,6,metal)
        plate(k-5+turn,foot,11,5,black)
    plate(x-10,y-6,21,16,coat)
    plate(x-10,y+6,21,4,black)
    for s in (-1,1):
        plate(x+s*11-4,y-6,9,11,coat)
        box(x+s*11-2,y-4,5,2,glow)
        plate(x+s*11-3,y+2,7,5,metal)
    if back:
        plate(x-9-turn*2,y-7,19,16,black)
        plate(x-7-turn*2,y-4,15,11,coat)
        for k in (0,3):box(x-4-turn*2,y-2+k,9,2,glow if k==0 else ink)
        line(ink,x-8-turn*2,y-1,x-12,y-16,w=2)
    else:
        for k in (-7,-1,5):plate(x+k,y+2,5,6,metal)
        for s in (-1,1):
            line(ink,x+11*s,y+3,x+4*s+turn*3,y+2,w=8)
            line(metal,x+11*s,y+3,x+4*s+turn*3,y+2,w=5)
            plate(x+s*5-3+turn*3,y-1,7,6,black)
    # Head, headgear and directional eye line
    cx=x+turn
    helm=(hair if i in (1,6,11) else metal) if helmet else hair
    oval(cx-12,y-24,25,22,ink)
    oval(cx-11,y-23,23,20,tone(helm,.65))
    oval(cx-10,y-23,21,16,helm)
    line(tone(helm,1.4),cx-7,y-20,cx-2,y-22,cx+3,y-22,w=2)
    if back:
        if not helmet:
            for k in range(-9,8,5):line(helm,cx+k,y-12,cx+k+2,y-5,w=3)
        plate(cx-8-2*turn,y-11,17,5,black)
        box(cx-3-2*turn,y-10,7,2,glow)
        if turn:box(cx+10,y-14,2,5,glow if helmet else skin)
    elif helmet:
        plate(cx-10+4*turn,y-16,21-4*turn,10,black)
        box(cx-8+4*turn,y-14,17-4*turn,4,tone(glow,.72))
        box(cx-6+4*turn,y-14,9,1,light)
        plate(cx-6+4*turn,y-8,13,6,helm)
        for k in (-3,0,3):box(cx+k+4*turn,y-7,1,3,ink)
    else:
        plate(cx-9+4*turn,y-17,19-2*turn,15,skin)
        for k in (-5,4):
            eye=cx+k+4*turn
            box(eye-1,y-13,3,6,ink);box(eye,y-12,1,1,'white')
        poly(hair,cx-10,y-15,cx-7,y-19,cx+6,y-21,cx+11,y-16,cx+2,y-17,cx-1,y-14,cx-3,y-17,rim=None)
        box(cx-1+4*turn,y-5,3,1,ink)
    if i in (3,7):plate(cx-11,y-20,23,4,coat)
    for s in (-1,1):
        if turn and s==1:continue
        plate(cx+s*11-2+turn*2,y-15,5,10,black)
        box(cx+s*11-1+turn*2,y-12,3,4,glow)
    if helmet and i%2:line(ink,cx-10,y-12,cx-12,y-26,w=2)

facings=Image.new('RGBA',(52*6,52*12*5))
for i in range(12):
    for view in range(5):
        for frame in range(6):
            cell=Image.new('RGBA',(52,52))
            d=ImageDraw.Draw(cell)
            turn(i,frame,view)
            facings.paste(cell,(52*frame,52*(5*i+view)))
facings.save(out/'facings.png')

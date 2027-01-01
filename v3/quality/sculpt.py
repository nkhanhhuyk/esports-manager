"""Four original V3 costumes. Edit the named patterns or the exported Blender sources.
Dimensions in metres in viewer space, Y up, front +Z. Blender uses X,-Z,Y.
"""
import sys
from pathlib import Path
from math import sin,cos,pi
from mathutils import Vector,Quaternion
import bpy

out=Path(sys.argv[sys.argv.index('--')+1])
def xyz(p):return Vector((p[0],-p[2],p[1]))
def mix(b,a,t):return {b:1-t,a:t}
def loft(b,tex,rows,n=12):
    # Rows = height, width and depth radii, optional lateral & forward offsets, weights.
    first=len(coords)
    for j,row in enumerate(rows):
        h,w,d,x,z,skin=(list(row)+[0,0,b][len(row)-3:])
        for i in range(n):
            t=i*2*pi/n-pi
            coords.append(xyz((x+w*sin(t),h,z+d*cos(t))))
            weights.append(skin if isinstance(skin,dict) else {skin:1})
        start=first+j*n
        if j:
            for i in range(n):
                k=(i+1)%n
                face=[start-n+i,start-n+k,start+k,start+i]
                def uv(ix,iy):
                    return ix/n,(rows[iy][0]-rows[0][0])/(rows[-1][0]-rows[0][0])
                faces.append((face,tex,[uv(i,j-1),uv(i+1,j-1),uv(i+1,j),uv(i,j)]))
    for cap,s in [(first,-1),(start,1)]:
        ids=list(range(n))[::s]
        faces.append(([cap+i for i in ids],tex,[(.5+.12*sin(i),.18) for i in ids]))
def edging(b,tex,h,w,d,x=0,z=0,size=.032):
    loft(b,tex,[(h-size*.5,w*.94,d*.94,x,z),(h-size*.3,w,d,x,z),(h+size*.35,w,d,x,z),(h+size*.5,w*.96,d*.96,x,z)])
def jewel(b,tex,x,y,z,w,h,d,n=6):
    loft(b,tex,[(y-h,.003,.003,x,z),(y-h*.2,w,d,x,z),(y+h*.35,w*.9,d*.95,x,z),(y+h,.003,.003,x,z)],n)
def cord(b,tex,points,r,steps=7):
    # Tapered embroidered trim, locks, belts and guards.
    for a,c in zip(points,points[1:]):
        if a[1]>c[1]:a,c=c,a
        loft(b,tex,[(a[1]-.001,r,r,a[0],a[2]),(c[1]+.001,r,r,c[0],c[2])],steps)
def portrait():
    # Continuous cheeks, lips, eye sockets and bridge. The artist's eye line sits
    # above the atlas midline. Map each anatomical ring to its own painted row.
    rings=[ # height, half-width, back radius, front plane, nose offset, UV row
        (1.527,.026,.018,.100,0,.997),(1.542,.062,.076,.118,0,.975),
        (1.568,.089,.10,.121,.002,.885),(1.582,.097,.109,.123,.004,.817),
        (1.59,.102,.114,.122,.002,.785),(1.598,.106,.118,.126,.005,.749),
        (1.616,.112,.122,.121,.004,.679),(1.633,.116,.125,.12,.021,.623),
        (1.645,.118,.129,.124,.033,.556),(1.663,.121,.133,.122,.022,.456),
        (1.683,.122,.138,.119,.015,.366),(1.699,.124,.14,.119,.012,.288),
        (1.717,.124,.139,.122,.008,.206),(1.734,.123,.139,.128,.004,.149),
        (1.757,.12,.135,.128,0,.078),(1.793,.108,.122,.112,0,.008),
        (1.825,.079,.094,.086,0,.004),(1.841,.03,.069,.04,0,.002)]
    for j,(h,r,b,front,nose,row) in enumerate(rings):
        base=len(coords)
        for i in range(32):
            a=(i-16)*pi/16
            x=r*sin(a)
            x*=1.09 if belt else (.95 if willow else 1.)
            z=(front*max(0,cos(a))**.68 if abs(a)<pi*.5 else b*cos(a))
            if j==0:z=.065+.034*cos(a)
            z+=nose*max(0,1-abs(i-16)/1.66)**2
            if i in [14,18] and j in [10,11,12]: z-=.006
            if abs(i-16) in (2,3) and j==9:z+=.004
            coords.append(xyz((x,h,z)))
            weights.append({'Head':1})
        if j:
            for i in range(32):
                k=(i+1)%32
                ids=[base-32+i,base-32+k,base+k,base+i]
                def uv(ix,iy):
                    u=max(.003,min(.997,.5+(ix-16)/8.6))
                    return u,1-rings[iy][-1]+(.038 if belt and 7<=iy<=12 else .022 if tide and 7<=iy<=12 else 0)
                faces.append((ids,0,[uv(i,j-1),uv(i+1,j-1),uv(i+1,j),uv(i,j)]))
    faces.append((list(range(base,base+32)),1,[(.5,.5)]*32))

def panel(b,tex,rows):
    # Crease down a tailored panel. Rows describe the two outer seams and
    # a displacement at the centre. Asymmetry and overlap survive decimation.
    first=len(coords)
    for i,(y,l,r,z,fold,dy) in enumerate(rows):
        for j in range(5):
            t=j/4
            coords.append(xyz((l+(r-l)*t,y+t*dy,z+fold*(1-abs(2*t-1)))))
            weights.append({b:1})
            if i and j:
                a=first+5*i+j
                faces.append(([a-6,a-5,a,a-1],tex,[((j-1)/4,(i-1)/(len(rows)-1)),(j/4,(i-1)/(len(rows)-1)),
                    (j/4,i/(len(rows)-1)),((j-1)/4,i/(len(rows)-1))]))

def couture():
    for side,s in [('L',-1),('R',1)]:
        # Fitted shoulder harness, leg armour and cuff bindings.
        x=.245*w*s
        arm='Upper'+side
        if fantasy:
            cord('Spine',5,[(s*.021,1.134,.171),(s*.142,1.292,.14),(s*.174,1.409,.106),(s*.119,1.478,.099)],.011,6)
            for j in range(3):
                y=1.272+j*.046
                dx=x+s*(.027+.014*j)
                loft(arm,5 if j==0 else 4 if willow else 10,[(y,.024,.074,dx+.082*s),
                    (y+.047,.094,.134,dx),(y+.099,.072,.093,dx-.013*s)],8)
            cord('Shin'+side,5,[(s*.147,.149,.066),(s*.18,.292,.089),(s*.155,.4,.117)],.011,5)
            if willow:
                # Gold circlet, black-blue silk mantle, embroidered outer skirt.
                cord('Head',5,[(0,1.761,.145),(.096*s,1.792,.128),(.119*s,1.856,.062)],.009,6)
                for j in range(4):
                    loft('Head',1,[(1.26+.071*j,.002,.002,s*(.23+.028*j),-.23-.01*j),
                       (1.54,.035,.05,s*(.135+.009*j),-.083-.043*j),
                       (1.755,.042,.058,s*.103,-.011-.032*j)],8)
                if s>0:
                    for j in range(3):
                        loft('Spine',6 if j==0 else 4,[(1.008+j*.04,.126,.135),
                             (1.084+j*.04,.151,.148),(1.138+j*.04,.142,.143)],12)
                corner=sorted([.359*s,.085*s]);beltline=sorted([.184*s,.035*s])
                panel('Hem'+side,4,[(.205,*corner,.105,.075,.115*s),(.65,*corner,.096,.075,.01),(.97,*beltline,.131,.041,.02)])
                # Organic crescent tips above the caster's crystal.
                jewel('Grip',5,.245*w+s*.083,1.6,.042,.018,.077,.017)
                jewel('Grip',7,.245*w+s*.092,1.431,.049,.026,.078,.027)
            else:
                # Recurve limbs, a layered leather sash and hat feather.
                if s>0:
                    for j in range(2):
                        cord('Spine',9 if j==0 else 5,[(-.17,1.043,.079+j*.008),(-.05,1.17,.172+j*.005),
                             (.093,1.339,.165+j*.008),(.16,1.46,.074+j*.007)],.026 if not j else .009,6)
                loft('Grip',10,[(.775+s*.21,.019,.031,.245*w,.112),
                     (.775+s*.322,.022,.046,.245*w,.051),(.775+s*.469,.007,.011,.245*w,-.054)][::s],8)
                if s>0:
                    for n in range(3):
                        xp=-.124-.034*n
                        cord('Spine',9,[(.016,1.033,-.177),(xp,1.594+.041*n,-.274)],.011,6)
                        jewel('Spine',7,xp,1.55+.047*n,-.264,.018,.069,.021)
        else:
            # Wrapped duty vest with stitched front and rear straps, buckles,
            # lumbar pack and a low profile carrying handle.
            dx=s*.13
            cord('Spine',3,[(dx*.77,1.05,.182),(dx,1.266,.177),(dx,1.404,.099),
                 (dx,1.467,0),(dx,1.383,-.151),(dx*.77,1.157,-.206)],.037,6)
            for level in [1.276,1.323]:
                edging('Spine',5,level,.047,.036,dx,.189,.021)
            for j in range(3):
                xp=s*(.05+j*.061)
                loft('Hips',9,[(.813,.031,.035,xp,-.152),(.929,.032,.038,xp,-.152)],6)
                edging('Hips',5,.911,.036,.043,xp,-.154,.022)
            for j in range(3):
                edging('Thigh'+side,3 if j==1 else 4,.57+.036*j,.109,.103,.123*s,size=.031)
            for j in [0,1]:
                edging('Fore'+side,9,.901+.074*j,.088,.087,x,size=.047)
            if belt:
                for j in range(6):
                    xo=(.029+j*.018)*s
                    cord('Head',1,[(xo,1.818,.082-j*.017),(xo,1.899,-.033-j*.017),
                         (xo*.22,1.947,-.134),(xo*.91,1.848,-.186-j*.008)],.027,6)
                for j in range(3):
                    edging('Upper'+side,3 if j==0 else 7,1.257+j*.022,.108,.109,x,size=.015)
                # Stacked rear plate, relief straps and bronze lock.
                if s>0:
                    loft('Spine',11,[(.99,.167,.065,0,-.157),(1.049,.209,.082,0,-.174),
                         (1.354,.202,.077,0,-.17),(1.417,.164,.046,0,-.17)],10)
                    for j in range(4):
                        h=1.082+j*.069
                        cord('Spine',9,[(-.148,h,-.23),(0,h-.021,-.258),(.148,h,-.23)],.019,5)
                cord('Spine',7,[(dx,1.332,-.248),(0,1.241,-.275)],.021,6)
                jewel('Spine',5,dx,1.344,-.219,.045,.048,.033)
            else:
                # Cowl, tech jacket and diagonal hip zip.
                if s>0:
                    loft('Spine',4,[(1.228,.104,.061,0,-.213),(1.31,.183,.118,0,-.192),
                         (1.475,.203,.155,0,-.135),(1.561,.156,.115,0,-.094)],12)
                dx=.155*s
                cord('Spine',6,[(dx,1.023,.101),(dx*.53,1.246,.164),(0,1.371,.17),(dx*.74,1.536,.087)],.023,6)
                for n in range(3):
                    edging('Spine',8 if n==1 else 9,1.16+n*.034,.084,.082,s*.111,-.206,.033)
                for j in range(4):
                    loft('Head',1,[(1.552+j*.031,.003,.003,s*(.13+.008*j),-.101+.052*j),
                       (1.718,.037,.043,s*.117,-.111+.049*j),(1.821,.024,.048,s*.09,-.092+.047*j)],8)
    if willow:
        jewel('Head',8,0,1.77,.15,.022,.042,.012)
    if suri:
        for j in range(5):
            jewel('Head',7 if j%2 else 5,.11+.034*j,1.849+.032*j,-.015-j*.023,.033,.076,.02)

def finish():
    # The cape has two independently moving hems. A single hard panel
    # between them would stretch as the hip pivots.
    for side,s in [('L',-1),('R',1)]:
        x=.245*s*w
        arm='Upper'+side
        leg='Thigh'+side
        shin='Shin'+side
        dx=.139*s*w
        if fantasy:
            # Lacquered sabatons, fitted bodice and overlapping mantle scales.
            loft('Foot'+side,5,[(.045,.057,.043,dx,.154),
                 (.074,.067,.069,dx,.137),(.095,.042,.038,dx,.124)],8)
            for j in range(3):
                h=.31-.054*j
                cord(shin,5,[(dx-s*.057,h,.061),(dx,h-.036,.119),(dx+s*.057,h,.061)],.007,5)
            for j in range(3):
                xo=s*(.026+.038*j)
                cord('Spine',5,[(xo,1.034,.141),(xo*1.51,1.178,.151-.017*j),
                     (s*.183,1.317+.026*j,.09)],.006,5)
            if willow:
                # Trailing ivory silk split over the green mantle.
                corner=sorted([s*.39,s*.118])
                panel('Hem'+side,6,[(.286,*corner,-.435,-.068,s*.154),
                    (.684,*sorted([s*.291,s*.041]),-.278,-.064,s*.059),
                    (1.007,*sorted([.167*s,.002*s]),-.146,-.022,0)])
                cord('Spine',5,[(s*.029,1.022,-.149),(s*.139,1.24,-.124),(s*.156,1.441,-.076)],.014,5)
                jewel('Spine',8,.093*s,1.229,-.148,.026,.061,.026)
                for j in range(3):
                    a=x+s*(.056+j*.023)
                    loft(arm,5 if j==2 else 4,[(1.31,.034,.062,a),(1.405,.04,.086,a),
                       (1.502-.021*j,.006,.007,a+s*.059,-.098)],6)
            else:
                # Firebrand's cross-body travel case and swept hat plume.
                if s<0:
                    for j in range(5):
                        xx=-.104+.022*j
                        cord('Spine',5,[(.084,1.04,-.203),(xx,1.458,-.166),(xx-.061,1.584,-.158)],.009,5)
                        jewel('Spine',7,xx-.061,1.586,-.161,.018,.061,.026)
                    loft('Spine',9,[(.98,.041,.06,.09,-.197),(1.347,.083,.081,-.049,-.189)],10)
                    edging('Spine',5,1.343,.09,.091,-.049,-.19,.025)
                cord('Hips',5,[(0,.959,.158),(.144*s,.876,.135),(.196*s,.908,.019)],.012)
                jewel(leg,10,.173*s,.721,-.036,.065,.114,.093)
        else:
            # Fabric folds taper under articulated plates. Keep the ankle
            # opening separate from the raised wing on the boot.
            for j in range(3):
                h=.51+.049*j
                loft(leg,11 if belt else 4,[(h,.091,.104,dx),(h+.046,.118,.118,dx-.008*s),
                     (h+.068,.103,.106,dx-.013*s)],10)
            for h in (.147,.201):
                edging(shin,9,h,.083,.091,dx,size=.032)
            loft(shin,11 if belt else 3,[(.294,.082,.077,dx),(.382,.097,.089,dx),(.416,.079,.077,dx)],10)
            loft('Foot'+side,3,[(.032,.079,.112,dx,.082),(.079,.078,.126,dx,.078),
                 (.108,.065,.094,dx,.05)],10)
            # Alternating direction pleats at the inside elbow and ceramic shell.
            for j in range(3):
                h=1.094+.05*j
                loft(arm,11 if belt else 4,[(h,.079,.088,x),(h+.035,.097,.094,x,.006),
                  (h+.053,.088,.085,x-.011*s)],9)
            if belt:
                loft(arm,11,[(1.254,.077,.091,x+.056*s),
                    (1.301,.086,.134,x+.068*s),(1.4,.104,.14,x+.059*s),(1.461,.084,.081,x+.02*s)],9)
                for j in range(3):
                    h=1.257+.048*j
                    cord(arm,7 if j==2 else 5,[(x+.049*s,h,-.119),(x+.156*s,h+.041,-.016),
                         (x+.136*s,h+.026,.074)],.015,5)
                for j in range(2):
                    cord('Spine',9,[(.166*s,1.026+j*.11,-.211),(.212*s,1.287,-.216),
                        (.179*s,1.434,-.102),(.157*s,1.452,.072),(.132*s,1.196,.184)],.025,6)
                loft('Hips',11,[(.796,.054,.056,.184*s,-.079),(.954,.065,.071,.179*s,-.079)],8)
            else:
                for j in range(4):
                    h=1.126+.047*j
                    cord('Spine',7 if j==2 else 3,[(.171*s,h,-.229),(.052*s,h-.014,-.319),
                          (0,h+.016,-.313)],.011,5)
                for j in range(3):
                    loft('Head',1,[(1.494-.042*j,.002,.003,.059*s,-.126-.015*j),
                         (1.646,.079,.071,.052*s,-.133),
                         (1.776,.053,.076,.074*s,-.113)],8)
                cord('Hem'+side,7,[(s*.154,1.01,-.114),(s*.188,.704,-.197),(s*.233,.48,-.269)],.014,5)

def pattern():
    chest='Spine'
    # Pelvis and fitted undercoat with skin transitions along the ribcage.
    loft('Hips',3,[(.775,.16*w,.096),(.86,.19*w,.13),(.96,.166*w,.126,0,0,mix('Hips',chest,.24)),
         (1.06,.139*w,.101,0,0,mix('Hips',chest,.65)),(1.29,.184*w,.116,0,0,chest),
         (1.39,.212*w,.113,0,0,chest),(1.44,.148*w,.082,0,0,chest)],16)
    loft(chest,4,[(.988,.18*w,.14,0,0,mix('Hips',chest,.4)),(1.09,.156*w,.112),
         (1.22,.202*w,.133,0,.006),(1.3,.211*w,.145,0,.014),(1.345,.212*w,.137,0,.008),
         (1.408,.238*w,.108),(1.46,.15*w,.087),(1.485,.086,.08)],16)
    loft(chest,2,[(1.416,.084,.092),(1.54,.073,.075),(1.626,.081,.084)],14)
    edging('Hips',9,.976,.194*w,.15,size=.093)
    edging('Hips',5,.949,.198*w,.154,size=.017)
    jewel('Hips',5,0,.978,.155,.067,.065,.024)
    jewel('Hips',8,0,.983,.178,.036,.048,.014)
    portrait()
    loft('Head',1,[(1.688,.128,.116,0,-.024),(1.751,.143,.138,0,-.024),
                  (1.815,.13,.129,0,-.023),(1.86,.083,.094,0,-.043),(1.872,.032,.052,0,-.056)],18)
    for s in (-1,1):
        jewel('Head',2,.121*s,1.641,-.005,.024,.055,.031)
        jewel('Head',8,.133*s,1.596,-.001,.013,.048 if willow else .018,.015)
        for j in range(4):
            x=s*(.028+j*.029)
            loft('Head',1,[(1.805-j*.024,.002,.004,x+s*.054,.138-j*.017),
                (1.825,.037,.039,x,.125-j*.021),(1.843,.041,.069,x*.76-.027,.058-j*.012),
                (1.902-j*.014,.003,.005,x*.45-.084,-.058-j*.016)],7)
        side='L' if s<0 else 'R'
        shin,thigh,foot,arm,sleeve,hand=[k+side for k in ['Shin','Thigh','Foot','Upper','Fore','Hand']]
        x=.111*s*w
        leg=.139*s*w
        # Boots, ankle plates, fitted leggings or tactical tapered cargo pants.
        loft(foot,9,[(.013,.073,.146,leg,.048),(.047,.073,.145,leg,.047),
                     (.087,.073,.136,leg,.045),(.114,.073,.089,leg),(.173,.067,.073,leg)])
        edging(foot,5,.044,.077,.148,leg,.048,.015)
        loft(shin,9,[(.094,.068,.071,leg,0,mix(foot,shin,.3)),(.183,.062,.063,leg,-.009),
            (.312,.084,.09,leg,-.018),(.399,.086,.078,leg),(.461,.068,.079,leg,0,mix(thigh,shin,.5))])
        edging(shin,5,.374,.095,.1,leg,size=.044)
        jewel(shin,4 if fantasy else 11,leg,.282,.073,.074,.14,.038,8)
        jewel(shin,7,leg,.337,.112,.014,.055,.006)
        loft(thigh,3,[(.407,.066,.075,leg,0,mix(thigh,shin,.44)),(.486,.082,.087,leg),(.55,.102,.093,leg),
            (.666,.099 if fantasy else .113,.107,x),(.792,.105*w,.116,x),(.878,.091*w,.103,x,0,mix(thigh,'Hips',.42))])
        jewel(thigh,5 if fantasy else 4,leg,.466,.069,.084,.093,.041)
        edging(thigh,9,.664,.115*w,.119,x,size=.053)
        if not fantasy:
            loft(thigh,11,[(.596,.049,.068,leg*1.56),(.64,.057,.079,leg*1.56),(.735,.054,.078,leg*1.56)])
            edging(thigh,7,.716,.058,.082,leg*1.56,size=.017)
        x=.245*w*s
        loft(arm,4,[(1.087,.056,.055,x,0,mix(arm,sleeve,.43)),(1.147,.071,.07,x),
            (1.258,.091*w,.089*w,x),(1.371,.097*w,.096*w,x),(1.42,.067,.062,x)])
        edging(arm,5,1.184,.083*w,.085*w,x,size=.043)
        loft(sleeve,2 if suri else 3,[(.839,.052,.05,x),(.97,.068,.068,x),
            (1.038,.074,.077,x),(1.109,.059,.058,x,0,mix(arm,sleeve,.38))])
        loft(sleeve,5 if fantasy else 11,[(.855,.061,.062,x),(.98,.081,.082,x),(1.02,.078,.08,x)],8)
        edging(sleeve,7,.901,.076,.077,x,size=.023)
        loft(hand,9,[(.707,.027,.04,x),(.75,.046,.06,x),(.82,.048,.057,x),(.868,.042,.047,x)])
        jewel(hand,3,x-.037*s,.794,.033,.029,.051,.028)
        for finger in range(4):
            jewel(hand,9,x-.013*s,.741,(finger-1.5)*.025,.036,.038,.016)
        # Rolled structured collars, gold points, asymmetrical shoulders.
        cord(chest,5 if fantasy else 7,[(0,1.175,.15),(s*.155*w,1.36,.108),(s*.104,1.456,.08)],.016)
        pad=1.14 if belt or (suri and s<0) else .94 if not willow else .79
        loft(arm,6 if willow or belt else 11,[(1.28,.091*w,.1,x),(1.34,.109*pad,.124*pad,x),
               (1.415,.117*pad,.116*pad,x),(1.47,.055*pad,.072*pad,x-.025*s)],10)
        edging(arm,5,1.349,.115*pad,.129*pad,x,size=.036)
        jewel(arm,8,x,1.39,.12*pad,.023,.041,.014)
    if fantasy:
        # Two separate sides of a travelling mantle, each with its own tail rig.
        for s in [-1,1]:
            flap='Hem'+('L' if s<0 else 'R')
            x=.14*s
            base=.182 if willow else .51+(s+1)*.174
            loft(flap,4 if willow else 10,[(base,.037,.022,s*.36,-.345),
                 (base+.146,.149,.051,s*.317,-.285),(.884,.129,.12,s*.181,-.09),
                 (1.023,.073,.105,s*.139,-.033)],14)
            cord(flap,5,[(s*.36,base,-.321),(s*.222,base+.177,-.24),(s*.201,.95,.018)],.012)
        edging(chest,6,1.462,.162,.132,size=.071)
        jewel(chest,5,0,1.35,.168,.07,.103,.024)
        jewel(chest,8,0,1.356,.19,.048,.071,.018)
    couture()
    finish()
    if willow:
        # High twisted knot, long black side locks, head fan, split ivory tabard.
        jewel('Head',1,-.049,1.891,-.112,.117,.114,.097,14)
        edging('Head',5,1.865,.113,.104,-.048,-.109)
        for s in (-1,1):
            loft('Head',1,[(1.24,.004,.004,s*.258,-.17),(1.444,.058,.042,s*.171,-.139),
                           (1.678,.056,.084,s*.115,-.048),(1.813,.045,.083,s*.102,-.024)])
            jewel('Head',5,s*.138,1.799,-.079,.048,.139,.024)
            jewel('Head',8,s*.136,1.818,-.056,.022,.079,.02)
            # Front panel follows the leading thigh while its belt stays pinned.
            lead='Thigh'+('R' if s>0 else 'L')
            loft(lead,6,[(.354,.006,.006,.207*s,.246),(.502,.07,.016,.173*s,.236),
                (.776,.069,.021,.115*s,.194,mix(lead,'Hips',.47)),
                (.95,.083,.023,.084*s,.148,'Hips')],8)
        # Orbit staff with an open crescent head.
        loft('Grip',5,[(.057,.015,.016,.245*w,.04),(.798,.019,.019,.245*w,.04),(1.326,.024,.026,.245*w,.04)])
        for s in [-1,1]:
            cord('Grip',5,[(.245*w,1.315,.04),(.245*w+.142*s,1.472,.04),(.245*w+.087*s,1.592,.04)],.018)
        jewel('Grip',8,.245*w,1.49,.04,.072,.121,.069)
    if suri:
        # Firebrand swept braid and recurve.
        for j in range(8):
            jewel('Head',1,-.05-.13*sin(j*.49),1.819-j*.065,-.116-.053*j,.083-j*.006,.089,.078)
        edging(chest,10,1.461,.18,.148,size=.113)
        for s in (-1,1):
            cord('Grip',5,[(.245*w,.776,.04),(.245*w,.776+s*.194,.112),(.245*w,.776+s*.464,-.051),(.245*w,.776+s*.551,.002)],.024)
            jewel('Grip',8,.245*w,.776+s*.221,.119,.037,.079,.047)
        cord('Grip',6,[(.245*w,.305,-.052),(.245*w,1.248,-.052)],.004)
    if belt:
        # High collar and armoured collarbone.
        edging('Spine',10,1.458,.171,.163,size=.111)
        # Reinforced vest with two staggered shell pockets and radio headset.
        loft(chest,11,[(1.061,.185,.124),(1.19,.238,.176),(1.327,.228,.189),(1.399,.151,.147)],8)
        for s in [-1,1]:
            cord(chest,7,[(.134*s,1.29,.16),(0,1.229,.185)],.016)
            for j in range(2):
                x=s*(.047+.093*j)
                loft(chest,3,[(1.058,.041,.037,x,.154),(1.093,.046,.054,x,.158),(1.19,.048,.047,x,.161)],8)
                edging(chest,5,1.165,.047,.056,x,.161,.023)
            jewel('Head',3,.141*s,1.649,0,.042,.084,.067,10)
            jewel('Head',7,.168*s,1.65,0,.021,.051,.042)
            for j in range(4):jewel('Head',1,.036*s*j,1.831,-.132+.06*j,.062,.072,.059,7)

    if suri:
        edging('Head',10,1.79,.242,.212,0,-.015,.038)
        loft('Head',11,[(1.794,.157,.153),(1.867,.139,.12),(1.916,.107,.088)])
        edging('Head',5,1.822,.164,.153,size=.027)
        jewel('Head',7,.136,1.902,.008,.046,.111,.022)
        for s in (-1,1):
            loft('Spine',10,[(.824,.018,.013,.388*s,-.331),(1.018,.097,.045,.329*s,-.215),
                              (1.408,.11,.072,.141*s,-.103)])
    if tide:
        # High collar, tactical band and temple guard.
        edging('Head',3,1.786,.142,.15,size=.043)
        jewel('Head',8,0,1.787,.151,.029,.015,.009)
        # Split wind jacket, hood, side sweep and relay cylinders.
        for s in (-1,1):
            flap='Hem'+('L' if s<0 else 'R')
            loft(flap,6,[(.427,.059,.038,.226*s,-.231),(.546,.126,.081,.189*s,-.192),
                         (.85,.127,.119,.143*s,-.052),(1.009,.115,.092,.094*s,-.045)])
            loft(chest,3,[(1.082,.059,.057,s*.111,-.201),(1.24,.077,.075,s*.111,-.208),(1.463,.061,.067,s*.111,-.201)])
            edging(chest,8,1.365,.081,.081,s*.111,-.205,.051)
        loft(chest,4,[(1.362,.189,.119,0,-.124),(1.49,.176,.169,0,-.073),(1.565,.148,.142,0,-.027)])
        for j in range(5):
            loft('Head',1,[(1.725+.024*j,.004,.005,.172-.044*j,.086),
                           (1.831,.054,.042,.096-.029*j,.123),(1.92-.011*j,.009,.008,-.176,-.032)],7)

def make_armature():
    bpy.ops.object.armature_add(enter_editmode=True)
    rig=bpy.context.object
    rig.name='Player'
    bones=rig.data.edit_bones
    bones.remove(bones[0])
    def joint(key,parent,x,h,z):
        bone=bones.new(key)
        bone.head=xyz((x,h,z))
        bone.tail=bone.head+Vector((0,.075,0))
        if parent:bone.parent=bones[parent]
    joint('Hips',None,0,.885,0)
    joint('Spine','Hips',0,1.021,0)
    joint('Head','Spine',0,1.506,0)
    for side,s in [('L',-1),('R',1)]:
        for key,parent,height,x in [('Upper','Spine',1.371,.245),('Fore','Upper',1.094,.245),
            ('Hand','Fore',.851,.245),('Thigh','Hips',.848,.111),('Shin','Thigh',.459,.139),
            ('Foot','Shin',.103,.139),('Hem','Hips',.992,.139)]:
            joint(key+side,parent if parent in ['Spine','Hips'] else parent+side,x*s*w,height,0)
    joint('Grip','HandR',.245*w,.778,.037)
    joint('Support','HandL',-.245*w,.778,.04)
    joint('Back','Spine',0,1.27,-.164)
    bpy.ops.object.mode_set(mode='OBJECT')
    return rig

def dress(rig):
    mesh=bpy.data.meshes.new(name)
    mesh.from_pydata(coords,[],[f for f,i,uv in faces])
    uv=mesh.uv_layers.new()
    for poly,(face,index,points) in zip(mesh.polygons,faces):
        poly.use_smooth=len(face)==4
        x,y=(0,0) if index==0 else ((index-1)%4,2+(index-1)//4) if index<=8 else (2+(index-9)%2,(index-9)//2)
        size=2 if index==0 else 1
        for i,(u,v) in zip(poly.loop_indices,points):
            uv.data[i].uv=((x+.025+(size-.05)*u)/4,1-(y+.025+(size-.05)*(1-v))/4)
    mesh.validate();mesh.update()
    mat=bpy.data.materials.new('Weave')
    mat.use_nodes=True
    nodes,link=mat.node_tree.nodes,mat.node_tree.links.new
    shader=nodes.get('Principled BSDF')
    for i,png in enumerate([name,'metal']):
        img=nodes.new('ShaderNodeTexImage')
        img.image=bpy.data.images.load(str(out/(png+'.png')))
        img.image.pack()
        img.location=(-660,360-i*400)
        if not i:link(img.outputs[0],shader.inputs['Base Color'])
        else:
            img.image.colorspace_settings.name='Non-Color'
            mask=nodes.new('ShaderNodeSeparateColor')
            mask.location=(-330,-90)
            link(img.outputs[0],mask.inputs[0])
            link(mask.outputs[1],shader.inputs['Roughness'])
            link(mask.outputs[2],shader.inputs['Metallic'])
    mesh.materials.append(mat)
    for lod,ratio in [('Near',1),('Mid',.53),('Far',.205)]:
        body=bpy.data.objects.new(lod,mesh if ratio==1 else mesh.copy())
        bpy.context.collection.objects.link(body)
        bpy.context.view_layer.objects.active=body
        for bone in rig.data.bones:
            group=body.vertex_groups.new(name=bone.name)
            for i,skin in enumerate(weights):
                if bone.name in skin:group.add([i],skin[bone.name],'REPLACE')
        if ratio<1:
            dec=body.modifiers.new('Simplify','DECIMATE')
            dec.ratio=ratio
            bpy.ops.object.modifier_apply(modifier=dec.name)
            body.data.validate();body.data.update()
            body.hide_set(True)
        body.parent=rig
        body.modifiers.new('Skin','ARMATURE').object=rig
    bpy.context.view_layer.objects.active=rig

def animate(rig):
    data=rig.animation_data_create()
    bones=rig.pose.bones
    # All clips stay in place. Locomotion phase comes from distance in the replay.
    for clip in ['idle','walk','strafe','run','attack','cast','reload','objective','hit','death']:
        act=bpy.data.actions.new(clip)
        data.action=act
        for k in range(9):
            t=k/8
            stride=sin(t*pi*2)
            wave=sin(t*pi)
            walking=clip=='walk'
            crossing=clip=='strafe'
            moving=walking or crossing or clip=='run'
            step=stride*(.61 if walking else .21 if crossing else 1.) if moving else 0
            # Anticipation, foot contact and recovery are distinct phases.
            side_step=.385*stride if crossing else 0
            lean=.08 if belt else -.036 if willow else .049 if tide else -.06
            cast=wave if clip=='cast' else 0
            hit=wave if clip=='hit' else 0
            attack=wave if clip=='attack' else 0
            reload=wave if clip=='reload' else 0
            crouch=wave if clip=='objective' else 0
            death=t if clip=='death' else 0
            def rotate(b,x=0,y=0,z=0):
                bone=bones[b]
                bone.rotation_quaternion=Quaternion((0,0,1),-y) @ Quaternion((0,1,0),-z) @ Quaternion((1,0,0),-x)
                bone.keyframe_insert(data_path='rotation_quaternion',frame=k*3+1)
            rotate('Hips',-1.46*death,.15*step+.113,lean-.046*step+.05*side_step)
            bones['Hips'].location=(.021*step+.046*side_step,0,-.032-.74*death-.238*crouch-.029*step**2+.013*stride)
            bones['Hips'].keyframe_insert(data_path='location',frame=k*3+1)
            rotate('Spine',-.063-.125*abs(step)+.19*hit-.44*crouch-.06*cast,
                   -.26*step-.45*cast+.11*reload-.47*attack if fantasy else -.16*step-.19*reload,.026*stride-.17*hit-lean*1.62-.17*side_step)
            rotate('Head',.084+.057*abs(step)+.26*crouch-.29*reload+.1*cast,-.108+.09*step+(.28 if fantasy else 0)*attack+.16*cast,.04*stride+.52*lean)
            for side,s in [('L',-1),('R',1)]:
                rear=max(0,-step*s)
                lift=max(0,-cos(t*2*pi)*s) if moving else 0
                bend=lift*(.24 if walking else .31 if crossing else .54)
                spread=.094 if willow else .186 if belt else .136
                rotate('Thigh'+side,.16+(.17 if belt else .11)*s+.635*step*s+.35*rear+.847*crouch+.55*bend,
                       -.147*s,spread*s-lean+side_step)
                rotate('Shin'+side,-.272-.856*rear-1.41*crouch-bend)
                rotate('Foot'+side,.112+.37*rear+.5*crouch+.29*bend,0,-spread*s-side_step)
                rotate('Hem'+side,.03-.26*abs(step)-.12*s*stride-.38*cast,0,.075*s)
                if fantasy:
                    swing=((.44 if willow else .13) if s>0 else -.32)+(.092 if s>0 else .14)*stride
                    reach=.88*attack+1.04*cast
                    rotate('Upper'+side,swing-.49*s*step+reach,0,s*(.249+.46*cast+.072*stride))
                    rotate('Fore'+side,(.71 if s<0 else .265)+.47*rear+.28*attack+.17*cast)
                    rotate('Hand'+side,-.194+attack*.16)
                    if s>0:
                        if willow:
                            # Aim the crystal outboard as the shoulder rolls in. All rest
                            # bone axes coincide, so solve the wrist relative to the hand.
                            parent=Quaternion()
                            for link in ['Hips','Spine','UpperR','ForeR','HandR']:
                                parent=parent @ bones[link].rotation_quaternion
                            aim=Quaternion((0,1,0),.18+.4*cast+.11*step) @ Quaternion((1,0,0),.19+.53*cast+.24*attack)
                            bones['Grip'].rotation_quaternion=parent.inverted() @ aim
                            bones['Grip'].keyframe_insert(data_path='rotation_quaternion',frame=k*3+1)
                        else:
                            rotate('Grip',-.259-swing+.49*step-.47*rear-.62*reach,0,-.16)
                else:
                    # Shoulder stock and support wrist sit on opposite sides of the receiver.
                    rotate('Upper'+side,(.5 if s==1 else .99)-.31*reload+.16*cast+.26*crouch+.043*step,
                           s*(.49 if s==1 else .63),-.034*s)
                    rotate('Fore'+side,(1.8 if s==1 else .9)+attack*.17+reload*.81+cast*.35)
                    rotate('Hand'+side,-.32+.19*cast)
            if not fantasy:rotate('Grip',-1.75+.58*reload-.3*cast,-.36,0)
        data.action=None
        track=data.nla_tracks.new()
        track.name=clip
        track.strips.new(clip,1,act)
        track.mute=True

for name in (sys.argv[sys.argv.index('--')+2:] or ['Willow','Suri','Belt','Tide']):
    willow,suri,belt,tide=[name==i for i in ['Willow','Suri','Belt','Tide']]
    fantasy=willow or suri
    w=1.10 if belt else .86 if willow else .90 if tide else .91
    bpy.ops.wm.read_factory_settings(use_empty=True)
    coords,weights,faces=[],[],[]
    pattern()
    # Increase face detail while retaining a common neck pivot.
    for v,binding in zip(coords,weights):
        if 'Head' in binding:
            v.x*=1.015 if belt else .975
            v.y*=1.005
            v.z=1.512+(v.z-1.512)*.985
    rig=make_armature()
    dress(rig)
    animate(rig)
    bpy.context.scene.frame_end=25
    bpy.context.scene.frame_set(1)
    bpy.ops.wm.save_as_mainfile(filepath=str(out/(name+'.blend')),compress=True)
    bpy.ops.export_scene.gltf(filepath=str(out/(name+'.glb')),export_format='GLB',export_yup=True,
        export_animations=True,export_animation_mode='NLA_TRACKS',export_image_format='AUTO',
        export_force_sampling=True,export_frame_step=3,export_extras=False)

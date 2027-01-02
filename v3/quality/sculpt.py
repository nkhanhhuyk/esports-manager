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
# Anatomy is drafted against the two elevations in the source sheet. Rows contain
# front Y, front L/R, rear L/R, sagittal radius and forward displacement in px.
# Optional rear Y, horizontal centre and width override are used by drapery.
# Both hemispheres share the same seam vertices and skin weights, with separate UVs.
def shell(binding, rows, n=16, shape='', squareness=1):
    assert n%4==0
    first=len(coords)
    maps=[]
    for j,row in enumerate(rows):
        y,l,r,bl,br,depth,z,*custom=row
        rear,centre,width=(custom+[y,(l+r)*.5-origin,(r-l)*.5][len(custom):])
        skin=binding(y) if callable(binding) else binding
        height=alt(y)
        maps.append([])
        for i in range(n):
            angle=2*pi*i/n
            a,b=sin(angle),cos(angle)
            def plane(t):return (1 if t>=0 else -1)*abs(t)**squareness
            u=plane(a)
            zz=z+depth*plane(b)
            if shape=='face' and b>0:
                # Bridge and tip, recessed eye sockets, cheekbones and lower lip.
                nose=landmarks[0]-22
                zz+=max(0,1-abs(u)*3.7)*max(0,1-abs(y-nose)/27)*10
                zz-=max(0,1-abs(abs(u)-.46)*4)*max(0,1-abs(y-nose+20)/12)*4
            if shape=='pleat':
                zz+=cos(angle*10)*min(9,depth*.12)*b
            if shape=='bust' and b>0:
                zz+=max(0,1-abs(y-255)/58)*(6-10*max(0,1-abs(u)*3))*b
            if shape=='face':
                # Preserve horizontal facial landmarks while carving the
                # profile. The rear plate tucks under the occipital bone.
                zz*=.77 if not fantasy else .86
                zz+=2*max(0,1-abs(y-landmarks[0]+9)/10)*max(0,b)
            coords.append(xyz(((centre+u*width)*scale,height,zz*scale)))
            weights.append(skin if isinstance(skin,dict) else {skin:1})
            def across(start,end,t):
                return ((start+end)*.5+t*.464*(end-start)-page)/1024
            maps[-1].append([(across(l,r,u),y/1024),(across(bl,br,-u),rear/1024)])
        if j:
            for i in range(n):
                k=(i+1)%n
                face=[(j-1,i),(j,i),(j,k),(j-1,k)]
                view=int(cos((i+.5)*2*pi/n)<0)
                faces.append(([first+jj*n+ii for jj,ii in face],-1,
                              [maps[jj][ii][view] for jj,ii in face]))
    for j,sign in [(0,1),(len(rows)-1,-1)]:
        ids=list(range(n))[::sign]
        faces.append(([first+j*n+i for i in ids],-1,[maps[j][i][0] for i in ids]))

def alt(y):
    chin,shoulder,elbow,cuff,knuckle,knee,heel,sole=landmarks
    points=[(chin-170,1.85),(chin,1.536),(shoulder,1.371),(elbow,1.094),
            (cuff,.851),(knuckle,.747),(knee,.459),(heel,.103),(sole,.008)]
    for (a,h),(b,g) in zip(points,points[1:]):
        if y<=b:return h+(g-h)*(y-a)/(b-a)
    return .008

def transfer(y,start,end,left,right):
    if y<=start:return left
    if y>=end:return right
    return mix(left,right,(y-start)/(end-start))

def waist(y):
    return transfer(y,landmarks[2]-25,landmarks[3]-50,'Spine','Hips')

def head():
    if willow:
        profile=[(51,186,207,564,591,17,-6),(57,171,220,547,608,42,-5),
          (68,160,230,540,615,54,-4),(83,154,238,536,619,62,-3),
          (98,152,240,534,620,65,-2),(112,155,237,536,619,65,-1),
          (122,158,233,539,616,62,0),(132,164,227,543,611,57,3),
          (140,170,222,549,606,50,5),(151,176,215,555,599,42,9),
          (157,184,207,560,595,28,21),(160,190,201,569,585,13,34)]
    elif suri:
        profile=[(67,933,975,1330,1376,29,0),(82,917,990,1303,1401,56,-4),
          (96,910,997,1297,1409,65,-2),(111,904,1000,1296,1411,66,0),
          (120,906,999,1298,1409,64,0),(129,912,994,1299,1407,62,2),
          (136,915,990,1302,1403,57,4),(145,921,984,1308,1399,49,9),
          (153,928,977,1316,1391,42,14),(159,941,965,1322,1384,24,27),
          (161,947,958,1330,1375,9,39)]
    elif belt:
        profile=[(39,202,217,561,596,22,-2),(45,191,229,553,608,40,-2),
          (54,184,237,548,611,48,0),(65,180,241,547,612,53,0),
          (74,179,241,545,613,55,0),(83,178,242,546,612,55,1),
          (92,178,242,548,611,54,2),(100,178,242,547,610,50,5),
          (111,179,241,549,609,46,8),(125,182,238,552,605,40,13),
          (135,192,228,557,602,30,23),(140,200,220,561,595,17,31)]
    else:
        profile=[(46,952,979,1318,1357,28,-5),(55,934,991,1302,1371,46,-4),
          (65,926,997,1299,1376,54,-4),(78,924,998,1296,1376,57,-1),
          (97,926,997,1299,1371,59,-1),(105,929,995,1302,1368,56,1),
          (112,933,991,1305,1364,51,4),(121,937,987,1310,1361,46,7),
          (131,944,981,1316,1355,36,14),(138,952,972,1322,1349,21,25)]
    shell('Head',profile,32,'face',.93)
    # Continuous throat between the jaw and collar, independently of the face.
    chin=landmarks[0]
    shell(lambda y:transfer(y,chin-14,chin+22,'Head','Spine'),
          [(chin+d,origin-r,origin+r,rear-r,rear+r,r+3,-2)
           for d,r in [(-27,19),(-4,19),(13,20),(28,23),(53,35)]])
    if not fantasy:
        # The head turns independently of the high collar and radio strap.
        # A sculpted temple, earpiece and hairline break the UV split.
        for sign in [-1,1]:
            temple=.063*sign
            ear=alt(106)
            jewel('Head',2,temple,ear,.003,.012,.029,.021,10)
            if tide:
                jewel('Head',3,sign*.075,ear,.002,.014,.033,.023,12)
                jewel('Head',8,sign*.085,ear,.002,.006,.015,.012)
                for i in range(5):
                    z=-.034+.016*i
                    loft('Head',1,[(alt(y+i*3),r,r*1.48,sign*xx,z+shift) for y,r,xx,shift in [
                        (91,.002,.061,-.019),(75,.018,.063,0),(58,.017,.045,.016),
                        (42,.002,.017,.027)]],8)
            else:
                loft('Head',1,[(alt(y),r,d,sign*xx,z) for y,r,d,xx,z in [
                    (98,.006,.007,.065,.001),(77,.009,.021,.063,-.004),
                    (56,.014,.056,.053,-.006),(44,.011,.046,.025,-.002)]],10)
        loft('Spine',3 if tide else 11,[(1.434,.105,.099,0,-.011),
            (1.505,.09,.083,0,-.014),(1.531,.071,.069,0,-.013)],16)
        edging('Spine',4 if tide else 9,1.513,.086,.078,0,-.014,.012)
    if willow:
        shell('Head',[(5,188,205,569,586,12,-31),(13,176,216,556,598,31,-29),
           (28,167,225,550,603,39,-24),(40,158,234,540,614,46,-20),
           (56,157,235,538,617,46,-19),(71,173,219,549,604,31,-16)],24)
        jewel('Head',5,0,alt(42),.103,.044,.057,.014)
        jewel('Head',8,0,alt(42),.115,.018,.027,.008,12)
        for s in (-1,1):
            cord('Head',5,[(0,alt(38),.092),(s*.071,alt(63),.077),(s*.102,alt(46),.014)],.006)
            jewel('Head',4,s*.097,alt(102),.002,.009,.046,.012,8)
            # Tapered side curls.
            loft('Head',1,[(alt(y),r,r,s*x,z) for y,x,z,r in
              [(188,.071,.083,.002),(159,.088,.077,.009),(141,.078,.063,.012),
               (123,.09,.047,.014),(97,.078,.052,.021),(78,.06,.052,.021),(62,.021,.073,.011)]])
    elif suri:
        # Bent felt brim, asymmetric crown and plume.
        start=len(coords)
        edging('Head',10,alt(88),.191,.163,0,0,.019)
        edging('Head',5,alt(89),.193,.165,0,0,.006)
        for v in coords[start:]:
            v.z+=v.x*.14+v.x*v.x*.85-v.y*.055
        shell('Head',[(41,940,961,1331,1378,39,-7),(48,928,975,1323,1384,62,-6),
            (64,918,989,1316,1391,72,-5),(73,906,992,1311,1394,74,-6),
            (85,924,978,1308,1397,72,-5)],20)
        for i in range(3):
            loft('Head',11 if i!=1 else 10,[(alt(y+i*6),r,r*.36,x,-.012-i*.021)
                for y,r,x in [(94,.002,.214),(56,.021,.191),(33,.038,.154),
                               (21,.05,.111),(10,.012,.122)]],10)
        for j in range(11):
            jewel('Head',1,.074+.044*sin(.48*j),1.58-.028*j,-.034+.017*j,.026-.001*j,.039,.026,9)
        jewel('Head',5,.036,1.295,.136,.019,.026,.022)
    elif belt:
        # Bundled, tapering dreadlocks with cropped sides and headset.
        for j in range(13):
            a=j*2*pi/13
            loft('Head',1,[(alt(y),r,r,x*cos(a)-.021,z*sin(a)-.045) for y,r,x,z in
                [(73+11*cos(a),.005,.083,.081),(44,.012,.071,.063),
                 (21+6*sin(3*a),.013,.053,.048),(14+4*cos(a),.009,.019,.021)]],8)
        for s in (-1,1):
            jewel('Head',3,s*.068,alt(103),.005,.014,.031,.026,10)
            jewel('Head',5,s*.077,alt(104),.003,.012,.022,.021)
            jewel('Head',7,s*.085,alt(103),.005,.006,.009,.01)
    else:
        # Side-swept, layered angular forelock, undercut visible at the rear.
        for j in range(8):
            root=.037-.007*j
            z=.069-.019*j
            loft('Head',1 if j%3 else 6,[(alt(y+j%3*4),r,r*.68,x,z+b)
               for y,r,x,b in [(105-j*4,.001,-.093-.022*sin(j*2),-.01),
               (76-j*3,.022,-.067,.011),(57-j*2,.035,-.032,.004),
               (44-j,.03,root*.36,0),(33-j*.9,.003,root,-.022)]],8)

def body():
    if willow:
        rows=[(166,179,213,562,594,24,0),(184,168,224,547,609,36,0),
          (198,142,250,524,632,47,-1),(218,135,257,517,639,56,3),
          (244,133,259,515,641,65,6),(266,136,256,518,638,64,5),
          (292,145,247,527,629,48,1),(319,153,239,536,620,42,0),
          (331,152,240,534,622,47,0),(344,144,248,526,630,56,0),
          (360,139,253,521,635,54,1),(402,124,268,506,650,66,2),
          (445,115,277,497,659,76,0),(477,121,271,503,653,69,0)]
        jewel('Hips',8,0,alt(344),.103,.021,.023,.011,12)
        jewel('Spine',8,0,alt(202),.094,.012,.017,.009,10)
    elif suri:
        rows=[(175,933,970,1327,1375,28,0),(186,909,993,1307,1395,56,-1),
          (201,891,1011,1291,1411,60,0),(214,889,1013,1289,1413,53,0),
          (230,895,1007,1295,1407,53,6),(256,889,1013,1289,1413,64,8),
          (276,892,1010,1292,1410,58,5),(300,901,1001,1301,1401,46,2),
          (328,908,994,1308,1394,43,-1),(346,903,999,1303,1399,48,-1),
          (363,893,1009,1293,1409,56,0),(380,886,1016,1286,1416,59,0),
          (399,877,1025,1277,1425,67,0),(441,869,1033,1269,1433,73,0),
          (473,873,1029,1273,1429,68,0),(507,908,994,1308,1394,54,0)]
        # Raised leather satchel, quiver and golden fletching.
        for s in (-1,1):
            x=s*.15
            loft('Hips',9,[(.742,.041,.045,x,.018),(.851,.04,.047,x,.013),(.95,.036,.033,x,.01)],8)
            edging('Hips',5,.901,.043,.045,x,.012,.009)
        for j in range(4):jewel('Hips',5,.126+j*.014,.965+j*.006,0,.006,.034,.016)
    elif belt:
        rows=[(139,185,235,552,604,31,-2),(154,168,252,536,620,53,-2),
          (174,141,279,509,647,69,-3),(195,121,299,489,667,78,0),
          (218,126,294,494,662,85,5),(249,127,293,495,661,89,6),
          (270,130,290,498,658,85,4),(298,127,293,495,661,76,0),
          (307,132,288,500,656,79,6),(323,133,287,501,655,77,9),
          (353,139,281,507,649,71,7),(365,144,276,512,644,56,-1),
          (379,128,292,496,660,68,0),(402,122,298,490,666,69,0),
          (417,127,293,495,661,62,0),(451,122,298,490,666,67,-1),
          (477,118,302,486,670,68,-3),(501,152,268,520,636,49,0)]
        shell('Back',[(197,161,259,550,650,15,-75,197,6,46),
          (222,163,257,547,657,36,-88,222,7,54),
          (296,154,266,545,656,35,-83,296,7,55),
          (319,162,258,550,651,26,-71,319,5,49)],12,'',.38)
        cord('Back',3,[(-.077,1.333,-.175),(-.102,1.571,-.175)],.006)
        for i in [-1,0,1]:
            x=i*.085
            loft('Spine',11,[(alt(357),.031,.029,x,.137),(alt(344),.04,.038,x,.143),
                 (alt(316),.04,.039,x,.144),(alt(307),.034,.033,x,.136)],8)
            edging('Spine',3,alt(332),.042,.041,x,.147,.017)
    else:
        rows=[(152,917,1007,1273,1389,56,-8),(160,904,1020,1265,1397,65,-11),
          (182,884,1040,1253,1409,67,-7),(196,890,1034,1259,1403,60,-2),
          (208,895,1029,1264,1398,58,0),(242,901,1023,1270,1392,65,8),
          (264,902,1022,1271,1391,62,6),(289,903,1021,1272,1390,51,3),
          (300,913,1011,1282,1380,45,0),(324,920,1004,1289,1373,43,-1),
          (350,909,1015,1278,1384,48,-1),(361,900,1024,1269,1393,52,0),
          (380,893,1031,1262,1400,58,1),(405,880,1044,1249,1413,62,1),
          (427,878,1046,1247,1415,63,0),(453,876,1048,1245,1417,66,-2),
          (465,905,1019,1274,1388,56,-3)]
        shell('Back',[(141,946,977,1291,1371,22,-41,141,0,36),
          (155,908,1016,1266,1396,40,-53,155,0,64),
          (181,886,1038,1259,1403,41,-55,181,0,73),
          (209,923,1001,1300,1362,23,-53,209,0,36)],16)
    shell(waist,rows,24,'bust' if not belt else '',.75 if belt else .95)

def glove(side,s):
    # Palm faces the grip. Four distinct curled fingers and a diagonal thumb
    # share the wrist joint, including in the first-person mesh extraction.
    joint='Hand'+side
    radius=1.07 if belt else .94
    x=s*.245*w
    def X(t):return x+s*t*radius
    def Y(t):return .851+t*radius
    loft(joint,3,[(Y(y),r*radius,d*radius,X(o),z) for y,r,d,o,z in [
        (-.117,.012,.021,.023,.02),(-.104,.026,.036,.029,.016),
        (-.071,.029,.047,.032,.017),(-.042,.031,.045,.021,.008),
        (-.016,.034,.041,.007,0),(.004,.034,.034,.002,0)]],12)
    edging(joint,9,Y(-.009),.044*radius,.042*radius,x,0,.028)
    edging(joint,5 if fantasy else 4,Y(-.017),.045*radius,.043*radius,x,0,.006)
    for j in range(4):
        y=Y(-.041-.021*j)
        length=(1,.99,.92,.78)[j]
        z=.058-.003*j
        r=(.012 if j<3 else .010)*radius
        # Individual leather knuckles, intermediate phalanges and fingertips.
        jewel(joint,9,X(.037),y,z-.017,.022*radius,r*1.1,.019,7)
        jewel(joint,3,X(.013),y,z,.033*length,r,.014,7)
        jewel(joint,9,X(-.019*length),y,z-.009,.017,r,.019,7)
        if j<3:
            jewel(joint,5 if fantasy else 4,X(.054),y,z-.024,.006,r*.57,.013,8)
    loft(joint,9,[(Y(y),r,r*1.14,X(a),z) for y,r,a,z in
        [(-.077,.007,-.037,.039),(-.068,.013,-.043,.031),(-.052,.016,-.045,.008),
         (-.032,.019,-.031,-.012),(-.015,.009,-.017,-.017)]],10)

def limbs(s):
    side='L' if s<0 else 'R'
    def arm(y):
        if y<landmarks[2]+33:
            return transfer(y,landmarks[2]-29,landmarks[2]+32,'Upper'+side,'Fore'+side)
        return transfer(y,landmarks[3]-13,landmarks[3]+8,'Fore'+side,'Hand'+side)
    def leg(y):
        if y<landmarks[5]+47:
            return transfer(y,landmarks[5]-40,landmarks[5]+42,'Thigh'+side,'Shin'+side)
        return transfer(y,landmarks[6]-18,landmarks[6]+15,'Shin'+side,'Foot'+side)
    # Each cuff, elbow, knee and sole has its own section. Locations are offsets
    # on the source elevation, independent of the armature's relaxed bind pose.
    if willow:
        sleeve=[(196,71,92,31),(212,61,91,39),(229,69,97,37),(252,78,113,41),
          (260,80,106,33),(278,86,107,28),(299,92,119,35),(312,94,113,27),
          (332,101,117,25),(351,109,126,31),(370,116,135,34),(390,124,143,37),
          (401,131,149,36),(412,137,148,23),(432,145,152,18),(453,157,158,15),
          (462,158,157,18),(483,161,158,22),(496,163,160,19),(506,158,158,10)]
        pants=[(428,45,37,61),(497,47,36,60),(572,58,31,51),(643,55,32,48),
          (684,55,33,39),(730,60,34,42),(749,63,33,33),(777,68,28,36),
          (816,70,23,32),(866,75,15,22),(897,77,16,20),(925,78,17,23),
          (946,80,17,32),(968,82,19,48),(984,84,22,56),(994,84,23,57)]
    elif suri:
        sleeve=[(200,64,78,21),(212,68,75,32),(229,71,76,34),(246,75,79,32),
          (252,79,83,36),(268,85,88,34),(290,92,92,38),(299,94,96,26),
          (321,100,103,25),(341,110,112,22),(350,115,119,30),(367,124,126,34),
          (392,135,133,27),(409,139,139,24),(422,142,144,21),(444,150,150,18),
          (452,153,153,18),(469,154,154,17),(489,155,157,22),(503,154,154,16),(508,150,152,9)]
        pants=[(456,45,44,63),(505,51,43,65),(559,59,36,55),(590,62,32,50),
          (635,68,27,40),(665,73,26,32),(681,78,28,38),(719,82,33,43),
          (738,83,30,40),(778,89,25,32),(822,93,18,25),(851,98,17,22),
          (882,101,15,19),(902,103,17,24),(929,108,18,29),
          (954,110,20,38),(977,113,24,54),(994,113,25,58)]
    elif belt:
        sleeve=[(167,61,77,21),(186,80,88,43),(204,97,99,50),(226,104,108,52),
          (243,106,109,46),(260,111,111,48),(276,117,114,47),(290,120,119,39),
          (303,123,122,36),(323,128,127,33),(343,138,134,34),(358,143,141,39),
          (380,151,148,34),(397,159,154,38),(416,164,159,33),(445,171,165,26),
          (460,174,168,27),(471,170,167,23),(481,167,163,27),
          (508,167,162,29),(523,166,161,23),(529,163,159,12)]
        pants=[(419,51,44,58),(460,52,43,66),(489,57,51,65),(527,60,50,65),
          (550,64,47,63),(591,72,44,57),(608,74,37,48),(629,74,43,54),
          (652,75,33,49),(681,77,29,48),(714,82,33,42),(745,86,37,50),
          (777,86,32,44),(802,88,40,43),(826,88,24,32),(848,91,24,33),
          (871,92,21,25),(895,94,24,31),(920,95,26,44),(946,100,31,66),
          (965,101,36,74),(977,102,37,75)]
    else:
        sleeve=[(201,71,82,22),(217,73,85,31),(238,74,87,33),(249,78,91,31),
          (271,88,102,39),(281,92,105,33),(294,96,109,36),(304,101,111,40),
          (317,104,115,40),(333,108,120,32),(341,111,123,25),
          (359,115,125,24),(380,126,129,21),(407,134,137,17),(437,147,143,14),
          (449,151,147,19),(459,151,149,18),(470,151,148,15),(492,150,148,20),
          (507,151,148,21),(518,150,146,14),(523,148,145,8)]
        pants=[(407,45,43,57),(448,45,42,61),(474,49,41,58),(512,54,38,55),
          (556,60,33,49),(581,63,29,44),(614,64,25,38),(633,65,25,32),
          (654,67,25,31),(677,74,24,34),(699,78,23,31),(725,80,28,41),
          (752,84,25,36),(783,88,18,27),(811,92,14,23),(828,92,21,26),
          (858,93,18,24),(879,94,19,25),(902,95,17,22),(923,96,21,33),
          (953,99,26,48),(967,101,30,54),(978,101,30,56)]
    def cut(rows,is_arm):
        pattern=[]
        for y,a,b,d in rows:
            if is_arm:
                radius=d*(.91 if y<landmarks[3] else 1.18)
                centre=.245*w/scale+4*sin((y-200)*.012)
                # Roll the deltoid into the chest instead of leaving an air gap.
                centre-=(15 if belt else 27)*max(0,min(1,(312-y)/92))
                offset=-4 if y<landmarks[2] else 3
                # Select the outer half of a flared sleeve when no inner edge is visible.
                u=max(a-d*.73,min(a,b)-17)
                v=max(a,b)+d*.49
                if willow and y<320:u,v=a-21,a+12
                if y>landmarks[3]-8:u,v=a-d*.79,a+d*.71
                f0,f1=sorted((origin+s*u,origin+s*v))
                b0,b1=sorted((rear-s*(b-(a-u)),rear-s*(b+(v-a))))
            else:
                radius=b
                centre=(.095+.028*min(1,max(0,(y-467)/175)))*w/scale
                offset=max(0,18-abs(y-landmarks[5])*.16)+max(0,d-29)*.69
                f0,f1=origin+s*a-b*.88,origin+s*a+b*.88
                b0,b1=rear-s*a-b*.86,rear-s*a+b*.86
                if willow and y<815:b0,b1=f0,f1
                if willow and y<648:f0,f1=b0,b1=118,158
                if willow and y<648:ytex=719
                else:ytex=y
            # Trim the key at hard silhouette corners.
            if is_arm:
                pattern.append((y,f0,f1,b0,b1,d,offset,y,s*centre,radius))
            else:
                pattern.append((y,f0,f1,b0,b1,d,offset,ytex,s*centre,radius))
        return pattern
    # Bridge the clavicle into the sleeve. Roll the outside cap with the
    # upper arm while pinning the collar to the torso during high reach.
    if suri:
        patch=[(200,54,61,15),(205,44,74,24),(217,40,86,31),
               (232,48,89,33),(245,55,87,29),(258,69,83,17)]
    elif willow:
        patch=[(194,55,73,20),(202,43,87,33),(214,45,92,40),
               (235,54,93,42),(245,70,89,23)]
    elif belt:
        patch=[(170,60,75,22),(180,53,93,38),(194,49,111,51),
               (220,65,120,54),(247,79,118,46),(266,90,111,32)]
    else:
        patch=[(187,59,74,18),(196,51,84,29),(209,46,93,35),
               (225,56,97,38),(245,63,91,31),(260,73,89,23)]
    seam=[]
    for y,a,b,d in patch:
        f0,f1=sorted((origin+s*a,origin+s*b))
        b0,b1=sorted((rear-s*a,rear-s*b))
        seam.append((y,f0,f1,b0,b1,d,0,y,s*(a+b)*.55,(b-a)*.74))
    shell(lambda y:transfer(y,patch[0][0],patch[-1][0],'Spine','Upper'+side),seam,16)
    sleeve=[row for row in sleeve if row[0]<=landmarks[3]+9]
    # The skin passes through the low edge of the gauntlet at every pose.
    y,a,b,d=sleeve[-1]
    sleeve.append((landmarks[3]+14,a,b,14))
    shell(arm,cut(sleeve,True),16,'',.86)
    glove(side,s)
    shell(leg,cut(pants,False),16,'',.84)
    if not fantasy:
        # Gusset sewn between front and back, full sleeve binding and
        # rolled gauntlet. The side stays finished under a raised arm.
        for j,(y,t) in enumerate([(1.022,.06),(1.115,.07)]):
            x=s*(.147 if belt else .098)
            loft('Spine',3,[(y-t,.028,.065,x,0),(y,.035,.087,x,0),
                (y+t,.033,.069,x,0)],10)
            edging('Spine',4 if tide else 11,y,.035,.089,x,0,.023)
        if belt:
            jewel('Upper'+side,11,s*.235,1.37,-.012,.085,.107,.113,12)
            edging('Upper'+side,3,1.289,.097,.111,s*.253,-.01,.024)
            # Pull the cloth over the outside of the shoulder, leaving
            # the shoulder plate proud of the sleeve on the pack side.
            if s<0:
                loft('UpperL',11,[(1.318,.085,.1,-.23,0),(1.367,.103,.116,-.235,0),
                     (1.434,.083,.095,-.224,0),(1.463,.046,.068,-.206,0)],12)
        else:
            edging('Fore'+side,3,1.026,.049,.056,s*.218,0,.039)
            edging('Fore'+side,8,1.021,.05,.057,s*.218,0,.008)
        # The cuff overlaps the joint, including when the arm bends back.
        loft('Fore'+side,3,[(.819,.036,.037,.245*w*s,0),(.846,.046,.046,.245*w*s,0),
            (.882,.043,.044,.245*w*s,0),(.891,.035,.039,.245*w*s,0)],10)
    if belt and s>0:
        shell('UpperR',[(151,279,288,497,504,12,0,155,114,12),
            (164,275,303,478,507,34,0,168,125,26),
            (183,276,329,449,509,52,0,183,137,41),
            (203,279,340,438,506,59,0,204,149,47),
            (218,297,338,443,482,53,0,217,153,44),
            (226,304,317,454,472,36,0,222,156,26)],12,'',.55)
    if willow:
        shell('Upper'+side,[(194,100,106,487,493,14,0,195,104*s,11),
          (213,101,145,488,527,46,0,213,95*s,45),
          (229,102,136,486,520,49,-1,229,95*s,49),
          (252,86,122,469,507,54,-3,252,102*s,56),
          (264,94,118,481,504,42,-4,264,107*s,42)],12)
    if belt or tide:
        x=s*.11*w
        loft('Thigh'+side,3,[(.61,.025,.025,x+s*.077,0),(.65,.035,.046,x+s*.088,0),
            (.789,.035,.049,x+s*.083,.013),(.808,.03,.046,x+s*.072,.018)],8)
        edging('Thigh'+side,10,.753,.034,.05,x+s*.083,.013,.029)

def cloth(s):
    if belt:return
    hem='Hem'+('L' if s<0 else 'R')
    def attach(y):return transfer(y,380,540,'Hips',hem)
    if willow:
        # Full bell back, front panels pinned to the thighs to open during the stride.
        if s>0:
            shell(attach,[(354,142,249,525,631,38,-20),(394,124,268,505,651,66,-11),
                (464,100,292,482,674,79,-12),(554,98,294,474,682,73,-42),
                (632,64,328,451,705,66,-76),(712,56,336,447,709,55,-120),
                (790,40,352,423,733,36,-166),(828,112,280,494,662,18,-187),
                (863,182,210,560,596,6,-202,887)],32,'pleat')
        rows=[(358,5,50,54,19),(400,12,73,69,21),(452,23,87,83,18),
              (539,31,96,87,16),(627,39,121,82,13),(692,61,133,67,12),
              (755,93,145,39,11),(799,121,156,13,9),(863,138,155,-31,6),(893,129,134,-51,3)]
        attach=lambda y:transfer(y,414,606,'Hips','Thigh'+('L' if s<0 else 'R'))
    elif suri:
        rows=[(370,5,58,39,13),(416,12,72,57,17),(470,15,86,61,17),
            (512,30,90,52,16),(554,60,98,16,10),(590,74,103,-47,7),(610,77,85,-81,4)]
    else:
        rows=[(384,51,71,30,18),(421,49,83,33,21),(481,64,95,18,18),
              (532,77,108,-11,15),(578,88,119,-38,14),(614,106,130,-74,9),
              (643,115,124,-96,4)]
    pattern=[]
    for y,l,r,z,d in rows:
        a,b=sorted((origin+l*s,origin+r*s))
        c,e=sorted((rear-l*s,rear-r*s))
        if y>800 and willow:c,e=a,b
        if tide and s>0:a,b=c,e
        pattern.append((y,a,b,c,e,d,z,y,s*(l+r)*.57,(r-l)*.66))
    shell(attach,pattern,12,'pleat',.72)

def pattern():
    head()
    body()
    for s in (-1,1):
        limbs(s)
        cloth(s)
    if willow:
        # Engraved ferrules, pommel and pierced crown on the orbit staff.
        x=.245*w
        for y in [.116,.146,.641,.924,1.201,1.231]:
            edging('Grip',5,y,.026,.026,x,.04,.015)
        jewel('Grip',4,x,.084,.04,.030,.054,.028,8)
        loft('Grip',4,[(1.212,.021,.022,x,.04),(1.281,.046,.042,x,.04),
            (1.332,.026,.024,x,.04)],10)
        edging('Grip',5,1.308,.043,.041,x,.04,.026)
        for s in (-1,1):
            for j in range(3):
                jewel('Grip',4 if j==0 else 5,x+s*(.119-.018*j),1.449+.043*j,.036,
                    .022,.061,.017,8)
            jewel('Grip',5,x+s*.101,1.593,.04,.018,.056,.016)
        # Orbit staff with an open crescent head.
        loft('Grip',5,[(.057,.015,.016,.245*w,.04),(.798,.019,.019,.245*w,.04),(1.326,.024,.026,.245*w,.04)])
        for s in [-1,1]:
            cord('Grip',5,[(.245*w,1.315,.04),(.245*w+.142*s,1.472,.04),(.245*w+.087*s,1.592,.04)],.018)
        jewel('Grip',8,.245*w,1.49,.04,.072,.121,.069)
    if suri:
        for s in (-1,1):
            arm=[(0,.04,.02),(.114,.098,.024),(.188,.154,.03),
                 (.244,.164,.034),(.31,.14,.018),(.42,.043,.015),
                 (.513,-.085,.012),(.59,-.057,.004)]
            for border in [False,True]:
                limb=[(.776+s*a,r*(.31 if border else 1),r*.88,.245*w,r*(.5 if border else 0)+z)
                    for a,z,r in arm]
                loft('Grip',11 if border else 5,limb[::s],10)
            jewel('Grip',7,.245*w,.776+s*.221,.171,.029,.068,.021)
        cord('Grip',6,[(.245*w,.263,-.085),(.245*w,1.289,-.085)],.003)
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
        for key,parent,height,x in [('Upper','Spine',1.371,.214 if belt else .19),('Fore','Upper',1.094,.245),
            ('Hand','Fore',.851,.245),('Thigh','Hips',.848,.095),('Shin','Thigh',.459,.139),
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
            uv.data[i].uv=(u,1-v) if index==-1 else (.75+(x+.025+(size-.05)*u)/16,1-(y+.025+(size-.05)*(1-v))/16)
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
                spread=.062 if willow else .157 if belt else .094
                rotate('Thigh'+side,.16+(.17 if belt else .11)*s+.635*step*s+.35*rear+.847*crouch+.55*bend,
                       -.147*s,spread*s-lean+side_step)
                rotate('Shin'+side,-.272-.856*rear-1.41*crouch-bend)
                rotate('Foot'+side,.112+.37*rear+.5*crouch+.29*bend,0,-spread*s-side_step)
                rotate('Hem'+side,.03-.26*abs(step)-.12*s*stride-.38*cast,0,.075*s)
                if fantasy:
                    swing=((.44 if willow else .13) if s>0 else -.32)+(.092 if s>0 else .14)*stride
                    reach=.88*attack+1.04*cast
                    if suri and s<0:
                        swing+=.28+attack*.4
                        reach*=.35
                    rotate('Upper'+side,swing-.49*s*step+reach,0,s*(.159+.36*cast+.072*stride))
                    rotate('Fore'+side,(.71 if s<0 else .265)+.47*rear+.28*attack+.17*cast,
                           (-.48-.5*attack) if suri and s<0 else 0)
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
                            parent=Quaternion()
                            for link in ['Hips','Spine','UpperR','ForeR','HandR']:
                                parent=parent @ bones[link].rotation_quaternion
                            aim=Quaternion((0,0,1),-.97+.97*attack) @ Quaternion((0,1,0),.37-.47*attack)
                            bones['Grip'].rotation_quaternion=parent.inverted() @ aim
                            bones['Grip'].keyframe_insert(data_path='rotation_quaternion',frame=k*3+1)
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
    origin,rear,scale,landmarks={
        'Willow':(196,578,.00193,(160,225,338,455,505,684,932,994)),
        'Suri':(951,1351,.00191,(161,223,337,451,506,654,920,994)),
        'Belt':(210,578,.00212,(140,202,343,464,521,658,899,978)),
        'Tide':(962,1331,.00196,(138,220,345,455,518,642,897,978))
    }[name]
    page=768 if suri or tide else 0
    bpy.ops.wm.read_factory_settings(use_empty=True)
    coords,weights,faces=[],[],[]
    pattern()
    rig=make_armature()
    dress(rig)
    animate(rig)
    bpy.context.scene.frame_end=25
    bpy.context.scene.frame_set(1)
    bpy.ops.wm.save_as_mainfile(filepath=str(out/(name+'.blend')),compress=True)
    bpy.ops.export_scene.gltf(filepath=str(out/(name+'.glb')),export_format='GLB',export_yup=True,
        export_animations=True,export_animation_mode='NLA_TRACKS',export_image_format='AUTO',
        export_force_sampling=True,export_frame_step=3,export_extras=False)

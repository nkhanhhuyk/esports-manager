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
    # Face UV is tied to ear, brow, chin and hairline landmarks.
    loft('Head',0,[(1.537,.043,.052,0,.055),(1.564,.075,.077,0,.042),(1.614,.102,.096,0,.023),
         (1.675,.125,.123,0,.011),(1.694,.123,.13,0,.001),(1.734,.128,.135),
         (1.8,.117,.122),(1.846,.062,.075)],28)
    loft('Head',2,[(1.637,.014,.012,0,.122),(1.649,.022,.023,0,.133),(1.678,.011,.011,0,.13),(1.703,.007,.008,0,.124)],8)
    loft('Head',1,[(1.688,.128,.116,0,-.024),(1.741,.143,.146,0,-.009),
                  (1.815,.13,.129,0,-.023),(1.86,.083,.094,0,-.043),(1.872,.032,.052,0,-.056)],18)
    for s in (-1,1):
        jewel('Head',2,.121*s,1.641,-.005,.024,.055,.031)
        jewel('Head',8,.133*s,1.596,-.001,.013,.048 if willow else .018,.015)
        for j in range(4):
            x=s*(.034+j*.028)
            loft('Head',1,[(1.76-j*.014,.002,.004,x+s*.054,.138-j*.017),
                (1.806,.038,.042,x,.125-j*.021),(1.843,.041,.069,x*.76-.027,.058-j*.012),
                (1.902-j*.014,.003,.005,x*.45-.084,-.058-j*.016)],7)
        side='L' if s<0 else 'R'
        shin,thigh,foot,arm,sleeve,hand=[k+side for k in ['Shin','Thigh','Foot','Upper','Fore','Hand']]
        x=.111*s*w
        leg=.139*s*w
        # Boots, ankle plates, fitted leggings or tactical tapered cargo pants.
        loft(foot,9,[(.013,.085,.162,leg,.048),(.047,.087,.158,leg,.047),
                     (.087,.079,.145,leg,.045),(.114,.073,.089,leg),(.173,.067,.073,leg)])
        edging(foot,5,.044,.089,.163,leg,.048,.015)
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
        pad=1.34 if belt or (suri and s<0) else 1 if not willow else .86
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
    # Brow, raised lids, cheek lights and glints separate the eyes at phone size.
    for s in [-1,1]:
        x=.046*s
        jewel('Head',3,x,1.691,.126,.036,.016,.009,10)
        jewel('Head',6,x,1.689,.132,.028,.012,.006,10)
        jewel('Head',3,x-.003*s,1.69,.139,.012,.013,.006,10)
        jewel('Head',8,x-.006*s,1.693,.145,.003,.004,.002)
        cord('Head',3,[(.019*s,1.709,.135),(.061*s,1.723,.119),(.084*s,1.716,.097)],.007)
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
        # Storm cape and turned collar.
        loft('Spine',7,[(.61,.193,.023,-.177,-.341),(.829,.266,.03,-.118,-.279),
               (1.326,.273,.054,-.069,-.178),(1.474,.135,.046,-.027,-.088)])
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
        loft('Head',1,[(1.49,.034,.065,0,.062),(1.54,.076,.082,0,.055),(1.57,.101,.092,0,.024)])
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
        edging('Head',3,1.744,.148,.148,size=.043)
        jewel('Head',8,0,1.745,.149,.029,.015,.009)
        # Split wind jacket, hood, side sweep and relay cylinders.
        for s in (-1,1):
            flap='Hem'+('L' if s<0 else 'R')
            loft(flap,6,[(.427,.059,.038,.226*s,-.231),(.546,.126,.081,.189*s,-.192),
                         (.85,.127,.119,.143*s,-.052),(1.009,.115,.092,.094*s,-.045)])
            loft(chest,3,[(1.082,.059,.057,s*.111,-.201),(1.24,.077,.075,s*.111,-.208),(1.463,.061,.067,s*.111,-.201)])
            edging(chest,8,1.365,.081,.081,s*.111,-.205,.051)
        loft(chest,4,[(1.362,.189,.119,0,-.124),(1.49,.176,.169,0,-.073),(1.565,.148,.142,0,-.027)])
        for j in range(5):
            loft('Head',1,[(1.695+.031*j,.004,.005,.172-.044*j,.086),
                           (1.809,.064,.046,.096-.029*j,.123),(1.92-.011*j,.009,.008,-.176,-.032)],7)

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
    for clip in ['idle','run','attack','cast','reload','objective','hit','death']:
        act=bpy.data.actions.new(clip)
        data.action=act
        for k in range(9):
            t=k/8
            stride=sin(t*pi*2)
            wave=sin(t*pi)
            step=stride if clip=='run' else 0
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
            rotate('Hips',-1.46*death,.15*step+.113,-.07*step)
            bones['Hips'].location=(.026*step,0,-.025-.74*death-.238*crouch-.038*step**2+.009*stride)
            bones['Hips'].keyframe_insert(data_path='location',frame=k*3+1)
            rotate('Spine',-.038-.057*abs(step)+.19*hit-.44*crouch-.06*cast,
                   -.26*step-.45*cast+.11*reload-.47*attack if fantasy else -.16*step-.19*reload,.022*stride-.17*hit)
            rotate('Head',.015+.26*crouch-.29*reload+.1*cast,.09*step+.24*attack+.16*cast,.04*stride)
            for side,s in [('L',-1),('R',1)]:
                rear=max(0,-step*s)
                rotate('Thigh'+side,.14+.105*s+.55*step*s+.49*rear+.847*crouch,0,.069*s)
                rotate('Shin'+side,-.237-.956*rear-1.41*crouch)
                rotate('Foot'+side,.097+.37*rear+.5*crouch)
                rotate('Hem'+side,.03-.26*abs(step)-.12*s*stride-.38*cast,0,.075*s)
                if fantasy:
                    swing=(.338 if s>0 else -.164)+(.092 if s>0 else .14)*stride
                    reach=.88*attack+1.04*cast
                    rotate('Upper'+side,swing-.49*s*step+reach,0,s*(.249+.46*cast+.072*stride))
                    rotate('Fore'+side,.23+.47*rear+.28*attack+.17*cast)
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
    w=1.147 if belt else .93 if willow or tide else 1
    bpy.ops.wm.read_factory_settings(use_empty=True)
    coords,weights,faces=[],[],[]
    pattern()
    # Increase face detail while retaining a common neck pivot.
    for v,binding in zip(coords,weights):
        if 'Head' in binding:
            v.x*=1.132
            v.y*=1.125
            v.z=1.512+(v.z-1.512)*1.054
    rig=make_armature()
    dress(rig)
    animate(rig)
    bpy.context.scene.frame_end=25
    bpy.context.scene.frame_set(1)
    bpy.ops.wm.save_as_mainfile(filepath=str(out/(name+'.blend')),compress=True)
    bpy.ops.export_scene.gltf(filepath=str(out/(name+'.glb')),export_format='GLB',export_yup=True,
        export_animations=True,export_animation_mode='NLA_TRACKS',export_image_format='AUTO',
        export_force_sampling=True,export_frame_step=3,export_extras=False)

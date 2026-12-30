"""Writes the models, textures, recipes, translations and test structures of the mod. Run it from the root of the repository."""
import json,os,zlib,struct,gzip
R='src/main/resources/'; N='powergrid_catenary'
def w(p,o):
    p=R+p; os.makedirs(os.path.dirname(p),exist_ok=True)
    open(p,'w',encoding='utf8',newline='\n').write(json.dumps(o,indent=2,ensure_ascii=False)+'\n')
def el(a,b,t): return {"from":a,"to":b,"faces":{d:{"texture":t,"uv":[0,0,min(16,b[2]-a[2] if d in ("east","west") else b[0]-a[0]),min(16,b[2]-a[2] if d in ("up","down") else b[1]-a[1])]} for d in ("north","south","east","west","up","down")}}
tex={"metal":"minecraft:block/iron_block","dark":"minecraft:block/netherite_block","insulator":"minecraft:block/terracotta","red":"minecraft:block/red_concrete","salmon":"minecraft:block/white_terracotta","copper":"minecraft:block/copper_block","particle":"minecraft:block/iron_block","case":"minecraft:block/light_gray_concrete","fin":"minecraft:block/gray_concrete"}
models={
 "pantograph":[el([0,2.2,.5],[2,4.4,15.5],"#red"),el([14,2.2,.5],[16,4.4,15.5],"#red"),el([2,2.3,1.5],[14,3.3,4.5],"#red"),el([2,2.3,10.5],[14,3.3,13],"#red"),
   el([2.3,3.3,2.2],[4.2,6.4,5.8],"#red"),el([11.8,3.3,2.2],[13.7,6.4,5.8],"#red")]
   +[el([x,0,z],[x+1.6,2.5,z+1.6],"#salmon") for x in (0,14.4) for z in (1.4,12.4)]
   +[el([x-0.6,y,z-0.6],[x+2.2,y+0.5,z+2.2],"#salmon") for x in (0,14.4) for z in (1.4,12.4) for y in (0.5,1.5)]
   +[el([7,4,13],[9,7,15],"#salmon"),el([6,7,12],[10,8,16],"#copper")],
 "roof_transformer":[el([2,0,0],[4,1,16],"#fin"),el([12,0,0],[14,1,16],"#fin"),el([2.5,1,0.5],[13.5,7,15.5],"#case"),el([2,7,0],[14,8,16],"#fin")]
   +[el([x,1.5,z],[x+1.5,6.5,z+0.75],"#fin") for x in (1,13.5) for z in (1.5,3.5,5.5,7.5,9.5,11.5,13.5)]
   +[el([5.5,8,6.5],[10.5,9,9.5],"#case"),el([6.5,9,7],[7.25,9.5,9],"#fin"),el([8.75,9,7],[9.5,9.5,9],"#fin")]
   +[el([x+.75,8,2.75],[x+2.25,14,4.25],"#insulator") for x in (2,11)]
   +[el([x,y,2],[x+3,y+.6,5],"#insulator") for x in (2,11) for y in (8.6,9.9,11.2,12.5)]
   +[el([x+.9,14,2.9],[x+2.1,16,4.1],"#copper") for x in (2,11)]
   +[el([x+.5,8,11.5],[x+2.5,10,13.5],"#insulator") for x in (2,11)]+[el([x+.9,10,11.9],[x+2.1,12,13.1],"#copper") for x in (2,11)],
 "rail_contact":[el([4,12,4],[12,16,12],"#dark"),el([6,3,6],[10,12,10],"#metal"),el([4,0,5],[12,3,11],"#copper"),el([7,10,10],[9,12,15],"#insulator"),el([6,9,15],[10,13,16],"#copper")],
 "rail_bond":[el([3,0,3],[13,2,13],"#dark"),el([5,2,5],[11,6,11],"#insulator"),el([6,6,6],[10,10,10],"#copper")],
}
for k,e in models.items():
    w(f'assets/{N}/models/block/{k}.json',{"parent":"minecraft:block/block","textures":tex,"elements":e})
    w(f'assets/{N}/models/item/{k}.json',{"parent":f"{N}:block/{k}"})
    w(f'assets/{N}/blockstates/{k}.json',{"variants":{f"facing={d}":({"model":f"{N}:block/{k}","y":y} if y else {"model":f"{N}:block/{k}"}) for d,y in (("north",0),("east",90),("south",180),("west",270))}})
    w(f'data/{N}/loot_table/blocks/{k}.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:{k}"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
# cantilever: an obj model for each reach, post behind (z+), track in front (z-)
import math
def cantilever(reach,turn):
    V=[];VT=[];VN=[];F={}
    def bar(a,b,h,w=None,mat='metal'):
        w=w or h
        d=[b[i]-a[i] for i in range(3)]; L=math.sqrt(sum(c*c for c in d)); d=[c/L for c in d]
        n=max(1,math.ceil(L))
        ref=(-d[2],0,d[0]) if math.hypot(d[0],d[2])>.01 else (1,0,0)
        cr=lambda p,q:[p[1]*q[2]-p[2]*q[1],p[2]*q[0]-p[0]*q[2],p[0]*q[1]-p[1]*q[0]]
        nm=lambda p:[c/math.sqrt(sum(e*e for e in p)) for c in p]
        up=nm(cr(ref,d)); ac=nm(cr(d,up))
        def quad(ps,norm,u,v):
            e1=[ps[1][i]-ps[0][i] for i in range(3)]; e2=[ps[2][i]-ps[1][i] for i in range(3)]
            uv=[(0,0),(0,v),(u,v),(u,0)]
            if sum(x*y for x,y in zip(cr(e1,e2),norm))<0: ps=ps[::-1]; uv=uv[::-1]
            VN.append(norm); f=[]
            for p,t in zip(ps,uv): V.append(p); VT.append(t); f.append((len(V),len(VT),len(VN)))
            F.setdefault(mat,[]).append(f)
        ring=lambda c:[[c[i]+sh*up[i]*h/2+sw*ac[i]*w/2 for i in range(3)] for sh,sw in ((1,1),(1,-1),(-1,-1),(-1,1))]
        P=[ring([a[i]+d[i]*L*k/n for i in range(3)]) for k in range(n+1)]
        N4=[up,[-c for c in ac],[-c for c in up],ac]; S=[w,h,w,h]
        for k in range(n):
            for i in range(4):
                q=(i+1)%4; quad([P[k][i],P[k][q],P[k+1][q],P[k+1][i]],N4[i],min(1,L/n),min(1,S[i]))
        quad(P[0],[-c for c in d],min(1,w),min(1,h)); quad(P[n],d,min(1,w),min(1,h))
    # z runs along the arm from the hinge at .86, whichever way it is turned, and dx across it
    x=.5; C=.25; M=C+1.25; H=.86
    T=(.5+reach*math.sin(turn),.5-reach*math.cos(turn)); D=math.hypot(T[0]-x,T[1]-H); tip=H-D
    u=((T[0]-x)/D,(T[1]-H)/D)
    P=lambda z,y,dx=0:(x+u[0]*(H-z)-u[1]*dx,y,H+u[1]*(H-z)+u[0]*dx)
    Q=lambda z,y:(x,y,z)
    def insulator(a,b):
        bar(a,b,.07,mat='insulator')
        for k in range(1,6):
            m=[a[i]+(b[i]-a[i])*k/6 for i in range(3)]; d=[(b[i]-a[i])/12 for i in range(3)]
            bar([m[i]-d[i]*.45 for i in range(3)],[m[i]+d[i]*.45 for i in range(3)],.16,mat='insulator')
    # plates and hinges on the post
    for y in (.42,M+.06):
        bar(Q(1,y),Q(.94,y),.26,.3); bar(Q(.94,y),Q(.82,y),.1)
    lo=P(.5,.42+(M-.42)*.1); hi=P(.5,M+.06)
    insulator(P(.86,.42),lo); insulator(P(.86,M+.06),hi)
    end=P(tip,M+.06)
    bar(hi,P(tip-.12,M+.06),.05)                      # top tie
    bar(lo,P(tip+.1,M+.03),.085)                      # bracket tube
    bar(P(tip,M+.06),P(tip,M-.03),.07,.07,'copper')   # messenger clamp
    # registration tube, hung from the bracket, with a steady arm to each contact wire
    f=lambda z:lo[1]+(M+.03-lo[1])*(lo[2]-z)/(lo[2]-tip-.1)
    ry=C+.42; rz=min(lo[2]-.05,lo[2]-(ry-lo[1])/(M+.03-lo[1])*(lo[2]-tip-.1)) if ry>lo[1] else lo[2]
    bar(P(rz,ry),P(tip-.5,ry),.06)
    hz=tip+.3
    if f(hz)-ry>.1: bar(P(hz,f(hz)),P(hz,ry),.025)
    bar(P(tip-.45,ry),P(tip-.45,ry-.14),.05)
    for dx,s in ((-.06,-.07),(.06,.07)):
        bar(P(tip-.45,ry-.13,dx),P(tip+s,C+.09,dx),.03); bar(P(tip+s,C+.1,dx),P(tip+s,C-.01,dx),.05,.04,'copper')
    o=['mtllib cantilever.mtl']+['v %.5f %.5f %.5f'%tuple(p) for p in V]+['vt %.4f %.4f'%t for t in VT]+['vn %.4f %.4f %.4f'%tuple(p) for p in VN]
    for m,fs in F.items(): o+=['usemtl '+m]+['f '+' '.join('%d/%d/%d'%c for c in f) for f in fs]
    return '\n'.join(o)+'\n'
D=R+f'assets/{N}/models/block/'
import glob
for old in glob.glob(D+'cantilever*'): os.remove(old)
arms=[(r,h,t,s,e,f'cantilever_{2*r+h}_{t}'+('' if s=='none' else '_'+s)) for r in (1,2,3) for h in (0,1) for t in range(7) for s,e in (('none',0),('in',-.25),('out',.25))]
for r,h,t,s,e,k in arms:
    open(D+k+'.obj','w',newline='\n').write(cantilever(r+h/2+e,math.radians((t-3)*22.5)))
    w(f'assets/{N}/models/block/{k}.json',{"parent":"minecraft:block/block","loader":"neoforge:obj","model":f"{N}:models/block/{k}.obj","flip_v":False,"automatic_culling":False,"textures":tex})
open(D+'cantilever.mtl','w',newline='\n').write(''.join(f'newmtl {m}\nmap_Kd #{m}\n' for m in ('metal','insulator','copper')))
w(f'assets/{N}/models/item/cantilever.json',{"parent":f"{N}:block/cantilever_2_3","display":{"gui":{"rotation":[20,130,0],"translation":[1.5,-2,0],"scale":[.5,.5,.5]},"ground":{"scale":[.3,.3,.3]},"fixed":{"scale":[.5,.5,.5]},"firstperson_righthand":{"rotation":[0,45,0],"translation":[0,2,0],"scale":[.35,.35,.35]},"thirdperson_righthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[.35,.35,.35]}}})
w(f'assets/{N}/blockstates/cantilever.json',{"variants":{f"facing={d},half={'true' if h else 'false'},reach={r},stagger={s},turn={t}":{"model":f"{N}:block/{k}",**({"y":y} if y else {})} for d,y in (("north",0),("east",90),("south",180),("west",270)) for r,h,t,s,e,k in arms}})
w(f'data/{N}/loot_table/blocks/cantilever.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:cantilever"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
w(f'assets/{N}/models/item/catenary_wire.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"{N}:item/catenary_wire"}})
w(f'data/{N}/powergrid/wire_types/catenary_wire.json',{"resistancePerItem":0.0003,"itemsPerMeter":0.5,"maximumLength":48.0,"thermalMass":10.0,"maximumCurrent":600.0,"texture":"powergrid:textures/special/copper_wire.png","horizontalCoefficient":1.0001,"verticalCoefficient":1.0001,"wireThickness":0.045,"colorable":False,"cord":False,"insulated":False})
w(f'assets/{N}/models/item/contact_wire.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"{N}:item/contact_wire"}})
w('data/minecraft/tags/block/mineable/pickaxe.json',{"values":[f"{N}:{k}" for k in [*models,"cantilever"]]})
w(f'data/{N}/powergrid/wire_types/contact_wire.json',{"resistancePerItem":0.001,"itemsPerMeter":0.5,"maximumLength":40.0,"thermalMass":3.0,"maximumCurrent":200.0,"texture":"powergrid:textures/special/copper_wire.png","horizontalCoefficient":1.0004,"verticalCoefficient":1.0004,"wireThickness":0.0625,"colorable":False,"cord":False,"insulated":False})
def rec(n,pat,key,out,c): w(f'data/{N}/recipe/{n}.json',{"type":"minecraft:crafting_shaped","category":"misc","pattern":pat,"key":{k:({"tag":v[1:]} if v[0]=='#' else {"item":v}) for k,v in key.items()},"result":{"id":f"{N}:{out}","count":c}})
rec('contact_wire',["WWW","WWW"],{"W":"powergrid:wire"},'contact_wire',2)
rec('pantograph',["CSC"," I ","AHA"],{"C":"#minecraft:coals","S":"create:iron_sheet","I":"#c:ingots/iron","A":"create:andesite_alloy","H":"powergrid:heavy_wire_connector"},'pantograph',1)
rec('rail_contact',["A","H","S"],{"S":"create:copper_sheet","A":"create:andesite_alloy","H":"powergrid:heavy_wire_connector"},'rail_contact',1)
rec('rail_bond',["H","S"],{"S":"create:iron_sheet","H":"powergrid:heavy_wire_connector"},'rail_bond',1)
rec('catenary_wire',["WWW"," N ","CCC"],{"W":"powergrid:wire","N":"create:copper_nugget","C":f"{N}:contact_wire"},'catenary_wire',3)
rec('roof_transformer',["HPH","CCC","SSS"],{"P":"create:propeller","H":"powergrid:heavy_wire_connector","S":"create:iron_sheet","C":"powergrid:transformer_core"},'roof_transformer',1)
rec('cantilever',["HII","HI "],{"H":"powergrid:heavy_wire_connector","I":"create:iron_sheet"},'cantilever',2)
en={"roof_transformer":"Roof Transformer","cantilever":"Catenary Cantilever","pantograph":"Pantograph","diamond_pantograph":"Diamond Pantograph","rail_contact":"Rail Return Contact","rail_bond":"Rail Bond"}
es={"roof_transformer":"Transformador de techo","cantilever":"Ménsula de catenaria","pantograph":"Pantógrafo","diamond_pantograph":"Pantógrafo de rombo","rail_contact":"Contacto de retorno por raíl","rail_bond":"Conexión a raíl"}
def lang(b,wire,cat,tab,t): return {f"item.{N}.catenary_wire":cat,**{f"block.{N}.{k}":v for k,v in b.items()},f"item.{N}.contact_wire":wire,f"itemGroup.{N}":tab,**{f"{N}.{k}":v for k,v in t.items()}}
E_=lang(en,"Contact Wire","Catenary Wire","Power Grid Catenary",{"contact.yes":"In contact","contact.no":"No contact","voltage":"Voltage:","current":"Current:","pantograph.raised":"Pantograph raised","pantograph.lowered":"Pantograph lowered","pantograph.held":"Redstone keeps the pantograph lowered","pantograph.signal_raises":"With redstone signal: raised","pantograph.signal_lowers":"With redstone signal: lowered","rail_bond.bonded":"Connected to the rails","rail_bond.no_track":"No track next to it","cantilever.zigzag":"Zigzag on (%s arms changed)","cantilever.straight":"Zigzag off (%s arms changed)","cantilever.bend":"Nothing to change: there is no straight track here","transformer.primary":"Primary:","transformer.secondary":"Secondary:","transformer.coil":"%s turns, %s","transformer.unwound":"not wound","transformer.loss":"Losses:","transformer.temperature":"Temperature:","gauge.maximum":"Gauge maximum: %s","gauge.automatic":"Gauge maximum: automatic (%s)"})
S_=lang(es,"Hilo de contacto","Cable de catenaria","Catenaria de Power Grid",{"contact.yes":"En contacto","contact.no":"Sin contacto","voltage":"Tensión:","current":"Corriente:","pantograph.raised":"Pantógrafo subido","pantograph.lowered":"Pantógrafo bajado","pantograph.held":"La redstone mantiene bajado el pantógrafo","pantograph.signal_raises":"Con señal de redstone: subido","pantograph.signal_lowers":"Con señal de redstone: bajado","rail_bond.bonded":"Conectado a los raíles","rail_bond.no_track":"No hay vía al lado","cantilever.zigzag":"Zigzag puesto (%s ménsulas cambiadas)","cantilever.straight":"Zigzag quitado (%s ménsulas cambiadas)","cantilever.bend":"Nada que cambiar: aquí no hay vía recta","transformer.primary":"Primario:","transformer.secondary":"Secundario:","transformer.coil":"%s vueltas, %s","transformer.unwound":"sin bobinar","transformer.loss":"Pérdidas:","transformer.temperature":"Temperatura:","gauge.maximum":"Máximo del indicador: %s","gauge.automatic":"Máximo del indicador: automático (%s)"})
for L_,v in ((E_,("Catenary Voltage","Catenary Current","Catenary Power")),(S_,("Tensión de catenaria","Corriente de catenaria","Potencia de catenaria"))):
    for k,t in zip(("voltage","current","power"),v): L_["loconautics.gui.goggles.gauge_catenary_"+k]=t
for L_,v in ((E_,("Transformer Output Voltage","Transformer Output Current","Transformer Output Power","Transformer Temperature")),(S_,("Tensión de salida del transformador","Corriente de salida del transformador","Potencia de salida del transformador","Temperatura del transformador"))):
    for k,t in zip(("voltage","current","power","temperature"),v): L_["loconautics.gui.goggles.gauge_transformer_"+k]=t
w(f'assets/{N}/lang/en_us.json',E_)
for l in ("es_es","es_mx","es_ar"): w(f'assets/{N}/lang/{l}.json',S_)
# item texture: a coil of thick grooved wire
px=[[(0,0,0,0)]*16 for _ in range(16)]
for y in range(16):
    for x in range(16):
        d=((x-7.5)**2+(y-7.5)**2)**.5
        for r,c in ((6.6,(196,108,74)),(5.2,(232,146,104)),(3.9,(168,84,58))):
            if abs(d-r)<0.7: px[y][x]=c+(255,)
raw=b''.join(b'\0'+bytes(v for p in row for v in p) for row in px)
def ch(t,d): return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d))
os.makedirs(R+f'assets/{N}/textures/item',exist_ok=True)
open(R+f'assets/{N}/textures/item/contact_wire.png','wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',len(px[0]),len(px),8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))
# a messenger wire in a curve, droppers and the two contact wires
qx=[[(0,0,0,0)]*16 for _ in range(16)]
for x in range(16):
    qx[2+round(5*(1-((x-7.5)/7.5)**2))][x]=(150,84,58,255)
for x in (3,7,12):
    for y in range(3+round(5*(1-((x-7.5)/7.5)**2)),12): qx[y][x]=(130,130,134,255)
for x in range(16): qx[12][x]=(232,146,104,255); qx[14][x]=(196,108,74,255)
raw=b''.join(b'\0'+bytes(v for p in row for v in p) for row in qx)
open(R+f'assets/{N}/textures/item/catenary_wire.png','wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',len(px[0]),len(px),8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))
# lights: a marker and a headlight, with a lens for each colour
colors=[("white",(244,248,255),"white","White","blanca","blanco"),("warm",(255,192,112),"yellow","Warm","cálida","cálido"),("orange",(255,122,30),"orange","Orange","naranja","naranja"),("red",(255,32,20),"red","Red","roja","rojo"),("green",(48,255,80),"green","Green","verde","verde"),("blue",(48,96,255),"blue","Blue","azul","azul"),("purple",(176,80,255),"purple","Purple","morada","morado")]
def png(path,n,f):
    raw=b''.join(b'\0'+bytes(v for x in range(n) for v in f(x,y)) for y in range(n))
    os.makedirs(os.path.dirname(path),exist_ok=True)
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',n,n,8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))
T=R+f'assets/{N}/textures/'
def lens(rgb,on):
    def f(x,y):
        d=min(1,math.hypot(x-7.5,y-7.5)/10.6); rib=0.9 if x%3==0 else 1
        if on: k=max(0,1-d*1.25)*.75; return tuple(round(min(255,(c+(255-c)*k)*(.94+.06*rib))) for c in rgb)+(255,)
        k=(.42-.16*d)*rib; return tuple(round(40+c*k) for c in rgb)+(255,)
    return f
png(T+'effect/halo.png',64,lambda x,y:(lambda g:(g,g,g,255))(round(255*max(0,1-math.hypot(x-31.5,y-31.5)/31.5)**2.4)))
def lens_el(a,b,lit):
    e={"from":a,"to":b,"faces":{d:{"texture":"#lens","uv":[0,0,16,16]} for d in ("north","south","east","west","up","down")}}
    if lit: e.update({"shade":False,"neoforge_data":{"block_light":15,"sky_light":15,"ambient_occlusion":False}})
    return e
lights={
 "marker_light":([el([5,5,14.5],[11,11,16],"#dark"),el([4.75,10.5,12],[11.25,11.25,14.5],"#dark"),el([2.5,7,14.5],[5,9,16],"#dark"),el([11,7,14.5],[13.5,9,16],"#dark")],[5.5,5.5,12.5],[10.5,10.5,14.5]),
 "headlight":([el([3.5,3.5,12.5],[12.5,12.5,16],"#dark"),el([3,3,9],[13,4.25,12.5],"#dark"),el([3,11.75,9],[13,13,12.5],"#dark"),el([3,4.25,9],[4.25,11.75,12.5],"#dark"),el([11.75,4.25,9],[13,11.75,12.5],"#dark"),
   el([.5,6.5,13],[3.5,9.5,16],"#dark"),el([12.5,6.5,13],[15.5,9.5,16],"#dark"),el([1,7,12.5],[2.5,9,13],"#dark"),el([13.5,7,12.5],[15,9,13],"#dark")],[4.25,4.25,9.75],[11.75,11.75,12.5]),
}
SKINS=('_empty','_burnt')
# what the model ends in for each bulb: a lit glass only with a good one
def lens_of(g,b): return {'none':'_empty','burnt':'_burnt'}.get(b,'_on' if g else '')
BULBS=('none','good','burnt')
rot={"north":{},"east":{"y":90},"south":{"y":180},"west":{"y":270},"up":{"x":270},"down":{"x":90}}
def bulbless(rgb,burnt):
    """The glass with no bulb behind it: darker, with the empty socket in the middle. A burnt one is black with soot inside."""
    off=lens(rgb,0)
    def f(x,y):
        d=math.hypot(x-7.5,y-7.5); r,g,b,a=off(x,y)
        if burnt:
            k=max(0,1-d/8.5)*.8+.15
            return tuple(round(c*(1-k)+s*k) for c,s in zip((r,g,b),(28,25,24)))+(255,)
        k=.55
        if 2.2<d<3.4: return (118,118,122,255)
        if d<=2.2: return (22,22,24,255)
        return tuple(round(c*k) for c in (r,g,b))+(255,)
    return f
for c,rgb,*_ in colors:
    for on in (0,1): png(T+f'block/lens_{c}'+('_on' if on else '')+'.png',16,lens(rgb,on))
    for skin in ('empty','burnt'): png(T+f'block/lens_{c}_{skin}.png',16,bulbless(rgb,skin=='burnt'))
for k,(e,a,b) in lights.items():
    for lit in (0,1): w(f'assets/{N}/models/block/{k}'+('_on' if lit else '')+'.json',{"parent":"minecraft:block/block","textures":{**tex,"particle":tex["dark"]},"elements":e+[lens_el(a,b,lit)]})
    for c,*_ in colors:
        for s_ in ('','_on'): w(f'assets/{N}/models/block/{k}_{c}{s_}.json',{"parent":f"{N}:block/{k}{s_}","textures":{"lens":f"{N}:block/lens_{c}{s_}"}})
        for s_ in SKINS: w(f'assets/{N}/models/block/{k}_{c}{s_}.json',{"parent":f"{N}:block/{k}","textures":{"lens":f"{N}:block/lens_{c}{s_}"}})
        w(f'assets/{N}/models/item/{k}_{c}.json',{"parent":f"{N}:block/{k}_{c}","textures":{"lens":f"{N}:block/lens_{c}_empty"},"display":{"gui":{"rotation":[20,145,0],"translation":[-1.5,1.5,0] if k=="marker_light" else [-1,.5,0],"scale":[1.1]*3 if k=="marker_light" else [.95]*3},"fixed":{"rotation":[0,180,0],"translation":[0,0,4]}}})
    w(f'assets/{N}/models/item/{k}.json',{"parent":f"{N}:item/{k}_white","overrides":[{"predicate":{f"{N}:color":i/10-.01},"model":f"{N}:item/{k}_{c[0]}"} for i,c in enumerate(colors) if i]})
    w(f'assets/{N}/blockstates/{k}.json',{"variants":{f"bulb={b},color={c[0]},facing={d},glow={g}":{"model":f"{N}:block/{k}_{c[0]}"+lens_of(g,b),**r} for b in BULBS for c in colors for d,r in rot.items() for g in (0,1,2)}})
    if k=='headlight':
        # the same in two parts, of which the one with the glass looks down
        head=[x for x in e if x['to'][2]<=12.5 and x['from'][2]<12]; hinge=4.5/16
        w(f'assets/{N}/models/block/{k}_base.json',{"parent":"minecraft:block/block","textures":{**tex,"particle":tex["dark"]},"elements":[x for x in e if x not in head]})
        for s_ in ('','_on'): w(f'assets/{N}/models/block/{k}_head{s_}.json',{"parent":"minecraft:block/block","textures":{**tex,"particle":tex["dark"]},"elements":head+[lens_el(a,b,bool(s_))]})
        for t in range(1,16):
            q=math.radians(t*3)
            for c,*_ in colors:
                for s_ in ('','_on',*SKINS): w(f'assets/{N}/models/block/{k}_{c}{s_}_{t}.json',{"loader":"neoforge:composite","textures":{"particle":tex["dark"]},"children":{"base":{"parent":f"{N}:block/{k}_base"},
                  "head":{"parent":f"{N}:block/{k}_head"+('_on' if s_=='_on' else ''),"textures":{"lens":f"{N}:block/lens_{c}{s_}"},"transform":{"origin":"center","translation":[0,-hinge*math.sin(q),hinge*(1-math.cos(q))],"rotation":{"x":-t*3}}}}})
        w(f'assets/{N}/blockstates/{k}.json',{"variants":{f"bulb={b},color={c[0]},facing={d},glow={g},tilt={t}":{"model":f"{N}:block/{k}_{c[0]}"+lens_of(g,b)+(f'_{t}' if t else ''),**r} for b in BULBS for c in colors for d,r in rot.items() for g in (0,1,2) for t in range(16)}})
    w(f'data/{N}/loot_table/blocks/{k}.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:{k}","functions":[{"function":"minecraft:copy_state","block":f"{N}:{k}","properties":["color"]}]}],"conditions":[{"condition":"minecraft:survives_explosion"}]},
      # a good bulb comes out with it, whether broken or taken with a wrench
      {"rolls":1,"entries":[{"type":"minecraft:item","name":"powergrid:light_bulb"}],"conditions":[{"condition":"minecraft:block_state_property","block":f"{N}:{k}","properties":{"bulb":"good"}},{"condition":"minecraft:survives_explosion"}]}]})
    for c,_,dye,*_ in colors:
        w(f'data/{N}/recipe/{k}_{c}.json',{"type":"minecraft:crafting_shapeless","category":"misc","group":f"{N}:{k}","ingredients":[{"item":f"{N}:{k}"},{"tag":f"c:dyes/{dye}"}],"result":{"id":f"{N}:{k}","count":1,"components":{"minecraft:block_state":{"color":c}}}})
# without the bulb: it is put in afterwards, by hand
rec('marker_light',["GG","SS"],{"G":"#c:glass_panes","S":"create:iron_sheet"},'marker_light',2)
rec('headlight',["SGS","S S"," W "],{"G":"#c:glass_panes","S":"create:iron_sheet","W":"powergrid:wire"},'headlight',1)
# the socket of the cable between carriages
sock=[el([3,3,14],[13,13,16],"#dark"),el([4.5,4.5,10],[11.5,5.75,14],"#metal"),el([4.5,10.25,10],[11.5,11.5,14],"#metal"),el([4.5,5.75,10],[5.75,10.25,14],"#metal"),el([10.25,5.75,10],[11.5,10.25,14],"#metal"),
 el([5.75,5.75,12],[10.25,10.25,14],"#dark"),el([4.5,11.5,9.5],[11.5,12.25,14],"#dark"),el([.5,6.5,13],[3,9.5,16],"#dark"),el([13,6.5,13],[15.5,9.5,16],"#dark"),el([1,7,12.5],[2.5,9,13],"#copper"),el([13.5,7,12.5],[15,9,13],"#copper")]
w(f'assets/{N}/models/block/jumper.json',{"parent":"minecraft:block/block","textures":{**tex,"particle":tex["dark"]},"elements":sock})
w(f'assets/{N}/models/item/jumper.json',{"parent":f"{N}:block/jumper","display":{"gui":{"rotation":[20,145,0],"translation":[-1.5,.5,0],"scale":[.95]*3},"fixed":{"rotation":[0,180,0],"translation":[0,0,4]}}})
w(f'assets/{N}/blockstates/jumper.json',{"variants":{f"facing={d}":{"model":f"{N}:block/jumper",**rot[d]} for d in ("north","east","south","west")}})
w(f'data/{N}/loot_table/blocks/jumper.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:jumper"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
rec('jumper',["SCS"," H "],{"S":"create:iron_sheet","C":"powergrid:copper_cord","H":"powergrid:heavy_wire_connector"},'jumper',2)
png(T+'block/hose.png',16,lambda x,y:(lambda g:(g,g,g+2,255))((30 if y%4 else 46)+(3 if (x*7+y*5)%11==0 else 0)))
w('data/minecraft/tags/block/mineable/pickaxe.json',{"values":[f"{N}:{k}" for k in [*models,"diamond_pantograph","cantilever",*lights,"jumper"]]})
hexa=lambda rgb:'#%02X%02X%02X'%rgb
w(f'assets/{N}/contraptionlights/light_colors/train_lights.json',{"values":[{"block":f"{N}:{k}","state":{"color":c[0]},"color":hexa(c[1])} for k in lights for c in colors]
  +[{"behavior":f"com.clau.catenary.client.Beam${c[0].capitalize()}","color":hexa(c[1])} for c in colors]})
for L_,names,texts in ((E_,{"marker_light":"Marker Light","headlight":"Train Headlight"},("Voltage:","Power:","Burnt out: click it with a new light bulb","No light bulb: click it with one")),(S_,{"marker_light":"Luz de posición","headlight":"Faro de tren"},("Tensión:","Consumo:","Fundida: haz clic con una bombilla nueva","Sin bombilla: haz clic con una"))):
    for t,v in zip(("voltage","power","burnt","no_bulb"),texts): L_[f"{N}.light.{t}"]=v
    for k,v in names.items():
        L_[f"block.{N}.{k}"]=v
        for c in colors: L_[f"block.{N}.{k}.{c[0]}"]=f"{c[3]} {v}" if L_ is E_ else f"{v} ({c[4 if k=='marker_light' else 5]})"
w('data/loconautics/data_maps/block/redstone_target.json',{"values":{**{f"{N}:{k}":{"kind":"analog"} for k in lights},f"{N}:pantograph":{"kind":"binary"}}})
for k,e,v in (("menu.redstone","Redstone Signal","Señal de redstone"),("menu.angle","Beam Angle","Ángulo del haz"),("menu.reach","Reach in Blocks","Alcance en bloques"),("menu.turn","Turn of the Arm","Giro del brazo"),("menu.maximum","Gauge Maximum","Máximo del indicador"),("menu.value","Value","Valor"),("menu.automatic","Auto","Auto"),
    ("link.title","What should it control?","¿Qué quieres controlar?"),("link.brightness","Brightness","Brillo"),("link.tilt","Tilt","Inclinación"),("link.done","Linked to %s: %s","Vinculado a %s: %s"),("link.controls","Controls: %s","Controla: %s"),
    ("pantograph.panel","Raised and lowered from a panel","Se sube y se baja desde un panel"),("light.panel_brightness","Panel, brightness:","Panel, brillo:"),("light.panel_tilt","Panel, tilt:","Panel, inclinación:")):
    E_[f"{N}.{k}"]=e; S_[f"{N}.{k}"]=v
for L_,t in ((E_,("Angle: %s° down","Redstone: signal sets the brightness","Redstone: signal turns it down","Redstone: high beam, signal lowers it","Redstone: ignored")),(S_,("Ángulo: %s° hacia abajo","Redstone: la señal da el brillo","Redstone: la señal la apaga","Redstone: largas; con señal, cortas","Redstone: sin efecto"))):
    for k,v in zip(("angle","signal.lights","signal.darkens","signal.lowers","signal.ignored"),t): L_[f"{N}.light.{k}"]=v
for L_,t in ((E_,("Carriage Jumper","Plugged into the next carriage","Not plugged in: couple the carriages")),(S_,("Manguera entre vagones","Conectada al otro vagón","Sin conectar: engancha los vagones"))):
    L_[f"block.{N}.jumper"],L_[f"{N}.jumper.plugged"],L_[f"{N}.jumper.loose"]=t
# the roof transformer, three blocks long. The model of one block stays for the ones placed before
def pngs(path,n,h,f):
    raw=b''.join(b'\0'+bytes(v for x in range(n) for v in f(x,y)) for y in range(h))
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',n,h,8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))
grey=lambda v:(v,v+2,v+6,255)
def speck(x,y,v,a=3): return grey(v+[0,a,0,-a,0,0,a,-a][(x*5+y*11+x*y)%8])
def side(x,y):
    if x in (0,15): return grey((150,142,134,128,120,104)[y%6])
    if y%6==0: return grey(128)
    if y%6==5: return grey(58)
    return grey((46,70,92,70)[x%4] if x not in (1,14) else 40)
pngs(T+'block/transformer_side.png',16,16,side)
pngs(T+'block/transformer_plate.png',16,16,lambda x,y:speck(x,y,132))
pngs(T+'block/transformer_dark.png',16,16,lambda x,y:speck(x,y,62))
def fan(turn):
    def f(x,y):
        y%=16
        if x>11 or y>11: return grey(62)
        if x in (0,11) or y in (0,11): return grey(122 if (x in (0,11) and y in (0,11)) else 98)
        dx,dy=x-5.5,y-5.5; d=math.hypot(dx,dy)
        if d>5.2: return grey(82)
        if d<1.5: return (196,150,70,255)
        a=(math.degrees(math.atan2(dy,dx))-turn-d*7)%90
        return grey(152) if a<20 else grey(112) if a<42 else grey(26)
    return f
pngs(T+'block/transformer_fan.png',16,16,fan(0))
pngs(T+'block/transformer_fan_on.png',16,64,lambda x,y:fan(y//16*22.5)(x,y))
w(f'assets/{N}/textures/block/transformer_fan_on.png.mcmeta',{"animation":{"frametime":1}})
def piece(a,b,t,skip=(),**faces):
    e=el(a,b,t)
    for d in skip: del e["faces"][d]
    for d,(tx,uv) in faces.items():
        if d in e["faces"]: e["faces"][d]={"texture":tx,"uv":uv}
    return e
def insulator(x,z,top):
    n=(top-11)/1.3; return [el([x+.75,10,z+.75],[x+2.25,top,z+2.25],"#insulator")]+[el([x,10.4+i*1.5,z],[x+3,11.1+i*1.5,z+3],"#insulator") for i in range(3 if top>12 else 1)]+[el([x+.9,top,z+.9],[x+2.1,top+2,z+2.1],"#copper")]
def trafo(part):
    z0,z1=(.5 if part=='front' else 0),(15.5 if part=='rear' else 16); inner=[d for d,p in (("north",("middle","rear")),("south",("front","middle"))) if part in p]
    s=("#side",[0,0,z1-z0,6]); fz={'front':4,'middle':2,'rear':0}[part]
    o=[piece([2,3,z0],[14,9,z1],"#under",inner,east=s,west=s,north=("#side",[2,0,14,6]),south=("#side",[2,0,14,6])),
       piece([1.5,9,0],[14.5,10,16],"#plate",inner),
       piece([2,10,fz],[14,11,fz+12],"#under",up=("#fan",[0,0,12,12]))]
    o+=[piece([x,0,1 if part=='front' else 0],[x+2,3,15 if part=='rear' else 16],"#under",inner) for x in (1.5,12.5)]
    if part=='front': o+=insulator(2,.5,14)+insulator(11,.5,14)
    if part=='rear': o+=insulator(2,12.5,11.5)+insulator(11,12.5,11.5)
    if part=='middle': o+=[x for c in (4,9) for x in (el([c,2,6.5],[c+3,3,9.5],"#insulator"),el([c+.75,0,7.25],[c+2.25,2,8.75],"#copper"))]
    return o
ttex={**tex,"particle":f"{N}:block/transformer_dark","side":f"{N}:block/transformer_side","plate":f"{N}:block/transformer_plate","under":f"{N}:block/transformer_dark","fan":f"{N}:block/transformer_fan"}
import copy
whole=[]
for i,p_ in enumerate(("front","middle","rear")):
    w(f'assets/{N}/models/block/roof_transformer_{p_}.json',{"parent":"minecraft:block/block","textures":ttex,"elements":trafo(p_)})
    w(f'assets/{N}/models/block/roof_transformer_{p_}_on.json',{"parent":f"{N}:block/roof_transformer_{p_}","textures":{"fan":f"{N}:block/transformer_fan_on"}})
    for e in copy.deepcopy(trafo(p_)):
        for q in ("from","to"): e[q][2]+=16*(i-1)
        whole.append(e)
w(f'assets/{N}/models/item/roof_transformer.json',{"parent":"minecraft:block/block","textures":ttex,"elements":whole,"display":{"gui":{"rotation":[30,225,0],"translation":[0,1,0],"scale":[.36]*3},"fixed":{"rotation":[0,90,0],"scale":[.33]*3},"ground":{"translation":[0,2,0],"scale":[.2]*3},
  "thirdperson_righthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[.25]*3},"firstperson_righthand":{"rotation":[0,45,0],"scale":[.25]*3},"firstperson_lefthand":{"rotation":[0,225,0],"scale":[.25]*3}}})
w(f'assets/{N}/blockstates/roof_transformer.json',{"variants":{f"facing={d},part={p_},spinning={str(on).lower()}":{"model":f"{N}:block/roof_transformer"+("" if p_=="single" else f"_{p_}"+("_on" if on else "")),**rot[d]} for d in ("north","east","south","west") for p_ in ("single","front","middle","rear") for on in (False,True)}})
w(f'data/{N}/loot_table/blocks/roof_transformer.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:roof_transformer"}],"conditions":[{"condition":"minecraft:survives_explosion"},
  {"condition":"minecraft:any_of","terms":[{"condition":"minecraft:block_state_property","block":f"{N}:roof_transformer","properties":{"part":p_}} for p_ in ("single","middle")]}]}]})
E_[f"{N}.transformer.no_room"]="It needs three free blocks in a row"; S_[f"{N}.transformer.no_room"]="Necesita tres bloques libres en línea"
w(f'assets/{N}/lang/en_us.json',E_)
for l in ("es_es","es_mx","es_ar"): w(f'assets/{N}/lang/{l}.json',S_)
# empty structure for the tests
def s(x): b=x.encode(); return struct.pack('>H',len(b))+b
def ints(name,v): return b'\x09'+s(name)+b'\x03'+struct.pack('>I',len(v))+b''.join(struct.pack('>i',i) for i in v)
def empty(size): return b'\x0a'+s('')+ints('size',size)+b'\x09'+s('entities')+b'\x0a'+struct.pack('>I',0)+b'\x09'+s('blocks')+b'\x0a'+struct.pack('>I',0)+b'\x09'+s('palette')+b'\x0a'+struct.pack('>I',1)+b'\x08'+s('Name')+s('minecraft:air')+b'\0'+b'\x03'+s('DataVersion')+struct.pack('>i',3955)+b'\0'
p='src/test/resources/data/powergrid_catenary/structure/'; os.makedirs(p,exist_ok=True)
for n,size in (('line',[46,10,9]),('curve',[48,10,48])): open(p+n+'.nbt','wb').write(gzip.compress(empty(size),mtime=0))

icons=["""
.......##.......
.#.....##.....#.
..#..........#..
.....######.....
....#......#....
...#..####..#...
...#.##..##.#...
##.#.######.#.##
...#.######.#...
....#.####.#....
.....#.##.#.....
.....######.....
................
.....######.....
......####......
................""","""
................
................
................
.....######.....
....#......#....
...#........#...
...#........#...
...#.#.##.#.#...
...#..#..#..#...
....#.#..#.#....
.....##..##.....
.....######.....
................
.....######.....
......####......
................""","""
................
..####..........
.######.........
.###..##..#.....
.###...#...##...
.###...#.....##.
.###..##........
.######..#......
..####....##....
............#...
.........#...#..
..........#.....
...........#....
............#...
................
................""","""
..............#.
.............##.
......##....##..
.....####..##...
....########....
.....####.#.....
......####......
......###.......
.....##.#.......
....##.##.......
...##..##.......
..##...##.......
.##..######.....
.#..########....
................
................""","""
................
................
................
................
................
.......##.......
.......##.......
....########....
.....######.....
.......##.......
................
.##############.
..##.......##...
....##..##......
.##############.
................""","""
.##############.
.......##.......
......#..#......
.....#....#.....
....#......#....
.....#....#.....
......#..#......
.......##.......
................
.......##.......
.....######.....
....########....
.......##.......
.......##.......
.##############.
................""","""
................
................
.##.............
.##...#.........
.##..##.........
.##.###########.
.##.###########.
.##..##.........
.##...#.........
.##.............
................
...........###..
..........#####.
...........###..
.........#######
................""","""
................
................
.##.............
.##......#......
.##......##.....
.###########....
.###########....
.##......##.....
.##......#.#....
.##.......#####.
..........#####.
................
...........###..
..........#####.
...........###..
.........#######""","""
................
................
.....######.....
....#......#....
...#..#..#..#...
..#...#..#...#..
..#...#..#...#..
..#...#..#...#..
..#...#..#...#..
..#...#..#...#..
..#...#..#...#..
...#..#..#..#...
....#......#....
.....######.....
................
................""","""
................
.##############.
.#............#.
.#.##########.#.
.#.#..........#.
.#.#..........#.
.#.#######....#.
.#.#..........#.
.#.#..........#.
.#.##########.#.
.#............#.
.##############.
.......##.......
.......##.......
.......##.......
.....######.....""","""
................
.##############.
.#............#.
.#.##########.#.
.#.#..........#.
.#.#.#....#...#.
.#.#######.#..#.
.#.#.....#..#.#.
.#.#....#....##.
.#.##########.#.
.#............#.
.##############.
.......##.......
.......##.......
.......##.......
.....######....."""
,"""
................
.....######.....
...##......##...
..#....##....#..
..#....##....#..
.#............#.
.#.....##.....#.
.#.....##.....#.
.#.....##.....#.
.#.....##.....#.
..#....##....#..
..#....##....#..
...##......##...
.....######.....
................
................"""
,"""
.......##.......
......####......
......#..#......
.....##..##.....
.....#.##.#.....
....##.##.##....
....#..##..#....
...##..##..##...
...#...##...#...
..##........##..
..#....##....#..
.##....##....##.
.#............#.
.##############.
................
................"""
,"""
.......##.......
......####......
.....######.....
....##.##.##....
.......##.......
.......##.......
.......##.......
.......##.......
.......##.......
.......##.......
.......##.......
.......##.......
.......##.......
.......##.......
.......##.......
................"""
,"""
..........#####.
...........####.
..........#####.
.........###.##.
........###...#.
.......###......
......###.......
.....###........
....###.........
....##..........
....##..........
....##..........
....##..........
....##..........
....##..........
................"""
,"""
.....######.....
...##......##...
..#.........##..
.#.........###..
.#........###.#.
#........###...#
#.......###....#
#......###.....#
#.....###......#
#....###.......#
.#..###.......#.
.#.###........#.
..###........#..
..##.......##...
...##......##...
.....######....."""]
icons=[g.strip("\n").split("\n") for g in icons]
assert all(len(g)==16 and all(len(r)==16 for r in g) for g in icons)
os.makedirs(R+f"assets/{N}/textures/gui",exist_ok=True)
raw=b"".join(b"\0"+b"".join(b"\xff"*4 if x//16<len(icons) and icons[x//16][y][x%16]=="#" else b"\0"*4 for x in range(256)) for y in range(16))
chunk=lambda t,d: struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d))
open(R+f"assets/{N}/textures/gui/icons.png","wb").write(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",256,16,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))

# third rail
TX={"metal":"minecraft:block/iron_block","dark":"minecraft:block/gray_concrete","insulator":"minecraft:block/white_terracotta","copper":"minecraft:block/copper_block","red":"minecraft:block/red_concrete","cast":"minecraft:block/anvil","wood":"minecraft:block/acacia_planks","green":"minecraft:block/weathered_copper","beam":"minecraft:block/polished_deepslate","particle":"minecraft:block/gray_concrete"}
third={"rail_post":[el([5,0,1],[11,4,7],"#dark"),el([4.5,4,.5],[11.5,4.6,7.5],"#metal"),el([6.5,4.6,2.5],[9.5,7,5.5],"#insulator"),el([7,7,3],[9,9,5],"#copper")],
 "third_rail_shoe":[el([0,14,2],[16,16,14],"#dark"),el([1.3,12.5,4.5],[14.7,14,11.5],"#insulator")]
   +[e for x in (1,13) for e in (el([x,7,3.5],[x+2,14,12.5],"#dark"),el([x,3,5.5],[x+2,7,12.5],"#dark"),el([x,0,7.5],[x+2,3,12.5],"#dark"))]
   +[el([4,5,4.5],[12,12.4,12],"#cast"),el([3.7,9.6,4.2],[12.3,10.8,12.1],"#metal"),el([6,6.4,4.2],[10,8.6,4.5],"#red"),
     el([6.5,10.5,12],[9.5,13.5,13],"#insulator"),el([7,11,13],[9,13,15],"#copper")]}
for k,e in third.items():
    w(f'assets/{N}/models/block/{k}.json',{"parent":"minecraft:block/block","textures":TX,"elements":e})
    w(f'assets/{N}/blockstates/{k}.json',{"variants":{f"facing={d}":({"model":f"{N}:block/{k}","y":y} if y else {"model":f"{N}:block/{k}"}) for d,y in (("north",0),("east",90),("south",180),("west",270))}})
SHOE=third["third_rail_shoe"]+[el([x,-3,8.5],[x+2,0,11.5],"#dark") for x in (1,13)]+[
   el([-9,-3.2,5],[25,0,7.6],"#beam"),el([-9.4,-4.2,4.2],[-4.4,1,8.4],"#cast"),el([20.4,-4.2,4.2],[25.4,1,8.4],"#cast"),
   el([-7.8,-2.4,3],[-6,-.6,4.2],"#metal"),el([22,-2.4,3],[23.8,-.6,4.2],"#metal"),el([-7,1,4.4],[23,2.2,5.6],"#red"),
   el([2.5,-4,3.6],[13.5,.8,5],"#dark"),el([3.5,-3.7,-.6],[12.5,.5,3.6],"#cast"),el([2.6,-.6,-1.6],[13.4,.8,1],"#green"),el([2.6,-3.2,-1.6],[13.4,-1.7,1],"#wood"),
   el([1.6,-7.5,-1.8],[3.4,-3.4,1],"#cast"),el([12.6,-7.5,-1.8],[14.4,-3.4,1],"#cast"),el([6.8,-7.4,-1.3],[9.2,-3.4,.9],"#red"),
   el([3,-9,-2.5],[13,-7.2,1.5],"#cast"),el([.6,-8.2,-2.5],[3,-6.6,1.5],"#cast"),el([13,-8.2,-2.5],[15.4,-6.6,1.5],"#cast"),el([3,-9.5,-2.3],[13,-9,1.3],"#metal")]
w(f'assets/{N}/models/item/third_rail_shoe.json',{"parent":"minecraft:block/block","textures":TX,"elements":SHOE,
   "display":{"gui":{"rotation":[20,155,0],"translation":[0,2,0],"scale":[.46,.46,.46]},"fixed":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[.4,.4,.4]},"ground":{"translation":[0,3,0],"scale":[.25,.25,.25]}}})
w(f'assets/{N}/models/item/third_rail.json',{"parent":"minecraft:block/block","textures":TX,"elements":[el([6,8.5,0],[10,11,16],"#metal"),el([7.2,6.5,0],[8.8,8.5,16],"#dark"),el([5,5.7,0],[11,6.5,16],"#dark")]
   +[el([6.2,1,z],[9.8,5.7,z+3.6],"#insulator") for z in (1.5,10.9)]+[el([4.5,0,z-.6],[11.5,1.2,z+4.2],"#dark") for z in (1.5,10.9)]})
w(f'data/{N}/loot_table/blocks/third_rail_shoe.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:third_rail_shoe"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
w(f'data/{N}/powergrid/wire_types/third_rail.json',{"resistancePerItem":0.00005,"itemsPerMeter":1.0,"maximumLength":0.0,"thermalMass":60.0,"maximumCurrent":2000.0,"texture":"minecraft:textures/block/iron_block.png","horizontalCoefficient":1.0,"verticalCoefficient":1.0,"wireThickness":0.125,"colorable":False,"cord":False,"insulated":False})
rec('third_rail',["III","BSB"],{"I":"#c:ingots/iron","S":"create:iron_sheet","B":"minecraft:brick"},'third_rail',12)
rec('third_rail_shoe',["HA","IS"],{"H":"powergrid:heavy_wire_connector","A":"create:andesite_alloy","I":"#c:ingots/iron","S":"create:iron_sheet"},'third_rail_shoe',1)
w('data/minecraft/tags/block/mineable/pickaxe.json',{"values":[f"{N}:{k}" for k in [*models,"diamond_pantograph","cantilever","dark_cantilever","rigid_catenary_mount",*lights,"jumper",*third]]})
w('data/loconautics/data_maps/block/redstone_target.json',{"values":{**{f"{N}:{k}":{"kind":"analog"} for k in lights},f"{N}:pantograph":{"kind":"binary"},f"{N}:diamond_pantograph":{"kind":"binary"},f"{N}:third_rail_shoe":{"kind":"binary"}}})
for k,e,v in (("voltage","Line Voltage","Tensión de línea"),("current","Line Current","Corriente de línea"),("power","Line Power","Potencia de línea")):
    E_["loconautics.gui.goggles.gauge_catenary_"+k]=e; S_["loconautics.gui.goggles.gauge_catenary_"+k]=v
for k,e,v in (("item.third_rail","Third Rail","Tercer raíl"),("entity.third_rail","Third Rail","Tercer raíl"),("block.rail_post","Third Rail Post","Poste del tercer raíl"),("block.third_rail_shoe","Third Rail Shoe","Patín de tercer raíl")):
    a,b=k.split('.'); E_[f"{a}.{N}.{b}"]=e; S_[f"{a}.{N}.{b}"]=v
for k,e,v in (("third_rail.help","Click beside a track, then farther along it","Haz clic al lado de una vía y luego más adelante"),("third_rail.next","Now click where it should end","Ahora haz clic donde quieras que acabe"),
  ("third_rail.cancelled","Cancelled","Cancelado"),("third_rail.summary","Rails: %s, gaps: %s","Raíles: %s, cortes: %s"),("third_rail.no_track","There is no track here","Aquí no hay ninguna vía"),
  ("third_rail.no_way","The track does not lead there without turning back","La vía no llega hasta ahí sin dar la vuelta"),("third_rail.too_long","Too far: 128 blocks at most","Demasiado lejos: 128 bloques como máximo"),
  ("third_rail.too_short","Too close","Demasiado cerca"),("third_rail.monorail","It does not fit beside a monorail","No cabe al lado de un monorraíl"),("third_rail.other_side","That post is on the other side of the track","Ese poste está al otro lado de la vía"),
  ("third_rail.no_room","Something is in the way at one of the ends","Hay algo en medio en uno de los extremos"),("third_rail.no_post","There is no room for a post at one of the ends","No cabe un poste en uno de los extremos"),
  ("third_rail.items","You need %s third rails","Necesitas %s de tercer raíl"),
  ("pantograph.colored","%s (%s)","%s (%s)"),
  ("shoe.raised","Shoe out","Patín sacado"),("shoe.lowered","Shoe retracted","Patín recogido"),("shoe.held","Redstone keeps the shoe retracted","La redstone mantiene recogido el patín"),
  ("shoe.signal_raises","With redstone signal: out","Con señal de redstone: sacado"),("shoe.signal_lowers","With redstone signal: retracted","Con señal de redstone: recogido"),("shoe.panel","Moved from a panel","Se mueve desde un panel")):
    E_[f"{N}.{k}"]=e; S_[f"{N}.{k}"]=v
# the iron catenary: black, and with dark arms to go with it
def raw_png(path,px):
    os.makedirs(os.path.dirname(path),exist_ok=True)
    raw=b''.join(b'\0'+bytes(v for p in row for v in p) for row in px)
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',len(px[0]),len(px),8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))
def speckle(shades): return [[shades[[0,1,0,2,0,1,3,2][(x*7+y*13+x*y*3)%8]]+(255,) for x in range(16)] for y in range(16)]
def wire_icon(mess,light,dark,dropper=(130,130,134)):
    icon=[[(0,0,0,0)]*16 for _ in range(16)]
    for x in range(16): icon[2+round(5*(1-((x-7.5)/7.5)**2))][x]=mess+(255,)
    for x in (3,7,12):
        for y in range(3+round(5*(1-((x-7.5)/7.5)**2)),12): icon[y][x]=dropper+(255,)
    for x in range(16): icon[12][x]=light+(255,); icon[14][x]=dark+(255,)
    return icon
CAT_TYPE=json.load(open(R+f'data/{N}/powergrid/wire_types/catenary_wire.json',encoding='utf8'))
raw_png(R+f'assets/{N}/textures/special/iron_catenary_wire.png',speckle([(34,34,37),(40,40,43),(47,47,51),(56,56,60)]))
raw_png(R+f'assets/{N}/textures/item/iron_catenary_wire.png',wire_icon((40,40,44),(132,134,140),(100,102,108),(150,152,158)))
# its contact wires and droppers are bare steel
raw_png(R+f'assets/{N}/textures/special/steel_contact_wire.png',speckle([(118,120,126),(126,128,134),(136,138,144),(148,150,156)]))
w(f'assets/{N}/models/item/iron_catenary_wire.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"{N}:item/iron_catenary_wire"}})
# iron conducts about six times worse than copper; with a copper alloy core it ends up about four times
w(f'data/{N}/powergrid/wire_types/iron_catenary_wire.json',{**CAT_TYPE,"resistancePerItem":0.0012,"maximumCurrent":400.0,"thermalMass":14.0,"texture":f"{N}:textures/special/iron_catenary_wire.png"})
rec('iron_catenary_wire',["SSS"," N ","SSS"],{"S":"create:iron_sheet","N":"#c:nuggets/iron"},'iron_catenary_wire',3)
# painted dark steel, but the porcelain insulators and the galvanised fittings keep their colour
dark_tex={**tex,"metal":"minecraft:block/gray_concrete","copper":"minecraft:block/iron_block","particle":"minecraft:block/gray_concrete"}
for r,h,t,s,e,k in arms:
    w(f'assets/{N}/models/block/dark_{k}.json',{"parent":"minecraft:block/block","loader":"neoforge:obj","model":f"{N}:models/block/{k}.obj","flip_v":False,"automatic_culling":False,"textures":dark_tex})
cant_item=json.load(open(R+f'assets/{N}/models/item/cantilever.json',encoding='utf8'))
w(f'assets/{N}/models/item/dark_cantilever.json',{**cant_item,"parent":f"{N}:block/dark_cantilever_2_3"})
cant_bs=json.load(open(R+f'assets/{N}/blockstates/cantilever.json',encoding='utf8'))
w(f'assets/{N}/blockstates/dark_cantilever.json',{"variants":{k:{**v,"model":v["model"].replace(f"{N}:block/",f"{N}:block/dark_")} for k,v in cant_bs["variants"].items()}})
w(f'data/{N}/loot_table/blocks/dark_cantilever.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:dark_cantilever"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
w(f'data/{N}/recipe/dark_cantilever.json',{"type":"minecraft:crafting_shapeless","category":"misc","ingredients":[{"item":f"{N}:cantilever"},{"tag":"c:dyes/black"}],"result":{"id":f"{N}:dark_cantilever","count":1}})
# rigid catenary for tunnels: an aluminium bar with the contact wire clamped under it, hung from mounts on the ceiling
raw_png(R+f'assets/{N}/textures/special/rigid_catenary.png',speckle([(28,28,30),(33,33,35),(38,38,41),(44,44,47)]))
icon=[[(0,0,0,0)]*16 for _ in range(16)]
# a black beam like a rail upside down, seen from the side: flange, web and head, polished underneath
for x in range(16):
    for y,c in ((5,(56,56,60)),(6,(40,40,44)),(7,(30,30,33)),(8,(30,30,33)),(9,(46,46,50)),(10,(38,38,42)),(11,(196,198,204))): icon[y][x]=c+(255,)
for x in (3,12):
    for y in range(1,5): icon[y][x]=(40,40,44,255)
raw_png(R+f'assets/{N}/textures/item/rigid_catenary.png',icon)
w(f'assets/{N}/models/item/rigid_catenary.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"{N}:item/rigid_catenary"}})
# hardly any sag, short spans, and much more metal than a wire: it carries a lot and heats slowly
w(f'data/{N}/powergrid/wire_types/rigid_catenary.json',{**CAT_TYPE,"resistancePerItem":0.0001,"itemsPerMeter":1.0,"maximumLength":12.0,"maximumCurrent":1500.0,"thermalMass":40.0,"horizontalCoefficient":1.00001,"verticalCoefficient":1.00001,"texture":f"{N}:textures/special/rigid_catenary.png"})
rec('rigid_catenary',["AAA","CCC"],{"A":"create:iron_sheet","C":f"{N}:contact_wire"},'rigid_catenary',3)
# like those of the Madrid metro: a dark tube from the roof to a beam across the track, an insulator, and a clamp round the bar
mount=[el([5,15,5],[11,16,11],"#dark"),el([7,11,7],[9,15,9],"#dark"),el([0,9.5,6.5],[16,11,9.5],"#dark"),
  el([6.5,8.5,6],[9.5,9.5,10],"#dark"),el([7,6,7],[9,8.5,9],"#insulator"),el([6,6.6,6],[10,7.2,10],"#insulator"),
  el([4,4.4,5],[12,5.4,11],"#dark"),el([4.6,2.6,5],[6,4.4,11],"#dark"),el([10,2.6,5],[11.4,4.4,11],"#dark")]
w(f'assets/{N}/models/block/rigid_catenary_mount.json',{"parent":"minecraft:block/block","textures":{**tex,"particle":tex["metal"]},"elements":mount})
w(f'assets/{N}/models/item/rigid_catenary_mount.json',{"parent":f"{N}:block/rigid_catenary_mount"})
w(f'assets/{N}/blockstates/rigid_catenary_mount.json',{"variants":{f"facing={d}":({"model":f"{N}:block/rigid_catenary_mount","y":y} if y else {"model":f"{N}:block/rigid_catenary_mount"}) for d,y in (("north",0),("east",90),("south",180),("west",270))}})
w(f'data/{N}/loot_table/blocks/rigid_catenary_mount.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:rigid_catenary_mount"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
rec('rigid_catenary_mount',["S","I","H"],{"S":"create:iron_sheet","I":"create:andesite_alloy","H":"powergrid:heavy_wire_connector"},'rigid_catenary_mount',2)
for k,e,v in (("item.iron_catenary_wire","Iron Catenary Wire","Cable de catenaria de hierro"),("block.dark_cantilever","Dark Catenary Cantilever","Ménsula de catenaria oscura"),
  ("item.rigid_catenary","Rigid Catenary","Catenaria rígida"),("block.rigid_catenary_mount","Rigid Catenary Mount","Soporte de catenaria rígida")):
    a,b=k.split('.'); E_[f"{a}.{N}.{b}"]=e; S_[f"{a}.{N}.{b}"]=v
w(f'assets/{N}/lang/en_us.json',E_)
for l in ("es_es","es_mx","es_ar"): w(f'assets/{N}/lang/{l}.json',S_)

# pantograph colours
DYES="white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split()
paint=lambda c: {"red":f"minecraft:block/{c}_concrete","particle":f"minecraft:block/{c}_concrete"}
# the diamond one stands on the same frame, with a hinge at the front and one at the back instead of the single arm's
dm=json.load(open(R+f'assets/{N}/models/block/pantograph.json',encoding='utf8'))
dm["elements"]=dm["elements"][:4]+[el([x,3.3,z-.9],[x+1.9,4.6,z+.9],"#red") for x in (2.3,11.8) for z in (3.2,12.8)]+dm["elements"][6:]
w(f'assets/{N}/models/block/diamond_pantograph.json',dm)
rec('diamond_pantograph',["CSC","I I","AHA"],{"C":"#minecraft:coals","S":"create:iron_sheet","I":"#c:ingots/iron","A":"create:andesite_alloy","H":"powergrid:heavy_wire_connector"},'diamond_pantograph',1)
for P in ("pantograph","diamond_pantograph"):
  for c in DYES:
    w(f'assets/{N}/models/block/{P}_{c}.json',{"parent":f"{N}:block/{P}","textures":paint(c)})
    w(f'assets/{N}/models/item/{P}_{c}.json',{"parent":f"{N}:block/{P}_{c}"})
    w(f'data/{N}/recipe/{P}_{c}.json',{"type":"minecraft:crafting_shapeless","category":"misc","group":f"{N}:{P}","ingredients":[{"item":f"{N}:{P}"},{"tag":f"c:dyes/{c}"}],"result":{"id":f"{N}:{P}","count":1,"components":{"minecraft:block_state":{"color":c}}}})
  w(f'assets/{N}/models/item/{P}.json',{"parent":f"{N}:item/{P}_white","overrides":[{"predicate":{f"{N}:color":i/16-.01},"model":f"{N}:item/{P}_{c}"} for i,c in enumerate(DYES) if i]})
  w(f'assets/{N}/blockstates/{P}.json',{"variants":{f"color={c},facing={d}":({"model":f"{N}:block/{P}_{c}","y":y} if y else {"model":f"{N}:block/{P}_{c}"}) for c in DYES for d,y in (("north",0),("east",90),("south",180),("west",270))}})
  w(f'data/{N}/loot_table/blocks/{P}.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:{P}","functions":[{"function":"minecraft:copy_state","block":f"{N}:{P}","properties":["color"]}]}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})

# signalling: a control cable, a light signal, the LEU and the two balises
def coil(base,stripe):
    px=[[(0,0,0,0)]*16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            d=math.hypot(x-7.5,y-7.5)
            if 4.2<d<7.2: px[y][x]=(stripe if (x+y)%5==0 else base)+(255,)
            elif 2.6<d<4.2 and x>7: px[y][x]=tuple(max(0,c-18) for c in base)+(255,)
    return px
raw_png(R+f'assets/{N}/textures/item/control_cable.png',coil((54,56,60),(70,160,90)))
w(f'assets/{N}/models/item/control_cable.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"{N}:item/control_cable"}})
# thin, and it burns at once if it is made to carry power
w(f'data/{N}/powergrid/wire_types/control_cable.json',{"resistancePerItem":0.05,"itemsPerMeter":0.5,"maximumLength":32.0,"thermalMass":0.3,"maximumCurrent":5.0,"texture":"powergrid:textures/special/insulated_wire.png","horizontalCoefficient":1.01,"verticalCoefficient":1.05,"wireThickness":0.045,"colorable":True,"cord":False,"insulated":True})
rec('control_cable',["KCK"],{"K":"minecraft:dried_kelp","C":"powergrid:insulated_copper_wire"},'control_cable',4)
# the lenses: round, with the rings of a Fresnel lens; dark glass when off, a bright lamp with a hot centre when lit
LAMPS={"red":(235,40,25),"yellow":(255,185,30),"green":(40,225,95)}
def lens_px(rgb,on):
    px=[]
    for y in range(16):
        row=[]
        for x in range(16):
            r=math.hypot(x-7.5,y-7.5)
            if r>7.6: row.append((0,0,0,0)); continue
            d=r/7.5; ring=1 if int(r)%2==0 else 0
            if on:
                k=max(0,1-d)**0.6; c=[min(255,int(v*(0.62+0.38*k)+(255-v)*k*k*0.85+ring*10)) for v in rgb]
            else:
                k=0.2+0.1*max(0,1-d)+0.05*ring; c=[int(v*k)+10 for v in rgb]
                if 2<=x<=4 and 3<=y<=5 and (x+y)%2==0: c=[min(255,v+60) for v in c]
            if r>6.6: c=[int(v*0.7) for v in c]
            row.append(tuple(c)+(255,))
        px.append(row)
    return px
for c,rgb in LAMPS.items():
    raw_png(R+f'assets/{N}/textures/block/signal_lamp_{c}.png',lens_px(rgb,False))
    raw_png(R+f'assets/{N}/textures/block/signal_lamp_{c}_on.png',lens_px(rgb,True))
# the halo around a lit lamp: black adds nothing, so it fades out to black
for c,rgb in LAMPS.items():
    glow=[]
    for y in range(32):
        row=[]
        for x in range(32):
            r=math.hypot(x-15.5,y-15.5)/15.5; k=max(0,1-r)**1.5*0.9
            row.append(tuple(int(v*k) for v in rgb)+(255,))
        glow.append(row)
    raw_png(R+f'assets/{N}/textures/block/signal_glow_{c}.png',glow)
import random
rnd=random.Random(7)
def plate(base,var,border=None,top=None,rivets=None):
    px=[]
    for y in range(16):
        row=[]
        for x in range(16):
            n=rnd.randint(-var,var); c=[max(0,min(255,v+n)) for v in base]
            if border and (x in (0,15) or y in (0,15)): c=list(border)
            if top and y==1 and 0<x<15: c=list(top)
            if rivets and (x,y) in ((2,2),(13,2),(2,13),(13,13)): c=list(rivets)
            if rivets and (x,y) in ((3,3),(14,3),(3,14),(14,14)): c=[max(0,v-12) for v in base]
            row.append(tuple(c)+(255,))
        px.append(row)
    return px
raw_png(R+f'assets/{N}/textures/block/signal_case.png',plate((44,46,50),4,(28,29,32),(62,64,68),(92,94,98)))
raw_png(R+f'assets/{N}/textures/block/signal_board.png',plate((24,25,27),3))
raw_png(R+f'assets/{N}/textures/block/signal_bracket.png',plate((146,149,152),9,(112,114,118)))
# a round bezel around each lens, with its edge catching the light
rim=[]
for y in range(16):
    row=[]
    for x in range(16):
        r=math.hypot(x-7.5,y-7.5)
        if r>7.8 or r<6.0: row.append((0,0,0,0))
        else:
            c=(78,80,85) if (r<6.8 and y<8) else (36,37,41) if r<6.8 else (52,54,58)
            row.append(c+(255,))
    rim.append(row)
raw_png(R+f'assets/{N}/textures/block/signal_rim.png',rim)
stex={**tex,"mast":"minecraft:block/gray_concrete","black":"minecraft:block/black_concrete","lr":f"{N}:block/signal_lamp_red","ly":f"{N}:block/signal_lamp_yellow","lg":f"{N}:block/signal_lamp_green","yellow":"minecraft:block/yellow_concrete","particle":"minecraft:block/gray_concrete"}
# the signal: a black board two blocks tall with a white edge, three cases one over the other, each with its round
# lens in a bezel and a hood; no mast, but two brackets that reach back to a girder of Create in the block behind
def face(a,b,t,front):
    e=el(a,b,t); e["faces"]["north"]={"texture":front,"uv":[0,0,16,16]}; return e
foot=[el([1,0,11],[15,32,12],"#board")]+[el(a,b,"#white") for a,b in (([1,0,10.8],[1.6,32,11]),([14.4,0,10.8],[15,32,11]),([1.6,0,10.8],[14.4,0.6,11]),([1.6,31.4,10.8],[14.4,32,11]))]
for y,lamp in ((1,"#lg"),(11,"#ly"),(21,"#lr")):
    b=y+2
    foot+=[face([3,y+0.2,6.2],[13,y+9.8,11],"#case","#case"),
        face([5,b,5.9],[11,b+6,6.05],lamp,lamp),face([4,b-1,5.6],[12,b+7,5.9],"#rim","#rim"),
        el([3.6,b+7,2.6],[12.4,b+7.6,5.6],"#board"),el([3.6,b+2.5,3.6],[4.2,b+7,5.6],"#board"),el([11.8,b+2.5,3.6],[12.4,b+7,5.6],"#board"),
        el([3.6,b+5,2.6],[4.2,b+7,3.6],"#board"),el([11.8,b+5,2.6],[12.4,b+7,3.6],"#board")]
foot+=[el([4,y,6.4],[12,y+0.4,10.8],"#board") for y in (10.8,20.8)]+[el([6,y,12],[10,y+3,19.5],"#bracket") for y in (5,24)]+\
  [el([3.5,y-1,19.4],[12.5,y+4,20],"#bracket") for y in (5,24)]+[el([x,y+0.5,19.2],[x+1,y+1.5,19.4],"#fin") for y in (5,24) for x in (4,11)]+\
  [el([3,1,12],[5.5,3.5,13.5],"#copper"),el([10.5,1,12],[13,3.5,13.5],"#copper"),el([1.5,1,7.5],[3,3.5,9.5],"#copper"),el([13,1,7.5],[14.5,3.5,9.5],"#copper")]
head=[]
# the LEU, a yellow box on a grey post; the junction box of a balise, a smaller one
leu=[el([4,0,4],[12,1.5,12],"#stone"),el([6.5,1.5,6.5],[9.5,9,9.5],"#fin"),el([5,1.5,5.5],[11,7.5,6.5],"#fin"),
  el([3,9,4.5],[13,14,11.5],"#yellow"),el([2.5,14,4],[13.5,15,12],"#yellow"),el([3,10,4.4],[13,10.5,4.5],"#fin")]+\
  [el([x,4.5,4.5],[x+2,6.5,5.5],"#copper") for x in (5.5,8.5)]+[el([7,2,4.5],[9,4,5.5],"#copper")]
def balise_box(top): return [el([5,0,5],[11,1,11],"#stone"),el([7,1,7],[9,8,9],"#fin"),el([5,8,5],[11,10.5,11],"#yellow"),el([4.5,10.5,4.5],[11.5,11,11.5],"#yellow")]+([el([7,3,9],[9,5,10.5],"#copper")] if top else [])
stex={**stex,"white":"minecraft:block/white_concrete","stone":"minecraft:block/smooth_stone","particle":"minecraft:block/black_concrete"}
stex={**stex,"board":f"{N}:block/signal_board","case":f"{N}:block/signal_case","rim":f"{N}:block/signal_rim","bracket":f"{N}:block/signal_bracket"}
w(f'assets/{N}/models/block/line_signal_head.json',{"textures":{"particle":"minecraft:block/black_concrete"},"elements":[]})
w(f'assets/{N}/blockstates/line_signal_head.json',{"variants":{f"facing={d},lit={l}":({"model":f"{N}:block/line_signal_head","y":y} if y else {"model":f"{N}:block/line_signal_head"}) for l in ("true","false") for d,y in (("north",0),("east",90),("south",180),("west",270))}})
w(f'data/{N}/loot_table/blocks/line_signal_head.json',{"type":"minecraft:block","pools":[]})
# in the hand, the whole signal at half size
w(f'assets/{N}/models/item/line_signal.json',{"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":stex,"elements":foot,
  "display":{"gui":{"rotation":[30,225,0],"translation":[0,-3,0],"scale":[0.36,0.36,0.36]},"ground":{"translation":[0,2,0],"scale":[0.2,0.2,0.2]},"fixed":{"scale":[0.4,0.4,0.4],"translation":[0,-4,0]},
  "thirdperson_righthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[0.3,0.3,0.3]},"firstperson_righthand":{"rotation":[0,45,0],"scale":[0.3,0.3,0.3],"translation":[0,-2,0]}}})
signal=foot
import copy
for asp,lit in (("off",None),("stop","#lr"),("caution","#ly"),("clear","#lg")):
    els=copy.deepcopy(foot)
    for e in els:
        if lit and e["faces"]["north"]["texture"]==lit and e["from"][2]==5.9:
            for f in e["faces"].values(): f["texture"]=lit+"_on"
            e["shade"]=False; e["neoforge_data"]={"block_light":15,"sky_light":15}
    w(f'assets/{N}/models/block/line_signal_{asp}.json',{"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":{**stex,"lr_on":f"{N}:block/signal_lamp_red_on","ly_on":f"{N}:block/signal_lamp_yellow_on","lg_on":f"{N}:block/signal_lamp_green_on"},"elements":els})
for k,e in (("line_signal",signal),("leu",leu),("fixed_balise",balise_box(False)),("switchable_balise",balise_box(True))):
    w(f'assets/{N}/models/block/{k}.json',{"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":stex,"elements":e})
    if k!="line_signal": w(f'assets/{N}/models/item/{k}.json',{"parent":f"{N}:block/{k}"})
    w(f'data/{N}/loot_table/blocks/{k}.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:{k}"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
    if k!="line_signal":
        w(f'assets/{N}/blockstates/{k}.json',{"variants":{f"facing={d}":({"model":f"{N}:block/{k}","y":y} if y else {"model":f"{N}:block/{k}"}) for d,y in (("north",0),("east",90),("south",180),("west",270))}})
w(f'assets/{N}/blockstates/line_signal.json',{"variants":{f"aspect={a},facing={d}":({"model":f"{N}:block/line_signal_{a}","y":y} if y else {"model":f"{N}:block/line_signal_{a}"}) for a in ("off","stop","caution","clear") for d,y in (("north",0),("east",90),("south",180),("west",270))}})
rec('line_signal',["SRS","SYS","SGS"],{"S":"create:iron_sheet","R":"minecraft:red_stained_glass","Y":"minecraft:yellow_stained_glass","G":"minecraft:lime_stained_glass"},'line_signal',1)
rec('leu',["SSS","ECE","SSS"],{"S":"create:iron_sheet","E":"create:electron_tube","C":"minecraft:comparator"},'leu',1)
rec('fixed_balise',["SYS"," C "],{"S":"create:iron_sheet","Y":"#c:dyes/yellow","C":"create:copper_sheet"},'fixed_balise',2)
w(f'data/{N}/recipe/switchable_balise.json',{"type":"minecraft:crafting_shapeless","category":"misc","ingredients":[{"item":f"{N}:fixed_balise"},{"item":"create:electron_tube"}],"result":{"id":f"{N}:switchable_balise","count":1}})
w('data/minecraft/tags/block/mineable/pickaxe.json',{"values":[f"{N}:{k}" for k in [*models,"diamond_pantograph","cantilever","dark_cantilever","rigid_catenary_mount",*lights,"jumper",*third,"line_signal","line_signal_head","leu","fixed_balise","switchable_balise","speed_sign","dynamic_speed_sign","point_machine","route_indicator","balise_antenna","evc","dmi"]]})
for k,e,v in (
  ("item.control_cable","Control Cable","Cable de control"),("block.line_signal","Light Signal","Señal luminosa"),
  ("block.leu","Lineside Electronic Unit (LEU)","LEU (unidad electrónica de vía)"),("block.fixed_balise","Fixed Balise","Baliza fija"),("block.switchable_balise","Switchable Balise","Baliza conmutable"),
  ("control.only_cable","Only a control cable goes on this terminal","En este borne solo va cable de control"),
  ("control.not_power","A control cable only goes on a control terminal","El cable de control solo va en un borne de control"),
  ("menu.channel","Channel","Canal"),("menu.channel_in","Input channel","Canal de entrada"),("menu.channel_out","Output channel","Canal de salida"),
  ("menu.message","Message","Mensaje"),("menu.speed","Speed","Velocidad"),
  ("signal.aspect.off","Dark: no power","Apagada: sin corriente"),("signal.aspect.stop","Stop","Parada"),
  ("signal.aspect.caution","Caution: next signal at stop","Anuncio de parada"),("signal.aspect.clear","Line clear","Vía libre"),
  ("signal.voltage","Voltage","Tensión"),("signal.no_power","Not enough power","Le falta corriente"),
  ("signal.no_track","Not aimed at a track","No apunta a ninguna vía"),("block.line_signal_head","Light Signal","Señal luminosa"),
  ("signal.block_free","Block of track: free","Cantón: libre"),("signal.block_taken","Block of track: taken","Cantón: ocupado"),
  ("signal.ahead","Signal ahead: %s","Señal siguiente: %s"),("signal.ahead_none","No cable to a signal ahead","Sin cable a una señal siguiente"),
  ("signal.channel","Channel %s","Canal %s"),("signal.same_channel","It reads and writes on the same channel","Lee y escribe en el mismo canal"),
  ("signal.no_cable","No control cable","Sin cable de control"),("signal.reads","Reads: %s (channel %s)","Lee: %s (canal %s)"),
  ("signal.sends","Sends: %s (channel %s)","Envía: %s (canal %s)"),
  ("telegram.default","Default message: stop","Telegrama por defecto: parada"),("telegram.stop","End of authority: stop here","Fin de autorización: parada aquí"),
  ("telegram.caution","Authority to the next signal, stopping there","Autorización hasta la siguiente señal, con parada en ella"),
  ("telegram.clear","Authority beyond the next signal","Autorización más allá de la siguiente señal"),
  ("telegram.speed","Speed limit: %s","Límite de velocidad: %s"),("telegram.etcs_start","Start of ETCS level 1","Inicio de ETCS nivel 1"),("telegram.etcs_end","End of ETCS","Fin de ETCS"),
  ("balise.fixed.speed","Speed limit","Límite de velocidad"),("balise.fixed.etcs_start","Start of ETCS","Inicio de ETCS"),("balise.fixed.etcs_end","End of ETCS","Fin de ETCS"),
  ("balise.no_track","Not aimed at a track","No apunta a ninguna vía"),("balise.no_cable","No control cable: default message","Sin cable de control: telegrama por defecto"),
  ("balise.no_leu","No working LEU on the cable","No hay una LEU funcionando en el cable"),("balise.channel","Channel %s","Canal %s")):
    a,b=k.split('.',1)
    key=f"{a}.{N}.{b}" if a in ("item","block") else f"{N}.{k}"
    E_[key]=e; S_[key]=v

# ---- 0.15.0: speed signs, switches and the equipment of the trains
def disc(fill,ring,ringw=1.7,edge=None):
    px=[]
    for y in range(16):
        row=[]
        for x in range(16):
            r=math.hypot(x-7.5,y-7.5)
            if r>7.9: row.append((0,0,0,0))
            elif r>7.9-ringw: row.append(ring+(255,))
            else: row.append(fill+(255,))
        px.append(row)
    return px
# a white board with a black line round it, as the speed boards of the railways
sface=[[((24,24,26) if x in (2,13) and 2<=y<=13 or y in (2,13) and 2<=x<=13 else (236,236,230))+(255,) for x in range(16)] for y in range(16)]
raw_png(R+f'assets/{N}/textures/block/speed_sign_face.png',sface)
screen=[]
for y in range(16):
    row=[]
    for x in range(16):
        if x in (0,15) or y in (0,15): c=(40,41,45)
        elif x%2==1 and y%2==1: c=(22,23,26)
        else: c=(12,12,14)
        row.append(c+(255,))
    screen.append(row)
raw_png(R+f'assets/{N}/textures/block/led_screen.png',screen)
dmi_px=[]
for y in range(16):
    row=[]
    for x in range(16):
        c=(34,36,40) if x in (0,15) or y in (0,15) else (14,18,28) if 0<y<15 else (34,36,40)
        row.append(c+(255,))
    dmi_px.append(row)
raw_png(R+f'assets/{N}/textures/block/dmi_screen.png',dmi_px)
evc_px=plate((70,74,80),4,(40,42,46),(96,100,106),(120,122,126))
for x,y,c in ((3,4,(60,220,80)),(5,4,(240,180,40)),(7,4,(230,50,40))): evc_px[y][x]=c+(255,)
for y in range(8,13):
    for x in range(3,13): evc_px[y][x]=((30,32,36) if (x+y)%3 else (50,52,56))+(255,)
raw_png(R+f'assets/{N}/textures/block/evc_front.png',evc_px)
raw_png(R+f'assets/{N}/textures/block/point_machine_case.png',plate((92,96,88),5,(58,60,56),(120,124,116),(140,142,136)))
btex={**stex,"face":f"{N}:block/speed_sign_face","screen":f"{N}:block/led_screen","dmi":f"{N}:block/dmi_screen","evc":f"{N}:block/evc_front",
  "machine":f"{N}:block/point_machine_case","dot":"minecraft:block/white_concrete","particle":f"{N}:block/signal_case"}
def brackets(): return [el([6,y,9.5],[10,y+2.5,20],"#bracket") for y in (3,10.5)]+[el([4,y-0.5,19.4],[12,y+3,20],"#bracket") for y in (3,10.5)]
# every board sits in a case: a box with a frame round the face and a hood over it against the sun
def housing(): return [el([1,1,6],[2,14,8],"#case"),el([14,1,6],[15,14,8],"#case"),el([2,1,6.5],[14,2,8],"#case"),
    el([0.5,14,5],[15.5,15.5,8],"#case"),el([1,1,8.5],[15,15,11],"#case")]
fixed_sign=[face([1,1,8],[15,15,8.5],"#case","#face")]+housing()+brackets()
board=[face([1,1,8],[15,15,8.5],"#case","#screen")]+housing()+brackets()+\
  [el([2,1.5,10.5],[4,3.5,11.5],"#copper"),el([12,1.5,10.5],[14,3.5,11.5],"#copper")]
def dots(route):
    pts=[]
    if route=="straight": pts=[(8,3+2*i) for i in range(6)]
    elif route in ("left","right"):
        # straight up from the bottom, then slanting; the left is the +x side, as the driver who faces the board sees it
        sx=1 if route=="left" else -1
        pts=[(8,3),(8,5)]+[(8+sx*1.2*i,5+1.6*i) for i in range(1,5)]+[(8+sx*5.2,12)]
    out=[]
    for x,y in pts:
        e=el([x-0.75,y-0.75,7.85],[x+0.75,y+0.75,8.0],"#dot"); e["shade"]=False; e["neoforge_data"]={"block_light":15,"sky_light":15}
        out.append(e)
    return out
machine=[el([1,0,3],[15,6,13],"#machine"),el([0.5,6,2.5],[15.5,7,13.5],"#bracket"),el([7,1.5,0],[9,3,3],"#bracket"),el([6,1,0],[10,3.5,0.6],"#bracket"),
  el([3,7,4],[5,9,6],"#copper"),el([11,7,4],[13,9,6],"#copper"),el([7,7,4],[9,9,6],"#copper"),el([2,1,2.8],[5,4,3],"#yellow"),el([11,1,2.8],[14,4,3],"#yellow")]
antenna=[el([2,12,2],[14,13,14],"#black"),el([3,13,3],[13,14.5,13],"#case"),el([5,14.5,5],[11,16,11],"#bracket")]
evc=[face([2,0,4],[14,12,14],"#case","#evc"),el([2.5,12,4.5],[13.5,12.5,13.5],"#bracket")]
# the cab screen lies low and slanted on the desk, so that it does not hide the line ahead
dmi_plate=el([1,3.8,1.5],[15,4.8,15.5],"#case"); dmi_plate["faces"]["up"]={"texture":"#dmi","uv":[0,0,16,16]}
dmi_plate["rotation"]={"origin":[8,4.3,8.5],"axis":"x","angle":-22.5}
# a wedge no higher than half a block: a foot, steps kept under the slope, and the slanted screen
dmi=[el([1,0,1.5],[15,1,15.5],"#case"),el([1.5,1,6],[14.5,2.5,15.5],"#case"),el([1.5,2.5,10],[14.5,4,15.5],"#case"),el([1.5,4,13.5],[14.5,5.5,15.5],"#case"),dmi_plate]
def lifted(elements,dy):
    out=json.loads(json.dumps(elements))
    for e in out:
        e["from"][1]+=dy; e["to"][1]+=dy
        if "rotation" in e: e["rotation"]["origin"][1]+=dy
    return out
w(f'assets/{N}/models/block/dmi_top.json',{"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":btex,"elements":lifted(dmi,8)})
blocks15={"speed_sign":fixed_sign,"dynamic_speed_sign":board,"point_machine":machine,"balise_antenna":antenna,"evc":evc,"dmi":dmi}
for k,e in blocks15.items():
    w(f'assets/{N}/models/block/{k}.json',{"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":btex,"elements":e})
    w(f'assets/{N}/models/item/{k}.json',{"parent":f"{N}:block/{k}"})
    if k=="dmi": continue
    w(f'assets/{N}/blockstates/{k}.json',{"variants":{f"facing={d}":({"model":f"{N}:block/{k}","y":y} if y else {"model":f"{N}:block/{k}"}) for d,y in (("north",0),("east",90),("south",180),("west",270))}})
for r in ("off","straight","left","right"):
    w(f'assets/{N}/models/block/route_indicator_{r}.json',{"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":btex,"elements":board+dots(r)})
w(f'assets/{N}/models/item/route_indicator.json',{"parent":f"{N}:block/route_indicator_left"})
w(f'assets/{N}/blockstates/route_indicator.json',{"variants":{f"facing={d},route={r}":({"model":f"{N}:block/route_indicator_{r}","y":y} if y else {"model":f"{N}:block/route_indicator_{r}"}) for r in ("off","straight","left","right") for d,y in (("north",0),("east",90),("south",180),("west",270))}})
w(f'assets/{N}/blockstates/dmi.json',{"variants":{f"facing={d},half={h}":({"model":f"{N}:block/dmi"+("_top" if h=="top" else ""),"y":y} if y else {"model":f"{N}:block/dmi"+("_top" if h=="top" else "")}) for h in ("bottom","top") for d,y in (("north",0),("east",90),("south",180),("west",270))}})
for k in [*blocks15,"route_indicator"]:
    w(f'data/{N}/loot_table/blocks/{k}.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"{N}:{k}"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
# the linker: an iron sheet with a tube on top, drawn as an item
lk=[[(0,0,0,0)]*16 for _ in range(16)]
for i in range(3,13):
    for d in (0,1):
        x,y=i+d,15-i
        if 0<=x<16: lk[y][x]=(150,154,158,255)
for x,y in ((12,2),(13,2),(12,3),(13,3),(11,3),(14,2),(13,1),(12,1)): lk[y][x]=(250,200,60,255)
for x,y in ((3,13),(4,13),(3,12),(2,13),(3,14)): lk[y][x]=(70,74,80,255)
raw_png(R+f'assets/{N}/textures/item/signal_linker.png',lk)
w(f'assets/{N}/models/item/signal_linker.json',{"parent":"minecraft:item/handheld","textures":{"layer0":f"{N}:item/signal_linker"}})
rec('speed_sign',["R","W","S"],{"R":"#c:dyes/red","W":"minecraft:white_concrete","S":"create:iron_sheet"},'speed_sign',2)
rec('dynamic_speed_sign',["SGS","SES","SRS"],{"S":"create:iron_sheet","G":"minecraft:black_stained_glass_pane","E":"create:electron_tube","R":"minecraft:redstone"},'dynamic_speed_sign',1)
rec('route_indicator',["SGS","SDS"],{"S":"create:iron_sheet","G":"minecraft:black_stained_glass_pane","D":"minecraft:glowstone_dust"},'route_indicator',1)
rec('point_machine',["SPS","SES"],{"S":"create:iron_sheet","P":"minecraft:piston","E":"create:electron_tube"},'point_machine',1)
rec('signal_linker',[" E","S "],{"E":"create:electron_tube","S":"create:iron_sheet"},'signal_linker',1)
rec('balise_antenna',["SES","CCC"],{"S":"create:iron_sheet","E":"create:electron_tube","C":"create:copper_sheet"},'balise_antenna',1)
rec('evc',["SES","EPE","SSS"],{"S":"create:iron_sheet","E":"create:electron_tube","P":"create:precision_mechanism"},'evc',1)
rec('dmi',["SGS","SES"],{"S":"create:iron_sheet","G":"minecraft:glass_pane","E":"create:electron_tube"},'dmi',1)
for k,e,v in (
  ("block.speed_sign","Speed Sign","Señal de velocidad"),("block.dynamic_speed_sign","Dynamic Speed Sign","Señal de velocidad dinámica"),
  ("block.point_machine","Switch Machine","Motor de agujas"),("block.route_indicator","Route Indicator","Indicador de dirección"),
  ("block.balise_antenna","Balise Antenna","Antena de balizas"),("block.evc","EVC (on-board computer)","EVC (ordenador de a bordo)"),
  ("block.dmi","DMI (cab display)","DMI (pantalla de cabina)"),("item.signal_linker","Signal Linker","Vinculador de señalización"),
  ("configuration.title","Create: Power Grid Catenary","Create: Power Grid Catenary"),
  ("configuration.speedUnit","Speed unit","Unidad de velocidad"),
  ("configuration.speedUnit.tooltip","How speeds are shown on signs, cab screens and menus","Cómo se ven las velocidades en señales, pantallas de cabina y menús"),
  ("unit.kmh","km/h","km/h"),("unit.mph","mph","mph"),("unit.blocks_per_second","blocks per second","bloques por segundo"),
  ("linker.first","Linking %s: now click the other block","Vinculando %s: ahora haz clic en el otro bloque"),
  ("linker.forgot","Linking cancelled","Vinculación cancelada"),("linker.gone","The first block is not there any more","El primer bloque ya no está"),
  ("linker.too_far","Too far apart: %s blocks at most","Demasiado lejos: como mucho %s bloques"),
  ("linker.no_match","%s and %s cannot be linked","%s y %s no se pueden vincular"),
  ("linker.joined","Linked: %s and %s","Vinculados: %s y %s"),("linker.parted","Unlinked: %s and %s","Desvinculados: %s y %s"),
  ("menu.balise_mode","Mode","Modo"),("balise.mode.inform","Inform the driver","Informar al maquinista"),("balise.mode.act","Act on the train","Actuar sobre el tren"),
  ("balise.linked_sign","Takes its speed from a linked sign","Toma la velocidad de una señal vinculada"),
  ("balise.lost_sign","The linked sign is not there any more","La señal vinculada ya no está"),
  ("telegram.informs"," (informative)"," (informativo)"),
  ("menu.speed_high","Normal speed","Velocidad normal"),("menu.speed_low","Reduced speed","Velocidad reducida"),
  ("sign.limit","Speed: %s","Velocidad: %s"),("sign.unlinked","Linked to nothing: always the normal speed","Sin vincular: siempre la velocidad normal"),
  ("sign.reduced","Reduced: something it is linked to asks for it (%s linked)","Reducida: lo pide algo vinculado (%s vinculados)"),
  ("sign.normal","Normal speed (%s linked)","Velocidad normal (%s vinculados)"),
  ("menu.points","Position","Posición"),("points.normal","Normal","Normal"),("points.reverse","Reverse","Invertida"),
  ("points.no_fork","Not aimed at a track next to a fork","No apunta a una vía junto a un desvío"),
  ("points.set","Set: %s","Posición: %s"),("points.throwing","Moving: %s","Moviéndose: %s"),
  ("points.locked","Locked: a train is over the switch","Enclavado: hay un tren sobre el desvío"),
  ("points.waiting","Waiting to move","Esperando para moverse"),("points.unlinked","Not linked to a switch machine","Sin vincular a un motor de agujas"),
  ("points.shows","Shows: %s","Muestra: %s"),
  ("route.off","dark","apagado"),("route.straight","straight on","recto"),("route.left","to the left","a la izquierda"),("route.right","to the right","a la derecha"),
  ("onboard.no_evc","Not linked to an EVC","Sin vincular a un EVC"),("onboard.antenna_linked","Linked to an EVC","Vinculada a un EVC"),
  ("dmi.no_evc","NO EVC","SIN EVC"),("menu.evc_switch","Isolation switch","Aislamiento"),
  ("evc.switch.in_service","In service","En servicio"),("evc.switch.isolated","Isolated","Aislado"),
  ("evc.mode.is","Isolated (IS)","Aislado (IS)"),("evc.mode.un","Line without ETCS (UN)","Línea sin ETCS (UN)"),
  ("evc.mode.fs","Full supervision (FS)","Supervisión total (FS)"),("evc.mode.tr","Tripped (TR): braking to a stop","Disparo (TR): frenando hasta parar"),
  ("evc.speed","Speed: %s","Velocidad: %s"),("evc.permitted","Permitted: %s","Permitida: %s"),("evc.no_limit","No limit","Sin límite"),
  ("evc.last","Last balise: %s","Última baliza: %s"),("evc.braking","Braking (redstone output on)","Frenando (salida de redstone activa)")):
    a,b=k.split('.',1)
    key=f"{a}.{N}.{b}" if a in ("item","block") else f"{N}.{k}"
    E_[key]=e; S_[key]=v
w(f'assets/{N}/lang/en_us.json',E_)
for l in ("es_es","es_mx","es_ar"): w(f'assets/{N}/lang/{l}.json',S_)

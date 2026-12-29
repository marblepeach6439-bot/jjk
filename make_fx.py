from PIL import Image, ImageDraw
import math, random, json, zipfile, io
random.seed(7)
N=64
def canvas(h=N): return Image.new('RGBA',(N,h))

def swirl(col):
    im=canvas(); d=ImageDraw.Draw(im)
    for _ in range(70):
        r=random.uniform(12,31); a=random.uniform(0,360); light=random.random()
        c=tuple(int(v+(255-v)*light*.7) for v in col)+(random.randint(110,255),)
        d.arc((32-r,32-r,32+r,32+r),a,a+random.uniform(30,110),fill=c,width=1)
    return im

def flame():
    im=canvas()
    for y in range(N):
        t=y/N
        half=8+18*t**1.5 if t<.92 else 26
        half*=min(1,.3+t*2.2)
        for x in range(N):
            dist=abs(x-32+math.sin(y*.35)*3)/half + random.uniform(-.22,.22)
            if dist<.35: c=(255,245,150,255)
            elif dist<.65: c=(255,195,30,255)
            elif dist<1: c=(255,105,10,255) if t>.25 else (225,55,20,255)
            else: continue
            im.putpixel((x,y),c)
    return im

def crystal():
    im=canvas(); d=ImageDraw.Draw(im)
    d.polygon([(32,0),(44,16),(41,63),(23,63),(20,16)],fill=(130,210,255,255))
    d.polygon([(32,0),(20,16),(23,63),(30,63),(30,18)],fill=(190,235,255,255))
    d.polygon([(32,0),(44,16),(32,19),(20,16)],fill=(235,250,255,255))
    d.line([(30,18),(30,63)],fill=(255,255,255,255),width=2)
    d.line([(44,16),(41,63)],fill=(70,140,220,255),width=2)
    return im

def streak():
    im=canvas()
    for y in range(N):
        w=int(7*math.sin(math.pi*(y+.5)/N))
        for x in range(32-w,33+w):
            edge=abs(x-32)/(w+1)
            im.putpixel((x,y),(int(255-120*edge),int(255-50*edge),255,255))
    return im

def rift():
    im=canvas(); d=ImageDraw.Draw(im)
    pts=[]
    for i in range(32):
        a=i*math.pi/16
        r=31 if i%8==0 else random.uniform(13,22)
        pts.append((32+math.cos(a)*r,32+math.sin(a)*r))
    d.polygon(pts,fill=(35,8,70,255))
    d.line(pts+[pts[0]],fill=(150,70,255,255),width=3)
    d.line(pts+[pts[0]],fill=(215,180,255,255),width=1)
    for _ in range(40):
        im.putpixel((random.randint(22,42),random.randint(22,42)),(120,60,210,255))
    return im

def dagger():
    im=canvas(); d=ImageDraw.Draw(im)
    d.polygon([(32,0),(39,14),(36,42),(28,42),(25,14)],fill=(175,110,255,255))
    d.line([(32,3),(32,40)],fill=(240,225,255,255),width=2)
    d.rectangle((21,42,43,47),fill=(90,30,160,255))
    d.rectangle((29,48,35,62),fill=(60,20,100,255))
    return im

def thorn():
    im=canvas(); d=ImageDraw.Draw(im)
    d.polygon([(36,0),(40,26),(42,63),(22,63),(27,30)],fill=(120,10,25,255))
    d.polygon([(36,0),(33,30),(32,63),(22,63),(27,30)],fill=(190,30,45,255))
    d.polygon([(27,36),(12,24),(28,48)],fill=(150,15,30,255))
    d.polygon([(40,30),(53,16),(41,42)],fill=(150,15,30,255))
    return im

def coin():
    im=canvas(); d=ImageDraw.Draw(im)
    d.ellipse((6,6,57,57),fill=(190,130,20,255))
    d.ellipse((10,10,53,53),fill=(255,205,60,255))
    d.polygon([(32,17),(44,32),(32,47),(20,32)],fill=(40,195,100,255))
    d.line([(20,18),(28,13)],fill=(255,250,200,255),width=3)
    return im

def orb():
    im=canvas(); d=ImageDraw.Draw(im)
    for r,c in [(31,(200,45,10,150)),(25,(255,105,10,255)),(18,(255,190,30,255)),(10,(255,248,170,255))]:
        d.ellipse((32-r,32-r,32+r,32+r),fill=c)
    return im

def item(kind):
    im=canvas(); d=ImageDraw.Draw(im); k=(35,30,45,255)
    if kind=='energy_bottle':
        d.rectangle((25,3,38,16),fill=(150,110,70,255),outline=k,width=2)
        d.ellipse((12,14,51,61),fill=(170,215,235,255),outline=k,width=3)
        d.chord((16,22,47,57),0,180,fill=(60,235,180,255))
        d.line((20,28,25,21),fill=(255,255,255,255),width=3)
    elif kind=='upgrader':
        d.ellipse((3,3,60,60),fill=(60,35,100,255),outline=(255,215,90,255),width=3)
        d.polygon([(32,10),(50,32),(40,32),(40,52),(24,52),(24,32),(14,32)],fill=(255,205,60,255),outline=k)
    elif kind=='trader':
        d.arc((6,6,57,57),200,20,fill=(80,235,225,255),width=8)
        d.arc((6,6,57,57),20,200,fill=(195,110,245,255),width=8)
        d.polygon([(44,26),(63,26),(54,42)],fill=(80,235,225,255))
        d.polygon([(0,38),(19,38),(9,22)],fill=(195,110,245,255))
        d.polygon([(32,20),(43,32),(32,44),(21,32)],fill=(255,255,255,255),outline=k)
    elif kind=='fragment':
        d.polygon([(36,5),(52,28),(30,58),(12,42),(24,32)],fill=(140,190,210,255),outline=k)
        d.line((36,12,28,46),fill=(235,250,255,255),width=3)
    else:
        d.rectangle((24,6,39,18),outline=k,width=4)
        d.rectangle((5,16,58,54),fill=(130,90,55,255),outline=k,width=3)
        d.rectangle((28,24,35,46),fill=(240,240,240,255)); d.rectangle((21,32,42,38),fill=(240,240,240,255))
    return im

ITEMS={k:item(k) for k in ['energy_bottle','upgrader','trader','fragment','repair_kit']}
tex={**ITEMS,'dagger':dagger(),'thorn':thorn(),'coin':coin(),'orb':orb(),'swirl_white':swirl((200,220,240)),'swirl_storm':swirl((110,230,220)),'swirl_pink':swirl((255,90,150)),
     'flame':flame(),'crystal':crystal(),'streak':streak(),'rift':rift()}
# Items drawn by the Bliss pack itself: only its model names are referenced, so it must be enabled.
PACK={'energy_bottle':'977d8dbe-7773-4dbb-8185-92f2e3f85024',
      'trader':'f7de1dbc-178a-4f15-8c13-8665027c5e2b',
      'upgrader':'c4fadb87-6c6d-4873-bc2b-e2bcf86f9ca6',
      'fragment':'b3ee04ac-5c2a-4e7a-9aff-586a88caff50'}
with zipfile.ZipFile('BlissFX-1.21.4.zip','w',zipfile.ZIP_DEFLATED) as z:
    z.writestr('pack.mcmeta',json.dumps({"pack":{"pack_format":46,"description":"Bliss recreation ability effects"}}))
    for n,im in tex.items():
        b=io.BytesIO(); im.save(b,'PNG')
        z.writestr(f'assets/blissfx/textures/item/{n}.png',b.getvalue())
        z.writestr(f'assets/blissfx/models/item/{n}.json',json.dumps({"parent":"minecraft:item/generated","textures":{"layer0":f"blissfx:item/{n}"}}))
        ref=PACK.get(n)
        ref=f"minecraft:{ref}" if ref else f"blissfx:item/{n}"
        z.writestr(f'assets/blissfx/items/{n}.json',json.dumps({"model":{"type":"minecraft:model","model":ref}}))
sheet=Image.new('RGBA',(len(tex)*200,200),(35,35,50,255))
for i,im in enumerate(tex.values()): sheet.alpha_composite(im.resize((192,192),Image.NEAREST),(i*200+4,4))
sheet.save('/tmp/fx.png')

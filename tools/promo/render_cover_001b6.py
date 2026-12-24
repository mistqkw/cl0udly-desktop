# cover of desktop v0.0.1 beta-6: the dotted ball of the series as a wide horizon, with six small ones on its orbit
import math, sys, numpy as np
from PIL import Image, ImageDraw, ImageFont
W,H,K=1280,720,3
BG=(0x14,0x14,0x13); INK=(0xf0,0xee,0xe6)
im=Image.new('RGB',(W*K,H*K),BG); d=ImageDraw.Draw(im)
mix=lambda a:tuple(round(b+(i-b)*a) for b,i in zip(BG,INK))
cx,cy,R=700*K,1340*K,860*K
tilt,roll=math.radians(-19),math.radians(-7)
def rot(p):
    x,y,z=p
    y,z=y*math.cos(tilt)-z*math.sin(tilt), y*math.sin(tilt)+z*math.cos(tilt)
    return x*math.cos(roll)-y*math.sin(roll), x*math.sin(roll)+y*math.cos(roll), z
# orbit: a ring close over the horizon, a little out of round, never in front of the ball
def orb(t):
    x,y=1.14*math.cos(t),1.075*math.sin(t); a=math.radians(-6)
    return x*math.cos(a)-y*math.sin(a), x*math.sin(a)+y*math.cos(a)
P=[orb(math.radians(a/2)) for a in range(360,721)]
for a,b in zip(P,P[1:]): d.line([cx+a[0]*R,cy+a[1]*R,cx+b[0]*R,cy+b[1]*R],fill=mix(.26),width=K)
T0=float(sys.argv[2]) if len(sys.argv)>2 else 293
L=np.array([-.55,-.62,.56]); L/=np.linalg.norm(L)
for i in range(1,84):
    th=math.pi*i/84; n=max(1,round(168*math.sin(th)))
    for j in range(168):
        ph=2*math.pi*j/168
        if math.sin(th)<.28 and j%2: continue
        p=rot((math.sin(th)*math.cos(ph),-math.cos(th),math.sin(th)*math.sin(ph)))
        if p[2]<=.03: continue
        l=max(0,float(np.dot(p,L)))
        r=R*(.0027+.0076*l**.85)*min(1,math.sin(th)*1.5)
        # the dot lies on the ball: squeezed towards the edge
        a=math.atan2(p[1],p[0]); q=[]
        for s in range(20):
            u=2*math.pi*s/20; x,y=r*p[2]*math.cos(u),r*math.sin(u)
            q.append((cx+p[0]*R+x*math.cos(a)-y*math.sin(a),cy+p[1]*R+x*math.sin(a)+y*math.cos(a)))
        d.polygon(q,fill=mix(.30+.42*l))
for t,r in ((T0,10),(T0+2.5,8),(T0+4.6,6.5),(T0+6.4,5.2),(T0+7.9,4.2),(T0+9.2,3.4)):
    p=orb(math.radians(t)); x,y=cx+p[0]*R,cy+p[1]*R; r*=K
    d.ellipse([x-r-5*K,y-r-5*K,x+r+5*K,y+r+5*K],fill=BG); d.ellipse([x-r,y-r,x+r,y+r],fill=INK)
RH='/usr/share/fonts/redhat-vf/RedHatDisplay[wght].ttf'
def font(path,size,w=None):
    f=ImageFont.truetype(path,round(size*K))
    if w: f.set_variation_by_axes([w])
    return f
def text(x,y,s,f,track=0,fill=INK,fills=None):
    for i,ch in enumerate(s):
        d.text((x,y),ch,font=f,fill=(fills or {}).get(i,fill),anchor='ls'); x+=f.getlength(s[i:i+2])-f.getlength(s[i+1:i+2])+track*f.size
    return x
import subprocess
fc=lambda q:subprocess.check_output(['fc-match','-f','%{file}',q],text=True)
X=88*K
text(X-4*K,214*K,'cl0udly',font(RH,150,800),-.035)
text(X+2*K,280*K,'desktop v0.0.1 beta-6',font(fc('JetBrains Mono:style=Regular'),36),0,mix(.66))
text(X,372*K,"Caught up with the phone.",font(RH,50,600),-.02)
text(W*K-X-font(RH,30,700).getlength('almost')+6*K,214*K,'almost',font(RH,30,700),-.03,fills={5:mix(.4)})
im=im.resize((W,H),Image.LANCZOS)
im.save(sys.argv[1],quality=92,subsampling=0)

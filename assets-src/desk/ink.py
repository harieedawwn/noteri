"""Source of app/src/main/res/drawable-nodpi/desk_ink.webp (needs numpy, scipy, Pillow). Run: python3 assets-src/desk/ink.py
Ink wash masks: `edge` = thin pigment that travels far, `core` = dense pigment that stays. Zero at the left and bottom borders."""
import numpy as np
from scipy.ndimage import map_coordinates as MC, gaussian_filter as G
from PIL import Image
W,H=720,1200
yy,xx=np.mgrid[0:H,0:W].astype(float); u=xx/W; v=yy/W
def noise(f,seed,du=0,dv=0):
    r=np.random.RandomState(seed); n=int(f*1.6)+6; g=r.rand(int(f*2.4)+8,n)
    return MC(g,[(v+dv+.2)*f+1,(u+du+.2)*f+1],order=3,mode='wrap')
def fbm(f,seed,o=4,g=.5,du=0,dv=0):
    s=0;a=1;t=0
    for i in range(o): s=s+a*noise(f*2**i,seed+i,du,dv); t+=a; a*=g
    return s/t-.5
def sm(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
# paper: absorbency (fibres) decides where the front creeps
fib=fbm(26,300,3,.6); lob=lambda s:fbm(2.1,s,3,.42)
def wash(cx,cy,R,ry,amp,seed,fray=.016):
    """signed distance-like field inside (>0) in widths; lobes are smooth, the last mm frays in the fibres"""
    dx=fbm(1.7,seed+50,2)*.35; dy=fbm(1.7,seed+60,2)*.35
    d=np.hypot(u+dx-cx,(v+dy-cy)*ry)
    return R-d-lob(seed)*amp-fbm(7,seed+20,3,.5)*.05-fib*fray
def tide(t,w,tail): # pigment carried to the drying line: sharp outside, soft inside
    ins=sm(-.0035,.0035,t); return ins*(.72*np.exp(-np.clip(t,0,9)/w)+.28*np.exp(-np.clip(t,0,9)/tail))
def gran(): # pigment settling in the paper's tooth: isotropic, two sizes
    r=np.random.RandomState(400); a=G(r.normal(0,1,(H,W)),2.2); b=G(r.normal(0,1,(H,W)),5.5); a/=a.std(); b/=b.std(); return np.clip(a*.11+b*.09,-.45,.45)
def build(seedset=(201,108,79,18)):
    a,b,c,d=seedset
    w1=wash(1.02,.02,.86,.86,.62,a); w2=wash(1.04,.20,.60,.95,.50,b); w3=wash(1.00,-.10,.44,.9,.40,c)
    w4=wash(1.05,.34,.40,1.10,.46,d)
    g=gran(); g2=fbm(5,410,2,.5)
    i1=sm(-.0035,.0035,w1); i4=sm(-.004,.004,w4)*i1
    body=i1*(.23+.22*sm(0,.55,w1))*(1+g2*.55)*(1+g*.55)
    edge=body+tide(w1,.011,.07)*.80+tide(w2,.009,.055)*.42*i1+tide(w4,.008,.05)*.26*i1
    # every later drop pushes the dense pigment to its own rim: depth comes from rims and not from cloudy patches
    core=(sm(-.02,.32,w2)*.27*(1+g2*.6)+sm(-.05,.40,w3)*.50+i4*sm(0,.25,w4)*.10)*i1*(1+g*.95)
    core=core+(tide(w2,.013,.085)*.26+tide(w4,.012,.07)*.24+tide(w3,.012,.07)*.20)*i1+tide(w1,.008,.03)*.22
    # keep the borders clean so other screen shapes can place it anywhere
    fade=sm(0,.05,u)*sm(H/W,H/W-.12,v)
    return np.clip(edge*fade,0,1),np.clip(core*fade,0,1)

def knee(x,a,m): # soft ceiling, so text keeps its contrast in the densest spot
    return np.where(x<a,x,a+(m-a)*(1-np.exp(-(x-a)/(m-a))))
if __name__=='__main__':
    import os
    e,c=build(); e=knee(e,.55,.90); c=knee(c,.38,.62)
    out=os.path.join(os.path.dirname(__file__),'../../app/src/main/res/drawable-nodpi/desk_ink.webp')
    print('max',e.max(),c.max())
    st=np.concatenate([e/e.max(),c/c.max()],0) # stacked: edge above, core below
    Image.fromarray((st*255).round().astype('uint8')).convert('RGB').save(out,quality=94,method=6)

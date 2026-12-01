#!/usr/bin/env python3
"""Builds Noteri's UI sound kit: two sets to audition.
A = "Gỗ ấm"  : synthesised warm wooden taps (low sine body + soft transient), Kenney card sounds for transitions.
B = "Thẻ giấy": Kenney CC0 recordings (card/paper/interface), low-passed and shortened, with a low body layer.
Output: out/<set>/<slot>.wav (48 kHz mono 16-bit) + .ogg for Android res/raw."""
import os, subprocess, numpy as np
from scipy import signal
from scipy.io import wavfile
SR=48000; RAW='raw/assets'
rng=np.random.default_rng(7)
def t_(d): return np.arange(int(d*SR))/SR
def dec(n,tau): return np.exp(-np.arange(n)/(tau*SR))
def lp(x,fc,o=2): return signal.sosfilt(signal.butter(o,fc,'low',fs=SR,output='sos'),x)
def hp(x,fc,o=2): return signal.sosfilt(signal.butter(o,fc,'high',fs=SR,output='sos'),x)
def body(d,f0,f1,tau_p,tau_a,g=1.0):
    t=t_(d); f=f1+(f0-f1)*np.exp(-t/tau_p); n=len(t)
    a=dec(n,tau_a); a[:int(.002*SR)]*=np.linspace(0,1,int(.002*SR))
    return g*np.sin(2*np.pi*np.cumsum(f)/SR)*a
def trans(d,fc=2500,tau=.0015,g=.35):
    n=int(d*SR); return g*lp(hp(rng.standard_normal(n),fc),9000)*dec(n,tau)
def pad(x,d):
    n=int(d*SR); y=np.zeros(max(n,len(x))); y[:len(x)]+=x; return y
def mix(*xs):
    n=max(len(x) for x in xs); y=np.zeros(n)
    for x in xs: y[:len(x)]+=x
    return y
def at(x,sec,d=None):
    s=int(sec*SR); y=np.zeros(s+len(x)); y[s:]=x; return y
def load(path):
    w='/tmp/_l.wav'; subprocess.run(['ffmpeg','-loglevel','error','-y','-i',path,'-ac','1','-ar',str(SR),w],check=True)
    sr,y=wavfile.read(w); y=y.astype(np.float64)/32768; return y
def trim(y,thr=.02,tail=.25):
    i=np.argmax(np.abs(y)>thr*np.abs(y).max()); y=y[max(0,i-int(.002*SR)):]
    return y[:int(tail*SR)]
def fadeout(y,ms=12):
    n=int(ms*SR/1000); y=y.copy(); y[-n:]*=np.linspace(1,0,n); return y
def norm(y,db):
    y=fadeout(y); rms=np.sqrt(np.mean(y[np.abs(y)>1e-4]**2))+1e-12
    y=y/rms*10**(RMS[k]/20) if False else y
    return y
def norm2(y,k):
    y=fadeout(y); rms=np.sqrt(np.mean(y**2))+1e-12
    y=y*10**(RMS[k]/20)/rms; pk=np.abs(y).max(); cap=10**(-3/20)
    return y*min(1,cap/pk)
def warm(y,fc=4200): return lp(y,fc,4)

A={
 'tap':      mix(trans(.09,2200,.0012,.22), body(.09,165,138,.03,.028), body(.09,72,64,.05,.04,.35)),
 'toggle':   mix(trans(.14,2200,.0012,.2), body(.14,150,128,.03,.025), at(body(.09,190,165,.03,.022,.7),.045)),
 'tool':     mix(trans(.06,3000,.001,.18), body(.06,210,180,.02,.016,.8)),
 'success':  mix(trans(.25,2200,.001,.15), body(.25,196,190,.05,.07), at(body(.22,294,288,.05,.08,.45),.05)),
 'delete':   mix(lp(rng.standard_normal(int(.2*SR)),500)*dec(int(.2*SR),.02)*.5, body(.2,110,70,.04,.05)),
}
# transitions: real card recordings, warmed
cs=[warm(trim(load(f'{RAW}/kenney_casino-audio/card-slide-{i}.ogg'),tail=.22)) for i in (2,5)]
cp=[warm(trim(load(f'{RAW}/kenney_casino-audio/card-place-{i}.ogg'),tail=.2),3600) for i in (1,3)]
A['page']   = mix(cs[0]*.8, at(body(.08,120,100,.03,.03,.5),.06))
A['open']   = mix(cs[1]*.6, at(cp[0],.07), at(body(.1,105,80,.03,.04,.6),.075))
A['close']  = mix(cp[1]*.7, body(.08,130,100,.03,.03,.35))
A['sheet']  = warm(trim(load(f'{RAW}/kenney_casino-audio/card-shove-2.ogg'),tail=.22),3000)*.8

def kc(name,tail=.12,fc=3800): return warm(trim(load(f'{RAW}/kenney_interface-sounds/{name}.ogg'),tail=tail),fc)
B={
 'tap':     mix(kc('click_002',.08,3200), body(.08,120,100,.03,.03,.45)),
 'toggle':  mix(kc('switch_003',.12,3500), body(.1,120,100,.03,.03,.35)),
 'tool':    kc('select_002',.07,3500),
 'success': mix(kc('confirmation_002',.3,3600)*.8, body(.2,150,145,.05,.06,.3)),
 'delete':  mix(kc('drop_002',.18,2500), body(.15,95,70,.04,.05,.5)),
 'page':    mix(warm(trim(load(f'{RAW}/kenney_rpg-audio/bookFlip2.ogg'),tail=.3),3800)*.9),
 'open':    mix(warm(trim(load(f'{RAW}/kenney_rpg-audio/bookOpen.ogg'),tail=.35),3600)),
 'close':   mix(warm(trim(load(f'{RAW}/kenney_rpg-audio/bookClose.ogg'),tail=.3),3200)),
 'sheet':   warm(trim(load(f'{RAW}/kenney_rpg-audio/cloth1.ogg'),tail=.25),3000),
}
RMS={'tap':-26,'toggle':-26,'tool':-28,'success':-25,'delete':-26,'page':-28,'open':-26,'close':-28,'sheet':-30}
LV={'tap':-14,'toggle':-14,'tool':-17,'success':-13,'delete':-13,'page':-13,'open':-11,'close':-13,'sheet':-17}
for setname,kit in (('A',A),('B',B)):
    os.makedirs(f'out/{setname}',exist_ok=True)
    for k,y in kit.items():
        y=norm2(np.asarray(y),k); p=f'out/{setname}/{k}.wav'
        wavfile.write(p,SR,(y*32767).astype(np.int16))
        subprocess.run(['ffmpeg','-loglevel','error','-y','-i',p,'-ac','1','-ar','44100','-c:a','libvorbis','-q:a','4',p[:-4]+'.ogg'],check=True)
        print(p, f'{len(y)/SR*1000:.0f} ms')

import numpy as np,json,sys,wave,subprocess
R=44100
def tone(f,d,kind):
    t=np.arange(int(R*d))/R
    if kind=='m': return (np.sin(2*np.pi*f*t)*np.exp(-t*6)+.35*np.sin(2*np.pi*f*3.93*t)*np.exp(-t*22)+.12*np.sin(2*np.pi*f*2*t)*np.exp(-t*9))*np.minimum(1,t/.003)
    if kind=='p': return sum(np.sin(2*np.pi*f*k*t+k)/k**2.2 for k in(1,2,3))*np.minimum(1,t/.4)*np.minimum(1,(d-t)/.5)
    if kind=='b': return np.sin(2*np.pi*f*t)*np.exp(-t*3)*np.minimum(1,t/.008)
    if kind=='o': # pop on each new caption
        return np.sin(2*np.pi*(f*t+f*1.2*(t**2)*4))*np.exp(-t*26)*np.minimum(1,t/.002)
for n in range(1,9):
    j=json.load(open(f'o/{n}.json'));D=j['dur'];g=np.random.default_rng(n);y=np.zeros((int(R*D)+R*4,2))
    def add(at,s,v,pan=0):
        i=int(at*R);y[i:i+len(s),0]+=s*v*(1-pan);y[i:i+len(s),1]+=s*v*(1+pan)
    base=[261.63,293.66,246.94,277.18][n%4];st=lambda s:base*2**(s/12);beat=60/[96,104,92,100][n%4]
    ch=[[0,4,7],[9,12,16],[5,9,12],[7,11,14]] if n%2 else [[0,4,7],[5,9,12],[9,12,16],[7,11,14]]
    pat=[0,2,1,2,0,2,1,2];b=0
    while b*beat*.5<D:
        t=b*beat*.5;c=ch[(b//8)%4];k=b%8
        if k==0:
            for s in c: add(t,tone(st(s-12),beat*4+.4,'p'),.035)
        if k in(0,4): add(t,tone(st(c[0]-24),1.2,'b'),.22)
        if k%2==0 or g.random()<.55: add(t,tone(st(c[pat[k]]+(12 if g.random()<.4 else 0)),1.2,'m'),.15*(1 if k%4==0 else .75),(-.25,.25)[k%2])
        if k%2: h=g.normal(size=int(R*.05))*np.exp(-np.arange(int(R*.05))/R*90);add(t,np.diff(h,prepend=0),.012)
        b+=1
    for a in j['sfx']: add(a+.02,tone(520,.25,'o'),.16)
    y=y[:int(R*D)];d=int(R*.03);y[d*7:]+=.18*y[:-d*7]
    f=int(R*1.2);y[-f:]*=np.linspace(1,0,f)[:,None];y=np.tanh(y/np.abs(y).max()*1.1)*.75
    w=wave.open(f'o/{n}.wav','wb');w.setnchannels(2);w.setsampwidth(2);w.setframerate(R);w.writeframes((y*32767).astype('<i2').tobytes());w.close()

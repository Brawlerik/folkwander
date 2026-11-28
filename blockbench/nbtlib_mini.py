import gzip,struct,io
def r(f,t):
    if t==1: return struct.unpack('>b',f.read(1))[0]
    if t==2: return struct.unpack('>h',f.read(2))[0]
    if t==3: return struct.unpack('>i',f.read(4))[0]
    if t==4: return struct.unpack('>q',f.read(8))[0]
    if t==5: return struct.unpack('>f',f.read(4))[0]
    if t==6: return struct.unpack('>d',f.read(8))[0]
    if t==7: n=r(f,3); return list(f.read(n))
    if t==8: n=struct.unpack('>H',f.read(2))[0]; return f.read(n).decode('utf-8')
    if t==9:
        et=f.read(1)[0]; n=r(f,3); return ('list',et,[r(f,et) for _ in range(n)])
    if t==10:
        d={}
        while True:
            tt=f.read(1)[0]
            if tt==0: return d
            name=r(f,8); d[name]=(tt,r(f,tt))
    if t==11: n=r(f,3); return [r(f,3) for _ in range(n)]
    if t==12: n=r(f,3); return [r(f,4) for _ in range(n)]
def load(path_or_bytes):
    data=gzip.decompress(path_or_bytes if isinstance(path_or_bytes,bytes) else open(path_or_bytes,'rb').read())
    f=io.BytesIO(data); t=f.read(1)[0]; r(f,8); return r(f,t)
def plain(v):
    t,x=v
    if t==10: return {k:plain(y) for k,y in x.items()}
    if t==9: return [plain((x[1],e)) for e in x[2]]
    return x

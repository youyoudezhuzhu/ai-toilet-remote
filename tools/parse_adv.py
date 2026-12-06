import sys, struct
data=open(sys.argv[1],'rb').read(); off=16; rows=[]; seen={}
def u16(b,i): return b[i]|(b[i+1]<<8)
while off+24<=len(data):
    olen,ilen,flags,drops,ts=struct.unpack('>IIIIq',data[off:off+24]); off+=24
    pkt=data[off:off+ilen]; off+=ilen
    if not pkt or pkt[0]!=0x04 or len(pkt)<3 or pkt[1]!=0x3e: continue
    sub=pkt[2]
    try:
        if sub==0x02 and len(pkt)>=14:
            num=pkt[4]; p=5
            for _ in range(num):
                et=pkt[p]; at=pkt[p+1]; addr=pkt[p+2:p+8][::-1].hex(':'); dl=pkt[p+8]; ad=pkt[p+9:p+9+dl]
                rows.append((addr,et,ad)); seen.setdefault(addr,ad); p+=9+dl
        elif sub==0x0d and len(pkt)>=14:  # extended adv
            num=pkt[4]; p=5
            for _ in range(num):
                et=pkt[p]&0x1f; at=pkt[p+1]; addr=pkt[p+2:p+8][::-1].hex(':'); dl=pkt[p+8]; ad=pkt[p+9:p+9+dl]
                rows.append((addr,et,ad)); seen.setdefault(addr,ad); p+=9+dl
    except Exception as e: pass
out=[]
for addr,ad in seen.items():
    asc=''.join(chr(c) if 32<=c<127 else '.' for c in ad)
    out.append(f"{addr} len={len(ad)} {ad.hex()} {asc}")
open(sys.argv[2],'w',encoding='utf-8').write("\n".join(out))
print("adv reports",len(rows),"unique",len(seen))

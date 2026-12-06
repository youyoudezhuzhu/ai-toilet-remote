import sys, struct, datetime
data=open(sys.argv[1],'rb').read()
assert data[:8]==b'btsnoop\0'
ver,dl=struct.unpack('>II',data[8:16])
print("version",ver,"datalink",dl,"size",len(data))
off=16; n=0; out=[]
att_ops={0x12:'WriteReq',0x52:'WriteCmd',0x1b:'Notify',0x1d:'Indicate',0x0a:'ReadReq',0x0b:'ReadRsp',0x08:'ReadByTypeReq',0x09:'ReadByTypeRsp',0x10:'ReadByGrpReq',0x11:'ReadByGrpRsp',0x04:'FindInfoReq',0x05:'FindInfoRsp',0x03:'ExchangeMTU',0x02:'ExchangeMTURsp',0x01:'ErrorRsp',0x06:'FindByTypeValReq',0x07:'FindByTypeValRsp'}
def u16(b,i): return b[i]|(b[i+1]<<8)
while off+24<=len(data):
    olen,ilen,flags,drops,ts=struct.unpack('>IIIIq',data[off:off+24]); off+=24
    pkt=data[off:off+ilen]; off+=ilen; n+=1
    if not pkt: continue
    typ=pkt[0]
    if typ==0x02 and ilen>=5:  # ACL
        h=u16(pkt,1); plen=u16(pkt,3)
        payload=pkt[5:5+plen]
        if len(payload)>=4 and u16(payload,2)==0x0004:
            a=payload[4:]
            op=a[0] if a else -1
            if op in (0x12,0x52,0x1b,0x1d) and len(a)>=3:
                hd=u16(a,1); val=a[3:]
                out.append(f"{ts} {att_ops.get(op,hex(op))} h={hd:04x} len={len(val)} {val.hex()}")
            elif op==0x09 and len(a)>=2:
                out.append(f"{ts} ReadByTypeRsp {a[1:].hex()}")
    elif typ==0x04 and ilen>=2 and pkt[1]==0x3e:  # LE meta
        sub=pkt[2]
        if sub==0x02 and ilen>=12:  # adv report
            evt,atype,atype2=struct.unpack('<BBxxxxxxx',pkt[3:13]) if False else (0,0,0)
            # parse: subevent(1) numreports(1) evttype(1) addrtype(1) addr(6) datalen(1) data...
            ev=pkt[3]; num=pkt[4]; et=pkt[5]; at=pkt[6]; addr=pkt[7:13][::-1].hex(':'); dl2=pkt[13]; ad=pkt[14:14+dl2]
            rssi=pkt[14+dl2] if len(pkt)>14+dl2 else 0
            rssi=rssi-256 if rssi>127 else rssi
            if b'q3s6ps' in ad or b'\x10\x19' in ad or b'\x10\x2b' in ad or b'\x11\x2b' in ad:
                out.append(f"{ts} ADV {addr} rssi={rssi} {ad.hex()} ascii={''.join(chr(c) if 32<=c<127 else '.' for c in ad)}")
    if len(out)>200000: break
open(sys.argv[2],'w',encoding='utf-8').write("\n".join(out))
print("records",n,"ops",len(out))

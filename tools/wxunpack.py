import sys, os, struct
def unpack(path, outdir):
    data = open(path,'rb').read()
    if data[0] != 0xBE:
        print("bad magic", path); return
    index_len, body_len = struct.unpack('>I', data[5:9])[0], struct.unpack('>I', data[9:13])[0]
    assert data[13] == 0xED
    file_count = struct.unpack('>I', data[14:18])[0]
    base = 18 + index_len  # body starts after header+index
    idx = 18
    files = []
    for i in range(file_count):
        nlen = struct.unpack('>I', data[idx:idx+4])[0]; idx += 4
        name = data[idx:idx+nlen].decode('utf-8','replace'); idx += nlen
        off, size = struct.unpack('>I', data[idx:idx+4])[0], struct.unpack('>I', data[idx+4:idx+8])[0]; idx += 8
        files.append((name, off, size))
    print(f"{os.path.basename(path)}: index={index_len} body={body_len} files={file_count} size={len(data)}")
    for name, off, size in files:
        for start in (base + off, off):
            if 0 <= start and start+size <= len(data):
                blob = data[start:start+size]
                if blob[:1] in b'<!{[/ \t\n' or blob[:2] in (b'//', b'/*') or b'function' in blob[:200] or b'<' in blob[:50]:
                    break
        else:
            blob = data[base+off:base+off+size]
        dest = os.path.join(outdir, name.lstrip('/'))
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        open(dest,'wb').write(blob)
    return files[:5]
if __name__ == '__main__':
    unpack(sys.argv[1], sys.argv[2])

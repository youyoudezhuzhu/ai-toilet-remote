import re, sys
s = open(sys.argv[1], encoding='utf-8').read()
target = sys.argv[2]
minx = int(sys.argv[3]) if len(sys.argv) > 3 else -1
best = None
for m in re.finditer(r'<node[^>]*text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if m.group(1) == target:
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        if x >= minx:
            print(x, y)
            break

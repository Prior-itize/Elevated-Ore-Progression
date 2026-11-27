import gzip, struct, sys
def s(x): b=x.encode(); return struct.pack('>H',len(b))+b
def named(t,n,p): return bytes([t])+s(n)+p
def i(v): return struct.pack('>i',v)
size = named(9,'size', bytes([3])+i(3)+i(5)+i(5)+i(5))
palette = named(9,'palette', bytes([10])+i(1)+named(8,'Name',s('minecraft:air'))+b'\x00')
blocks = named(9,'blocks', bytes([10])+i(0))
ents = named(9,'entities', bytes([10])+i(0))
dv = named(3,'DataVersion', i(3955))
root = named(10,'', size+palette+blocks+ents+dv+b'\x00')
open(sys.argv[1],'wb').write(gzip.compress(root))

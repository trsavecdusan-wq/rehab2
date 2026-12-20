"""Read-only analysis of 858 and 868 ART profile compatibility.

010 P profile and 002 metadata. Resolve indexes against each build's own DEX.
Fail on unknown encodings or any change to the selected methods, classes or
flags. Does not approve any release or replace verify_private_candidate.
"""
import re
import struct
import zipfile
import zlib
from verify_private_candidate import require, PROFILE, profile_fingerprint


class Reader:
    def __init__(self, data):
        self.data, self.pos = data, 0

    def take(self, n):
        self.pos += n
        require(0 <= n and self.pos <= len(self.data), "short profile")
        return self.data[self.pos-n:self.pos]

    def word(self):
        return int.from_bytes(self.take(2), "little")

    def dword(self):
        return int.from_bytes(self.take(4), "little")

    def done(self):
        require(self.pos == len(self.data), "unexpected profile suffix")

    def ids(self, n):
        index = 0
        for i in range(n):
            delta = self.word()
            require(i == 0 or delta != 0, "duplicate profile index")
            index += delta
            yield index


def unpack(archive, meta):
    path = PROFILE + ("m" if meta else "")
    limit = 8*1024*1024
    require(archive.getinfo(path).file_size <= limit, "profile too large")
    r = Reader(archive.read(path))
    require(r.take(8) == (b"prm\x00002\x00" if meta else b"pro\x00010\x00"), "profile schema")
    count = r.word() if meta else r.take(1)[0]
    size, compressed = r.dword(), r.dword()
    require(0 < count <= 255 and 0 < size <= limit, "profile size")
    dec = zlib.decompressobj()
    raw = dec.decompress(r.take(compressed),size+1)
    r.done()
    require(len(raw)==size and dec.eof and not dec.unused_data and not dec.unconsumed_tail,"profile stream")
    return count,Reader(raw)


class Dex:
    def __init__(self, data):
        self.raw = data
        require(data.startswith(b"dex\n") and self.uint(32)==len(data), "dex header")
        self.strings,self.soff,self.types,self.toff,self.protos,self.poff=struct.unpack_from("<6I",data,56)
        self.methods,self.moff,self.classes,self.coff=struct.unpack_from("<4I",data,88)

    def uint(self,offset):
        return struct.unpack_from("<I",self.raw,offset)[0]

    def string(self,index):
        require(index < self.strings, "string id")
        pos=self.uint(self.soff+4*index)
        for _ in range(5):
            pos+=1
            if self.raw[pos-1]<128:
                break
        else:
            raise ValueError("string length")
        return self.raw[pos:self.raw.index(b"\0",pos)]

    def type_name(self,index):
        require(index<self.types,"type id")
        return self.string(self.uint(self.toff+4*index))

    def class_name(self,index):
        require(index<self.classes,"class id")
        return self.type_name(self.uint(self.coff+32*index))

    def method(self,index):
        require(index<self.methods,"method id")
        cls,proto,name=struct.unpack_from("<HHI",self.raw,self.moff+8*index)
        require(proto<self.protos,"prototype id")
        result,args=struct.unpack_from("<II",self.raw,self.poff+12*proto+4)
        n=self.uint(args) if args else 0
        require(n<=65535,"parameters")
        params=struct.unpack_from("<%dH"%n,self.raw,args+4) if n else ()
        return (self.type_name(cls),self.string(name),self.type_name(result),tuple(map(self.type_name,params)))


def selections(apk):
    profile_fingerprint(apk)  # enforce DEX CRC binding before interpreting indexes
    rows=[]
    with zipfile.ZipFile(apk) as z:
        count,p=unpack(z,False)
        other,m=unpack(z,True)
        require(other==count,"metadata count")
        headers=[]
        for _ in range(count):
            size,classes,region,crc,methods=p.word(),p.word(),p.dword(),p.dword(),p.dword()
            headers.append((p.take(size),classes,region,crc,methods))
        for i,(key,classes,region,crc,methods) in enumerate(headers):
            name=key.decode("ascii").split("!")[-1]
            if name.endswith(".apk"):
                name="classes.dex"
            info=z.getinfo(name)
            require(info.CRC==crc and info.file_size < 128*1024*1024,"profile binding")
            dex=Dex(z.read(name))
            require(0 < methods == dex.methods <= 65536,"method table length")
            hot=Reader(p.take(region))
            flags=[0]*methods
            index=0
            while hot.pos<region:
                index+=hot.word()
                require(index < methods and not flags[index] and hot.word()==0,"unexpected hot method/cache")
                flags[index]=1
            selected=tuple(sorted(dex.type_name(k) for k in p.ids(classes)))
            bits=int.from_bytes(p.take((methods*2+7)//8),"little")
            require(not bits>>(methods*2),"bitmap padding")
            for offset,flag in ((0,2),(methods,4)):
                group=(bits>>offset)&((1<<methods)-1)
                while group:
                    bit=group&-group
                    flags[bit.bit_length()-1]|=flag
                    group-=bit
            labels=tuple(sorted((dex.method(k),f) for k,f in enumerate(flags) if f))
            require(m.word()==i and m.take(m.word())==key and m.dword()==dex.types,"metadata binding")
            legacy=tuple(sorted(dex.class_name(k) for k in m.ids(m.word())))
            rows.append((key,selected,labels,legacy))
        p.done()
        m.done()
    return rows


def compare(first, second, changes):
    require({"AndroidManifest.xml",PROFILE,PROFILE+"m"} < changes and
            all(re.fullmatch(r"classes(?:[2-9]|[1-9][0-9]+)?\.dex",n)
                for n in changes-{"AndroidManifest.xml",PROFILE,PROFILE+"m"}),"unexpected fixture delta")
    before,after=selections(first),selections(second)
    print("ART profile rows",len(before),"class, method/flag and legacy selections",
          [sum(len(row[i]) for row in before) for i in (1,2,3)])
    require(before==after,"different profiled symbols or flags")
    print("Identical ART selections in both DEX mappings. Diagnostic only; signing remains on hold.")

def compare_archive(reference, disposable):
    """Compare code and profiles of the recovery build to the actual archived
    origin. Never transfer resources or approve an APK for signing."""
    import hashlib
    import json
    from verify_private_candidate import contents
    a,b=contents(reference),contents(disposable)
    require(a.keys()==b.keys(), "different APK inventories")
    changes={k for k in a if a[k]!=b[k]}
    print("Changed entries",len(changes),"changed resources table","resources.arsc" in changes)
    require(all(a[k][0]==b[k][0] for k in a), "changed compression")
    # Only for diagnostics: production resources cannot match synthetic config.
    # Signing still requires ALL resources to match, including resources.arsc.
    changes.discard("resources.arsc")
    compare(reference,disposable,changes)
    rows=[[k,a[k][1].hex(),b[k][1].hex()] for k in sorted(changes)]
    print("Archive / synthetic recovery code comparison digest",
          hashlib.sha256(json.dumps(rows,separators=(",",":")).encode("ascii")).hexdigest())
    print("Differences limited to manifest, DEX, ART and optional resource table. No release authorization.")

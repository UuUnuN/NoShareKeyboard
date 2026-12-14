"""Run build_lexicon.py --modes Unihan.zip using Unicode 17.0, and tables/."""
import sys, zipfile, re, unicodedata, struct
from collections import defaultdict
keys='22233344455566677778889999'
digits=str.maketrans('abcdefghijklmnopqrstuvwxyz',keys)
finals=dict(x.split(':') for x in 'iu:q ei:w uan:r ue:t ve:t un:y uo:o ie:p iong:s ong:s ing:k uai:k ai:d en:f eng:g iang:l uang:l ang:h ian:m an:j ou:z ia:x ua:x iao:n ao:c ui:v in:b'.split())
def fly(s):
    if s in ('a','o','e'):return s*2
    if s=='ang':return 'ah'
    if s=='eng':return 'eg'
    if len(s)<3:return s
    x={'zh':'v','ch':'i','sh':'u'}.get(s[:2],s[0])
    rest=s[2:] if s[:2] in ('zh','ch','sh') else s[1:]
    return x+finals.get(rest,rest)

def write(out,rows):
    data=bytearray()
    offsets=[]
    for code,items in sorted(rows.items()):
        offsets.append(len(data))
        items.sort(reverse=True)
        top=list(dict.fromkeys(w for score,w in items))[:100]
        data.extend((code+' '+' '.join(top)).encode())
    with out.open('wb') as f:
        f.write(struct.pack('>I',len(offsets)))
        f.write(struct.pack('>'+str(len(offsets)+1)+'I',*offsets,len(data)))
        f.write(data)
    print(out,len(offsets),out.stat().st_size,flush=True)

def build(home,assets,words,syllables,counts):
    for name in ['t9','fly','stroke','wubi','radical']:
        rows=defaultdict(list)
        def insert(code,w,score,cap):
            if not code or not w:return
            rows[code].append((score+5000,w))
            for i in range(1,min(len(code),cap+1)):
                if len(rows[code[:i]])<800 or score>=1250:
                    rows[code[:i]].append((score-24*(len(code)-i),w))
        if name in ('t9','fly'):
            for k,(score,short,_) in words.items():
                w,full=k
                code=full.translate(digits) if name=='t9' else ''.join(map(fly,syllables[k]))
                insert(code,w,score,5)
        elif name=='radical':
            with zipfile.ZipFile(sys.argv[2]) as z:
                for line in z.read('Unihan_IRGSources.txt').decode().splitlines():
                    if '\tkRSUnicode\t' not in line:continue
                    key,_,parts=line.split('\t')
                    w=chr(int(key[2:],16))
                    if not '㐀'<=w<='鿿':continue
                    for part in parts.split():
                        rs=int(part.split('.')[0].rstrip("'"))
                        radical=unicodedata.normalize('NFKC',chr(0x2f00+rs-1))
                        rows[radical].append((counts.get(w,0),w))
        else:
            for line in (home/'tables'/(name+'.yaml')).read_text('utf8').splitlines():
                if line.startswith('#') or '\t' not in line:continue
                w,code,*rest=line.split('\t')
                if not re.fullmatch('[a-z]+',code) or not re.fullmatch('[㐀-鿿]+',w):continue
                if name=='wubi':
                    score=min(3000,int(rest[0]).bit_length()*90) if rest and rest[0].isdigit() else 0
                else:score=counts.get(w,0).bit_length()*90
                insert(code,w,score,4 if name=='wubi' else 14)
        write(assets/(name+'.idx'),rows)

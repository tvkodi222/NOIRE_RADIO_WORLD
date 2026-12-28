#!/usr/bin/env python3
"""Ubaci ikone popularnih stanica u app assets (bez exporta i bez adb)."""
import argparse, hashlib, json, os, re, ssl, struct, time
import urllib.parse, urllib.request

UA=("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36")
SHARED={"streamtheworld.com","zeno.fm","radiojar.com","streamguys1.com","akamaized.net","cloudfront.net"}
CTX=ssl.create_default_context()

def get(url, limit=2_000_000, timeout=8):
    r=urllib.request.Request(url,headers={"User-Agent":UA,"Accept":"*/*"})
    with urllib.request.urlopen(r,timeout=timeout,context=CTX) as x:
        return x.read(limit)

def host_of(url, homepage=False):
    if not url: return None
    try:
        u=urllib.parse.urlsplit(url if "://" in url else "https://"+url)
    except Exception: return None
    h=(u.hostname or "").lower()
    if not h: return None
    if any(h==s or h.endswith("."+s) for s in SHARED): return None
    return h

def probe(b):
    if b[:4]==b"\x89PNG" and len(b)>=24:
        w,h=struct.unpack(">II",b[16:24]); return w,h,False
    if b[:3]==b"GIF" and len(b)>=10:
        w,h=struct.unpack("<HH",b[6:10]); return w,h,False
    if b[:2]==b"\xff\xd8":
        i=2
        while i+9<len(b):
            if b[i]!=0xFF: i+=1; continue
            m=b[i+1]; i+=2
            if m in (0xD8,0xD9) or 0xD0<=m<=0xD7: continue
            if i+2>len(b): break
            ln=struct.unpack(">H",b[i:i+2])[0]
            if m in (0xC0,0xC1,0xC2,0xC3,0xC5,0xC6,0xC7,0xC9,0xCA,0xCB,0xCD,0xCE,0xCF):
                h,w=struct.unpack(">HH",b[i+3:i+7]); return w,h,False
            i+=ln
    if b[:4]==b"RIFF" and b[8:12]==b"WEBP" and b[12:16]==b"VP8X" and len(b)>=30:
        w=1+int.from_bytes(b[24:27],"little"); h=1+int.from_bytes(b[27:30],"little")
        return w,h,False
    if b"<svg" in b[:2048].lower(): return 0,0,True
    return None

def icon(host):
    urls=[f"https://{host}/apple-touch-icon.png",f"https://{host}/apple-touch-icon-precomposed.png",
          f"https://{host}/favicon.ico",f"https://www.google.com/s2/favicons?domain={host}&sz=256",
          f"https://icons.duckduckgo.com/ip3/{host}.ico"]
    best=None
    for u in urls:
        try:
            b=get(u); p=probe(b)
            if not p: continue
            w,h,v=p; score=10**9 if v else min(w,h)
            if score<24: continue
            if best is None or score>best[0]: best=(score,b,0 if v else score,v,u)
            if score>=128: break
        except Exception: continue
    return best

def stations(limit):
    out=[]; seen=set()
    for path in ("topclick","topvote"):
        try: data=json.loads(get(f"https://de1.api.radio-browser.info/json/stations/{path}/{limit}",5_000_000))
        except Exception: continue
        for s in data:
            key=s.get("stationuuid") or s.get("url")
            if key in seen: continue
            seen.add(key); out.append(s)
    return out

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument("--assets",default="app/src/main/assets/station_icons")
    ap.add_argument("--limit",type=int,default=400)
    ap.add_argument("--days",type=int,default=60)
    a=ap.parse_args()
    os.makedirs(a.assets,exist_ok=True)
    exp=int((time.time()+a.days*86400)*1000)
    done=set(); ok=skip=0
    for s in stations(a.limit):
        hosts=[host_of(s.get("homepage")),host_of(s.get("url"))]
        for h in hosts:
            if not h or h in done: continue
            done.add(h)
            name=hashlib.sha256(h.lower().encode()).hexdigest()
            if os.path.exists(os.path.join(a.assets,name+'.img')):
                ok+=1; continue
            got=icon(h)
            if not got:
                skip+=1; continue
            _,b,size,v,src=got
            name=hashlib.sha256(h.lower().encode()).hexdigest()
            open(os.path.join(a.assets,name+".img"),"wb").write(b)
            open(os.path.join(a.assets,name+".meta"),"w").write(
                "\n".join([str(exp),"EXTERNAL",str(size),str(v).lower(),src]))
            ok+=1; print("OK",h,"vec" if v else f"{size}px")
            break
    print(f"\nUbaceno {ok} ikona, preskoceno {skip}.")

if __name__=="__main__": main()

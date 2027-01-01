import json,re,urllib.request,concurrent.futures as cf,collections
def get(u,n=8000000):
    r=urllib.request.Request(u,headers={'User-Agent':'AntennaPod/3.13'})
    with urllib.request.urlopen(r,timeout=40) as f: return f.read(n).decode('utf-8','replace')
ids=set(); feeds={}
for g in ('',1301,1303,1304,1305,1309,1310,1314,1318,1321,1324,1483,1487,1488,1489,1502,1512,1533,1545):
    try:
        d=json.loads(get('https://itunes.apple.com/il/rss/toppodcasts/limit=100%s/json'%('/genre=%s'%g if g else '')))
        for e in d['feed'].get('entry',[]): ids.add(e['id']['attributes']['im:id'])
    except Exception as e: print('RESULT genre failed',g,e)
ids=sorted(ids)
for i in range(0,len(ids),100):
    try:
        for r in json.loads(get('https://itunes.apple.com/lookup?country=il&id='+','.join(ids[i:i+100])))['results']:
            if r.get('feedUrl'): feeds[r['feedUrl']]=r['collectionName']
    except Exception as e: print('RESULT lookup failed',e)
def scan(kv):
    u,name=kv
    try: t=get(u)
    except Exception: return None
    items=re.findall(r'<item[ >].*?</item>',t,re.S)
    heb=len(re.findall('[\u05d0-\u05ea]',' '.join(re.findall(r'<title>(.*?)</title>',t,re.S)[:20])))>40
    tags=[re.findall(r'<podcast:transcript[^>]*>',i) for i in items]
    return u,name,heb,len(items),tags
with cf.ThreadPoolExecutor(12) as ex: res=list(ex.map(scan,feeds.items()))
ok=[r for r in res if r]; heb=[r for r in ok if r[2]]; oth=[r for r in ok if not r[2]]
w=lambda rs:[r for r in rs if any(r[4])]
host=lambda u:re.sub(r'https?://([^/]+).*',r'\1',u)
print('RESULT shows',len(ids),'feeds',len(feeds),'read',len(ok),'| hebrew',len(heb),'with transcript',len(w(heb)),'| other',len(oth),'with transcript',len(w(oth)))
print('RESULT hebrew hosts',dict(collections.Counter(host(r[0]) for r in heb).most_common(12)))
for u,name,h,n,tags in sorted(w(heb),key=lambda r:-sum(map(bool,r[4]))):
    types=collections.Counter(m for i in tags for t in i for m in re.findall(r'type="([^"]*)"',t))
    print('RESULT SHOW',name,'|',u,'| episodes',n,'| with transcript',sum(map(bool,tags)),'| in newest 10',sum(map(bool,tags[:10])),'|',dict(types))

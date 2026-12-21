#!/usr/bin/env python3
"""Check candidate entertainment / viral feeds from a GitHub runner."""
import json, os, re, sys, urllib.request, traceback
OUT = sys.argv[1]; os.makedirs(OUT, exist_ok=True)
L = []
UAS = {"app": "android:net.kravos.vesti:1.0 (by /u/kravosvesti)", "browser": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36"}
def get(url, ua="browser"):
    req = urllib.request.Request(url, headers={"User-Agent": UAS[ua], "Accept": "*/*"})
    try:
        with urllib.request.urlopen(req, timeout=20) as r: return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e: return e.code, e.read().decode("utf-8", "replace")[:200]
    except Exception as e: return -1, str(e)[:200]
subs = ["funny", "MadeMeSmile", "BeAmazed", "interestingasfuck", "Unexpected", "videos", "memes", "aww"]
for host in ["www.reddit.com", "old.reddit.com", "api.reddit.com"]:
    for ua in UAS:
        c, b = get(f"https://{host}/r/funny/top.json?t=day&limit=5", ua)
        L.append(f"JSON {host} ua={ua}: {c} {b[:120]!r}")
        c, b = get(f"https://{host}/r/funny/top/.rss?t=day", ua)
        L.append(f"RSS  {host} ua={ua}: {c} entries={b.count('<entry>')} {b[:80]!r}")
for s in subs:
    c, b = get(f"https://www.reddit.com/r/{s}/top.json?t=day&limit=8", "app")
    if c == 200:
        try:
            for ch in json.loads(b)["data"]["children"][:6]:
                d = ch["data"]
                L.append(f"  r/{s} {d['score']:>6} v={d.get('is_video')} hint={d.get('post_hint')} nsfw={d.get('over_18')} url={d.get('url','')[:60]} | {d['title'][:70]}")
        except Exception as e: L.append(f"  r/{s} parse {e}")
    else: L.append(f"  r/{s}: {c}")
cands = ["https://www.boredpanda.com/feed/", "https://laughingsquid.com/feed/", "https://www.telegraf.rs/rss/zanimljivosti", "https://www.telegraf.rs/rss/zabava",
         "https://www.telegraf.rs/rss/zivot-i-stil", "https://www.blic.rs/rss/Zabava", "https://www.blic.rs/rss/Zabava/Vesti", "https://www.blic.rs/rss/Zabava/Zanimljivosti",
         "https://www.kurir.rs/rss/zanimljivosti", "https://www.kurir.rs/rss/stars", "https://nova.rs/magazin/zanimljivosti/feed/", "https://nova.rs/magazin/feed/",
         "https://www.b92.net/info/rss/zivot.xml", "https://www.b92.net/rss/zivot", "https://mondo.rs/rss/644/Zabava", "https://noizz.rs/rss", "https://www.espreso.co.rs/rss/zanimljivosti",
         "https://www.mondo.rs/rss/Zanimljivosti", "https://www.alo.rs/rss/zanimljivosti", "https://www.b92.net/rss/zanimljivosti", "https://trends.google.com/trending/rss?geo=RS",
         "https://www.youtube.com/feeds/videos.xml?chart=mostPopular", "https://9gag.com/rss", "https://www.reddit.com/r/serbia/top.json?t=day&limit=5"]
for u in cands:
    c, b = get(u)
    n = b.count("<item>") + b.count("<entry>")
    ts = re.findall(r"<title>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</title>", b)[1:5]
    L.append(f"\n{u}: {c} items={n}")
    for t in ts: L.append(f"    {t[:90]}")
open(f"{OUT}/index.txt", "w").write("\n".join(L) + "\n"); print("\n".join(L))

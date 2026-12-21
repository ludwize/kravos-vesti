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
for u in ["https://lemmy.world/api/v3/post/list?community_name=funny@lemmy.world&sort=TopDay&limit=8",
          "https://lemmy.world/api/v3/post/list?community_name=memes@lemmy.world&sort=TopDay&limit=8",
          "https://lemmy.world/api/v3/post/list?community_name=interestingasfuck@lemmy.world&sort=TopDay&limit=5",
          "https://lemmy.world/api/v3/post/list?community_name=nextfuckinglevel@lemmy.world&sort=TopDay&limit=5",
          "https://lemmy.world/api/v3/post/list?community_name=mademesmile@lemmy.world&sort=TopDay&limit=5",
          "https://lemmy.world/api/v3/post/list?community_name=videos@lemmy.world&sort=TopDay&limit=5"]:
    c, b = get(u, "app")
    L.append(f"\n{u}: {c}")
    if c == 200:
        for x in json.loads(b)["posts"]:
            q = x["post"]; L.append(f"  {x['counts']['score']:>5} nsfw={q.get('nsfw')} url={str(q.get('url',''))[:70]} thumb={'y' if q.get('thumbnail_url') else 'n'} | {q['name'][:70]}")
c, b = get("https://trends.google.com/trending/rss?geo=RS")
L.append("\nTRENDS raw:\n" + b[:2500])
for u in ["https://www.reddit.com/r/funny/top/.rss?t=day&limit=5", "https://www.reddit.com/r/funny.rss"]:
    c, b = get(u, "app"); L.append(f"{u}: {c} {b[:100]!r}")
open(f"{OUT}/index.txt", "w").write("\n".join(L) + "\n"); print("\n".join(L))

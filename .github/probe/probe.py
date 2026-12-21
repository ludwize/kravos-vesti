#!/usr/bin/env python3
import os, re, sys, urllib.request
OUT = sys.argv[1]; os.makedirs(OUT, exist_ok=True)
L = []
def get(u):
    try:
        with urllib.request.urlopen(urllib.request.Request(u, headers={"User-Agent": "Mozilla/5.0 (Linux; Android 14) Chrome/124 Mobile"}), timeout=20) as r: return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e: return e.code, ""
    except Exception as e: return -1, str(e)[:100]
for u in ["https://www.telegraf.rs/rss/zabava", "https://www.telegraf.rs/rss/zabava/viralno", "https://www.telegraf.rs/rss/viralno", "https://www.telegraf.rs/rss/zabava/zanimljivosti",
          "https://www.blic.rs/rss/Zabava/Viralno", "https://www.blic.rs/rss/Viralno", "https://www.espreso.rs/rss/zabava", "https://www.espreso.rs/rss/viralno", "https://www.espreso.co.rs/rss/viralno",
          "https://www.kurir.rs/rss/zabava", "https://www.kurir.rs/rss/zanimljivosti/viralno", "https://www.kurir.rs/rss/stars/viralno", "https://mondo.rs/rss/Zabava/Viralno", "https://mondo.rs/rss/viralno",
          "https://www.b92.net/info/rss/zivot.xml", "https://nova.rs/tag/viralno/feed/", "https://nova.rs/magazin/viralno/feed/", "https://n1info.rs/tag/viralno/feed/", "https://www.danas.rs/tag/viralno/feed/",
          "https://www.alo.rs/rss/zabava", "https://www.alo.rs/rss/viralno", "https://www.informer.rs/rss/zabava", "https://www.24sata.hr/feeds/fun.xml", "https://www.index.hr/rss/magazin",
          "https://www.dailydot.com/feed/", "https://www.upworthy.com/feeds/feed.rss", "https://knowyourmeme.com/newsfeed.rss", "https://www.thechive.com/feed/", "https://www.someecards.com/rss/"]:
    c, b = get(u)
    items = re.findall(r"<item>(.*?)</item>", b, re.S) or re.findall(r"<entry>(.*?)</entry>", b, re.S)
    L.append(f"\n{u}: {c} items={len(items)}")
    for it in items[:5]:
        t = re.search(r"<title>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</title>", it, re.S); d = re.search(r"<pubDate>(.*?)</pubDate>", it)
        L.append(f"    {(d.group(1)[5:22] if d else '?'):17} {t.group(1)[:85] if t else ''}")
open(f"{OUT}/index.txt", "w").write("\n".join(L) + "\n")

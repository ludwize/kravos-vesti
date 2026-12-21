#!/usr/bin/env python3
"""Build the web edition from live feeds and screenshot Zabava (Reddit answered from a fixture, and live)."""
import asyncio, collections, json, os, subprocess, sys, time, traceback
OUT = sys.argv[1]; os.makedirs(OUT, exist_ok=True)
L = []
def post(i, sub, title, score, w, h, video=False, gallery=False):
    d = dict(id=f"t{i}", title=title, subreddit=sub, score=score, permalink=f"/r/{sub}/comments/t{i}/x/", created_utc=time.time() - i * 1800,
             over_18=False, stickied=False, spoiler=False, is_video=video, post_hint="hosted:video" if video else "image", domain="v.redd.it" if video else "i.redd.it",
             url=f"https://i.redd.it/x{i}.jpg", thumbnail="self")
    img = f"https://picsum.photos/id/{10 + i}/{w}/{h}"
    if gallery:
        d.update(is_gallery=True, gallery_data=dict(items=[dict(media_id="m1")]), media_metadata=dict(m1=dict(s=dict(u=img, x=w, y=h))), post_hint="")
    else:
        d["preview"] = dict(images=[dict(source=dict(url=img, width=w, height=h), resolutions=[dict(url=img, width=min(w, 640), height=int(h * min(w, 640) / w))])])
    return dict(kind="t3", data=d)
FIX = dict(data=dict(children=[post(1, "funny", "My cat discovered the printer and now we have a new office manager", 48211, 1080, 1350),
    post(2, "BeAmazed", "This guy built a working rollercoaster in his backyard", 31877, 1280, 720, video=True),
    post(3, "MadeMeSmile", "Grandma finally learned how to use video calls", 22104, 1200, 1500, gallery=True),
    post(4, "interestingasfuck", "Lava meeting the ocean at night", 18733, 1600, 900),
    post(5, "AnimalsBeingDerps", "Dog forgets how stairs work", 15002, 900, 1600, video=True),
    post(6, "funny", "Sign at my local hardware store", 9032, 1000, 1000),
    dict(kind="t3", data=dict(id="nsfw", title="nope", over_18=True, permalink="/r/x/1/", score=99999))]))
try:
    r = subprocess.run("python3 web/build.py /tmp/site && cp web/index.html /tmp/site/", shell=True, capture_output=True, text=True)
    L.append(r.stdout[-800:] + r.stderr[-1500:])
    d = json.load(open("/tmp/site/data.json"))
    names = {k: v["name"] for k, v in d["sources"].items()}
    L.append("reddit source entry: " + json.dumps(d["sources"].get("reddit"))[:300])
    lst = d["sections"].get("ZABAVA", [])
    c = collections.Counter(x for st in lst for a in st["a"] for x in a["c"])
    srcs = collections.Counter(names.get(a["s"], a["s"]) for st in lst for a in st["a"])
    imgs = sum(1 for st in lst if st["a"][0]["i"])
    L.append(f"\nZABAVA: {len(lst)} posts, {imgs} with image; cats {dict(c)}; sources {dict(srcs)}")
    for st in lst[:40]: L.append(f"   [{','.join(st['a'][0]['c'])}] {names.get(st['a'][0]['s'])}: {st['a'][0]['t'][:90]}")
    L.append("LJUBIMCI from zabava: " + str(sum(1 for st in d["sections"].get("LJUBIMCI", []) for a in st["a"] if a["s"].startswith("telegrafz"))))
    pi = subprocess.run([sys.executable, "-m", "pip", "install", "--quiet", "--user", "--break-system-packages", "playwright"], capture_output=True, text=True)
    if pi.returncode: pi = subprocess.run([sys.executable, "-m", "pip", "install", "--quiet", "--user", "playwright"], capture_output=True, text=True)
    import site, importlib; site.addsitedir(site.getusersitepackages()); importlib.invalidate_caches()
    subprocess.run([sys.executable, "-m", "playwright", "install", "--with-deps", "chromium"], capture_output=True)
    srv = subprocess.Popen(["python3", "-m", "http.server", "8765", "-d", "/tmp/site"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(2)
    from playwright.async_api import async_playwright
    async def main():
        async with async_playwright() as p:
            b = await p.chromium.launch(); errs = []
            for name, w, h in [("desk", 1366, 900), ("mob", 390, 844)]:
                for live in (False, True):
                    pg = await b.new_page(viewport={"width": w, "height": h})
                    pg.on("pageerror", lambda e: errs.append(str(e)))
                    if not live:
                        await pg.route("**/*reddit.com/**", lambda route: route.fulfill(status=200, content_type="application/json", body=json.dumps(FIX)))
                    await pg.route("**/raw.githubusercontent.com/**", lambda route: route.abort())
                    tag = "fix" if not live else "live"
                    await pg.goto("http://localhost:8765/index.html#/zabava"); await pg.wait_for_timeout(4000)
                    await pg.screenshot(path=f"{OUT}/{name}-zabava-{tag}.png")
                    if not live:
                        n = await pg.locator(".fun .post").count(); L.append(f"{name}: {n} cards; reddit cards {await pg.locator('.fun .post .votes').count()}")
                        await pg.screenshot(path=f"{OUT}/{name}-zabava-full.png", full_page=True, clip=None) if name == "mob" else None
                        await pg.click("#catbtn"); await pg.wait_for_timeout(400); await pg.screenshot(path=f"{OUT}/{name}-zabava-menu.png")
                        await pg.keyboard.press("Escape")
                        await pg.goto("http://localhost:8765/index.html#/zabava/video_z"); await pg.wait_for_timeout(1200); await pg.screenshot(path=f"{OUT}/{name}-zabava-video.png")
                        await pg.goto("http://localhost:8765/index.html#/zabava?n"); await pg.wait_for_timeout(1200); await pg.screenshot(path=f"{OUT}/{name}-zabava-new.png")
                        await pg.goto("http://localhost:8765/index.html#/danas"); await pg.wait_for_timeout(1500)
                        await pg.evaluate("window.scrollTo(0, document.body.scrollHeight)"); await pg.wait_for_timeout(800); await pg.screenshot(path=f"{OUT}/{name}-danas-bottom.png")
                    else:
                        L.append(f"{name} live foot: " + (await pg.inner_text("#foot"))[:300])
                    await pg.close()
            L.append(f"page errors: {errs}")
            await b.close()
    asyncio.run(main()); srv.terminate()
except Exception:
    L.append(traceback.format_exc())
open(f"{OUT}/index.txt", "w").write("\n".join(L) + "\n"); print("\n".join(L))

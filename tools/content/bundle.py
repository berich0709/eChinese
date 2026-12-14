#!/usr/bin/env python3
"""
把选课表里的后端课程打进安装包（docs/sop/24 第 9 节）：第一次打开就有内容，不用先下载。

读 local.properties（或环境变量）的 API_BASE_URL 与 COURSE_SLOTS，从后端拉：
  catalog.json                                  课程目录（只保留选课表里的课）
  <packId>@<contentVersion>/manifest.json       包清单
  <packId>@<contentVersion>/entry.json          整门课（校验 sha256 = manifest.entryHash）
  <packId>@<contentVersion>/knowledge.json      字词快照（课程没引用字词时没有）
写到 androidApp/src/main/assets/learn-bundle/，另写 index.json（来源地址、拉取时间、课程列表）。
图片 / 音频不打包（体积大，由 App 按需加载并预取）。

用法：python3 tools/content/bundle.py            # 用 local.properties
     API_BASE_URL=... COURSE_SLOTS=... python3 tools/content/bundle.py
没有配置服务器时清空目录并退出 0（App 退回纯网络 + 缓存）。
"""
import hashlib, json, os, shutil, ssl, sys, time, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "androidApp/src/main/assets/learn-bundle")


def prop(key):
    if os.environ.get(key):
        return os.environ[key].strip()
    path = os.path.join(ROOT, "local.properties")
    if os.path.exists(path):
        for line in open(path, encoding="utf-8"):
            if line.strip().startswith(key + "="):
                return line.split("=", 1)[1].strip()
    return ""


def fetch(url):
    # 预发是自签名 IP 证书：只用于拉公开课程内容，不带任何凭证
    ctx = ssl.create_default_context()
    if url.startswith("https://") and os.environ.get("BUNDLE_VERIFY_TLS") != "1":
        ctx.check_hostname = False
        ctx.verify_mode = ssl.CERT_NONE
    with urllib.request.urlopen(url, context=ctx, timeout=30) as r:
        return r.status, r.read()


def main():
    global OUT
    base = prop("API_BASE_URL").rstrip("/")
    slots = {}
    for part in prop("COURSE_SLOTS").replace(";", ",").split(","):
        if "=" in part and "/" in part.split("=", 1)[0]:
            k, v = part.split("=", 1)
            slots[k.strip()] = v.strip()
    if not base or not slots:
        shutil.rmtree(OUT, ignore_errors=True)
        print("没有配置 API_BASE_URL / COURSE_SLOTS：不打包课程")
        return 0
    # 先写临时目录，全部成功再替换：拉取失败（没网、服务器不通）时保留上一次打包的内容，不让构建失败
    final, OUT = OUT, OUT + ".tmp"
    shutil.rmtree(OUT, ignore_errors=True)
    os.makedirs(OUT)
    wanted = set(slots.values())
    courses, cursor = [], None
    while True:
        url = f"{base}/v1/catalog/courses?subject=zh&limit=100" + (f"&cursor={cursor}" if cursor else "")
        _, body = fetch(url)
        page = json.loads(body)
        courses += page.get("courses", [])
        cursor = page.get("nextCursor")
        if not cursor:
            break
    kept = [c for c in courses if c["courseId"] in wanted and c.get("activeVersion")]
    missing = wanted - {c["courseId"] for c in kept}
    if missing:
        print("警告：选课表里这些课在后端目录里没有已发布版本，跳过：", ", ".join(sorted(missing)))
    with open(os.path.join(OUT, "catalog.json"), "w", encoding="utf-8") as f:
        json.dump({"courses": kept, "nextCursor": None}, f, ensure_ascii=False)
    total = 0
    packs = []
    for c in kept:
        pack, ver = c["packId"], c["activeVersion"]["contentVersion"]
        d = os.path.join(OUT, f"{pack}@{ver}")
        os.makedirs(d)
        prefix = f"{base}/v1/delivery/packs/{pack}/versions/{ver}"
        _, manifest = fetch(prefix)
        _, entry = fetch(prefix + "/entry")
        m = json.loads(manifest)
        # v5：校验值在 artifacts[role].hash；v4：entryHash / knowledge.hash（兼容本机旧后端）
        arts = {x["role"]: x for x in m.get("artifacts", [])}
        entry_hash = arts.get("entry", {}).get("hash") or m.get("entryHash")
        digest = "sha256:" + hashlib.sha256(entry).hexdigest()
        if digest != entry_hash:
            sys.exit(f"{pack}@{ver} entry 校验失败：{digest} != {entry_hash}")
        open(os.path.join(d, "manifest.json"), "wb").write(manifest)
        open(os.path.join(d, "entry.json"), "wb").write(entry)
        size = len(manifest) + len(entry)
        if "knowledge" in arts or m.get("knowledge"):
            _, knowledge = fetch(prefix + "/knowledge")
            k_hash = arts.get("knowledge", {}).get("hash") or (m.get("knowledge") or {}).get("hash")
            if k_hash and "sha256:" + hashlib.sha256(knowledge).hexdigest() != k_hash:
                sys.exit(f"{pack}@{ver} knowledge 校验失败")
            open(os.path.join(d, "knowledge.json"), "wb").write(knowledge)
            size += len(knowledge)
        total += size
        packs.append({"courseId": c["courseId"], "packId": pack, "contentVersion": ver, "bytes": size})
        print(f"  {c['courseId']}  {c.get('title')}  {pack}@{ver}  {size // 1024} KB")
    index = {"source": base, "fetchedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "slots": slots, "packs": packs}
    with open(os.path.join(OUT, "index.json"), "w", encoding="utf-8") as f:
        json.dump(index, f, ensure_ascii=False, indent=1)
    shutil.rmtree(final, ignore_errors=True)
    os.rename(OUT, final)
    print(f"已打包 {len(packs)} 门课，共 {total // 1024} KB → {os.path.relpath(final, ROOT)}")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except SystemExit:
        raise
    except Exception as e:  # 网络等问题：保留旧包，构建继续
        shutil.rmtree(OUT if OUT.endswith(".tmp") else OUT + ".tmp", ignore_errors=True)
        print(f"警告：课程打包失败（{e.__class__.__name__}: {e}），保留上一次打包的内容")
        sys.exit(0)

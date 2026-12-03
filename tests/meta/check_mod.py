#!/usr/bin/env python3
"""Checks the HMG-API mod folder the build made, before it is signed: mod.json's id, version and fields
as HMG-API reads them (docs/mod-reference.md), every file it names is in the folder, the tile pictures
are 99 x 99 PNGs, the scripts start as the unit's shell, the button bindings and settings.json pass
HMG-API's own checks (engine/ModRuntime.java, app/SettingsForm.java), and nothing but the mod's own
files is there.
Usage: check_mod.py <mod folder>"""
import json
import os
import re
import sys

from PIL import Image

mod = sys.argv[1]
errs = []
mj = json.load(open(os.path.join(mod, "mod.json"), encoding="utf-8"))


def has(rel, what):
    if not isinstance(rel, str) or not rel or rel.startswith("/") or ".." in rel.split("/") or "\\" in rel:
        errs.append("%s: not a path inside the mod: %r" % (what, rel))
        return False
    if not os.path.isfile(os.path.join(mod, rel)):
        errs.append("%s: %s is not in the mod" % (what, rel))
        return False
    return True


mid = mj.get("id")
if not isinstance(mid, str) or not re.fullmatch(r"[a-z0-9][a-z0-9-]{0,63}", mid) or mid == "hmgapi":
    errs.append("id %r is not a mod id ([a-z0-9][a-z0-9-]{0,63}, not hmgapi)" % mid)
if os.path.basename(os.path.normpath(mod)) != mid:
    errs.append("the folder is not named by the id")
if not isinstance(mj.get("version"), str) or not re.fullmatch(r"\d+\.\d+\.\d+", mj["version"]):
    errs.append("version %r is not x.y.z" % mj.get("version"))
for k in ("name", "description"):
    if not isinstance(mj.get(k), str) or not mj[k].strip() or "\n" in mj[k]:
        errs.append('"%s" is one line of text' % k)
if not isinstance(mj.get("authors"), list) or not all(isinstance(a, str) for a in mj["authors"]):
    errs.append('"authors" is a list of names')
if "repo" in mj and not str(mj["repo"]).startswith("https://"):
    errs.append('"repo" is an https:// link')

packages = set()
for a in mj.get("apps", []):
    if has(a.get("apk"), "apps"):
        packages.add(a.get("package"))
    if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+", str(a.get("package"))):
        errs.append("apps: package %r" % a.get("package"))

prov = mj.get("provides", {})
for e in prov.get("launcher", []):
    if e.get("package") not in packages:
        errs.append("launcher: %s is not one of the mod's apps" % e.get("package"))
    if not str(e.get("class", "")).strip():
        errs.append("launcher: no class")
    for k in ("icon", "icon_night", "icon_disabled", "icon_disabled_night"):
        if k in e and has(e[k], "launcher " + k):
            im = Image.open(os.path.join(mod, e[k]))
            if im.format != "PNG" or im.size != (99, 99) or im.mode != "RGBA":
                errs.append("launcher %s: %s is %s %s %s, not a 99 x 99 RGBA PNG" % (k, e[k], im.format, im.size, im.mode))
for s in prov.get("star_key", []):
    a = s.get("activity")
    if not s.get("id") or not (a or s.get("broadcast")):
        errs.append("star_key: needs an id and an activity or a broadcast")
    if a and (a.get("package") not in packages or not a.get("class")):
        errs.append("star_key %s: activity is not one of the mod's apps" % s.get("id"))

# settings.json: the page HMG-API's app shows for the mod (Mods, the mod, Settings)
settings = {}
sp = os.path.join(mod, "settings.json")
if os.path.isfile(sp):
    sj = json.load(open(sp, encoding="utf-8"))
    if not isinstance(sj.get("settings"), list):
        errs.append('settings.json: "settings" is a list')
    for st in sj.get("settings", []):
        k, t = st.get("key"), st.get("type", "text")
        if not isinstance(k, str) or not re.fullmatch(r"[A-Za-z0-9_]+", k) or k in settings:
            errs.append("settings.json: key %r" % k)
            continue
        if t not in ("toggle", "choice", "text", "number"):
            errs.append("settings.json %s: type %r" % (k, t))
        if not str(st.get("title", "")).strip():
            errs.append("settings.json %s: no title" % k)
        values = None
        if t == "choice":
            opts = st.get("options")
            values = [o.get("value") for o in opts] if isinstance(opts, list) else []
            if not values or not all(isinstance(v, str) and v and str(o.get("title", "")).strip() for v, o in zip(values, opts)):
                errs.append("settings.json %s: a choice needs options, each with a value and a title" % k)
            if st.get("default") not in values:
                errs.append("settings.json %s: the default %r is not one of its options" % (k, st.get("default")))
        settings[k] = values

# buttons (mod.json "input"), as HMG-API's engine takes them; open is one of the mod's activities
KEYS = {"power", "home", "map", "navi", "radio", "media", "custom", "setup", "phone", "seek_up", "seek_down", "volume_up", "volume_down",
        "volume_knob_up", "volume_knob_down", "tune_up", "tune_down", "tune_enter", "apps", "mymenu", "info", "dest", "fmam", "fm", "am",
        "xm", "dmb", "ev", "nmode", "mood_lamp", "performance_gauge", "channel_up", "channel_down", "mode", "mute", "ptt", "ptt_rear",
        "wheel_custom", "call", "connect", "poi", "sos"}
slots = set()
for b in mj.get("input", []):
    what = "input %s %s" % (b.get("key"), b.get("press", "short"))
    press, when, op = b.get("press", "short"), b.get("when"), b.get("open")
    if b.get("key") not in KEYS:
        errs.append("%s: not a button HMG-API knows" % what)
    if press not in ("short", "hold", "down"):
        errs.append("%s: press is short, hold or down" % what)
    if press == "hold" and b.get("stock") == "keep":
        errs.append("%s: a hold always takes the car's hold; leave out stock" % what)
    if b.get("key") in ("sos", "power") and press != "down" and b.get("stock", "replace" if press == "hold" else "keep") == "replace":
        errs.append("%s: that button stays the car's" % what)
    if not (b.get("broadcast") or op or b.get("send")):
        errs.append("%s: needs broadcast, open or send" % what)
    if b.get("broadcast") is not None and not re.fullmatch(r"[A-Za-z0-9_.]{1,100}", str(b.get("broadcast"))):
        errs.append("%s: broadcast is an action name" % what)
    if op is not None and (not isinstance(op, str) or "/" not in op or op.split("/")[0] not in packages or not op.split("/", 1)[1]):
        errs.append("%s: open is <one of the mod's apps>/<activity>" % what)
    if when is not None:
        m = re.fullmatch(r"(!?)settings\.([A-Za-z0-9_]+)(?:=([A-Za-z0-9_.-]+))?", str(when))
        if not m:
            errs.append("%s: when is settings.<key>, !settings.<key> or settings.<key>=<value>" % what)
        elif m.group(2) not in settings:
            errs.append("%s: when names %s, which settings.json does not have" % (what, m.group(2)))
        elif m.group(3) is not None and settings[m.group(2)] is not None and m.group(3) not in settings[m.group(2)]:
            errs.append("%s: when's %s is not one of %s's options" % (what, m.group(3), m.group(2)))
    slot = (b.get("key"), press, when)
    if slot in slots:
        errs.append("%s: bound twice" % what)
    slots.add(slot)

names = set()
for s in mj.get("services", []):
    n = s.get("name")
    if not isinstance(n, str) or not re.fullmatch(r"[a-z0-9][a-z0-9_-]*", n) or n in names or n.startswith("on-"):
        errs.append("services: name %r" % n)
    names.add(n)
    if has(s.get("script"), "service " + str(n)):
        with open(os.path.join(mod, s["script"]), "rb") as f:
            first = f.readline()
            if first.rstrip(b"\n") != b"#!/system/bin/sh" or b"\r" in f.read():
                errs.append("service %s: %s is not a #!/system/bin/sh script with LF line ends" % (n, s["script"]))
    if s.get("user", "root") not in ("root", "system", "app"):
        errs.append("service %s: user %r" % (n, s.get("user")))
    if s.get("start", "android") not in ("android", "boot", "manual"):
        errs.append("service %s: start %r" % (n, s.get("start")))
    if not isinstance(s.get("restart", True), bool):
        errs.append("service %s: restart is true or false" % n)

# nothing in the folder but what mod.json names (and mod.json): no stray files get signed and shipped
named = {"mod.json"} | ({"settings.json"} if os.path.isfile(sp) else set()) | {a["apk"] for a in mj.get("apps", [])} | {s["script"] for s in mj.get("services", []) if "script" in s}
for e in prov.get("launcher", []):
    named |= {e[k] for k in ("icon", "icon_night", "icon_disabled", "icon_disabled_night") if k in e}
for d, _, fs in os.walk(mod):
    for f in fs:
        rel = os.path.relpath(os.path.join(d, f), mod).replace(os.sep, "/")
        if rel.startswith("META-HMGAPI/"):
            errs.append("already signed: %s" % rel)
        elif rel not in named:
            errs.append("a file mod.json does not name: %s" % rel)

if errs:
    sys.exit("the HMG-API mod would not install as meant:\n  " + "\n  ".join(errs))
print("mod.json ok: %s %s, %d app, %d tile, %d star key action, %d button bindings, %d setting, %d service" % (
    mid, mj["version"], len(mj.get("apps", [])), len(prov.get("launcher", [])), len(prov.get("star_key", [])),
    len(mj.get("input", [])), len(settings), len(mj.get("services", []))))

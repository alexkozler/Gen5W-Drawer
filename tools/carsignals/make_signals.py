#!/usr/bin/env python3
"""Writes CarSignals.java from car-files/camera-signals.txt, which is not in git and never published:
the car's own names for the signals the rear-camera check (Camera.java) listens for, and for the class
and method that read the car's reverse status.

The file has one NAME=value line for each name below (blank lines and lines starting with # are
skipped). Each name must be there once, and each value must look like a Java name (letters, digits,
_ and dots). Anything else stops the build: a drawer that could not see the camera would not be safe.
The build also stops if one of the values turns up in a file that goes into git, so they stay local.

    python3 make_signals.py <camera-signals.txt> <out CarSignals.java> <repo>
"""
import os
import re
import sys

NAMES = [
    ("REVERSE_ON", "broadcast: reversing"),
    ("REVERSE_OFF", "broadcast: not reversing"),
    ("SURROUND_ON", "broadcast: surround view on"),
    ("SURROUND_OFF", "broadcast: surround view off"),
    ("PARKING_ON", "broadcast: parking view on"),
    ("PARKING_OFF", "broadcast: parking view off"),
    ("WINDOW", "broadcast: an activity's window shown or hidden"),
    ("WINDOW_COMPONENT", "its extra: which activity (a ComponentName)"),
    ("WINDOW_VISIBLE", "its extra: whether it shows now (a boolean)"),
    ("STATUS_CLASS", "the class that reads the reverse status (made with a Context)"),
    ("STATUS_METHOD", "its method: no arguments, returns a Boolean"),
]
VALUE = re.compile(r"[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)*")
# What goes into git (and the sticks): none of it may name a value.
CHECKED = ["app", "pkg", "hmgapi", "stick", "tests", "tools", "README.md", "build.sh", ".gitignore", ".gitattributes"]


def die(msg):
    print("camera signals: " + msg + " (README.md, Building from source)", file=sys.stderr)
    sys.exit(1)


def read(path):
    known = dict(NAMES)
    vals = {}
    try:
        lines = open(path, encoding="utf-8").read().splitlines()
    except OSError as e:
        die("cannot read %s: %s" % (path, e))
    for n, line in enumerate(lines, 1):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        k, sep, v = line.partition("=")
        k, v = k.strip(), v.strip()
        if not sep or k not in known:
            die("%s line %d: not one of the names" % (path, n))
        if k in vals:
            die("%s line %d: %s is there twice" % (path, n, k))
        if not VALUE.fullmatch(v):
            die("%s line %d: %s does not look like a Java name" % (path, n, k))
        vals[k] = v
    missing = [k for k, _ in NAMES if k not in vals]
    if missing:
        die("%s is missing %s" % (path, ", ".join(missing)))
    return vals


def check_repo(repo, vals):
    found = []
    for top in CHECKED:
        p = os.path.join(repo, top)
        files = [p] if os.path.isfile(p) else [os.path.join(d, f) for d, _, fs in os.walk(p) for f in fs]
        for f in files:
            try:
                data = open(f, "rb").read()
            except OSError:
                continue
            for k, v in vals.items():
                if v.encode() in data:
                    found.append("%s names %s" % (os.path.relpath(f, repo), k))
    if found:
        die("the values must stay in car-files/: " + "; ".join(sorted(found)))


def main():
    if len(sys.argv) != 4:
        die("usage: make_signals.py <camera-signals.txt> <out CarSignals.java> <repo>")
    src, out, repo = sys.argv[1:]
    vals = read(src)
    check_repo(repo, vals)
    body = ["package com.gen5w.drawer;", "",
            "/** Made by build.sh from car-files/camera-signals.txt, which is not published (README.md, Building from source). */",
            "final class CarSignals {",
            "    private CarSignals() {}", ""]
    for k, what in NAMES:
        body.append("    /** %s */" % what)
        body.append('    static final String %s = "%s";' % (k, vals[k]))
    body.append("}")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8", newline="\n") as fh:
        fh.write("\n".join(body) + "\n")
    print("camera signals: %d names from %s" % (len(vals), os.path.basename(src)))


if __name__ == "__main__":
    main()

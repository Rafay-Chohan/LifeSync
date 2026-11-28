#!/usr/bin/env python3
"""Prints the size of built APKs and what's inside them (code, resources, native libs...).

Usage (from the repo root):
  ./gradlew assembleDebug assembleRelease
  python3 tools/apk-size/size_report.py

Optionally compare against another APK:
  python3 tools/apk-size/size_report.py path/to/other.apk
"""
import glob
import os
import sys
import zipfile
from collections import Counter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


def bucket(name):
    if name.endswith(".dex"):
        return "code (dex)"
    if name.startswith("lib/"):
        return "native libs"
    if name.startswith("res/") or name == "resources.arsc":
        return "resources"
    if name.startswith("assets/"):
        return "assets"
    if name.startswith("META-INF/"):
        return "META-INF"
    return "other"


def report(path):
    z = zipfile.ZipFile(path)
    parts = Counter()
    for info in z.infolist():
        parts[bucket(info.filename)] += info.compress_size
    print(f"\n{os.path.relpath(path, ROOT)}")
    print(f"  file size: {os.path.getsize(path) / 1e6:.2f} MB")
    for k, v in parts.most_common():
        print(f"  {k:12} {v / 1e6:6.2f} MB")


def main():
    apks = sorted(glob.glob(os.path.join(ROOT, "app/build/outputs/apk/*/*.apk"))) + sys.argv[1:]
    if not apks:
        sys.exit("No APKs found. Build first: ./gradlew assembleDebug assembleRelease")
    for p in apks:
        report(p)


if __name__ == "__main__":
    main()

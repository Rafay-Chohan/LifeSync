#!/usr/bin/env python3
"""READ-ONLY Firestore backup for LifeSync.

This script never writes, updates or deletes anything in Firestore: it only
lists collections, counts documents and reads them.

Usage:
  python export.py --key ~/Documents/lifesync-secrets/key.json --count-only
  python export.py --key ~/Documents/lifesync-secrets/key.json

Output (full export):
  ~/Documents/LifeSync-backups/<UTC timestamp>/
      manifest.json          project, time, per-collection counts, verification
      <Collection>.json      [{"id": "<doc id>", "path": "...", "data": {...}}, ...]

Reads count toward the project's daily free quota (50k reads/day on Spark),
which is shared with the app's users. Run --count-only first.
"""
import warnings
warnings.filterwarnings("ignore")  # silence Python 3.9 EOL / LibreSSL notices from google-auth

import argparse
import datetime
import json
import os
import sys

import firebase_admin
from firebase_admin import credentials, firestore

from fsjson import to_json

DEFAULT_OUT = os.path.expanduser("~/Documents/LifeSync-backups")


def count_docs(col_ref):
    result = col_ref.count().get()
    return int(result[0][0].value)


def export_collection(col_ref, deep):
    """Returns (docs, nested) where nested maps subcollection paths to their docs."""
    docs, nested = [], {}
    for snap in col_ref.stream():
        docs.append({"id": snap.id, "path": snap.reference.path, "data": to_json(snap.to_dict())})
        if deep:
            for sub in snap.reference.collections():
                sub_docs, sub_nested = export_collection(sub, deep)
                nested[f"{snap.reference.path}/{sub.id}"] = sub_docs
                nested.update(sub_nested)
    return docs, nested


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--key", required=True, help="Path to the service-account JSON key (keep it outside the repo)")
    p.add_argument("--out", default=DEFAULT_OUT, help=f"Backup root folder (default {DEFAULT_OUT})")
    p.add_argument("--count-only", action="store_true", help="Only count documents per collection (cheap)")
    p.add_argument("--deep", action="store_true",
                   help="Also look for subcollections under every document (extra reads; LifeSync uses none)")
    args = p.parse_args()

    key_path = os.path.expanduser(args.key)
    repo_root = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
    if os.path.abspath(key_path).startswith(repo_root + os.sep):
        sys.exit("Refusing to run: the key file is inside the repo. Move it outside the project folder.")

    cred = credentials.Certificate(key_path)
    firebase_admin.initialize_app(cred)
    db = firestore.client()
    project = cred.project_id
    print(f"Project: {project}")

    collections = sorted(db.collections(), key=lambda c: c.id)
    counts = {c.id: count_docs(c) for c in collections}
    total = sum(counts.values())
    for name, n in counts.items():
        print(f"  {name:20} {n:>8} docs")
    print(f"  {'TOTAL':20} {total:>8} docs  (~{total} reads for a full export)")

    if args.count_only:
        return

    stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H-%M-%SZ")
    out_dir = os.path.join(os.path.expanduser(args.out), stamp)
    os.makedirs(out_dir, exist_ok=False)

    manifest = {
        "project": project,
        "exported_at_utc": stamp,
        "deep": args.deep,
        "collections": {},
        "subcollections": {},
    }
    ok = True
    for col in collections:
        docs, nested = export_collection(col, args.deep)
        with open(os.path.join(out_dir, f"{col.id}.json"), "w") as f:
            json.dump(docs, f, indent=2, ensure_ascii=False)
        match = len(docs) == counts[col.id]
        ok &= match
        manifest["collections"][col.id] = {"counted": counts[col.id], "exported": len(docs), "match": match}
        for path, sub_docs in nested.items():
            fname = path.replace("/", "__") + ".json"
            with open(os.path.join(out_dir, fname), "w") as f:
                json.dump(sub_docs, f, indent=2, ensure_ascii=False)
            manifest["subcollections"][path] = {"file": fname, "exported": len(sub_docs)}
        print(f"  exported {col.id:20} {len(docs):>8}  {'OK' if match else 'MISMATCH (data changed during export?)'}")

    manifest["verified"] = ok
    with open(os.path.join(out_dir, "manifest.json"), "w") as f:
        json.dump(manifest, f, indent=2)

    print(f"\nBackup written to: {out_dir}")
    print("Verification:", "PASSED" if ok else "FAILED - re-run the export")
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()

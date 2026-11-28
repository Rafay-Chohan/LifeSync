#!/usr/bin/env python3
"""Restore a LifeSync backup made by export.py.  EMERGENCY USE ONLY.

Safe by default:
  * Without --apply it is a DRY RUN: it only reads Firestore and reports what it
    *would* do. Nothing is written.
  * With --apply it only CREATES documents that are missing (same document IDs).
    Existing documents are never touched unless you also pass --overwrite.
  * It never deletes anything.
  * --apply asks you to type the project ID before writing.

Usage:
  python restore.py --key KEY --backup ~/Documents/LifeSync-backups/<stamp>
  python restore.py --key KEY --backup <dir> --collections Tasks Logs
  python restore.py --key KEY --backup <dir> --apply            # create missing docs
  python restore.py --key KEY --backup <dir> --apply --overwrite  # also reset changed docs
"""
import warnings
warnings.filterwarnings("ignore")  # silence Python 3.9 EOL / LibreSSL notices from google-auth

import argparse
import json
import os
import sys

import firebase_admin
from firebase_admin import credentials, firestore

from fsjson import from_json, to_json

BATCH_LIMIT = 400


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--key", required=True)
    p.add_argument("--backup", required=True, help="Backup folder containing manifest.json")
    p.add_argument("--collections", nargs="*", help="Only these collections (default: all in the backup)")
    p.add_argument("--apply", action="store_true", help="Actually write (default is a dry run)")
    p.add_argument("--overwrite", action="store_true", help="With --apply: also overwrite docs that differ")
    args = p.parse_args()

    backup = os.path.expanduser(args.backup)
    with open(os.path.join(backup, "manifest.json")) as f:
        manifest = json.load(f)

    cred = credentials.Certificate(os.path.expanduser(args.key))
    if cred.project_id != manifest["project"]:
        sys.exit(f"Key is for project {cred.project_id!r} but backup is from {manifest['project']!r}. Aborting.")
    firebase_admin.initialize_app(cred)
    db = firestore.client()

    names = args.collections or list(manifest["collections"].keys())
    plan = []  # (doc_ref, data, action)
    for name in names:
        with open(os.path.join(backup, f"{name}.json")) as f:
            docs = json.load(f)
        missing = changed = same = 0
        for d in docs:
            ref = db.document(d["path"])
            current = ref.get()
            if not current.exists:
                missing += 1
                plan.append((ref, d["data"], "create"))
            elif to_json(current.to_dict()) != d["data"]:
                changed += 1
                if args.overwrite:
                    plan.append((ref, d["data"], "overwrite"))
            else:
                same += 1
        print(f"{name:20} backup={len(docs):>6}  missing={missing:>6}  changed={changed:>6}  identical={same:>6}")

    creates = sum(1 for _, _, a in plan if a == "create")
    overwrites = sum(1 for _, _, a in plan if a == "overwrite")
    print(f"\nWould create {creates} and overwrite {overwrites} documents. Nothing is ever deleted.")

    if not args.apply:
        print("DRY RUN - nothing was written. Re-run with --apply to restore.")
        return
    if not plan:
        print("Nothing to do.")
        return

    typed = input(f"Type the project ID ({manifest['project']}) to confirm writing: ").strip()
    if typed != manifest["project"]:
        sys.exit("Confirmation did not match. Nothing was written.")

    batch, n = db.batch(), 0
    for ref, data, _ in plan:
        batch.set(ref, from_json(data, db))
        n += 1
        if n % BATCH_LIMIT == 0:
            batch.commit()
            batch = db.batch()
    batch.commit()
    print(f"Done: wrote {n} documents.")


if __name__ == "__main__":
    main()

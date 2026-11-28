# Firestore backup tools

Backups for LifeSync's Firestore data, using the Firebase Admin SDK on your machine. Free on the Spark plan.

- `export.py` is **read-only**. It never writes, updates or deletes anything.
- `restore.py` is for emergencies. By default it's a dry run, it only creates missing documents, it never deletes, and it asks for confirmation before it writes.

## One-time setup

1. Firebase console → ⚙️ **Project settings** → **Service accounts** → **Generate new private key**.
2. Save the file **outside this repo**, e.g. `~/Documents/lifesync-secrets/lifesync-key.json`.
   It's an admin key. Never commit or share it. `export.py` refuses to run if the key is inside the repo.
3. Create the Python environment:
   ```bash
   cd tools/firestore-backup && python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
   ```

## Back up

```bash
cd tools/firestore-backup
.venv/bin/python export.py --key ~/Documents/lifesync-secrets/lifesync-key.json --count-only   # check size first
.venv/bin/python export.py --key ~/Documents/lifesync-secrets/lifesync-key.json                # full export
```

Each backup is written to `~/Documents/LifeSync-backups/<UTC time>/`. It holds one JSON file per collection, plus a `manifest.json` with the counts and a verification result. Keep a second copy somewhere else, like cloud storage.

Every document read counts toward the shared free quota of 50k reads per day. That's why you should run `--count-only` first.

## Restore (emergency only)

```bash
.venv/bin/python restore.py --key KEY --backup ~/Documents/LifeSync-backups/<stamp>            # dry run
.venv/bin/python restore.py --key KEY --backup <dir> --apply                                   # create missing docs
.venv/bin/python restore.py --key KEY --backup <dir> --apply --overwrite                       # also reset changed docs
```

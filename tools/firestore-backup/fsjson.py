"""Lossless conversion between Firestore values and JSON.

Plain JSON can't tell a timestamp from a string, so special Firestore types are
wrapped as {"__type": ..., "value": ...}. This lets restore.py write documents
back with exactly the same types they were exported with.
"""
import base64
import datetime

from google.cloud.firestore_v1 import DocumentReference, GeoPoint


def to_json(value):
    if value is None or isinstance(value, (bool, int, float, str)):
        return value
    if isinstance(value, datetime.datetime):
        if value.tzinfo is None:
            value = value.replace(tzinfo=datetime.timezone.utc)
        return {"__type": "timestamp", "value": value.isoformat()}
    if isinstance(value, GeoPoint):
        return {"__type": "geopoint", "value": [value.latitude, value.longitude]}
    if isinstance(value, DocumentReference):
        return {"__type": "reference", "value": value.path}
    if isinstance(value, bytes):
        return {"__type": "bytes", "value": base64.b64encode(value).decode("ascii")}
    if isinstance(value, dict):
        return {k: to_json(v) for k, v in value.items()}
    if isinstance(value, (list, tuple)):
        return [to_json(v) for v in value]
    raise TypeError(f"Unsupported Firestore value type: {type(value)!r}")


def from_json(value, db):
    if isinstance(value, dict):
        kind = value.get("__type")
        if kind == "timestamp":
            return datetime.datetime.fromisoformat(value["value"])
        if kind == "geopoint":
            return GeoPoint(*value["value"])
        if kind == "reference":
            return db.document(value["value"])
        if kind == "bytes":
            return base64.b64decode(value["value"])
        return {k: from_json(v, db) for k, v in value.items()}
    if isinstance(value, list):
        return [from_json(v, db) for v in value]
    return value

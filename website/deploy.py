"""Uploads website/public to the Vercel project bovary-site and deploys it to
production (bovary-app.com). Needs a Vercel token in VERCEL_TOKEN, or a proxy
that adds it.

    python3 website/build.py && python3 website/deploy.py
"""
import hashlib
import json
import os
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

PUBLIC = Path(__file__).resolve().parent / "public"
API = "https://api.vercel.com"
TOKEN = os.environ.get("VERCEL_TOKEN", "proxy")


def call(method, path, body=None, headers=None):
    h = {"Authorization": f"Bearer {TOKEN}"}
    h.update(headers or {})
    req = urllib.request.Request(API + path, data=body, method=method, headers=h)
    with urllib.request.urlopen(req) as r:
        return json.loads(r.read() or b"{}")


def send(f):
    data = f.read_bytes()
    sha = hashlib.sha1(data).hexdigest()
    call("POST", "/v2/files", data, {"x-vercel-digest": sha, "Content-Type": "application/octet-stream"})
    return {"file": f.relative_to(PUBLIC).as_posix(), "sha": sha, "size": len(data)}


with ThreadPoolExecutor(8) as pool:
    files = list(pool.map(send, sorted(p for p in PUBLIC.rglob("*") if p.is_file())))
body = {"name": "bovary-site", "project": "bovary-site", "target": "production", "files": files,
        "projectSettings": {"framework": None, "buildCommand": None, "outputDirectory": None, "installCommand": None}}
d = call("POST", "/v13/deployments?skipAutoDetectionConfirmation=1", json.dumps(body).encode(),
         {"Content-Type": "application/json"})
print(d.get("id"), d.get("url"), d.get("readyState"), d.get("alias"))

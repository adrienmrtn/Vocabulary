"""Uploads website/public to the Vercel project bovary-site and deploys it to
production (bovary-app.com). Needs a Vercel token in VERCEL_TOKEN, or a proxy
that adds it.

    python3 website/build.py && python3 website/deploy.py
"""
import hashlib
import json
import os
import time
import urllib.error
import urllib.request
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


files, held = [], {}
for f in sorted(p for p in PUBLIC.rglob("*") if p.is_file()):
    data = f.read_bytes()
    sha = hashlib.sha1(data).hexdigest()
    held[sha] = data
    files.append({"file": f.relative_to(PUBLIC).as_posix(), "sha": sha, "size": len(data)})
body = json.dumps({"name": "bovary-site", "target": "production", "files": files,
                   "projectSettings": {"framework": None, "buildCommand": None, "outputDirectory": None, "installCommand": None}}).encode()


def deploy():
    return call("POST", "/v13/deployments?skipAutoDetectionConfirmation=1", body, {"Content-Type": "application/json"})


# Vercel names the files it does not have yet: only those are sent, one at a time.
try:
    d = deploy()
except urllib.error.HTTPError as error:
    text = error.read()
    missing = json.loads(text)["error"].get("missing", []) if text[:1] == b"{" else None
    if not missing:
        raise SystemExit(f"{error.code} {text[:300]}")
    print(len(missing), "new files")
    for sha in missing:
        for last in (False, True):
            try:
                call("POST", "/v2/files", held[sha], {"x-vercel-digest": sha, "Content-Type": "application/octet-stream"})
                break
            except urllib.error.HTTPError as error:
                wait = error.headers.get("Retry-After", "")
                if last or not wait.isdigit():
                    name = next(f["file"] for f in files if f["sha"] == sha)
                    raise SystemExit(f"{name}: {error.code} {error.read()[:200]}")
                print("asked to wait", wait, "s", flush=True)
                time.sleep(int(wait) + 5)
        time.sleep(2)  # Faster, and Vercel takes it for an attack.
    d = deploy()
print(d.get("id"), d.get("url"), d.get("readyState"), d.get("alias"))

"""Adds ONE language to the Google Play listing, with its texts and pictures, and leaves every other language alone.
A language already there is refused. The banner and the icon come from the folder, or else from the default language's listing.

    python3 add_listing.py <package> look <language> <folder>      what is online: languages, banner and icon (printed), nothing changed
    python3 add_listing.py <package> add <language> <folder>       folder: title.txt, short_description.txt, full_description.txt,
                                                                   images/phoneScreenshots/*.png [images/featureGraphic.png images/icon.png]
"""
import base64, json, os, pathlib, sys, time, urllib.request
from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

package, mode, language, folder = sys.argv[1:5]
folder = pathlib.Path(folder)
web = AuthorizedSession(service_account.Credentials.from_service_account_info(
    json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"]), scopes=["https://www.googleapis.com/auth/androidpublisher"]))
HOST, PATH = "https://androidpublisher.googleapis.com", f"/androidpublisher/v3/applications/{package}"


def call(method, path, upload=False, **more):
    for wait in (3, 10, 0):
        r = web.request(method, HOST + ("/upload" if upload else "") + PATH + path, timeout=120, **more)
        if r.status_code not in (429, 500, 502, 503, 504) or not wait: break
        time.sleep(wait)
    if r.status_code >= 400:
        sys.exit(f"REFUSED {method} {path[:90]} {r.status_code} {r.text[:900]}\nNothing was published.")
    return r.json() if r.text else {}


at = f"/edits/{call('POST', '/edits')['id']}"
there = {one["language"]: one for one in call("GET", at + "/listings").get("listings", [])}
default = call("GET", at + "/details")["defaultLanguage"]


def pictures(code, kind):
    return call("GET", f"{at}/listings/{code}/{kind}").get("images", [])


def online(kind):
    found = pictures(default, kind)
    return urllib.request.urlopen(found[0]["url"] + ("=s0" if "=" not in found[0]["url"] else ""), timeout=60).read() if found else None


print("online:", len(there), "languages, default", default, "|", language, "is there" if language in there else "is not there")
if mode == "look":
    for kind in ("featureGraphic", "icon"):
        image = online(kind)
        if image:
            t = base64.b64encode(image).decode()
            print(f"SHOT-BEGIN {kind}.png"); print("\n".join(t[i:i + 4000] for i in range(0, len(t), 4000))); print("SHOT-END")
    call("DELETE", at); sys.exit()

if language in there:
    call("DELETE", at); sys.exit("Already there: left alone")
text = lambda name: (folder / f"{name}.txt").read_text(encoding="utf-8").strip()
page = {"language": language, "title": text("title"), "shortDescription": text("short_description"), "fullDescription": text("full_description")}
assert page["title"] and len(page["title"]) <= 30 and 0 < len(page["shortDescription"]) <= 80 and 0 < len(page["fullDescription"]) <= 4000
shots = sorted((folder / "images/phoneScreenshots").glob("*.png"))
assert 2 <= len(shots) <= 8, "phone pictures"
call("PUT", f"{at}/listings/{language}", json=page)
send = lambda kind, data: call("POST", f"{at}/listings/{language}/{kind}?uploadType=media", upload=True, data=data,
                               headers={"Content-Type": "image/png" if data[:4] == b"\x89PNG" else "image/jpeg"})
for shot in shots:
    send("phoneScreenshots", shot.read_bytes())
for kind in ("featureGraphic", "icon"):
    own = folder / "images" / f"{kind}.png"
    data = own.read_bytes() if own.exists() else online(kind)
    if data: send(kind, data)
call("POST", at + ":commit")

at = f"/edits/{call('POST', '/edits')['id']}"
now = {one["language"]: one for one in call("GET", at + "/listings").get("listings", [])}
print("ADDED", language, now[language]["title"], {k: len(pictures(language, k)) for k in ("phoneScreenshots", "featureGraphic", "icon")},
      "| the others unchanged:", all(now.get(k) == v for k, v in there.items()), len(now), "languages")
call("DELETE", at)

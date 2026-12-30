"""Gets the next App Store version ready: the version itself, its « What's new », its build and its iPad pictures.
The texts and the iPhone pictures Apple copies from the version before are left alone. Nothing is ever submitted.

    python3 marketing/ipad/send.py <version> <build, latest or -> [folder of pictures]
"""
import base64, concurrent.futures, hashlib, json, os, pathlib, sys, time, urllib.error, urllib.request
import jwt

SHEET = json.loads((pathlib.Path(__file__).parent / "ipad.json").read_text(encoding="utf-8"))
VERSION, BUILD = sys.argv[1:3]
PICTURES = pathlib.Path(sys.argv[3]) if len(sys.argv) > 3 else None
KIND = "APP_IPAD_PRO_3GEN_129"  # Apple's name for the 13-inch pictures too.
EDITABLE = {"PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", "INVALID_BINARY"}
refused = []


def secret(name):
    return os.environ.get(name, "").strip()


def token():
    if time.time() - token.at > 600:
        raw = secret("ASC_KEY_P8_BASE64") or secret("ASC_KEY_P8")
        key = raw if "BEGIN" in raw else base64.b64decode(raw).decode()
        now = int(time.time())
        token.value = jwt.encode({"iss": secret("ASC_ISSUER_ID"), "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
                                 key.replace("\\n", "\n"), algorithm="ES256", headers={"kid": secret("ASC_KEY_ID")})
        token.at = time.time()
    return token.value


token.at = 0


def call(path, method="GET", kind=None, id=None, attributes=None, relationships=None, raw=None):
    body = raw
    if kind:
        body = {"data": {"type": kind, **({"id": id} if id else {}), **({"attributes": attributes} if attributes else {}),
                         **({"relationships": relationships} if relationships else {})}}
    for attempt in range(4):
        request = urllib.request.Request("https://api.appstoreconnect.apple.com/" + path, method=method, data=json.dumps(body).encode() if body else None,
                                         headers={"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(request, timeout=60) as reply:
                data = reply.read()
                return json.loads(data) if data else {"done": True}
        except urllib.error.HTTPError as error:
            if error.code in (429, 500, 502, 503) and attempt < 3:
                time.sleep(4 * (attempt + 1)); continue
            print("REFUSED", method, path.split("?")[0], error.code, error.read().decode()[:600]); refused.append(path)
            return {}


def one(kind, id):
    return {"data": {"type": kind, "id": id}}


app = call(f"v1/apps?filter[bundleId]={SHEET['app']}")["data"][0]["id"]
versions = call(f"v1/apps/{app}/appStoreVersions?filter[platform]=IOS&limit=5")["data"]
print("before:", [(v["attributes"]["versionString"], v["attributes"]["appStoreState"]) for v in versions])
version = next((v for v in versions if v["attributes"]["versionString"] == VERSION), None)
if version is None:
    waiting = [v["attributes"]["versionString"] for v in versions if v["attributes"]["appStoreState"] in EDITABLE]
    if waiting:
        sys.exit(f"Another version is already being prepared: {waiting}")
    version = call("v1/appStoreVersions", "POST", "appStoreVersions", attributes={"platform": "IOS", "versionString": VERSION, "releaseType": "AFTER_APPROVAL"},
                   relationships={"app": one("apps", app)}).get("data") or sys.exit("The version was not made")
    print("made the version", VERSION)
    time.sleep(15)
if version["attributes"]["appStoreState"] not in EDITABLE:
    sys.exit(f"{VERSION} cannot be changed: {version['attributes']['appStoreState']}")

if BUILD != "-":
    chosen = "" if BUILD == "latest" else f"&filter[version]={BUILD}"
    build = call(f"v1/builds?filter[app]={app}{chosen}&filter[preReleaseVersion.version]={VERSION}&sort=-uploadedDate&limit=1").get("data")
    if not build or build[0]["attributes"]["processingState"] != "VALID":
        sys.exit(f"No valid build {BUILD} of {VERSION}")
    done = call(f"v1/appStoreVersions/{version['id']}/relationships/build", "PATCH", raw=one("builds", build[0]["id"]))
    print("build", build[0]["attributes"]["version"], build[0]["attributes"]["uploadedDate"], "attached" if done else "NOT attached")

languages = {**{locale: code for code, locale in SHEET["locales"].items()}, **SHEET.get("copies", {})}
pages = call(f"v1/appStoreVersions/{version['id']}/appStoreVersionLocalizations?limit=50")["data"]


def upload(group, file):
    image = file.read_bytes()
    spot = call("v1/appScreenshots", "POST", "appScreenshots", attributes={"fileName": file.name, "fileSize": len(image)},
                relationships={"appScreenshotSet": one("appScreenshotSets", group)}).get("data")
    if not spot:
        return None
    for part in spot["attributes"]["uploadOperations"]:
        for attempt in range(4):
            try:
                request = urllib.request.Request(part["url"], method=part["method"], data=image[part["offset"]:part["offset"] + part["length"]],
                                                 headers={h["name"]: h["value"] for h in part["requestHeaders"]})
                urllib.request.urlopen(request, timeout=90).read(); break
            except OSError:
                if attempt == 3: raise
                time.sleep(3)
    call(f"v1/appScreenshots/{spot['id']}", "PATCH", "appScreenshots", spot["id"], {"uploaded": True, "sourceFileChecksum": hashlib.md5(image).hexdigest()})
    return spot["id"]


def language(page):
    locale = page["attributes"]["locale"]
    code = languages.get(locale)
    if code is None:
        return f"{locale}: NOT KNOWN here, left alone"
    done = []
    if page["attributes"].get("whatsNew") != SHEET["notes"][code]:
        call(f"v1/appStoreVersionLocalizations/{page['id']}", "PATCH", "appStoreVersionLocalizations", page["id"], {"whatsNew": SHEET["notes"][code]})
        done.append("notes")
    files = sorted((PICTURES / locale).glob("ipad_*.png")) if PICTURES else []
    if files:
        sets = call(f"v1/appStoreVersionLocalizations/{page['id']}/appScreenshotSets?limit=50").get("data", [])
        group = next((s["id"] for s in sets if s["attributes"]["screenshotDisplayType"] == KIND), None)
        if group:
            old = call(f"v1/appScreenshotSets/{group}/appScreenshots?limit=20").get("data", [])
            if any(not o["attributes"]["fileName"].startswith("ipad_") for o in old):
                return f"{locale}: {done} iPad pictures of someone else are there, left alone"
            for o in old:
                call(f"v1/appScreenshots/{o['id']}", "DELETE")
        else:
            group = call("v1/appScreenshotSets", "POST", "appScreenshotSets", attributes={"screenshotDisplayType": KIND},
                         relationships={"appStoreVersionLocalization": one("appStoreVersionLocalizations", page["id"])}).get("data", {}).get("id")
        for file in files:
            upload(group, file)
        done.append(f"{len(files)} pictures")
    return f"{locale}: {done}"


with concurrent.futures.ThreadPoolExecutor(5) as pool:
    for line in pool.map(language, pages):
        print(line)

# Read again, as Apple holds it.
time.sleep(60 if PICTURES else 3)
print("== CHECK")
now = call(f"v1/apps/{app}/appStoreVersions?filter[versionString]={VERSION}")["data"][0]["attributes"]
held = call(f"v1/appStoreVersions/{version['id']}/build").get("data") or {}
print("version", now["versionString"], now["appStoreState"], now["releaseType"], "| build", held.get("attributes", {}).get("version"))


def check(page):
    a, id = page["attributes"], page["id"]
    counts, states = {}, set()
    for s in call(f"v1/appStoreVersionLocalizations/{id}/appScreenshotSets?limit=50").get("data", []):
        shots = call(f"v1/appScreenshotSets/{s['id']}/appScreenshots?limit=20").get("data", [])
        counts[s["attributes"]["screenshotDisplayType"]] = len(shots)
        states |= {(o["attributes"].get("assetDeliveryState") or {}).get("state") for o in shots}
    empty = [k for k in ("description", "keywords", "supportUrl", "whatsNew") if not a.get(k)]
    return f"{a['locale']:8} notes {'right' if a.get('whatsNew') == SHEET['notes'].get(languages.get(a['locale']), 0) else 'DIFFERENT'} | empty {empty} | {counts} {sorted(map(str, states))}"


pages = call(f"v1/appStoreVersions/{version['id']}/appStoreVersionLocalizations?limit=50")["data"]
with concurrent.futures.ThreadPoolExecutor(5) as pool:
    print("\n".join(pool.map(check, sorted(pages, key=lambda p: p["attributes"]["locale"]))))
sys.exit(bool(refused))

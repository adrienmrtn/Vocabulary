"""Compares the App Store texts being prepared with those on sale; « restore » puts back those on sale, language by language.
The « What's new » and the languages not yet on sale are left alone. Nothing is ever submitted.

    python3 marketing/ipad/texts.py <bundle id> compare|restore
"""
import base64, json, os, sys, time, urllib.error, urllib.request
import jwt

BUNDLE, MODE = sys.argv[1:3]
raw = (os.environ.get("ASC_KEY_P8_BASE64") or os.environ.get("ASC_KEY_P8") or "").strip()
key = raw if "BEGIN" in raw else base64.b64decode(raw).decode()
now = int(time.time())
TOKEN = jwt.encode({"iss": os.environ["ASC_ISSUER_ID"].strip(), "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
                   key.replace("\\n", "\n"), algorithm="ES256", headers={"kid": os.environ["ASC_KEY_ID"].strip()})
refused = []


def call(path, body=None):
    request = urllib.request.Request("https://api.appstoreconnect.apple.com/v1/" + path, method="PATCH" if body else "GET",
                                     data=json.dumps(body).encode() if body else None,
                                     headers={"Authorization": "Bearer " + TOKEN, "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(request, timeout=60) as reply:
            return json.loads(reply.read() or b"{}")
    except urllib.error.HTTPError as error:
        print("REFUSED", path.split("?")[0], error.code, error.read().decode()[:400]); refused.append(path)
        return {"data": []}


def pages(path):
    return {p["attributes"]["locale"]: p for p in call(path + "?limit=50")["data"]}


def settle(kind, live, next_, fields):
    for locale in sorted(next_):
        if locale not in live:
            print(f"{locale:8} not on sale yet, left alone"); continue
        old, new = live[locale]["attributes"], next_[locale]["attributes"]
        changed = {f: old.get(f) for f in fields if (old.get(f) or "").strip() != (new.get(f) or "").strip()}
        for f, value in changed.items():
            print(f"{locale:8} {f}: on sale {(value or '')[:110]!r} | prepared {(new.get(f) or '')[:110]!r}")
        if changed and MODE == "restore":
            call(f"{kind}/{next_[locale]['id']}", {"data": {"type": kind, "id": next_[locale]["id"], "attributes": changed}})
            print("BACK", json.dumps({locale: changed}, ensure_ascii=False))


app = call(f"apps?filter[bundleId]={BUNDLE}")["data"][0]["id"]
versions = call(f"apps/{app}/appStoreVersions?filter[platform]=IOS&limit=5")["data"]
live = next(v for v in versions if v["attributes"]["appStoreState"] == "READY_FOR_SALE")
next_ = next(v for v in versions if v["attributes"]["appStoreState"] == "PREPARE_FOR_SUBMISSION")
print(live["attributes"]["versionString"], "->", next_["attributes"]["versionString"], MODE)
settle("appStoreVersionLocalizations", pages(f"appStoreVersions/{live['id']}/appStoreVersionLocalizations"),
       pages(f"appStoreVersions/{next_['id']}/appStoreVersionLocalizations"), ["description", "keywords", "promotionalText", "supportUrl", "marketingUrl"])
infos = call(f"apps/{app}/appInfos")["data"]
print([i["attributes"].get("appStoreState") for i in infos])
on_sale = next((i for i in infos if i["attributes"].get("appStoreState") == "READY_FOR_SALE"), None)
ready = next((i for i in infos if i["attributes"].get("appStoreState") == "PREPARE_FOR_SUBMISSION"), None)
if on_sale and ready:
    settle("appInfoLocalizations", pages(f"appInfos/{on_sale['id']}/appInfoLocalizations"),
           pages(f"appInfos/{ready['id']}/appInfoLocalizations"), ["name", "subtitle", "privacyPolicyUrl"])
sys.exit(bool(refused))

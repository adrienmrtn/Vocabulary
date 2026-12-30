"""Google Play, with the service account: python3 play_release.py <package> read
or: python3 play_release.py <package> production <version code> <notes.json>
The second gives everyone a version that Google already holds, with its release notes (Play language → text)."""
import json, os, sys, time
from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

package, mode = sys.argv[1:3]
web = AuthorizedSession(service_account.Credentials.from_service_account_info(
    json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"]), scopes=["https://www.googleapis.com/auth/androidpublisher"]))
HOME = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{package}"


def call(method, path, **more):
    for wait in (3, 10, 0):
        r = web.request(method, HOME + path, timeout=120, **more)
        if r.status_code not in (429, 500, 502, 503, 504) or not wait: break
        time.sleep(wait)
    if r.status_code >= 400:
        print("REFUSED", method, path.split("?")[0][:80], r.status_code, r.text[:900]); return None
    return r.json() if r.text else {}


def show(at):
    for t in (call("GET", at + "/tracks") or {}).get("tracks", []):
        for one in t.get("releases", []) or [{}]:
            print("track", t["track"], one.get("status"), one.get("versionCodes"), one.get("name"), "notes:", len(one.get("releaseNotes", [])), one.get("userFraction", ""))


edit = call("POST", "/edits")
if not edit: sys.exit("no edit")
at = f"/edits/{edit['id']}"
show(at)
listings = (call("GET", at + "/listings") or {}).get("listings", [])
if mode == "read":
    where = call("GET", at + "/countryAvailability/production")
    if where: print("countries", len(where.get("countries", [])), "rest of world", where.get("restOfWorld"), "CN" in [c["countryCode"] for c in where.get("countries", [])])
    print("details", {k: bool(v) for k, v in (call("GET", at + "/details") or {}).items()})
    for one in listings:
        n = {k: len((call("GET", f"{at}/listings/{one['language']}/{k}") or {}).get("images", [])) for k in ("icon", "featureGraphic", "phoneScreenshots")}
        print("listing", one["language"], "|", one.get("title"), "|", len(one.get("shortDescription", "")), len(one.get("fullDescription", "")), n)
    call("DELETE", at)
    for one in (call("GET", "/reviews?maxResults=100") or {}).get("reviews", []):
        said = one["comments"][0]["userComment"]
        print("review", said["starRating"], said.get("reviewerLanguage"), said.get("appVersionName"), time.strftime("%F", time.gmtime(int(said["lastModified"]["seconds"]))), said["text"][:400].replace("\n", " "))
    for one in (call("GET", "/subscriptions?pageSize=100") or {}).get("subscriptions", []):
        print("subscription", one["productId"], [(p["basePlanId"], p.get("state"), len(p.get("regionalConfigs", []))) for p in one.get("basePlans", [])], "texts", len(one.get("listings", [])))
        for p in one.get("basePlans", []):
            for o in (call("GET", f"/subscriptions/{one['productId']}/basePlans/{p['basePlanId']}/offers") or {}).get("subscriptionOffers", []):
                print("   offer", p["basePlanId"], o["offerId"], o.get("state"))
    sys.exit()

code, notes = sys.argv[3], json.load(open(sys.argv[4], encoding="utf-8"))
there = {one["language"] for one in listings}
texts = [{"language": k, "text": v} for k, v in notes.items() if k in there]
assert texts and all(len(t["text"]) <= 500 for t in texts), "release notes: none, or too long"
if call("PUT", at + "/tracks/production", json={"track": "production", "releases": [
        {"versionCodes": [code], "status": "completed", "releaseNotes": texts}]}) is None:
    call("DELETE", at); sys.exit("NOT RELEASED")
if call("POST", at + ":commit") is None:
    call("DELETE", at); sys.exit("NOT RELEASED")
print("RELEASED", package, code, "languages with notes:", len(texts), "without:", sorted(there - set(notes)))
edit = call("POST", "/edits"); at = f"/edits/{edit['id']}"; show(at); call("DELETE", at)

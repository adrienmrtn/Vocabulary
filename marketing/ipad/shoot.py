"""Captures of the app on an iPad's simulator: python3 marketing/ipad/shoot.py <app> <out> <part> <parts> [languages] [extra]"""
import json, pathlib, subprocess, sys, time

SHEET = json.loads((pathlib.Path(__file__).parent / "ipad.json").read_text(encoding="utf-8"))
app, out, part, parts, wanted, extra = (sys.argv[1:] + ["", ""])[:6]
wide = set(SHEET.get("screens_from", {}))
languages = (wanted.split() or [c for c in SHEET["locales"] if c not in wide])[int(part)::int(parts)]
pages = {**SHEET["args"], **(SHEET["extra"] if extra == "true" else {})}


def sim(*words, quiet=True):
    return subprocess.run(["xcrun", "simctl", *words], capture_output=True, text=True, timeout=400).stdout.strip()


devices = json.loads(sim("list", "devices", "available", "-j"))["devices"]
device = [d["udid"] for k, v in sorted(devices.items()) if "iOS" in k for d in v if d["name"].startswith("iPad Pro 13")][-1]
sim("boot", device); sim("bootstatus", device, "-b")
sim("status_bar", device, "override", "--time", "9:41", "--batteryState", "charged", "--batteryLevel", "100", "--wifiBars", "3")
sim("install", device, app)
sim("launch", device, SHEET["app"], "-skipOnboarding", "-hasOnboarded", "YES"); time.sleep(45)
for code in languages:
    folder = pathlib.Path(out) / code; folder.mkdir(parents=True, exist_ok=True)
    for name, words in {**pages, **SHEET.get("args_for", {}).get(code, {})}.items():
        sim("terminate", device, SHEET["app"])
        launched = sim("launch", device, SHEET["app"], SHEET["language_flag"], code, "-AppleLanguages", f"({code})", *words.split())
        time.sleep(12)
        file = folder / f"{name}.png"
        sim("io", device, "screenshot", str(file))
        alive = launched and subprocess.run(["kill", "-0", launched.split()[-1]], capture_output=True).returncode == 0
        print(code, name, "ok" if alive and file.exists() else "PROBLEM", flush=True)

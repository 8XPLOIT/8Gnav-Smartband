#!/usr/bin/env python3
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST_PATH = ROOT / "watch-app" / "src" / "manifest.json"
GRADLE_PATH = ROOT / "android-bridge" / "app" / "build.gradle.kts"
WATCH_SRC = ROOT / "watch-app" / "src"


def main() -> int:
    manifest = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    watch_pkg = manifest.get("package", "")
    design_width = manifest.get("config", {}).get("designWidth")

    gradle_text = GRADLE_PATH.read_text(encoding="utf-8")
    match = re.search(r'applicationId\s*=\s*"([^"]+)"', gradle_text)
    if not match:
        print("ERROR: applicationId not found in android-bridge/app/build.gradle.kts", file=sys.stderr)
        return 1

    android_pkg = match.group(1)
    if watch_pkg != android_pkg:
        print(f"ERROR: Package mismatch! watch={watch_pkg} android={android_pkg}", file=sys.stderr)
        return 1

    if design_width != 336:
        print(f"ERROR: Expected designWidth=336 for Band 9 Pro, got {design_width}", file=sys.stderr)
        return 1

    required_features = {"system.interconnect", "system.brightness", "system.vibrator"}
    present_features = {item.get("name") for item in manifest.get("features", [])}
    missing = required_features - present_features
    if missing:
        print(f"ERROR: Missing manifest features: {sorted(missing)}", file=sys.stderr)
        return 1

    icon_rel = manifest.get("icon", "").lstrip("/")
    if not (WATCH_SRC / icon_rel).is_file():
        print(f"ERROR: Missing watch icon: {icon_rel}", file=sys.stderr)
        return 1

    expected_arrows = [
        "IDLE.png",
        "STRAIGHT.png",
        "LEFT.png",
        "RIGHT.png",
        "SLIGHT_LEFT.png",
        "SLIGHT_RIGHT.png",
        "UTURN.png",
        "ROUNDABOUT.png",
        "ARRIVE.png",
        "LEFT_RED.png",
        "RIGHT_RED.png",
        "SLIGHT_LEFT_RED.png",
        "SLIGHT_RIGHT_RED.png",
        "UTURN_RED.png",
        "ROUNDABOUT_RED.png",
    ]
    arrows_dir = WATCH_SRC / "common" / "arrows"
    for filename in expected_arrows:
        if not (arrows_dir / filename).is_file():
            print(f"ERROR: Missing arrow asset: common/arrows/{filename}", file=sys.stderr)
            return 1

    print(f"OK: package={watch_pkg}, designWidth={design_width}, assets={len(expected_arrows) + 1}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

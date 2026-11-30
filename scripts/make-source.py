#!/usr/bin/env python3
"""Generates the SideStore/AltStore source ("versions[]" format) for a release.

Usage: python3 scripts/make-source.py <version> <build> <owner/repo> <App-version.ipa>... > sidestore-source.json
The app name is the IPA file prefix (Recorder-2026.11.1.ipa -> Recorder).
Contains no `marketplaceID`: SideStore would reject the source otherwise.
"""
import datetime, hashlib, json, os, sys

APPS = {
    "Recorder": {
        "name": "Terminus Recorder",
        "bundleIdentifier": "dev.chevrier.terminus.recorder",
        "subtitle": "Records sensors during your trips",
        "localizedDescription": "Internal tool: records GPS, motion, altitude and battery during a transit trip, with ground truth markers.",
        "icon": "apps/ios/Recorder/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png",
        "privacy": {
            "NSLocationWhenInUseUsageDescription": "Recorder logs your location during your transit trips to train stop detection.",
            "NSLocationAlwaysAndWhenInUseUsageDescription": "Recorder keeps logging your location with the screen locked during a recording.",
            "NSMotionUsageDescription": "Recorder logs the phone's motion to detect metro, tram and bus stops.",
        },
    },
    "Terminus": {
        "name": "Terminus",
        "bundleIdentifier": "dev.chevrier.terminus",
        "subtitle": "Alerts you before your stop",
        "localizedDescription": "Saves your usual transit trips and alerts you just before your stop. Test build, without the detection engine.",
        "icon": "apps/ios/Terminus/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png",
        "privacy": {},
    },
}

version, build, repo = sys.argv[1:4]
ipas = sys.argv[4:]
tag = version  # CalVer tags without prefix: 2026.11.1
raw = f"https://raw.githubusercontent.com/{repo}/main"
now = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

apps = []
for ipa in ipas:
    file = os.path.basename(ipa)
    key = file.split("-")[0]
    meta = APPS[key]
    data = open(ipa, "rb").read()
    apps.append({
        "name": meta["name"],
        "bundleIdentifier": meta["bundleIdentifier"],
        "developerName": "Terminus",
        "subtitle": meta["subtitle"],
        "localizedDescription": meta["localizedDescription"],
        "iconURL": f"{raw}/{meta['icon']}",
        "tintColor": "#0066CC",
        "category": "utilities",
        "versions": [{
            "version": version,
            "buildVersion": build,
            "date": now,
            "localizedDescription": f"Version {version} (build {build}).",
            "downloadURL": f"https://github.com/{repo}/releases/download/{tag}/{file}",
            "size": len(data),
            "sha256": hashlib.sha256(data).hexdigest(),
            "minOSVersion": "17.0",
        }],
        "appPermissions": {"entitlements": [], "privacy": meta["privacy"]},
    })

source = {
    "name": "Terminus (dev)",
    "subtitle": "Terminus test builds",
    "description": "Test builds of Terminus and Terminus Recorder.",
    "website": f"https://github.com/{repo}",
    "iconURL": f"{raw}/{APPS['Recorder']['icon']}",
    "tintColor": "#0066CC",
    "apps": apps,
    "news": [],
}
json.dump(source, sys.stdout, ensure_ascii=False, indent=2)
sys.stdout.write("\n")

#!/usr/bin/env python3
"""Génère la source SideStore/AltStore (format « versions[] ») pour une release.

Usage : python3 scripts/make-source.py <version> <build> <owner/repo> <App-version.ipa>... > sidestore-source.json
Le nom de l'appli est le préfixe du fichier IPA (Recorder-2026.11.1.ipa -> Recorder).
Ne contient pas de `marketplaceID` : SideStore refuserait alors la source.
"""
import datetime, hashlib, json, os, sys

APPS = {
    "Recorder": {
        "name": "Terminus Recorder",
        "bundleIdentifier": "dev.chevrier.terminus.recorder",
        "subtitle": "Enregistre les capteurs pendant tes trajets",
        "localizedDescription": "Outil interne : enregistre GPS, mouvements, altitude et batterie pendant un trajet en transports, avec des repères de vérité terrain.",
        "icon": "apps/ios/Recorder/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png",
        "privacy": {
            "NSLocationWhenInUseUsageDescription": "Recorder note ta position pendant tes trajets en transports pour entraîner la détection d'arrêts.",
            "NSLocationAlwaysAndWhenInUseUsageDescription": "Recorder continue de noter ta position écran verrouillé pendant un enregistrement.",
            "NSMotionUsageDescription": "Recorder note les mouvements du téléphone pour détecter les arrêts du métro, du tram et du bus.",
        },
    },
    "Terminus": {
        "name": "Terminus",
        "bundleIdentifier": "dev.chevrier.terminus",
        "subtitle": "Te prévient avant ton arrêt",
        "localizedDescription": "Enregistre tes trajets habituels en transports et te prévient juste avant ton arrêt. Version de test, sans le moteur de détection.",
        "icon": "apps/ios/Terminus/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png",
        "privacy": {},
    },
}

version, build, repo = sys.argv[1:4]
ipas = sys.argv[4:]
tag = version  # tags CalVer sans préfixe : 2026.11.1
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
    "subtitle": "Builds de test de Terminus",
    "description": "Builds de test de Terminus et de Terminus Recorder.",
    "website": f"https://github.com/{repo}",
    "iconURL": f"{raw}/{APPS['Recorder']['icon']}",
    "tintColor": "#0066CC",
    "apps": apps,
    "news": [],
}
json.dump(source, sys.stdout, ensure_ascii=False, indent=2)
sys.stdout.write("\n")

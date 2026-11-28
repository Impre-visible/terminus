#!/usr/bin/env python3
"""Génère la source SideStore/AltStore (format « versions[] ») pour une release.

Usage : python3 scripts/make-source.py <version> <build> <fichier.ipa> <owner/repo> > sidestore-source.json
Ne contient pas de `marketplaceID` : SideStore refuserait alors la source.
"""
import datetime, hashlib, json, os, sys

version, build, ipa, repo = sys.argv[1:5]
tag = f"v{version}"
name = os.path.basename(ipa)
data = open(ipa, "rb").read()
raw = f"https://raw.githubusercontent.com/{repo}/main"

source = {
    "name": "Terminus (dev)",
    "subtitle": "Outils de développement de Terminus",
    "description": "Builds de l'Enregistreur, l'outil interne de collecte de trajets de Terminus.",
    "website": f"https://github.com/{repo}",
    "iconURL": f"{raw}/iosApp/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png",
    "tintColor": "#4338CA",
    "apps": [{
        "name": "Enregistreur",
        "bundleIdentifier": "dev.chevrier.terminus.enregistreur",
        "developerName": "Terminus",
        "subtitle": "Enregistre les capteurs pendant tes trajets",
        "localizedDescription": "Enregistre GPS, mouvements, altitude et batterie pendant un trajet en transports, avec des marqueurs de vérité terrain.",
        "iconURL": f"{raw}/iosApp/Resources/Assets.xcassets/AppIcon.appiconset/icon-1024.png",
        "tintColor": "#4338CA",
        "category": "utilities",
        "versions": [{
            "version": version,
            "buildVersion": build,
            "date": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "localizedDescription": f"Version {version} (build {build}).",
            "downloadURL": f"https://github.com/{repo}/releases/download/{tag}/{name}",
            "size": len(data),
            "sha256": hashlib.sha256(data).hexdigest(),
            "minOSVersion": "17.0",
        }],
        "appPermissions": {
            "entitlements": [],
            "privacy": {
                "NSLocationWhenInUseUsageDescription": "L'enregistreur note ta position pendant tes trajets en transports pour entraîner la détection d'arrêts.",
                "NSLocationAlwaysAndWhenInUseUsageDescription": "L'enregistreur continue de noter ta position écran verrouillé pendant un enregistrement.",
                "NSMotionUsageDescription": "L'enregistreur note les mouvements du téléphone pour détecter les arrêts du métro et du tram.",
            },
        },
    }],
    "news": [],
}
json.dump(source, sys.stdout, ensure_ascii=False, indent=2)
sys.stdout.write("\n")

#!/usr/bin/env python3
"""Génère les icônes 1024x1024 des applis iOS (PNG, sans dépendance) et leurs Contents.json.

- Recorder : fond bleu nuit, pastille rouge d'enregistrement, anneau blanc.
- Terminus : fond bleu, panneau d'arrêt blanc (cercle) avec une barre verticale.
Usage : python3 apps/ios/scripts/make-icon.py
"""
import json, os, struct, zlib

SIZE = 1024
HERE = os.path.dirname(os.path.abspath(__file__))


def recorder(x, y):
    d = ((x - 512) ** 2 + (y - 512) ** 2) ** 0.5
    if d < 250:
        return (230, 57, 70)
    if 300 < d < 340:
        return (255, 255, 255)
    t = y / SIZE
    return (int(20 + 15 * t), int(40 + 30 * t), int(90 + 50 * t))


def terminus(x, y):
    t = y / SIZE
    bg = (int(0 + 10 * t), int(102 - 20 * t), int(204 - 30 * t))
    d = ((x - 512) ** 2 + (y - 430) ** 2) ** 0.5
    if d < 230:
        if abs(x - 512) < 40 and 330 < y < 530:
            return bg
        return (255, 255, 255)
    if abs(x - 512) < 34 and 430 < y < 860:
        return (255, 255, 255)
    return bg


def write(app, pixel):
    out = os.path.join(HERE, "..", app, "Resources", "Assets.xcassets", "AppIcon.appiconset")
    os.makedirs(out, exist_ok=True)
    rows = bytearray()
    for y in range(SIZE):
        rows.append(0)
        for x in range(SIZE):
            rows.extend(pixel(x, y))

    def chunk(kind, data):
        c = kind + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + chunk(b"IEND", b"")
    with open(os.path.join(out, "icon-1024.png"), "wb") as f:
        f.write(png)
    with open(os.path.join(out, "Contents.json"), "w") as f:
        json.dump({"images": [{"filename": "icon-1024.png", "idiom": "universal", "platform": "ios", "size": "1024x1024"}],
                   "info": {"author": "xcode", "version": 1}}, f, indent=2)
        f.write("\n")
    with open(os.path.join(out, "..", "Contents.json"), "w") as f:
        json.dump({"info": {"author": "xcode", "version": 1}}, f, indent=2)
        f.write("\n")
    return out


for app, fn in (("Recorder", recorder), ("Terminus", terminus)):
    print(write(app, fn))

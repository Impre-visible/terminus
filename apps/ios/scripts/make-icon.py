#!/usr/bin/env python3
"""Génère l'icône 1024x1024 de Recorder (PNG, sans dépendance) et son Contents.json.

Fond bleu nuit, pastille rouge d'enregistrement au centre, anneau blanc.
Usage : python3 apps/ios/scripts/make-icon.py
"""
import json, os, struct, zlib

SIZE = 1024
here = os.path.dirname(os.path.abspath(__file__))
out = os.path.join(here, "..", "Recorder", "Resources", "Assets.xcassets", "AppIcon.appiconset")
os.makedirs(out, exist_ok=True)

def pixel(x, y):
    cx = cy = SIZE / 2
    d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    if d < 250:
        return (230, 57, 70)       # pastille rouge
    if 300 < d < 340:
        return (255, 255, 255)     # anneau
    t = y / SIZE
    return (int(20 + 15 * t), int(40 + 30 * t), int(90 + 50 * t))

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

#!/usr/bin/env python3
"""Génère un export synthétique (zip) au format de Terminus Recorder, pour les tests et tools/inspect.

Scénario : 60 s de marche en surface, 4 min de métro sans GPS (2 arrêts), 60 s de remontée.
Usage : python3 scripts/make-fixture.py shared/src/jvmTest/resources/sample-export.zip
"""
import json, math, random, sys, zipfile

random.seed(42)
START = 1795850100.0  # 2026-11-28 08:15:00 Europe/Paris
DUR = 360.0
NAME = "2026-11-28_08-15-00_d-vers-gare-de-venissieux"

def f(v, d):
    return f"{v:.{d}f}"

def csv(header, rows):
    return "\n".join([",".join(header)] + [",".join(r) for r in rows]) + "\n"

files = {}

# GPS : 1 Hz, coupé entre 60 s et 300 s (souterrain).
loc = []
lat, lon = 45.7606, 4.8574
for i in range(int(DUR)):
    if 60 <= i < 300:
        continue
    lat -= 0.00001; lon += 0.000005
    speed = 1.3 + random.uniform(-0.2, 0.2)
    loc.append([f(START + i + 0.2, 3), f(lat, 7), f(lon, 7), f(5 + random.random() * 10, 1),
                f(170 + random.random(), 1), f(3.0, 1), f(speed, 2), f(0.5, 2), f(160.0, 1), f(15.0, 1),
                "0"])
files["locations.csv"] = csv(["t","lat","lon","h_acc","alt","v_acc","speed","speed_acc","course","course_acc","stationary"], loc)

# Motion : 20 Hz.
mot = []
for k in range(int(DUR * 20)):
    t = START + k / 20
    s = k / 20
    moving = (90 <= s < 150) or (175 <= s < 260)
    ax = (0.08 if moving else 0.01) * math.sin(s * 3) + random.gauss(0, 0.01)
    mot.append([f(t, 3), f(ax, 4), f(random.gauss(0, 0.01), 4), f(random.gauss(0, 0.02), 4),
                f(0.0, 4), f(0.0, 4), f(-1.0, 4), f(20.5, 2), f(-3.1, 2), f(-40.2, 2), "2"])
files["motion.csv"] = csv(["t","ax","ay","az","gx","gy","gz","mx","my","mz","mag_acc"], mot)

act = [[f(START, 3), "0","1","0","0","0","0","2"],
       [f(START + 95, 3), "0","0","0","1","0","0","1"],
       [f(START + 305, 3), "0","1","0","0","0","0","2"]]
files["activity.csv"] = csv(["t","stationary","walking","running","automotive","cycling","unknown","confidence"], act)

alt = [[f(START + i, 3), f(-12.0 * min(max((i - 50) / 20, 0), 1) + (12.0 if i > 300 else 0), 2), f(98.9 + random.random() / 100, 4)]
       for i in range(int(DUR))]
files["altitude.csv"] = csv(["t","rel_alt_m","pressure_kpa"], alt)

# Métro puis correspondance en tram : le mode est noté à chaque « monte » (schéma 3).
mk = [(70, "monte", "metro"), (150, "a_quai", ""), (175, "repart", ""), (260, "monte", "tram"), (290, "descendu", "")]
markers = [[f(START + t, 3), k, "", "", "", m] for t, k, m in mk]
files["markers.csv"] = csv(["t","kind","lat","lon","h_acc","mode"], markers)

bat = [[f(START + m * 60, 3), f(80 - m // 3, 0), "1", "0"] for m in range(7)]
files["battery.csv"] = csv(["t","level_pct","state","low_power"], bat)

files["meta.json"] = json.dumps({
    "device": {"model": "iPhone", "system": "iOS 26.1"},
    "end": float(f(START + DUR, 3)), "locations": len(loc), "markers": len(mk), "mode": "metro",
    "note": "D vers Gare de Vénissieux", "schemaVersion": 3, "start": float(f(START, 3)),
}, indent=2, sort_keys=True, ensure_ascii=False) + "\n"

with zipfile.ZipFile(sys.argv[1], "w", zipfile.ZIP_DEFLATED) as z:
    for name, content in files.items():
        info = zipfile.ZipInfo(f"{NAME}/{name}", date_time=(2026, 11, 28, 8, 21, 0))
        info.compress_type = zipfile.ZIP_DEFLATED
        z.writestr(info, content)

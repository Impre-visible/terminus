# Format des données (schemaVersion 3)

Un dossier par enregistrement dans Documents, nommé `yyyy-MM-dd_HH-mm-ss_<slug>` (heure locale du téléphone). Le slug vient du champ trajet : accents retirés, minuscules, tout caractère autre que lettre ou chiffre remplacé par `-`, 40 caractères maximum. L'export zip contient ce dossier à sa racine.

La source de vérité est le module Kotlin `shared` (`Samples.kt`, `SessionMeta.kt`, `SessionNaming.kt`). L'appli iOS produit chaque ligne en appelant ces fonctions.

## Règles communes

- CSV séparé par des virgules, première ligne d'en-tête, fin de ligne `\n`, UTF-8, aucun guillemet.
- `t` : secondes Unix, **3 décimales**, partout. Les horodatages Core Motion et altimètre (comptés depuis le démarrage du téléphone) sont convertis avec `Date().timeIntervalSince1970 - systemUptime`, mesuré au démarrage de l'enregistrement.
- Nombres : point décimal, nombre fixe de décimales (indiqué ci-dessous), jamais de notation scientifique. Valeurs spéciales : `nan`, `inf`, `-inf`.
- Booléens : `1` ou `0`.
- Les valeurs invalides d'iOS sont gardées telles quelles : `-1` pour une précision, une vitesse ou un cap inconnus.

## locations.csv (CLLocationUpdate, mode `.otherNavigation`)

| Colonne | Unité | Décimales | Notes |
|---|---|---|---|
| t | s Unix | 3 | horodatage du point GPS |
| lat, lon | degrés WGS84 | 7 | |
| h_acc | m | 1 | négatif si invalide |
| alt | m | 1 | altitude au-dessus du niveau de la mer |
| v_acc | m | 1 | négatif si invalide |
| speed | m/s | 2 | négatif si inconnue |
| speed_acc | m/s | 2 | négatif si invalide |
| course | degrés | 1 | 0 = nord, négatif si inconnu |
| course_acc | degrés | 1 | négatif si invalide |
| stationary | 0/1 | | « immobile » selon iOS |

## motion.csv (Core Motion deviceMotion, 20 Hz, repère `.xArbitraryCorrectedZVertical`)

| Colonne | Unité | Décimales |
|---|---|---|
| t | s Unix | 3 |
| ax, ay, az | g (accélération utilisateur, sans gravité) | 4 |
| gx, gy, gz | g (gravité) | 4 |
| mx, my, mz | µT (champ magnétique calibré) | 2 |
| mag_acc | -1 non calibré, 0 faible, 1 moyen, 2 haut | entier |

## activity.csv (CMMotionActivityManager)

`t, stationary, walking, running, automotive, cycling, unknown, confidence`. `t` est le début de l'activité, les six drapeaux sont en 0/1, `confidence` vaut 0 (faible), 1 (moyenne) ou 2 (haute). Une ligne par changement signalé par iOS.

## altitude.csv (CMAltimeter)

| Colonne | Unité | Décimales |
|---|---|---|
| t | s Unix | 3 |
| rel_alt_m | m, relatif au début | 2 |
| pressure_kpa | kPa | 4 |

## markers.csv

`t, kind, lat, lon, h_acc, mode`. `kind` vaut `monte`, `a_quai`, `repart` ou `descendu` (libellés dans l'appli : Monté, À l'arrêt, Repart, Descendu ; `a_quai` garde son code historique et vaut aussi pour un arrêt de bus). `lat`, `lon` (7 décimales) et `h_acc` (1 décimale) sont ceux du dernier point GPS reçu, ou vides si aucun point n'a encore été reçu. `mode` (`metro`, `tram`, `bus`, `train`) n'est rempli que pour `monte` : le véhicule dans lequel on monte, ce qui décrit les trajets avec correspondances (par exemple `monte` en `metro`, `descendu`, puis `monte` en `tram`). Les fichiers des schémas 1 et 2 n'ont que 5 colonnes et restent lisibles.

## battery.csv (toutes les 60 s au plus, et au démarrage et à l'arrêt)

`t, level_pct, state, low_power`. `level_pct` en entier ; iOS ne donne le niveau qu'**à 5 % près**, et `-100` signifie « inconnu ». `state` : 0 inconnu, 1 sur batterie, 2 en charge, 3 pleine. `low_power` : mode économie d'énergie.

## meta.json

```json
{
  "device": {
    "model": "iPhone",
    "system": "iOS 26.1"
  },
  "end": 1795850460.000,
  "locations": 120,
  "markers": 5,
  "mode": "metro",
  "note": "D vers Gare de Vénissieux",
  "schemaVersion": 3,
  "start": 1795850100.000
}
```

Clés triées, indentation de 2 espaces. `end` est absent tant que l'enregistrement n'est pas arrêté proprement (appli tuée en cours de route). `start` et `end` sont en secondes Unix à 3 décimales. `mode` est le mode de transport choisi au démarrage (`metro`, `tram`, `bus` ou `train`) ; avec des correspondances, le détail est dans `markers.csv`.

## Historique

- **3** : colonne `mode` dans `markers.csv`, remplie à chaque `monte` (correspondances).
- **2** : ajout de `mode` dans meta.json. Les CSV sont inchangés.
- **1** : format du prototype plus `schemaVersion`. Un meta.json sans `schemaVersion` est lu comme version 1, sans `mode`.

## Évolution du schéma

Tout changement de colonne ou d'unité incrémente `schemaVersion`. Le lecteur JVM (`RecordingReader`) refuse un en-tête inattendu plutôt que de deviner.

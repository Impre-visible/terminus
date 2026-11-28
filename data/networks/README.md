# Réseaux embarqués

Fichiers produits par `tools/gtfs` à partir des GTFS officiels. Format : `shared/.../network/Network.kt` (`formatVersion` 1).

| Fichier | Réseau | Source | Licence |
|---|---|---|---|
| `fr-lyon-tcl.json` | TCL, Lyon (métro, tram, funiculaire, bus, navette fluviale) | [transport.data.gouv.fr](https://transport.data.gouv.fr/datasets/horaires-theoriques-du-reseau-transports-en-commun-lyonnais) | ODbL 1.0, SYTRAL Mobilités |

Ces fichiers sont des bases de données dérivées : sous ODbL, ils restent sous ODbL et l'attribution (champ `source.attribution`) doit être affichée dans les applis.

Régénérer (exemple Lyon) :

```bash
./gradlew :tools:gtfs:run --args="--zip tcl.zip --id fr-lyon-tcl --name TCL --city Lyon --country FR --license ODbL-1.0 --attribution 'SYTRAL Mobilités, données TCL (ODbL)' --url https://transport.data.gouv.fr/datasets/horaires-theoriques-du-reseau-transports-en-commun-lyonnais --out data/networks/fr-lyon-tcl.json"
```

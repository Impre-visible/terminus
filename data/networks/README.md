# Bundled networks

Files produced by `tools/gtfs` from official GTFS feeds. Format: `shared/.../network/Network.kt` (`formatVersion` 1).

| File | Network | Source | License |
|---|---|---|---|
| `fr-lyon-tcl.json` | TCL, Lyon (metro, tram, funicular, bus, river shuttle) | [transport.data.gouv.fr](https://transport.data.gouv.fr/datasets/horaires-theoriques-du-reseau-transports-en-commun-lyonnais) | ODbL 1.0, SYTRAL Mobilités |

These files are derived databases: under ODbL they stay under ODbL, and the attribution (`source.attribution` field) must be shown in the apps.

Regenerate (Lyon example):

```bash
./gradlew :tools:gtfs:run --args="--zip tcl.zip --id fr-lyon-tcl --name TCL --city Lyon --country FR --license ODbL-1.0 --attribution 'SYTRAL Mobilités, données TCL (ODbL)' --url https://transport.data.gouv.fr/datasets/horaires-theoriques-du-reseau-transports-en-commun-lyonnais --out data/networks/fr-lyon-tcl.json"
```

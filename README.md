# Terminus

Appli iPhone qui reconnaît seule tes trajets habituels en transports en commun et te prévient juste avant ton arrêt, même dans le métro. Tout en local, sans compte.

Phase actuelle : l'**Enregistreur**, outil interne qui enregistre les capteurs pendant de vrais trajets pour mettre au point la détection.

- Installer sur iPhone depuis Linux : [docs/installer-sur-iphone.md](docs/installer-sur-iphone.md)
- Protocole d'enregistrement : [docs/protocole-enregistrement.md](docs/protocole-enregistrement.md)
- Format des données : [docs/format-donnees.md](docs/format-donnees.md)
- Architecture et feuille de route : [docs/architecture.md](docs/architecture.md)

```bash
./gradlew :shared:jvmTest :tools:inspect:build
```

```bash
./gradlew :tools:inspect:run --args="shared/src/jvmTest/resources/sample-export.zip"
```

Licence : [AGPL-3.0](LICENSE).

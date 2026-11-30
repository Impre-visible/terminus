# Terminus : conventions du projet

Appli iPhone et Android, gratuite et open source (dons par achats intégrés, `docs/dons.md`), qui détecte seule les trajets habituels en transports et prévient avant l'arrêt. Deux applis : **Terminus** (l'appli finale) et **Terminus Recorder** (outil interne de collecte de capteurs).

## Règles

- Réponses et docs en français, courtes. Jamais de tiret long (U+2014) dans le code, les commentaires ou les docs.
- Commits en Conventional Commits, petits et fréquents.
- Une branche par sujet, nommée selon son contenu (`feat/...`, `fix/...`, `docs/...`, `ci/...`), jamais `claude/...`. Chaque branche part en PR ; c'est Roméo qui relit et merge, jamais l'agent.
- Le README, les titres et les descriptions de PR sont en anglais ; les autres docs et les échanges avec Roméo en français.
- **La CI est la vérité pour iOS.** Pas de Xcode local : tout changement Swift, `project.yml` ou cible iOS de Kotlin se valide en poussant et en lisant le job `ios`. Ne jamais déclarer un travail fini avec une CI rouge ou jamais lancée.
- Le schéma de données vit dans `shared/src/commonMain` (source de vérité). Tout changement de colonne ou d'unité incrémente `SCHEMA_VERSION` et met à jour `docs/format-donnees.md`.
- `commonMain` reste pur : pas d'`expect`/`actual` sans vraie nécessité.
- Le `.xcodeproj` est généré par XcodeGen et n'est jamais commité.

## Commandes

```bash
./gradlew :shared:jvmTest :tools:inspect:build :tools:gtfs:build   # avant chaque push
./gradlew :tools:inspect:run --args="chemin/export.zip"
python3 scripts/make-fixture.py shared/src/jvmTest/resources/sample-export.zip
python3 apps/ios/scripts/make-icon.py
```

Android (SDK requis, `ANDROID_HOME` ou `sdk.dir` dans `local.properties`, plateforme `android-37.1`) : `scripts/build-apk.sh <version> <build> <dossier>`. Sans SDK, les modules Android sont simplement ignorés.

Sur macOS (CI) : `scripts/build-ipa.sh <version> <build> <dossier> <Scheme>...` puis `scripts/verify-ipa.sh <ipa> <App> <version> <build> [background]`.

## Versions et releases

Version commune en CalVer `AAAA.M.N` (ex. `2026.11.1`) pour les deux applis et les deux plateformes. Workflow « Release » lancé à la main, sans aucun champ (version suivante du mois calculée toute seule, N repart à 1 chaque mois), ou par un tag `2026.11.N` : une Release GitHub contient `Terminus` et `Recorder` en `.ipa` et `.apk`, plus `sidestore-source.json`.

## Pièges connus (iOS)

- Démarrer la localisation avant Core Motion : c'est elle qui garde l'appli en vie en arrière-plan.
- Handlers Core Motion : fabriqués dans des fonctions `nonisolated`, interface mise à jour via le main actor uniquement.
- `UIDevice` est isolé sur le main actor : lire ses infos là et les passer en paramètre.
- `CLLocationUpdate.isStationary` est déprécié sur iOS 18 : utiliser `stationary` avec repli iOS 17.
- Pas de méthode d'instance nommée `zip` (masque la fonction globale) : `zipFolder`.
- Dans un `Form`, toujours un `buttonStyle` explicite sur les boutons d'une même ligne.
- Paramètres Kotlin par défaut non exportés vers Swift : prévoir une fabrique (`SessionMeta.of`).

## Docs

`docs/architecture.md`, `docs/format-donnees.md`, `docs/protocole-enregistrement.md`, `docs/installer-sur-iphone.md`.

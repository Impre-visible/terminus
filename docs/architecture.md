# Architecture

## Vue d'ensemble

```
shared/          Kotlin Multiplatform : modèles, schéma CSV, meta.json, nommage
  commonMain     code pur, sans expect/actual
  jvmMain        lecteur d'enregistrements (zip ou dossier), outils sous Arch
  ios*           compilé en XCFramework statique « Shared » (CI macOS uniquement)
tools/inspect/   CLI JVM de vérification d'un enregistrement
apps/ios/         projet XcodeGen des applis iOS (SwiftUI natif)
  Recorder/      Terminus Recorder : capteurs, repères, écriture des fichiers
  Terminus/      l'appli finale (trajets, alertes)
apps/android/     applis Android natives (Kotlin, Jetpack Compose, Material 3)
  terminus/      Terminus
  recorder/      Terminus Recorder (service au premier plan)
data/networks/    réseaux convertis depuis les GTFS officiels
tools/gtfs/       conversion GTFS vers réseau compact
.github/         CI : jvm (Linux) + ios (macOS) ; release sur tag v*
```

## Choix et raisons

**Batterie d'abord.** Les capteurs, la localisation et les notifications passent par les API natives d'iOS (Core Location, Core Motion, `CLBackgroundActivitySession`), qui savent mettre en veille le matériel. Aucun moteur JavaScript ou couche d'interprétation : Swift et Kotlin/Native sont compilés en code machine arm64.

**Kotlin Multiplatform pour la logique commune.** Le format des données, puis le moteur de détection (map matching GTFS, comptage des arrêts en souterrain), doivent être écrits une fois et tourner à l'identique sur iOS, sur Android plus tard, et sur la JVM pour les tests et le rejeu d'enregistrements sous Arch. KMP compile en natif pour iOS, sans machine virtuelle embarquée.

**Swift/SwiftUI pour tout ce qui touche iOS.** Interface, permissions, capteurs et modes d'arrière-plan restent natifs : c'est ce qui donne une appli au comportement iOS attendu et la meilleure maîtrise de la consommation.

**Schéma CSV dans Kotlin, source de vérité unique.** L'appli appelle `LocationSample(...).toCsvRow()` et consorts pour chaque ligne ; les en-têtes viennent aussi de Kotlin. Le coût d'un appel Kotlin/Native depuis Swift à 20 Hz est négligeable (quelques allocations de chaînes par ligne). Si une mesure en conditions réelles montre le contraire, on repassera le formatage en Swift avec un test de parité.

**Formatage des nombres.** `Fmt.num` reproduit `String(format: "%.Nf")` du prototype (nombre fixe de décimales, point décimal, `nan`/`inf`). L'arrondi se fait au plus proche sur la représentation décimale la plus courte du `Double` ; dans de rares cas d'égalité exacte au dernier chiffre, il peut différer de printf d'une unité sur la dernière décimale, ce qui est sans effet sur des mesures de capteurs.

**XCFramework statique.** Le framework Kotlin est lié dans le binaire de l'appli (`isStatic = true`) : rien à embarquer ni à signer à part, démarrage plus rapide, et pas de souci de framework dynamique non signé dans une IPA sideloadée.

**La CI est le seul compilateur iOS.** Le développement se fait sous Arch, sans Xcode. Kotlin/Native ne compile pas les cibles iOS sous Linux : `kotlin.native.ignoreDisabledTargets=true` permet à `./gradlew :shared:jvmTest` de passer localement, et le job `ios` (runner `macos-26`, Xcode 26.6 figé) construit l'XCFramework, génère le projet avec XcodeGen, compile une IPA non signée et la vérifie (binaire arm64, `UIBackgroundModes`, versions). Le `.xcodeproj` n'est jamais commité.

**Swift 6.** Le projet compile en mode de langage Swift 6 (concurrence stricte). Points clés : `Recorder` est `@MainActor` ; les handlers Core Motion sont fabriqués dans des fonctions `nonisolated` car ils tournent sur une `OperationQueue` de fond ; `RecordingSession` est `Sendable` (propriétés immuables) et `CSVWriter` est `@unchecked Sendable` (état touché uniquement depuis sa file série).

**Signature.** L'IPA sort non signée ; SideStore la signe sur l'iPhone avec le compte Apple gratuit. La source SideStore est un fichier JSON publié en asset de chaque Release, à l'adresse stable `releases/latest/download/sidestore-source.json` : pas de GitHub Pages à configurer, SideStore suit les redirections.

## Coûts CI

Dépôt public : minutes macOS gratuites. Le job iOS ne tourne que si `shared/`, `apps/ios/`, Gradle ou les scripts changent (`dorny/paths-filter`), les runs obsolètes d'une même branche sont annulés (`concurrency`), et `~/.konan` et le cache Gradle sont conservés entre runs.

## Feuille de route

1. **Phase 1 (actuelle)** : Recorder, schéma de données, outil `inspect`, CI et installation par SideStore.
2. **Pipeline GTFS** : téléchargement depuis transport.data.gouv.fr, conversion en SQLite compact par réseau, hébergement en fichiers statiques. Puis Mobility Database et Transitland pour l'Europe et le monde.
3. **Moteur de détection** (Kotlin commun) : map matching sur les tracés GTFS, détection de la ligne et du sens, comptage des arrêts en souterrain par l'accéléromètre et les horaires, alerte à l'arrêt N-1. Testé en rejouant les enregistrements de Terminus Recorder sur la JVM.
4. **Appli finale Terminus** (interface faite, gratuite avec dons intégrés : `docs/dons.md`) : brancher le moteur, veille `CLMonitor` (20 zones maximum), notifications Time Sensitive, Live Activity.
5. **Android** : nouvelle cible `androidTarget()` dans `shared` et module `androidApp/` natif (Jetpack Compose).
6. Publication gratuite sur l'App Store (compte Apple Developer) et le Play Store, avec les dons en achats intégrés.

## Itinéraires

`ItineraryPlanner` (Kotlin commun) cherche les itinéraires sans horaires, par tours successifs à la manière de RAPTOR : tour 0 = lignes directes, tour k = k correspondances, avec la marche permise entre stations à moins de 250 m. Il garde le minimum de correspondances et, en variantes, une de plus ; les itinéraires sans bus passent devant. Un trajet enregistre ses variantes (`Variant` = suite de tronçons ligne, montée, descente) ; la détection reconnaîtra celle du jour.

## Android

Applis natives en Kotlin et Jetpack Compose (Material 3, couleurs dynamiques du téléphone), qui consomment directement le module `shared` (cible JVM, bytecode 17) : mêmes modèles, même format de fichiers, même recherche d'arrêts que sur iPhone.

- AGP 9.5 avec son Kotlin intégré, `compileSdk` 37.1 (exigé par Compose 1.13), `minSdk` 26.
- Les modules Android ne sont inclus dans le build que si un SDK est configuré : `./gradlew :shared:jvmTest` reste utilisable sans SDK.
- Recorder Android : service au premier plan de type `location`, GPS 1 Hz (`LocationManager`, sans services Google), accélération linéaire, gravité et champ magnétique à 20 Hz, baromètre, batterie. Les accélérations sont converties en g et les horodatages capteurs en secondes Unix pour rester comparables à l'iPhone. Différences connues : `activity.csv` reste vide (pas d'équivalent de CMMotionActivity sans les services Google) et `stationary` vaut toujours 0.
- Les APK de test sont signés avec la clé de debug pour s'installer directement ; la publication sur le Play Store demandera une clé de release dédiée.

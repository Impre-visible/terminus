# Protocole d'enregistrement

But : constituer des trajets réels et annotés (ligne D du métro et tram T4 à Lyon) pour mettre au point le moteur de détection.

## Pendant un trajet

1. **Avant d'entrer dans la station** (ou de monter dans le bus) : choisis le mode (métro, tram, bus, train), tape le trajet (ex. « D vers Gare de Vénissieux »), puis **Démarrer**. Autorise la position et les mouvements la première fois.
2. Téléphone en poche comme d'habitude. L'écran peut être verrouillé.
3. Appuie sur les marqueurs **dès que possible** :

| Marqueur | Quand |
|---|---|
| **Monté** | les portes se ferment avec toi dedans |
| **À l'arrêt** | le véhicule est complètement immobile à une station |
| **Repart** | le véhicule se remet à rouler |
| **Descendu** | tu as posé le pied sur le quai ou le trottoir d'arrivée |

4. **Arrête l'enregistrement** une fois sorti de la station.

### Avec une correspondance

Garde **un seul enregistrement** du départ à l'arrivée, par exemple « D Parilly → Guillotière puis T1 → Croix-Luizet ». À la correspondance, touche **Descendu** en sortant du métro, marche (c'est utile), puis **Monté** dans le tram : Recorder te demande à chaque fois dans quoi tu montes (métro, tram, bus, train). La marche et l'attente sur le quai sont gardées : elles servent à apprendre à les distinguer du trajet à bord.

Le même guide est dans l'appli (bouton « ? », affiché au premier lancement). Chaque appui fait vibrer le téléphone : pas besoin de regarder l'écran pour savoir qu'il est pris en compte. Un marqueur en retard de quelques secondes reste utile ; un marqueur oublié l'est moins, appuie quand même dès que tu y penses.

## Objectif de collecte

- **10 trajets par ligne et par sens** : D dans les deux sens, T4 dans les deux sens, soit 40 trajets.
- Mélanger **heures creuses** et **heures de pointe** (rames bondées, arrêts plus longs).
- Varier la position du téléphone (poche de pantalon, de veste, sac) et le noter dans le champ trajet si elle sort de l'habitude.

## Récupérer les données

- Bouton **Exporter** à côté d'un enregistrement : zip via la feuille de partage (AirDrop, mail, Fichiers...).
- Ou app **Fichiers > Sur mon iPhone > Recorder**.

Vérifier ensuite sous Arch :

```bash
./gradlew :tools:inspect:run --args="chemin/vers/export.zip"
```

L'outil affiche la durée, les fréquences réelles, les trous de GPS (passages en souterrain), les marqueurs et la batterie consommée.

# Design de Terminus

Décision du 28/11/2026 : **direction A, « Natif iOS »**. Maquettes : canvas « Terminus UX », page A.

## Principe

L'appli disparaît derrière le système. On l'ouvre rarement (la détection est automatique), elle doit donc ressembler à un réglage d'iOS bien fait, pas à une marque qui réclame de l'attention.

- Expression 2/10, mouvement 2/10, densité 4/10.
- Composants SwiftUI standard : `NavigationStack` avec grand titre, `List` en style `.insetGrouped`, feuilles modales (`.sheet`) avec Annuler / Ajouter, Live Activity et notification Time Sensitive pour l'alerte.
- Pas de barre d'onglets : 2 destinations seulement. Réglages derrière l'icône en haut à droite, « Préviens-moi avant un arrêt » en bouton principal en bas, sous le pouce.
- Un seul geste fort par écran : le grand titre « Encore 3 arrêts » pendant un trajet.

## Couleurs

- Couleurs sémantiques du système (`.systemGroupedBackground`, `.label`, `.secondaryLabel`, séparateurs) : mode sombre gratuit.
- Accent : bleu système assombri `#0066CC` (5,6:1 sur blanc).
- Les seules couleurs fortes sont celles des lignes (D vert `#00843D`, T4 violet `#7B2D8E`), issues des données GTFS (`route_color`).
- Pas de couleur de marque, pas de dégradé, pas de carte décorative.

## Typographie

SF Pro via les styles dynamiques (`.largeTitle`, `.body`, `.subheadline`, `.footnote`), compatibles Dynamic Type. Chiffres en `monospacedDigit()` pour les horaires et le compte d'arrêts.

## Icônes et retours

SF Symbols uniquement (`gearshape`, `bell`, `plus`, `chevron.right`, `tram.fill`). Haptique : impact fort à l'alerte, aucun sur la navigation.

## Écrans

1. Accueil : état de veille, liste des trajets (un trajet couvre les deux sens), bouton « Préviens-moi ».
2. Ajouter un trajet : feuille modale, arrêts A et B, puis les itinéraires proposés (0, 1, 2 correspondances ou plus, sans bus d'abord) à cocher : un trajet garde toutes les variantes qu'on emprunte selon les jours. Moment de l'alerte, et en option une alerte avant chaque correspondance.
3. Trajet en cours : compte d'arrêts restants sur tout l'itinéraire, ligne du tronçon en cours, prochaine correspondance, liste des arrêts, « Ce n'est pas mon trajet ».
4. Alerte : notification Time Sensitive et Live Activity sur l'écran verrouillé.
5. Ponctuel : recherche d'arrêt avec récents, jamais d'écran de recherche vide.

## Android (plus tard)

Même structure, rendue en Material 3 (page C du canvas) plutôt que copiée d'iOS.

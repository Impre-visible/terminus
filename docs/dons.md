# Dons dans Terminus

Terminus est **gratuit, sans publicité et open source**, sur l'App Store et le Play Store. Les dons passent par les achats intégrés natifs, sans site externe ni saisie de carte : StoreKit 2 sur iPhone, Google Play Billing sur Android.

## Ce que voit l'utilisateur

- **Une seule invitation**, jamais au premier lancement : quand l'utilisateur a au moins un trajet et a ouvert l'appli au moins 5 fois (`DonationPolicy`, module partagé). Elle s'affiche 2 s après l'ouverture et se ferme par « Plus tard ». Elle ne revient jamais.
- **Toujours disponible ensuite** dans Réglages > Soutenir Terminus.
- Hors magasin (IPA via SideStore, APK installé à la main), aucun produit n'est disponible : l'invitation n'apparaît pas, et les Réglages indiquent que les dons arriveront avec la version magasin.
- Le don ne débloque rien : l'appli est identique avec ou sans.

## Produits à créer

Achats intégrés **consommables** (on peut donner plusieurs fois) :

| Taille | App Store Connect (product ID) | Play Console (product ID) | Prix suggéré |
|---|---|---|---|
| Petit | `dev.chevrier.terminus.tip.small` | `tip_small` | 1 € |
| Moyen | `dev.chevrier.terminus.tip.medium` | `tip_medium` | 3 € |
| Grand | `dev.chevrier.terminus.tip.large` | `tip_large` | 5 € |

Le nom affiché (par exemple « Un café ») vient du magasin, pas du code.

## Prérequis

- **Apple** : un compte Apple Developer Program (99 $ par an) est obligatoire pour publier sur l'App Store, même une appli gratuite. Activer le Small Business Program pour une commission de 15 % au lieu de 30 %. Remplir le contrat « Paid Applications » pour pouvoir vendre des achats intégrés.
- **Google** : un compte Play Console (25 $ une fois) et un profil marchand. Commission de 15 % sur le premier million de dollars annuel.
- Apple comme Google imposent leurs achats intégrés pour un don qui va au développeur de l'appli : pas de lien vers une page de paiement externe dans l'appli.

## Implémentation

- iOS : `apps/ios/Terminus/Sources/TipJar.swift` (StoreKit 2, `Transaction.updates` écouté au lancement) et `DonationView.swift`.
- Android : `apps/android/terminus/.../TipJar.kt` (Billing 9.1, achat consommé aussitôt) et `DonationScreen.kt`.
- Compteurs locaux (`UsageStats` : nombre d'ouvertures, invitation déjà faite) dans `terminus.json`, jamais envoyés nulle part.

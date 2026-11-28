# Installer Terminus Recorder sur iPhone depuis Arch Linux

Compte Apple gratuit, sans Mac. On installe d'abord **SideStore** (une seule fois, avec un ordinateur), puis Terminus Recorder depuis SideStore.

Méthode vérifiée le 28/11/2026 sur la doc officielle de SideStore :
[prérequis](https://docs.sidestore.io/docs/installation/prerequisites),
[installation](https://docs.sidestore.io/docs/installation/install),
[fichier d'appairage](https://docs.sidestore.io/docs/advanced/pairing-file).
L'outil recommandé aujourd'hui est **iloader** : il signe et installe SideStore et dépose le fichier d'appairage tout seul. JitterbugPair, AltServer et le VPN WireGuard sont désormais classés « anciens » par la doc.

## Prérequis

- iPhone sous iOS 17 ou plus (minimum de l'appli), avec un code de déverrouillage.
- Un Apple ID (gratuit). La saisie est sensible à la casse.
- Wi-Fi sur l'iPhone pendant l'installation et les rafraîchissements (les données mobiles ne suffisent pas).
- Un câble USB.

## 1. Préparer Arch

```bash
sudo pacman -S --needed usbmuxd libimobiledevice
```

```bash
sudo systemctl restart usbmuxd
```

Branche l'iPhone, déverrouille-le et touche **Se fier** quand il demande s'il doit faire confiance à l'ordinateur. Vérifie qu'il est vu :

```bash
idevice_id -l
```

La commande doit afficher un identifiant. Sinon, relance usbmuxd en mode verbeux pour voir l'erreur :

```bash
sudo systemctl stop usbmuxd && sudo usbmuxd -v -f
```

## 2. Installer iloader

Paquet AUR communautaire (la doc SideStore précise qu'elle ne garantit pas sa sûreté) :

```bash
yay -S iloader-bin
```

Ou l'AppImage officielle :

```bash
curl -LO https://github.com/nab138/iloader/releases/latest/download/iloader-linux-amd64.AppImage && chmod +x iloader-linux-amd64.AppImage
```

## 3. Installer SideStore avec iloader

1. Lance iloader (`iloader` ou `./iloader-linux-amd64.AppImage`).
2. Connecte-toi avec ton Apple ID.
3. Sélectionne ton iPhone, puis **Install SideStore (Stable)**.

iloader dépose aussi le fichier d'appairage dont SideStore a besoin. S'il expire un jour (mise à jour d'iOS, réinitialisation), rebranche l'iPhone et utilise dans iloader : **Delete Stored Pairing**, puis **Manage Pairing File** et **Place** à côté de SideStore.

## 4. Sur l'iPhone

1. **Réglages > Général > VPN et gestion de l'appareil** : touche ton Apple ID, puis **Se fier**.
2. **Réglages > Confidentialité et sécurité > Mode développeur** : active-le. L'iPhone redémarre, confirme à l'allumage.
3. Installe **LocalDevVPN** depuis l'App Store ([lien](https://apps.apple.com/app/localdevvpn/id6755608044)), ouvre-le et touche **Connect**. Il doit être actif à chaque installation, mise à jour ou rafraîchissement.
4. Ouvre **SideStore** et connecte-toi avec le même Apple ID.
5. Onglet **My Apps** : touche le compteur **7 DAYS** de SideStore pour le rafraîchir. Accepte si on te propose de révoquer ou créer un certificat.

## 5. Installer Terminus Recorder

**Méthode recommandée : la source SideStore** (mises à jour automatiques).

Dans SideStore, onglet **Sources**, bouton **+**, puis colle :

```
https://github.com/Impre-visible/terminus/releases/latest/download/sidestore-source.json
```

Terminus et Terminus Recorder apparaissent dans la source : touche **Installer** (LocalDevVPN connecté).

**Méthode manuelle** : ouvre la [dernière Release](https://github.com/Impre-visible/terminus/releases/latest) dans Safari, télécharge `Recorder-AAAA.M.N.ipa` (ou `Terminus-AAAA.M.N.ipa`), puis dans SideStore, **My Apps**, bouton **+**, choisis l'IPA dans Fichiers.

Au premier lancement, autorise la position (« Lorsque l'app est active » suffit) et les mouvements.

## Limites du compte Apple gratuit

- Les applis expirent au bout de **7 jours**. SideStore les re-signe en arrière-plan ; sinon ouvre SideStore avec LocalDevVPN connecté et rafraîchis.
- **3 applis** actives maximum, SideStore compris : SideStore, Terminus et Terminus Recorder tiennent pile.
- **10 App IDs** différents par semaine.
- Un compte payant (99 $/an) retire la limite des 3 applis et passe l'expiration à 1 an.

Source : [FAQ SideStore](https://docs.sidestore.io/docs/faq).

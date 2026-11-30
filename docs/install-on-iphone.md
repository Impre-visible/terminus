# Install Terminus Recorder on iPhone from Arch Linux

Free Apple account, no Mac. First install **SideStore** (once only, with a computer), then Terminus Recorder from SideStore.

Method checked on 28/11/2026 against the official SideStore docs:
[prerequisites](https://docs.sidestore.io/docs/installation/prerequisites),
[installation](https://docs.sidestore.io/docs/installation/install),
[pairing file](https://docs.sidestore.io/docs/advanced/pairing-file).
The tool recommended today is **iloader**: it signs and installs SideStore and places the pairing file on its own. JitterbugPair, AltServer and the WireGuard VPN are now listed as "legacy" by the docs.

## Prerequisites

- iPhone on iOS 17 or later (the app's minimum), with a passcode.
- An Apple ID (free). Input is case-sensitive.
- Wi-Fi on the iPhone during installation and refreshes (mobile data is not enough).
- A USB cable.

## 1. Prepare Arch

```bash
sudo pacman -S --needed usbmuxd libimobiledevice
```

```bash
sudo systemctl restart usbmuxd
```

Plug in the iPhone, unlock it and tap **Trust** when it asks whether to trust the computer. Check that it is detected:

```bash
idevice_id -l
```

The command must print an identifier. Otherwise, restart usbmuxd in verbose mode to see the error:

```bash
sudo systemctl stop usbmuxd && sudo usbmuxd -v -f
```

## 2. Install iloader

Community AUR package (the SideStore docs state that they do not vouch for its safety):

```bash
yay -S iloader-bin
```

Or the official AppImage:

```bash
curl -LO https://github.com/nab138/iloader/releases/latest/download/iloader-linux-amd64.AppImage && chmod +x iloader-linux-amd64.AppImage
```

## 3. Install SideStore with iloader

1. Launch iloader (`iloader` or `./iloader-linux-amd64.AppImage`).
2. Sign in with your Apple ID.
3. Select your iPhone, then **Install SideStore (Stable)**.

iloader also places the pairing file SideStore needs. If it ever expires (iOS update, reset), plug the iPhone back in and use, in iloader: **Delete Stored Pairing**, then **Manage Pairing File** and **Place** next to SideStore.

## 4. On the iPhone

1. **Settings > General > VPN & Device Management**: tap your Apple ID, then **Trust**.
2. **Settings > Privacy & Security > Developer Mode**: turn it on. The iPhone restarts; confirm when it boots.
3. Install **LocalDevVPN** from the App Store ([link](https://apps.apple.com/app/localdevvpn/id6755608044)), open it and tap **Connect**. It must be active for every installation, update or refresh.
4. Open **SideStore** and sign in with the same Apple ID.
5. **My Apps** tab: tap SideStore's **7 DAYS** counter to refresh it. Accept if you are offered to revoke or create a certificate.

## 5. Install Terminus Recorder

**Recommended method: the SideStore source** (automatic updates).

In SideStore, **Sources** tab, **+** button, then paste:

```
https://github.com/Impre-visible/terminus/releases/latest/download/sidestore-source.json
```

Terminus and Terminus Recorder appear in the source: tap **Install** (LocalDevVPN connected).

**Manual method**: open the [latest Release](https://github.com/Impre-visible/terminus/releases/latest) in Safari, download `Recorder-YYYY.M.N.ipa` (or `Terminus-YYYY.M.N.ipa`), then in SideStore, **My Apps**, **+** button, pick the IPA in Files.

On first launch, allow location ("While Using the App" is enough) and motion.

## Free Apple account limits

- Apps expire after **7 days**. SideStore re-signs them in the background; otherwise open SideStore with LocalDevVPN connected and refresh.
- **3 active apps** maximum, SideStore included: SideStore, Terminus and Terminus Recorder fit exactly.
- **10 different App IDs** per week.
- A paid account ($99/year) removes the 3-app limit and extends expiry to 1 year.

Source: [SideStore FAQ](https://docs.sidestore.io/docs/faq).

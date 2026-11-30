# Donations in Terminus

Terminus is **free, ad-free and open source**, on the App Store and the Play Store. Donations go through native in-app purchases, with no external website or card entry: StoreKit 2 on iPhone, Google Play Billing on Android.

## What the user sees

- **A single invitation**, never on first launch: when the user has at least one trip and has opened the app at least 5 times (`DonationPolicy`, shared module). It appears 2 s after opening and is dismissed with "Later". It never comes back.
- **Always available afterwards** in Settings > Support Terminus.
- Outside the stores (IPA through SideStore, APK installed by hand), no product is available: the invitation does not appear, and Settings say that donations will come with the store version.
- Donating unlocks nothing: the app is identical with or without.

## Products to create

**Consumable** in-app purchases (one can donate several times):

| Size | App Store Connect (product ID) | Play Console (product ID) | Suggested price |
|---|---|---|---|
| Small | `dev.chevrier.terminus.tip.small` | `tip_small` | 1 € |
| Medium | `dev.chevrier.terminus.tip.medium` | `tip_medium` | 3 € |
| Large | `dev.chevrier.terminus.tip.large` | `tip_large` | 5 € |

The displayed name (for example "A coffee") comes from the store, not from the code.

## Prerequisites

- **Apple**: an Apple Developer Program account ($99 per year) is mandatory to publish on the App Store, even a free app. Enable the Small Business Program for a 15% commission instead of 30%. Fill in the "Paid Applications" agreement to be able to sell in-app purchases.
- **Google**: a Play Console account ($25 once) and a merchant profile. 15% commission on the first million dollars per year.
- Both Apple and Google require their in-app purchases for a donation that goes to the app's developer: no link to an external payment page in the app.

## Implementation

- iOS: `apps/ios/Terminus/Sources/TipJar.swift` (StoreKit 2, `Transaction.updates` observed at launch) and `DonationView.swift`.
- Android: `apps/android/terminus/.../TipJar.kt` (Billing 9.1, purchase consumed immediately) and `DonationScreen.kt`.
- Local counters (`UsageStats`: number of launches, invitation already shown) in `terminus.json`, never sent anywhere.

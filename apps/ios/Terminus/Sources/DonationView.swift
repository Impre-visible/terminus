import StoreKit
import SwiftUI

/// "Support Terminus": shown once as a sheet, then reachable from Settings.
struct DonationView: View {
    @Environment(TipJar.self) private var tipJar
    @Environment(\.dismiss) private var dismiss
    var isPrompt = false

    var body: some View {
        NavigationStack {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 12) {
                        Image(systemName: "heart.circle.fill")
                            .font(.system(size: 44))
                            .foregroundStyle(.pink)
                            .accessibilityHidden(true)
                        Text(L10n.donationHeadline)
                            .font(.headline)
                        Text(L10n.donationBody)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                }

                if tipJar.thanked {
                    Section {
                        Label(L10n.donationThanks, systemImage: "checkmark.seal.fill")
                            .foregroundStyle(.green)
                    }
                } else if tipJar.available {
                    Section {
                        ForEach(tipJar.products, id: \.id) { product in
                            Button {
                                Task { await tipJar.buy(product) }
                            } label: {
                                HStack {
                                    Text(product.displayName)
                                    Spacer()
                                    Text(product.displayPrice).monospacedDigit()
                                }
                            }
                            .disabled(tipJar.purchasing)
                        }
                    } footer: {
                        Text(L10n.donationFooter)
                    }
                } else if tipJar.loaded {
                    Section {
                        Text(L10n.donationUnavailable(store: "App Store"))
                            .foregroundStyle(.secondary)
                    }
                } else {
                    Section { ProgressView() }
                }
            }
            .navigationTitle(L10n.donationTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if isPrompt {
                        Button(L10n.commonLater) { dismiss() }
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    if !isPrompt || tipJar.thanked {
                        Button(L10n.commonOk) { dismiss() }
                    }
                }
            }
            .task { await tipJar.load() }
        }
    }
}

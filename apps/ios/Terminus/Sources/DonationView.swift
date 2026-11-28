import StoreKit
import SwiftUI

/// « Soutenir Terminus » : présenté une seule fois en feuille, puis accessible depuis les Réglages.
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
                        Text("Terminus est gratuit, sans publicité et open source.")
                            .font(.headline)
                        Text("Si l'appli t'aide au quotidien, tu peux participer aux frais : comptes développeur, mise à jour des données des réseaux. C'est facultatif et ça ne change rien à l'appli.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                }

                if tipJar.thanked {
                    Section {
                        Label("Merci beaucoup pour ton soutien !", systemImage: "checkmark.seal.fill")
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
                        Text("Paiement unique par ton compte App Store, sans abonnement.")
                    }
                } else if tipJar.loaded {
                    Section {
                        Text("Les dons seront possibles dans la version App Store de Terminus.")
                            .foregroundStyle(.secondary)
                    }
                } else {
                    Section { ProgressView() }
                }
            }
            .navigationTitle("Soutenir Terminus")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if isPrompt {
                        Button("Plus tard") { dismiss() }
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    if !isPrompt || tipJar.thanked {
                        Button("OK") { dismiss() }
                    }
                }
            }
            .task { await tipJar.load() }
        }
    }
}

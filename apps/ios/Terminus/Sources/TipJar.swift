import Foundation
import Observation
import StoreKit

/// Dons par achats intégrés « consommables » (StoreKit 2). Hors App Store (SideStore, produits
/// non configurés), la liste reste vide : l'appli ne propose alors jamais de don.
@MainActor
@Observable
final class TipJar {
    static let productIds = [
        "dev.chevrier.terminus.tip.small",
        "dev.chevrier.terminus.tip.medium",
        "dev.chevrier.terminus.tip.large",
    ]

    private(set) var products: [Product] = []
    private(set) var loaded = false
    private(set) var purchasing = false
    var thanked = false

    var available: Bool { !products.isEmpty }

    func load() async {
        guard !loaded else { return }
        products = ((try? await Product.products(for: Self.productIds)) ?? []).sorted { $0.price < $1.price }
        loaded = true
    }

    func buy(_ product: Product) async {
        purchasing = true
        defer { purchasing = false }
        guard let result = try? await product.purchase() else { return }
        if case .success(let verification) = result, case .verified(let transaction) = verification {
            await transaction.finish()
            thanked = true
        }
    }

    /// Termine les achats restés en attente (validation parentale, coupure réseau...).
    static func listenForTransactions() async {
        for await update in Transaction.updates {
            if case .verified(let transaction) = update { await transaction.finish() }
        }
    }
}

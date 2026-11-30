import Foundation
import Observation
import StoreKit

/// Donations through consumable in-app purchases (StoreKit 2). Outside the App Store (SideStore,
/// products not configured), the list stays empty and the app never offers a donation.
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

    /// Finishes purchases left pending (parental approval, network loss...).
    static func listenForTransactions() async {
        for await update in Transaction.updates {
            if case .verified(let transaction) = update { await transaction.finish() }
        }
    }
}

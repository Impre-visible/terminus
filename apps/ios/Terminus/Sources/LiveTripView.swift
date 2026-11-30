import Shared
import SwiftUI

/// Trajet en cours, sur plusieurs tronçons. Sans moteur de détection, les arrêts défilent en
/// simulation (toutes les 3 s) pour essayer les alertes de correspondance et d'arrivée.
struct LiveTripView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let itinerary: Itinerary
    let alertStopsBefore: Int
    let alertBeforeTransfer: Bool

    /// Une étape = un arrêt d'un tronçon. Le dernier arrêt d'un tronçon est une correspondance.
    private struct Step: Hashable {
        let stopId: String
        let leg: Int
        let isLegEnd: Bool
    }

    @State private var current = 0
    @State private var alertedFinal = false
    @State private var alertedTransfers: Set<Int> = []
    @State private var buzz = 0

    private var steps: [Step] {
        var out: [Step] = []
        for (i, leg) in itinerary.legs.enumerated() {
            let ids = leg.stopIds
            for (k, id) in ids.enumerated() {
                // L'arrêt de montée d'un tronçon suivant est déjà compté comme fin du précédent.
                if i > 0 && k == 0 && id == itinerary.legs[i - 1].toStop { continue }
                out.append(Step(stopId: id, leg: i, isLegEnd: k == ids.count - 1))
            }
        }
        return out
    }

    private var left: Int { steps.count - 1 - current }
    private var legIndex: Int { steps[min(current, steps.count - 1)].leg }
    private var leg: Leg { itinerary.legs[legIndex] }
    private var destination: String { store.stopName(steps.last?.stopId ?? "") }

    /// Prochaine correspondance encore devant nous, si elle existe.
    private var nextTransfer: (index: Int, step: Step)? {
        steps.enumerated().first { $0.offset >= current && $0.element.isLegEnd && $0.element.leg < itinerary.legs.count - 1 }
            .map { (index: $0.offset, step: $0.element) }
    }

    private var status: String {
        if alertedFinal { return "Descends au prochain arrêt" }
        if let t = nextTransfer {
            let nextLine = itinerary.legs[t.step.leg + 1].line.shortName
            return t.index - current == 1
                ? "Prochain arrêt : correspondance avec la ligne \(nextLine)"
                : "Correspondance à \(store.stopName(t.step.stopId)) avec la ligne \(nextLine)"
        }
        return "Je te préviens \(alertStopsBefore.stopsText) avant \(destination)"
    }

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 8) {
                        LineBadge(line: leg.line)
                        Text("vers \(leg.direction.headsign)")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    Text(left == 0 ? "Arrivé" : "Encore \(left.stopsText)")
                        .font(.largeTitle.bold())
                        .monospacedDigit()
                        .contentTransition(.numericText())
                    Text(status)
                        .font(.subheadline)
                        .foregroundStyle(alertedFinal ? Color.orange : Color.secondary)
                }
                .padding(.vertical, 4)
                .listRowBackground(Color.clear)
            }

            Section {
                ForEach(Array(steps.enumerated()), id: \.offset) { i, step in
                    let line = itinerary.legs[step.leg].line
                    HStack(spacing: 12) {
                        Circle()
                            .fill(i < current ? Color.secondary.opacity(0.4) : Color(hex: line.color))
                            .frame(width: i == current ? 14 : 9)
                            .overlay {
                                if i == current { Circle().fill(.background).frame(width: 6) }
                            }
                            .frame(width: 16)
                        Text(store.stopName(step.stopId))
                            .fontWeight(i == current || step.isLegEnd ? .semibold : .regular)
                            .foregroundStyle(i < current ? .secondary : .primary)
                        Spacer()
                        if step.isLegEnd && step.leg < itinerary.legs.count - 1 {
                            LineBadge(line: itinerary.legs[step.leg + 1].line, size: 20)
                        } else if i == current {
                            Text("ici").font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                }
            }

            Section {
                Button("Ce n'est pas mon trajet", role: .destructive) { dismiss() }
            }
        }
        .navigationTitle("Simulation")
        .navigationBarTitleDisplayMode(.inline)
        .animation(.default, value: current)
        .sensoryFeedback(.impact(weight: .heavy), trigger: buzz)
        .task { await run() }
    }

    private func run() async {
        await Notifier.requestAuthorization()
        while current < steps.count - 1 {
            try? await Task.sleep(for: .seconds(3))
            if Task.isCancelled { return }
            current += 1
            if alertBeforeTransfer, let t = nextTransfer, t.index - current == 1, !alertedTransfers.contains(t.index) {
                alertedTransfers.insert(t.index)
                vibrate()
                await Notifier.transferAlert(stopName: store.stopName(t.step.stopId), nextLine: itinerary.legs[t.step.leg + 1].line.shortName)
            }
            if !alertedFinal && left <= alertStopsBefore {
                alertedFinal = true
                vibrate()
                await Notifier.stopAlert(stopName: destination, lineName: leg.line.shortName)
            }
        }
    }

    private func vibrate() {
        if store.data.settings.vibrate { buzz += 1 }
    }
}

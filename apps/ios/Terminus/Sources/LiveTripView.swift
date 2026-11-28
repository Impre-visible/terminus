import Shared
import SwiftUI

/// Trajet en cours. Sans moteur de détection, les arrêts défilent en simulation
/// (toutes les 3 s) pour essayer l'alerte, la vibration et la notification.
struct LiveTripView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let route: LineOption
    let alertStopsBefore: Int

    @State private var current = 0
    @State private var alerted = false

    private var stops: [String] { route.stopIds }
    private var buzz: Bool { alerted && store.data.settings.vibrate }
    private var left: Int { stops.count - 1 - current }
    private var destination: String { store.stopName(stops.last ?? "") }
    private var alertStop: String {
        let i = max(0, stops.count - 1 - alertStopsBefore)
        return store.stopName(stops[i])
    }

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Ligne \(route.line.shortName) vers \(destination)")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                    Text(left == 0 ? "Arrivé" : "Encore \(left.stopsText)")
                        .font(.largeTitle.bold())
                        .monospacedDigit()
                        .contentTransition(.numericText())
                    Text(alerted ? "Descends au prochain arrêt" : "Je te préviens à \(alertStop)")
                        .font(.subheadline)
                        .foregroundStyle(alerted ? Color.orange : Color.secondary)
                }
                .padding(.vertical, 4)
                .listRowBackground(Color.clear)
            }

            Section {
                ForEach(Array(stops.enumerated()), id: \.offset) { i, id in
                    HStack(spacing: 12) {
                        Circle()
                            .fill(i < current ? Color.secondary.opacity(0.4) : Color(hex: route.line.color))
                            .frame(width: i == current ? 14 : 9)
                            .overlay {
                                if i == current { Circle().fill(.background).frame(width: 6) }
                            }
                            .frame(width: 16)
                        Text(store.stopName(id))
                            .fontWeight(i == current || i == stops.count - 1 ? .semibold : .regular)
                            .foregroundStyle(i < current ? .secondary : .primary)
                        Spacer()
                        if i == current {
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
        while current < stops.count - 1 {
            try? await Task.sleep(for: .seconds(3))
            if Task.isCancelled { return }
            current += 1
            if !alerted && left <= alertStopsBefore {
                alerted = true
                await Notifier.stopAlert(stopName: destination, lineName: route.line.shortName)
            }
        }
    }
}

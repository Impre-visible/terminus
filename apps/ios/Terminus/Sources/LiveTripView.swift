import Shared
import SwiftUI

/// Trip in progress, over several legs. Without a detection engine, stops advance in a
/// simulation (every 3 s) to try the transfer and arrival alerts.
struct LiveTripView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let itinerary: Itinerary
    let alertStopsBefore: Int

    /// One step = one stop of a leg. The last stop of a leg is a transfer.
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
                // The boarding stop of a following leg is already counted as the end of the previous one.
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

    /// Next transfer still ahead, if any.
    private var nextTransfer: (index: Int, step: Step)? {
        steps.enumerated().first { $0.offset >= current && $0.element.isLegEnd && $0.element.leg < itinerary.legs.count - 1 }
            .map { (index: $0.offset, step: $0.element) }
    }

    private var status: String {
        if alertedFinal { return L10n.liveGetOffNext }
        if let t = nextTransfer {
            let nextLine = itinerary.legs[t.step.leg + 1].line.shortName
            return t.index - current == 1
                ? L10n.liveNextTransfer(line: nextLine)
                : L10n.liveTransferAt(stop: store.stopName(t.step.stopId), line: nextLine)
        }
        return L10n.liveWillAlert(count: alertStopsBefore, destination: destination)
    }

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 8) {
                        LineBadge(line: leg.line)
                        Text(L10n.tripTowards(headsign: leg.direction.headsign))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    Text(left == 0 ? L10n.liveArrived : L10n.liveStopsLeft(count: left))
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
                            Text(L10n.liveHere).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                }
            }

            Section {
                Button(L10n.liveNotMyTrip, role: .destructive) { dismiss() }
            }
        }
        .navigationTitle(L10n.liveTitle)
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
            // Before the last stop of every leg (each transfer), with the same distance as the arrival alert.
            if let t = nextTransfer, (1...max(1, alertStopsBefore)).contains(t.index - current), !alertedTransfers.contains(t.index) {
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

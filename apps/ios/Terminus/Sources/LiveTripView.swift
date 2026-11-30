import Shared
import SwiftUI

/// Trip in progress, over several legs. Without a detection engine, stops advance in a
/// simulation run by LiveTripController: it keeps going when the phone is locked, with the
/// Live Activity on the lock screen and in the Dynamic Island, and alerts scheduled in advance.
struct LiveTripView: View {
    @Environment(AppStore.self) private var store
    @Environment(LiveTripController.self) private var live
    @Environment(\.dismiss) private var dismiss

    let itinerary: Itinerary
    let alertStopsBefore: Int
    let tripName: String

    /// Changes at each alert, only when vibration is enabled.
    private var buzz: Int { store.data.settings.vibrate ? live.alertTick : 0 }

    private func problemText(_ problem: LiveTripController.ActivityProblem) -> String {
        switch problem {
        case .disabled: L10n.liveActivityDisabled
        case .missingExtension: L10n.liveActivityMissing
        case .failed(let error): L10n.liveActivityFailed(error: error)
        }
    }

    var body: some View {
        List {
            if let leg = live.currentLeg, live.isRunning(itinerary) || live.itinerary?.signature == itinerary.signature {
                Section {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack(spacing: 8) {
                            Image(systemName: TripActivityAttributes.symbol(forMode: leg.line.mode))
                                .font(.title2.weight(.semibold))
                                .foregroundStyle(Color(hex: leg.line.color))
                                .accessibilityHidden(true)
                            LineBadge(line: leg.line)
                            Text(L10n.tripTowards(headsign: leg.direction.headsign))
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                        Text(live.stopsLeft == 0 ? L10n.liveArrived : L10n.liveStopsLeft(count: live.stopsLeft))
                            .font(.largeTitle.bold())
                            .monospacedDigit()
                            .contentTransition(.numericText())
                        Text(live.status)
                            .font(.subheadline)
                            .foregroundStyle(live.getOffNext ? Color.orange : Color.secondary)
                    }
                    .padding(.vertical, 4)
                    .listRowBackground(Color.clear)
                } footer: {
                    VStack(alignment: .leading, spacing: 6) {
                        if live.running { Text(L10n.liveBackgroundHint) }
                        if let problem = live.activityProblem {
                            Label(problemText(problem), systemImage: "exclamationmark.triangle")
                                .foregroundStyle(.orange)
                        }
                    }
                }

                Section {
                    ForEach(Array(live.steps.enumerated()), id: \.offset) { i, step in
                        let line = itinerary.legs[step.leg].line
                        HStack(spacing: 12) {
                            Circle()
                                .fill(i < live.current ? Color.secondary.opacity(0.4) : Color(hex: line.color))
                                .frame(width: i == live.current ? 14 : 9)
                                .overlay {
                                    if i == live.current { Circle().fill(.background).frame(width: 6) }
                                }
                                .frame(width: 16)
                            Text(store.stopName(step.stopId))
                                .fontWeight(i == live.current || step.isLegEnd ? .semibold : .regular)
                                .foregroundStyle(i < live.current ? .secondary : .primary)
                            Spacer()
                            if step.isLegEnd && step.leg < itinerary.legs.count - 1 {
                                LineBadge(line: itinerary.legs[step.leg + 1].line, size: 20)
                            } else if i == live.current {
                                Text(L10n.liveHere).font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                    }
                }
            }

            Section {
                Button(L10n.liveNotMyTrip, role: .destructive) {
                    live.stop()
                    dismiss()
                }
            }
        }
        .navigationTitle(L10n.liveTitle)
        .navigationBarTitleDisplayMode(.inline)
        .animation(.default, value: live.current)
        .sensoryFeedback(.impact(weight: .heavy), trigger: buzz)
        .onAppear {
            if !live.isRunning(itinerary) {
                live.start(itinerary: itinerary, alertStopsBefore: alertStopsBefore, tripName: tripName, store: store)
            }
        }
    }
}

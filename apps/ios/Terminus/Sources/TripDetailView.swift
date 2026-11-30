import Shared
import SwiftUI

struct TripDetailView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    let tripId: String

    @State private var showEdit = false
    @State private var confirmDelete = false

    private var trip: Trip? { store.trips.first { $0.id == tripId } }

    var body: some View {
        List {
            if let trip {
                let routes = store.routes(for: trip)
                if routes.isEmpty {
                    Section {
                        Text(L10n.tripNoRoute)
                            .foregroundStyle(.secondary)
                    }
                }
                ForEach(Array(routes.enumerated()), id: \.offset) { i, route in
                    Section {
                        ForEach(Array(route.legs.enumerated()), id: \.offset) { j, leg in
                            if j > 0 {
                                Label(
                                    leg.fromStop == route.legs[j - 1].toStop
                                        ? L10n.tripTransferAt(stop: store.stopName(leg.fromStop))
                                        : L10n.tripWalkTo(stop: store.stopName(leg.fromStop)),
                                    systemImage: "figure.walk"
                                )
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                            }
                            DisclosureGroup {
                                ForEach(Array(leg.stopIds.enumerated()), id: \.offset) { k, id in
                                    HStack(spacing: 12) {
                                        Circle()
                                            .fill(Color(hex: leg.line.color))
                                            .frame(width: k == 0 || k == leg.stopIds.count - 1 ? 10 : 6)
                                            .frame(width: 12)
                                        Text(store.stopName(id)).font(.subheadline)
                                    }
                                }
                            } label: {
                                HStack(spacing: 12) {
                                    LineBadge(line: leg.line)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("\(store.stopName(leg.fromStop)) → \(store.stopName(leg.toStop))")
                                        Text(L10n.tripTowards(headsign: leg.direction.headsign) + " · " + L10n.commonStops(count: Int(leg.stopCount)))
                                            .font(.footnote)
                                            .foregroundStyle(.secondary)
                                    }
                                }
                            }
                        }
                        NavigationLink {
                            LiveTripView(
                                itinerary: route,
                                alertStopsBefore: Int(trip.alertStopsBefore),
                                alertBeforeTransfer: trip.alertBeforeTransfer
                            )
                        } label: {
                            Label(L10n.tripTryAlert, systemImage: "play.circle")
                        }
                    } header: {
                        Text(routes.count > 1 ? L10n.tripRouteNumber(number: String(i + 1)) : L10n.tripRoute)
                    }
                }

                Section {
                    Toggle(L10n.tripFollow, isOn: Binding(
                        get: { trip.active },
                        set: { store.update(trip, active: $0) }
                    ))
                    Stepper(value: Binding(
                        get: { Int(trip.alertStopsBefore) },
                        set: { store.update(trip, alertStopsBefore: $0) }
                    ), in: 1...3) {
                        LabeledContent(L10n.alertNotifyMe, value: L10n.alertStopsBefore(count: Int(trip.alertStopsBefore)))
                    }
                    if routes.contains(where: { $0.transfers > 0 }) {
                        Toggle(L10n.alertBeforeTransfer, isOn: Binding(
                            get: { trip.alertBeforeTransfer },
                            set: { store.update(trip, alertBeforeTransfer: $0) }
                        ))
                    }
                } footer: {
                    Text(L10n.tripDetectionFooter)
                }

                Section {
                    Button(L10n.tripDelete, role: .destructive) { confirmDelete = true }
                }
                .confirmationDialog(L10n.tripDeleteConfirm(name: trip.name), isPresented: $confirmDelete, titleVisibility: .visible) {
                    Button(L10n.commonDelete, role: .destructive) {
                        store.delete(trip)
                        dismiss()
                    }
                }
            }
        }
        .navigationTitle(trip?.name ?? L10n.tripTitle)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            Button(L10n.commonEdit) { showEdit = true }
                .disabled(trip == nil)
        }
        .sheet(isPresented: $showEdit) { TripEditorView(trip: trip) }
    }
}

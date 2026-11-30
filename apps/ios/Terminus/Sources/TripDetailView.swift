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
                        Text("Plus aucun itinéraire ne relie ces arrêts. Modifie le trajet.")
                            .foregroundStyle(.secondary)
                    }
                }
                ForEach(Array(routes.enumerated()), id: \.offset) { i, route in
                    Section {
                        ForEach(Array(route.legs.enumerated()), id: \.offset) { j, leg in
                            if j > 0 {
                                Label(
                                    leg.fromStop == route.legs[j - 1].toStop
                                        ? "Correspondance à \(store.stopName(leg.fromStop))"
                                        : "À pied jusqu'à \(store.stopName(leg.fromStop))",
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
                                        Text("vers \(leg.direction.headsign) · \(Int(leg.stopCount).stopsText)")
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
                            Label("Essayer l'alerte", systemImage: "play.circle")
                        }
                    } header: {
                        Text(routes.count > 1 ? "Itinéraire \(i + 1)" : "Itinéraire")
                    }
                }

                Section {
                    Toggle("Suivre ce trajet", isOn: Binding(
                        get: { trip.active },
                        set: { store.update(trip, active: $0) }
                    ))
                    Stepper(value: Binding(
                        get: { Int(trip.alertStopsBefore) },
                        set: { store.update(trip, alertStopsBefore: $0) }
                    ), in: 1...3) {
                        LabeledContent("Me prévenir", value: "\(Int(trip.alertStopsBefore).stopsText) avant")
                    }
                    if routes.contains(where: { $0.transfers > 0 }) {
                        Toggle("Aussi avant chaque correspondance", isOn: Binding(
                            get: { trip.alertBeforeTransfer },
                            set: { store.update(trip, alertBeforeTransfer: $0) }
                        ))
                    }
                } footer: {
                    Text("La détection automatique arrive avec le moteur de détection. En attendant, « Essayer l'alerte » fait défiler les arrêts.")
                }

                Section {
                    Button("Supprimer le trajet", role: .destructive) { confirmDelete = true }
                }
                .confirmationDialog("Supprimer « \(trip.name) » ?", isPresented: $confirmDelete, titleVisibility: .visible) {
                    Button("Supprimer", role: .destructive) {
                        store.delete(trip)
                        dismiss()
                    }
                }
            }
        }
        .navigationTitle(trip?.name ?? "Trajet")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            Button("Modifier") { showEdit = true }
                .disabled(trip == nil)
        }
        .sheet(isPresented: $showEdit) { TripEditorView(trip: trip) }
    }
}

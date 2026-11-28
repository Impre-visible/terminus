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
                let route = store.route(for: trip)
                if let route {
                    Section {
                        HStack(spacing: 14) {
                            LineBadge(line: route.line, size: 44)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(route.line.longName.isEmpty ? "Ligne \(route.line.shortName)" : route.line.longName)
                                    .lineLimit(2)
                                Text("\(Int(route.stopCount).stopsText) · aller ou retour")
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .padding(.vertical, 4)
                    }

                    Section("Arrêts") {
                        ForEach(Array(route.stopIds.enumerated()), id: \.offset) { i, id in
                            HStack(spacing: 12) {
                                Circle()
                                    .fill(Color(hex: route.line.color))
                                    .frame(width: i == 0 || i == route.stopIds.count - 1 ? 12 : 8)
                                    .frame(width: 14)
                                Text(store.stopName(id))
                                    .fontWeight(i == 0 || i == route.stopIds.count - 1 ? .semibold : .regular)
                            }
                        }
                    }
                } else {
                    Section {
                        Text("Plus aucune ligne directe ne relie ces arrêts. Modifie le trajet.")
                            .foregroundStyle(.secondary)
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
                }

                if let route {
                    Section {
                        NavigationLink {
                            LiveTripView(route: route, alertStopsBefore: Int(trip.alertStopsBefore))
                        } label: {
                            Label("Essayer l'alerte", systemImage: "play.circle")
                        }
                    } footer: {
                        Text("La détection automatique arrive avec le moteur de détection. En attendant, la simulation fait défiler les arrêts pour essayer l'alerte.")
                    }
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

import Shared
import SwiftUI

/// Création ou modification d'un trajet (feuille modale). Le trajet garde une ou plusieurs
/// variantes (avec 0, 1, 2 correspondances ou plus) : la détection reconnaîtra celle du jour.
struct TripEditorView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let trip: Trip?

    @State private var name = ""
    @State private var stopA: String?
    @State private var stopB: String?
    @State private var plans: [Itinerary] = []
    @State private var selected: [String] = []
    @State private var alertBefore = 1
    @State private var alertBeforeTransfer = false
    @State private var loaded = false

    private var chosen: [Itinerary] { plans.filter { selected.contains($0.signature) } }
    private var canSave: Bool { stopA != nil && stopB != nil && stopA != stopB && !chosen.isEmpty }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Nom, par exemple Maison ⇄ Travail", text: $name)
                }

                Section {
                    NavigationLink {
                        StopPickerView(title: "Arrêt A") { stopA = $0.id }
                    } label: {
                        LabeledContent("Arrêt A", value: stopA.map(store.stopName) ?? "Choisir")
                    }
                    NavigationLink {
                        StopPickerView(title: "Arrêt B") { stopB = $0.id }
                    } label: {
                        LabeledContent("Arrêt B", value: stopB.map(store.stopName) ?? "Choisir")
                    }
                } footer: {
                    Text("Un trajet vaut dans les deux sens : Terminus reconnaît l'aller et le retour.")
                }

                if stopA != nil && stopB != nil {
                    Section {
                        if stopA == stopB {
                            Text("Choisis deux arrêts différents.").foregroundStyle(.secondary)
                        } else if plans.isEmpty {
                            Text("Aucun itinéraire trouvé entre ces deux arrêts.").foregroundStyle(.secondary)
                        } else {
                            ForEach(plans, id: \.signature) { plan in
                                Button {
                                    toggle(plan.signature)
                                } label: {
                                    HStack {
                                        ItineraryLabel(itinerary: plan)
                                        Spacer()
                                        if selected.contains(plan.signature) {
                                            Image(systemName: "checkmark")
                                                .fontWeight(.semibold)
                                                .foregroundStyle(.tint)
                                        }
                                    }
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                .accessibilityAddTraits(selected.contains(plan.signature) ? .isSelected : [])
                            }
                        }
                    } header: {
                        Text("Itinéraires")
                    } footer: {
                        Text("Coche tous ceux que tu prends selon les jours : Terminus reconnaîtra celui du moment.")
                    }
                }

                Section {
                    Stepper(value: $alertBefore, in: 1...3) {
                        LabeledContent("Me prévenir", value: "\(alertBefore.stopsText) avant")
                    }
                    if chosen.contains(where: { $0.transfers > 0 }) {
                        Toggle("Aussi avant chaque correspondance", isOn: $alertBeforeTransfer)
                    }
                } header: {
                    Text("Alerte")
                } footer: {
                    Text("Tes trajets restent sur cet iPhone.")
                }
            }
            .navigationTitle(trip == nil ? "Nouveau trajet" : "Modifier le trajet")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Annuler") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(trip == nil ? "Ajouter" : "Enregistrer") { save() }
                        .disabled(!canSave)
                }
            }
            .onAppear(perform: load)
            .onChange(of: stopA) { replan() }
            .onChange(of: stopB) { replan() }
        }
    }

    private func toggle(_ signature: String) {
        if let i = selected.firstIndex(of: signature) { selected.remove(at: i) } else { selected.append(signature) }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let trip {
            name = trip.name
            stopA = trip.stopA
            stopB = trip.stopB
            alertBefore = Int(trip.alertStopsBefore)
            alertBeforeTransfer = trip.alertBeforeTransfer
            replan()
            selected = store.routes(for: trip).map(\.signature).filter { s in plans.contains { $0.signature == s } }
            if selected.isEmpty, let first = plans.first { selected = [first.signature] }
        } else {
            alertBefore = Int(store.data.settings.defaultAlertStopsBefore)
        }
    }

    /// Le calcul se fait quand les arrêts changent, pas à chaque rendu.
    private func replan() {
        guard let a = stopA, let b = stopB, a != b else {
            plans = []
            return
        }
        plans = store.itineraries(from: a, to: b)
        selected = selected.filter { s in plans.contains { $0.signature == s } }
        if selected.isEmpty, let first = plans.first { selected = [first.signature] }
    }

    private func save() {
        guard let a = stopA, let b = stopB else { return }
        let fallback = "\(store.stopName(a)) ⇄ \(store.stopName(b))"
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        store.upsert(Trip(
            id: trip?.id ?? UUID().uuidString,
            name: trimmed.isEmpty ? fallback : trimmed,
            networkId: store.networkId,
            stopA: a,
            stopB: b,
            lineId: nil,
            alertStopsBefore: Int32(alertBefore),
            active: trip?.active ?? true,
            createdAt: trip?.createdAt ?? Date().timeIntervalSince1970,
            variants: chosen.map { TripRoutes.shared.variant(itinerary: $0) },
            alertBeforeTransfer: alertBeforeTransfer
        ))
        Task { await Notifier.requestAuthorization() }
        dismiss()
    }
}

/// Recherche d'arrêt par nom, avec les lignes qui le desservent.
struct StopPickerView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let title: String
    let onPick: (Stop) -> Void

    @State private var query = ""

    var body: some View {
        List {
            if query.isEmpty {
                Text("Tape le nom de l'arrêt, par exemple « Bellecour » ou « part dieu ».")
                    .foregroundStyle(.secondary)
            } else {
                let results = store.search(query)
                if results.isEmpty {
                    ContentUnavailableView.search(text: query)
                }
                ForEach(results, id: \.id) { stop in
                    Button {
                        onPick(stop)
                        dismiss()
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(stop.name).foregroundStyle(.primary)
                            LineBadges(lines: store.lines(at: stop.id))
                        }
                        .padding(.vertical, 2)
                    }
                }
            }
        }
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: "Nom de l'arrêt")
        .autocorrectionDisabled()
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
    }
}

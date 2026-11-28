import Shared
import SwiftUI

/// Création ou modification d'un trajet (feuille modale).
struct TripEditorView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let trip: Trip?

    @State private var name = ""
    @State private var stopA: String?
    @State private var stopB: String?
    @State private var lineId: String?
    @State private var alertBefore = 1
    @State private var loaded = false

    private var options: [LineOption] {
        guard let a = stopA, let b = stopB else { return [] }
        let forward = store.options(from: a, to: b)
        return forward.isEmpty ? store.options(from: b, to: a) : forward
    }

    private var canSave: Bool { stopA != nil && stopB != nil && stopA != stopB && !options.isEmpty }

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
                    Section("Ligne") {
                        if stopA == stopB {
                            Text("Choisis deux arrêts différents.").foregroundStyle(.secondary)
                        } else if options.isEmpty {
                            Text("Aucune ligne directe entre ces deux arrêts.").foregroundStyle(.secondary)
                        } else {
                            Picker("Ligne", selection: $lineId) {
                                ForEach(options, id: \.line.id) { option in
                                    HStack(spacing: 12) {
                                        LineBadge(line: option.line)
                                        VStack(alignment: .leading) {
                                            Text(option.line.longName.isEmpty ? option.line.shortName : option.line.longName)
                                                .lineLimit(1)
                                            Text(Int(option.stopCount).stopsText)
                                                .font(.footnote)
                                                .foregroundStyle(.secondary)
                                        }
                                    }
                                    .tag(Optional(option.line.id))
                                }
                            }
                            .pickerStyle(.inline)
                            .labelsHidden()
                        }
                    }
                }

                Section {
                    Stepper(value: $alertBefore, in: 1...3) {
                        LabeledContent("Me prévenir", value: "\(alertBefore.stopsText) avant")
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
            .onChange(of: stopA) { pickDefaultLine() }
            .onChange(of: stopB) { pickDefaultLine() }
        }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let trip {
            name = trip.name
            stopA = trip.stopA
            stopB = trip.stopB
            lineId = trip.lineId
            alertBefore = Int(trip.alertStopsBefore)
        } else {
            alertBefore = Int(store.data.settings.defaultAlertStopsBefore)
        }
    }

    private func pickDefaultLine() {
        if !options.contains(where: { $0.line.id == lineId }) {
            lineId = options.first?.line.id
        }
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
            lineId: lineId,
            alertStopsBefore: Int32(alertBefore),
            active: trip?.active ?? true,
            createdAt: trip?.createdAt ?? Date().timeIntervalSince1970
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

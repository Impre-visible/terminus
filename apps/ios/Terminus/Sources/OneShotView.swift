import Shared
import SwiftUI

/// « Préviens-moi avant tel arrêt » : un choix d'arrêt, sans créer de trajet.
struct OneShotView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var query = ""

    var body: some View {
        List {
            if let alert = store.data.oneShot, query.isEmpty {
                Section {
                    HStack {
                        Label(store.stopName(alert.stopId), systemImage: "bell.fill")
                        Spacer()
                        Button("Annuler", role: .destructive) { store.setOneShot(stopId: nil) }
                            .buttonStyle(.borderless)
                    }
                } header: {
                    Text("Alerte en cours")
                } footer: {
                    Text("Je te préviendrai \(Int(alert.alertStopsBefore).stopsText) avant, quelle que soit la ligne.")
                }
            }

            if query.isEmpty {
                Section {
                    Text("Cherche l'arrêt où tu descends, puis range ton téléphone : Terminus trouvera la ligne et te préviendra juste avant.")
                        .foregroundStyle(.secondary)
                }
            } else {
                let results = store.search(query)
                if results.isEmpty {
                    ContentUnavailableView.search(text: query)
                }
                ForEach(results, id: \.id) { stop in
                    Button {
                        store.setOneShot(stopId: stop.id)
                        Task { await Notifier.requestAuthorization() }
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
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: "Arrêt où descendre")
        .autocorrectionDisabled()
        .navigationTitle("Préviens-moi")
    }
}

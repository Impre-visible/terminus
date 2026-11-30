import Shared
import SwiftUI

/// "Alert me before this stop": pick a stop, without creating a trip.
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
                        Button(L10n.commonCancel, role: .destructive) { store.setOneShot(stopId: nil) }
                            .buttonStyle(.borderless)
                    }
                } header: {
                    Text(L10n.oneShotCurrent)
                } footer: {
                    Text(L10n.oneShotFooter(count: Int(alert.alertStopsBefore)))
                }
            }

            if query.isEmpty {
                Section {
                    Text(L10n.oneShotHint)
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
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: L10n.oneShotPrompt)
        .autocorrectionDisabled()
        .navigationTitle(L10n.oneShotTitle)
    }
}

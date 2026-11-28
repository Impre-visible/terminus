import Shared
import SwiftUI
import UIKit
import UserNotifications

struct SettingsView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    @State private var notifications: UNAuthorizationStatus = .notDetermined
    @State private var confirmErase = false

    private var version: String {
        let info = Bundle.main.infoDictionary
        let short = info?["CFBundleShortVersionString"] as? String ?? "?"
        let build = info?["CFBundleVersion"] as? String ?? "?"
        return "\(short) (\(build))"
    }

    var body: some View {
        NavigationStack {
            Form {
                if let network = store.network {
                    Section {
                        LabeledContent("Ville", value: network.city)
                        LabeledContent("Réseau", value: network.name)
                        LabeledContent("Lignes", value: "\(network.lines.count)")
                        LabeledContent("Arrêts", value: "\(network.stops.count)")
                    } header: {
                        Text("Réseau")
                    } footer: {
                        Text("D'autres villes arriveront avec le catalogue de réseaux.")
                    }
                }

                Section("Alertes") {
                    Stepper(value: Binding(
                        get: { Int(store.data.settings.defaultAlertStopsBefore) },
                        set: { store.updateSettings(defaultAlertStopsBefore: $0) }
                    ), in: 1...3) {
                        LabeledContent("Par défaut", value: "\(Int(store.data.settings.defaultAlertStopsBefore).stopsText) avant")
                    }
                    Toggle("Vibrer", isOn: Binding(
                        get: { store.data.settings.vibrate },
                        set: { store.updateSettings(vibrate: $0) }
                    ))
                    notificationRow
                }

                Section {
                    LabeledContent("Stockage", value: "Sur cet iPhone")
                    Button("Effacer tous mes trajets", role: .destructive) { confirmErase = true }
                } header: {
                    Text("Données")
                } footer: {
                    Text("Aucun compte, aucun serveur : tes trajets ne quittent pas le téléphone.")
                }

                Section {
                    NavigationLink {
                        DonationView()
                    } label: {
                        Label("Soutenir Terminus", systemImage: "heart")
                    }
                } footer: {
                    Text("Terminus est gratuit et open source.")
                }

                Section("À propos") {
                    LabeledContent("Version", value: version)
                    if let source = store.network?.source {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Données du réseau")
                            Text("\(source.attribution), licence \(source.license)")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                        if let url = URL(string: source.url) {
                            Link("Source des données", destination: url)
                        }
                    }
                }
            }
            .navigationTitle("Réglages")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("OK") { dismiss() }
                }
            }
            .confirmationDialog("Effacer tous les trajets ?", isPresented: $confirmErase, titleVisibility: .visible) {
                Button("Effacer", role: .destructive) { store.deleteAll() }
            }
            .task { notifications = await Notifier.status() }
        }
    }

    @ViewBuilder
    private var notificationRow: some View {
        switch notifications {
        case .authorized, .provisional, .ephemeral:
            LabeledContent("Notifications", value: "Autorisées")
        case .denied:
            Button("Autoriser les notifications dans Réglages") {
                if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
            }
        default:
            Button("Autoriser les notifications") {
                Task {
                    await Notifier.requestAuthorization()
                    notifications = await Notifier.status()
                }
            }
        }
    }
}

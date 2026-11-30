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
                        LabeledContent(L10n.settingsCity, value: network.city)
                        LabeledContent(L10n.settingsNetwork, value: network.name)
                        LabeledContent(L10n.settingsLines, value: "\(network.lines.count)")
                        LabeledContent(L10n.settingsStops, value: "\(network.stops.count)")
                    } header: {
                        Text(L10n.settingsNetwork)
                    } footer: {
                        Text(L10n.settingsNetworkFooter)
                    }
                }

                Section(L10n.settingsAlerts) {
                    Stepper(value: Binding(
                        get: { Int(store.data.settings.defaultAlertStopsBefore) },
                        set: { store.updateSettings(defaultAlertStopsBefore: $0) }
                    ), in: 1...3) {
                        LabeledContent(L10n.settingsDefault, value: L10n.alertStopsBefore(count: Int(store.data.settings.defaultAlertStopsBefore)))
                    }
                    Toggle(L10n.settingsVibrate, isOn: Binding(
                        get: { store.data.settings.vibrate },
                        set: { store.updateSettings(vibrate: $0) }
                    ))
                    notificationRow
                }

                Section {
                    // iOS shows a Language row in the app's page of the Settings app.
                    Button {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    } label: {
                        LabeledContent(L10n.settingsLanguage, value: Locale.current.localizedString(forLanguageCode: Locale.current.language.languageCode?.identifier ?? "en") ?? "")
                    }
                    .foregroundStyle(.primary)
                }

                Section {
                    LabeledContent(L10n.settingsStorage, value: L10n.settingsStorageIphone)
                    Button(L10n.settingsEraseAll, role: .destructive) { confirmErase = true }
                } header: {
                    Text(L10n.settingsData)
                } footer: {
                    Text(L10n.settingsDataFooter)
                }

                Section {
                    NavigationLink {
                        DonationView()
                    } label: {
                        Label(L10n.donationTitle, systemImage: "heart")
                    }
                } footer: {
                    Text(L10n.settingsFreeFooter)
                }

                Section(L10n.settingsAbout) {
                    LabeledContent(L10n.settingsVersion, value: version)
                    if let source = store.network?.source {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(L10n.settingsNetworkData)
                            Text(L10n.settingsAttribution(attribution: source.attribution, license: source.license))
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                        if let url = URL(string: source.url) {
                            Link(L10n.settingsDataSource, destination: url)
                        }
                    }
                }
            }
            .navigationTitle(L10n.settingsTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.commonOk) { dismiss() }
                }
            }
            .confirmationDialog(L10n.settingsEraseConfirm, isPresented: $confirmErase, titleVisibility: .visible) {
                Button(L10n.settingsErase, role: .destructive) { store.deleteAll() }
            }
            .task { notifications = await Notifier.status() }
        }
    }

    @ViewBuilder
    private var notificationRow: some View {
        switch notifications {
        case .authorized, .provisional, .ephemeral:
            LabeledContent(L10n.settingsNotifications, value: L10n.settingsNotificationsAllowed)
        case .denied:
            Button(L10n.settingsAllowInSettings) {
                if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
            }
        default:
            Button(L10n.settingsAllow) {
                Task {
                    await Notifier.requestAuthorization()
                    notifications = await Notifier.status()
                }
            }
        }
    }
}

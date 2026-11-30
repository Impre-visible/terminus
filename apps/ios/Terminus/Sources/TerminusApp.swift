import SwiftUI
import UserNotifications

@main
struct TerminusApp: App {
    @State private var store = AppStore()
    @State private var tipJar = TipJar()
    @State private var live = LiveTripController()
    private let notificationDelegate = NotificationDelegate()

    init() {
        UNUserNotificationCenter.current().delegate = notificationDelegate
    }

    var body: some Scene {
        WindowGroup {
            HomeView()
                .environment(store)
                .environment(tipJar)
                .environment(live)
                .task { await TipJar.listenForTransactions() }
        }
    }
}

import Foundation
import UserNotifications

/// Affiche les notifications de Terminus même quand l'appli est au premier plan.
final class NotificationDelegate: NSObject, UNUserNotificationCenterDelegate {
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .list]
    }
}

enum Notifier {
    static func status() async -> UNAuthorizationStatus {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    }

    @discardableResult
    static func requestAuthorization() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }

    /// Alerte « descends bientôt ». Time Sensitive si l'appareil l'autorise.
    static func stopAlert(stopName: String, lineName: String) async {
        let content = UNMutableNotificationContent()
        content.title = "Descends au prochain arrêt"
        content.body = "\(stopName), ligne \(lineName)."
        content.sound = .default
        content.interruptionLevel = .timeSensitive
        let request = UNNotificationRequest(identifier: "terminus.stop", content: content, trigger: nil)
        try? await UNUserNotificationCenter.current().add(request)
    }
}

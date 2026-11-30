import Foundation
import UserNotifications

/// Shows Terminus notifications even when the app is in the foreground.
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

    /// "Get off soon" alert. Time Sensitive if the device allows it.
    static func stopAlert(stopName: String, lineName: String) async {
        let content = UNMutableNotificationContent()
        content.title = L10n.liveGetOffNext
        content.body = L10n.notificationStopBody(stop: stopName, line: lineName)
        content.sound = .default
        content.interruptionLevel = .timeSensitive
        let request = UNNotificationRequest(identifier: "terminus.stop", content: content, trigger: nil)
        try? await UNUserNotificationCenter.current().add(request)
    }

    /// "Transfer at the next stop" alert.
    static func transferAlert(stopName: String, nextLine: String) async {
        let content = UNMutableNotificationContent()
        content.title = L10n.notificationTransferTitle
        content.body = L10n.notificationTransferBody(stop: stopName, line: nextLine)
        content.sound = .default
        content.interruptionLevel = .timeSensitive
        let request = UNNotificationRequest(identifier: "terminus.transfer", content: content, trigger: nil)
        try? await UNUserNotificationCenter.current().add(request)
    }
}

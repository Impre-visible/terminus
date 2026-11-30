import ActivityKit
import CoreLocation
import Foundation
import Observation
import Shared
import UserNotifications

/// Runs a trip simulation independently of the screen: it keeps going when the app is in the
/// background or the phone is locked (background location session), drives the Live Activity
/// and schedules the alerts in advance so they fire even if iOS suspends the app.
@MainActor
@Observable
final class LiveTripController {
    /// One step = one stop of a leg. The last stop of a leg is a transfer.
    struct Step: Hashable {
        let stopId: String
        let leg: Int
        let isLegEnd: Bool
    }

    /// Simulated time between two stops.
    static let stepInterval: TimeInterval = 10

    /// Why the Live Activity could not start, shown on the trip screen.
    enum ActivityProblem: Equatable {
        case disabled
        case missingExtension
        case failed(String)
    }

    private(set) var itinerary: Itinerary?
    private(set) var steps: [Step] = []
    private(set) var current = 0
    private(set) var running = false
    /// Incremented at each alert, to trigger haptics in the app.
    private(set) var alertTick = 0
    private(set) var alertStopsBefore = 1
    private(set) var activityProblem: ActivityProblem?

    @ObservationIgnored private var store: AppStore?
    @ObservationIgnored private var task: Task<Void, Never>?
    @ObservationIgnored private var locationTask: Task<Void, Never>?
    @ObservationIgnored private var backgroundSession: CLBackgroundActivitySession?
    @ObservationIgnored private let locationManager = CLLocationManager()
    /// Id of the running Live Activity. `Activity` is not Sendable, so it is looked up by id
    /// inside nonisolated helpers instead of being held across actors.
    @ObservationIgnored private var activityID: String?
    @ObservationIgnored private var alertSteps: Set<Int> = []
    @ObservationIgnored private var scheduledIds: [String] = []

    func isRunning(_ candidate: Itinerary) -> Bool {
        running && itinerary?.signature == candidate.signature
    }

    // MARK: - Start and stop

    func start(itinerary: Itinerary, alertStopsBefore: Int, tripName: String, store: AppStore) {
        stop()
        self.itinerary = itinerary
        self.store = store
        self.alertStopsBefore = max(1, alertStopsBefore)
        steps = Self.steps(of: itinerary)
        current = 0
        running = true

        // Alerts: before the last stop of every leg and before the destination.
        let last = steps.count - 1
        var targets = steps.indices.filter { steps[$0].isLegEnd && steps[$0].leg < itinerary.legs.count - 1 }
        targets.append(last)
        alertSteps = Set(targets.map { max(1, $0 - self.alertStopsBefore) })

        // Location keeps the app alive in the background (permission "While Using the App" is enough).
        locationManager.requestWhenInUseAuthorization()
        backgroundSession = CLBackgroundActivitySession()
        locationTask = Task {
            do {
                for try await _ in CLLocationUpdate.liveUpdates(.otherNavigation) where Task.isCancelled {
                    break
                }
            } catch {}
        }

        let destination = store.stopName(steps.last?.stopId ?? "")
        Task {
            await Notifier.requestAuthorization()
            await scheduleAlerts(targets: targets)
        }
        startActivity(tripName: tripName, destination: destination)
        task = Task { [weak self] in await self?.run() }
    }

    func stop() {
        task?.cancel()
        task = nil
        locationTask?.cancel()
        locationTask = nil
        backgroundSession?.invalidate()
        backgroundSession = nil
        running = false
        Notifier.cancel(ids: scheduledIds)
        scheduledIds = []
        if let id = activityID {
            activityID = nil
            Task { await Self.endActivity(id: id, state: nil, dismissAfter: nil) }
        }
    }

    // MARK: - Simulation

    private func run() async {
        while current < steps.count - 1 {
            try? await Task.sleep(for: .seconds(Self.stepInterval))
            if Task.isCancelled { return }
            current += 1
            if alertSteps.contains(current) { alertTick += 1 }
            await updateActivity()
        }
        await finish()
    }

    private func finish() async {
        running = false
        locationTask?.cancel()
        locationTask = nil
        backgroundSession?.invalidate()
        backgroundSession = nil
        if let id = activityID {
            activityID = nil
            await Self.endActivity(id: id, state: state(), dismissAfter: 60)
        }
    }

    // MARK: - Texts

    /// Index of the stop to get off at for the current leg: the next transfer or the destination.
    /// On a transfer stop it already points at the end of the next leg.
    var targetIndex: Int {
        let last = steps.count - 1
        guard current < last else { return max(0, last) }
        return steps.indices.first { $0 > current && steps[$0].isLegEnd } ?? last
    }

    var arrived: Bool { !steps.isEmpty && current >= steps.count - 1 }

    /// Stops left before getting off the current vehicle (not before the destination).
    var stopsLeft: Int { arrived ? 0 : targetIndex - current }

    /// The leg being ridden, or the one about to be boarded on a transfer stop.
    var currentLeg: Leg? {
        guard let itinerary, !steps.isEmpty else { return nil }
        return itinerary.legs[steps[targetIndex].leg]
    }

    var destinationName: String { store?.stopName(steps.last?.stopId ?? "") ?? "" }

    /// Next transfer ahead, if the current leg ends with one.
    var nextTransfer: (index: Int, step: Step)? {
        guard let itinerary, !arrived else { return nil }
        let step = steps[targetIndex]
        return step.leg < itinerary.legs.count - 1 ? (index: targetIndex, step: step) : nil
    }

    var getOffNext: Bool { stopsLeft == 1 }

    var status: String {
        guard let itinerary, let store else { return "" }
        if arrived { return L10n.liveArrived }
        if let t = nextTransfer {
            let nextLine = itinerary.legs[t.step.leg + 1].line.shortName
            return stopsLeft == 1
                ? L10n.liveNextTransfer(line: nextLine)
                : L10n.liveTransferAt(stop: store.stopName(t.step.stopId), line: nextLine)
        }
        if stopsLeft <= alertStopsBefore { return L10n.liveGetOffNext }
        return L10n.liveWillAlert(count: alertStopsBefore, destination: destinationName)
    }

    private func state() -> TripActivityAttributes.ContentState {
        let leg = currentLeg
        let next = current + 1 < steps.count ? steps[current + 1].stopId : (steps.last?.stopId ?? "")
        return TripActivityAttributes.ContentState(
            stopsLeft: stopsLeft,
            stopsLeftText: arrived ? L10n.liveArrived : L10n.liveStopsLeft(count: stopsLeft),
            status: status,
            nextStop: L10n.liveNextStop(stop: store?.stopName(next) ?? ""),
            lineName: leg?.line.shortName ?? "",
            mode: leg?.line.mode ?? "bus",
            lineColor: leg?.line.color ?? "8E8E93",
            lineTextColor: leg?.line.textColor ?? "FFFFFF",
            progress: steps.count > 1 ? Double(current) / Double(steps.count - 1) : 1,
            getOffNext: getOffNext
        )
    }

    // MARK: - Live Activity

    private func startActivity(tripName: String, destination: String) {
        activityProblem = nil
        // Some sideloading tools drop app extensions: without it there is no Live Activity UI.
        let appex = Bundle.main.builtInPlugInsURL?.appendingPathComponent("TerminusWidgets.appex")
        guard let appex, FileManager.default.fileExists(atPath: appex.path) else {
            activityProblem = .missingExtension
            return
        }
        guard ActivityAuthorizationInfo().areActivitiesEnabled else {
            activityProblem = .disabled
            return
        }
        let attributes = TripActivityAttributes(tripName: tripName, destination: destination)
        do {
            activityID = try Activity.request(
                attributes: attributes,
                content: ActivityContent(state: state(), staleDate: Date().addingTimeInterval(Self.stepInterval * 3))
            ).id
        } catch {
            activityProblem = .failed(error.localizedDescription)
        }
    }

    private func updateActivity() async {
        guard let id = activityID else { return }
        await Self.updateActivity(id: id, state: state(), staleAfter: Self.stepInterval * 3)
    }

    private nonisolated static func activity(id: String) -> Activity<TripActivityAttributes>? {
        Activity<TripActivityAttributes>.activities.first { $0.id == id }
    }

    private nonisolated static func updateActivity(id: String, state: TripActivityAttributes.ContentState, staleAfter: TimeInterval) async {
        await activity(id: id)?.update(ActivityContent(state: state, staleDate: Date().addingTimeInterval(staleAfter)))
    }

    private nonisolated static func endActivity(id: String, state: TripActivityAttributes.ContentState?, dismissAfter: TimeInterval?) async {
        let policy: ActivityUIDismissalPolicy = dismissAfter.map { .after(Date().addingTimeInterval($0)) } ?? .immediate
        await activity(id: id)?.end(state.map { ActivityContent(state: $0, staleDate: nil) }, dismissalPolicy: policy)
    }

    // MARK: - Alerts scheduled in advance

    private func scheduleAlerts(targets: [Int]) async {
        guard let itinerary, let store else { return }
        var ids: [String] = []
        for target in targets {
            let fireStep = max(1, target - alertStopsBefore)
            let delay = Double(fireStep) * Self.stepInterval
            let step = steps[target]
            let id = "terminus.simulation.\(target)"
            if target == steps.count - 1 {
                await Notifier.schedule(
                    id: id,
                    title: L10n.liveGetOffNext,
                    body: L10n.notificationStopBody(stop: store.stopName(step.stopId), line: itinerary.legs[step.leg].line.shortName),
                    after: delay
                )
            } else {
                await Notifier.schedule(
                    id: id,
                    title: L10n.notificationTransferTitle,
                    body: L10n.notificationTransferBody(stop: store.stopName(step.stopId), line: itinerary.legs[step.leg + 1].line.shortName),
                    after: delay
                )
            }
            ids.append(id)
        }
        scheduledIds = ids
    }

    // MARK: - Steps

    static func steps(of itinerary: Itinerary) -> [Step] {
        var out: [Step] = []
        for (i, leg) in itinerary.legs.enumerated() {
            let ids = leg.stopIds
            for (k, id) in ids.enumerated() {
                // The boarding stop of a following leg is already counted as the end of the previous one.
                if i > 0 && k == 0 && id == itinerary.legs[i - 1].toStop { continue }
                out.append(Step(stopId: id, leg: i, isLegEnd: k == ids.count - 1))
            }
        }
        return out
    }
}

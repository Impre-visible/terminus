import CoreLocation
import CoreMotion
import Foundation
import Observation
import Shared
import UIKit

@MainActor
@Observable
final class Recorder {
    var note = ""
    var mode: TransportMode = .metro
    var errorMessage: String?
    private(set) var isRecording = false
    private(set) var startDate = Date()
    private(set) var locationCount = 0
    private(set) var markerCount = 0
    private(set) var lastLocation: CLLocation?
    private(set) var isStationary = false
    private(set) var activityText = "-"
    private(set) var sessions: [URL] = []

    @ObservationIgnored private let locationManager = CLLocationManager()
    @ObservationIgnored private let motionManager = CMMotionManager()
    @ObservationIgnored private let activityManager = CMMotionActivityManager()
    @ObservationIgnored private let altimeter = CMAltimeter()
    @ObservationIgnored private let sensorQueue: OperationQueue = {
        let queue = OperationQueue()
        queue.name = "capteurs"
        queue.maxConcurrentOperationCount = 1
        return queue
    }()
    @ObservationIgnored private var backgroundSession: CLBackgroundActivitySession?
    @ObservationIgnored private var locationTask: Task<Void, Never>?
    @ObservationIgnored private var session: RecordingSession?
    @ObservationIgnored private var lastBatteryLog = Date.distantPast

    var accuracyText: String {
        guard let l = lastLocation else { return "-" }
        return String(format: "± %.0f m", l.horizontalAccuracy)
    }

    var speedText: String {
        guard let l = lastLocation, l.speed >= 0 else { return "-" }
        return String(format: "%.0f km/h", l.speed * 3.6)
    }

    // MARK: - Démarrage / arrêt

    func start() {
        errorMessage = nil
        locationManager.requestWhenInUseAuthorization()
        UIDevice.current.isBatteryMonitoringEnabled = true

        // UIDevice est isolé sur le main actor : on lit ses infos ici et on les passe en paramètre.
        let device = UIDevice.current
        let newSession: RecordingSession
        do {
            newSession = try RecordingSession(
                note: note,
                modeCode: mode.code,
                deviceModel: device.model,
                deviceSystem: "\(device.systemName) \(device.systemVersion)"
            )
        } catch {
            errorMessage = "Création du dossier impossible : \(error.localizedDescription)"
            return
        }

        session = newSession
        startDate = newSession.start
        locationCount = 0
        markerCount = 0
        lastLocation = nil
        isStationary = false
        isRecording = true

        // Permet de continuer en arrière-plan avec la permission « Lorsque l'app est active ».
        backgroundSession = CLBackgroundActivitySession()
        // La localisation d'abord : c'est elle qui garde l'appli en vie pour Core Motion.
        startLocation(newSession)
        startSensors(newSession)
        logBattery(newSession, force: true)
        refreshSessions()
    }

    func stop() {
        guard isRecording else { return }
        isRecording = false
        locationTask?.cancel()
        locationTask = nil
        motionManager.stopDeviceMotionUpdates()
        activityManager.stopActivityUpdates()
        altimeter.stopRelativeAltitudeUpdates()
        backgroundSession?.invalidate()
        backgroundSession = nil
        if let session {
            logBattery(session, force: true)
            session.finish(markerCount: markerCount, locationCount: locationCount)
        }
        session = nil
        refreshSessions()
    }

    /// `boardingMode` : mode du véhicule pour un repère « Monté » (correspondances).
    func mark(_ kind: MarkerKind, boardingMode: TransportMode? = nil) {
        guard let session else { return }
        markerCount += 1
        if let boardingMode { mode = boardingMode }
        let loc = lastLocation
        let marker = Marker(
            t: Date().timeIntervalSince1970,
            kind: kind,
            lat: loc.map { KotlinDouble(value: $0.coordinate.latitude) },
            lon: loc.map { KotlinDouble(value: $0.coordinate.longitude) },
            hAcc: loc.map { KotlinDouble(value: $0.horizontalAccuracy) },
            mode: boardingMode?.code
        )
        session.markers.write(marker.toCsvRow())
    }

    // MARK: - GPS

    private func startLocation(_ session: RecordingSession) {
        locationTask = Task { [weak self] in
            do {
                for try await update in CLLocationUpdate.liveUpdates(.otherNavigation) {
                    guard let self, self.isRecording else { break }
                    self.handle(update, session: session)
                }
            } catch {
                self?.errorMessage = "GPS : \(error.localizedDescription)"
            }
        }
    }

    private func handle(_ update: CLLocationUpdate, session: RecordingSession) {
        // `isStationary` est déprécié sur iOS 18 au profit de `stationary`.
        let stationary: Bool
        if #available(iOS 18.0, *) {
            stationary = update.stationary
        } else {
            stationary = (update as any LegacyStationary).isStationary
        }
        isStationary = stationary
        guard let loc = update.location else { return }
        lastLocation = loc
        locationCount += 1
        let sample = LocationSample(
            t: loc.timestamp.timeIntervalSince1970,
            lat: loc.coordinate.latitude,
            lon: loc.coordinate.longitude,
            hAcc: loc.horizontalAccuracy,
            alt: loc.altitude,
            vAcc: loc.verticalAccuracy,
            speed: loc.speed,
            speedAcc: loc.speedAccuracy,
            course: loc.course,
            courseAcc: loc.courseAccuracy,
            stationary: stationary
        )
        session.locations.write(sample.toCsvRow())
        logBattery(session)
    }

    // MARK: - Capteurs

    private func startSensors(_ session: RecordingSession) {
        // Les horodatages Core Motion partent du démarrage du téléphone : on les ramène en heure Unix.
        let bootOffset = Date().timeIntervalSince1970 - ProcessInfo.processInfo.systemUptime

        if motionManager.isDeviceMotionAvailable {
            motionManager.deviceMotionUpdateInterval = 1.0 / 20.0
            motionManager.startDeviceMotionUpdates(
                using: .xArbitraryCorrectedZVertical,
                to: sensorQueue,
                withHandler: Self.motionHandler(session: session, bootOffset: bootOffset)
            )
        }
        if CMMotionActivityManager.isActivityAvailable() {
            activityManager.startActivityUpdates(
                to: .main,
                withHandler: Self.activityHandler(session: session, recorder: self)
            )
        }
        if CMAltimeter.isRelativeAltitudeAvailable() {
            altimeter.startRelativeAltitudeUpdates(
                to: sensorQueue,
                withHandler: Self.altitudeHandler(session: session, bootOffset: bootOffset)
            )
        }
    }

    // Les handlers tournent sur une file de fond : ils ne doivent pas être isolés sur le main actor.
    nonisolated private static func motionHandler(
        session: RecordingSession, bootOffset: TimeInterval
    ) -> CMDeviceMotionHandler {
        { motion, _ in
            guard let m = motion else { return }
            let a = m.userAcceleration, g = m.gravity, f = m.magneticField
            let sample = MotionSample(
                t: m.timestamp + bootOffset,
                ax: a.x, ay: a.y, az: a.z,
                gx: g.x, gy: g.y, gz: g.z,
                mx: f.field.x, my: f.field.y, mz: f.field.z,
                magAcc: Int32(f.accuracy.rawValue)
            )
            session.motion.write(sample.toCsvRow())
        }
    }

    nonisolated private static func altitudeHandler(
        session: RecordingSession, bootOffset: TimeInterval
    ) -> CMAltitudeHandler {
        { data, _ in
            guard let d = data else { return }
            let sample = AltitudeSample(
                t: d.timestamp + bootOffset,
                relAltM: d.relativeAltitude.doubleValue,
                pressureKpa: d.pressure.doubleValue
            )
            session.altitude.write(sample.toCsvRow())
        }
    }

    nonisolated private static func activityHandler(
        session: RecordingSession, recorder: Recorder
    ) -> CMMotionActivityHandler {
        { [weak recorder] activity in
            guard let a = activity else { return }
            let sample = ActivitySample(
                t: a.startDate.timeIntervalSince1970,
                stationary: a.stationary,
                walking: a.walking,
                running: a.running,
                automotive: a.automotive,
                cycling: a.cycling,
                unknown: a.unknown,
                confidence: Int32(a.confidence.rawValue)
            )
            session.activity.write(sample.toCsvRow())
            let flags = [a.stationary, a.walking, a.running, a.automotive, a.cycling, a.unknown]
            let names = ["immobile", "marche", "course", "véhicule", "vélo", "inconnu"]
            let active = zip(names, flags).filter { $0.1 }.map { $0.0 }
            let confidence = ["faible", "moyenne", "haute"][min(a.confidence.rawValue, 2)]
            let text = active.isEmpty ? "-" : active.joined(separator: " + ") + " (\(confidence))"
            // File principale : on est déjà sur le main actor.
            MainActor.assumeIsolated { recorder?.activityText = text }
        }
    }

    // MARK: - Batterie

    private func logBattery(_ session: RecordingSession, force: Bool = false) {
        let now = Date()
        guard force || now.timeIntervalSince(lastBatteryLog) >= 60 else { return }
        lastBatteryLog = now
        let device = UIDevice.current
        let sample = BatterySample(
            t: now.timeIntervalSince1970,
            levelPct: Double(device.batteryLevel) * 100,
            state: Int32(device.batteryState.rawValue),
            lowPower: ProcessInfo.processInfo.isLowPowerModeEnabled
        )
        session.battery.write(sample.toCsvRow())
    }

    // MARK: - Sessions enregistrées

    func refreshSessions() {
        let fm = FileManager.default
        let urls = (try? fm.contentsOfDirectory(
            at: URL.documentsDirectory, includingPropertiesForKeys: [.isDirectoryKey]
        )) ?? []
        sessions = urls
            .filter { (try? $0.resourceValues(forKeys: [.isDirectoryKey]).isDirectory) == true }
            .sorted { $0.lastPathComponent > $1.lastPathComponent }
    }

    /// Vrai pour le dossier de l'enregistrement en cours (jamais supprimable).
    func isCurrent(_ url: URL) -> Bool {
        url.standardizedFileURL == session?.folder.standardizedFileURL
    }

    func deleteSession(_ url: URL) {
        guard !isCurrent(url) else { return }
        try? FileManager.default.removeItem(at: url)
        refreshSessions()
    }

    func deleteSessions(at offsets: IndexSet) {
        for index in offsets {
            let url = sessions[index]
            // Jamais la session en cours.
            if url.standardizedFileURL == session?.folder.standardizedFileURL { continue }
            try? FileManager.default.removeItem(at: url)
        }
        refreshSessions()
    }

    /// Crée un .zip du dossier (astuce NSFileCoordinator .forUploading, sans dépendance).
    /// Nommée `zipFolder` pour ne pas masquer la fonction globale `zip`.
    func zipFolder(_ folder: URL) -> URL? {
        var result: URL?
        var coordinatorError: NSError?
        NSFileCoordinator().coordinate(
            readingItemAt: folder, options: .forUploading, error: &coordinatorError
        ) { zipURL in
            let dest = FileManager.default.temporaryDirectory
                .appendingPathComponent(folder.lastPathComponent + ".zip")
            try? FileManager.default.removeItem(at: dest)
            if (try? FileManager.default.copyItem(at: zipURL, to: dest)) != nil {
                result = dest
            }
        }
        if result == nil { errorMessage = "Export impossible" }
        return result
    }
}

/// Accès à `isStationary` (iOS 17) sans avertissement de dépréciation : l'API est
/// remplacée par `stationary` sur iOS 18, utilisée en priorité ci-dessus.
private protocol LegacyStationary {
    var isStationary: Bool { get }
}

extension CLLocationUpdate: LegacyStationary {}

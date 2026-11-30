import Foundation
import Shared

/// One recording = one folder in Documents with one CSV per sensor and a meta.json.
/// Headers, row format and meta.json come from the Kotlin `Shared` module.
final class RecordingSession: Sendable {
    let folder: URL
    let start: Date
    let note: String
    /// Transport mode code (Kotlin TransportMode), kept as a String to stay Sendable.
    let modeCode: String
    let deviceModel: String
    let deviceSystem: String

    let locations: CSVWriter
    let motion: CSVWriter
    let activity: CSVWriter
    let altitude: CSVWriter
    let markers: CSVWriter
    let battery: CSVWriter

    init(note: String, modeCode: String, deviceModel: String, deviceSystem: String) throws {
        // Local variables: properties are not read before they are all initialized.
        let now = Date()
        self.start = now
        self.note = note
        self.modeCode = modeCode
        self.deviceModel = deviceModel
        self.deviceSystem = deviceSystem

        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd_HH-mm-ss"
        let name = SessionNaming.shared.folderName(timestamp: formatter.string(from: now), note: note)
        let dir = URL.documentsDirectory.appendingPathComponent(name, isDirectory: true)
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        folder = dir

        func csv(_ file: String, _ header: String) throws -> CSVWriter {
            try CSVWriter(url: dir.appendingPathComponent(file), header: header)
        }

        locations = try csv(LocationSample.companion.FILE_NAME, LocationSample.companion.csvHeader)
        motion = try csv(MotionSample.companion.FILE_NAME, MotionSample.companion.csvHeader)
        activity = try csv(ActivitySample.companion.FILE_NAME, ActivitySample.companion.csvHeader)
        altitude = try csv(AltitudeSample.companion.FILE_NAME, AltitudeSample.companion.csvHeader)
        markers = try csv(Marker.companion.FILE_NAME, Marker.companion.csvHeader)
        battery = try csv(BatterySample.companion.FILE_NAME, BatterySample.companion.csvHeader)

        writeMeta(end: nil, markerCount: 0, locationCount: 0)
    }

    func finish(markerCount: Int, locationCount: Int) {
        [locations, motion, activity, altitude, markers, battery].forEach { $0.close() }
        writeMeta(end: Date(), markerCount: markerCount, locationCount: locationCount)
    }

    private func writeMeta(end: Date?, markerCount: Int, locationCount: Int) {
        let meta = SessionMeta.companion.of(
            device: DeviceInfo(model: deviceModel, system: deviceSystem),
            start: start.timeIntervalSince1970,
            end: end.map { KotlinDouble(value: $0.timeIntervalSince1970) },
            locations: Int32(locationCount),
            markers: Int32(markerCount),
            mode: TransportMode.companion.fromCode(code: modeCode),
            note: note
        )
        try? Data(meta.toJson().utf8).write(to: folder.appendingPathComponent(SessionMeta.companion.FILE_NAME))
    }
}

import Foundation

/// Writes CSV lines in the background, with a buffer flushed every 5 s or every 16 KB.
/// Mutable state is only touched from `queue` (serial queue), hence `@unchecked Sendable`.
final class CSVWriter: @unchecked Sendable {
    private let handle: FileHandle
    private let queue: DispatchQueue
    private var buffer = ""
    private var lastFlush = Date()
    private var closed = false

    init(url: URL, header: String) throws {
        FileManager.default.createFile(atPath: url.path, contents: nil)
        handle = try FileHandle(forWritingTo: url)
        queue = DispatchQueue(label: "csv.\(url.lastPathComponent)")
        write(header)
    }

    /// `line` is a line without a trailing newline, produced by the Shared module.
    func write(_ line: String) {
        queue.async { [self] in
            guard !closed else { return }
            buffer += line
            buffer += "\n"
            if buffer.utf8.count > 16_384 || Date().timeIntervalSince(lastFlush) > 5 {
                flush()
            }
        }
    }

    func close() {
        queue.sync {
            guard !closed else { return }
            flush()
            try? handle.close()
            closed = true
        }
    }

    private func flush() {
        lastFlush = Date()
        guard !buffer.isEmpty else { return }
        handle.write(Data(buffer.utf8))
        buffer = ""
    }
}

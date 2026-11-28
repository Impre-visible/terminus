import SwiftUI

@main
struct RecorderApp: App {
    @State private var recorder = Recorder()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(recorder)
        }
    }
}

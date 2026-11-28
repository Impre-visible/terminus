import SwiftUI

@main
struct EnregistreurApp: App {
    @State private var recorder = Recorder()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(recorder)
        }
    }
}

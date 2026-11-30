import Shared
import SwiftUI
import UIKit

struct ContentView: View {
    @Environment(Recorder.self) private var recorder
    @State private var shareItem: ShareItem?
    @State private var showGuide = false
    @State private var choosingBoardingMode = false
    @State private var pendingDelete: URL?
    @AppStorage("guideSeen") private var guideSeen = false

    private let modes: [TransportMode] = [.metro, .tram, .bus, .train]

    private var placeholder: String {
        let example = switch recorder.mode {
        case .tram: L10n.placeholderTram
        case .bus: L10n.placeholderBus
        case .train: L10n.placeholderTrain
        default: L10n.placeholderMetro
        }
        return L10n.mainExample(text: example)
    }

    var body: some View {
        @Bindable var recorder = recorder

        NavigationStack {
            Form {
                Section(L10n.mainTrip) {
                    Picker(L10n.mainMode, selection: $recorder.mode) {
                        ForEach(modes, id: \.self) { mode in
                            Text(L10n.mode(mode.code)).tag(mode)
                        }
                    }
                    .pickerStyle(.segmented)
                    .disabled(recorder.isRecording)
                    TextField(placeholder, text: $recorder.note)
                        .disabled(recorder.isRecording)
                    Button {
                        if recorder.isRecording { recorder.stop() } else { recorder.start() }
                    } label: {
                        Text(recorder.isRecording ? L10n.mainStop : L10n.mainStart)
                            .bold()
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(recorder.isRecording ? .red : .accentColor)
                }

                if recorder.isRecording {
                    Section {
                        // Explicit buttonStyle: otherwise every button in a Form row fires together.
                        Grid(horizontalSpacing: 12, verticalSpacing: 12) {
                            GridRow {
                                markerButton(.monte)
                                markerButton(.descendu)
                            }
                            GridRow {
                                markerButton(.aQuai)
                                markerButton(.repart)
                            }
                        }
                        .padding(.vertical, 4)
                    } header: {
                        Text(L10n.markersTitle)
                    } footer: {
                        Text(L10n.markersFooter(button: "?"))
                    }

                    Section(L10n.liveTitle) {
                        LabeledContent(L10n.liveDuration) {
                            Text(timerInterval: recorder.startDate...Date.distantFuture, countsDown: false)
                        }
                        LabeledContent(L10n.liveGpsPoints, value: "\(recorder.locationCount)")
                        LabeledContent(L10n.liveAccuracy, value: recorder.accuracyText)
                        LabeledContent(L10n.liveSpeed, value: recorder.speedText)
                        LabeledContent(L10n.liveStationary, value: recorder.isStationary ? L10n.liveYes : L10n.liveNo)
                        LabeledContent(L10n.liveActivity, value: recorder.activityText)
                        LabeledContent(L10n.liveMarkers, value: "\(recorder.markerCount)")
                    }
                }

                Section(L10n.sessionsTitle) {
                    if recorder.sessions.isEmpty {
                        Text(L10n.sessionsEmpty).foregroundStyle(.secondary)
                    }
                    ForEach(recorder.sessions, id: \.self) { url in
                        HStack {
                            Text(url.lastPathComponent)
                                .font(.footnote.monospaced())
                                .lineLimit(2)
                            Spacer()
                            Button(L10n.commonExport) {
                                if let zip = recorder.zipFolder(url) { shareItem = ShareItem(url: zip) }
                            }
                            .buttonStyle(.bordered)
                            if !recorder.isCurrent(url) {
                                // Explicit buttonStyle: otherwise both buttons in the row fire together.
                                Button(role: .destructive) {
                                    pendingDelete = url
                                } label: {
                                    Image(systemName: "trash")
                                }
                                .buttonStyle(.bordered)
                                .accessibilityLabel(L10n.commonDelete)
                            }
                        }
                    }
                    .onDelete { recorder.deleteSessions(at: $0) }
                }

                if let error = recorder.errorMessage {
                    Section { Text(error).foregroundStyle(.red) }
                }
            }
            .navigationTitle(L10n.mainTitle)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        showGuide = true
                    } label: {
                        Image(systemName: "questionmark.circle")
                    }
                    .accessibilityLabel(L10n.mainGuide)
                }
            }
            .sheet(isPresented: $showGuide, onDismiss: { guideSeen = true }) {
                GuideView()
            }
            .confirmationDialog(
                L10n.deleteTitle,
                isPresented: Binding(get: { pendingDelete != nil }, set: { if !$0 { pendingDelete = nil } }),
                titleVisibility: .visible,
                presenting: pendingDelete
            ) { url in
                Button(L10n.commonDelete, role: .destructive) { recorder.deleteSession(url) }
            } message: { url in
                Text(L10n.deleteMessage(name: url.lastPathComponent))
            }
            .confirmationDialog(L10n.markersBoardedIn, isPresented: $choosingBoardingMode, titleVisibility: .visible) {
                ForEach(modes, id: \.self) { mode in
                    Button(L10n.mode(mode.code)) { recorder.mark(.monte, boardingMode: mode) }
                }
            }
            .sheet(item: $shareItem) { item in
                ActivityView(items: [item.url])
            }
            .sensoryFeedback(.impact(weight: .heavy), trigger: recorder.markerCount)
            .onAppear {
                recorder.refreshSessions()
                if !guideSeen { showGuide = true }
            }
        }
    }

    private func markerButton(_ kind: MarkerKind) -> some View {
        Button {
            // "Boarded" asks for the mode (metro then tram, etc.) to handle transfers.
            if kind == .monte { choosingBoardingMode = true } else { recorder.mark(kind) }
        } label: {
            VStack(spacing: 2) {
                Text(L10n.marker(kind.code))
                    .font(.title3.bold())
                Text(L10n.markerHint(kind.code))
                    .font(.caption)
                    .multilineTextAlignment(.center)
                    .opacity(0.9)
            }
            .frame(maxWidth: .infinity, minHeight: 72)
        }
        .buttonStyle(.borderedProminent)
    }
}

struct ShareItem: Identifiable {
    let id = UUID()
    let url: URL
}

struct ActivityView: UIViewControllerRepresentable {
    let items: [URL]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}

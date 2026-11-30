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
        switch recorder.mode {
        case .tram: "Ex : T4 vers Hôpital Feyzin Vienne"
        case .bus: "Ex : C3 vers Gare Saint-Paul"
        case .train: "Ex : TER vers Saint-Étienne"
        default: "Ex : D vers Gare de Vénissieux"
        }
    }

    var body: some View {
        @Bindable var recorder = recorder

        NavigationStack {
            Form {
                Section("Trajet") {
                    Picker("Mode", selection: $recorder.mode) {
                        ForEach(modes, id: \.self) { mode in
                            Text(mode.label).tag(mode)
                        }
                    }
                    .pickerStyle(.segmented)
                    .disabled(recorder.isRecording)
                    TextField(placeholder, text: $recorder.note)
                        .disabled(recorder.isRecording)
                    Button {
                        if recorder.isRecording { recorder.stop() } else { recorder.start() }
                    } label: {
                        Text(recorder.isRecording ? "Arrêter l'enregistrement" : "Démarrer l'enregistrement")
                            .bold()
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(recorder.isRecording ? .red : .accentColor)
                }

                if recorder.isRecording {
                    Section {
                        // buttonStyle explicite : sinon tous les boutons d'une ligne de Form se déclenchent ensemble.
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
                        Text("Repères")
                    } footer: {
                        Text("Touche le repère au moment où ça se passe. Le détail est dans le guide (?).")
                    }

                    Section("En direct") {
                        LabeledContent("Durée") {
                            Text(timerInterval: recorder.startDate...Date.distantFuture, countsDown: false)
                        }
                        LabeledContent("Points GPS", value: "\(recorder.locationCount)")
                        LabeledContent("Précision", value: recorder.accuracyText)
                        LabeledContent("Vitesse", value: recorder.speedText)
                        LabeledContent("Immobile selon iOS", value: recorder.isStationary ? "oui" : "non")
                        LabeledContent("Activité", value: recorder.activityText)
                        LabeledContent("Marqueurs", value: "\(recorder.markerCount)")
                    }
                }

                Section("Enregistrements") {
                    if recorder.sessions.isEmpty {
                        Text("Aucun pour l'instant").foregroundStyle(.secondary)
                    }
                    ForEach(recorder.sessions, id: \.self) { url in
                        HStack {
                            Text(url.lastPathComponent)
                                .font(.footnote.monospaced())
                                .lineLimit(2)
                            Spacer()
                            Button("Exporter") {
                                if let zip = recorder.zipFolder(url) { shareItem = ShareItem(url: zip) }
                            }
                            .buttonStyle(.bordered)
                            if !recorder.isCurrent(url) {
                                // buttonStyle explicite : sinon les deux boutons de la ligne se déclenchent ensemble.
                                Button(role: .destructive) {
                                    pendingDelete = url
                                } label: {
                                    Image(systemName: "trash")
                                }
                                .buttonStyle(.bordered)
                                .accessibilityLabel("Supprimer")
                            }
                        }
                    }
                    .onDelete { recorder.deleteSessions(at: $0) }
                }

                if let error = recorder.errorMessage {
                    Section { Text(error).foregroundStyle(.red) }
                }
            }
            .navigationTitle("Recorder")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        showGuide = true
                    } label: {
                        Image(systemName: "questionmark.circle")
                    }
                    .accessibilityLabel("Guide")
                }
            }
            .sheet(isPresented: $showGuide, onDismiss: { guideSeen = true }) {
                GuideView()
            }
            .confirmationDialog(
                "Supprimer cet enregistrement ?",
                isPresented: Binding(get: { pendingDelete != nil }, set: { if !$0 { pendingDelete = nil } }),
                titleVisibility: .visible,
                presenting: pendingDelete
            ) { url in
                Button("Supprimer", role: .destructive) { recorder.deleteSession(url) }
            } message: { url in
                Text("\(url.lastPathComponent)\nPense à l'exporter avant si tu veux le garder.")
            }
            .confirmationDialog("Monté dans", isPresented: $choosingBoardingMode, titleVisibility: .visible) {
                ForEach(modes, id: \.self) { mode in
                    Button(mode.label) { recorder.mark(.monte, boardingMode: mode) }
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
            // « Monté » demande le mode : métro puis tram, etc. pour les correspondances.
            if kind == .monte { choosingBoardingMode = true } else { recorder.mark(kind) }
        } label: {
            VStack(spacing: 2) {
                Text(kind.label)
                    .font(.title3.bold())
                Text(kind.hint)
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

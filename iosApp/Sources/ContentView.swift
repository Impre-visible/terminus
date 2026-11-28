import Shared
import SwiftUI
import UIKit

struct ContentView: View {
    @Environment(Recorder.self) private var recorder
    @State private var shareItem: ShareItem?

    var body: some View {
        @Bindable var recorder = recorder

        NavigationStack {
            Form {
                Section("Trajet") {
                    TextField("Ex : D vers Gare de Vénissieux", text: $recorder.note)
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
                    Section("Marqueurs (vérité terrain)") {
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
                        }
                    }
                    .onDelete { recorder.deleteSessions(at: $0) }
                }

                if let error = recorder.errorMessage {
                    Section { Text(error).foregroundStyle(.red) }
                }
            }
            .navigationTitle("Enregistreur")
            .sheet(item: $shareItem) { item in
                ActivityView(items: [item.url])
            }
            .sensoryFeedback(.impact(weight: .heavy), trigger: recorder.markerCount)
            .onAppear { recorder.refreshSessions() }
        }
    }

    private func markerButton(_ kind: MarkerKind) -> some View {
        Button {
            recorder.mark(kind)
        } label: {
            Text(kind.label)
                .font(.title3.bold())
                .frame(maxWidth: .infinity, minHeight: 56)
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

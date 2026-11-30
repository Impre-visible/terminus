import Shared
import SwiftUI

/// Guide affiché au premier lancement et depuis le bouton « ? ».
struct GuideView: View {
    @Environment(\.dismiss) private var dismiss

    private let markers: [(MarkerKind, String, String)] = [
        (.monte, "figure.walk.arrival", "Dès que les portes se ferment et que tu es à bord. Recorder te demande dans quoi tu montes (métro, tram, bus, train)."),
        (.aQuai, "pause.circle", "À chaque station, quand le véhicule est complètement immobile."),
        (.repart, "play.circle", "Quand il se remet à rouler après l'arrêt."),
        (.descendu, "figure.walk.departure", "Une fois sur le quai ou le trottoir d'arrivée."),
    ]

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Text("Tu fais tes trajets habituels avec le téléphone en poche. Recorder note le GPS, les mouvements, l'altitude et la batterie. Tes repères servent de « bonne réponse » pour apprendre à Terminus à reconnaître les arrêts, même sous terre sans GPS.")
                        .font(.subheadline)
                } header: {
                    Text("À quoi ça sert")
                }

                Section("Avant de partir") {
                    Label("Choisis le mode : métro, tram, bus ou train.", systemImage: "tram")
                    Label("Écris la ligne et la direction, par exemple « D vers Gare de Vénissieux ».", systemImage: "text.cursor")
                    Label("Touche Démarrer avant d'entrer dans la station ou de monter.", systemImage: "record.circle")
                }

                Section("Pendant le trajet") {
                    Label("Garde le téléphone en poche comme d'habitude. Tu peux verrouiller l'écran.", systemImage: "iphone")
                    Label("Quand tu peux, ouvre Recorder et touche le bon repère. Une vibration confirme chaque appui.", systemImage: "hand.tap")
                }

                Section {
                    ForEach(markers, id: \.0.code) { kind, icon, when in
                        Label {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(kind.label).font(.headline)
                                Text(when).font(.subheadline).foregroundStyle(.secondary)
                            }
                        } icon: {
                            Image(systemName: icon)
                        }
                    }
                } header: {
                    Text("Les quatre repères")
                } footer: {
                    Text("Avec une correspondance, garde le même enregistrement : Descendu en sortant, puis Monté dans le véhicule suivant. Un repère en retard de quelques secondes reste utile ; si tu en rates un, touche-le dès que tu y penses.")
                }

                Section("À l'arrivée") {
                    Label("Touche Arrêter une fois sorti de la station.", systemImage: "stop.circle")
                    Label("Exporte l'enregistrement (zip) ou retrouve-le dans Fichiers > Sur mon iPhone > Recorder.", systemImage: "square.and.arrow.up")
                }

                Section("Objectif") {
                    Label("Environ 10 trajets par ligne et par sens, en heures creuses et en heures de pointe.", systemImage: "target")
                }
            }
            .navigationTitle("Comment enregistrer")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("OK") { dismiss() }
                }
            }
        }
    }
}

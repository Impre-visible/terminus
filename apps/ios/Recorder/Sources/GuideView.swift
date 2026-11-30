import Shared
import SwiftUI

/// Guide shown on first launch and from the "?" button.
struct GuideView: View {
    @Environment(\.dismiss) private var dismiss

    private var markers: [(MarkerKind, String, String)] {
        [
            (.monte, "figure.walk.arrival", L10n.guideWhenMonteModes),
            (.aQuai, "pause.circle", L10n.guideWhenAQuai),
            (.repart, "play.circle", L10n.guideWhenRepart),
            (.descendu, "figure.walk.departure", L10n.guideWhenDescendu),
        ]
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Text(L10n.guidePurposeText)
                        .font(.subheadline)
                } header: {
                    Text(L10n.guidePurposeTitle)
                }

                Section(L10n.guideBeforeTitle) {
                    Label(L10n.guideBeforeMode, systemImage: "tram")
                    Label(L10n.guideBeforeLine, systemImage: "text.cursor")
                    Label(L10n.guideBeforeStart, systemImage: "record.circle")
                }

                Section(L10n.guideDuringTitle) {
                    Label(L10n.guideDuringPocket, systemImage: "iphone")
                    Label(L10n.guideDuringTap, systemImage: "hand.tap")
                }

                Section {
                    ForEach(markers, id: \.0.code) { kind, icon, when in
                        Label {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(L10n.marker(kind.code)).font(.headline)
                                Text(when).font(.subheadline).foregroundStyle(.secondary)
                            }
                        } icon: {
                            Image(systemName: icon)
                        }
                    }
                } header: {
                    Text(L10n.guideMarkersTitle)
                } footer: {
                    Text(L10n.guideTransfer)
                }

                Section(L10n.guideArrivalTitle) {
                    Label(L10n.guideArrivalStop, systemImage: "stop.circle")
                    Label(L10n.guideArrivalExport, systemImage: "square.and.arrow.up")
                }

                Section(L10n.guideGoalTitle) {
                    Label(L10n.guideGoalText, systemImage: "target")
                }
            }
            .navigationTitle(L10n.guideTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.commonOk) { dismiss() }
                }
            }
        }
    }
}

import Shared
import SwiftUI

/// Creates or edits a trip (modal sheet). The trip keeps one or more variants
/// (with 0, 1, 2 or more transfers): detection will recognize the one taken that day.
struct TripEditorView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let trip: Trip?

    @State private var name = ""
    @State private var stopA: String?
    @State private var stopB: String?
    @State private var plans: [Itinerary] = []
    @State private var selected: [String] = []
    @State private var alertBefore = 1
    @State private var alertBeforeTransfer = false
    @State private var loaded = false

    private var chosen: [Itinerary] { plans.filter { selected.contains($0.signature) } }
    private var canSave: Bool { stopA != nil && stopB != nil && stopA != stopB && !chosen.isEmpty }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L10n.editorNamePlaceholder, text: $name)
                }

                Section {
                    NavigationLink {
                        StopPickerView(title: L10n.editorStopA) { stopA = $0.id }
                    } label: {
                        LabeledContent(L10n.editorStopA, value: stopA.map(store.stopName) ?? L10n.editorChoose)
                    }
                    NavigationLink {
                        StopPickerView(title: L10n.editorStopB) { stopB = $0.id }
                    } label: {
                        LabeledContent(L10n.editorStopB, value: stopB.map(store.stopName) ?? L10n.editorChoose)
                    }
                } footer: {
                    Text(L10n.editorBothWays)
                }

                if stopA != nil && stopB != nil {
                    Section {
                        if stopA == stopB {
                            Text(L10n.editorSameStop).foregroundStyle(.secondary)
                        } else if plans.isEmpty {
                            Text(L10n.editorNoRoute).foregroundStyle(.secondary)
                        } else {
                            ForEach(plans, id: \.signature) { plan in
                                Button {
                                    toggle(plan.signature)
                                } label: {
                                    HStack {
                                        ItineraryLabel(itinerary: plan)
                                        Spacer()
                                        if selected.contains(plan.signature) {
                                            Image(systemName: "checkmark")
                                                .fontWeight(.semibold)
                                                .foregroundStyle(.tint)
                                        }
                                    }
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                .accessibilityAddTraits(selected.contains(plan.signature) ? .isSelected : [])
                            }
                        }
                    } header: {
                        Text(L10n.editorRoutes)
                    } footer: {
                        Text(L10n.editorRoutesFooter)
                    }
                }

                Section {
                    Stepper(value: $alertBefore, in: 1...3) {
                        LabeledContent(L10n.alertNotifyMe, value: L10n.alertStopsBefore(count: alertBefore))
                    }
                    if chosen.contains(where: { $0.transfers > 0 }) {
                        Toggle(L10n.alertBeforeTransfer, isOn: $alertBeforeTransfer)
                    }
                } header: {
                    Text(L10n.editorAlert)
                } footer: {
                    Text(L10n.editorLocalIphone)
                }
            }
            .navigationTitle(trip == nil ? L10n.editorNewTitle : L10n.editorEditTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.commonCancel) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(trip == nil ? L10n.editorAdd : L10n.editorSave) { save() }
                        .disabled(!canSave)
                }
            }
            .onAppear(perform: load)
            .onChange(of: stopA) { replan() }
            .onChange(of: stopB) { replan() }
        }
    }

    private func toggle(_ signature: String) {
        if let i = selected.firstIndex(of: signature) { selected.remove(at: i) } else { selected.append(signature) }
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let trip {
            name = trip.name
            stopA = trip.stopA
            stopB = trip.stopB
            alertBefore = Int(trip.alertStopsBefore)
            alertBeforeTransfer = trip.alertBeforeTransfer
            replan()
            selected = store.routes(for: trip).map(\.signature).filter { s in plans.contains { $0.signature == s } }
            if selected.isEmpty, let first = plans.first { selected = [first.signature] }
        } else {
            alertBefore = Int(store.data.settings.defaultAlertStopsBefore)
        }
    }

    /// Computed when the stops change, not on every render.
    private func replan() {
        guard let a = stopA, let b = stopB, a != b else {
            plans = []
            return
        }
        plans = store.itineraries(from: a, to: b)
        selected = selected.filter { s in plans.contains { $0.signature == s } }
        if selected.isEmpty, let first = plans.first { selected = [first.signature] }
    }

    private func save() {
        guard let a = stopA, let b = stopB else { return }
        let fallback = "\(store.stopName(a)) ⇄ \(store.stopName(b))"
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        store.upsert(Trip(
            id: trip?.id ?? UUID().uuidString,
            name: trimmed.isEmpty ? fallback : trimmed,
            networkId: store.networkId,
            stopA: a,
            stopB: b,
            lineId: nil,
            alertStopsBefore: Int32(alertBefore),
            active: trip?.active ?? true,
            createdAt: trip?.createdAt ?? Date().timeIntervalSince1970,
            variants: chosen.map { TripRoutes.shared.variant(itinerary: $0) },
            alertBeforeTransfer: alertBeforeTransfer
        ))
        Task { await Notifier.requestAuthorization() }
        dismiss()
    }
}

/// Stop search by name, with the lines serving each stop.
struct StopPickerView: View {
    @Environment(AppStore.self) private var store
    @Environment(\.dismiss) private var dismiss

    let title: String
    let onPick: (Stop) -> Void

    @State private var query = ""

    var body: some View {
        List {
            if query.isEmpty {
                Text(L10n.pickerHint)
                    .foregroundStyle(.secondary)
            } else {
                let results = store.search(query)
                if results.isEmpty {
                    ContentUnavailableView.search(text: query)
                }
                ForEach(results, id: \.id) { stop in
                    Button {
                        onPick(stop)
                        dismiss()
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(stop.name).foregroundStyle(.primary)
                            LineBadges(lines: store.lines(at: stop.id))
                        }
                        .padding(.vertical, 2)
                    }
                }
            }
        }
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: L10n.pickerPrompt)
        .autocorrectionDisabled()
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
    }
}

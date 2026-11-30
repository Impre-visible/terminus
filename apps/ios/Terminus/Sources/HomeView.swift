import Shared
import SwiftUI

struct HomeView: View {
    @Environment(AppStore.self) private var store
    @State private var showAdd = false
    @State private var showSettings = false
    @State private var showDonation = false
    @Environment(TipJar.self) private var tipJar

    var body: some View {
        NavigationStack {
            List {
                Section {
                    HStack(spacing: 12) {
                        Circle().fill(store.trips.isEmpty ? Color.secondary : Color.green).frame(width: 10, height: 10)
                        Text(store.trips.isEmpty ? "Aucun trajet suivi" : "En veille")
                        Spacer()
                        if !store.trips.isEmpty {
                            Text(activeCount == 1 ? "1 trajet suivi" : "\(activeCount) trajets suivis")
                                .foregroundStyle(.secondary)
                        }
                    }
                } footer: {
                    Text("Prends tes transports comme d'habitude : Terminus reconnaîtra le trajet et le sens, puis te préviendra avant ton arrêt.")
                }

                if let alert = store.data.oneShot {
                    Section("Alerte ponctuelle") {
                        HStack {
                            Label(store.stopName(alert.stopId), systemImage: "bell.fill")
                            Spacer()
                            Button("Annuler", role: .destructive) { store.setOneShot(stopId: nil) }
                                .buttonStyle(.borderless)
                        }
                    }
                }

                Section("Trajets") {
                    ForEach(store.trips, id: \.id) { trip in
                        NavigationLink(value: trip.id) {
                            TripRow(trip: trip)
                        }
                    }
                    .onDelete { offsets in
                        let doomed = offsets.map { store.trips[$0] }
                        doomed.forEach { store.delete($0) }
                    }
                    Button {
                        showAdd = true
                    } label: {
                        Label("Ajouter un trajet", systemImage: "plus")
                    }
                }

                if store.index == nil {
                    Section {
                        Text("Réseau introuvable dans l'appli.").foregroundStyle(.red)
                    }
                }
            }
            .navigationTitle("Terminus")
            .navigationDestination(for: String.self) { TripDetailView(tripId: $0) }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        showSettings = true
                    } label: {
                        Image(systemName: "gearshape")
                    }
                    .accessibilityLabel("Réglages")
                }
            }
            .safeAreaInset(edge: .bottom) {
                NavigationLink {
                    OneShotView()
                } label: {
                    Label("Préviens-moi avant un arrêt", systemImage: "bell")
                        .font(.headline)
                        .frame(maxWidth: .infinity, minHeight: 34)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
                .padding(.horizontal)
                .padding(.vertical, 8)
                .background(.bar)
            }
            .sheet(isPresented: $showAdd) { TripEditorView(trip: nil) }
            .sheet(isPresented: $showSettings) { SettingsView() }
            .sheet(isPresented: $showDonation) { DonationView(isPrompt: true) }
            .task {
                // Invitation au don : une seule fois, et seulement si l'App Store propose les dons.
                guard store.shouldOfferDonation else { return }
                await tipJar.load()
                guard tipJar.available else { return }
                try? await Task.sleep(for: .seconds(2))
                store.markDonationOffered()
                showDonation = true
            }
        }
    }

    private var activeCount: Int { store.trips.filter(\.active).count }
}

struct TripRow: View {
    @Environment(AppStore.self) private var store
    let trip: Trip

    var body: some View {
        HStack(spacing: 12) {
            if let route = store.route(for: trip) {
                HStack(spacing: 2) {
                    ForEach(Array(route.legs.enumerated()), id: \.offset) { _, leg in
                        LineBadge(line: leg.line, size: 26)
                    }
                }
            } else {
                Image(systemName: "tram").frame(width: 30)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(trip.name)
                Text("\(store.stopName(trip.stopA)) ⇄ \(store.stopName(trip.stopB))")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            if !trip.active {
                Spacer()
                Text("En pause").font(.footnote).foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 2)
    }
}

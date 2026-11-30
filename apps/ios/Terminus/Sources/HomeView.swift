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
                        Text(store.trips.isEmpty ? L10n.homeNoTrips : L10n.homeStandby)
                        Spacer()
                        if !store.trips.isEmpty {
                            Text(L10n.homeTracked(count: activeCount))
                                .foregroundStyle(.secondary)
                        }
                    }
                } footer: {
                    Text(L10n.homeFooter)
                }

                if let alert = store.data.oneShot {
                    Section(L10n.homeOneShot) {
                        HStack {
                            Label(store.stopName(alert.stopId), systemImage: "bell.fill")
                            Spacer()
                            Button(L10n.commonCancel, role: .destructive) { store.setOneShot(stopId: nil) }
                                .buttonStyle(.borderless)
                        }
                    }
                }

                Section(L10n.homeTrips) {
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
                        Label(L10n.homeAddTrip, systemImage: "plus")
                    }
                }

                if store.index == nil {
                    Section {
                        Text(L10n.homeNetworkMissing).foregroundStyle(.red)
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
                    .accessibilityLabel(L10n.settingsTitle)
                }
            }
            .safeAreaInset(edge: .bottom) {
                NavigationLink {
                    OneShotView()
                } label: {
                    Label(L10n.homeAlertBeforeStop, systemImage: "bell")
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
                // Donation prompt: only once, and only if the App Store offers donations.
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
                Text(L10n.homePaused).font(.footnote).foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 2)
    }
}

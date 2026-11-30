import Shared
import SwiftUI

/// Line badge in the network colors (GTFS route_color / route_text_color).
struct LineBadge: View {
    let line: Line
    var size: CGFloat = 30

    private var isRound: Bool { line.mode == "metro" || line.mode == "bus" }

    var body: some View {
        Text(line.shortName)
            .font(.system(size: size * 0.46, weight: .bold))
            .lineLimit(1)
            .minimumScaleFactor(0.5)
            .foregroundStyle(Color(hex: line.textColor))
            .padding(.horizontal, line.shortName.count > 2 ? size * 0.18 : 0)
            .frame(minWidth: size, minHeight: size, maxHeight: size)
            .background(Color(hex: line.color), in: isRound ? AnyShape(Capsule()) : AnyShape(RoundedRectangle(cornerRadius: size * 0.22)))
            .accessibilityLabel(L10n.a11yLine(name: line.shortName))
    }
}

/// Row of badges (the first lines serving a stop).
struct LineBadges: View {
    let lines: [Line]
    var max = 6

    var body: some View {
        HStack(spacing: 4) {
            ForEach(lines.prefix(max), id: \.id) { LineBadge(line: $0, size: 20) }
            if lines.count > max {
                Text("+\(lines.count - max)").font(.caption2).foregroundStyle(.secondary)
            }
        }
    }
}

/// Itinerary on one line: line badges separated by chevrons, then the details.
struct ItineraryLabel: View {
    @Environment(AppStore.self) private var store
    let itinerary: Itinerary

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 4) {
                ForEach(Array(itinerary.legs.enumerated()), id: \.offset) { i, leg in
                    if i > 0 {
                        Image(systemName: "chevron.right")
                            .font(.caption2.bold())
                            .foregroundStyle(.secondary)
                    }
                    LineBadge(line: leg.line, size: 26)
                }
            }
            Text(details)
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
    }

    private var details: String {
        let transfers = Int(itinerary.transfers)
        var parts = [L10n.commonStops(count: Int(itinerary.stopCount))]
        if transfers == 0 {
            parts.append(L10n.itineraryDirect)
        } else {
            parts.append(L10n.itineraryTransfers(count: transfers))
            parts.append(L10n.itineraryVia(stops: itinerary.transferStops.map(store.stopName).joined(separator: ", ")))
        }
        if itinerary.walkCount > 0 { parts.append(L10n.itineraryWalk) }
        return parts.joined(separator: " · ")
    }
}

extension Color {
    /// `RRGGBB` without a hash sign; gray if the value is invalid.
    init(hex: String) {
        let value = UInt32(hex.trimmingCharacters(in: CharacterSet(charactersIn: "#")), radix: 16) ?? 0x8E8E93
        self.init(
            red: Double((value >> 16) & 0xFF) / 255,
            green: Double((value >> 8) & 0xFF) / 255,
            blue: Double(value & 0xFF) / 255
        )
    }
}

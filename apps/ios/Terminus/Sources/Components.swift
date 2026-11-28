import Shared
import SwiftUI

/// Pastille de ligne aux couleurs du réseau (GTFS route_color / route_text_color).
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
            .accessibilityLabel("Ligne \(line.shortName)")
    }
}

/// Rangée de pastilles (les premières lignes d'un arrêt).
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

extension Color {
    /// `RRGGBB` sans dièse ; gris si la valeur est invalide.
    init(hex: String) {
        let value = UInt32(hex.trimmingCharacters(in: CharacterSet(charactersIn: "#")), radix: 16) ?? 0x8E8E93
        self.init(
            red: Double((value >> 16) & 0xFF) / 255,
            green: Double((value >> 8) & 0xFF) / 255,
            blue: Double(value & 0xFF) / 255
        )
    }
}

extension Int {
    var stopsText: String { self == 1 ? "1 arrêt" : "\(self) arrêts" }
}

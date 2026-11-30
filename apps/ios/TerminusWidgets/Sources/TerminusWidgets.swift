import ActivityKit
import SwiftUI
import WidgetKit

@main
struct TerminusWidgetsBundle: WidgetBundle {
    var body: some Widget {
        TripLiveActivity()
    }
}

/// Trip in progress: lock screen banner and Dynamic Island with the number of stops left.
struct TripLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: TripActivityAttributes.self) { context in
            LockScreenTripView(attributes: context.attributes, state: context.state)
                .padding(16)
        } dynamicIsland: { context in
            let state = context.state
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    VStack(spacing: 4) {
                        Vehicle(mode: state.mode, color: state.lineColor, size: 28)
                        LineChip(name: state.lineName, color: state.lineColor, textColor: state.lineTextColor, size: 24)
                    }
                    .padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Text("\(state.stopsLeft)")
                        .font(.system(size: 40, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(state.getOffNext ? Color.orange : Color.primary)
                        .contentTransition(.numericText())
                        .padding(.trailing, 4)
                }
                DynamicIslandExpandedRegion(.center) {
                    VStack(spacing: 2) {
                        Text(context.attributes.destination)
                            .font(.headline)
                            .lineLimit(1)
                        Text(state.stopsLeftText)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(state.status)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(state.getOffNext ? Color.orange : Color.primary)
                            .lineLimit(2)
                        ProgressView(value: state.progress)
                            .tint(Color(rrggbb: state.lineColor))
                    }
                    .padding(.horizontal, 4)
                }
            } compactLeading: {
                HStack(spacing: 4) {
                    Vehicle(mode: state.mode, color: state.lineColor, size: 16)
                    LineChip(name: state.lineName, color: state.lineColor, textColor: state.lineTextColor, size: 20)
                }
            } compactTrailing: {
                Text("\(state.stopsLeft)")
                    .font(.system(.body, design: .rounded).weight(.bold))
                    .monospacedDigit()
                    .foregroundStyle(state.getOffNext ? Color.orange : Color.primary)
            } minimal: {
                Text("\(state.stopsLeft)")
                    .font(.system(.body, design: .rounded).weight(.bold))
                    .monospacedDigit()
                    .foregroundStyle(state.getOffNext ? Color.orange : Color.primary)
            }
            .keylineTint(Color(rrggbb: state.lineColor))
        }
    }
}

struct LockScreenTripView: View {
    let attributes: TripActivityAttributes
    let state: TripActivityAttributes.ContentState

    var body: some View {
        HStack(alignment: .center, spacing: 14) {
            VStack(spacing: 6) {
                Vehicle(mode: state.mode, color: state.lineColor, size: 30)
                LineChip(name: state.lineName, color: state.lineColor, textColor: state.lineTextColor, size: 28)
            }
            VStack(alignment: .leading, spacing: 4) {
                Text(attributes.destination)
                    .font(.headline)
                    .lineLimit(1)
                Text(state.status)
                    .font(.subheadline.weight(state.getOffNext ? .semibold : .regular))
                    .foregroundStyle(state.getOffNext ? Color.orange : Color.secondary)
                    .lineLimit(2)
                ProgressView(value: state.progress)
                    .tint(Color(rrggbb: state.lineColor))
            }
            Spacer(minLength: 8)
            VStack(spacing: 0) {
                Text("\(state.stopsLeft)")
                    .font(.system(size: 44, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(state.getOffNext ? Color.orange : Color.primary)
                    .contentTransition(.numericText())
            }
        }
        .accessibilityElement(children: .combine)
    }
}

/// Vehicle of the current mode (metro, tram, bus...), in the line's official color.
struct Vehicle: View {
    let mode: String
    let color: String
    let size: CGFloat

    var body: some View {
        Image(systemName: TripActivityAttributes.symbol(forMode: mode))
            .font(.system(size: size, weight: .semibold))
            .foregroundStyle(Color(rrggbb: color))
            .accessibilityHidden(true)
    }
}

/// Line badge in the network's colors.
struct LineChip: View {
    let name: String
    let color: String
    let textColor: String
    let size: CGFloat

    var body: some View {
        Text(name)
            .font(.system(size: size * 0.46, weight: .bold))
            .lineLimit(1)
            .minimumScaleFactor(0.5)
            .foregroundStyle(Color(rrggbb: textColor))
            .padding(.horizontal, name.count > 2 ? size * 0.16 : 0)
            .frame(minWidth: size, minHeight: size, maxHeight: size)
            .background(Color(rrggbb: color), in: RoundedRectangle(cornerRadius: size * 0.3))
    }
}

extension Color {
    /// RRGGBB without a hash; gray when invalid.
    init(rrggbb: String) {
        let value = UInt32(rrggbb.trimmingCharacters(in: CharacterSet(charactersIn: "#")), radix: 16) ?? 0x8E8E93
        self.init(
            red: Double((value >> 16) & 0xFF) / 255,
            green: Double((value >> 8) & 0xFF) / 255,
            blue: Double(value & 0xFF) / 255
        )
    }
}

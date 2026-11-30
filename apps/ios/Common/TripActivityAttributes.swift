import ActivityKit
import Foundation

/// Live Activity of a trip in progress, shown on the lock screen and in the Dynamic Island.
/// Shared by the app (which starts and updates it) and the widget extension (which draws it).
/// Every text is localized by the app, so the extension only displays it.
struct TripActivityAttributes: ActivityAttributes {
    /// SF Symbol of a vehicle for a transport mode code.
    static func symbol(forMode mode: String) -> String {
        switch mode {
        case "metro": "tram.fill.tunnel"
        case "tram": "tram.fill"
        case "train": "train.side.front.car"
        case "ferry": "ferry.fill"
        case "cable": "cablecar.fill"
        default: "bus.fill"
        }
    }

    struct ContentState: Codable, Hashable {
        /// Stops left until the destination, the big number in the Dynamic Island.
        var stopsLeft: Int
        var stopsLeftText: String
        /// "Transfer at X to line T1", "Get off at the next stop"...
        var status: String
        var nextStop: String
        var lineName: String
        /// Transport mode code of the current leg (metro, tram, bus, train, ferry, cable).
        var mode: String
        /// Line colors as RRGGBB, from the GTFS route.
        var lineColor: String
        var lineTextColor: String
        /// 0 at departure, 1 at arrival.
        var progress: Double
        /// True when the user must get off at the next stop (final destination or transfer).
        var getOffNext: Bool
    }

    var tripName: String
    var destination: String
}

# Terminus design

Decision of 28/11/2026: **direction A, "Native iOS"**. Mockups: "Terminus UX" canvas, page A.

## Principle

The app disappears behind the system. It is rarely opened (detection is automatic), so it should look like a well-made iOS setting, not like a brand demanding attention.

- Expression 2/10, motion 2/10, density 4/10.
- Standard SwiftUI components: `NavigationStack` with a large title, `List` in `.insetGrouped` style, modal sheets (`.sheet`) with Cancel / Add, Live Activity and Time Sensitive notification for the alert.
- No tab bar: only 2 destinations. Settings behind the top-right icon, "Alert me before a stop" as the main button at the bottom, under the thumb.
- A single strong gesture per screen: the large title "3 stops left" during a trip.

## Colors

- System semantic colors (`.systemGroupedBackground`, `.label`, `.secondaryLabel`, separators): dark mode for free.
- Accent: darkened system blue `#0066CC` (5.6:1 on white).
- The only strong colors are the line colors (D green `#00843D`, T4 purple `#7B2D8E`), taken from GTFS data (`route_color`).
- No brand color, no gradient, no decorative map.

## Typography

SF Pro through the dynamic styles (`.largeTitle`, `.body`, `.subheadline`, `.footnote`), compatible with Dynamic Type. Digits in `monospacedDigit()` for times and the stop count.

## Icons and feedback

SF Symbols only (`gearshape`, `bell`, `plus`, `chevron.right`, `tram.fill`). Haptics: strong impact on the alert, none on navigation.

## Screens

1. Home: monitoring status, list of trips (a trip covers both directions), "Alert me before a stop" button.
2. Add a trip: modal sheet, stops A and B, then the suggested itineraries (0, 1, 2 or more transfers, without buses first) to check: a trip keeps every variant taken depending on the day. Alert timing (1 to 3 stops before), used both for the arrival and before the last stop of every leg when the trip has transfers.
3. Trip in progress: number of stops left over the whole itinerary, line of the current leg, next transfer, list of stops, "This Isn't My Trip".
4. Alert: Time Sensitive notification and Live Activity on the lock screen.
5. One-off: stop search with recent stops, never an empty search screen.

## Android (later)

Same structure, rendered in Material 3 (page C of the canvas) rather than copied from iOS.

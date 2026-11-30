package dev.chevrier.terminus.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chevrier.terminus.shared.network.Itinerary
import dev.chevrier.terminus.shared.network.Line

fun hexColor(hex: String): Color =
    runCatching { Color(0xFF000000 or hex.trim('#').toLong(16)) }.getOrDefault(Color.Gray)

/** Pastille de ligne aux couleurs GTFS. */
@Composable
fun LineBadge(line: Line, size: Dp = 32.dp) {
    val shape = if (line.mode == "metro" || line.mode == "bus") CircleShape else RoundedCornerShape(size * 0.22f)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = size)
            .height(size)
            .background(hexColor(line.color), shape)
            .padding(horizontal = if (line.shortName.length > 2) size * 0.18f else 0.dp)
            .semantics { contentDescription = "Ligne ${line.shortName}" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            line.shortName,
            color = hexColor(line.textColor),
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
fun LineBadges(lines: List<Line>, max: Int = 6) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        lines.take(max).forEach { LineBadge(it, 22.dp) }
        if (lines.size > max) Text("+${lines.size - max}", style = MaterialTheme.typography.labelSmall)
    }
}

fun stopsText(n: Int) = if (n == 1) "1 arrêt" else "$n arrêts"

/** Itinéraire en une ligne : pastilles séparées par des chevrons, puis le détail. */
@Composable
fun ItineraryLabel(store: AppStore, itinerary: Itinerary) {
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            itinerary.legs.forEachIndexed { i, leg ->
                if (i > 0) Text("›", style = MaterialTheme.typography.titleMedium)
                LineBadge(leg.line, 28.dp)
            }
        }
        Text(itineraryDetails(store, itinerary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun itineraryDetails(store: AppStore, it: Itinerary): String = buildList {
    add(stopsText(it.stopCount))
    if (it.transfers == 0) {
        add("direct")
    } else {
        add(if (it.transfers == 1) "1 correspondance" else "${it.transfers} correspondances")
        add("via " + it.transferStops.joinToString(", ") { s -> store.stopName(s) })
    }
    if (it.walkCount > 0) add("à pied entre stations")
}.joinToString(" · ")

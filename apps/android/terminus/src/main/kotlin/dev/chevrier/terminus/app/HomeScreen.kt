package dev.chevrier.terminus.app

import dev.chevrier.terminus.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    store: AppStore,
    onAddTrip: () -> Unit,
    onOpenTrip: (String) -> Unit,
    onOneShot: () -> Unit,
    onSettings: () -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val trips = store.trips
    val active = trips.count { it.active }
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Terminus") },
                actions = {
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.terminus_settings_title)) }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOneShot,
                icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                text = { Text(stringResource(R.string.terminus_one_shot_title)) },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(28.dp),
                ) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                        }
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(stringResource(if (trips.isEmpty()) R.string.terminus_home_no_trips else R.string.terminus_home_standby), style = MaterialTheme.typography.titleLarge)
                            Text(
                                if (trips.isEmpty()) stringResource(R.string.terminus_home_add_first) else pluralStringResource(R.plurals.terminus_home_tracked, active, active),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            store.data.oneShot?.let { alert ->
                item {
                    Card(shape = RoundedCornerShape(24.dp)) {
                        ListItem(
                            headlineContent = { Text(store.stopName(alert.stopId)) },
                            overlineContent = { Text(stringResource(R.string.terminus_home_one_shot)) },
                            leadingContent = { Icon(Icons.Default.Notifications, contentDescription = null) },
                            trailingContent = { TextButton(onClick = { store.setOneShot(null) }) { Text(stringResource(R.string.common_cancel)) } },
                        )
                    }
                }
            }

            item {
                Text(
                    stringResource(R.string.terminus_home_my_trips),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp, top = 8.dp),
                )
            }

            items(trips, key = { it.id }) { trip ->
                val route = store.route(trip)
                Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        modifier = Modifier.clickable { onOpenTrip(trip.id) },
                        headlineContent = { Text(trip.name) },
                        supportingContent = { Text("${store.stopName(trip.stopA)} ⇄ ${store.stopName(trip.stopB)}", maxLines = 1) },
                        leadingContent = {
                            if (route != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { route.legs.forEach { LineBadge(it.line, 30.dp) } }
                            }
                        },
                        trailingContent = { if (!trip.active) Text(stringResource(R.string.terminus_home_paused), style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }

            item {
                OutlinedButton(onClick = onAddTrip, modifier = Modifier.padding(start = 4.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.terminus_home_add_trip))
                }
            }

            item {
                Text(
                    stringResource(R.string.terminus_home_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            if (store.index == null) {
                item { Text(stringResource(R.string.terminus_home_network_missing), color = Color.Red) }
            }
        }
    }
}

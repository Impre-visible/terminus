package dev.chevrier.terminus.app

import dev.chevrier.terminus.R
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.chevrier.terminus.shared.network.Stop
import dev.chevrier.terminus.shared.trips.Trip
import kotlinx.coroutines.delay

@Composable
fun rememberNotificationPermission(): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val context = LocalContext.current
    return {
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.canNotify(context)) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, icon: Boolean = true, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                if (icon) Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.terminus_a11y_back))
                else Icon(Icons.Default.Close, contentDescription = stringResource(R.string.terminus_a11y_close))
            }
        },
        actions = { actions() },
    )
}

/** Creates or edits a trip: stops A and B, then one or more itinerary variants. */
@Composable
fun TripEditorScreen(store: AppStore, existing: Trip?, onDone: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var stopA by rememberSaveable { mutableStateOf(existing?.stopA) }
    var stopB by rememberSaveable { mutableStateOf(existing?.stopB) }
    var alertBefore by rememberSaveable { mutableIntStateOf(existing?.alertStopsBefore ?: store.data.settings.defaultAlertStopsBefore) }
    var alertBeforeTransfer by rememberSaveable { mutableStateOf(existing?.alertBeforeTransfer ?: false) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf(existing?.let { t -> store.routes(t).map { it.signature } } ?: emptyList()) }
    val askNotifications = rememberNotificationPermission()

    val a = stopA
    val b = stopB
    // Computed only when the stops change.
    val plans = remember(a, b) { if (a != null && b != null && a != b) store.itineraries(a, b) else emptyList() }
    LaunchedEffect(plans) {
        selected = selected.filter { s -> plans.any { it.signature == s } }
        if (selected.isEmpty()) plans.firstOrNull()?.let { selected = listOf(it.signature) }
    }
    val chosen = plans.filter { it.signature in selected }

    picking?.let { which ->
        StopPickerScreen(store, title = stringResource(if (which == "A") R.string.terminus_editor_stop_a else R.string.terminus_editor_stop_b), onBack = { picking = null }) { stop ->
            if (which == "A") stopA = stop.id else stopB = stop.id
            picking = null
        }
        return
    }

    val canSave = a != null && b != null && a != b && chosen.isNotEmpty()
    Scaffold(
        topBar = {
            BackTopBar(stringResource(if (existing == null) R.string.terminus_editor_new_title else R.string.terminus_editor_edit_title), onDone, icon = false) {
                TextButton(enabled = canSave, onClick = {
                    store.upsert(store.newTrip(name, a!!, b!!, chosen, alertBefore, alertBeforeTransfer, existing))
                    askNotifications()
                    onDone()
                }) { Text(stringResource(if (existing == null) R.string.terminus_editor_add else R.string.terminus_editor_save)) }
            }
        },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.terminus_editor_name)) },
                    placeholder = { Text(stringResource(R.string.terminus_editor_name_example)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
            item {
                ListItem(
                    modifier = Modifier.clickable { picking = "A" },
                    overlineContent = { Text(stringResource(R.string.terminus_editor_stop_a)) },
                    headlineContent = { Text(a?.let(store::stopName) ?: stringResource(R.string.terminus_editor_choose_stop)) },
                )
                ListItem(
                    modifier = Modifier.clickable { picking = "B" },
                    overlineContent = { Text(stringResource(R.string.terminus_editor_stop_b)) },
                    headlineContent = { Text(b?.let(store::stopName) ?: stringResource(R.string.terminus_editor_choose_stop)) },
                )
                Hint(stringResource(R.string.terminus_editor_both_ways))
            }
            if (a != null && b != null) {
                item { SectionTitle(stringResource(R.string.terminus_editor_routes)) }
                when {
                    a == b -> item { Hint(stringResource(R.string.terminus_editor_same_stop)) }
                    plans.isEmpty() -> item { Hint(stringResource(R.string.terminus_editor_no_route)) }
                    else -> {
                        items(plans, key = { it.signature }) { plan ->
                            val checked = plan.signature in selected
                            ListItem(
                                modifier = Modifier.toggleable(value = checked, role = Role.Checkbox) {
                                    selected = if (checked) selected - plan.signature else selected + plan.signature
                                },
                                headlineContent = { ItineraryLabel(store, plan) },
                                trailingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                            )
                        }
                        item { Hint(stringResource(R.string.terminus_editor_routes_footer)) }
                    }
                }
            }
            item {
                SectionTitle(stringResource(R.string.terminus_editor_alert))
                AlertStepper(alertBefore) { alertBefore = it }
                if (chosen.any { it.transfers > 0 }) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.terminus_alert_before_transfer)) },
                        trailingContent = { Switch(checked = alertBeforeTransfer, onCheckedChange = { alertBeforeTransfer = it }) },
                    )
                }
                Hint(stringResource(R.string.terminus_editor_local_phone))
            }
        }
    }
}

@Composable
fun AlertStepper(value: Int, onChange: (Int) -> Unit) {
    ListItem(
        headlineContent = { Text(pluralStringResource(R.plurals.terminus_alert_notify_me_stops_before, value, value)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = value > 1, onClick = { onChange(value - 1) }) { Text("−") }
                Text("$value", style = MaterialTheme.typography.titleMedium)
                TextButton(enabled = value < 3, onClick = { onChange(value + 1) }) { Text("+") }
            }
        },
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp),
    )
}

@Composable
fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Stop search by name (accent-insensitive), with the lines serving each stop. */
@Composable
fun StopPickerScreen(store: AppStore, title: String, onBack: () -> Unit, onPick: (Stop) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    Scaffold(topBar = { BackTopBar(title, onBack) }) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.terminus_picker_prompt)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            val results = remember(query) { store.search(query) }
            LazyColumn {
                if (query.isBlank()) {
                    item { Hint(stringResource(R.string.terminus_picker_hint)) }
                } else if (results.isEmpty()) {
                    item { Hint(stringResource(R.string.terminus_picker_no_match, query)) }
                }
                items(results, key = { it.id }) { stop ->
                    ListItem(
                        modifier = Modifier.clickable { onPick(stop) },
                        headlineContent = { Text(stop.name) },
                        supportingContent = { LineBadges(store.linesAt(stop.id)) },
                    )
                }
            }
        }
    }
}

@Composable
fun TripDetailScreen(store: AppStore, tripId: String, onBack: () -> Unit, onEdit: () -> Unit, onLive: (Int) -> Unit) {
    val trip = store.trips.firstOrNull { it.id == tripId }
    var confirmDelete by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            BackTopBar(trip?.name ?: stringResource(R.string.terminus_trip_title), onBack) {
                TextButton(onClick = onEdit, enabled = trip != null) { Text(stringResource(R.string.common_edit)) }
            }
        },
    ) { padding ->
        if (trip == null) return@Scaffold
        val routes = store.routes(trip)
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            if (routes.isEmpty()) item { Hint(stringResource(R.string.terminus_trip_no_route)) }
            routes.forEachIndexed { n, route ->
                item { SectionTitle(if (routes.size > 1) stringResource(R.string.terminus_trip_route_number, "${n + 1}") else stringResource(R.string.terminus_trip_route)) }
                route.legs.forEachIndexed { j, leg ->
                    item {
                        if (j > 0) {
                            val walk = leg.fromStop != route.legs[j - 1].toStop
                            Hint(stringResource(if (walk) R.string.terminus_trip_walk_to else R.string.terminus_trip_transfer_at, store.stopName(leg.fromStop)))
                        }
                        ListItem(
                            leadingContent = { LineBadge(leg.line, 40.dp) },
                            headlineContent = { Text("${store.stopName(leg.fromStop)} → ${store.stopName(leg.toStop)}") },
                            supportingContent = {
                                Text(
                                    stringResource(R.string.terminus_trip_towards, leg.direction.headsign) + " · " +
                                        pluralStringResource(R.plurals.common_stops, leg.stopCount, leg.stopCount),
                                )
                            },
                        )
                    }
                }
                item {
                    FilledTonalButton(onClick = { onLive(n) }, modifier = Modifier.padding(horizontal = 16.dp)) { Text(stringResource(R.string.terminus_trip_try_alert)) }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.terminus_trip_follow)) },
                    trailingContent = { Switch(checked = trip.active, onCheckedChange = { store.update(trip, active = it) }) },
                )
                AlertStepper(trip.alertStopsBefore) { store.update(trip, alertStopsBefore = it) }
                if (routes.any { it.transfers > 0 }) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.terminus_alert_before_transfer)) },
                        trailingContent = { Switch(checked = trip.alertBeforeTransfer, onCheckedChange = { store.update(trip, alertBeforeTransfer = it) }) },
                    )
                }
                Hint(stringResource(R.string.terminus_trip_detection_footer))
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.terminus_trip_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(stringResource(R.string.terminus_trip_delete_confirm, trip.name)) },
                confirmButton = { TextButton(onClick = { store.delete(trip); confirmDelete = false; onBack() }) { Text(stringResource(R.string.common_delete)) } },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) } },
            )
        }
    }
}

/** One simulation step: a stop of a leg; the end of a leg is a transfer. */
private data class Step(val stopId: String, val leg: Int, val isLegEnd: Boolean)

private fun stepsOf(it: dev.chevrier.terminus.shared.network.Itinerary): List<Step> = buildList {
    it.legs.forEachIndexed { i, leg ->
        leg.stopIds.forEachIndexed { k, id ->
            if (i > 0 && k == 0 && id == it.legs[i - 1].toStop) return@forEachIndexed
            add(Step(id, i, k == leg.stopIds.lastIndex))
        }
    }
}

/** Simulation: stops advance every 3 s to try the alerts (transfers and arrival). */
@Composable
fun LiveTripScreen(store: AppStore, tripId: String, variant: Int, onBack: () -> Unit) {
    val trip = store.trips.firstOrNull { it.id == tripId }
    val itinerary = trip?.let { store.routes(it).getOrNull(variant) }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var current by remember { mutableIntStateOf(0) }
    var alertedFinal by remember { mutableStateOf(false) }
    val askNotifications = rememberNotificationPermission()

    if (trip == null || itinerary == null) {
        onBack()
        return
    }
    val steps = remember(itinerary) { stepsOf(itinerary) }
    val left = steps.lastIndex - current
    val destination = store.stopName(steps.last().stopId)
    val leg = itinerary.legs[steps[current.coerceAtMost(steps.lastIndex)].leg]
    fun nextTransfer() = steps.withIndex().firstOrNull { (i, s) -> i >= current && s.isLegEnd && s.leg < itinerary.legs.lastIndex }

    LaunchedEffect(tripId, variant) {
        askNotifications()
        val alertedTransfers = mutableSetOf<Int>()
        while (current < steps.lastIndex) {
            delay(3000)
            current++
            val t = nextTransfer()
            if (trip.alertBeforeTransfer && t != null && t.index - current == 1 && alertedTransfers.add(t.index)) {
                if (store.data.settings.vibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                Notifier.transferAlert(context, store.stopName(t.value.stopId), itinerary.legs[t.value.leg + 1].line.shortName)
            }
            if (!alertedFinal && steps.lastIndex - current <= trip.alertStopsBefore) {
                alertedFinal = true
                if (store.data.settings.vibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                Notifier.stopAlert(context, destination, itinerary.legs.last().line.shortName)
            }
        }
    }

    val transfer = nextTransfer()
    val status = when {
        alertedFinal -> stringResource(R.string.terminus_live_get_off_next)
        transfer != null -> {
            val nextLine = itinerary.legs[transfer.value.leg + 1].line.shortName
            if (transfer.index - current == 1) stringResource(R.string.terminus_live_next_transfer, nextLine)
            else stringResource(R.string.terminus_live_transfer_at, store.stopName(transfer.value.stopId), nextLine)
        }
        else -> pluralStringResource(R.plurals.terminus_live_will_alert, trip.alertStopsBefore, trip.alertStopsBefore, destination)
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.terminus_live_title), onBack) }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LineBadge(leg.line, 32.dp)
                        Text(stringResource(R.string.terminus_trip_towards, leg.direction.headsign), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (left == 0) stringResource(R.string.terminus_live_arrived) else pluralStringResource(R.plurals.terminus_live_stops_left, left, left), style = MaterialTheme.typography.displaySmall)
                    Text(status, color = if (alertedFinal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            itemsIndexed(steps) { i, step ->
                val past = i < current
                val line = itinerary.legs[step.leg].line
                ListItem(
                    leadingContent = {
                        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                            val color = if (past) MaterialTheme.colorScheme.outlineVariant else hexColor(line.color)
                            Box(Modifier.size(if (i == current) 16.dp else 10.dp).background(color, CircleShape))
                        }
                    },
                    headlineContent = {
                        Text(
                            store.stopName(step.stopId),
                            fontWeight = if (i == current || step.isLegEnd) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingContent = {
                        if (step.isLegEnd && step.leg < itinerary.legs.lastIndex) LineBadge(itinerary.legs[step.leg + 1].line, 24.dp)
                        else if (i == current) Text(stringResource(R.string.terminus_live_here), style = MaterialTheme.typography.labelMedium)
                    },
                )
            }
            item {
                TextButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
                    Text(stringResource(R.string.terminus_live_not_my_trip), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun OneShotScreen(store: AppStore, onBack: () -> Unit) {
    val askNotifications = rememberNotificationPermission()
    StopPickerScreen(store, title = stringResource(R.string.terminus_one_shot_picker_title), onBack = onBack) { stop ->
        store.setOneShot(stop.id)
        askNotifications()
        onBack()
    }
}

@Composable
fun SettingsScreen(store: AppStore, tipJar: TipJar, onBack: () -> Unit) {
    val context = LocalContext.current
    var confirmErase by remember { mutableStateOf(false) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).let { "${it.versionName} (${it.longVersionCode})" } }.getOrDefault("?")
    }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.terminus_settings_title), onBack) }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            store.network?.let { n ->
                item {
                    SectionTitle(stringResource(R.string.terminus_settings_network))
                    ListItem(headlineContent = { Text("${n.name}, ${n.city}") }, supportingContent = {
                            Text(
                                stringResource(
                                    R.string.terminus_settings_network_counts,
                                    pluralStringResource(R.plurals.terminus_settings_lines_count, n.lines.size, n.lines.size),
                                    pluralStringResource(R.plurals.common_stops, n.stops.size, n.stops.size),
                                ),
                            )
                        })
                    Hint(stringResource(R.string.terminus_settings_network_footer))
                }
            }
            item {
                SectionTitle(stringResource(R.string.terminus_settings_alerts))
                AlertStepper(store.data.settings.defaultAlertStopsBefore) { store.updateSettings(defaultAlertStopsBefore = it) }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.terminus_settings_vibrate)) },
                    trailingContent = { Switch(checked = store.data.settings.vibrate, onCheckedChange = { store.updateSettings(vibrate = it) }) },
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.terminus_settings_notifications)) },
                    supportingContent = { Text(stringResource(if (Notifier.canNotify(context)) R.string.terminus_settings_notifications_allowed else R.string.terminus_settings_notifications_denied)) },
                )
                ListItem(
                    modifier = Modifier.clickable {
                        // Per-app language picker on Android 13+, app details before that.
                        val intent = if (android.os.Build.VERSION.SDK_INT >= 33) {
                            android.content.Intent(android.provider.Settings.ACTION_APP_LOCALE_SETTINGS)
                        } else {
                            android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        }.setData(android.net.Uri.fromParts("package", context.packageName, null))
                        runCatching { context.startActivity(intent) }
                    },
                    headlineContent = { Text(stringResource(R.string.terminus_settings_language)) },
                    supportingContent = { Text(java.util.Locale.getDefault().displayLanguage.replaceFirstChar { it.titlecase() }) },
                )
            }
            item {
                SectionTitle(stringResource(R.string.terminus_settings_data))
                ListItem(headlineContent = { Text(stringResource(R.string.terminus_settings_storage)) }, supportingContent = { Text(stringResource(R.string.terminus_settings_storage_phone)) })
                TextButton(onClick = { confirmErase = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.terminus_settings_erase_all), color = MaterialTheme.colorScheme.error)
                }
            }
            item {
                SectionTitle(stringResource(R.string.terminus_donation_title))
                Column(Modifier.padding(horizontal = 16.dp)) { DonationContent(tipJar) }
            }
            item {
                SectionTitle(stringResource(R.string.terminus_settings_about))
                ListItem(headlineContent = { Text(stringResource(R.string.terminus_settings_version)) }, supportingContent = { Text(version) })
                store.network?.source?.let { s ->
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.terminus_settings_network_data)) },
                        supportingContent = { Text(stringResource(R.string.terminus_settings_attribution, s.attribution, s.license)) },
                    )
                }
            }
        }
        if (confirmErase) {
            AlertDialog(
                onDismissRequest = { confirmErase = false },
                title = { Text(stringResource(R.string.terminus_settings_erase_confirm)) },
                confirmButton = { TextButton(onClick = { store.deleteAll(); confirmErase = false }) { Text(stringResource(R.string.terminus_settings_erase)) } },
                dismissButton = { TextButton(onClick = { confirmErase = false }) { Text(stringResource(R.string.common_cancel)) } },
            )
        }
    }
}

package dev.chevrier.terminus.app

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
                if (icon) Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                else Icon(Icons.Default.Close, contentDescription = "Fermer")
            }
        },
        actions = { actions() },
    )
}

/** Écran plein de création ou modification d'un trajet, avec recherche d'arrêt intégrée. */
@Composable
fun TripEditorScreen(store: AppStore, existing: Trip?, onDone: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var stopA by rememberSaveable { mutableStateOf(existing?.stopA) }
    var stopB by rememberSaveable { mutableStateOf(existing?.stopB) }
    var lineId by rememberSaveable { mutableStateOf(existing?.lineId) }
    var alertBefore by rememberSaveable { mutableIntStateOf(existing?.alertStopsBefore ?: store.data.settings.defaultAlertStopsBefore) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val askNotifications = rememberNotificationPermission()

    val a = stopA
    val b = stopB
    val options = if (a != null && b != null) store.options(a, b).ifEmpty { store.options(b, a) } else emptyList()
    LaunchedEffect(stopA, stopB) {
        if (options.none { it.line.id == lineId }) lineId = options.firstOrNull()?.line?.id
    }

    picking?.let { which ->
        StopPickerScreen(store, title = if (which == "A") "Arrêt A" else "Arrêt B", onBack = { picking = null }) { stop ->
            if (which == "A") stopA = stop.id else stopB = stop.id
            picking = null
        }
        return
    }

    val canSave = a != null && b != null && a != b && options.isNotEmpty()
    Scaffold(
        topBar = {
            BackTopBar(if (existing == null) "Nouveau trajet" else "Modifier le trajet", onDone, icon = false) {
                TextButton(enabled = canSave, onClick = {
                    store.upsert(store.newTrip(name, a!!, b!!, lineId, alertBefore, existing))
                    askNotifications()
                    onDone()
                }) { Text(if (existing == null) "Ajouter" else "Enregistrer") }
            }
        },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom") },
                    placeholder = { Text("Maison ⇄ Travail") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
            item {
                ListItem(
                    modifier = Modifier.clickable { picking = "A" },
                    overlineContent = { Text("Arrêt A") },
                    headlineContent = { Text(a?.let(store::stopName) ?: "Choisir un arrêt") },
                )
                ListItem(
                    modifier = Modifier.clickable { picking = "B" },
                    overlineContent = { Text("Arrêt B") },
                    headlineContent = { Text(b?.let(store::stopName) ?: "Choisir un arrêt") },
                )
                Text(
                    "Un trajet vaut dans les deux sens : Terminus reconnaît l'aller et le retour.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            if (a != null && b != null) {
                item { SectionTitle("Ligne") }
                when {
                    a == b -> item { Hint("Choisis deux arrêts différents.") }
                    options.isEmpty() -> item { Hint("Aucune ligne directe entre ces deux arrêts.") }
                    else -> items(options, key = { it.line.id }) { option ->
                        ListItem(
                            modifier = Modifier.selectable(selected = option.line.id == lineId, role = Role.RadioButton) { lineId = option.line.id },
                            leadingContent = { LineBadge(option.line, 36.dp) },
                            headlineContent = { Text(option.line.longName.ifEmpty { option.line.shortName }, maxLines = 1) },
                            supportingContent = { Text(stopsText(option.stopCount)) },
                            trailingContent = { RadioButton(selected = option.line.id == lineId, onClick = null) },
                        )
                    }
                }
            }
            item {
                SectionTitle("Alerte")
                AlertStepper(alertBefore) { alertBefore = it }
                Hint("Tes trajets restent sur ce téléphone.")
            }
        }
    }
}

@Composable
fun AlertStepper(value: Int, onChange: (Int) -> Unit) {
    ListItem(
        headlineContent = { Text("Me prévenir ${stopsText(value)} avant") },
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

/** Recherche d'arrêt par nom (sans accents), avec les lignes qui le desservent. */
@Composable
fun StopPickerScreen(store: AppStore, title: String, onBack: () -> Unit, onPick: (Stop) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    Scaffold(topBar = { BackTopBar(title, onBack) }) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Nom de l'arrêt") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            val results = remember(query) { store.search(query) }
            LazyColumn {
                if (query.isBlank()) {
                    item { Hint("Tape le nom de l'arrêt, par exemple « Bellecour » ou « part dieu ».") }
                } else if (results.isEmpty()) {
                    item { Hint("Aucun arrêt ne correspond à « $query ».") }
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
fun TripDetailScreen(store: AppStore, tripId: String, onBack: () -> Unit, onEdit: () -> Unit, onLive: () -> Unit) {
    val trip = store.trips.firstOrNull { it.id == tripId }
    var confirmDelete by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            BackTopBar(trip?.name ?: "Trajet", onBack) {
                TextButton(onClick = onEdit, enabled = trip != null) { Text("Modifier") }
            }
        },
    ) { padding ->
        if (trip == null) return@Scaffold
        val route = store.route(trip)
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            if (route != null) {
                item {
                    ListItem(
                        leadingContent = { LineBadge(route.line, 48.dp) },
                        headlineContent = { Text(route.line.longName.ifEmpty { "Ligne ${route.line.shortName}" }) },
                        supportingContent = { Text("${stopsText(route.stopCount)} · aller ou retour") },
                    )
                    SectionTitle("Arrêts")
                }
                itemsIndexed(route.stopIds) { i, id ->
                    val end = i == 0 || i == route.stopIds.lastIndex
                    ListItem(
                        leadingContent = {
                            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(if (end) 14.dp else 9.dp).background(hexColor(route.line.color), CircleShape))
                            }
                        },
                        headlineContent = { Text(store.stopName(id), fontWeight = if (end) FontWeight.SemiBold else FontWeight.Normal) },
                    )
                }
            } else {
                item { Hint("Plus aucune ligne directe ne relie ces arrêts. Modifie le trajet.") }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                ListItem(
                    headlineContent = { Text("Suivre ce trajet") },
                    trailingContent = { Switch(checked = trip.active, onCheckedChange = { store.update(trip, active = it) }) },
                )
                AlertStepper(trip.alertStopsBefore) { store.update(trip, alertStopsBefore = it) }
                if (route != null) {
                    FilledTonalButton(onClick = onLive, modifier = Modifier.padding(16.dp)) { Text("Essayer l'alerte") }
                    Hint("La détection automatique arrive avec le moteur de détection. En attendant, la simulation fait défiler les arrêts pour essayer l'alerte.")
                }
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("Supprimer le trajet", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Supprimer « ${trip.name} » ?") },
                confirmButton = { TextButton(onClick = { store.delete(trip); confirmDelete = false; onBack() }) { Text("Supprimer") } },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
            )
        }
    }
}

/** Simulation du trajet : les arrêts défilent toutes les 3 s pour essayer l'alerte. */
@Composable
fun LiveTripScreen(store: AppStore, tripId: String, onBack: () -> Unit) {
    val trip = store.trips.firstOrNull { it.id == tripId }
    val route = trip?.let(store::route)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var current by remember { mutableIntStateOf(0) }
    var alerted by remember { mutableStateOf(false) }
    val askNotifications = rememberNotificationPermission()

    if (trip == null || route == null) {
        onBack()
        return
    }
    val stops = route.stopIds
    val left = stops.lastIndex - current
    val destination = store.stopName(stops.last())
    val alertStop = store.stopName(stops[(stops.lastIndex - trip.alertStopsBefore).coerceAtLeast(0)])

    LaunchedEffect(tripId) {
        askNotifications()
        while (current < stops.lastIndex) {
            delay(3000)
            current++
            if (!alerted && stops.lastIndex - current <= trip.alertStopsBefore) {
                alerted = true
                if (store.data.settings.vibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                Notifier.stopAlert(context, destination, route.line.shortName)
            }
        }
    }

    Scaffold(topBar = { BackTopBar("Simulation", onBack) }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ligne ${route.line.shortName} vers $destination", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (left == 0) "Arrivé" else "Encore ${stopsText(left)}", style = MaterialTheme.typography.displaySmall)
                    Text(
                        if (alerted) "Descends au prochain arrêt" else "Je te préviens à $alertStop",
                        color = if (alerted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(stops) { i, id ->
                val past = i < current
                ListItem(
                    leadingContent = {
                        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                            val color = if (past) MaterialTheme.colorScheme.outlineVariant else hexColor(route.line.color)
                            Box(Modifier.size(if (i == current) 16.dp else 10.dp).background(color, CircleShape))
                        }
                    },
                    headlineContent = {
                        Text(
                            store.stopName(id),
                            fontWeight = if (i == current || i == stops.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingContent = { if (i == current) Text("ici", style = MaterialTheme.typography.labelMedium) },
                )
            }
            item {
                TextButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
                    Text("Ce n'est pas mon trajet", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun OneShotScreen(store: AppStore, onBack: () -> Unit) {
    val askNotifications = rememberNotificationPermission()
    StopPickerScreen(store, title = "Préviens-moi avant…", onBack = onBack) { stop ->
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
    Scaffold(topBar = { BackTopBar("Réglages", onBack) }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp)) {
            store.network?.let { n ->
                item {
                    SectionTitle("Réseau")
                    ListItem(headlineContent = { Text("${n.name}, ${n.city}") }, supportingContent = { Text("${n.lines.size} lignes, ${n.stops.size} arrêts") })
                    Hint("D'autres villes arriveront avec le catalogue de réseaux.")
                }
            }
            item {
                SectionTitle("Alertes")
                AlertStepper(store.data.settings.defaultAlertStopsBefore) { store.updateSettings(defaultAlertStopsBefore = it) }
                ListItem(
                    headlineContent = { Text("Vibrer") },
                    trailingContent = { Switch(checked = store.data.settings.vibrate, onCheckedChange = { store.updateSettings(vibrate = it) }) },
                )
                ListItem(
                    headlineContent = { Text("Notifications") },
                    supportingContent = { Text(if (Notifier.canNotify(context)) "Autorisées" else "Non autorisées") },
                )
            }
            item {
                SectionTitle("Données")
                ListItem(headlineContent = { Text("Stockage") }, supportingContent = { Text("Sur ce téléphone uniquement, aucun compte") })
                TextButton(onClick = { confirmErase = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("Effacer tous mes trajets", color = MaterialTheme.colorScheme.error)
                }
            }
            item {
                SectionTitle("Soutenir Terminus")
                Column(Modifier.padding(horizontal = 16.dp)) { DonationContent(tipJar) }
            }
            item {
                SectionTitle("À propos")
                ListItem(headlineContent = { Text("Version") }, supportingContent = { Text(version) })
                store.network?.source?.let { s ->
                    ListItem(headlineContent = { Text("Données du réseau") }, supportingContent = { Text("${s.attribution}, licence ${s.license}") })
                }
            }
        }
        if (confirmErase) {
            AlertDialog(
                onDismissRequest = { confirmErase = false },
                title = { Text("Effacer tous les trajets ?") },
                confirmButton = { TextButton(onClick = { store.deleteAll(); confirmErase = false }) { Text("Effacer") } },
                dismissButton = { TextButton(onClick = { confirmErase = false }) { Text("Annuler") } },
            )
        }
    }
}

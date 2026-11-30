package dev.chevrier.terminus.recorder

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.chevrier.terminus.shared.MarkerKind
import dev.chevrier.terminus.shared.TransportMode
import kotlinx.coroutines.delay

private val MODES = listOf(TransportMode.METRO, TransportMode.TRAM, TransportMode.BUS, TransportMode.TRAIN)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecorderScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("recorder", 0) }
    var showGuide by rememberSaveable { mutableStateOf(!prefs.getBoolean("guideSeen", false)) }
    val s = RecorderState

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) s.start(context)
        else s.error = context.getString(R.string.recorder_error_location_denied)
    }
    fun start() {
        val wanted = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.launch(wanted.toTypedArray())
    }

    var pendingDelete by remember { mutableStateOf<java.io.File?>(null) }
    pendingDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.recorder_delete_title)) },
            text = { Text(stringResource(R.string.recorder_delete_message, folder.name)) },
            confirmButton = { TextButton(onClick = { s.delete(context, folder); pendingDelete = null }) { Text(stringResource(R.string.common_delete)) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    if (showGuide) {
        GuideScreen(onClose = {
            prefs.edit().putBoolean("guideSeen", true).apply()
            showGuide = false
        })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recorder_main_title)) },
                actions = { IconButton(onClick = { showGuide = true }) { Icon(Icons.Default.Info, contentDescription = stringResource(R.string.recorder_main_guide)) } },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    MODES.forEachIndexed { i, mode ->
                        SegmentedButton(
                            selected = s.mode == mode,
                            onClick = { if (!s.isRecording) s.mode = mode },
                            enabled = !s.isRecording,
                            shape = SegmentedButtonDefaults.itemShape(i, MODES.size),
                        ) { Text(stringResource(I18n.mode(mode.code))) }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = s.note,
                    onValueChange = { s.note = it },
                    enabled = !s.isRecording,
                    label = { Text(stringResource(R.string.recorder_main_trip)) },
                    placeholder = { Text(stringResource(placeholder(s.mode))) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Button(
                    onClick = { if (s.isRecording) s.stop(context) else start() },
                    colors = if (s.isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(if (s.isRecording) R.string.recorder_main_stop else R.string.recorder_main_start), fontWeight = FontWeight.Bold) }
            }
            if (s.isRecording) {
                item { Markers() }
                item { Live() }
            }
            s.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            item { Text(stringResource(R.string.recorder_sessions_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
            if (s.sessions.isEmpty()) item { Text(stringResource(R.string.recorder_sessions_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(s.sessions, key = { it.name }) { folder ->
                ListItem(
                    headlineContent = { Text(folder.name, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { Export.share(context, folder) }) { Icon(Icons.Default.Share, contentDescription = stringResource(R.string.common_export)) }
                            if (folder != s.session?.folder) {
                                IconButton(onClick = { pendingDelete = folder }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.common_delete)) }
                            }
                        }
                    },
                )
            }
        }
    }
}

private fun placeholder(mode: TransportMode) = when (mode) {
    TransportMode.TRAM -> R.string.recorder_placeholder_tram
    TransportMode.BUS -> R.string.recorder_placeholder_bus
    TransportMode.TRAIN -> R.string.recorder_placeholder_train
    else -> R.string.recorder_placeholder_metro
}

@Composable
private fun Markers() {
    val haptics = LocalHapticFeedback.current
    var choosingMode by remember { mutableStateOf(false) }
    if (choosingMode) {
        AlertDialog(
            onDismissRequest = { choosingMode = false },
            title = { Text(stringResource(R.string.recorder_markers_boarded_in)) },
            text = {
                Column {
                    MODES.forEach { mode ->
                        TextButton(onClick = {
                            RecorderState.mark(MarkerKind.MONTE, mode)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            choosingMode = false
                        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(I18n.mode(mode.code))) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosingMode = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.recorder_markers_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        listOf(listOf(MarkerKind.MONTE, MarkerKind.DESCENDU), listOf(MarkerKind.A_QUAI, MarkerKind.REPART)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { kind ->
                    Button(
                        onClick = {
                            // "Boarded" asks for the mode (metro then tram, etc.) to handle transfers.
                            if (kind == MarkerKind.MONTE) {
                                choosingMode = true
                            } else {
                                RecorderState.mark(kind)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 80.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(I18n.marker(kind.code)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(stringResource(I18n.markerHint(kind.code)), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        Text(stringResource(R.string.recorder_markers_footer, "i"), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Live() {
    val s = RecorderState
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val elapsed = (now - s.startMillis) / 1000
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.recorder_live_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        LiveRow(stringResource(R.string.recorder_live_duration), "%d:%02d".format(elapsed / 60, elapsed % 60))
        LiveRow(stringResource(R.string.recorder_live_gps_points), "${s.locationCount}")
        LiveRow(stringResource(R.string.recorder_live_accuracy), s.accuracy?.let { "± %.0f m".format(it) } ?: "-")
        LiveRow(stringResource(R.string.recorder_live_speed), s.speedKmh?.let { "%.0f km/h".format(it) } ?: "-")
        LiveRow(stringResource(R.string.recorder_markers_title), "${s.markerCount}")
    }
}

@Composable
private fun LiveRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

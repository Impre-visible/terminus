package dev.chevrier.terminus.recorder

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.chevrier.terminus.shared.MarkerKind

/** Guide shown on first launch and from the (i) button. Same content as on iPhone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(onClose: () -> Unit) {
    val markers = listOf(
        MarkerKind.MONTE to R.string.recorder_guide_when_monte,
        MarkerKind.A_QUAI to R.string.recorder_guide_when_a_quai,
        MarkerKind.REPART to R.string.recorder_guide_when_repart,
        MarkerKind.DESCENDU to R.string.recorder_guide_when_descendu,
    )
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recorder_guide_title)) },
                actions = { TextButton(onClick = onClose) { Text(stringResource(R.string.common_ok)) } },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item { Section(R.string.recorder_guide_purpose_title) }
            item { Para(R.string.recorder_guide_purpose_text) }
            item { Section(R.string.recorder_guide_before_title) }
            item { Para(R.string.recorder_guide_before_text) }
            item { Section(R.string.recorder_guide_during_title) }
            item { Para(R.string.recorder_guide_during_text) }
            item { Section(R.string.recorder_guide_markers_title) }
            markers.forEach { (kind, text) ->
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(I18n.marker(kind.code))) },
                        supportingContent = { Text(stringResource(text)) },
                    )
                }
            }
            item { Para(R.string.recorder_guide_transfer) }
            item { Section(R.string.recorder_guide_arrival_title) }
            item { Para(R.string.recorder_guide_arrival_text) }
        }
    }
}

@Composable
private fun Section(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp))

@Composable
private fun Para(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

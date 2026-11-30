package dev.chevrier.terminus.app

import dev.chevrier.terminus.R
import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource

/** Content shared by the one-time prompt and the Settings screen. */
@Composable
fun DonationContent(tipJar: TipJar) {
    val activity = LocalContext.current as? Activity
    LaunchedEffect(Unit) { tipJar.load() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.terminus_donation_headline), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.terminus_donation_body), style = MaterialTheme.typography.bodyMedium)
        when {
            tipJar.thanked -> Text(stringResource(R.string.terminus_donation_thanks), color = MaterialTheme.colorScheme.primary)
            tipJar.available -> tipJar.products.forEach { product ->
                ListItem(
                    modifier = Modifier.clickable(enabled = activity != null) { activity?.let { tipJar.buy(it, product) } },
                    headlineContent = { Text(product.name) },
                    trailingContent = { Text(product.oneTimePurchaseOfferDetails?.formattedPrice.orEmpty()) },
                )
            }
            tipJar.loaded -> Text(
                stringResource(R.string.terminus_donation_unavailable, "Play Store"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> CircularProgressIndicator(Modifier.padding(8.dp))
        }
    }
}

/** Prompt shown only once. */
@Composable
fun DonationDialog(tipJar: TipJar, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
        title = { Text(stringResource(R.string.terminus_donation_title)) },
        text = { DonationContent(tipJar) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(if (tipJar.thanked) R.string.common_ok else R.string.common_later)) } },
    )
}

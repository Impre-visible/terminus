package dev.chevrier.terminus.app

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

private const val PITCH =
    "Terminus est gratuit, sans publicité et open source. Si l'appli t'aide au quotidien, tu peux participer aux frais " +
        "(comptes développeur, mise à jour des données des réseaux). C'est facultatif et ça ne change rien à l'appli."

/** Contenu commun à l'invitation unique et à l'écran des Réglages. */
@Composable
fun DonationContent(tipJar: TipJar) {
    val activity = LocalContext.current as? Activity
    LaunchedEffect(Unit) { tipJar.load() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(PITCH, style = MaterialTheme.typography.bodyMedium)
        when {
            tipJar.thanked -> Text("Merci beaucoup pour ton soutien !", color = MaterialTheme.colorScheme.primary)
            tipJar.available -> tipJar.products.forEach { product ->
                ListItem(
                    modifier = Modifier.clickable(enabled = activity != null) { activity?.let { tipJar.buy(it, product) } },
                    headlineContent = { Text(product.name) },
                    trailingContent = { Text(product.oneTimePurchaseOfferDetails?.formattedPrice.orEmpty()) },
                )
            }
            tipJar.loaded -> Text(
                "Les dons seront possibles dans la version Play Store de Terminus.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> CircularProgressIndicator(Modifier.padding(8.dp))
        }
    }
}

/** Invitation affichée une seule fois. */
@Composable
fun DonationDialog(tipJar: TipJar, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
        title = { Text("Soutenir Terminus") },
        text = { DonationContent(tipJar) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (tipJar.thanked) "OK" else "Plus tard") } },
    )
}

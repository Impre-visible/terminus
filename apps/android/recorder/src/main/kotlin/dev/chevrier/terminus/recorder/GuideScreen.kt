package dev.chevrier.terminus.recorder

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
import androidx.compose.ui.unit.dp
import dev.chevrier.terminus.shared.MarkerKind

/** Guide affiché au premier lancement et depuis le bouton (i). Même contenu que sur iPhone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(onClose: () -> Unit) {
    val markers = listOf(
        MarkerKind.MONTE to "Dès que les portes se ferment et que tu es à bord. Recorder te demande dans quoi tu montes.",
        MarkerKind.A_QUAI to "À chaque station, quand le véhicule est complètement immobile.",
        MarkerKind.REPART to "Quand il se remet à rouler après l'arrêt.",
        MarkerKind.DESCENDU to "Une fois sur le quai ou le trottoir d'arrivée.",
    )
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Comment enregistrer") }, actions = { TextButton(onClick = onClose) { Text("OK") } })
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item { Section("À quoi ça sert") }
            item {
                Para(
                    "Tu fais tes trajets habituels avec le téléphone en poche. Recorder note le GPS, les mouvements, l'altitude et la batterie. " +
                        "Tes repères servent de « bonne réponse » pour apprendre à Terminus à reconnaître les arrêts, même sous terre sans GPS.",
                )
            }
            item { Section("Avant de partir") }
            item { Para("Choisis le mode (métro, tram, bus ou train), écris la ligne et la direction, puis touche Démarrer avant d'entrer dans la station ou de monter.") }
            item { Section("Pendant le trajet") }
            item { Para("Garde le téléphone en poche, écran verrouillé si tu veux. Quand tu peux, ouvre Recorder et touche le bon repère : une vibration confirme l'appui.") }
            item { Section("Les quatre repères") }
            markers.forEach { (kind, text) ->
                item { ListItem(headlineContent = { Text(kind.label) }, supportingContent = { Text(text) }) }
            }
            item { Para("Avec une correspondance, garde le même enregistrement : Descendu en sortant, puis Monté dans le véhicule suivant. Un repère en retard de quelques secondes reste utile ; si tu en rates un, touche-le dès que tu y penses.") }
            item { Section("À l'arrivée") }
            item { Para("Touche Arrêter une fois sorti, puis Exporter pour envoyer le zip. Objectif : environ 10 trajets par ligne et par sens, en heures creuses et de pointe.") }
        }
    }
}

@Composable
private fun Section(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp))

@Composable
private fun Para(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

package mg.madagestion.ui.license

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mg.madagestion.domain.license.LicenseStatus
import mg.madagestion.domain.license.LicenseText
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.navigation.Screen

/**
 * Bandeau d'avertissement au-dessus de l'écran : seulement quand il y a quelque chose à faire
 * (essai bientôt fini, clé bientôt expirée, lecture seule). Rien n'est affiché pour une licence en règle.
 */
@Composable
fun LicenseBanner(vm: AppViewModel) {
    val status by vm.licenseStatus.collectAsState()
    val (message, action) = when (val s = status) {
        is LicenseStatus.Trial -> if (s.daysLeft <= 7) "Essai gratuit : ${s.daysLeft} jour(s) restant(s)." to "Activer une clé" else return
        is LicenseStatus.Licensed -> {
            val left = s.daysLeft
            if (left != null && left <= 30) "Votre licence expire dans $left jour(s)." to "Renouveler" else return
        }
        is LicenseStatus.Grace -> "Licence expirée : encore ${s.daysLeft} jour(s) de tolérance avant la lecture seule." to "Renouveler"
        is LicenseStatus.TrialEnded -> "Essai terminé : lecture seule. Vos données restent consultables et exportables." to "Activer une clé"
        is LicenseStatus.Expired -> "Licence expirée : lecture seule. Vos données restent consultables et exportables." to "Renouveler"
    }
    val color = licenseColor(status)
    Row(
        Modifier.fillMaxWidth().background(color.copy(alpha = 0.12f)).padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        TextButton(onClick = { if (vm.nav.current != Screen.Licence) vm.nav.push(Screen.Licence) }) { Text(action, color = color) }
    }
}

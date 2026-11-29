package mg.madagestion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.SecondaryButton
import mg.madagestion.ui.theme.Canvas
import mg.madagestion.ui.theme.Danger
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal

/** Premier lancement : démarrer à vide, ou reprendre les données d'une sauvegarde (PC ou Android). */
@Composable
fun WelcomeScreen(message: String?, onNew: () -> Unit, onRestore: () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Teal, background = Canvas)) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Bienvenue dans MadaGestion", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy)
                Text(
                    "Vous utilisez déjà MadaGestion sur un autre appareil ? Reprenez vos données à partir d'une sauvegarde " +
                        "(fichier .db). Sinon, commencez avec une entreprise vide.",
                    color = Muted, fontSize = 14.sp
                )
                PrimaryButton("Restaurer une sauvegarde", onRestore, Modifier.fillMaxWidth())
                SecondaryButton("Commencer avec une nouvelle entreprise", onNew, Modifier.fillMaxWidth())
                if (message != null) Text(message, color = Danger, fontSize = 13.sp)
            }
        }
    }
}

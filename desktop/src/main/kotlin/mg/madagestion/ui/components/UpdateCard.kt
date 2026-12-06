package mg.madagestion.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.Desktop
import java.net.URI
import mg.madagestion.domain.update.UpdateInfo
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy

/** Annonce une nouvelle version et ouvre son téléchargement ; l'installation reste lancée par l'utilisateur. */
@Composable
fun UpdateCard(info: UpdateInfo, modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier) {
        Text("Nouvelle version ${info.version} disponible", fontWeight = FontWeight.Bold, color = Navy)
        if (info.notes.isNotBlank()) Text(info.notes.take(300), color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Télécharger la mise à jour", {
            runCatching {
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(info.downloadUrl))
            }
        })
        Text(
            "Fermez MadaGestion, lancez l'installateur téléchargé : il remplace l'ancienne version et conserve vos données. " +
                "Faites une sauvegarde avant si vous avez un doute.",
            color = Muted, fontSize = 11.sp
        )
    }
}

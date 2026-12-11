package mg.madagestion.ui.license

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import mg.madagestion.AppInfo
import mg.madagestion.domain.license.ActivationResult
import mg.madagestion.domain.license.LicenseManager
import mg.madagestion.domain.license.LicenseStatus
import mg.madagestion.domain.license.LicenseText
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.components.FormPage
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.SecondaryButton
import mg.madagestion.ui.components.SectionTitle
import mg.madagestion.ui.components.StatusPill
import mg.madagestion.ui.components.SurfaceCard
import mg.madagestion.ui.theme.Danger
import mg.madagestion.ui.theme.Good
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Warning

/** Couleur et libellé court d'un état de licence (écran, paramètres, bandeau). */
fun licenseColor(s: LicenseStatus) = when (s) {
    is LicenseStatus.Licensed -> { val left = s.daysLeft; if (left != null && left <= 30) Warning else Good }
    is LicenseStatus.Trial -> if (s.daysLeft <= 7) Warning else Navy
    is LicenseStatus.Grace -> Warning
    is LicenseStatus.TrialEnded, is LicenseStatus.Expired -> Danger
}

@Composable
fun LicenseScreen(vm: AppViewModel) {
    val status by vm.licenseStatus.collectAsState()
    val company by vm.company.collectAsState()
    val service = LicenseManager.service
    var keyText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    FormPage("Licence", { vm.nav.pop() }) {
        SurfaceCard {
            StatusPill(LicenseText.title(status), licenseColor(status))
            Spacer(Modifier.height(8.dp))
            val detail = when (status) {
                is LicenseStatus.TrialEnded, is LicenseStatus.Expired -> LicenseText.blocked(status)
                is LicenseStatus.Trial -> "Pendant l'essai, toutes les fonctions sont disponibles. À la fin, le logiciel passe en lecture seule : " +
                    "vos données restent consultables et exportables, mais plus aucune écriture n'est possible sans clé produit."
                is LicenseStatus.Grace -> "Votre clé a expiré : le logiciel reste utilisable encore quelques jours. Renouvelez votre clé pour éviter la lecture seule."
                is LicenseStatus.Licensed -> "Merci. Cette licence fonctionne sans connexion Internet."
            }
            Text(detail, color = Muted, fontSize = 13.sp)
        }

        service.storedKeyProblem?.let {
            Text("La clé enregistrée sur cet ordinateur est refusée : $it", color = Danger, fontSize = 13.sp)
        }
        if (!service.configured) {
            Text(
                "Cette version du logiciel ne contient pas la clé de vérification des licences : aucune clé ne peut être activée. " +
                    "Installez la dernière version.",
                color = Danger, fontSize = 13.sp
            )
        }

        SectionTitle("Pour obtenir une clé")
        SurfaceCard {
            Text(
                "Selon la formule choisie à l'achat, la clé est liée soit à cet ordinateur, soit à votre entreprise (son NIF). " +
                    "Communiquez ce qui vous est demandé.",
                color = Muted, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("Code de cet ordinateur", color = Muted, fontSize = 11.sp)
            Text(service.machineCode, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Navy)
            Text(
                "Une clé liée à l'ordinateur ne fonctionne que sur celui-ci : si vous changez d'ordinateur, demandez une nouvelle clé avec le nouveau code.",
                color = Muted, fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("NIF de l'entreprise", color = Muted, fontSize = 11.sp)
            val nif = company?.nif.orEmpty().trim()
            Text(
                if (nif.isEmpty()) "Non renseigné : à saisir dans Paramètres > Entreprise" else nif,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                color = if (nif.isEmpty()) Warning else Navy
            )
            Text(
                "Une clé liée au NIF fonctionne sur tous les ordinateurs de l'entreprise, mais seulement tant que le NIF enregistré reste le même.",
                color = Muted, fontSize = 11.sp
            )
            if (AppInfo.LICENSE_CONTACT.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(AppInfo.LICENSE_CONTACT, color = Navy, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Copier le code de l'ordinateur", {
                runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(service.machineCode), null) }
                vm.toast("Code copié.")
            })
        }

        SectionTitle("Activer une clé produit")
        OutlinedTextField(
            value = keyText,
            onValueChange = { keyText = it; error = null },
            label = { Text("Clé produit") },
            placeholder = { Text("Collez ici la clé reçue") },
            minLines = 3,
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
            isError = error != null,
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it, color = Danger, fontSize = 13.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Activer", {
                when (val r = vm.activateLicense(keyText)) {
                    is ActivationResult.Success -> {
                        keyText = ""
                        error = null
                        vm.toast("Licence activée : ${LicenseText.title(r.status)}.")
                    }
                    is ActivationResult.Failure -> error = r.message
                }
            }, enabled = keyText.isNotBlank())
        }
    }
}

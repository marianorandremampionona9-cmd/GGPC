package mg.madagestion.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Properties
import mg.madagestion.data.AppDatabase

/**
 * Préférences d'affichage du logiciel (taille de l'interface). Enregistrées dans un petit fichier à côté de la base,
 * mais jamais dans la base : elles n'ont aucun lien avec la comptabilité.
 */
object UiPrefs {
    private val steps = listOf(0.8f, 0.9f, 1.0f, 1.1f, 1.2f, 1.3f, 1.5f, 1.75f, 2.0f)

    /** Densité de l'écran fournie par Windows (100 % = 1, 150 % = 1,5), mise à jour par l'interface. */
    var baseDensity: Float = 1f

    /** null = automatique selon l'écran. */
    var zoom: Float? by mutableStateOf(load())
        private set

    private val file: File get() = File(AppDatabase.dataDir(), "interface.properties")

    private fun load(): Float? = runCatching {
        val p = Properties()
        file.inputStream().use { p.load(it) }
        p.getProperty("zoom")?.toFloatOrNull()?.coerceIn(0.5f, 3f)
    }.getOrNull()

    private fun save() {
        runCatching {
            val p = Properties()
            zoom?.let { p.setProperty("zoom", it.toString()) }
            file.outputStream().use { p.store(it, "MadaGestion : affichage") }
        }
    }

    /** Sur un écran Full HD à 100 %, l'interface est agrandie ; sur un écran déjà mis à l'échelle par Windows, on y touche peu. */
    fun autoZoom(density: Float): Float = when {
        density >= 1.5f -> 1.0f
        density >= 1.25f -> 1.05f
        else -> 1.15f
    }

    fun effective(density: Float): Float = zoom ?: autoZoom(density)

    fun bigger() {
        val current = effective(baseDensity)
        zoom = steps.firstOrNull { it > current + 0.01f } ?: steps.last()
        save()
    }

    fun smaller() {
        val current = effective(baseDensity)
        zoom = steps.lastOrNull { it < current - 0.01f } ?: steps.first()
        save()
    }

    fun auto() {
        zoom = null
        save()
    }
}

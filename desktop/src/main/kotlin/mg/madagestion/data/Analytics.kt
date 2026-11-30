package mg.madagestion.data

import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Properties
import java.util.UUID
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Statistiques d'usage anonymes (Google Analytics, Measurement Protocol), comme sur Android.
 * Envoyé : l'ouverture du logiciel, sa version et le système. JAMAIS de donnée comptable (montant, client, article…).
 * Désactivable dans Paramètres. Sans clé d'API (build local), rien n'est envoyé. Aucune erreur réseau ne gêne le logiciel.
 */
object Analytics {
    private val file: File get() = File(AppDatabase.dataDir(), "analytics.properties")

    private val config: Properties? = runCatching {
        Analytics::class.java.getResourceAsStream("/analytics.properties")?.use { Properties().apply { load(it) } }
    }.getOrNull()

    private val props: Properties = Properties().also { p -> runCatching { file.inputStream().use { p.load(it) } } }

    /** Activé par défaut ; l'utilisateur peut le couper dans Paramètres. */
    var enabled: Boolean by mutableStateOf(props.getProperty("enabled") != "false")
        private set

    val available: Boolean get() = !config?.getProperty("apiSecret").isNullOrBlank() && !config?.getProperty("measurementId").isNullOrBlank()

    private fun save() {
        runCatching { file.outputStream().use { props.store(it, "MadaGestion : statistiques d'usage") } }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        props.setProperty("enabled", value.toString())
        save()
    }

    /** Identifiant aléatoire de cette installation (sans lien avec la personne ni avec l'entreprise). */
    private fun clientId(): String {
        props.getProperty("clientId")?.let { return it }
        val id = UUID.randomUUID().toString()
        props.setProperty("clientId", id)
        save()
        return id
    }

    fun appOpen(version: String) {
        if (!enabled || !available) return
        val cfg = config ?: return
        Thread {
            runCatching {
                val body = """{"client_id":"${clientId()}","events":[{"name":"app_open","params":{"app_version":"$version","platform":"windows","engagement_time_msec":"100"}}]}"""
                val uri = URI.create(
                    "https://www.google-analytics.com/mp/collect?measurement_id=${cfg.getProperty("measurementId")}&api_secret=${cfg.getProperty("apiSecret")}"
                )
                val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build()
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build().send(request, HttpResponse.BodyHandlers.discarding())
            }
        }.apply { isDaemon = true }.start()
    }
}

package mg.madagestion.domain.update

import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Properties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mg.madagestion.AppInfo
import mg.madagestion.data.AppDatabase
import org.json.JSONObject

/** Une version plus récente que celle installée. */
data class UpdateInfo(val version: String, val notes: String, val downloadUrl: String)

/** Comparaison de numéros de version. Accepte « 1.9.2 », « v1.9.2 » et « desktop-v1.9.2 ». */
object Versions {
    private val number = Regex("""\d+(?:\.\d+)+""")

    /** Extrait « 1.9.2 » d'un nom de tag, ou null s'il n'y a pas de numéro. */
    fun extract(tag: String): String? = number.find(tag)?.value

    fun parse(v: String): List<Int> = (extract(v) ?: v).split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    fun isNewer(remote: String, local: String): Boolean {
        val r = parse(remote)
        val l = parse(local)
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}

/**
 * Cherche la dernière Release publique du dépôt GitHub de la version Windows.
 * Ne télécharge ni n'installe rien : l'utilisateur est dirigé vers l'installateur, qu'il lance lui-même
 * (l'installateur remplace l'ancienne version et conserve les données).
 * Seule information échangée : une requête HTTPS vers api.github.com.
 */
object UpdateChecker {
    private const val REPO = "marianorandremampionona9-cmd/GGPC"
    private const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"
    private const val TRUSTED_PREFIX = "https://github.com/$REPO/"
    private const val CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000

    private val file: File get() = File(AppDatabase.dataDir(), "updates.properties")

    private fun load(): Properties = Properties().also { p ->
        runCatching { file.reader(Charsets.UTF_8).use { p.load(it) } }
    }

    private fun save(info: UpdateInfo?) {
        val p = Properties()
        p.setProperty("lastCheck", System.currentTimeMillis().toString())
        if (info != null) {
            p.setProperty("version", info.version)
            p.setProperty("notes", info.notes)
            p.setProperty("url", info.downloadUrl)
        }
        runCatching { file.writer(Charsets.UTF_8).use { p.store(it, "MadaGestion : mises à jour") } }
    }

    /** Dernière version trouvée lors d'une vérification précédente, si elle est encore plus récente que celle installée. */
    fun cached(): UpdateInfo? {
        val p = load()
        val v = p.getProperty("version") ?: return null
        val url = p.getProperty("url") ?: return null
        if (!Versions.isNewer(v, AppInfo.VERSION)) return null
        return UpdateInfo(v, p.getProperty("notes", ""), url)
    }

    /** Vérification automatique : au plus toutes les 12 heures. */
    fun isDue(): Boolean {
        val last = load().getProperty("lastCheck")?.toLongOrNull() ?: 0L
        return System.currentTimeMillis() - last > CHECK_INTERVAL_MS
    }

    /** @return la mise à jour disponible, ou null si le logiciel est à jour. @throws IOException si la vérification échoue. */
    suspend fun fetch(): UpdateInfo? = withContext(Dispatchers.IO) {
        val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
        val request = HttpRequest.newBuilder(URI.create(LATEST_URL)).timeout(Duration.ofSeconds(15))
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MadaGestion-Windows")
            .GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
        val code = response.statusCode()
        if (code == 404) { // aucune Release publiée pour l'instant
            save(null)
            return@withContext null
        }
        if (code !in 200..299) throw IOException("HTTP $code")

        val json = JSONObject(response.body())
        val version = Versions.extract(json.optString("tag_name", ""))
        if (version == null || !Versions.isNewer(version, AppInfo.VERSION)) {
            save(null)
            return@withContext null
        }
        // On propose l'installateur (.exe, sinon .msi), jamais la version portable (.zip).
        var exe = ""
        var msi = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "").lowercase()
                val url = a.optString("browser_download_url", "")
                if (name.endsWith(".exe") && exe.isEmpty()) exe = url
                if (name.endsWith(".msi") && msi.isEmpty()) msi = url
            }
        }
        val url = exe.ifEmpty { msi }.ifEmpty { json.optString("html_url", "") }
        // On n'ouvre que des adresses du dépôt MadaGestion.
        if (!url.startsWith(TRUSTED_PREFIX)) {
            save(null)
            return@withContext null
        }
        val info = UpdateInfo(version, json.optString("body", "").trim(), url)
        save(info)
        info
    }
}

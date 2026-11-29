package mg.madagestion.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Contrôle et installation d'une sauvegarde (fichier .db créé par « Sauvegarder la base de données »,
 * sur Windows comme sur Android : le schéma est le même).
 */
object BackupService {

    /** Version du schéma lue par cette application (voir @Database dans AppDatabase). */
    const val SUPPORTED_VERSION = 2

    private val REQUIRED_TABLES = listOf("companies", "accounts", "journals", "journal_entries", "entry_lines", "invoices", "payments")

    /**
     * Vérifie qu'un fichier est une sauvegarde MadaGestion utilisable.
     * Travaille sur une copie temporaire : le fichier choisi n'est jamais modifié.
     * @return null si tout est correct, sinon un message à afficher à l'utilisateur.
     */
    fun check(source: File): String? {
        if (!source.isFile) return "Fichier introuvable."
        val temp = Files.createTempFile("madagestion-controle", ".db").toFile()
        try {
            source.copyTo(temp, overwrite = true)
            val connection = BundledSQLiteDriver().open(temp.absolutePath)
            try {
                val version = connection.prepare("PRAGMA user_version").use { it.step(); it.getLong(0).toInt() }
                val inList = REQUIRED_TABLES.joinToString(",") { "'$it'" }
                val tables = connection.prepare(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name IN ($inList)"
                ).use { it.step(); it.getLong(0).toInt() }
                if (tables < REQUIRED_TABLES.size) return "Ce fichier n'est pas une sauvegarde MadaGestion."
                if (version > SUPPORTED_VERSION) {
                    return "Cette sauvegarde vient d'une version plus récente de MadaGestion (base v$version). Mettez l'application à jour."
                }
                if (version < SUPPORTED_VERSION) {
                    return "Cette sauvegarde vient d'une ancienne version de MadaGestion (base v$version). " +
                        "Ouvrez-la d'abord dans MadaGestion Android 0.4.0 ou plus récent, puis refaites une sauvegarde."
                }
                val quick = connection.prepare("PRAGMA quick_check").use { it.step(); it.getText(0) }
                if (quick != "ok") return "Ce fichier de sauvegarde est endommagé ($quick)."
            } finally {
                connection.close()
            }
            return null
        } catch (e: Exception) {
            return "Ce fichier n'est pas une base MadaGestion lisible."
        } finally {
            temp.delete()
            File(temp.path + "-wal").delete()
            File(temp.path + "-shm").delete()
        }
    }

    /** Copie la sauvegarde à côté de la base, sans toucher à celle-ci. */
    fun stage(source: File, target: File = AppDatabase.defaultFile()): File {
        val staged = File(target.parentFile, target.name + ".restauration.tmp")
        source.copyTo(staged, overwrite = true)
        return staged
    }

    /** Remplace la base par le fichier préparé. La base ne doit pas être ouverte. */
    fun install(staged: File, target: File = AppDatabase.defaultFile()) {
        File(target.path + "-wal").delete()
        File(target.path + "-shm").delete()
        Files.move(staged.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

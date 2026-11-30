package mg.madagestion.data

import java.io.File
import java.time.LocalDateTime

/** Journal technique minimal (%APPDATA%\MadaGestion\startup.log) pour comprendre un problème de démarrage. */
object StartupLog {
    private fun file() = File(AppDatabase.dataDir(), "startup.log")

    fun write(message: String, error: Throwable? = null) {
        runCatching {
            val f = file()
            if (f.exists() && f.length() > 200_000) f.writeText("")
            f.appendText("${LocalDateTime.now()} $message\n")
            if (error != null) f.appendText(error.stackTraceToString() + "\n")
        }
    }

    /** Toute erreur non rattrapée (y compris NoClassDefFoundError d'un module manquant) est notée. */
    fun installHandler() {
        Thread.setDefaultUncaughtExceptionHandler { t, e -> write("Erreur non rattrapée (${t.name})", e) }
    }
}

package mg.madagestion.domain.license

import java.util.concurrent.TimeUnit
import mg.madagestion.data.AppDatabase
import mg.madagestion.data.WriteGuard

/** Point d'accès unique à la licence dans l'application. */
object LicenseManager {
    val service: LicenseService by lazy {
        LicenseService(
            dir = AppDatabase.dataDir(),
            rawMachineId = rawMachineId(),
            publicKey = LicenseCodec.publicKeyFromBase64(LICENSE_PUBLIC_KEY_B64)
        )
    }

    /** À appeler au démarrage : toute écriture dans la base passe alors par le contrôle de licence. */
    fun install() {
        WriteGuard.check = { service.checkWritable() }
    }

    /** Identifiant stable de l'ordinateur : MachineGuid de Windows, sinon nom de la machine et de la session. */
    private fun rawMachineId(): String {
        windowsMachineGuid()?.let { return it }
        val host = System.getenv("COMPUTERNAME") ?: System.getenv("HOSTNAME") ?: "inconnu"
        return "fallback|$host|${System.getProperty("user.name")}|${System.getProperty("os.name")}"
    }

    private fun windowsMachineGuid(): String? {
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) return null
        return runCatching {
            val process = ProcessBuilder("reg", "query", "HKLM\\SOFTWARE\\Microsoft\\Cryptography", "/v", "MachineGuid")
                .redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            if (!process.waitFor(5, TimeUnit.SECONDS)) { process.destroyForcibly(); return null }
            output.lineSequence().firstOrNull { it.contains("MachineGuid") }
                ?.trim()?.split(Regex("\\s+"))?.lastOrNull()
                ?.takeIf { it.length >= 16 }
        }.getOrNull()
    }
}

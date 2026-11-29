package mg.madagestion.ui

import kotlin.system.exitProcess

object AppRestart {
    /** Relance le logiciel installé (MadaGestion.exe) puis ferme celui-ci. Hors installation : ferme simplement. */
    fun relaunchAndExit() {
        val command = ProcessHandle.current().info().command().orElse(null)
        if (command != null && command.endsWith("MadaGestion.exe", ignoreCase = true)) {
            runCatching { ProcessBuilder(command).start() }
        }
        exitProcess(0)
    }
}

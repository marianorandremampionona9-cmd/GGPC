package mg.madagestion.data

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import mg.madagestion.domain.accounting.Accounting
import mg.madagestion.domain.accounting.Bootstrap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupServiceTest {

    @Test
    fun sauvegardeEtRestaurationDeBoutEnBout() = runBlocking {
        val dir = Files.createTempDirectory("madagestion-backup").toFile()
        try {
            // Base d'origine avec une entreprise renommée
            val source = AppDatabase.open(File(dir, "origine.db"))
            Bootstrap(source, Accounting(source)).ensure()
            val company = source.companyDao().firstOnce()!!
            source.companyDao().update(company.copy(name = "Société du téléphone"))
            val backup = File(dir, "sauvegarde.db")
            source.backupTo(backup)
            source.close()

            // La sauvegarde est reconnue ; un fichier quelconque est refusé
            assertNull(BackupService.check(backup))
            val notDb = File(dir, "intrus.db").also { it.writeText("ceci n'est pas une base") }
            assertNotNull(BackupService.check(notDb))
            assertNotNull(BackupService.check(File(dir, "absent.db")))

            // Installation à la place d'une autre base, puis réouverture
            val target = File(dir, "cible.db")
            BackupService.install(BackupService.stage(backup, target), target)
            val restored = AppDatabase.open(target)
            assertEquals("Société du téléphone", restored.companyDao().firstOnce()!!.name)
            assertEquals(company.id, restored.companyDao().firstOnce()!!.id)
            restored.close()
        } finally {
            dir.deleteRecursively()
        }
    }
}

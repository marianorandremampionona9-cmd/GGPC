package mg.madagestion.data

import java.io.File
import java.math.BigDecimal
import java.nio.file.Files
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import mg.madagestion.core.BusinessException
import mg.madagestion.data.model.JournalType
import mg.madagestion.domain.accounting.Accounting
import mg.madagestion.domain.accounting.Bootstrap
import mg.madagestion.domain.accounting.LineInput
import mg.madagestion.domain.accounting.MappingKey
import mg.madagestion.domain.control.Controls
import mg.madagestion.domain.report.Reports
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Vérifie sur une vraie base SQLite que le socle bureau fonctionne :
 * création de la base, plan comptable, écriture comptable, transaction annulée, rapports, contrôles, sauvegarde.
 */
class DatabaseSmokeTest {

    @Test
    fun socleBureauDeBoutEnBout() = runBlocking {
        val dir = Files.createTempDirectory("madagestion-test").toFile()
        val db = AppDatabase.open(File(dir, "test.db"))
        try {
            val accounting = Accounting(db)

            // Première utilisation puis relance : la base ne doit être créée qu'une fois
            Bootstrap(db, accounting).ensure()
            Bootstrap(db, accounting).ensure()
            val company = db.companyDao().firstOnce()
            assertNotNull(company)
            val c = company!!.id
            assertTrue(db.accountDao().list(c).isNotEmpty())
            assertTrue(db.journalDao().list(c).isNotEmpty())

            // Écriture validée équilibrée
            val accounts = db.accountDao().list(c)
            val cash = accounting.mappingId(c, MappingKey.CASH)
            val capital = accounts.first { it.code == "101" }.id
            val journal = accounting.journalOfType(c, JournalType.MISC)
            val amount = BigDecimal("125000")
            accounting.post(
                c, journal.id, LocalDate.now(), "TEST-1", "Apport en capital",
                listOf(LineInput(cash, debit = amount), LineInput(capital, credit = amount)),
                null, null
            )
            val reports = Reports(db, accounting)
            val rows = reports.trialBalance(c, null, null)
            assertEquals(2, rows.size)
            assertEquals(0, rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.net) }.compareTo(BigDecimal.ZERO))

            // Une écriture déséquilibrée est refusée et ne laisse rien derrière elle
            try {
                accounting.post(
                    c, journal.id, LocalDate.now(), "TEST-2", "Déséquilibrée",
                    listOf(LineInput(cash, debit = amount), LineInput(capital, credit = BigDecimal("1"))),
                    null, null
                )
                fail("Une écriture déséquilibrée aurait dû être refusée")
            } catch (_: BusinessException) {
            }
            assertEquals(1, db.entryDao().listAll(c).size)

            // Transaction : tout est annulé si une erreur survient au milieu
            try {
                db.withTransaction {
                    db.companyDao().update(company.copy(name = "Nom provisoire"))
                    throw BusinessException("Annulation voulue")
                }
                fail("L'exception aurait dû traverser la transaction")
            } catch (_: BusinessException) {
            }
            assertEquals(company.name, db.companyDao().firstOnce()!!.name)

            // Transactions imbriquées (les services s'appellent entre eux)
            db.withTransaction {
                db.withTransaction { db.companyDao().update(company.copy(name = "Société Test")) }
            }
            assertEquals("Société Test", db.companyDao().firstOnce()!!.name)

            // Tableau de bord et contrôles d'intégrité
            val stats = reports.dashboard(c, LocalDate.now().year)
            assertEquals(0, stats.treasury.compareTo(amount))
            val controls = Controls(db, accounting).runAll(c)
            assertTrue(controls.isNotEmpty())

            // Sauvegarde : le fichier copié est une base lisible
            val copy = File(dir, "copie.db")
            db.backupTo(copy)
            assertTrue(copy.length() > 0)
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }
}

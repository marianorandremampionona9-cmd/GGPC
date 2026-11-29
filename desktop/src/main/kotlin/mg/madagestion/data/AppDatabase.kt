package mg.madagestion.data

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import kotlinx.coroutines.Dispatchers
import mg.madagestion.data.dao.AccountDao
import mg.madagestion.data.dao.AllocationDao
import mg.madagestion.data.dao.AuditDao
import mg.madagestion.data.dao.CompanyDao
import mg.madagestion.data.dao.EntryDao
import mg.madagestion.data.dao.InvoiceDao
import mg.madagestion.data.dao.JournalDao
import mg.madagestion.data.dao.MappingDao
import mg.madagestion.data.dao.PaymentDao
import mg.madagestion.data.dao.PeriodDao
import mg.madagestion.data.dao.ProductDao
import mg.madagestion.data.dao.SequenceDao
import mg.madagestion.data.dao.StockDao
import mg.madagestion.data.dao.ThirdPartyDao
import mg.madagestion.data.model.Account
import mg.madagestion.data.model.AccountMapping
import mg.madagestion.data.model.Allocation
import mg.madagestion.data.model.AuditLog
import mg.madagestion.data.model.Company
import mg.madagestion.data.model.EntryLine
import mg.madagestion.data.model.Invoice
import mg.madagestion.data.model.InvoiceLine
import mg.madagestion.data.model.Journal
import mg.madagestion.data.model.JournalEntry
import mg.madagestion.data.model.Payment
import mg.madagestion.data.model.Period
import mg.madagestion.data.model.Product
import mg.madagestion.data.model.Sequence
import mg.madagestion.data.model.StockMovement
import mg.madagestion.data.model.ThirdParty

/**
 * Même schéma que la version Android 0.4.0 (version 2) : les tables et les requêtes sont identiques.
 * La base de bureau démarre directement à la version 2, donc sans migration.
 */
@Database(
    entities = [
        Company::class, Account::class, AccountMapping::class, Journal::class, Period::class,
        JournalEntry::class, EntryLine::class, ThirdParty::class, Product::class, StockMovement::class,
        Invoice::class, InvoiceLine::class, Payment::class, Allocation::class, Sequence::class, AuditLog::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun companyDao(): CompanyDao
    abstract fun accountDao(): AccountDao
    abstract fun mappingDao(): MappingDao
    abstract fun journalDao(): JournalDao
    abstract fun periodDao(): PeriodDao
    abstract fun entryDao(): EntryDao
    abstract fun thirdPartyDao(): ThirdPartyDao
    abstract fun productDao(): ProductDao
    abstract fun stockDao(): StockDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun paymentDao(): PaymentDao
    abstract fun allocationDao(): AllocationDao
    abstract fun sequenceDao(): SequenceDao
    abstract fun auditDao(): AuditDao

    /** Copie cohérente de toute la base dans [target] (écrase le fichier s'il existe). */
    suspend fun backupTo(target: File) {
        if (target.exists() && !target.delete()) error("Impossible de remplacer ${target.name}.")
        val escaped = target.absolutePath.replace("'", "''")
        useWriterConnection { connection ->
            connection.usePrepared("VACUUM INTO '$escaped'") { it.step() }
        }
    }

    companion object {
        const val NAME = "madagestion.db"

        /** Dossier des données : %APPDATA%\MadaGestion (conservé lors des mises à jour du logiciel). */
        fun dataDir(): File {
            val base = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
                ?: (System.getProperty("user.home") + File.separator + ".config")
            return File(base, "MadaGestion").also { it.mkdirs() }
        }

        fun defaultFile(): File = File(dataDir(), NAME)

        fun open(file: File = defaultFile()): AppDatabase =
            Room.databaseBuilder<AppDatabase>(name = file.absolutePath)
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
    }
}

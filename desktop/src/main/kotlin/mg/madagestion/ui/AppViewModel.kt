package mg.madagestion.ui

import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import mg.madagestion.data.BackupService
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mg.madagestion.core.BusinessException
import mg.madagestion.data.AppDatabase
import mg.madagestion.data.model.Account
import mg.madagestion.data.model.AccountMapping
import mg.madagestion.data.model.Allocation
import mg.madagestion.data.model.AuditLog
import mg.madagestion.data.model.Company
import mg.madagestion.data.model.Invoice
import mg.madagestion.data.model.Journal
import mg.madagestion.data.model.JournalEntry
import mg.madagestion.data.model.Payment
import mg.madagestion.data.model.Period
import mg.madagestion.data.model.Product
import mg.madagestion.data.model.StockMovement
import mg.madagestion.data.model.ThirdParty
import mg.madagestion.domain.accounting.Accounting
import mg.madagestion.domain.closing.ClosingService
import mg.madagestion.domain.closing.RegularizationService
import mg.madagestion.domain.stock.InventoryService
import mg.madagestion.domain.accounting.Bootstrap
import mg.madagestion.domain.accounting.MappingKey
import mg.madagestion.domain.accounting.OpeningBalanceService
import mg.madagestion.domain.control.Controls
import mg.madagestion.domain.invoicing.InvoiceService
import mg.madagestion.domain.party.PartyAccountService
import mg.madagestion.domain.party.PartyOperationService
import mg.madagestion.domain.payment.PaymentService
import mg.madagestion.domain.report.FinancialWorkbook
import mg.madagestion.domain.report.Reports
import mg.madagestion.domain.stock.StockService
import mg.madagestion.domain.license.ActivationResult
import mg.madagestion.domain.license.LicenseManager
import mg.madagestion.domain.license.LicenseStatus
import mg.madagestion.domain.update.UpdateChecker
import mg.madagestion.domain.update.UpdateInfo
import mg.madagestion.ui.navigation.Navigator

/**
 * Point d'accès unique de l'interface : expose les flux de données de l'entreprise
 * et exécute les actions métier en affichant leurs erreurs sous forme de message.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(val db: AppDatabase) {

    /** Portée des tâches de l'interface : s'arrête à la fermeture de la fenêtre. */
    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val accounting = Accounting(db)
    val stock = StockService(db, accounting)
    val paymentService = PaymentService(db, accounting)
    val invoiceService = InvoiceService(db, accounting, stock, paymentService)
    val partyOperations = PartyOperationService(db, accounting)
    val partyAccounts = PartyAccountService(db, accounting)
    val openingBalance = OpeningBalanceService(db, accounting, stock)
    val reports = Reports(db, accounting)
    val inventory = InventoryService(db, accounting, stock)
    val closing = ClosingService(db, accounting)
    val regularization = RegularizationService(db, accounting)
    val financialWorkbook = FinancialWorkbook(db, reports, partyAccounts)
    val controls = Controls(db, accounting)

    /** Messages (succès ou erreur) affichés dans la barre d'information. */
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** Affiche un message dans la barre d'information (affichage seulement). */
    fun toast(text: String) { messages.tryEmit(text) }

    /** État de la licence : essai, clé active, ou lecture seule. */
    val licenseStatus = kotlinx.coroutines.flow.MutableStateFlow<LicenseStatus>(LicenseManager.service.status)

    /** Recalcule l'état (changement de jour, essai ou clé arrivant à échéance). */
    fun refreshLicense() {
        LicenseManager.service.refresh()
        licenseStatus.value = LicenseManager.service.status
    }

    /** Active une clé produit saisie par l'utilisateur. */
    fun activateLicense(text: String): ActivationResult {
        val result = LicenseManager.service.activate(text)
        licenseStatus.value = LicenseManager.service.status
        return result
    }

    /** Version plus récente disponible sur GitHub, ou null. */
    val updateInfo = kotlinx.coroutines.flow.MutableStateFlow<UpdateInfo?>(UpdateChecker.cached())

    /** Vérifie les mises à jour : automatiquement au plus toutes les 12 h, ou à la demande ([manual]). */
    fun checkForUpdate(manual: Boolean) {
        if (!manual && !UpdateChecker.isDue()) return
        viewModelScope.launch {
            try {
                val info = UpdateChecker.fetch()
                updateInfo.value = info
                if (manual) messages.emit(if (info == null) "Vous avez déjà la dernière version." else "Version ${info.version} disponible.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (manual) messages.emit("Impossible de vérifier les mises à jour. Vérifiez votre connexion Internet.")
            }
        }
    }

    /** Pile de navigation. */
    val nav = Navigator()

    val company: StateFlow<Company?> =
        db.companyDao().first().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // Une clé produit peut être liée au NIF de l'entreprise : on le transmet à la licence dès qu'il est connu ou modifié.
        viewModelScope.launch {
            company.filterNotNull().map { it.nif }.distinctUntilChanged().collect { nif ->
                LicenseManager.service.setCompanyNif(nif)
                licenseStatus.value = LicenseManager.service.status
            }
        }
    }

    private val companyIds: Flow<String> = company.filterNotNull().map { it.id }.distinctUntilChanged()

    private fun <T> perCompany(f: (String) -> Flow<List<T>>): StateFlow<List<T>> =
        companyIds.flatMapLatest(f).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accounts: StateFlow<List<Account>> = perCompany { db.accountDao().observe(it) }
    val mappings: StateFlow<List<AccountMapping>> = perCompany { db.mappingDao().observe(it) }
    val journals: StateFlow<List<Journal>> = perCompany { db.journalDao().observe(it) }
    val periods: StateFlow<List<Period>> = perCompany { db.periodDao().observe(it) }
    val entries: StateFlow<List<JournalEntry>> = perCompany { db.entryDao().observeAll(it) }
    val thirdParties: StateFlow<List<ThirdParty>> = perCompany { db.thirdPartyDao().observe(it) }
    val products: StateFlow<List<Product>> = perCompany { db.productDao().observe(it) }
    val movements: StateFlow<List<StockMovement>> = perCompany { db.stockDao().observe(it) }
    val invoices: StateFlow<List<Invoice>> = perCompany { db.invoiceDao().observe(it) }
    val payments: StateFlow<List<Payment>> = perCompany { db.paymentDao().observe(it) }
    val allocations: StateFlow<List<Allocation>> = perCompany { db.allocationDao().observe(it) }
    val audit: StateFlow<List<AuditLog>> = perCompany { db.auditDao().observeRecent(it) }

    init {
        viewModelScope.launch {
            try {
                Bootstrap(db, accounting).ensure()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mg.madagestion.data.StartupLog.write("Initialisation impossible", e)
                messages.emit("Initialisation impossible : ${e.message}")
            } catch (e: Error) {
                mg.madagestion.data.StartupLog.write("Initialisation impossible (erreur grave)", e)
                messages.emit("Initialisation impossible : ${e.javaClass.simpleName} ${e.message ?: ""}")
            }
        }
    }

    fun requireCompany(): String =
        company.value?.id ?: throw BusinessException("L'entreprise n'est pas encore initialisée.")

    /**
     * Exécute une action métier. Une [BusinessException] devient un message clair ;
     * toute autre erreur est signalée sans faire planter l'application.
     */
    fun <T> act(okMessage: String? = null, onDone: (T) -> Unit = {}, block: suspend () -> T) {
        viewModelScope.launch {
            try {
                val result = block()
                okMessage?.let { messages.emit(it) }
                onDone(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: BusinessException) {
                messages.emit(e.message ?: "Opération refusée.")
            } catch (e: Exception) {
                messages.emit("Erreur : ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    /** Lecture sécurisée pour l'affichage : une erreur devient un message, jamais un plantage. */
    suspend fun <T> safely(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            messages.emit(e.message ?: "Erreur : ${e.javaClass.simpleName}")
            null
        }

    /** Solde débiteur (+) ou créditeur (−) du compte associé à un rôle comptable. */
    suspend fun netOf(key: MappingKey): BigDecimal {
        val c = company.value?.id ?: return BigDecimal.ZERO
        val accountId = accounting.mappingIdOrNull(c, key) ?: return BigDecimal.ZERO
        return accounting.accountNet(c, accountId)
    }

    /** Génère le classeur Excel des rapports financiers et l'écrit dans le fichier choisi par l'utilisateur. */
    suspend fun exportFinancialWorkbook(file: File, companyId: String, from: LocalDate, to: LocalDate) {
        val content = withContext(Dispatchers.Default) { financialWorkbook.build(companyId, from, to) }
        withContext(Dispatchers.IO) { file.writeBytes(content) }
    }

    /** Copie la base de données dans le fichier choisi par l'utilisateur. */
    suspend fun backupTo(file: File) {
        withContext(Dispatchers.IO) { db.backupTo(file) }
    }

    private val restoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Remplace toutes les données par celles d'une sauvegarde.
     * Une copie de sécurité des données actuelles est enregistrée avant (dossier Sauvegardes).
     * [onResult] reçoit un message d'erreur (rien n'a changé), ou null si c'est réussi :
     * l'application doit alors être relancée (voir AppRestart).
     */
    fun restore(source: File, onResult: (String?) -> Unit) {
        restoreScope.launch {
            val error = try {
                restoreNow(source)
            } catch (e: Exception) {
                "Restauration impossible : ${e.message ?: e.javaClass.simpleName}"
            }
            withContext(Dispatchers.Main) { onResult(error) }
        }
    }

    private suspend fun restoreNow(source: File): String? {
        BackupService.check(source)?.let { return it }
        val staged = BackupService.stage(source)
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val safetyDir = File(AppDatabase.dataDir(), "Sauvegardes").also { it.mkdirs() }
        db.backupTo(File(safetyDir, "avant-restauration-$stamp.db"))
        // Point de non-retour : l'interface cesse d'écouter la base, qui est fermée puis remplacée.
        viewModelScope.cancel()
        db.close()
        BackupService.install(staged)
        return null
    }

    /** Fermeture propre à la fermeture de la fenêtre. */
    fun close() {
        viewModelScope.cancel()
        db.close()
    }
}

package mg.madagestion.domain.license

import java.io.File
import java.security.MessageDigest
import java.security.PublicKey
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import mg.madagestion.core.BusinessException

sealed interface ActivationResult {
    data class Success(val status: LicenseStatus) : ActivationResult
    data class Failure(val message: String) : ActivationResult
}

/**
 * Licence hors ligne : lit la clé enregistrée, gère l'essai gratuit et dit si les écritures sont permises.
 * Fichiers dans [dir] : `license.key` (la clé) et `trial.dat` (début de l'essai, protégé contre les modifications à la main).
 * Ce service ne fait aucun accès réseau.
 */
class LicenseService(
    private val dir: File,
    rawMachineId: String,
    private val publicKey: PublicKey?,
    private val today: () -> LocalDate = { LocalDate.now() }
) {
    /** Code de cet ordinateur, à communiquer pour obtenir une clé. */
    val machineCode: String = LicenseCodec.machineCodeFor(rawMachineId)

    /** Faux si cette version du logiciel ne contient pas la clé publique de vérification. */
    val configured: Boolean get() = publicKey != null

    /** NIF de l'entreprise, une fois connu (renseigné par l'interface dès que la base est ouverte). */
    @Volatile private var companyKnown = false
    @Volatile private var companyNif: String = ""

    private val keyFile = File(dir, "license.key")
    private val trialFile = File(dir, "trial.dat")

    @Volatile var status: LicenseStatus = LicenseStatus.Trial(LocalDate.now(), 0); private set
    /** Clé valide actuellement enregistrée, ou null. */
    @Volatile var license: LicenseData? = null; private set
    /** Raison pour laquelle la clé enregistrée est refusée (autre ordinateur, signature invalide…), ou null. */
    @Volatile var storedKeyProblem: String? = null; private set

    private var lastDay: LocalDate? = null

    init { refresh(force = true) }

    // ---------- Essai ----------

    private data class Trial(val start: LocalDate, val seen: LocalDate, val tampered: Boolean)

    private fun mac(start: LocalDate, seen: LocalDate): String {
        val key = MessageDigest.getInstance("SHA-256").digest("MadaGestion-trial|$machineCode".toByteArray(Charsets.UTF_8))
        val hmac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        return LicenseCodec.base32Encode(hmac.doFinal("start=$start;seen=$seen".toByteArray(Charsets.UTF_8))).take(20)
    }

    private fun writeTrial(start: LocalDate, seen: LocalDate) {
        runCatching {
            dir.mkdirs()
            trialFile.writeText("start=$start\nseen=$seen\nmac=${mac(start, seen)}\n")
        }
    }

    private fun readTrial(now: LocalDate): Trial {
        if (!trialFile.exists()) {
            writeTrial(now, now)
            return Trial(now, now, false)
        }
        val lines = runCatching { trialFile.readLines() }.getOrNull() ?: return Trial(now, now, true)
        val map = lines.mapNotNull { l -> l.split("=", limit = 2).takeIf { it.size == 2 } }.associate { it[0].trim() to it[1].trim() }
        val start = runCatching { map["start"]?.let { LocalDate.parse(it) } }.getOrNull()
        val seen = runCatching { map["seen"]?.let { LocalDate.parse(it) } }.getOrNull()
        if (start == null || seen == null || map["mac"] != mac(start, seen)) return Trial(now, now, true)
        return Trial(start, seen, false)
    }

    // ---------- Clé ----------

    /** Pourquoi cette clé ne convient pas à cet ordinateur ou à cette entreprise, ou null si elle convient. */
    private fun bindingProblem(data: LicenseData): String? = when (data.bindType) {
        BindType.ANY -> null
        BindType.MACHINE ->
            if (LicenseCodec.normalize(data.bindCode.orEmpty()) == LicenseCodec.normalize(machineCode)) null
            else "Cette clé a été émise pour un autre ordinateur. Envoyez le code de cet ordinateur ($machineCode) pour obtenir une clé qui lui correspond."
        BindType.COMPANY -> {
            val mine = LicenseCodec.companyCodeFor(companyNif)
            when {
                !companyKnown -> null // l'entreprise n'est pas encore chargée : vérifié dès qu'elle l'est
                mine == null ->
                    "Cette clé est liée au NIF de l'entreprise. Renseignez le NIF dans Paramètres > Entreprise, puis activez la clé."
                LicenseCodec.normalize(data.bindCode.orEmpty()) != LicenseCodec.normalize(mine) ->
                    "Cette clé est liée à une autre entreprise : le NIF enregistré dans Paramètres > Entreprise ne correspond pas à celui de la clé. " +
                        "Vérifiez le NIF, ou demandez une clé pour cette entreprise."
                else -> null
            }
        }
    }

    /** Appelé quand le NIF de l'entreprise est connu ou modifié. */
    fun setCompanyNif(nif: String) {
        if (companyKnown && nif == companyNif) return
        companyNif = nif
        companyKnown = true
        refresh(force = true)
    }

    private fun loadStoredKey() {
        license = null
        storedKeyProblem = null
        val pk = publicKey ?: return
        val text = runCatching { keyFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return
        when (val r = LicenseCodec.parse(text, pk)) {
            is LicenseParse.Bad -> storedKeyProblem = r.reason
            is LicenseParse.Ok -> {
                val problem = bindingProblem(r.data)
                if (problem != null) storedKeyProblem = problem else license = r.data
            }
        }
    }

    // ---------- État ----------

    /** Recalcule l'état. Sans [force], ne fait rien tant que la date du jour n'a pas changé. */
    @Synchronized
    fun refresh(force: Boolean = false) {
        val real = today()
        if (!force && real == lastDay) return
        val trial = readTrial(real)
        // L'horloge ne peut pas revenir en arrière : on garde le dernier jour observé.
        val now = if (real.isBefore(trial.seen)) trial.seen else real
        if (!trial.tampered && now.isAfter(trial.seen)) writeTrial(trial.start, now)
        loadStoredKey()
        status = if (trial.tampered && license == null) LicenseStatus.TrialEnded(now)
        else LicenseEvaluator.evaluate(now, license, trial.start)
        lastDay = real
    }

    /** À appeler avant toute écriture dans la base : lève une erreur claire en lecture seule. */
    fun checkWritable() {
        refresh()
        val s = status
        if (!s.canWrite) throw BusinessException(LicenseText.blocked(s))
    }

    @Synchronized
    fun activate(keyText: String): ActivationResult {
        val pk = publicKey ?: return ActivationResult.Failure(
            "Cette version du logiciel ne contient pas encore la clé de vérification des licences. Installez la dernière version ou contactez le support."
        )
        val data = when (val r = LicenseCodec.parse(keyText, pk)) {
            is LicenseParse.Bad -> return ActivationResult.Failure(r.reason)
            is LicenseParse.Ok -> r.data
        }
        bindingProblem(data)?.let { return ActivationResult.Failure(it) }
        val now = today()
        val st = LicenseEvaluator.evaluate(now, data, now)
        if (st is LicenseStatus.Expired) {
            return ActivationResult.Failure("Cette clé a expiré le ${LicenseText.date(st.expiredOn)}. Demandez une clé de renouvellement.")
        }
        // Ne jamais remplacer une clé plus longue par une plus courte (ancienne clé réutilisée par erreur).
        val current = license
        if (current != null) {
            val cur = current.expires
            val new = data.expires
            val newIsShorter = (cur == null && new != null) || (cur != null && new != null && new.isBefore(cur))
            if (newIsShorter) {
                val until = if (cur == null) "licence à vie" else "valable jusqu'au ${LicenseText.date(cur)}"
                return ActivationResult.Failure("Une clé plus longue est déjà active ($until). Cette clé n'a pas été enregistrée.")
            }
        }
        runCatching { dir.mkdirs(); keyFile.writeText(LicenseCodec.group(LicenseCodec.normalize(keyText), 8) + "\n") }
            .onFailure { return ActivationResult.Failure("Impossible d'enregistrer la clé : ${it.message}") }
        refresh(force = true)
        return ActivationResult.Success(status)
    }
}

/** Textes affichés à l'utilisateur. */
object LicenseText {
    private val FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    fun date(d: LocalDate): String = d.format(FMT)

    fun blocked(s: LicenseStatus): String = when (s) {
        is LicenseStatus.TrialEnded ->
            "La période d'essai est terminée : MadaGestion est en lecture seule. Activez une clé produit dans Paramètres > Licence. " +
                "Vos données restent consultables, et vous pouvez toujours les exporter et les sauvegarder."
        is LicenseStatus.Expired ->
            "Votre licence a expiré le ${date(s.expiredOn)} : MadaGestion est en lecture seule. Renouvelez votre clé dans Paramètres > Licence. " +
                "Vos données restent consultables, et vous pouvez toujours les exporter et les sauvegarder."
        else -> ""
    }

    fun title(s: LicenseStatus): String = when (s) {
        is LicenseStatus.Licensed -> if (s.expires == null) "Licence active (à vie)" else "Licence active jusqu'au ${date(s.expires)}"
        is LicenseStatus.Grace -> "Licence expirée le ${date(s.expiredOn)} : encore ${s.daysLeft} jour(s) de tolérance"
        is LicenseStatus.Trial -> "Essai gratuit : ${s.daysLeft} jour(s) restant(s)"
        is LicenseStatus.TrialEnded -> "Essai terminé : lecture seule"
        is LicenseStatus.Expired -> "Licence expirée le ${date(s.expiredOn)} : lecture seule"
    }
}

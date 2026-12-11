package mg.madagestion.domain.license

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Durée de l'essai gratuit, en jours (jour d'installation compris). */
const val TRIAL_DAYS = 30

/** Après l'expiration d'une clé, le logiciel reste utilisable encore ce nombre de jours (délai de paiement, Mobile Money). */
const val GRACE_DAYS = 15

/** État de la licence. Hors ligne et lecture seule : les données restent toujours consultables et exportables. */
sealed interface LicenseStatus {
    /** Les écritures (factures, règlements, écritures comptables…) sont-elles permises ? */
    val canWrite: Boolean

    /** Clé valide. [daysLeft] est null pour une licence à vie. */
    data class Licensed(val expires: LocalDate?, val daysLeft: Long?) : LicenseStatus {
        override val canWrite = true
    }

    /** Clé expirée mais encore tolérée pendant [GRACE_DAYS] jours. */
    data class Grace(val expiredOn: LocalDate, val daysLeft: Long) : LicenseStatus {
        override val canWrite = true
    }

    data class Trial(val endsOn: LocalDate, val daysLeft: Long) : LicenseStatus {
        override val canWrite = true
    }

    data class TrialEnded(val endedOn: LocalDate) : LicenseStatus {
        override val canWrite = false
    }

    data class Expired(val expiredOn: LocalDate) : LicenseStatus {
        override val canWrite = false
    }
}

object LicenseEvaluator {
    /**
     * @param license clé valide pour cet ordinateur, ou null
     * @param trialStart premier jour de l'essai
     */
    fun evaluate(today: LocalDate, license: LicenseData?, trialStart: LocalDate): LicenseStatus {
        if (license != null) {
            val exp = license.expires ?: return LicenseStatus.Licensed(null, null)
            if (!today.isAfter(exp)) return LicenseStatus.Licensed(exp, ChronoUnit.DAYS.between(today, exp))
            val sinceExpiry = ChronoUnit.DAYS.between(exp, today)
            return if (sinceExpiry <= GRACE_DAYS) LicenseStatus.Grace(exp, GRACE_DAYS - sinceExpiry)
            else LicenseStatus.Expired(exp)
        }
        val endsOn = trialStart.plusDays(TRIAL_DAYS.toLong())
        return if (today.isBefore(endsOn)) LicenseStatus.Trial(endsOn, ChronoUnit.DAYS.between(today, endsOn))
        else LicenseStatus.TrialEnded(endsOn)
    }
}

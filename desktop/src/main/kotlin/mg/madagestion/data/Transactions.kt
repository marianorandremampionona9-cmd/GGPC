package mg.madagestion.data

import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

/**
 * Contrôle appelé avant toute écriture. Installé au démarrage par la licence : en lecture seule
 * (essai terminé, licence expirée) il lève une erreur dont le message est affiché à l'utilisateur.
 */
object WriteGuard {
    @Volatile var check: () -> Unit = {}
}

/**
 * Équivalent bureau de `withTransaction` d'Android : tout le bloc réussit ou rien n'est enregistré.
 * Les appels imbriqués réutilisent la transaction en cours.
 * Refusé en lecture seule (voir [WriteGuard]).
 */
suspend fun <R> RoomDatabase.withTransaction(block: suspend () -> R): R {
    WriteGuard.check()
    return withTransactionUnchecked(block)
}

/** Transaction sans contrôle de licence : réservée à l'initialisation de la base au premier démarrage. */
suspend fun <R> RoomDatabase.withTransactionUnchecked(block: suspend () -> R): R =
    useWriterConnection { transactor ->
        transactor.immediateTransaction { block() }
    }

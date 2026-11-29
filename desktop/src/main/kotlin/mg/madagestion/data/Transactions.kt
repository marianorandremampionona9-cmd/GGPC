package mg.madagestion.data

import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

/**
 * Équivalent bureau de `withTransaction` d'Android : tout le bloc réussit ou rien n'est enregistré.
 * Les appels imbriqués réutilisent la transaction en cours.
 */
suspend fun <R> RoomDatabase.withTransaction(block: suspend () -> R): R =
    useWriterConnection { transactor ->
        transactor.immediateTransaction { block() }
    }

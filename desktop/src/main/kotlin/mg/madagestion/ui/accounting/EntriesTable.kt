package mg.madagestion.ui.accounting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import mg.madagestion.core.fmt
import mg.madagestion.data.model.EntryStatus
import mg.madagestion.data.model.Journal
import mg.madagestion.data.model.JournalEntry
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.components.DataTable
import mg.madagestion.ui.components.PillRow
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.ScreenHeader
import mg.madagestion.ui.components.SearchField
import mg.madagestion.ui.components.StatusPill
import mg.madagestion.ui.components.TableColumn
import mg.madagestion.ui.components.TabsRow
import mg.madagestion.ui.format.Printing
import mg.madagestion.ui.navigation.Screen
import mg.madagestion.ui.theme.Good
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal
import mg.madagestion.ui.theme.Warning

/** Onglet « Écritures » de la comptabilité en tableau (les autres onglets restent inchangés). Affichage seulement. */
@Composable
fun EntriesPane(
    vm: AppViewModel,
    entries: List<JournalEntry>,
    journals: List<Journal>,
    totals: Map<String, BigDecimal>,
    tab: Int,
    onTab: (Int) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var sortIndex by remember { mutableStateOf(1) }
    var ascending by remember { mutableStateOf(false) }
    val codes = remember(journals) { journals.associate { it.id to it.code } }

    fun pill(e: JournalEntry): Pair<String, androidx.compose.ui.graphics.Color> = when {
        e.status == EntryStatus.DRAFT -> "Brouillon" to Warning
        e.reversedById != null -> "Contrepassée" to Muted
        e.reversalOfId != null -> "Contrepassation" to Muted
        else -> "Validée" to Good
    }

    val q = query.trim()
    val rows = entries.filter { e ->
        (q.isEmpty() || (e.number ?: "").contains(q, ignoreCase = true) || e.label.contains(q, ignoreCase = true) ||
            e.reference.contains(q, ignoreCase = true)) &&
            when (filter) {
                1 -> e.status == EntryStatus.DRAFT
                2 -> e.status == EntryStatus.VALIDATED
                3 -> e.sourceType == null
                4 -> e.sourceType != null
                else -> true
            }
    }

    val columns = listOf(
        TableColumn<JournalEntry>("N°", 1.5f, comparator = Comparator { a, b -> (a.number ?: "~").compareTo(b.number ?: "~") }) { e ->
            Text(e.number ?: "Brouillon", fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
        },
        TableColumn<JournalEntry>("Date", 1.3f, comparator = Comparator { a, b -> a.date.compareTo(b.date) }) { e ->
            Text(e.date.toString(), color = Navy, fontSize = 13.sp)
        },
        TableColumn<JournalEntry>("Journal", 1f, comparator = Comparator { a, b -> (codes[a.journalId] ?: "").compareTo(codes[b.journalId] ?: "") }) { e ->
            Text(codes[e.journalId] ?: "", color = Muted, fontSize = 13.sp)
        },
        TableColumn<JournalEntry>("Libellé", 4f, comparator = Comparator { a, b -> a.label.compareTo(b.label, ignoreCase = true) }) { e ->
            Column {
                Text(e.label.ifBlank { e.reference.ifBlank { "(sans libellé)" } }, color = Navy, fontSize = 14.sp, maxLines = 1)
                if (e.sourceType != null) Text("automatique", color = Muted, fontSize = 11.sp)
            }
        },
        TableColumn<JournalEntry>("Montant", 1.6f, true, Comparator { a, b ->
            (totals[a.id] ?: BigDecimal.ZERO).compareTo(totals[b.id] ?: BigDecimal.ZERO)
        }) { e -> Text("${(totals[e.id] ?: BigDecimal.ZERO).fmt()} Ar", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp) },
        TableColumn<JournalEntry>("Statut", 1.5f) { e -> val (t, c) = pill(e); StatusPill(t, c) }
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Comptabilité", if (vm.nav.atRoot) null else ({ vm.nav.pop() })) {
            TextButton(onClick = { vm.nav.push(Screen.SituationInitiale) }) { Text("Ouverture", color = Teal, fontSize = 12.sp) }
            TextButton(onClick = { vm.nav.push(Screen.Rapports) }) { Text("Rapports", color = Teal, fontSize = 12.sp) }
            TextButton(onClick = {
                val html = Printing.page(
                    "Écritures",
                    "<h1>Écritures</h1>" + Printing.table(
                        listOf("N°", "Date", "Journal", "Libellé", "Montant"),
                        rows.sortedBy { it.date }.map { e ->
                            listOf(e.number ?: "Brouillon", e.date.toString(), codes[e.journalId] ?: "",
                                e.label.ifBlank { e.reference }, (totals[e.id] ?: BigDecimal.ZERO).fmt())
                        },
                        setOf(4)
                    )
                )
                Printing.open("liste-ecritures", html)?.let { vm.toast(it) }
            }) { Text("Imprimer / PDF", color = Teal, fontSize = 12.sp) }
            PrimaryButton("Nouvelle écriture (Ctrl+N)", { vm.nav.push(Screen.EcritureEdit(null)) })
            Spacer(Modifier.width(12.dp))
        }
        TabsRow(listOf("Écritures", "Plan comptable", "Périodes"), tab, onTab)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SearchField(query, { query = it }, "Rechercher un numéro, un libellé, une référence", Modifier.width(340.dp))
                PillRow(listOf("Toutes", "Brouillons", "Validées", "Manuelles", "Automatiques"), filter) { filter = it }
            }
            DataTable(
                columns = columns, rows = rows, rowKey = { it.id }, selectedKey = null,
                onRowClick = { vm.nav.push(Screen.EcritureDetail(it.id)) },
                sortIndex = sortIndex, sortAscending = ascending,
                onSort = { i -> if (sortIndex == i) ascending = !ascending else { sortIndex = i; ascending = true } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                emptyText = if (entries.isEmpty()) "Aucune écriture. Les factures et règlements génèrent leurs écritures automatiquement ; utilisez « Nouvelle écriture » pour les opérations diverses." else "Aucune écriture ne correspond."
            )
        }
    }
}

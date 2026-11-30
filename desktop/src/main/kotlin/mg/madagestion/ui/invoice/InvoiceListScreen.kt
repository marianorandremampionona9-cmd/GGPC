package mg.madagestion.ui.invoice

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.time.LocalDate
import mg.madagestion.core.fmt
import mg.madagestion.core.sumBd
import mg.madagestion.data.model.DocStatus
import mg.madagestion.data.model.Invoice
import mg.madagestion.data.model.InvoiceKind
import mg.madagestion.data.model.ThirdPartyType
import mg.madagestion.domain.invoicing.amountDue
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.components.DataTable
import mg.madagestion.ui.components.MetricTile
import mg.madagestion.ui.components.PillRow
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.ScreenHeader
import mg.madagestion.ui.components.SearchField
import mg.madagestion.ui.components.StatusPill
import mg.madagestion.ui.components.TableColumn
import mg.madagestion.ui.components.TabsRow
import mg.madagestion.ui.format.Printing
import mg.madagestion.ui.format.nameOf
import mg.madagestion.ui.navigation.Screen
import mg.madagestion.ui.theme.Danger
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal

/** Onglets de l'écran : les factures et les avoirs sont listés séparément. */
private const val TAB_INVOICES = 0
private const val TAB_CREDITS = 1

/** Ventes et achats en tableau triable avec recherche et filtres. Affichage seulement. */
@Composable
fun InvoiceListScreen(vm: AppViewModel, sale: Boolean) {
    val invoices by vm.invoices.collectAsState()
    val allocations by vm.allocations.collectAsState()
    val parties by vm.thirdParties.collectAsState()
    var tab by remember { mutableStateOf(TAB_INVOICES) }
    var filter by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var sortIndex by remember { mutableStateOf(1) }
    var ascending by remember { mutableStateOf(false) }

    val mainKind = if (sale) InvoiceKind.SALE else InvoiceKind.PURCHASE
    val creditKind = if (sale) InvoiceKind.SALE_CREDIT else InvoiceKind.PURCHASE_CREDIT
    val open = remember(invoices, allocations) { openAmounts(invoices, allocations) }
    val creditLeft = remember(invoices, allocations) { creditsAvailable(invoices, allocations) }
    val today = LocalDate.now()
    val credits = tab == TAB_CREDITS

    fun remaining(i: Invoice): BigDecimal = (if (credits) creditLeft[i.id] else open[i.id]) ?: BigDecimal.ZERO

    val q = query.trim()
    val rows = invoices.filter { it.kind == (if (credits) creditKind else mainKind) }.filter { i ->
        (q.isEmpty() || (i.number ?: "").contains(q, ignoreCase = true) || parties.nameOf(i.thirdPartyId).contains(q, ignoreCase = true) ||
            i.reference.contains(q, ignoreCase = true)) &&
            if (!credits) when (filter) {
                1 -> i.status == DocStatus.DRAFT
                2 -> remaining(i).signum() > 0
                3 -> remaining(i).signum() > 0 && i.dueDate.isBefore(today)
                else -> true
            } else when (filter) {
                1 -> i.status == DocStatus.DRAFT
                2 -> remaining(i).signum() > 0
                else -> true
            }
    }
    val totalOpen = invoices.filter { it.kind == mainKind }.sumBd { open[it.id] ?: BigDecimal.ZERO }
    val lateOpen = invoices.filter { it.kind == mainKind && it.dueDate.isBefore(today) }.sumBd { open[it.id] ?: BigDecimal.ZERO }
    val creditsTotal = invoices.filter { it.kind == creditKind }.sumBd { creditLeft[it.id] ?: BigDecimal.ZERO }

    val columns = listOf(
        TableColumn<Invoice>("N°", 1.6f, comparator = Comparator { a, b -> (a.number ?: "~").compareTo(b.number ?: "~") }) { i ->
            Text(i.number ?: "Brouillon", fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
        },
        TableColumn<Invoice>("Date", 1.3f, comparator = Comparator { a, b -> a.date.compareTo(b.date) }) { i ->
            Text(i.date.toString(), color = Navy, fontSize = 13.sp)
        },
        TableColumn<Invoice>(if (sale) "Client" else "Fournisseur", 3f, comparator = Comparator { a, b ->
            parties.nameOf(a.thirdPartyId).compareTo(parties.nameOf(b.thirdPartyId), ignoreCase = true)
        }) { i -> Text(parties.nameOf(i.thirdPartyId), color = Navy, fontSize = 14.sp, maxLines = 1) },
        TableColumn<Invoice>("Échéance", 1.3f, comparator = Comparator { a, b -> a.dueDate.compareTo(b.dueDate) }) { i ->
            if (credits) Text("—", color = Muted)
            else Text(i.dueDate.toString(), fontSize = 13.sp,
                color = if (remaining(i).signum() > 0 && i.dueDate.isBefore(today)) Danger else Muted)
        },
        TableColumn<Invoice>("Montant", 1.6f, true, Comparator { a, b -> a.amountDue().compareTo(b.amountDue()) }) { i ->
            Text("${i.amountDue().fmt()} Ar", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp)
        },
        TableColumn<Invoice>(if (credits) "Reste à imputer" else "Reste à régler", 1.6f, true, Comparator { a, b -> remaining(a).compareTo(remaining(b)) }) { i ->
            if (i.status == DocStatus.DRAFT) Text("—", color = Muted)
            else Text("${remaining(i).fmt()} Ar", color = if (remaining(i).signum() > 0) Navy else Muted, fontSize = 13.sp)
        },
        TableColumn<Invoice>("Statut", 1.4f) { i ->
            val (text, color) = invoiceStatus(i, open[i.id], creditLeft[i.id])
            StatusPill(text, color)
        }
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(if (sale) "Ventes" else "Achats", if (vm.nav.atRoot) null else ({ vm.nav.pop() })) {
            TextButton(onClick = { vm.nav.push(Screen.Tiers(if (sale) ThirdPartyType.CUSTOMER else ThirdPartyType.SUPPLIER)) }) {
                Text(if (sale) "Clients" else "Fournisseurs", color = Teal, fontSize = 12.sp)
            }
            TextButton(onClick = { vm.nav.push(Screen.Reglements) }) { Text("Règlements", color = Teal, fontSize = 12.sp) }
            TextButton(onClick = {
                val html = Printing.page(
                    (if (sale) "Ventes" else "Achats") + if (credits) " – avoirs" else "",
                    "<h1>${if (sale) "Ventes" else "Achats"}${if (credits) " – avoirs" else ""}</h1>" +
                        Printing.table(
                            listOf("N°", "Date", if (sale) "Client" else "Fournisseur", "Échéance", "Montant", if (credits) "Reste à imputer" else "Reste à régler"),
                            rows.sortedBy { it.date }.map { i ->
                                listOf(i.number ?: "Brouillon", i.date.toString(), parties.nameOf(i.thirdPartyId),
                                    if (credits) "" else i.dueDate.toString(), i.amountDue().fmt(),
                                    if (i.status == DocStatus.DRAFT) "" else remaining(i).fmt())
                            },
                            setOf(4, 5)
                        )
                )
                Printing.open("liste-" + (if (sale) "ventes" else "achats"), html)?.let { vm.toast(it) }
            }) { Text("Imprimer / PDF", color = Teal, fontSize = 12.sp) }
            if (!credits) {
                PrimaryButton(if (sale) "Nouvelle facture (Ctrl+N)" else "Nouvel achat (Ctrl+N)", { vm.nav.push(Screen.FactureEdit(null, mainKind)) })
            }
            Spacer(Modifier.width(12.dp))
        }
        TabsRow(listOf(if (sale) "Factures" else "Achats", "Avoirs"), tab) { tab = it; filter = 0 }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                if (!credits) {
                    MetricTile(if (sale) "À encaisser" else "À payer", totalOpen, Modifier.weight(1f))
                    MetricTile("Dont en retard", lateOpen, Modifier.weight(1f), color = if (lateOpen.signum() > 0) Danger else Navy)
                } else {
                    MetricTile("Avoirs restant à imputer", creditsTotal, Modifier.weight(1f))
                }
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SearchField(query, { query = it }, "Rechercher un numéro, un nom, une référence", Modifier.width(340.dp))
                PillRow(
                    if (!credits) listOf("Tous", "Brouillons", "Non soldés", "En retard") else listOf("Tous", "Brouillons", "À imputer"),
                    filter
                ) { filter = it }
            }
            DataTable(
                columns = columns, rows = rows, rowKey = { it.id }, selectedKey = null,
                onRowClick = { vm.nav.push(Screen.FactureDetail(it.id)) },
                sortIndex = sortIndex, sortAscending = ascending,
                onSort = { i -> if (sortIndex == i) ascending = !ascending else { sortIndex = i; ascending = true } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                emptyText = when {
                    filter != 0 || q.isNotEmpty() -> "Aucun document ne correspond."
                    credits -> "Aucun avoir. Un avoir se crée depuis la facture concernée, bouton « Créer un avoir »."
                    else -> "Aucun document. Utilisez le bouton en haut à droite (ou Ctrl+N) pour en créer un."
                }
            )
        }
    }
}

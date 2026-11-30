package mg.madagestion.ui.payment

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import mg.madagestion.data.model.Payment
import mg.madagestion.data.model.PaymentDirection
import mg.madagestion.domain.accounting.MappingKey
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.components.DataTable
import mg.madagestion.ui.components.MetricTile
import mg.madagestion.ui.components.PillRow
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.ScreenHeader
import mg.madagestion.ui.components.SearchField
import mg.madagestion.ui.components.SecondaryButton
import mg.madagestion.ui.components.StatusPill
import mg.madagestion.ui.components.TableColumn
import mg.madagestion.ui.format.Printing
import mg.madagestion.ui.format.label
import mg.madagestion.ui.format.nameOf
import mg.madagestion.ui.navigation.Screen
import mg.madagestion.ui.theme.Danger
import mg.madagestion.ui.theme.Good
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal
import mg.madagestion.ui.theme.Warning

/** Trésorerie et règlements en tableau triable avec recherche et filtres. Affichage seulement. */
@Composable
fun PaymentsScreen(vm: AppViewModel) {
    val payments by vm.payments.collectAsState()
    val parties by vm.thirdParties.collectAsState()
    val entries by vm.entries.collectAsState()
    val company by vm.company.collectAsState()
    var balances by remember { mutableStateOf<List<BigDecimal>?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var sortIndex by remember { mutableStateOf(1) }
    var ascending by remember { mutableStateOf(false) }

    LaunchedEffect(entries, company?.id) {
        if (company == null) return@LaunchedEffect
        balances = vm.safely {
            listOf(vm.netOf(MappingKey.CASH), vm.netOf(MappingKey.BANK), vm.netOf(MappingKey.MOBILE))
        }
    }

    val q = query.trim()
    val rows = payments.filter { p ->
        (q.isEmpty() || p.number.contains(q, ignoreCase = true) || parties.nameOf(p.thirdPartyId).contains(q, ignoreCase = true) ||
            p.reference.contains(q, ignoreCase = true)) &&
            when (filter) {
                1 -> p.direction == PaymentDirection.RECEIPT && !p.cancelled
                2 -> p.direction == PaymentDirection.DISBURSEMENT && !p.cancelled
                3 -> p.cancelled
                else -> true
            }
    }

    fun signed(p: Payment): BigDecimal = if (p.direction == PaymentDirection.RECEIPT) p.amount else p.amount.negate()

    val columns = listOf(
        TableColumn<Payment>("N°", 1.6f, comparator = Comparator { a, b -> a.number.compareTo(b.number) }) { p ->
            Text(p.number, fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
        },
        TableColumn<Payment>("Date", 1.3f, comparator = Comparator { a, b -> a.date.compareTo(b.date) }) { p ->
            Text(p.date.toString(), color = Navy, fontSize = 13.sp)
        },
        TableColumn<Payment>("Tiers", 3f, comparator = Comparator { a, b ->
            parties.nameOf(a.thirdPartyId).compareTo(parties.nameOf(b.thirdPartyId), ignoreCase = true)
        }) { p -> Text(parties.nameOf(p.thirdPartyId), color = Navy, fontSize = 14.sp, maxLines = 1) },
        TableColumn<Payment>("Mode", 1.6f) { p -> Text(p.method.label(), color = Muted, fontSize = 13.sp) },
        TableColumn<Payment>("Sens", 1.4f, comparator = Comparator { a, b -> a.direction.compareTo(b.direction) }) { p ->
            Text(if (p.direction == PaymentDirection.RECEIPT) "Encaissement" else "Décaissement", color = Muted, fontSize = 13.sp)
        },
        TableColumn<Payment>("Montant", 1.7f, true, Comparator { a, b -> signed(a).compareTo(signed(b)) }) { p ->
            Text(
                (if (p.direction == PaymentDirection.RECEIPT) "+ " else "− ") + p.amount.fmt() + " Ar",
                color = if (p.cancelled) Muted else if (p.direction == PaymentDirection.RECEIPT) Good else Danger,
                fontWeight = FontWeight.Bold, fontSize = 14.sp
            )
        },
        TableColumn<Payment>("État", 1.1f) { p -> if (p.cancelled) StatusPill("Annulé", Muted) }
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Trésorerie et règlements", { vm.nav.pop() }) {
            TextButton(onClick = {
                val html = Printing.page(
                    "Règlements",
                    "<h1>Règlements</h1>" + Printing.table(
                        listOf("N°", "Date", "Tiers", "Mode", "Sens", "Montant"),
                        rows.filter { !it.cancelled }.sortedBy { it.date }.map { p ->
                            listOf(p.number, p.date.toString(), parties.nameOf(p.thirdPartyId), p.method.label(),
                                if (p.direction == PaymentDirection.RECEIPT) "Encaissement" else "Décaissement", signed(p).fmt())
                        },
                        setOf(5)
                    )
                )
                Printing.open("liste-reglements", html)?.let { vm.toast(it) }
            }) { Text("Imprimer / PDF", color = Teal, fontSize = 12.sp) }
            PrimaryButton("+ Encaissement (Ctrl+N)", { vm.nav.push(Screen.ReglementNew(PaymentDirection.RECEIPT)) })
            Spacer(Modifier.width(8.dp))
            SecondaryButton("+ Décaissement (Ctrl+Maj+N)", { vm.nav.push(Screen.ReglementNew(PaymentDirection.DISBURSEMENT)) })
            Spacer(Modifier.width(12.dp))
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val b = balances
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile("Caisse", b?.get(0) ?: BigDecimal.ZERO, Modifier.weight(1f), if ((b?.get(0) ?: BigDecimal.ZERO).signum() < 0) Danger else Navy)
                MetricTile("Banque", b?.get(1) ?: BigDecimal.ZERO, Modifier.weight(1f), if ((b?.get(1) ?: BigDecimal.ZERO).signum() < 0) Warning else Navy)
                MetricTile("Mobile Money", b?.get(2) ?: BigDecimal.ZERO, Modifier.weight(1f), if ((b?.get(2) ?: BigDecimal.ZERO).signum() < 0) Danger else Navy)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SearchField(query, { query = it }, "Rechercher un numéro, un tiers, une référence", Modifier.width(340.dp))
                PillRow(listOf("Tous", "Encaissements", "Décaissements", "Annulés"), filter) { filter = it }
            }
            DataTable(
                columns = columns, rows = rows, rowKey = { it.id }, selectedKey = null,
                onRowClick = { vm.nav.push(Screen.ReglementDetail(it.id)) },
                sortIndex = sortIndex, sortAscending = ascending,
                onSort = { i -> if (sortIndex == i) ascending = !ascending else { sortIndex = i; ascending = true } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                emptyText = if (payments.isEmpty()) "Aucun règlement enregistré." else "Aucun règlement ne correspond."
            )
        }
    }
}

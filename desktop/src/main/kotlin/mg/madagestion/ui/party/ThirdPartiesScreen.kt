package mg.madagestion.ui.party

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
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
import java.time.LocalDate
import mg.madagestion.core.fmt
import mg.madagestion.core.sumBd
import mg.madagestion.data.model.InvoiceKind
import mg.madagestion.data.model.PaymentDirection
import mg.madagestion.data.model.ThirdParty
import mg.madagestion.data.model.ThirdPartyType
import mg.madagestion.domain.party.PartyOperationKind
import mg.madagestion.domain.party.PartyStatement
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.components.DataTable
import mg.madagestion.ui.components.DetailPanel
import mg.madagestion.ui.components.MetricTile
import mg.madagestion.ui.components.PillRow
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.ScreenHeader
import mg.madagestion.ui.components.SearchField
import mg.madagestion.ui.components.SecondaryButton
import mg.madagestion.ui.components.StatusPill
import mg.madagestion.ui.components.SurfaceCard
import mg.madagestion.ui.components.TableColumn
import mg.madagestion.ui.components.TabsRow
import mg.madagestion.ui.components.TotalRow
import mg.madagestion.ui.format.label
import mg.madagestion.ui.invoice.openAmounts
import mg.madagestion.ui.navigation.Screen
import mg.madagestion.ui.theme.Danger
import mg.madagestion.ui.theme.Good
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal
import mg.madagestion.ui.theme.Warning

/*
 * Clients et fournisseurs en tableau triable, avec recherche, filtres et volet de détail.
 * Affichage seulement : soldes et relevés viennent de PartyAccountService, inchangé.
 */

/** Clients et fournisseurs, avec le solde exact de leur compte (factures, frais, ristournes, règlements). */
@Composable
fun ThirdPartiesScreen(vm: AppViewModel, initialType: ThirdPartyType) {
    val parties by vm.thirdParties.collectAsState()
    val entries by vm.entries.collectAsState()
    val invoices by vm.invoices.collectAsState()
    val allocations by vm.allocations.collectAsState()
    val company by vm.company.collectAsState()
    var tab by remember { mutableStateOf(if (initialType == ThirdPartyType.CUSTOMER) 0 else 1) }
    var balances by remember { mutableStateOf<Map<String, BigDecimal>>(emptyMap()) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var sortIndex by remember { mutableStateOf(0) }
    var ascending by remember { mutableStateOf(true) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val customer = tab == 0
    val type = if (customer) ThirdPartyType.CUSTOMER else ThirdPartyType.SUPPLIER
    val today = LocalDate.now()

    LaunchedEffect(entries, company?.id) {
        val c = company?.id ?: return@LaunchedEffect
        balances = vm.safely { vm.partyAccounts.balances(c) } ?: emptyMap()
    }

    // Montant échu (date d'échéance dépassée) restant dû sur les factures validées de chaque tiers.
    val late: Map<String, BigDecimal> = remember(invoices, allocations) {
        val open = openAmounts(invoices, allocations)
        invoices.filter { open[it.id]?.signum() == 1 && it.dueDate.isBefore(today) }
            .groupBy { it.thirdPartyId }
            .mapValues { (_, l) -> l.sumBd { open[it.id] ?: BigDecimal.ZERO } }
    }

    val shown = parties.filter { it.type == type }
    fun balanceOf(t: ThirdParty) = balances[t.id] ?: BigDecimal.ZERO
    fun lateOf(t: ThirdParty) = late[t.id] ?: BigDecimal.ZERO

    val totalDue = shown.sumBd { balanceOf(it).max(BigDecimal.ZERO) }
    val totalLate = shown.sumBd { lateOf(it) }
    val q = query.trim()
    val rows = shown.filter { t ->
        (q.isEmpty() || t.name.contains(q, ignoreCase = true) || t.phone.contains(q, ignoreCase = true) || t.email.contains(q, ignoreCase = true)) &&
            when (filter) {
                1 -> balanceOf(t).signum() != 0
                2 -> lateOf(t).signum() > 0
                3 -> !t.active
                else -> true
            }
    }

    val columns = listOf(
        TableColumn<ThirdParty>("Nom", 3.2f, comparator = Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }) { t ->
            Column {
                Text(t.name, fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp, maxLines = 1)
                val contact = listOf(t.phone, t.email).filter { it.isNotBlank() }.joinToString(" · ")
                if (contact.isNotBlank()) Text(contact, color = Muted, fontSize = 11.sp, maxLines = 1)
            }
        },
        TableColumn<ThirdParty>("Solde", 2f, true, Comparator { a, b -> balanceOf(a).compareTo(balanceOf(b)) }) { t ->
            val b = balanceOf(t)
            Column(horizontalAlignment = Alignment.End) {
                when {
                    b.signum() > 0 -> {
                        Text("${b.fmt()} Ar", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp)
                        Text(if (customer) "à encaisser" else "à payer", color = Muted, fontSize = 11.sp)
                    }
                    b.signum() < 0 -> {
                        Text("${b.negate().fmt()} Ar", fontWeight = FontWeight.Bold, color = Teal, fontSize = 14.sp)
                        Text("d'avance", color = Muted, fontSize = 11.sp)
                    }
                    else -> Text("—", color = Muted)
                }
            }
        },
        TableColumn<ThirdParty>("En retard", 1.8f, true, Comparator { a, b -> lateOf(a).compareTo(lateOf(b)) }) { t ->
            val l = lateOf(t)
            if (l.signum() > 0) Text("${l.fmt()} Ar", color = Danger, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            else Text("—", color = Muted)
        },
        TableColumn<ThirdParty>("État", 1.2f) { t ->
            if (!t.active) StatusPill("Inactif", Warning)
            else if (lateOf(t).signum() > 0) StatusPill("En retard", Danger)
            else if (balanceOf(t).signum() != 0) StatusPill("Avec solde", Teal)
            else StatusPill("À jour", Good)
        }
    )

    val selected = parties.firstOrNull { it.id == selectedId }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Tiers", { vm.nav.pop() }) {
            PrimaryButton(if (customer) "Nouveau client" else "Nouveau fournisseur", { vm.nav.push(Screen.TiersEdit(null, type)) })
            Spacer(Modifier.width(12.dp))
        }
        TabsRow(listOf("Clients", "Fournisseurs"), tab) { tab = it; selectedId = null; filter = 0 }
        Row(
            Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile(if (customer) "Total à encaisser" else "Total à payer", totalDue, Modifier.weight(1f))
                    MetricTile("Dont en retard", totalLate, Modifier.weight(1f), color = if (totalLate.signum() > 0) Danger else Good)
                    SurfaceCard(modifier = Modifier.weight(1f)) {
                        Text(if (customer) "Clients" else "Fournisseurs", color = Muted, fontSize = 11.sp)
                        Text("${shown.size}", color = Navy, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SearchField(query, { query = it }, "Rechercher un nom, un téléphone, un e-mail", Modifier.width(340.dp))
                    PillRow(listOf("Tous", "Avec solde", "En retard", "Inactifs"), filter) { filter = it }
                }
                DataTable(
                    columns = columns, rows = rows, rowKey = { it.id }, selectedKey = selectedId,
                    onRowClick = { selectedId = if (selectedId == it.id) null else it.id },
                    sortIndex = sortIndex, sortAscending = ascending,
                    onSort = { i -> if (sortIndex == i) ascending = !ascending else { sortIndex = i; ascending = true } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    emptyText = if (shown.isEmpty()) "Aucun ${if (customer) "client" else "fournisseur"} enregistré." else "Aucun résultat."
                )
            }
            if (selected != null) {
                DetailPanel(selected.name, listOf(selected.phone, selected.email).filter { it.isNotBlank() }.joinToString(" · "),
                    { selectedId = null }, Modifier.width(400.dp).fillMaxHeight()) {
                    PartyPanel(vm, selected, entries.size, company?.id)
                }
            }
        }
    }
}

@Composable
private fun PartyPanel(vm: AppViewModel, party: ThirdParty, entriesVersion: Int, companyId: String?) {
    val invoices by vm.invoices.collectAsState()
    val allocations by vm.allocations.collectAsState()
    var statement by remember(party.id) { mutableStateOf<PartyStatement?>(null) }
    val customer = party.type == ThirdPartyType.CUSTOMER

    LaunchedEffect(party.id, entriesVersion, companyId) {
        val c = companyId ?: return@LaunchedEffect
        statement = vm.safely { vm.partyAccounts.statement(c, party.id) }
    }

    val s = statement
    if (s == null) {
        Text("Calcul en cours…", color = Muted, fontSize = 13.sp)
    } else {
        if (s.opening.signum() != 0) TotalRow("Reprise initiale", s.opening)
        TotalRow("Facturé", s.invoiced)
        if (s.charges.signum() != 0) TotalRow("Frais", s.charges)
        if (s.credits.signum() != 0) TotalRow("Avoirs et ristournes", s.credits)
        if (s.other.signum() != 0) TotalRow("Autres écritures", s.other)
        TotalRow("Déjà réglé", s.paid, color = Good)
        val b = s.balance
        TotalRow(
            when {
                b.signum() >= 0 -> if (customer) "Solde à encaisser" else "Solde à payer"
                customer -> "Avance du client"
                else -> "Avance versée"
            },
            b.abs(), bold = true, color = if (b.signum() > 0) Danger else Good
        )
    }

    PrimaryButton(
        if (customer) "Encaisser un règlement" else "Payer un règlement",
        {
            val direction = if (customer) PaymentDirection.RECEIPT else PaymentDirection.DISBURSEMENT
            vm.nav.push(Screen.ReglementNew(direction, thirdPartyId = party.id))
        },
        Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        SecondaryButton("+ Frais", { vm.nav.push(Screen.TiersOperation(party.id, PartyOperationKind.CHARGE)) }, Modifier.weight(1f))
        SecondaryButton("+ Ristourne", { vm.nav.push(Screen.TiersOperation(party.id, PartyOperationKind.DISCOUNT)) }, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        SecondaryButton("Modifier la fiche", { vm.nav.push(Screen.TiersEdit(party.id, party.type)) }, Modifier.weight(1f))
        SecondaryButton("Compte complet", { vm.nav.push(Screen.TiersDetail(party.id)) }, Modifier.weight(1f))
    }

    // Factures encore ouvertes
    val open = remember(invoices, allocations) { openAmounts(invoices, allocations) }
    val wanted = if (customer) InvoiceKind.SALE else InvoiceKind.PURCHASE
    val mine = invoices.filter { it.thirdPartyId == party.id && it.kind == wanted && (open[it.id]?.signum() == 1) }
        .sortedBy { it.dueDate }
    Text("Factures à régler", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp)
    if (mine.isEmpty()) Text("Aucune facture ouverte.", color = Muted, fontSize = 12.sp)
    val today = LocalDate.now()
    mine.take(8).forEach { inv ->
        Row(
            Modifier.fillMaxWidth().clickable { vm.nav.push(Screen.FactureDetail(inv.id)) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(inv.number ?: "Facture", color = Navy, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("Échéance ${inv.dueDate}", color = if (inv.dueDate.isBefore(today)) Danger else Muted, fontSize = 11.sp)
            }
            Text("${(open[inv.id] ?: BigDecimal.ZERO).fmt()} Ar", color = Navy, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
    if (mine.size > 8) Text("… et ${mine.size - 8} autre(s) dans le compte complet.", color = Muted, fontSize = 11.sp)

    // Derniers mouvements
    if (s != null) {
        Text("Derniers mouvements", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp)
        val moves = s.moves.reversed().take(6)
        if (moves.isEmpty()) Text("Aucun mouvement validé.", color = Muted, fontSize = 12.sp)
        moves.forEach { m ->
            Row(
                Modifier.fillMaxWidth().clickable { vm.nav.push(Screen.EcritureDetail(m.entryId)) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(m.label.ifBlank { m.kind.label() }, color = Navy, fontSize = 12.sp, maxLines = 1)
                    Text("${m.date} · ${m.kind.label()}", color = Muted, fontSize = 11.sp)
                }
                Text(
                    (if (m.amount.signum() >= 0) "+ " else "− ") + m.amount.abs().fmt(),
                    color = if (m.amount.signum() >= 0) Navy else Good, fontWeight = FontWeight.Bold, fontSize = 12.sp
                )
            }
        }
    }
}

package mg.madagestion.ui.dashboard

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import mg.madagestion.core.fmt
import mg.madagestion.core.fmtQty
import mg.madagestion.core.sumBd
import mg.madagestion.data.model.DocStatus
import mg.madagestion.data.model.Invoice
import mg.madagestion.data.model.InvoiceKind
import mg.madagestion.data.model.PaymentDirection
import mg.madagestion.data.model.Product
import mg.madagestion.data.model.ThirdParty
import mg.madagestion.data.model.ThirdPartyType
import mg.madagestion.domain.control.Control
import mg.madagestion.domain.control.Severity
import mg.madagestion.domain.report.DashboardStats
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.SecondaryButton
import mg.madagestion.ui.components.StatusPill
import mg.madagestion.ui.components.UpdateCard
import mg.madagestion.ui.components.SurfaceCard
import mg.madagestion.ui.format.nameOf
import mg.madagestion.ui.invoice.openAmounts
import mg.madagestion.ui.navigation.Screen
import mg.madagestion.ui.theme.Danger
import mg.madagestion.ui.theme.Good
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal
import mg.madagestion.ui.theme.Warning

/*
 * Tableau de bord : affichage seulement. Tous les chiffres viennent des mêmes calculs que partout ailleurs
 * (Reports.dashboard, Reports.result, soldes des articles et des factures) ; rien n'est écrit ni recalculé autrement.
 */

private enum class PeriodKind(val label: String) { MONTH("Ce mois"), QUARTER("Ce trimestre"), YEAR("Cette année") }

/** Chiffre d'affaires (comptes 70, comme le tableau de bord d'origine) et résultat d'une période. */
private data class Fig(val ca: BigDecimal, val result: BigDecimal)

private class PeriodRange(
    val label: String,
    val from: LocalDate,
    val to: LocalDate,
    val prevFrom: LocalDate,
    val prevTo: LocalDate,
    val prevLabel: String,
    /** Mois (0 à 11) de l'année en cours couverts par la période. */
    val months: IntRange
)

private fun capitalized(s: String) = s.replaceFirstChar { it.uppercase() }

private fun rangeOf(kind: PeriodKind, today: LocalDate): PeriodRange = when (kind) {
    PeriodKind.MONTH -> {
        val m = YearMonth.from(today)
        val p = m.minusMonths(1)
        PeriodRange(
            capitalized(m.month.getDisplayName(TextStyle.FULL, Locale.FRENCH)) + " ${m.year}",
            m.atDay(1), m.atEndOfMonth(), p.atDay(1), p.atEndOfMonth(), "le mois précédent",
            (m.monthValue - 1)..(m.monthValue - 1)
        )
    }
    PeriodKind.QUARTER -> {
        val q = (today.monthValue - 1) / 3
        val start = LocalDate.of(today.year, q * 3 + 1, 1)
        PeriodRange(
            (if (q == 0) "1er" else "${q + 1}e") + " trimestre ${today.year}",
            start, start.plusMonths(3).minusDays(1), start.minusMonths(3), start.minusDays(1), "le trimestre précédent",
            (q * 3)..(q * 3 + 2)
        )
    }
    PeriodKind.YEAR -> PeriodRange(
        "Année ${today.year}",
        LocalDate.of(today.year, 1, 1), LocalDate.of(today.year, 12, 31),
        LocalDate.of(today.year - 1, 1, 1), LocalDate.of(today.year - 1, 12, 31), "l'année précédente",
        0..11
    )
}

private suspend fun figures(vm: AppViewModel, company: String, from: LocalDate, to: LocalDate): Fig {
    val r = vm.reports.result(company, from, to)
    val ca = r.revenues.filter { it.account.code.startsWith("70") }.sumBd { it.credit.subtract(it.debit) }
    return Fig(ca, r.result)
}

/** « 1,2 M », « 350 k » : pour les étiquettes du graphique. */
private fun compact(v: BigDecimal): String {
    val a = v.abs()
    val sign = if (v.signum() < 0) "−" else ""
    fun one(d: BigDecimal) = a.divide(d, 1, RoundingMode.HALF_UP).toPlainString().replace('.', ',').removeSuffix(",0")
    return when {
        a >= BigDecimal(1_000_000_000) -> sign + one(BigDecimal(1_000_000_000)) + " Md"
        a >= BigDecimal(1_000_000) -> sign + one(BigDecimal(1_000_000)) + " M"
        a >= BigDecimal(1_000) -> sign + a.divide(BigDecimal(1_000), 0, RoundingMode.HALF_UP).toPlainString() + " k"
        else -> sign + a.setScale(0, RoundingMode.HALF_UP).toPlainString()
    }
}

private val OnNavy = Color(0xFFD9E5EF)
private val UpOnNavy = Color(0xFF7EE0B5)
private val DownOnNavy = Color(0xFFFFA39B)

@Composable
fun DashboardScreen(vm: AppViewModel) {
    val company by vm.company.collectAsState()
    val entries by vm.entries.collectAsState()
    val invoices by vm.invoices.collectAsState()
    val allocations by vm.allocations.collectAsState()
    val products by vm.products.collectAsState()
    val parties by vm.thirdParties.collectAsState()

    val today = remember { LocalDate.now() }
    var kind by remember { mutableStateOf(PeriodKind.MONTH) }
    val range = remember(kind) { rangeOf(kind, today) }

    var stats by remember { mutableStateOf<DashboardStats?>(null) }
    var controls by remember { mutableStateOf<List<Control>?>(null) }
    var monthly by remember { mutableStateOf<List<BigDecimal>?>(null) }
    var current by remember { mutableStateOf<Fig?>(null) }
    var previous by remember { mutableStateOf<Fig?>(null) }

    LaunchedEffect(company?.id, entries) {
        val c = company?.id ?: return@LaunchedEffect
        stats = vm.safely { vm.reports.dashboard(c, today.year) }
        controls = vm.safely { vm.controls.runAll(c) }
        monthly = vm.safely {
            (1..12).map { m ->
                val ym = YearMonth.of(today.year, m)
                figures(vm, c, ym.atDay(1), ym.atEndOfMonth()).ca
            }
        }
    }
    LaunchedEffect(company?.id, entries, kind) {
        val c = company?.id ?: return@LaunchedEffect
        current = vm.safely { figures(vm, c, range.from, range.to) }
        previous = vm.safely { figures(vm, c, range.prevFrom, range.prevTo) }
    }

    val open = remember(invoices, allocations) { openAmounts(invoices, allocations) }
    fun late(k: InvoiceKind) = invoices
        .filter { it.kind == k && (open[it.id] ?: BigDecimal.ZERO).signum() > 0 && it.dueDate.isBefore(today) }
        .sortedBy { it.dueDate }
    val lateCustomers = late(InvoiceKind.SALE)
    val lateSuppliers = late(InvoiceKind.PURCHASE)
    val drafts = invoices.count { it.status == DocStatus.DRAFT }
    val s = stats
    val update by vm.updateInfo.collectAsState()
    LaunchedEffect(Unit) { vm.checkForUpdate(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 1000.dp
        val scroll = rememberScrollState()
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 24.dp, end = 30.dp, top = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // En-tête : titre, date et période affichée
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tableau de bord", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Navy)
                        Text(
                            capitalized(today.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH))),
                            color = Muted, fontSize = 13.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PeriodKind.values().forEach { k ->
                            if (k == kind) PrimaryButton(k.label, { kind = k }) else SecondaryButton(k.label, { kind = k })
                        }
                    }
                }

                update?.let { UpdateCard(it) }

                // Saisie rapide
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryButton("Nouvelle vente", { vm.nav.push(Screen.FactureEdit(null, InvoiceKind.SALE)) })
                    PrimaryButton("Nouvel achat", { vm.nav.push(Screen.FactureEdit(null, InvoiceKind.PURCHASE)) })
                    SecondaryButton("Encaisser", { vm.nav.push(Screen.ReglementNew(PaymentDirection.RECEIPT)) })
                    SecondaryButton("Décaisser", { vm.nav.push(Screen.ReglementNew(PaymentDirection.DISBURSEMENT)) })
                    SecondaryButton("Nouvelle écriture", { vm.nav.push(Screen.EcritureEdit(null)) })
                }

                // Le résultat de l'activité, en grand : chiffre d'affaires et résultat de la période
                Adaptive(
                    wide, listOf(2f, 1f),
                    listOf(
                        { m -> HeroCard(range, current, previous, m) },
                        { m -> ControlsCard(vm, controls, lateCustomers.size, lateSuppliers.size, drafts, m) }
                    )
                )

                // Situation : trésorerie, créances, dettes, stock, TVA
                val vat = s?.vatToPay ?: BigDecimal.ZERO
                val treasury = s?.treasury ?: BigDecimal.ZERO
                Adaptive(
                    wide, listOf(1f, 1f, 1f, 1f, 1f),
                    listOf(
                        { m -> KpiTile("Trésorerie", treasury, if (treasury.signum() >= 0) Navy else Danger, Icons.Default.AccountBalanceWallet, m) { vm.nav.push(Screen.Reglements) } },
                        { m -> KpiTile("Créances clients", s?.receivables ?: BigDecimal.ZERO, Navy, Icons.Default.People, m) { vm.nav.push(Screen.Tiers(ThirdPartyType.CUSTOMER)) } },
                        { m -> KpiTile("Dettes fournisseurs", s?.payables ?: BigDecimal.ZERO, Navy, Icons.Default.People, m) { vm.nav.push(Screen.Tiers(ThirdPartyType.SUPPLIER)) } },
                        { m -> KpiTile("Valeur du stock", s?.stockValue ?: BigDecimal.ZERO, Navy, Icons.Default.Inventory, m) { vm.nav.push(Screen.Stocks) } },
                        { m -> KpiTile(if (vat.signum() >= 0) "TVA à décaisser" else "Crédit de TVA", vat.abs(), if (vat.signum() > 0) Warning else Navy, Icons.Default.Receipt, m, null) }
                    )
                )

                // Évolution du CA et état du stock
                Adaptive(
                    wide, listOf(2f, 1f),
                    listOf(
                        { m -> ChartCard(today.year, monthly, range.months, today, m) },
                        { m -> StockPanel(vm, products, m) }
                    )
                )

                // Ce qu'il faut relancer ou payer
                Adaptive(
                    wide, listOf(1f, 1f),
                    listOf(
                        { m -> LateCard("Factures clients en retard", "Aucune facture client en retard ✓", lateCustomers, open, parties, today, vm, m) },
                        { m -> LateCard("Factures fournisseurs échues", "Aucune facture fournisseur échue ✓", lateSuppliers, open, parties, today, vm, m) }
                    )
                )
            }
            VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}

/** Côte à côte sur grand écran, empilé sur petit écran. */
@Composable
private fun Adaptive(wide: Boolean, weights: List<Float>, parts: List<@Composable (Modifier) -> Unit>) {
    if (wide) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            parts.forEachIndexed { i, part -> part(Modifier.weight(weights[i])) }
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            parts.forEach { part -> part(Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun HeroCard(range: PeriodRange, cur: Fig?, prev: Fig?, modifier: Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(20.dp), modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(range.label.uppercase(), color = OnNavy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1.3f)) {
                    Text("CHIFFRE D'AFFAIRES", color = OnNavy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (cur == null) "…" else "${cur.ca.fmt()} Ar",
                        color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold
                    )
                    val (text, color) = deltaText(cur?.ca, prev?.ca, range.prevLabel)
                    Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Column(Modifier.weight(1f)) {
                    Text("RÉSULTAT", color = OnNavy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    val res = cur?.result
                    Text(
                        if (res == null) "…" else "${res.fmt()} Ar",
                        color = when {
                            res == null -> Color.White
                            res.signum() >= 0 -> UpOnNavy
                            else -> DownOnNavy
                        },
                        fontSize = 32.sp, fontWeight = FontWeight.Bold
                    )
                    val margin = if (cur != null && cur.ca.signum() > 0) {
                        "Marge : " + cur.result.multiply(BigDecimal(100)).divide(cur.ca, 1, RoundingMode.HALF_UP)
                            .toPlainString().replace('.', ',') + " % du CA"
                    } else ""
                    Text(margin, color = OnNavy, fontSize = 13.sp)
                }
            }
        }
    }
}

private fun deltaText(cur: BigDecimal?, prev: BigDecimal?, prevLabel: String): Pair<String, Color> {
    if (cur == null || prev == null) return "Calcul en cours…" to OnNavy
    if (prev.signum() == 0) return (if (cur.signum() == 0) "Pas d'activité sur $prevLabel non plus" else "Pas de chiffre d'affaires sur $prevLabel") to OnNavy
    val pct = cur.subtract(prev).multiply(BigDecimal(100)).divide(prev.abs(), 1, RoundingMode.HALF_UP)
    val sign = when {
        pct.signum() > 0 -> "▲ +"
        pct.signum() < 0 -> "▼ "
        else -> "= "
    }
    val color = when {
        pct.signum() > 0 -> UpOnNavy
        pct.signum() < 0 -> DownOnNavy
        else -> OnNavy
    }
    return "$sign${pct.toPlainString().replace('.', ',')} % par rapport à $prevLabel (${prev.fmt()} Ar)" to color
}

@Composable
private fun ControlsCard(vm: AppViewModel, controls: List<Control>?, lateCustomers: Int, lateSuppliers: Int, drafts: Int, modifier: Modifier) {
    val errors = controls?.count { it.severity == Severity.ERROR } ?: 0
    val warns = controls?.count { it.severity == Severity.WARN } ?: 0
    SurfaceCard(onClick = { vm.nav.push(Screen.Controles) }, modifier = modifier) {
        Text("Contrôles et alertes", fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        when {
            controls == null -> Text("Analyse en cours…", color = Muted, fontSize = 13.sp)
            errors > 0 -> Text("$errors erreur(s) d'intégrité à corriger", color = Danger, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            warns > 0 -> Text("$warns alerte(s) à examiner", color = Warning, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            else -> Text("✓ Aucune anomalie détectée", color = Good, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        if (lateCustomers > 0) Text("$lateCustomers facture(s) client en retard", color = Warning, fontSize = 13.sp)
        if (lateSuppliers > 0) Text("$lateSuppliers facture(s) fournisseur échue(s)", color = Warning, fontSize = 13.sp)
        if (drafts > 0) Text("$drafts facture(s) en brouillon", color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun KpiTile(title: String, value: BigDecimal, color: Color, icon: ImageVector, modifier: Modifier, onClick: (() -> Unit)?) {
    SurfaceCard(onClick = onClick, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(Color(0xFFE7F3F2), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Teal)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Muted, fontSize = 12.sp)
                Text("${value.fmt()} Ar", color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChartCard(year: Int, monthly: List<BigDecimal>?, highlight: IntRange, today: LocalDate, modifier: Modifier) {
    SurfaceCard(modifier = modifier) {
        Text("Chiffre d'affaires mensuel $year", fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
        Text("La période affichée en haut est mise en évidence.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        if (monthly == null) {
            Text("Calcul en cours…", color = Muted, fontSize = 13.sp)
            return@SurfaceCard
        }
        val labels = listOf("Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Juil", "Août", "Sep", "Oct", "Nov", "Déc")
        val max = monthly.maxOfOrNull { it.abs() }?.takeIf { it.signum() > 0 } ?: BigDecimal.ONE
        Row(Modifier.fillMaxWidth().height(230.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            monthly.forEachIndexed { i, v ->
                val frac = if (v.signum() > 0) v.divide(max, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0.02f, 1f) else 0f
                val future = i + 1 > today.monthValue
                val barColor = when {
                    i in highlight -> Teal
                    future -> Color(0xFFE3ECEB)
                    else -> Color(0xFFB8D8D5)
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (v.signum() == 0) "" else compact(v),
                        fontSize = 11.sp, color = if (v.signum() < 0) Danger else Muted
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.fillMaxWidth(0.7f).height((170f * frac).dp)
                            .background(barColor, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(labels[i], fontSize = 12.sp, color = if (i in highlight) Teal else Muted,
                        fontWeight = if (i in highlight) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun StockPanel(vm: AppViewModel, products: List<Product>, modifier: Modifier) {
    val stocked = products.filter { it.isStocked && it.active }
    val out = stocked.filter { it.qtyOnHand.signum() <= 0 }
    val top = stocked.filter { it.stockValue.signum() > 0 }.sortedByDescending { it.stockValue }.take(5)
    val topMax = top.firstOrNull()?.stockValue ?: BigDecimal.ONE
    SurfaceCard(onClick = { vm.nav.push(Screen.Stocks) }, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stock", fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, null, tint = Muted)
        }
        Text("${stocked.sumBd { it.stockValue }.fmt()} Ar", color = Navy, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("${stocked.size} article(s) suivi(s)", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        if (out.isEmpty()) {
            Text("✓ Aucun article en rupture", color = Good, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        } else {
            StatusPill("${out.size} article(s) à zéro ou négatif", Danger)
            Spacer(Modifier.height(4.dp))
            out.take(5).forEach { p ->
                Text("• ${p.name} (${p.qtyOnHand.fmtQty()} ${p.unit})", color = Danger, fontSize = 12.sp)
            }
            if (out.size > 5) Text("… et ${out.size - 5} autre(s)", color = Muted, fontSize = 12.sp)
        }
        if (top.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Plus fortes valeurs en stock", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            top.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, fontSize = 12.sp, color = Navy, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("${p.stockValue.fmt()} Ar", fontSize = 12.sp, color = Navy, fontWeight = FontWeight.Medium)
                }
                val frac = p.stockValue.divide(topMax, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0.02f, 1f)
                Box(Modifier.padding(top = 3.dp).fillMaxWidth(frac).height(4.dp).background(Color(0xFFB8D8D5), RoundedCornerShape(2.dp)))
            }
        }
    }
}

@Composable
private fun LateCard(
    title: String, emptyText: String, list: List<Invoice>, open: Map<String, BigDecimal>,
    parties: List<ThirdParty>, today: LocalDate, vm: AppViewModel, modifier: Modifier
) {
    SurfaceCard(modifier = modifier) {
        Text(title, fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
        if (list.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(emptyText, color = Good, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            return@SurfaceCard
        }
        Text("Total : ${list.sumBd { open[it.id] ?: BigDecimal.ZERO }.fmt()} Ar", color = Warning, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        list.take(6).forEach { inv ->
            val days = ChronoUnit.DAYS.between(inv.dueDate, today)
            Row(
                Modifier.fillMaxWidth().clickable { vm.nav.push(Screen.FactureDetail(inv.id)) }.padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(parties.nameOf(inv.thirdPartyId), color = Navy, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    Text("${inv.number ?: "?"} · échue le ${inv.dueDate} ($days j)", color = Muted, fontSize = 12.sp)
                }
                Text("${(open[inv.id] ?: BigDecimal.ZERO).fmt()} Ar", color = Warning, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (list.size > 6) Text("… et ${list.size - 6} autre(s)", color = Muted, fontSize = 12.sp)
    }
}

package mg.madagestion.ui.stock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import java.math.RoundingMode
import mg.madagestion.core.fmt
import mg.madagestion.core.fmtQty
import mg.madagestion.core.sumBd
import mg.madagestion.data.model.Product
import mg.madagestion.data.model.StockMoveType
import mg.madagestion.data.model.StockMovement
import mg.madagestion.ui.AppViewModel
import mg.madagestion.ui.components.DataTable
import mg.madagestion.ui.components.DetailPanel
import mg.madagestion.ui.components.KeyValue
import mg.madagestion.ui.components.MetricTile
import mg.madagestion.ui.components.PillRow
import mg.madagestion.ui.components.PrimaryButton
import mg.madagestion.ui.components.ScreenHeader
import mg.madagestion.ui.components.SearchField
import mg.madagestion.ui.components.StatusPill
import mg.madagestion.ui.components.SurfaceCard
import mg.madagestion.ui.components.TableColumn
import mg.madagestion.ui.components.TabsRow
import mg.madagestion.ui.format.label
import mg.madagestion.ui.navigation.Screen
import mg.madagestion.ui.theme.Danger
import mg.madagestion.ui.theme.Good
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Warning

/*
 * Stocks en tableaux triables, avec recherche, filtres et volet de détail.
 * Affichage seulement : les soldes viennent des articles et mouvements existants, la modification passe par les écrans d'origine.
 */

private fun cump(p: Product): BigDecimal =
    if (p.qtyOnHand.signum() > 0) p.stockValue.divide(p.qtyOnHand, 0, RoundingMode.HALF_UP) else BigDecimal.ZERO

private fun inRupture(p: Product) = p.isStocked && p.active && p.qtyOnHand.signum() <= 0

@Composable
fun StocksScreen(vm: AppViewModel) {
    val products by vm.products.collectAsState()
    val movements by vm.movements.collectAsState()
    var tab by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Stocks", { vm.nav.pop() }) {
            if (tab == 0) PrimaryButton("Nouvel article", { vm.nav.push(Screen.ArticleEdit(null)) })
            Spacer(Modifier.width(12.dp))
        }
        TabsRow(listOf("Articles", "Mouvements"), tab) { tab = it }
        if (tab == 0) ArticlesTab(vm, products, movements) else MovementsTab(vm, products, movements)
    }
}

@Composable
private fun ArticlesTab(vm: AppViewModel, products: List<Product>, movements: List<StockMovement>) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var sortIndex by remember { mutableStateOf(0) }
    var ascending by remember { mutableStateOf(true) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    val stocked = products.filter { it.isStocked }
    val ruptures = products.count { inRupture(it) }
    val q = query.trim()
    val rows = products.filter { p ->
        (q.isEmpty() || p.name.contains(q, ignoreCase = true) || p.sku.contains(q, ignoreCase = true)) &&
            when (filter) {
                1 -> p.isStocked && p.qtyOnHand.signum() > 0
                2 -> inRupture(p)
                3 -> !p.isStocked
                4 -> !p.active
                else -> true
            }
    }

    val columns = listOf(
        TableColumn<Product>("Article", 3f, comparator = Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }) { p ->
            Column {
                Text(p.name, fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp, maxLines = 1)
                if (p.sku.isNotBlank()) Text(p.sku, color = Muted, fontSize = 11.sp)
            }
        },
        TableColumn<Product>("Quantité", 1.4f, true, Comparator { a, b -> a.qtyOnHand.compareTo(b.qtyOnHand) }) { p ->
            if (p.isStocked) {
                Text("${p.qtyOnHand.fmtQty()} ${p.unit}", fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    color = if (p.qtyOnHand.signum() <= 0) Danger else Navy)
            } else Text("—", color = Muted)
        },
        TableColumn<Product>("CUMP", 1.3f, true, Comparator { a, b -> cump(a).compareTo(cump(b)) }) { p ->
            Text(if (p.isStocked) "${cump(p).fmt()} Ar" else "—", color = Muted, fontSize = 13.sp)
        },
        TableColumn<Product>("Valeur du stock", 1.6f, true, Comparator { a, b -> a.stockValue.compareTo(b.stockValue) }) { p ->
            Text(if (p.isStocked) "${p.stockValue.fmt()} Ar" else "—", color = Navy, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        },
        TableColumn<Product>("Prix de vente", 1.4f, true, Comparator { a, b -> a.salePrice.compareTo(b.salePrice) }) { p ->
            Text("${p.salePrice.fmt()} Ar", color = Muted, fontSize = 13.sp)
        },
        TableColumn<Product>("État", 1.2f) { p ->
            when {
                !p.active -> StatusPill("Inactif", Warning)
                !p.isStocked -> StatusPill("Service", Muted)
                p.qtyOnHand.signum() <= 0 -> StatusPill("Rupture", Danger)
                else -> StatusPill("En stock", Good)
            }
        }
    )

    val selected = products.firstOrNull { it.id == selectedId }
    Row(
        Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("Valeur du stock", products.sumBd { it.stockValue }, Modifier.weight(1f))
                SurfaceCard(modifier = Modifier.weight(1f)) {
                    Text("Articles suivis en stock", color = Muted, fontSize = 11.sp)
                    Text("${stocked.size}", color = Navy, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                SurfaceCard(modifier = Modifier.weight(1f)) {
                    Text("À zéro ou négatifs", color = Muted, fontSize = 11.sp)
                    Text("$ruptures", color = if (ruptures > 0) Danger else Good, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SearchField(query, { query = it }, "Rechercher un article ou une référence", Modifier.width(340.dp))
                PillRow(listOf("Tous", "En stock", "À zéro ou négatif", "Services", "Inactifs"), filter) { filter = it }
            }
            DataTable(
                columns = columns, rows = rows, rowKey = { it.id }, selectedKey = selectedId,
                onRowClick = { selectedId = if (selectedId == it.id) null else it.id },
                sortIndex = sortIndex, sortAscending = ascending,
                onSort = { i -> if (sortIndex == i) ascending = !ascending else { sortIndex = i; ascending = true } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                emptyText = if (products.isEmpty()) "Aucun article. Créez vos articles puis entrez le stock initial par un ajustement." else "Aucun article ne correspond."
            )
        }
        if (selected != null) {
            DetailPanel(selected.name, listOfNotNull(selected.sku.ifBlank { null }, selected.unit).joinToString(" · "),
                { selectedId = null }, Modifier.width(390.dp).fillMaxHeight()) {
                ProductPanel(vm, selected, movements)
            }
        }
    }
}

@Composable
private fun ProductPanel(vm: AppViewModel, p: Product, movements: List<StockMovement>) {
    if (p.isStocked) {
        KeyValue("Quantité en stock", "${p.qtyOnHand.fmtQty()} ${p.unit}")
        KeyValue("Coût moyen pondéré (CUMP)", "${cump(p).fmt()} Ar")
        KeyValue("Valeur du stock", "${p.stockValue.fmt()} Ar")
    } else {
        Text("Article non stocké (service).", color = Muted, fontSize = 13.sp)
    }
    KeyValue("Prix d'achat", "${p.purchasePrice.fmt()} Ar")
    KeyValue("Prix de vente", "${p.salePrice.fmt()} Ar")
    if (inRupture(p)) StatusPill("Article à zéro ou négatif", Danger)
    PrimaryButton("Modifier l'article ou ajuster le stock", { vm.nav.push(Screen.ArticleEdit(p.id)) }, Modifier.fillMaxWidth())

    if (p.isStocked) {
        Spacer(Modifier.height(4.dp))
        Text("Derniers mouvements", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp)
        val own = movements.filter { it.productId == p.id }.take(12)
        if (own.isEmpty()) Text("Aucun mouvement.", color = Muted, fontSize = 12.sp)
        own.forEach { m ->
            Row(
                Modifier.fillMaxWidth()
                    .then(m.entryId?.let { eid -> Modifier.clickable { vm.nav.push(Screen.EcritureDetail(eid)) } } ?: Modifier)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${m.date} · ${m.type.label()}", color = Navy, fontSize = 12.sp)
                    if (m.note.isNotBlank()) Text(m.note, color = Muted, fontSize = 11.sp, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text((if (m.qty.signum() > 0) "+" else "") + m.qty.fmtQty(), fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        color = if (m.qty.signum() >= 0) Good else Danger)
                    Text("${m.value.fmt()} Ar", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun MovementsTab(vm: AppViewModel, products: List<Product>, movements: List<StockMovement>) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var sortIndex by remember { mutableStateOf(0) }
    var ascending by remember { mutableStateOf(false) }
    val names = remember(products) { products.associate { it.id to it.name } }

    val q = query.trim()
    val rows = movements.filter { m ->
        (q.isEmpty() || (names[m.productId] ?: "").contains(q, ignoreCase = true) || m.note.contains(q, ignoreCase = true)) &&
            when (filter) {
                1 -> m.type == StockMoveType.RECEIPT
                2 -> m.type == StockMoveType.ISSUE
                3 -> m.type == StockMoveType.ADJUSTMENT
                else -> true
            }
    }

    val columns = listOf(
        TableColumn<StockMovement>("Date", 1.2f, comparator = Comparator { a, b -> a.date.compareTo(b.date) }) { m ->
            Text(m.date.toString(), color = Navy, fontSize = 13.sp)
        },
        TableColumn<StockMovement>("Article", 3f, comparator = Comparator { a, b ->
            (names[a.productId] ?: "").compareTo(names[b.productId] ?: "", ignoreCase = true)
        }) { m ->
            Text(names[m.productId] ?: "Article", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
        },
        TableColumn<StockMovement>("Type", 1.3f, comparator = Comparator { a, b -> a.type.compareTo(b.type) }) { m ->
            Text(m.type.label(), color = Muted, fontSize = 13.sp)
        },
        TableColumn<StockMovement>("Quantité", 1.2f, true, Comparator { a, b -> a.qty.compareTo(b.qty) }) { m ->
            Text((if (m.qty.signum() > 0) "+" else "") + m.qty.fmtQty(), fontWeight = FontWeight.Bold, fontSize = 14.sp,
                color = if (m.qty.signum() >= 0) Good else Danger)
        },
        TableColumn<StockMovement>("Valeur", 1.5f, true, Comparator { a, b -> a.value.compareTo(b.value) }) { m ->
            Text("${m.value.fmt()} Ar", color = Navy, fontSize = 13.sp)
        },
        TableColumn<StockMovement>("Note", 2.5f) { m ->
            Text(m.note, color = Muted, fontSize = 12.sp, maxLines = 1)
        }
    )

    Column(
        Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SearchField(query, { query = it }, "Rechercher un article ou une note", Modifier.width(340.dp))
            PillRow(listOf("Tous", "Entrées", "Sorties", "Ajustements"), filter) { filter = it }
        }
        Text("Cliquez un mouvement pour ouvrir son écriture comptable.", color = Muted, fontSize = 12.sp)
        DataTable(
            columns = columns, rows = rows, rowKey = { it.id }, selectedKey = null,
            onRowClick = { m -> m.entryId?.let { vm.nav.push(Screen.EcritureDetail(it)) } },
            sortIndex = sortIndex, sortAscending = ascending,
            onSort = { i -> if (sortIndex == i) ascending = !ascending else { sortIndex = i; ascending = i != 0 } },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            emptyText = if (movements.isEmpty()) "Aucun mouvement de stock." else "Aucun mouvement ne correspond."
        )
    }
}

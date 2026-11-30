package mg.madagestion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mg.madagestion.data.model.ThirdPartyType
import mg.madagestion.ui.navigation.Navigator
import mg.madagestion.ui.navigation.Screen
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal

class MenuItem(val label: String, val icon: ImageVector, val root: Screen, val group: String, val shortcut: String? = null)

/** Volets du menu latéral. L'ordre des neuf premiers donne les raccourcis Ctrl+1 à Ctrl+9. */
object Menu {
    val items = listOf(
        MenuItem("Accueil", Icons.Default.Home, Screen.Home, "Gestion", "Ctrl+1"),
        MenuItem("Ventes", Icons.Default.PointOfSale, Screen.Factures(true), "Gestion", "Ctrl+2"),
        MenuItem("Achats", Icons.Default.ShoppingCart, Screen.Factures(false), "Gestion", "Ctrl+3"),
        MenuItem("Règlements", Icons.Default.AccountBalanceWallet, Screen.Reglements, "Gestion", "Ctrl+4"),
        MenuItem("Stocks", Icons.Default.Inventory, Screen.Stocks, "Stocks et tiers", "Ctrl+5"),
        MenuItem("Tiers", Icons.Default.People, Screen.Tiers(ThirdPartyType.CUSTOMER), "Stocks et tiers", "Ctrl+6"),
        MenuItem("Comptabilité", Icons.Default.AccountBalance, Screen.Compta, "Comptabilité", "Ctrl+7"),
        MenuItem("Rapports", Icons.Default.BarChart, Screen.Rapports, "Comptabilité", "Ctrl+8"),
        MenuItem("Contrôles", Icons.Default.CheckCircle, Screen.Controles, "Comptabilité", "Ctrl+9"),
        MenuItem("Paramètres", Icons.Default.Settings, Screen.Reglages, "Application", "Ctrl+,")
    )

    /** Même volet ? (Ventes et Achats, Clients et Fournisseurs partagent un écran mais pas le même volet.) */
    private fun same(a: Screen, b: Screen): Boolean = when (a) {
        is Screen.Factures -> b is Screen.Factures && a.sale == b.sale
        is Screen.Tiers -> b is Screen.Tiers
        else -> a == b
    }

    /** Le volet de la pile de navigation actuelle. */
    fun selected(nav: Navigator): MenuItem? {
        val top = nav.stack.getOrNull(1) ?: nav.stack.first()
        return items.firstOrNull { same(it.root, top) }
    }

    /**
     * Ctrl+N : crée un nouvel élément selon l'écran affiché (facture, achat, règlement, article, tiers, écriture).
     * Avec [alternate] (Ctrl+Maj+N) : un décaissement sur l'écran des règlements. Renvoie false si rien à créer ici.
     */
    fun create(nav: Navigator, alternate: Boolean = false): Boolean {
        val screen = nav.current
        val target: Screen = when (screen) {
            is Screen.Factures -> Screen.FactureEdit(null, if (screen.sale) mg.madagestion.data.model.InvoiceKind.SALE else mg.madagestion.data.model.InvoiceKind.PURCHASE)
            Screen.Reglements -> Screen.ReglementNew(
                if (alternate) mg.madagestion.data.model.PaymentDirection.DISBURSEMENT else mg.madagestion.data.model.PaymentDirection.RECEIPT
            )
            Screen.Stocks -> Screen.ArticleEdit(null)
            is Screen.Tiers -> Screen.TiersEdit(null, screen.type)
            Screen.Compta -> Screen.EcritureEdit(null)
            else -> return false
        }
        nav.push(target)
        return true
    }

    /** Ouvre un volet : on repart de l'Accueil, le bouton Retour y ramène. */
    fun go(nav: Navigator, item: MenuItem) {
        if (nav.stack.size == 1 && nav.current == item.root) return
        nav.root(Screen.Home)
        if (item.root != Screen.Home) nav.push(item.root)
    }
}

@Composable
fun SideMenu(nav: Navigator, expanded: Boolean, onToggle: () -> Unit) {
    val selected = Menu.selected(nav)
    Column(
        Modifier
            .width(if (expanded) 236.dp else 72.dp)
            .fillMaxHeight()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        MenuRow(Icons.Default.Menu, if (expanded) "Réduire le menu" else "", null, false, expanded, onToggle)
        Spacer(Modifier.height(6.dp))
        var lastGroup: String? = null
        Menu.items.forEach { item ->
            if (item.group != lastGroup) {
                if (expanded) {
                    Text(
                        item.group.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Muted,
                        modifier = Modifier.padding(start = 12.dp, top = 14.dp, bottom = 4.dp)
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                }
                lastGroup = item.group
            }
            MenuRow(item.icon, item.label, item.shortcut, item === selected, expanded) { Menu.go(nav, item) }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, shortcut: String?, selected: Boolean, expanded: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFFE7F3F2) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Teal else Navy, modifier = Modifier.size(22.dp))
        if (expanded) {
            Spacer(Modifier.width(12.dp))
            Text(
                label, fontSize = 14.sp, color = if (selected) Teal else Navy,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f)
            )
            if (shortcut != null) Text(shortcut, fontSize = 10.sp, color = Muted)
        }
    }
}

package mg.madagestion.ui.components

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mg.madagestion.ui.theme.Muted
import mg.madagestion.ui.theme.Navy
import mg.madagestion.ui.theme.Teal

/** Colonne d'un tableau. Sans [comparator], la colonne n'est pas triable. */
class TableColumn<T>(
    val title: String,
    val weight: Float,
    val alignEnd: Boolean = false,
    val comparator: Comparator<T>? = null,
    val cell: @Composable (T) -> Unit
)

/**
 * Tableau pour grand écran : en-têtes cliquables pour trier, lignes cliquables, ligne sélectionnée en surbrillance,
 * barre de défilement. Affichage seulement : il ne modifie jamais les données.
 */
@Composable
fun <T> DataTable(
    columns: List<TableColumn<T>>,
    rows: List<T>,
    rowKey: (T) -> Any,
    selectedKey: Any?,
    onRowClick: (T) -> Unit,
    sortIndex: Int,
    sortAscending: Boolean,
    onSort: (Int) -> Unit,
    modifier: Modifier = Modifier,
    emptyText: String = "Aucun résultat."
) {
    val comparator = columns.getOrNull(sortIndex)?.comparator
    val sorted = if (comparator == null) rows else rows.sortedWith(if (sortAscending) comparator else comparator.reversed())

    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White)) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFFEEF3F7)).padding(start = 16.dp, end = 28.dp, top = 11.dp, bottom = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            columns.forEachIndexed { i, col ->
                Row(
                    Modifier.weight(col.weight).then(if (col.comparator != null) Modifier.clickable { onSort(i) } else Modifier),
                    horizontalArrangement = if (col.alignEnd) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(col.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Muted)
                    if (i == sortIndex && col.comparator != null) {
                        Text(if (sortAscending) "  ▲" else "  ▼", fontSize = 10.sp, color = Teal)
                    }
                }
            }
        }
        if (sorted.isEmpty()) {
            Text(emptyText, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(20.dp))
        }
        val state = rememberLazyListState()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = state) {
                itemsIndexed(sorted, key = { _, r -> rowKey(r) }) { index, r ->
                    val selected = rowKey(r) == selectedKey
                    Row(
                        Modifier.fillMaxWidth()
                            .background(
                                when {
                                    selected -> Color(0xFFE7F3F2)
                                    index % 2 == 1 -> Color(0xFFFAFBFC)
                                    else -> Color.White
                                }
                            )
                            .clickable { onRowClick(r) }
                            .padding(start = 16.dp, end = 28.dp, top = 10.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        columns.forEach { col ->
                            Box(
                                Modifier.weight(col.weight),
                                contentAlignment = if (col.alignEnd) Alignment.CenterEnd else Alignment.CenterStart
                            ) { col.cell(r) }
                        }
                    }
                }
            }
            VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Close, contentDescription = "Effacer") }
        },
        modifier = modifier
    )
}

/** Filtres rapides en boutons arrondis. */
@Composable
fun PillRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEachIndexed { i, label ->
            val isSelected = i == selected
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (isSelected) Navy else Color.White)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    label, fontSize = 13.sp, color = if (isSelected) Color.White else Navy,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

/** Volet de détail à droite d'un tableau : fiche de la ligne sélectionnée. */
@Composable
fun DetailPanel(title: String, subtitle: String, onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 12.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 4.dp)) {
                    Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Navy)
                    if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp, color = Muted)
                }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Fermer le volet", tint = Muted) }
            }
            val scroll = rememberScrollState()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 18.dp, end = 22.dp, top = 8.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
                VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
        }
    }
}

package com.finanzas.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finanzas.app.data.Categories
import com.finanzas.app.data.TxType

fun groupEmoji(group: String): String = when (group) {
    Categories.NEEDS -> "🏠"
    Categories.WANTS -> "🎉"
    Categories.SAVINGS -> "🏦"
    Categories.OTHER -> "🔁"
    "Ingresos" -> "💰"
    else -> "📌"
}

/**
 * Menú de categorías por secciones: primero se ven solo Necesidades / Gustos / Ahorro / Otras,
 * y al tocar una se despliegan sus categorías.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDropdown(type: TxType, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val groups: List<Pair<String, List<String>>> =
        if (type == TxType.INCOME) {
            listOf("Ingresos" to Categories.income)
        } else {
            Categories.expenseGroups.map { it.key to it.value } +
                (Categories.OTHER to Categories.expenseOther)
        }
    val currentGroup = groups.firstOrNull { selected in it.second }?.first
    var openGroup by remember(expanded) { mutableStateOf(if (groups.size == 1) groups[0].first else currentGroup) }
    val groupLabel = if (type == TxType.EXPENSE) Categories.groupOf(selected)?.let { "  ·  $it" } ?: "" else ""

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = if (selected.isBlank()) "Elige una categoría" else "${categoryEmoji(selected, type)}  ${Categories.shortName(selected)}$groupLabel",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Categoría") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            groups.forEach { (group, cats) ->
                val open = openGroup == group
                if (groups.size > 1) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                "${groupEmoji(group)}  $group",
                                fontWeight = FontWeight.Bold,
                                color = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        trailingIcon = { Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null) },
                        onClick = { openGroup = if (open) null else group },
                    )
                }
                if (open) {
                    cats.forEach { c ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${categoryEmoji(c, type)}  ${Categories.shortName(c)}",
                                    fontWeight = if (c == selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = { onSelect(c); expanded = false },
                            modifier = Modifier.padding(start = if (groups.size > 1) 20.dp else 0.dp),
                        )
                    }
                }
            }
        }
    }
}

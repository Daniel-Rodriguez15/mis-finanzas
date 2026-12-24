package com.finanzas.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finanzas.app.data.Account
import com.finanzas.app.data.Categories
import com.finanzas.app.data.Movement
import com.finanzas.app.data.TxType
import java.time.YearMonth

@Composable
fun SummaryScreen(month: YearMonth, onMonthChange: (YearMonth) -> Unit, allMovements: List<Movement>, accounts: List<Account> = emptyList(), balances: Map<Long, Long> = emptyMap()) {
    val movements = remember(allMovements, accounts) { ownMovements(allMovements, accounts) }
    val saved = savedInCajitas(accounts, balances)
    val cajitas = accounts.filter { it.parentId != null && !it.isCredit && it.countsInTotal }.map { accountLabel(it, accounts) to (balances[it.id] ?: 0) }
        .filter { it.second > 0 }.sortedByDescending { it.second }
    val expenses = remember(movements) { movements.filter { it.type == TxType.EXPENSE } }
    val sections = remember(expenses) {
        Categories.expenseGroups.keys.map { g -> g to expenses.filter { Categories.groupOf(it.category) == g }.sumOf { it.amountCents } }
    }
    val unsorted = remember(expenses) { expenses.filter { Categories.groupOf(it.category) == null }.sumOf { it.amountCents } }
    fun breakdown(type: TxType, key: (Movement) -> String) = movements
        .filter { it.type == type }
        .groupBy(key)
        .map { (k, v) -> k to v.sumOf { it.amountCents } }
        .sortedByDescending { it.second }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text("Resumen", style = MaterialTheme.typography.headlineLarge) }
        item { MonthSelector(month, onMonthChange) }
        item { SectionsCard(sections, unsorted) }
        if (saved > 0) item { BreakdownCard("Ahorrado hoy en cajitas", cajitas, SavingsColor, emoji = { "🫙" }) }
        item {
            BreakdownCard("Gastos por categoría", breakdown(TxType.EXPENSE) { it.category.ifBlank { "Sin categoría" } }, ExpenseColor, emoji = { categoryEmoji(it, TxType.EXPENSE) })
        }
        item {
            BreakdownCard("Ingresos por categoría", breakdown(TxType.INCOME) { it.category.ifBlank { "Sin categoría" } }, IncomeColor, emoji = { categoryEmoji(it, TxType.INCOME) })
        }
        item { BreakdownCard("Gastos por origen", breakdown(TxType.EXPENSE) { it.source }, MaterialTheme.colorScheme.primary) }
    }
}

/** Dona animada con Necesidades / Gustos / Ahorro y la meta 50/30/20. */
@Composable
private fun SectionsCard(sections: List<Pair<String, Long>>, unsorted: Long) {
    val total = sections.sumOf { it.second } + unsorted
    val colors = sections.map { sectionColor(it.first) }
    val unsortedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(total) { sweep.snapTo(0f); sweep.animateTo(1f, Motion.counter()) }
    val targets = mapOf(Categories.NEEDS to 50, Categories.WANTS to 30, Categories.SAVINGS to 20)

    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("¿En qué se va tu plata?", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(124.dp)) {
                        val stroke = 18.dp.toPx()
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        val topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2)
                        drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                        if (total > 0) {
                            var start = -90f
                            (sections.mapIndexed { i, (_, v) -> v to colors[i] } + (unsorted to unsortedColor)).forEach { (v, c) ->
                                val angle = 360f * v / total * sweep.value
                                if (angle > 0f) {
                                    drawArc(c, start, (angle - 2f).coerceAtLeast(0.5f), false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                                }
                                start += angle
                            }
                        }
                    }
                    Column(Modifier.width(82.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Gastaste", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AnimatedMoney(total / 100 * 100, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sections.forEachIndexed { i, (name, v) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(colors[i], CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                Text("${percentLabel(v, total)} · meta ${targets[name]}%", style = MaterialTheme.typography.labelSmall.money(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (unsorted > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(unsortedColor, CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Sin sección", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                Text(percentLabel(unsorted, total), style = MaterialTheme.typography.labelSmall.money(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownCard(title: String, data: List<Pair<String, Long>>, color: Color, emoji: ((String) -> String)? = null) {
    val total = data.sumOf { it.second }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                AnimatedMoney(total, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (total == 0L) {
                Text("Sin datos este mes", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            } else data.forEach { (name, cents) ->
                val pct = cents.toFloat() / total
                val animated by animateFloatAsState(pct, Motion.smooth(), label = "bar")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text((emoji?.invoke(name)?.let { "$it  " } ?: "") + name, style = MaterialTheme.typography.bodyMedium)
                        Text("${formatMoney(cents)} · ${percentLabel(cents, total)}", style = MaterialTheme.typography.bodyMedium.money())
                    }
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(color.copy(alpha = 0.15f))) {
                        Box(Modifier.fillMaxWidth(animated).height(8.dp).clip(CircleShape).background(color))
                    }
                }
            }
        }
    }
}

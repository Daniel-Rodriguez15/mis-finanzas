package com.finanzas.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.finanzas.app.data.Account
import com.finanzas.app.data.Movement
import com.finanzas.app.data.TxType
import java.time.LocalTime
import java.time.YearMonth

@Composable
fun HomeScreen(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    movements: List<Movement>,
    pending: List<Movement>,
    accounts: List<Account>,
    balances: Map<Long, Long>,
    listenerEnabled: Boolean,
    accountFilter: Long?,
    onClearFilter: () -> Unit,
    onClick: (Movement) -> Unit,
    onAccountsClick: () -> Unit,
    duplicates: List<Pair<Movement, Movement>> = emptyList(),
    onMergePair: (Pair<Movement, Movement>) -> Unit = {},
    onDismissPair: (Movement) -> Unit = {},
    selected: Set<Long> = emptySet(),
    onLongPress: (Movement) -> Unit = {},
    onClearSelection: () -> Unit = {},
    merchants: Map<String, com.finanzas.app.data.Merchant> = emptyMap(),
) {
    val inPairs = remember(duplicates) { duplicates.flatMap { listOf(it.first.id, it.second.id) }.toSet() }
    val pendingSolo = remember(pending, inPairs) { pending.filter { it.id !in inPairs } }
    val selecting = selected.isNotEmpty()
    val rowClick: (Movement) -> Unit = { m -> if (selecting) onLongPress(m) else onClick(m) }
    // Se recalculan solo cuando cambian los datos, no en cada redibujo.
    val accountNames = remember(accounts) { accounts.associate { it.id to accountLabel(it, accounts) } }
    // Al ver una sola cuenta se suma todo lo suyo; en general, solo lo tuyo.
    val own = remember(movements, accounts, accountFilter) { if (accountFilter != null) movements else ownMovements(movements, accounts) }
    val income = remember(own) { own.filter { it.type == TxType.INCOME }.sumOf { it.amountCents } }
    val expense = remember(own) { own.filter { it.type == TxType.EXPENSE }.sumOf { it.amountCents } }
    val grouped = remember(movements) { movements.filter { !it.needsReview }.groupBy { it.localDate() } }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") { Header() }
        if (selecting) {
            item(key = "selbar") {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large)
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (selected.size == 1) "1 seleccionado · elige otro para juntar" else "${selected.size} seleccionados",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.TextButton(onClick = onClearSelection) { Text("Cancelar") }
                }
            }
        }
        if (!listenerEnabled) item(key = "perm") { PermissionCard() }
        item(key = "hero") { HeroCard(accounts, balances, onAccountsClick) }

        duplicates.forEach { pair ->
            item(key = "dup${pair.first.id}") {
                DuplicateCard(pair, accountNames, { onMergePair(pair) }, { onDismissPair(pair.first) }, Modifier.animateItem())
            }
        }
        if (pendingSolo.isNotEmpty()) {
            item(key = "pendingTitle") {
                Column(Modifier.animateItem()) {
                    SectionTitle("Por clasificar", pendingSolo.size.toString(), MaterialTheme.colorScheme.tertiary)
                    Text(
                        "Toca para clasificar · mantén presionado para seleccionar y juntar duplicados",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "pendingList") {
                MovementGroup(pendingSolo, accountNames, rowClick, Modifier.animateItem(), selected, onLongPress, merchants)
            }
        }

        item(key = "month") { MonthSelector(month, onMonthChange) }
        item(key = "flow") { FlowCard(income, expense) }
        if (accountFilter != null) {
            item(key = "filter") {
                InputChip(
                    selected = true,
                    onClick = onClearFilter,
                    label = { Text("Solo: ${accountNames[accountFilter] ?: "cuenta"}") },
                    trailingIcon = { Icon(Icons.Filled.Close, "Quitar filtro", Modifier.size(16.dp)) },
                )
            }
        }
        if (grouped.isEmpty()) {
            item(key = "empty") { EmptyState() }
        }
        grouped.forEach { (date, list) ->
            item(key = "d$date", contentType = "day") {
                Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dayLabel(date), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val dayNet = list.sumOf { when (it.type) { TxType.INCOME -> it.amountCents; TxType.EXPENSE -> -it.amountCents; else -> 0 } }
                        if (dayNet != 0L) {
                            Text(
                                (if (dayNet > 0) "+" else "-") + formatMoney(dayNet),
                                style = MaterialTheme.typography.labelLarge.money(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    MovementGroup(list, accountNames, rowClick, selected = selected, onLongPress = onLongPress, merchants = merchants)
                }
            }
        }
    }
}

@Composable
private fun Header() {
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Buenos días"
        in 12..18 -> "Buenas tardes"
        else -> "Buenas noches"
    }
    Column(Modifier.padding(top = 8.dp)) {
        Text(greeting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Mis finanzas", style = MaterialTheme.typography.headlineLarge)
    }
}

/** Tarjeta principal con degradado: primero lo disponible (lo que puedes gastar), luego ahorro, total, deuda y cuentas. */
@Composable
private fun HeroCard(accounts: List<Account>, balances: Map<Long, Long>, onClick: () -> Unit) {
    val parents = accounts.filter { it.parentId == null && !it.isCredit }
    val total = parents.sumOf { accountTotal(it, accounts, balances) }
    val debt = totalDebt(accounts, balances)
    val saved = savedInCajitas(accounts, balances)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brand.HeroGradient)
            .drawBehind {
                // Círculos decorativos
                drawCircle(Color.White.copy(alpha = 0.06f), radius = size.width * 0.45f, center = Offset(size.width * 1.0f, 0f))
                drawCircle(Brand.Mint.copy(alpha = 0.10f), radius = size.width * 0.28f, center = Offset(size.width * 0.85f, size.height))
            }
            .pressable(onClick),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Disponible", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.75f))
            AnimatedMoney(total - saved, style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
            if (saved > 0) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    HeroAmount("🐷 Ahorrado en cajitas", saved, Modifier.weight(1f))
                    HeroAmount("Total", total, Modifier.weight(1f))
                }
            }
            if (debt > 0) {
                Box(
                    Modifier.background(Brand.Coral.copy(alpha = 0.18f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("Debes ${formatMoney(debt)} en créditos", style = MaterialTheme.typography.labelMedium.money(), color = Color(0xFFFFC9C9))
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(parents, key = { it.id }) { a ->
                    val t = balances[a.id] ?: 0
                    val kept = accountTotal(a, accounts, balances) - t
                    Column(
                        Modifier
                            .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AccountLogo(a, 18.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(a.name, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                            if (a.isPrimary) {
                                Spacer(Modifier.width(3.dp))
                                Icon(Icons.Filled.Star, "Principal", Modifier.size(12.dp), tint = Brand.Mint)
                            }
                        }
                        Text(
                            (if (t < 0) "-" else "") + formatMoney(t),
                            style = MaterialTheme.typography.titleSmall.money(),
                            color = Color.White,
                        )
                        if (saved > 0) Text(
                            if (kept > 0) "🐷 ${formatMoney(kept)}" else "",
                            style = MaterialTheme.typography.labelSmall.money(),
                            color = Color.White.copy(alpha = 0.75f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAmount(label: String, cents: Long, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        AnimatedMoney(cents, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

/** Entró / salió del mes con una barra que muestra cuánto de lo que entró ya salió. */
@Composable
private fun FlowCard(income: Long, expense: Long) {
    val balance = income - expense
    val ratio = if (income > 0) (expense.toFloat() / income).coerceIn(0f, 1f) else if (expense > 0) 1f else 0f
    val animated by animateFloatAsState(ratio, Motion.smooth(), label = "ratio")
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FlowAmount("↓  Entró", income, IncomeColor, Modifier.weight(1f))
                FlowAmount("↑  Salió", expense, ExpenseColor, Modifier.weight(1f), Alignment.End)
            }
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(IncomeColor.copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxWidth(animated).height(10.dp).clip(CircleShape).background(ExpenseColor))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Balance del mes", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AnimatedMoney(
                    balance,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (balance < 0) ExpenseColor else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    prefix = if (balance > 0) "+" else "",
                )
            }
        }
    }
}

@Composable
private fun FlowAmount(label: String, cents: Long, color: Color, modifier: Modifier = Modifier, align: Alignment.Horizontal = Alignment.Start) {
    Column(modifier, horizontalAlignment = align) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
        AnimatedMoney(cents, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SectionTitle(title: String, badge: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.background(color, CircleShape).padding(horizontal = 9.dp, vertical = 2.dp)) {
            Text(badge, color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Varios movimientos dentro de una sola tarjeta, separados por líneas finas. */
@Composable
private fun MovementGroup(
    list: List<Movement>,
    accountNames: Map<Long, String>,
    onClick: (Movement) -> Unit,
    modifier: Modifier = Modifier,
    selected: Set<Long> = emptySet(),
    onLongPress: ((Movement) -> Unit)? = null,
    merchants: Map<String, com.finanzas.app.data.Merchant> = emptyMap(),
) {
    Card(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        list.forEachIndexed { i, m ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 70.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            MovementRow(m, accountNames, onClick, m.id in selected, onLongPress, m.merchant?.let(merchants::get))
        }
    }
}

@Composable
private fun MovementRow(
    m: Movement,
    accountNames: Map<Long, String>,
    onClick: (Movement) -> Unit,
    isSelected: Boolean = false,
    onLongPress: ((Movement) -> Unit)? = null,
    merchant: com.finanzas.app.data.Merchant? = null,
) {
    val (sign, color) = when (m.type) {
        TxType.INCOME -> "+" to IncomeColor
        TxType.EXPENSE -> "-" to MaterialTheme.colorScheme.onSurface
        TxType.TRANSFER -> "" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val section = com.finanzas.app.data.Categories.groupOf(m.category)
    val tint = when {
        m.needsReview -> MaterialTheme.colorScheme.tertiary
        m.type == TxType.INCOME -> IncomeColor
        section != null -> sectionColor(section)
        else -> MaterialTheme.colorScheme.outline
    }
    val title = remember(m, merchant) { merchant?.name ?: displayTitle(m) }
    val detail = when {
        m.needsReview -> "Toca para clasificar"
        m.type == TxType.TRANSFER ->
            "${m.accountId?.let(accountNames::get) ?: "?"} → ${m.toAccountId?.let(accountNames::get) ?: "?"}"
        else -> m.category.ifBlank { "Sin categoría" }
    }
    // No repetir lo mismo en las dos líneas ("Comida / Comida").
    val subtitle = when {
        detail != title -> detail
        m.type == TxType.TRANSFER -> "Entre tus cuentas"
        else -> m.accountId?.let(accountNames::get) ?: m.source
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .pressable(onClick = { onClick(m) }, onLongClick = onLongPress?.let { { it(m) } })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (merchant != null && !isSelected) {
            MerchantLogo(merchant, 42.dp)
        } else Box(
            Modifier.size(42.dp).background(
                if (isSelected) MaterialTheme.colorScheme.primary else tint.copy(alpha = 0.14f),
                RoundedCornerShape(14.dp),
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) Text("✓", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium)
            else Text(if (m.needsReview) "❔" else categoryEmoji(m.category, m.type))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (m.needsReview) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(sign + formatMoney(m.amountCents), color = color, style = MaterialTheme.typography.titleSmall.money())
            Text(m.localDateTime().format(timeFmt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "¿Es el mismo movimiento?": dos notificaciones con el mismo monto casi al mismo tiempo. */
@Composable
private fun DuplicateCard(
    pair: Pair<Movement, Movement>,
    accountNames: Map<Long, String>,
    onMerge: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (a, b) = pair
    val isTransfer = a.type != b.type
    Card(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("¿Es el mismo movimiento?", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Text(
                if (isTransfer) "Parece plata que moviste entre tus cuentas. Si los juntas queda como \"Mover\" y no cuenta como gasto ni ingreso."
                else "Llegó el mismo pago por dos apps. Si los juntas queda uno solo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            listOf(a, b).forEach { m ->
                val sign = when (m.type) { TxType.INCOME -> "+"; TxType.EXPENSE -> "-"; else -> "" }
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f), MaterialTheme.shapes.small)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(m.description.ifBlank { m.source }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${m.accountId?.let(accountNames::get) ?: m.source} · ${m.localDateTime().format(timeFmt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(sign + formatMoney(m.amountCents), style = MaterialTheme.typography.titleSmall.money())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onMerge) { Text("Juntar") }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Son distintos") }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(72.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("🌱", style = MaterialTheme.typography.headlineMedium) }
        Text("Aún no hay movimientos este mes", style = MaterialTheme.typography.titleMedium)
        Text(
            "Los pagos llegarán solos, o agrégalos con el botón +",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PermissionCard() {
    val ctx = LocalContext.current
    AnimatedVisibility(true, enter = fadeIn() + expandVertically()) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Activa el acceso a notificaciones", style = MaterialTheme.typography.titleSmall)
                }
                Text("Así se registran solos los pagos de Nu, Nequi y tus bancos.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { ctx.startActivity(notificationAccessIntent()) }) { Text("Activar") }
            }
        }
    }
}

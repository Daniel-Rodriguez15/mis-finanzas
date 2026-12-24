package com.finanzas.app.ui

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.finanzas.app.data.Account
import com.finanzas.app.data.BankCatalog
import com.finanzas.app.data.TxType
import com.finanzas.app.data.Movement
import com.finanzas.app.data.AccountKind
import com.finanzas.app.notif.KnownApps
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.finanzas.app.notif.NotificationParser

/** Cuentas en orden: cada cuenta seguida de sus cajitas y créditos. */
fun orderedAccounts(accounts: List<Account>): List<Account> =
    accounts.filter { it.parentId == null }.flatMap { parent ->
        listOf(parent) + accounts.filter { it.parentId == parent.id }
            .sortedWith(compareBy({ it.isCredit }, { it.sortOrder }, { it.id }))
    }

fun accountLabel(a: Account, accounts: List<Account>): String =
    a.parentId?.let { pid -> accounts.firstOrNull { it.id == pid }?.let { "${it.name} · ${a.name}" } } ?: a.name

/** Plata de la cuenta + la de sus cajitas (sin contar créditos ni cajitas que no son tuyas). */
fun accountTotal(a: Account, accounts: List<Account>, balances: Map<Long, Long>): Long =
    (balances[a.id] ?: 0) + accounts.filter { it.parentId == a.id && !it.isCredit && it.countsInTotal }.sumOf { balances[it.id] ?: 0 }

/** Ingresos y gastos que son tuyos: deja por fuera los de cajitas que no cuentan en tu total. */
fun ownMovements(movements: List<Movement>, accounts: List<Account>): List<Movement> {
    val notMine = accounts.filter { !it.countsInTotal }.map { it.id }.toSet()
    return if (notMine.isEmpty()) movements else movements.filter { it.type == TxType.TRANSFER || it.accountId !in notMine }
}

/** Lo que tienes guardado en tus cajitas: cuenta como ahorro. */
fun savedInCajitas(accounts: List<Account>, balances: Map<Long, Long>): Long =
    accounts.filter { it.parentId != null && !it.isCredit && it.countsInTotal }.sumOf { balances[it.id] ?: 0 }

/** Lo que se debe en todos los créditos (positivo). */
fun totalDebt(accounts: List<Account>, balances: Map<Long, Long>): Long =
    accounts.filter { it.isCredit }.sumOf { -(balances[it.id] ?: 0) }.coerceAtLeast(0)

private fun signed(cents: Long) = (if (cents < 0) "-" else "") + formatMoney(cents)

@Composable
fun AccountsScreen(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    onEdit: (Account) -> Unit,
    onAdd: (parentId: Long?, kind: AccountKind) -> Unit,
    onTransfer: () -> Unit,
    onShowMovements: (Long) -> Unit,
) {
    var side by rememberSaveable { mutableIntStateOf(0) }
    val parents = accounts.filter { it.parentId == null && !it.isCredit }
    val credits = accounts.filter { it.isCredit }
    val total = parents.sumOf { accountTotal(it, accounts, balances) }
    val debt = totalDebt(accounts, balances)

    Column {
        Text(
            "Mis cuentas",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp),
        )
        // Débito a la izquierda, Crédito a la derecha
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SideTab("💰  Débito", "Disponible", total - savedInCajitas(accounts, balances), false, side == 0, Modifier.weight(1f)) { side = 0 }
            SideTab("💳  Crédito", "Debes", debt, true, side == 1, Modifier.weight(1f)) { side = 1 }
        }

        androidx.compose.animation.AnimatedContent(
            targetState = side,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (androidx.compose.animation.slideInHorizontally(Motion.smooth()) { it / 3 * dir } + androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(Motion.smooth()) { -it / 3 * dir } + androidx.compose.animation.fadeOut())
            },
            label = "side",
        ) { current ->
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (current == 0) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onTransfer) { Text("Mover dinero") }
                            OutlinedButton(onClick = { onAdd(null, AccountKind.ACCOUNT) }) {
                                Icon(Icons.Filled.Add, null)
                                Text("Cuenta")
                            }
                        }
                    }
                    items(parents, key = { it.id }) { acc ->
                        DebitCard(acc, accounts.filter { it.parentId == acc.id && !it.isCredit }, balances, onEdit, onAdd, onShowMovements)
                    }
                    item { Hint("Toca una cuenta o cajita para poner cuánto tienes hoy.") }
                } else {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onTransfer) { Text("Pagar tarjeta") }
                            OutlinedButton(onClick = { onAdd(parents.firstOrNull { it.isPrimary }?.id, AccountKind.CREDIT) }) {
                                Icon(Icons.Filled.Add, null)
                                Text("Crédito")
                            }
                        }
                    }
                    if (credits.isEmpty()) {
                        item { Hint("No tienes créditos. Agrega tus tarjetas o préstamos.") }
                    }
                    items(credits, key = { it.id }) { c ->
                        CreditCard(c, accounts.firstOrNull { it.id == c.parentId }, balances, onEdit, onShowMovements)
                    }
                    item { Hint("Toca un crédito para poner cuánto debes y el cupo. Para pagar, mueve dinero de tu cuenta a la tarjeta.") }
                }
            }
        }
    }
}

@Composable
private fun SideTab(
    title: String,
    caption: String,
    cents: Long,
    isDebt: Boolean,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val bg = if (selected) Modifier.background(Brand.HeroGradient, shape) else Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
    val fg = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clip(shape).then(bg).pressable(onClick).padding(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = fg)
        Spacer(Modifier.height(8.dp))
        Text(caption, style = MaterialTheme.typography.labelMedium, color = sub)
        AnimatedMoney(
            if (isDebt) cents else cents,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = when {
                selected && isDebt && cents > 0 -> androidx.compose.ui.graphics.Color(0xFFFFC9C9)
                selected -> androidx.compose.ui.graphics.Color.White
                isDebt && cents > 0 -> ExpenseColor
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/** Barra que se llena con un resorte cuando cambia el valor. */
@Composable
private fun animatedProgress(target: Float): () -> Float {
    val v by androidx.compose.animation.core.animateFloatAsState(target, Motion.smooth(), label = "progress")
    return { v }
}

@Composable
private fun Hint(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun DebitCard(
    acc: Account,
    cajitas: List<Account>,
    balances: Map<Long, Long>,
    onEdit: (Account) -> Unit,
    onAdd: (Long?, AccountKind) -> Unit,
    onShowMovements: (Long) -> Unit,
) {
    val own = balances[acc.id] ?: 0
    val (mine, notMine) = cajitas.partition { it.countsInTotal }
    val total = own + mine.sumOf { balances[it.id] ?: 0 }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable { onEdit(acc) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountLogo(acc, 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(acc.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        if (acc.isPrimary) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Filled.Star, "Principal", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (cajitas.isNotEmpty()) Text("Disponible", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AnimatedMoney(own, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    if (mine.isNotEmpty()) Text("Total ${signed(total)}", style = MaterialTheme.typography.bodySmall.money(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (cajitas.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                if (mine.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ahorro en cajitas", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(signed(mine.sumOf { balances[it.id] ?: 0 }), style = MaterialTheme.typography.labelLarge.money(), color = MaterialTheme.colorScheme.primary)
                }
                val cajitasTotal = mine.sumOf { (balances[it.id] ?: 0).coerceAtLeast(0) }
                mine.forEach { c ->
                    val b = balances[c.id] ?: 0
                    Column(Modifier.fillMaxWidth().clickable { onEdit(c) }.padding(vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${accountEmoji(c)}  ${c.name}")
                            Text(signed(b), fontWeight = FontWeight.SemiBold)
                        }
                        LinearProgressIndicator(
                            progress = animatedProgress(if (cajitasTotal > 0) b.coerceAtLeast(0).toFloat() / cajitasTotal else 0f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp),
                        )
                    }
                }
                notMine.forEach { c ->
                    Row(Modifier.fillMaxWidth().clickable { onEdit(c) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${accountEmoji(c)}  ${c.name}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("No cuenta en tu total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(signed(balances[c.id] ?: 0), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row {
                TextButton(onClick = { onShowMovements(acc.id) }) { Text("Ver movimientos") }
                TextButton(onClick = { onAdd(acc.id, AccountKind.ACCOUNT) }) {
                    Icon(Icons.Filled.Add, null)
                    Text("Cajita")
                }
            }
        }
    }
}

@Composable
private fun CreditCard(
    c: Account,
    bank: Account?,
    balances: Map<Long, Long>,
    onEdit: (Account) -> Unit,
    onShowMovements: (Long) -> Unit,
) {
    val owed = (-(balances[c.id] ?: 0)).coerceAtLeast(0)
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable { onEdit(c) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("💳  ${c.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (bank != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountLogo(bank, 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(bank.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Debes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AnimatedMoney(owed, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = if (owed > 0) ExpenseColor else MaterialTheme.colorScheme.onSurface)
                }
            }
            if (c.creditLimitCents > 0) {
                LinearProgressIndicator(
                    progress = animatedProgress((owed.toFloat() / c.creditLimitCents).coerceIn(0f, 1f)),
                    color = ExpenseColor,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Cupo disponible: ${signed(c.creditLimitCents - owed)}", style = MaterialTheme.typography.bodySmall)
                    Text("de ${formatMoney(c.creditLimitCents)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text("Toca para poner el cupo total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { onShowMovements(c.id) }) { Text("Ver movimientos") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountDialog(
    initial: Account?,
    parentId: Long?,
    parentName: String?,
    kind: AccountKind,
    currentBalance: Long,
    banks: List<Account> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Account, Long) -> Unit,
    onDelete: (Account) -> Unit,
) {
    val isCredit = (initial?.kind ?: kind) == AccountKind.CREDIT
    val isChild = (initial?.parentId ?: parentId) != null
    val isCajita = isChild && !isCredit
    var name by remember { mutableStateOf(initial?.name ?: if (isCredit) "Tarjeta de crédito" else "") }
    // Para créditos se escribe lo que se debe (positivo); se guarda como saldo negativo.
    var amountText by remember {
        mutableStateOf(
            if (initial == null) "" else ((if (isCredit) -currentBalance else currentBalance) / 100).toString()
        )
    }
    var limitText by remember { mutableStateOf(initial?.creditLimitCents?.takeIf { it > 0 }?.let { (it / 100).toString() } ?: "") }
    var isPrimary by remember { mutableStateOf(initial?.isPrimary ?: false) }
    var counts by remember { mutableStateOf(initial?.countsInTotal ?: true) }
    var pkg by remember { mutableStateOf(initial?.packageName) }
    var bankId by remember { mutableStateOf(initial?.parentId ?: parentId) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Cuenta nueva: primero se elige el banco del catálogo; con eso quedan el nombre, el logo y la app que se lee.
    var picking by remember { mutableStateOf(initial == null && !isChild && !isCredit) }
    if (picking) {
        BankPickerDialog(
            linkedPackages = banks.mapNotNull { it.packageName }.toSet(),
            onPick = { b -> name = b?.name.orEmpty(); pkg = b?.packageName; picking = false },
            onDismiss = onDismiss,
        )
        return
    }
    val negative = amountText.startsWith("-")
    val amount = (NotificationParser.parseAmountCents(amountText.removePrefix("-")) ?: 0).let { if (negative) -it else it }
    val limit = NotificationParser.parseAmountCents(limitText) ?: 0
    val valid = name.isNotBlank()
    val what = when { isCredit -> "crédito"; isCajita -> "cajita"; else -> "cuenta" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    initial != null -> "Editar $what"
                    isCredit -> "Nuevo crédito"
                    isChild -> "Nueva cajita en $parentName"
                    else -> "Nueva cuenta"
                }
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    supportingText = { if (isCajita) Text("Usa el mismo nombre que tiene en la app del banco") },
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filterIndexed { i, c -> c.isDigit() || c == '.' || c == ',' || (c == '-' && i == 0) } },
                    label = { Text(if (isCredit) "¿Cuánto debes hoy?" else "¿Cuánto tienes hoy?") },
                    prefix = { Text("$") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        Text(
                            when {
                                isCredit -> "Lo que muestra Nu como deuda o saldo usado"
                                isCajita -> signed(amount)
                                initial == null -> "${signed(amount)} · lo disponible. Lo que está ahorrado va en sus cajitas: las creas después con + Cajita"
                                else -> "${signed(amount)} · lo disponible, sin contar cajitas"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isCredit) {
                    DropdownField(
                        "¿De qué banco es?",
                        banks.firstOrNull { it.id == bankId }?.name ?: "Ninguno",
                        listOf<DropOption<Long?>>(DropOption.Item(null, "Ninguno")) +
                            banks.map { b -> DropOption.Item(b.id, b.name) { AccountLogo(b, 24.dp) } },
                        { bankId = it },
                        selectedLeading = banks.firstOrNull { it.id == bankId }?.let { b -> { AccountLogo(b, 24.dp) } },
                    )
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { v -> limitText = v.filter { it.isDigit() || it == '.' || it == ',' } },
                        label = { Text("Cupo total (opcional)") },
                        prefix = { Text("$") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (isCajita) {
                    Row(Modifier.fillMaxWidth().clickable { counts = !counts }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Contar como mía")
                            Text(
                                if (counts) "Suma a tu ahorro y a tu total" else "Es de otra persona: no suma a tu ahorro ni a tu total",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.Switch(checked = counts, onCheckedChange = { counts = it })
                    }
                }
                if (!isChild && !isCredit) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPrimary, onCheckedChange = { isPrimary = it })
                        Text("Cuenta principal")
                    }
                    DropdownField(
                        "Registrar notificaciones de",
                        pkg?.let { p -> KnownApps.labelFor(p) ?: p } ?: "Ninguna app",
                        listOf<DropOption<String?>>(DropOption.Item(null, "Ninguna app")) +
                            KnownApps.all.filter { !it.isSms }.map { app ->
                                DropOption.Item(app.packageName, app.label) { BankLogo(BankCatalog.byPackage(app.packageName), app.packageName, app.label, 24.dp) }
                            },
                        { pkg = it },
                        selectedLeading = pkg?.let { p -> { BankLogo(BankCatalog.byPackage(p), p, KnownApps.labelFor(p) ?: p, 24.dp) } },
                    )
                }
                if (initial != null) {
                    TextButton(
                        onClick = { if (confirmDelete) onDelete(initial) else confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.Delete, null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (confirmDelete) "Toca otra vez para eliminar" else "Eliminar")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val base = initial ?: Account(name = "", parentId = parentId, sortOrder = 99, kind = kind)
                onSave(
                    base.copy(
                        name = name.trim(),
                        isPrimary = !isChild && !isCredit && isPrimary,
                        packageName = if (isChild || isCredit) null else pkg,
                        parentId = if (isCredit) bankId else base.parentId,
                        creditLimitCents = if (isCredit) limit else 0,
                        countsInTotal = !isCajita || counts,
                    ),
                    if (isCredit) -amount else amount,
                )
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

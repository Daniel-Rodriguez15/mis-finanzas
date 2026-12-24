package com.finanzas.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.finanzas.app.data.Account
import com.finanzas.app.data.AccountKind
import com.finanzas.app.data.Movement
import com.finanzas.app.data.TxType
import java.time.YearMonth

/** Qué diálogo de cuenta está abierto. */
private data class AccountEdit(val account: Account?, val parentId: Long?, val kind: AccountKind = AccountKind.ACCOUNT)

@Composable
fun FinanzasApp(
    themeMode: String = "system",
    onThemeChange: (String) -> Unit = {},
    listenerEnabled: Boolean,
    openMovementId: Long? = null,
    onMovementOpened: () -> Unit = {},
    vm: MainViewModel = viewModel(),
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var editing by remember { mutableStateOf<Movement?>(null) }
    var adding by remember { mutableStateOf<TxType?>(null) }
    var accountEdit by remember { mutableStateOf<AccountEdit?>(null) }
    var accountFilter by remember { mutableStateOf<Long?>(null) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var showMerchants by remember { mutableStateOf(false) }
    val merchants by vm.merchants.collectAsState()
    val merchantMap = remember(merchants) { merchants.associateBy { it.key } }
    androidx.activity.compose.BackHandler(enabled = selected.isNotEmpty()) { selected = emptySet() }

    val movements by vm.movements.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val balances by vm.balances.collectAsState()
    val logs by vm.logs.collectAsState()
    val monthMovements = remember(movements, month) {
        movements.filter { YearMonth.from(it.localDate()) == month }
    }
    val pending = remember(movements) { movements.filter { it.needsReview } }
    // Parejas de posibles duplicados (mismo monto, otra app, casi al mismo tiempo)
    val duplicates = remember(movements) {
        val byId = movements.associateBy { it.id }
        movements.mapNotNull { m -> m.linkedId?.let(byId::get)?.let { twin -> m to twin } }
    }
    val filtered = remember(monthMovements, accountFilter, accounts) {
        val f = accountFilter ?: return@remember monthMovements
        val ids = setOf(f) + accounts.filter { it.parentId == f }.map { it.id }
        monthMovements.filter { it.accountId in ids || it.toAccountId in ids }
    }

    // "Agregar" se esconde al bajar por la lista (para no tapar los montos) y vuelve al subir.
    var showAdd by remember { mutableStateOf(true) }
    LaunchedEffect(tab) { showAdd = true }
    val hideAddOnScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                if (consumed.y < -2f) showAdd = false else if (consumed.y > 2f) showAdd = true
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }

    // Al tocar el aviso "Gasto registrado", se abre ese movimiento para clasificarlo.
    LaunchedEffect(openMovementId, movements) {
        val id = openMovementId ?: return@LaunchedEffect
        movements.firstOrNull { it.id == id }?.let {
            tab = 0
            editing = it
            onMovementOpened()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
            ) {
                val itemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                )
                listOf(
                    Triple("Inicio", Icons.Filled.Home, 0),
                    Triple("Cuentas", Icons.Filled.AccountBox, 1),
                    Triple("Resumen", Icons.Filled.DateRange, 2),
                    Triple("Ajustes", Icons.Filled.Settings, 3),
                ).forEach { (label, icon, i) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icon, null) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = itemColors,
                    )
                }
            }
        },
        floatingActionButton = {
            // El botón + aparece/desaparece con un pequeño salto
            AnimatedVisibility(
                visible = tab == 0 && selected.size >= 2,
                enter = scaleIn(Motion.bouncy()) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                ExtendedFloatingActionButton(
                    onClick = { vm.merge(selected); selected = emptySet() },
                    icon = { Text("⇄", style = MaterialTheme.typography.titleLarge) },
                    text = { Text("Juntar ${selected.size}") },
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                    shape = MaterialTheme.shapes.large,
                )
            }
            AnimatedVisibility(
                visible = tab == 0 && selected.isEmpty() && showAdd,
                enter = scaleIn(Motion.bouncy()) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                ExtendedFloatingActionButton(
                    onClick = { adding = TxType.EXPENSE },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Agregar") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                )
            }
        },
    ) { padding ->
        // Transición suave entre pestañas: se desliza hacia el lado de la pestaña elegida
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.padding(padding).nestedScroll(hideAddOnScroll),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Motion.smooth()) { it / 6 * dir } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(Motion.smooth()) { -it / 6 * dir } + fadeOut(tween(160)))
            },
            label = "tabs",
        ) { current ->
            when (current) {
                0 -> HomeScreen(
                    month, { month = it }, filtered, pending, accounts, balances, listenerEnabled,
                    accountFilter = accountFilter,
                    onClearFilter = { accountFilter = null },
                    onClick = { editing = it },
                    onAccountsClick = { tab = 1 },
                    duplicates = duplicates,
                    onMergePair = { (a, b) -> vm.merge(listOf(a.id, b.id)) },
                    onDismissPair = { vm.dismissDuplicate(it.id) },
                    selected = selected,
                    onLongPress = { m -> selected = if (m.id in selected) selected - m.id else selected + m.id },
                    onClearSelection = { selected = emptySet() },
                    merchants = merchantMap,
                )
                1 -> AccountsScreen(
                    accounts, balances,
                    onEdit = { accountEdit = AccountEdit(it, it.parentId, it.kind) },
                    onAdd = { parent, kind -> accountEdit = AccountEdit(null, parent, kind) },
                    onTransfer = { adding = TxType.TRANSFER },
                    onShowMovements = { accountFilter = it; tab = 0 },
                )
                2 -> SummaryScreen(month, { month = it }, monthMovements, accounts, balances)
                else -> SettingsScreen(
                    listenerEnabled, logs, vm::clearLogs, onExport = vm::exportTo, onImport = vm::importFrom,
                    themeMode = themeMode, onThemeChange = onThemeChange,
                    onOpenMerchants = { showMerchants = true },
                )
            }
        }
    }

    if (adding != null || editing != null) {
        MovementDialog(
            initial = editing,
            accounts = accounts,
            merchants = merchants,
            onCreateMerchant = { n, c, col -> vm.saveMerchant(null, n, c, col) },
            initialType = adding ?: TxType.EXPENSE,
            onDismiss = { adding = null; editing = null },
            onSave = { vm.save(it); adding = null; editing = null },
            onDelete = { vm.delete(it); editing = null },
        )
    }

    if (showMerchants) {
        MerchantsScreen(
            merchants = merchants,
            onSave = { key, n, c, col -> vm.saveMerchant(key, n, c, col) },
            onDelete = { vm.deleteMerchant(it) },
            onClose = { showMerchants = false },
        )
    }

    accountEdit?.let { edit ->
        AccountDialog(
            initial = edit.account,
            parentId = edit.parentId,
            parentName = accounts.firstOrNull { it.id == edit.parentId }?.name,
            kind = edit.kind,
            currentBalance = edit.account?.let { balances[it.id] } ?: 0,
            banks = accounts.filter { it.parentId == null && !it.isCredit },
            onDismiss = { accountEdit = null },
            onSave = { a, bal -> vm.saveAccount(a, bal); accountEdit = null },
            onDelete = { vm.deleteAccount(it); accountEdit = null },
        )
    }
}

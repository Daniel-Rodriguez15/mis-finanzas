package com.finanzas.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.finanzas.app.data.Account
import com.finanzas.app.data.Categories
import com.finanzas.app.data.Movement
import com.finanzas.app.data.TxType
import com.finanzas.app.notif.NotificationParser
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private fun centsToInput(cents: Long): String =
    if (cents % 100 == 0L) (cents / 100).toString() else "%d,%02d".format(cents / 100, cents % 100)

private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy", LocaleCO)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementDialog(
    initial: Movement?,
    accounts: List<Account>,
    merchants: List<com.finanzas.app.data.Merchant> = emptyList(),
    onCreateMerchant: (String, String, Long) -> String = { _, _, _ -> "" },
    initialType: TxType = TxType.EXPENSE,
    onDismiss: () -> Unit,
    onSave: (Movement) -> Unit,
    onDelete: (Movement) -> Unit,
) {
    val ctx = LocalContext.current
    val ordered = orderedAccounts(accounts)
    val primaryId = accounts.firstOrNull { it.isPrimary }?.id ?: ordered.firstOrNull()?.id
    var type by remember { mutableStateOf(initial?.type ?: initialType) }
    var accountId by remember { mutableStateOf(if (initial != null) initial.accountId else primaryId) }
    var toAccountId by remember { mutableStateOf(initial?.toAccountId) }
    var amountText by remember { mutableStateOf(initial?.let { centsToInput(it.amountCents) } ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "") }
    var dateTime by remember { mutableStateOf(initial?.localDateTime() ?: LocalDateTime.now()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showRaw by remember { mutableStateOf(false) }
    var merchantKey by remember { mutableStateOf(initial?.merchant) }
    var pickingMerchant by remember { mutableStateOf(false) }
    val merchant = merchants.firstOrNull { it.key == merchantKey }

    val amountCents = NotificationParser.parseAmountCents(amountText)
    val isTransfer = type == TxType.TRANSFER
    // Si cambias entre Gasto e Ingreso, la categoría anterior puede no aplicar.
    if (!isTransfer && category.isNotBlank() && category !in Categories.forType(type)) category = ""
    val valid = amountCents != null && amountCents > 0 &&
        (if (isTransfer) accountId != null && toAccountId != null && accountId != toAccountId else category.isNotBlank())

    fun nameOf(id: Long?) = id?.let { i -> ordered.firstOrNull { it.id == i }?.let { accountLabel(it, accounts) } }
    fun logoOf(id: Long?): (@Composable () -> Unit)? = ordered.firstOrNull { it.id == id }?.let { a -> { AccountLogo(a, 24.dp) } }
    fun plainName(id: Long?) = id?.let { i -> ordered.firstOrNull { it.id == i }?.name }
    val accountOptions: List<DropOption<Long?>> = ordered.map { a ->
        DropOption.Item(a.id, (if (a.parentId != null) "    " else "") + a.name) { AccountLogo(a, 24.dp) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    initial?.needsReview == true -> "¿Dónde va este gasto?"
                    initial != null -> "Editar movimiento"
                    initialType == TxType.TRANSFER -> "Mover dinero"
                    else -> "Nuevo movimiento"
                }
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val types = listOf(TxType.EXPENSE to "Gasto", TxType.INCOME to "Ingreso", TxType.TRANSFER to "Mover")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    types.forEachIndexed { i, (t, label) ->
                        SegmentedButton(
                            selected = type == t,
                            onClick = { type = t },
                            shape = SegmentedButtonDefaults.itemShape(i, types.size),
                        ) { Text(label) }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter { it.isDigit() || it == '.' || it == ',' } },
                    label = { Text("Monto") },
                    prefix = { Text("$") },
                    singleLine = true,
                    isError = amountText.isNotEmpty() && (amountCents == null || amountCents <= 0),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isTransfer) {
                    DropdownField("Desde", nameOf(accountId) ?: "Elige", accountOptions, { accountId = it }, selectedLeading = logoOf(accountId))
                    DropdownField(
                        "Hacia", nameOf(toAccountId) ?: "Elige",
                        accountOptions.filter { (it as DropOption.Item).value != accountId }, { toAccountId = it },
                        selectedLeading = logoOf(toAccountId),
                    )
                } else {
                    if (type == TxType.EXPENSE) MerchantField(merchant) { pickingMerchant = true }
                    CategoryDropdown(type, category) { category = it }
                    DropdownField(
                        if (type == TxType.INCOME) "Entra a" else "Sale de",
                        nameOf(accountId) ?: "Sin cuenta",
                        listOf<DropOption<Long?>>(DropOption.Item(null, "➖  Sin cuenta")) + accountOptions,
                        { accountId = it },
                        selectedLeading = logoOf(accountId),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        DatePickerDialog(ctx, { _, y, m, d ->
                            dateTime = LocalDateTime.of(LocalDate.of(y, m + 1, d), dateTime.toLocalTime())
                        }, dateTime.year, dateTime.monthValue - 1, dateTime.dayOfMonth).show()
                    }) {
                        Icon(Icons.Filled.DateRange, null)
                        Spacer(Modifier.width(4.dp))
                        Text(dateTime.format(shortDate))
                    }
                    OutlinedButton(onClick = {
                        TimePickerDialog(ctx, { _, h, min ->
                            dateTime = LocalDateTime.of(dateTime.toLocalDate(), LocalTime.of(h, min))
                        }, dateTime.hour, dateTime.minute, false).show()
                    }) { Text(dateTime.format(timeFmt)) }
                }
                initial?.rawText?.let { raw ->
                    TextButton(onClick = { showRaw = !showRaw }) {
                        Text(if (showRaw) "Ocultar notificación" else "Ver notificación de ${initial.source}")
                    }
                    if (showRaw) Text(raw, style = MaterialTheme.typography.bodySmall)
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
                val base = initial ?: Movement(
                    amountCents = 0, type = type, category = category, description = "",
                    source = "Manual", timestamp = 0,
                )
                onSave(
                    base.copy(
                        amountCents = amountCents!!,
                        type = type,
                        category = if (isTransfer) "Entre cuentas" else category,
                        description = description.trim().ifBlank {
                            if (isTransfer) "${plainName(accountId)} → ${plainName(toAccountId)}" else ""
                        },
                        timestamp = dateTime.toEpochMillis(),
                        accountId = accountId,
                        toAccountId = if (isTransfer) toAccountId else null,
                        needsReview = false,
                        merchant = if (type == TxType.EXPENSE) merchantKey else null,
                    )
                )
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )

    if (pickingMerchant) {
        MerchantPickerDialog(
            merchants = merchants,
            selectedKey = merchantKey,
            defaultCategory = category,
            onPick = { m ->
                // Al elegir el comercio, si aún no hay categoría (o era la del comercio anterior), se usa la suya
                val previous = merchants.firstOrNull { it.key == merchantKey }
                if (m != null && m.category.isNotBlank() && (category.isBlank() || category == previous?.category)) category = m.category
                merchantKey = m?.key
                pickingMerchant = false
            },
            onCreate = onCreateMerchant,
            onDismiss = { pickingMerchant = false },
        )
    }
}

package com.finanzas.app.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.finanzas.app.data.LogStatus
import com.finanzas.app.data.NotificationLog
import com.finanzas.app.data.Prefs
import com.finanzas.app.notif.KnownApps
import com.finanzas.app.notif.TransactionListenerService
import java.time.Instant
import java.time.ZoneId

private fun isInstalled(ctx: Context, pkg: String): Boolean =
    try { ctx.packageManager.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    listenerEnabled: Boolean,
    logs: List<NotificationLog>,
    onClearLogs: () -> Unit,
    onExport: (android.net.Uri, (String) -> Unit) -> Unit = { _, _ -> },
    onImport: (android.net.Uri, (String) -> Unit) -> Unit = { _, _ -> },
    themeMode: String = "system",
    onThemeChange: (String) -> Unit = {},
    onOpenMerchants: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val toast: (String) -> Unit = { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_LONG).show() }
    var confirmImport by remember { mutableStateOf<android.net.Uri?>(null) }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExport(uri, toast) }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) confirmImport = uri }
    confirmImport?.let { uri ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmImport = null },
            title = { Text("¿Restaurar copia?") },
            text = { Text("Se reemplazarán todas tus cuentas y movimientos actuales por los de la copia. Esto no se puede deshacer.") },
            confirmButton = { TextButton(onClick = { onImport(uri, toast); confirmImport = null }) { Text("Restaurar") } },
            dismissButton = { TextButton(onClick = { confirmImport = null }) { Text("Cancelar") } },
        )
    }
    var monitored by remember { mutableStateOf(Prefs.getMonitored(ctx)) }
    var notify by remember { mutableStateOf(Prefs.notifyOnRegister(ctx)) }
    var showAllApps by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    fun toggle(pkg: String, on: Boolean) {
        Prefs.setMonitored(ctx, pkg, on)
        monitored = Prefs.getMonitored(ctx)
    }

    // Apps conocidas instaladas + otras que el usuario activó desde el historial.
    val installed = remember { KnownApps.all.filter { isInstalled(ctx, it.packageName) } }
    val notInstalled = KnownApps.all - installed.toSet()
    val extra = monitored.filter { p -> KnownApps.all.none { it.packageName == p } }.sorted()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text("Ajustes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }

        // Estado del lector
        item {
            val ok = listenerEnabled
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (ok) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
                ),
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning, null,
                        tint = if (ok) IncomeColor else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (ok) "Leyendo notificaciones" else "Lectura desactivada", fontWeight = FontWeight.Bold)
                        Text(
                            if (ok) "Los pagos de tus apps se registran solos."
                            else "Actívala para que los pagos se registren solos.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!ok) Button(onClick = { ctx.startActivity(notificationAccessIntent()) }) { Text("Activar") }
                }
            }
        }

        // Apariencia
        item {
            Section("Apariencia") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tema", style = MaterialTheme.typography.bodyLarge)
                    val modes = listOf("system" to "Sistema", "light" to "☀️ Claro", "dark" to "🌙 Oscuro")
                    androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { i, (key, label) ->
                            SegmentedButton(
                                selected = themeMode == key,
                                onClick = { onThemeChange(key) },
                                shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, modes.size),
                            ) { Text(label) }
                        }
                    }
                    Text(
                        "\"Sistema\" usa el modo del celular.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Comercios
        item {
            Section("Comercios") {
                ActionRow("Ver y editar comercios", "Busca en el catálogo, crea los tuyos y elige su categoría", onOpenMerchants)
            }
        }

        // Avisos
        item {
            Section("Avisos") {
                ToggleRow("Avisarme al registrar un pago", "Te llega un aviso para clasificarlo", notify) {
                    Prefs.setNotifyOnRegister(ctx, it); notify = it
                }
            }
        }

        // Apps
        item {
            Section("Apps que se leen") {
                installed.forEachIndexed { i, app ->
                    if (i > 0) RowDivider()
                    ToggleRow(app.label, null, app.packageName in monitored, app.packageName) { toggle(app.packageName, it) }
                }
                extra.forEach { pkg ->
                    RowDivider()
                    ToggleRow(TransactionListenerService.appLabel(ctx, pkg), null, true, pkg) { toggle(pkg, it) }
                }
                if (notInstalled.isNotEmpty()) {
                    RowDivider()
                    ExpandRow(if (showAllApps) "Ocultar otras apps" else "Otras apps (no instaladas)", showAllApps) {
                        showAllApps = !showAllApps
                    }
                    AnimatedVisibility(showAllApps) {
                        Column {
                            notInstalled.forEach { app ->
                                RowDivider()
                                ToggleRow(app.label, null, app.packageName in monitored, app.packageName) { toggle(app.packageName, it) }
                            }
                        }
                    }
                }
            }
        }

        // Historial
        item {
            Section("Historial de notificaciones") {
                ExpandRow("Últimas notificaciones con montos (${minOf(logs.size, 30)})", showHistory) { showHistory = !showHistory }
                AnimatedVisibility(showHistory) {
                    Column {
                        if (logs.isEmpty()) {
                            Text(
                                "Aún no ha llegado ninguna.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        logs.take(30).forEach { log ->
                            RowDivider()
                            LogRow(log, log.packageName in monitored) { toggle(log.packageName, true) }
                        }
                        if (logs.isNotEmpty()) {
                            RowDivider()
                            TextButton(onClick = onClearLogs, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Borrar historial") }
                        }
                    }
                }
            }
        }

        // Copia de seguridad
        item {
            Section("Copia de seguridad") {
                ActionRow("Guardar copia", "Crea un archivo con todas tus cuentas y movimientos") {
                    exportLauncher.launch("mis-finanzas-${java.time.LocalDate.now()}.json")
                }
                RowDivider()
                ActionRow("Restaurar copia", "Recupera tus datos desde un archivo guardado") {
                    importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                }
            }
        }

        // Privacidad
        item {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Tus datos se guardan solo en este celular. La app no usa internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            content()
        }
    }
}

@Composable
private fun RowDivider() =
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, pkg: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pkg != null) {
            BankLogo(com.finanzas.app.data.BankCatalog.byPackage(pkg), pkg, title, 34.dp)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ExpandRow(title: String, expanded: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null)
    }
}

@Composable
private fun LogRow(log: NotificationLog, isMonitored: Boolean, onMonitor: () -> Unit) {
    val time = Instant.ofEpochMilli(log.timestamp).atZone(ZoneId.systemDefault()).toLocalDateTime().format(dateTimeFmt)
    val (statusText, statusColor) = when {
        log.status == LogStatus.REGISTERED -> "Registrado" to IncomeColor
        log.status == LogStatus.NOT_MONITORED && !isMonitored -> "App no activada" to MaterialTheme.colorScheme.onSurfaceVariant
        log.status == LogStatus.NOT_MONITORED -> "App activada" to MaterialTheme.colorScheme.primary
        else -> "No reconocido" to MaterialTheme.colorScheme.error
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${log.appLabel} · $time",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.background(statusColor.copy(alpha = 0.12f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
            }
        }
        Text(
            listOf(log.title, log.text).filter { it.isNotBlank() }.joinToString(" — "),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (log.status == LogStatus.NOT_MONITORED && !isMonitored) {
            TextButton(onClick = onMonitor) { Text("Leer esta app") }
        }
    }
}

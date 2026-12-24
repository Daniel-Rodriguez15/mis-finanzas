package com.finanzas.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.finanzas.app.data.Movement
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

val LocaleCO: Locale = Locale("es", "CO")

fun formatMoney(cents: Long): String {
    val a = abs(cents)
    val decimals = if (a % 100 == 0L) 0 else 2
    val f = NumberFormat.getNumberInstance(LocaleCO).apply {
        minimumFractionDigits = decimals
        maximumFractionDigits = decimals
    }
    return "$" + f.format(a / 100.0)
}

fun Movement.localDateTime(): LocalDateTime =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDateTime()

fun Movement.localDate(): LocalDate = localDateTime().toLocalDate()

fun LocalDateTime.toEpochMillis(): Long = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", LocaleCO)
private val dayFmt = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", LocaleCO)
val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", LocaleCO)
val dateTimeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", LocaleCO)

fun dayLabel(date: LocalDate): String = when (date) {
    LocalDate.now() -> "Hoy"
    LocalDate.now().minusDays(1) -> "Ayer"
    else -> date.format(dayFmt).replaceFirstChar { it.uppercase() }
}

@Composable
fun MonthSelector(month: YearMonth, onChange: (YearMonth) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, androidx.compose.foundation.shape.CircleShape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior")
        }
        // El nombre del mes se desliza hacia el lado al que cambias
        androidx.compose.animation.AnimatedContent(
            targetState = month,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (androidx.compose.animation.slideInHorizontally { it / 2 * dir } + androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutHorizontally { -it / 2 * dir } + androidx.compose.animation.fadeOut())
            },
            label = "month",
        ) { m ->
            Text(m.format(monthFmt).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
        }
        IconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < YearMonth.now()) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente")
        }
    }
}

/**
 * Título de un movimiento. Si quedó guardado con el título genérico de la notificación
 * ("Compra aprobada por $20.000"), se busca el comercio en el texto original.
 */
fun displayTitle(m: Movement): String {
    val saved = m.description.ifBlank { m.category }
    val raw = m.rawText ?: return saved
    if (!com.finanzas.app.notif.NotificationParser.containsAmount(saved)) return saved
    return raw.split("\n— — —\n").firstNotNullOfOrNull { part ->
        com.finanzas.app.notif.NotificationParser.parse(part.substringBefore('\n'), part.substringAfter('\n', ""))?.counterparty
    } ?: saved
}

/** Porcentaje redondeado; lo que es muy pequeño dice "<1%" en vez de "0%". */
fun percentLabel(part: Long, total: Long): String {
    if (total <= 0 || part <= 0) return "0%"
    val p = Math.round(part * 100.0 / total)
    return if (p == 0L) "<1%" else "$p%"
}

/** Ícono de cada cuenta, cajita o crédito. */
fun accountEmoji(a: com.finanzas.app.data.Account): String = when {
    a.isCredit -> "💳"
    a.parentId != null -> "🫙"
    a.packageName == "com.nu.production" -> "💜"
    a.packageName == "com.nequi.MobileApp" -> "📱"
    a.packageName == "co.com.bancofalabella.mobile.omc" -> "💚"
    a.name.contains("efectivo", ignoreCase = true) -> "💵"
    else -> "🏦"
}

/** Emoji para mostrar junto a cada movimiento. */
fun categoryEmoji(category: String, type: com.finanzas.app.data.TxType): String = when {
    type == com.finanzas.app.data.TxType.TRANSFER -> "🔁"
    else -> when (category) {
        "Mercado" -> "🛒"
        "Transporte" -> "🚌"
        "Salud" -> "💊"
        "Educación" -> "📚"
        "Comida" -> "🍔"
        "Ropa" -> "👕"
        "Entretenimiento" -> "🎮"
        "Compras" -> "🛍️"
        "Viajes" -> "✈️"
        "Ahorro" -> "🐷"
        "Inversión" -> "📈"
        "Transporte (gusto)" -> "🚕"
        "Transferencias" -> "💸"
        "Salario" -> "💼"
        "Ventas" -> "🏷️"
        "Ingresos" -> "💰"
        "Hogar" -> "🏠"
        else -> if (type == com.finanzas.app.data.TxType.INCOME) "💰" else "📌"
    }
}

fun notificationAccessIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)


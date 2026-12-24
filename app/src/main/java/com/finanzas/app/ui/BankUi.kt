package com.finanzas.app.ui

import android.content.Context
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.finanzas.app.data.Account
import com.finanzas.app.data.Bank
import com.finanzas.app.data.BankCatalog

/** Ícono de una app instalada: sirve de logo cuando el banco no trae uno en la app. */
private object AppIcons {
    private val cache = HashMap<String, ImageBitmap?>()
    fun get(ctx: Context, pkg: String): ImageBitmap? = cache.getOrPut(pkg) {
        runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(144, 144).asImageBitmap() }.getOrNull()
    }
}

/** Logo de un banco o app: el incluido, el ícono de la app instalada o las iniciales en su color. */
@Composable
fun BankLogo(bank: Bank?, packageName: String?, name: String, size: Dp) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(size * 0.3f)
    val img = bank?.let { LogoAssets.get(ctx, "bank_${it.key}") } ?: (packageName ?: bank?.packageName)?.let { AppIcons.get(ctx, it) }
    if (img != null) {
        Image(img, name, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(shape))
        return
    }
    val bg = Color(bank?.color ?: 0xFF64748B)
    Box(Modifier.size(size).clip(shape).background(bg), contentAlignment = Alignment.Center) {
        Text(
            initials(name), color = if (bg.luminance() > 0.6f) Brand.Ink else Color.White,
            fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.36f).sp, maxLines = 1,
        )
    }
}

/** Logo de una cuenta. Las cajitas, los créditos y el efectivo llevan su emoji. */
@Composable
fun AccountLogo(a: Account, size: Dp) {
    val bank = remember(a) { BankCatalog.of(a) }
    if (bank != null || (a.packageName != null && a.parentId == null)) {
        BankLogo(bank, a.packageName, a.name, size)
    } else {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Text(accountEmoji(a), fontSize = (size.value * 0.7f).sp, lineHeight = (size.value * 0.95f).sp, maxLines = 1)
        }
    }
}

/** Paso 1 de "Nueva cuenta": elegir el banco. [onPick] con null = efectivo u otra cuenta sin banco. */
@Composable
fun BankPickerDialog(linkedPackages: Set<String>, onPick: (Bank?) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val installed = remember { BankCatalog.all.filter { b -> b.packageName != null && AppIcons.get(ctx, b.packageName) != null }.toSet() }
    val (mine, others) = remember(query) { BankCatalog.search(query).partition { it in installed } }

    FullScreenSheet("¿En qué banco?", onDismiss) {
        SearchField(query, "Buscar banco") { query = it }
        LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (mine.isNotEmpty()) {
                item { SectionLabel("En tu celular") }
                items(mine, key = { it.key }) { b ->
                    BankRow(b.name, if (b.packageName in linkedPackages) "Ya la tienes agregada" else "Lee sus notificaciones", { onPick(b) }) { BankLogo(b, null, b.name, 42.dp) }
                }
            }
            if (others.isNotEmpty()) {
                item { SectionLabel(if (mine.isEmpty()) "Bancos y billeteras" else "Otros bancos y billeteras") }
                items(others, key = { it.key }) { b -> BankRow(b.name, null, { onPick(b) }) { BankLogo(b, null, b.name, 42.dp) } }
            }
            item {
                SectionLabel("¿No está?")
                BankRow("Otra cuenta o efectivo", "Le pones el nombre que quieras", { onPick(null) }) {
                    Box(
                        Modifier.size(42.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text("🏦") }
                }
            }
        }
    }
}

@Composable
private fun BankRow(title: String, subtitle: String?, onClick: () -> Unit, logo: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        logo()
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

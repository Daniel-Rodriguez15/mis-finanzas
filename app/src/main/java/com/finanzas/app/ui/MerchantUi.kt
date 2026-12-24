package com.finanzas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import com.finanzas.app.data.Categories
import com.finanzas.app.data.Merchant
import com.finanzas.app.data.MerchantMatcher
import com.finanzas.app.data.TxType

// ---------------- Logo ----------------

private val iconCache = HashMap<String, ImageVector>()

/** Convierte el trazo SVG de Simple Icons en un ícono de Compose (se arma una sola vez por marca). */
private fun brandVector(ctx: android.content.Context, slug: String): ImageVector? {
    iconCache[slug]?.let { return it }
    val d = BrandIcons.paths(ctx)[slug] ?: return null
    val v = ImageVector.Builder(slug, 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.White))
        .build()
    iconCache[slug] = v
    return v
}

internal fun initials(name: String): String {
    val words = name.replace(Regex("[^A-Za-zÁÉÍÓÚÑáéíóúñ0-9 ]"), " ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        name.length <= 3 -> name.uppercase()
        words.size >= 2 -> (words[0].take(1) + words[1].take(1)).uppercase()
        else -> words.firstOrNull()?.take(1)?.uppercase() ?: "?"
    }
}

/** Logos originales incluidos en la app (assets/logos/<clave>.png|jpg), cargados una vez y guardados en memoria. */
internal object LogoAssets {
    private var names: Map<String, String>? = null
    private val cache = HashMap<String, ImageBitmap?>()

    fun get(ctx: android.content.Context, key: String): ImageBitmap? {
        val all = names ?: (ctx.assets.list("logos")?.associateBy { it.substringBeforeLast('.') } ?: emptyMap()).also { names = it }
        val file = all[key.removePrefix("b:")] ?: return null
        return cache.getOrPut(file) {
            runCatching { ctx.assets.open("logos/$file").use { android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
}

/** Logo del comercio: el original (imagen o vector), emoji para genéricos o iniciales en su color si no hay logo. */
@Composable
fun MerchantLogo(m: Merchant, size: Dp = 42.dp) {
    val shape = RoundedCornerShape(size * 0.33f)
    if (!m.generic && !m.custom) {
        val img = LogoAssets.get(LocalContext.current, m.key)
        if (img != null) {
            // Siempre un cuadro 1:1: si el logo trae su fondo, lo llena; si no, va sobre blanco con margen y borde fino
            val full = m.key.removePrefix("b:") in FullBleedLogos
            Box(
                Modifier
                    .size(size)
                    .clip(shape)
                    .background(Color.White)
                    .then(if (full) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    img, m.name,
                    contentScale = if (full) ContentScale.Crop else ContentScale.Fit,
                    modifier = if (full) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(size * 0.12f),
                )
            }
            return
        }
    }
    if (m.generic) {
        Box(Modifier.size(size).background(MaterialTheme.colorScheme.surfaceContainerHigh, shape), contentAlignment = Alignment.Center) {
            Text(m.emoji ?: "🏪", fontSize = (size.value * 0.45f).sp)
        }
        return
    }
    val bg = Color(m.color)
    val fg = if (bg.luminance() > 0.6f) Brand.Ink else Color.White
    Box(Modifier.size(size).clip(shape).background(bg), contentAlignment = Alignment.Center) {
        val ctx = LocalContext.current
        val vector = m.icon?.let { brandVector(ctx, it) }
        if (vector != null) {
            Icon(vector, m.name, tint = fg, modifier = Modifier.size(size * 0.56f))
        } else {
            val text = initials(m.name)
            Text(
                text,
                color = fg,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * if (text.length >= 3) 0.30f else 0.40f).sp,
                maxLines = 1,
            )
        }
    }
}

// ---------------- Listas agrupadas ----------------

private val categoryOrder = listOf("Mercado", "Comida", "Transporte", "Ropa", "Compras", "Entretenimiento", "Salud", "Viajes", "Educación", "")

private fun groupLabel(category: String) = if (category.isBlank()) "Servicios y otros" else category

private fun matches(m: Merchant, q: String): Boolean {
    if (q.isBlank()) return true
    val nq = MerchantMatcher.norm(q)
    return MerchantMatcher.norm(m.name).contains(nq) || m.aliases.any { it.contains(nq) } || MerchantMatcher.norm(m.category).contains(nq)
}

/** Secciones: genéricos (Tienda primero), los tuyos y luego el catálogo por categoría. */
private fun sections(all: List<Merchant>, query: String): List<Pair<String, List<Merchant>>> {
    val filtered = all.filter { matches(it, query) }
    val out = mutableListOf<Pair<String, List<Merchant>>>()
    filtered.filter { it.generic }.takeIf { it.isNotEmpty() }?.let { out += "Genéricos" to it }
    filtered.filter { it.custom }.takeIf { it.isNotEmpty() }?.let { out += "Tus comercios" to it.sortedBy { m -> m.name } }
    val brands = filtered.filter { !it.generic && !it.custom }
    (categoryOrder + brands.map { it.category }.filter { it !in categoryOrder }.distinct()).forEach { cat ->
        brands.filter { it.category == cat }.sortedBy { MerchantMatcher.norm(it.name) }.takeIf { it.isNotEmpty() }
            ?.let { out += groupLabel(cat) to it }
    }
    return out
}

@Composable
internal fun SearchField(query: String, hint: String = "Buscar comercio o categoría", onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Close, "Borrar") } },
        singleLine = true,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun MerchantRow(m: Merchant, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MerchantLogo(m, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                m.category.ifBlank { "Sin categoría fija" } + if (m.custom) " · creado por ti" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun FullScreenSheet(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Cerrar") }
                }
                content()
            }
        }
    }
}

// ---------------- Selector (al registrar un gasto) ----------------

/** Campo "Comercio" del diálogo de movimiento. */
@Composable
fun MerchantField(merchant: Merchant?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (merchant != null) {
            MerchantLogo(merchant, 32.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Comercio", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(merchant.name, style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Search, null, Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text("Elige el comercio", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        }
        Text("Cambiar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun MerchantPickerDialog(
    merchants: List<Merchant>,
    selectedKey: String?,
    defaultCategory: String,
    onPick: (Merchant?) -> Unit,
    onCreate: (name: String, category: String, color: Long) -> String,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf<String?>(null) }
    val grouped = remember(merchants, query) { sections(merchants, query) }
    val exact = merchants.any { MerchantMatcher.norm(it.name) == MerchantMatcher.norm(query) }

    FullScreenSheet("Elige el comercio", onDismiss) {
        SearchField(query) { query = it }
        LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (query.isNotBlank() && !exact) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { creating = query.trim() }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Crear \"${query.trim()}\"", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (selectedKey != null && query.isBlank()) {
                item { TextButton(onClick = { onPick(null) }) { Text("Quitar comercio") } }
            }
            grouped.forEach { (label, list) ->
                item(key = "h$label") { SectionLabel(label) }
                items(list, key = { it.key }) { m -> MerchantRow(m, m.key == selectedKey) { onPick(m) } }
            }
            if (grouped.isEmpty()) item { Text("No hay comercios con ese nombre.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp)) }
        }
    }
    creating?.let { name ->
        MerchantEditDialog(
            initial = null, initialName = name, initialCategory = defaultCategory,
            onDismiss = { creating = null },
            onSave = { n, c, col -> val key = onCreate(n, c, col); creating = null; onPick(Merchant(key, n, c, col, custom = true)) },
            onDelete = null,
        )
    }
}

@Composable
internal fun SectionLabel(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 4.dp),
    )
}

// ---------------- Ajustes → Comercios ----------------

@Composable
fun MerchantsScreen(
    merchants: List<Merchant>,
    onSave: (key: String?, name: String, category: String, color: Long) -> Unit,
    onDelete: (String) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Merchant?>(null) }
    var creating by remember { mutableStateOf(false) }
    val grouped = remember(merchants, query) { sections(merchants, query) }

    FullScreenSheet("Comercios", onClose) {
        SearchField(query) { query = it }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${merchants.size} comercios · toca uno tuyo para editarlo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, null)
                Text("Nuevo")
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            grouped.forEach { (label, list) ->
                item(key = "h$label") { SectionLabel("$label (${list.size})") }
                items(list, key = { it.key }) { m -> MerchantRow(m, false) { if (m.custom) editing = m } }
            }
        }
    }
    if (creating || editing != null) {
        val m = editing
        MerchantEditDialog(
            initial = m, initialName = m?.name ?: query.trim(), initialCategory = m?.category ?: "",
            onDismiss = { creating = false; editing = null },
            onSave = { n, c, col -> onSave(m?.key, n, c, col); creating = false; editing = null },
            onDelete = m?.let { { onDelete(it.key); editing = null } },
        )
    }
}

private val palette = listOf(
    0xFFE30613, 0xFFF15A22, 0xFFF7A600, 0xFF00A650, 0xFF0F766E, 0xFF0072CE, 0xFF4D2C91, 0xFFE91E63, 0xFF111111, 0xFF64748B,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MerchantEditDialog(
    initial: Merchant?,
    initialName: String,
    initialCategory: String,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, color: Long) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initialName) }
    var category by remember { mutableStateOf(initialCategory) }
    var color by remember { mutableStateOf(initial?.color ?: palette[(initialName.hashCode() and 0x7fffffff) % palette.size]) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo comercio" else "Editar comercio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MerchantLogo(Merchant("preview", name.ifBlank { "?" }, category, color), 48.dp)
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                CategoryDropdown(TxType.EXPENSE, category) { category = it }
                Text("Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { c ->
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(Color(c)).clickable { color = c },
                            contentAlignment = Alignment.Center,
                        ) { if (c == color) Text("✓", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                }
                Text(
                    "Cuando una notificación traiga este nombre, la app lo reconocerá sola.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onDelete != null) {
                    TextButton(
                        onClick = { if (confirmDelete) onDelete() else confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.Delete, null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (confirmDelete) "Toca otra vez para eliminar" else "Eliminar comercio")
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name, category, color) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Para mostrar: categoría del comercio en su sección. */
fun merchantSection(m: Merchant): String? = Categories.groupOf(m.category)

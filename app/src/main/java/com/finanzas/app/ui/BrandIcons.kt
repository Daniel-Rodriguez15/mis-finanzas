package com.finanzas.app.ui

import android.content.Context
import org.json.JSONObject

/**
 * Logos vectoriales de marcas (trazos SVG de Simple Icons, viewBox 24×24).
 *
 * No vienen en el repositorio: se leen de assets/logos/brand_icons.json si existe en tu copia.
 * Sin ese archivo la app funciona igual y muestra las iniciales de cada comercio. Ver README.
 */
object BrandIcons {
    @Volatile private var cache: Map<String, String>? = null

    fun paths(ctx: Context): Map<String, String> = cache ?: synchronized(this) {
        cache ?: runCatching {
            val json = JSONObject(ctx.assets.open("logos/brand_icons.json").bufferedReader().use { it.readText() })
            json.keys().asSequence().associateWith { json.getString(it) }
        }.getOrDefault(emptyMap()).also { cache = it }
    }
}

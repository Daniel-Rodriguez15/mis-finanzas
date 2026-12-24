package com.finanzas.app.notif

import com.finanzas.app.data.BankCatalog

data class KnownApp(val packageName: String, val label: String, val isSms: Boolean = false)

/** Apps de pago comunes en Colombia: los bancos del catálogo, Google Wallet y los SMS. Se pueden agregar más desde Ajustes. */
object KnownApps {
    val all = BankCatalog.all.mapNotNull { b -> b.packageName?.let { KnownApp(it, b.name) } } + listOf(
        KnownApp("com.google.android.apps.walletnfcrel", "Google Wallet"),
        KnownApp("com.google.android.apps.messaging", "Mensajes (SMS de bancos)", isSms = true),
        KnownApp("com.samsung.android.messaging", "Mensajes Samsung (SMS)", isSms = true),
    )

    val defaults: Set<String> = all.map { it.packageName }.toSet()

    fun labelFor(pkg: String): String? = all.firstOrNull { it.packageName == pkg }?.label

    fun isSmsApp(pkg: String): Boolean =
        all.any { it.packageName == pkg && it.isSms } || pkg.contains("messaging") || pkg.endsWith(".mms")
}

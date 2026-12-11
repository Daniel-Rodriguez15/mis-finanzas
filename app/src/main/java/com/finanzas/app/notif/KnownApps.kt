package com.finanzas.app.notif

data class KnownApp(val packageName: String, val label: String, val isSms: Boolean = false)

/** Apps de pago comunes en Colombia. Se pueden agregar más desde Ajustes. */
object KnownApps {
    val all = listOf(
        KnownApp("com.nequi.MobileApp", "Nequi"),
        KnownApp("com.nu.production", "Nu"),
        KnownApp("com.mercadopago.wallet", "Mercado Pago"),
        KnownApp("co.com.bancofalabella.mobile.omc", "Banco Falabella"),
        KnownApp("com.paypal.android.p2pmobile", "PayPal"),
        KnownApp("com.google.android.apps.walletnfcrel", "Google Wallet"),
        KnownApp("com.davivienda.daviplataapp", "Daviplata"),
        KnownApp("co.com.bancolombia.personas.superapp", "Bancolombia"),
        KnownApp("com.todo1.mobile", "Bancolombia (app anterior)"),
        KnownApp("com.davivienda.daviviendaapp", "Davivienda"),
        KnownApp("co.com.bbva.mb", "BBVA Colombia"),
        KnownApp("com.bancodebogota.bancamovil", "Banco de Bogotá"),
        KnownApp("com.google.android.apps.messaging", "Mensajes (SMS de bancos)", isSms = true),
        KnownApp("com.samsung.android.messaging", "Mensajes Samsung (SMS)", isSms = true),
    )

    val defaults: Set<String> = all.map { it.packageName }.toSet()

    fun labelFor(pkg: String): String? = all.firstOrNull { it.packageName == pkg }?.label

    fun isSmsApp(pkg: String): Boolean =
        all.any { it.packageName == pkg && it.isSms } || pkg.contains("messaging") || pkg.endsWith(".mms")
}

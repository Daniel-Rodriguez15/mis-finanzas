package com.finanzas.app.data

/** Un banco o billetera. [packageName] es su app en Play Store (para leer sus notificaciones). */
data class Bank(val key: String, val name: String, val packageName: String?, val color: Long, val aliases: List<String> = emptyList())

/** Catálogo de bancos y billeteras de Colombia, para crear una cuenta con solo elegirlo. */
object BankCatalog {
    val all = listOf(
        Bank("nu", "Nu", "com.nu.production", 0xFF820AD1, listOf("nubank", "nu bank")),
        Bank("nequi", "Nequi", "com.nequi.MobileApp", 0xFF200020),
        Bank("plata", "Plata", "dif.tech.plata", 0xFFFF4713, listOf("plata pay", "plata card")),
        Bank("bancolombia", "Bancolombia", "co.com.bancolombia.personas.superapp", 0xFF2C2A29),
        Bank("daviplata", "Daviplata", "com.davivienda.daviplataapp", 0xFFE1111C),
        Bank("davivienda", "Davivienda", "com.davivienda.daviviendaapp", 0xFFE1111C),
        Bank("falabella", "Banco Falabella", "co.com.bancofalabella.mobile.omc", 0xFF007A33, listOf("falabella", "cmr")),
        Bank("bbva", "BBVA Colombia", "co.com.bbva.mb", 0xFF001391, listOf("bbva")),
        Bank("bogota", "Banco de Bogotá", "com.bancodebogota.bancamovil", 0xFF0057B8),
        Bank("lulo", "Lulo Bank", "co.com.lulobank.production", 0xFF1D2433, listOf("lulo")),
        Bank("mercadopago", "Mercado Pago", "com.mercadopago.wallet", 0xFF009EE3),
        Bank("dale", "dale!", "com.avalsolucionesdigitalessa.dale_app_embedded", 0xFF050033),
        Bank("movii", "MOVii", "com.movilred.subscriber", 0xFFE0005A),
        Bank("rappipay", "RappiPay", null, 0xFFFF441F, listOf("rappi pay", "rappicard")),
        Bank("occidente", "Banco de Occidente", "com.grupoavaloc1.bancamovil", 0xFF0046AD),
        Bank("popular", "Banco Popular", "com.grupoavalpo.bancamovil", 0xFF00843D),
        Bank("avvillas", "AV Villas", "com.grupoavalav1.bancamovil", 0xFFED1C2E, listOf("banco av villas")),
        Bank("cajasocial", "Banco Caja Social", "com.bcs.retail", 0xFF0072CE, listOf("caja social")),
        Bank("colpatria", "DAVIbank (Colpatria)", "eu.netinfo.colpatria.system", 0xFFEC111A, listOf("davibank", "colpatria", "scotiabank colpatria")),
        Bank("agrario", "Banco Agrario", "co.com.bancoagrario.icbanking.v7", 0xFF00843D),
        Bank("itau", "Itaú", null, 0xFFEC7000),
        Bank("pibank", "Pibank", "co.pibank.customers", 0xFFFFD400),
        Bank("bancow", "Banco W", "com.bancow.personasmovil.android", 0xFF0033A0),
        Bank("bancamia", "Bancamía", "com.processa.mobility.issuer.bancamia", 0xFF00539B),
        Bank("coomeva", "Bancoomeva", "se.accumulate.me.core.androidclient.csb", 0xFF00833E, listOf("coomeva")),
        Bank("finandina", "Banco Finandina", "com.appmovil.app", 0xFFE4002B),
        Bank("serfinanza", "Banco Serfinanza", "com.ionicframework.myapp686494", 0xFF0067B1),
        Bank("gnb", "GNB Sudameris", "com.gnbsudmov", 0xFF004B87),
        Bank("powwi", "Powwi", "com.comppra.powwi", 0xFF6A1B9A),
        Bank("global66", "Global66", "com.global66.cards", 0xFF2746D0),
        Bank("paypal", "PayPal", "com.paypal.android.p2pmobile", 0xFF0F3199),
    )

    fun byPackage(pkg: String?): Bank? = pkg?.let { p -> all.firstOrNull { it.packageName == p } }

    /** El banco de una cuenta: por su app o, si no tiene, por el nombre que le pusiste. */
    fun of(a: Account): Bank? {
        if (a.parentId != null || a.isCredit) return null
        return byPackage(a.packageName) ?: MerchantMatcher.norm(a.name).let { n -> all.firstOrNull { b -> n in names(b) } }
    }

    fun search(query: String): List<Bank> {
        val q = MerchantMatcher.norm(query)
        return if (q.isEmpty()) all else all.filter { b -> names(b).any { q in it } }
    }

    private fun names(b: Bank) = (b.aliases + b.name).map(MerchantMatcher::norm)
}

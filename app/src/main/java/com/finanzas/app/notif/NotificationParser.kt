package com.finanzas.app.notif

import com.finanzas.app.data.TxType
import java.text.Normalizer

/** Movimiento entre la cuenta y una de sus cajitas (ej. Nu → cajita "Ahorro"). */
data class CajitaMove(val amountCents: Long, val cajitaIndex: Int, val toCajita: Boolean)

data class ParsedTx(
    val amountCents: Long,
    val type: TxType,
    val counterparty: String?,
    val category: String,
)

/**
 * Convierte el texto de una notificación de banco/billetera en un movimiento.
 * Ej: "Recibiste $20.000 de JUAN PEREZ" -> ingreso de 20.000, contraparte "JUAN PEREZ".
 */
object NotificationParser {

    // $50.000 | $ 1.250.000,50 | COP 50,000.00 | $50000
    private val amountRegex = Regex(
        """(?:\$|\bCOP)\s?([0-9]{1,3}(?:[.,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )

    private val incomeKeywords = listOf(
        "recibiste", "recibio", "recibido", "recibimos", "te envio", "te enviaron", "te transfirio",
        "te transfirieron", "te llego", "te llegaron", "te pago", "te pagaron", "abono", "abonamos",
        "consignacion", "consignaron", "transferencia recibida", "deposito", "reembolso", "devolucion",
        "ingreso", "te devolvimos", "cashback",
    )

    private val expenseKeywords = listOf(
        "pagaste", "enviaste", "transferiste", "compraste", "compra", "retiro", "retiraste", "pago",
        "debito", "debitamos", "cargo", "envio de", "transferencia a", "transferencia exitosa",
        "realizaste", "se desconto", "descontamos", "avance", "recargaste",
    )

    private val ignoreKeywords = listOf(
        "codigo", "clave", "otp", "contrasena", "promo", "descuento", "oferta", "aprovecha",
        "preaprobado", "gana ", "sorteo", "cupo disponible", "te prestamos", "rechazad", "no fue exitos",
        "fallid", "pendiente de pago", "vence", "recuerda pagar", "completa tu pago", "tienes un pago por",
    )

    private val bankKeywords = listOf(
        "bancolombia", "davivienda", "daviplata", "bbva", "bogota", "occidente", "popular", "av villas",
        "colpatria", "scotiabank", "itau", "nequi", "falabella", "banco", "nu colombia", "lulo",
        "tarjeta", "t.cred", "t.deb", "cuenta",
    )

    private val transferKeywords = listOf(
        "enviaste", "transferiste", "te envio", "te enviaron", "te transfirio", "transferencia",
        "recibiste", "te llego", "envio de plata", "envio de dinero", "bre-b", "llave", "plata por",
    )

    /** Bancos/billeteras que pueden aparecer como destino u origen ("en su cuenta de Nequi"). */
    private val bankNames = listOf(
        "nequi" to "Nequi", "daviplata" to "Daviplata", "bancolombia" to "Bancolombia", "davivienda" to "Davivienda",
        "nu colombia" to "Nu", "nubank" to "Nu", "banco falabella" to "Banco Falabella", "falabella" to "Banco Falabella",
        "bbva" to "BBVA", "banco de bogota" to "Banco de Bogotá", "lulo" to "Lulo", "dale" to "Dale", "movii" to "Movii",
    )

    /** ¿Parece un movimiento de plata aunque no traiga el monto? (para dejarlo en el historial). */
    fun looksLikeTransaction(title: String, text: String): Boolean {
        val norm = normalize("$title. $text")
        if (ignoreKeywords.any { it in norm }) return false
        return incomeKeywords.any { it in norm } || expenseKeywords.any { it in norm } || transferKeywords.any { it in norm }
    }

    /** "PLATA" -> "Plata"; las siglas cortas quedan igual. */
    private fun readable(name: String) =
        if (name.length > 4 && name == name.uppercase()) name.lowercase().split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) } else name

    /** "Le enviaste a Ana*** en su cuenta de Nequi" -> "Envío a Nequi". */
    private fun bankDescription(norm: String, original: String, type: TxType): String? {
        val bank = bankNames.firstOrNull { (k, _) -> Regex("\\b" + Regex.escape(k) + "\\b").containsMatchIn(norm) }?.second
            ?: destinationBankRegex.find(original)?.groupValues?.get(1)?.trim()?.take(30)?.let(::readable)
            ?: return null
        return if (type == TxType.INCOME) "Recibido de $bank" else "Envío a $bank"
    }

    private val merchantCategories: List<Pair<String, List<String>>> = listOf(
        "Mercado" to listOf("EXITO", "CARULLA", "D1", "ARA", "JUMBO", "OLIMPICA", "ALKOSTO", "MAKRO", "METRO", "ISIMO", "SURTIMAX", "TIENDAS YA"),
        "Comida" to listOf("RAPPI", "IFOOD", "MCDONALD", "KFC", "FRISBY", "CORRAL", "CREPES", "RESTAURANTE", "PIZZA", "JUAN VALDEZ", "STARBUCKS", "SUBWAY", "DOMICILIO"),
        "Transporte" to listOf("UBER", "DIDI", "CABIFY", "INDRIVE", "INDRIVER", "TRANSMILENIO", "METRO DE MEDELLIN", "CIVICA", "PEAJE", "TERPEL", "PRIMAX", "ESSO", "MOBIL", "TEXACO", "GASOLINA", "PARQUEADERO"),
        "Entretenimiento" to listOf("NETFLIX", "SPOTIFY", "DISNEY", "HBO", "PRIME VIDEO", "YOUTUBE", "CINE", "CINEMARK", "PROCINAL", "STEAM", "PLAYSTATION", "XBOX", "ROBLOX", "TWITCH"),
        "Salud" to listOf("DROGUERIA", "FARMATODO", "CRUZ VERDE", "LOCATEL", "FARMACIA", "CLINICA", "LABORATORIO"),
        "Ropa" to listOf("ZARA", "KOAJ", "ARTURO CALLE", "H&M", "SHEIN", "STUDIO F", "PAT PRIMO", "ADIDAS", "NIKE", "BERSHKA", "PULL&BEAR", "TENNIS", "OFFCORSS", "VELEZ", "AMERICANINO", "GEF"),
        "Compras" to listOf("MERCADOLIBRE", "MERCADO LIBRE", "AMAZON", "ALIEXPRESS", "FALABELLA", "TEMU"),
        "Educación" to listOf("UNIVERSIDAD", "COLEGIO", "PLATZI", "COURSERA", "UDEMY", "LIBRERIA"),
    )

    /** Palabras de comercios ya compiladas (antes se compilaban en cada notificación). */
    private val merchantRegexes: List<Pair<String, Regex>> by lazy {
        merchantCategories.map { (cat, keys) ->
            cat to Regex(keys.joinToString("|", prefix = "\\b(?:", postfix = ")\\b") { Regex.escape(it) })
        }
    }

    private val diacritics = Regex("\\p{Mn}+")

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(diacritics, "")

    /**
     * Monto sin signo $, como lo escribe Nu: "Recibiste 12.345,00 en tu cuenta".
     * Solo con separador de miles (para no confundir horas, fechas o los últimos dígitos de una tarjeta).
     */
    private val bareAmountRegex = Regex("""(?<![\d*/:.,])(\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?)(?![\d/:])""")

    /** Monto pelado, como lo escribe Nequi: "ANA te envió 150000". Solo pegado al verbo y máximo 9 cifras (no celulares). */
    private val afterVerbAmountRegex = Regex(
        """\bte\s+(?:envi[oó]|transfiri[oó]|mand[oó]|pag[oó])\s+(\d{3,9})(?![\d/:]|[.,]\d)""",
        RegexOption.IGNORE_CASE,
    )

    private fun findMatch(s: String): MatchResult? =
        amountRegex.find(s) ?: bareAmountRegex.find(s) ?: afterVerbAmountRegex.find(s)

    fun containsAmount(text: String): Boolean = findMatch(text) != null

    private val destinationBankRegex = Regex("""\ben su cuenta de\s+([^\n*]+?)(?=\s*(?:[.,;\n]|$))""", RegexOption.IGNORE_CASE)
    private val bancoFalabellaRegex = Regex("""\bbanco falabella\b""", RegexOption.IGNORE_CASE)

    /** Quita el banco de destino, para no confundir "su cuenta de Banco Falabella" con una compra en la tienda. */
    fun withoutBankNames(s: String): String = s.replace(destinationBankRegex, " ").replace(bancoFalabellaRegex, " ")

    /** Primer monto en $ del texto (centavos) y dónde está. */
    fun findAmount(text: String): Pair<Long, IntRange>? =
        findMatch(text)?.let { m -> parseAmountCents(m.groupValues[1])?.let { it to m.range } }

    /**
     * @param requireBankKeyword true para apps de SMS: solo se acepta si el mensaje parece venir de un banco.
     */
    fun parse(title: String, text: String, requireBankKeyword: Boolean = false): ParsedTx? {
        val full = "$title. $text"
        val norm = normalize(full)

        if (ignoreKeywords.any { it in norm }) return null
        if (requireBankKeyword && bankKeywords.none { it in norm }) return null

        // Primero buscamos el monto en el cuerpo, luego en el título.
        val inText = findMatch(text)
        val match = inText ?: findMatch(title) ?: return null
        val amountCents = parseAmountCents(match.groupValues[1]) ?: return null
        if (amountCents <= 0) return null

        val type = when {
            incomeKeywords.any { it in norm } -> TxType.INCOME
            expenseKeywords.any { it in norm } || sentRegex.containsMatchIn(norm) -> TxType.EXPENSE
            else -> return null
        }

        val source = if (inText != null) text else title
        val counterparty = extractCounterparty(source, match.range.last + 1)?.takeIf { '*' !in it }
            ?: purchaseAtRegex.find(text)?.groupValues?.get(1)?.trim()?.takeIf { it.length >= 2 && '*' !in it }?.take(40)
            ?: fromWhomRegex.find(text)?.groupValues?.get(1)?.trim()?.takeIf { it.length in 3..40 && '*' !in it }
            ?: bankDescription(norm, full, type)
            ?: when {
                "envio de plata" in norm || "envio de dinero" in norm -> "Envío de plata"
                "te enviaron" in norm || "te llego" in norm -> "Te enviaron plata"
                else -> null
            }

        return ParsedTx(amountCents, type, counterparty, guessCategory(full, norm, type))
    }

    /** Plata: título "Transferencia" y texto "$15.000 a Ana". */
    private val sentRegex = Regex("""^transferencia\.\s+\$\s?[\d.,]+\s+a\s""")

    /** ¿A qué cajita va si el texto habla de "tu bolsillo"? La que se llame así o, si solo hay una, esa. */
    fun pocketIndex(text: String, cajitaNames: List<String>): Int? {
        if (!Regex("\\btu bolsillo\\b").containsMatchIn(normalize(text))) return null
        return cajitaNames.indexOfFirst { "bolsillo" in normalize(it) }.takeIf { it >= 0 } ?: 0.takeIf { cajitaNames.size == 1 }
    }

    private val fromCajitaKeywords = listOf(
        "retiraste", "sacaste", "retiro", "desde tu cajita", "de tu cajita", "desde la cajita", "de la cajita", "liberaste",
    )
    private val toCajitaKeywords = listOf(
        "guardaste", "moviste", "depositaste", "agregaste", "ahorraste", "enviaste", "pusiste", "separaste",
        "a tu cajita", "en tu cajita", "a la cajita", "en la cajita",
    )

    /**
     * Detecta notificaciones de cajitas (Nu). Devuelve null si no menciona "cajita",
     * o si no se puede saber a cuál de [cajitaNames] se refiere o en qué dirección.
     */
    fun parseCajita(title: String, text: String, cajitaNames: List<String>): CajitaMove? {
        val norm = normalize("$title. $text")
        if ("cajita" !in norm && "cajitas" !in norm) return null
        val match = findMatch(text) ?: findMatch(title) ?: return null
        val amount = parseAmountCents(match.groupValues[1])?.takeIf { it > 0 } ?: return null

        val index = cajitaNames.indices
            .filter { Regex("\\b" + Regex.escape(normalize(cajitaNames[it])) + "\\b").containsMatchIn(norm) }
            .maxByOrNull { cajitaNames[it].length } ?: return null

        val toCajita = when {
            fromCajitaKeywords.any { it in norm } -> false
            toCajitaKeywords.any { it in norm } -> true
            else -> return null
        }
        return CajitaMove(amount, index, toCajita)
    }

    /** "50.000" -> 5000000, "1.250.000,50" -> 125000050, "50,5" -> 5050, "1,250.00" -> 125000 */
    fun parseAmountCents(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val decimalSep: Char? = when {
            lastDot >= 0 && lastComma >= 0 -> if (lastDot > lastComma) '.' else ','
            lastDot >= 0 -> if (s.count { it == '.' } == 1 && s.length - lastDot - 1 in 1..2) '.' else null
            lastComma >= 0 -> if (s.count { it == ',' } == 1 && s.length - lastComma - 1 in 1..2) ',' else null
            else -> null
        }
        val intPart: String
        val decPart: String
        if (decimalSep != null) {
            val idx = s.lastIndexOf(decimalSep)
            intPart = s.substring(0, idx)
            decPart = s.substring(idx + 1).filter { it.isDigit() }
        } else {
            intPart = s
            decPart = ""
        }
        val digits = intPart.filter { it.isDigit() }.ifEmpty { if (decPart.isNotEmpty()) "0" else return null }
        if (digits.length > 13) return null
        return digits.toLong() * 100 + decPart.padEnd(2, '0').take(2).toLong()
    }

    /** "Te llegó dinero de ANA MARIA con tu llave" -> "ANA MARIA". */
    private val fromWhomRegex = Regex(
        """(?:dinero|plata|transferencia|pago)\s+de\s+(.+?)(?=\s+(?:con|por|desde|a tu|en tu)\b|[.,;]|$)""",
        RegexOption.IGNORE_CASE,
    )

    /** "Tu compra en TIENDA por $20.000 con tu tarjeta" / "Pagaste en TIENDA con tu cuenta" -> "TIENDA". */
    private val purchaseAtRegex = Regex(
        """\b(?:compra|compraste|pago|pagaste)\s+en\s+(.+?)(?=\s+(?:por|con|el|desde)\b|[,;\n]|\.(?!\s+(?:por|con|el|desde)\b)\s|\.?$)""",
        RegexOption.IGNORE_CASE,
    )

    private val afterAmountRegex = Regex(
        """^\s*(?:en|a|de|para|desde)\s+(.+?)(?=\s+(?:con|el|desde|por|a las|hoy|via|en tu|a tu|de tu)\b|[.,;\n(]|$)""",
        RegexOption.IGNORE_CASE,
    )
    private val beforeVerbRegex = Regex(
        """^(.+?)\s+te\s+(?:envio|envió|transfirio|transfirió|pago|pagó|mando|mandó)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun extractCounterparty(text: String, amountEnd: Int): String? {
        val after = if (amountEnd <= text.length) text.substring(amountEnd) else ""
        val fromAfter = afterAmountRegex.find(after)?.groupValues?.get(1)
        val fromBefore = beforeVerbRegex.find(text.trim())?.groupValues?.get(1)
            ?.takeIf { !it.contains('$') && it.length <= 40 }
        val raw = (fromAfter ?: fromBefore)?.trim() ?: return null
        val cleaned = raw
            .replace(Regex("""\s+\d{1,2}:\d{2}.*$"""), "")
            .replace(Regex("""^(?:la cuenta|tu cuenta|el comercio|comercio)\s+""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleaned.length < 2) return null
        if (normalize(cleaned) in setOf("tu nequi", "tu cuenta", "nequi", "tu daviplata")) return null
        return cleaned.take(40)
    }

    private fun guessCategory(full: String, norm: String, type: TxType): String {
        val upper = normalize(withoutBankNames(full)).uppercase()
        for ((cat, regex) in merchantRegexes) {
            if (regex.containsMatchIn(upper)) return if (type == TxType.INCOME) "" else cat
        }
        return when {
            transferKeywords.any { it in norm } -> "Transferencias"
            else -> "" // sin categoría: la eliges tú al clasificar
        }
    }
}

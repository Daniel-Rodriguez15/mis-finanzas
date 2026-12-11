package com.finanzas.app.data

/**
 * Junta varios movimientos que son el mismo hecho (ej. "Enviaste" en Nu + "Recibiste" en Nequi,
 * o la notificación de Google Wallet + la del banco) en uno solo.
 *
 * - Si hay un gasto y un ingreso de cuentas tuyas distintas → es plata que moviste: queda un "Mover" de una a otra.
 * - Si no → queda uno solo: el que tiene cuenta (el banco), con la mejor descripción y categoría.
 *
 * Devuelve el movimiento resultante (con el id del que se conserva) y los ids a borrar.
 */
object Merge {
    data class Result(val keep: Movement, val deleteIds: List<Long>)

    fun merge(items: List<Movement>, accountNames: Map<Long, String> = emptyMap()): Result {
        require(items.size >= 2) { "Se necesitan al menos dos movimientos" }
        val raw = items.mapNotNull { it.rawText }.distinct().joinToString("\n— — —\n").ifBlank { null }
        val sources = items.map { it.source }.distinct().joinToString(" + ")
        val earliest = items.minOf { it.timestamp }

        val out = items.firstOrNull { it.type == TxType.EXPENSE && it.accountId != null }
        val inn = items.firstOrNull { it.type == TxType.INCOME && it.accountId != null && it.accountId != out?.accountId }
        if (out != null && inn != null) {
            val from = accountNames[out.accountId] ?: "Cuenta"
            val to = accountNames[inn.accountId] ?: "Cuenta"
            val keep = out.copy(
                type = TxType.TRANSFER,
                amountCents = maxOf(out.amountCents, inn.amountCents),
                category = "Entre cuentas",
                description = "$from → $to",
                toAccountId = inn.accountId,
                timestamp = earliest,
                source = sources,
                rawText = raw,
                needsReview = false,
                linkedId = null,
                merchant = null,
            )
            return Result(keep, items.filter { it.id != keep.id }.map { it.id })
        }

        // Mismo hecho reportado por dos apps: conservar el que tiene cuenta (normalmente el banco).
        val primary = items.firstOrNull { it.accountId != null } ?: items.first()
        val classified = items.firstOrNull { !it.needsReview && it.category.isNotBlank() }
        val keep = primary.copy(
            description = items.map { it.description }.filter { it.isNotBlank() }.maxByOrNull { it.length } ?: primary.description,
            category = classified?.category ?: items.firstOrNull { it.category.isNotBlank() }?.category ?: primary.category,
            needsReview = classified == null && items.any { it.needsReview },
            timestamp = earliest,
            source = sources,
            rawText = raw,
            linkedId = null,
            merchant = primary.merchant ?: items.firstNotNullOfOrNull { it.merchant },
        )
        return Result(keep, items.filter { it.id != keep.id }.map { it.id })
    }
}

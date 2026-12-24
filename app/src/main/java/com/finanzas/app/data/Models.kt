package com.finanzas.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** TRANSFER = mover plata entre tus cuentas/cajitas (no cuenta como gasto ni ingreso). */
enum class TxType { INCOME, EXPENSE, TRANSFER }

/** Un movimiento de dinero. Los montos se guardan en centavos. */
@Entity(
    tableName = "movements",
    indices = [
        Index(value = ["dedupKey"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["accountId"]),
        Index(value = ["toAccountId"]),
    ],
)
data class Movement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val type: TxType,
    val category: String,
    val description: String,
    /** "Manual" o el nombre de la app que envió la notificación. */
    val source: String,
    val timestamp: Long,
    val rawText: String? = null,
    val dedupKey: String? = null,
    /** Cuenta o cajita de donde sale/entra la plata. En TRANSFER es el origen. */
    val accountId: Long? = null,
    /** Solo en TRANSFER: cuenta o cajita destino. */
    val toAccountId: Long? = null,
    /** true = llegó por notificación y falta que elijas categoría/cuenta. */
    @ColumnInfo(defaultValue = "0") val needsReview: Boolean = false,
    /** Posible duplicado: otro movimiento con el mismo monto que llegó casi al mismo tiempo por otra app. */
    val linkedId: Long? = null,
    /** Comercio/establecimiento (clave del catálogo: "b:d1", "g:tienda" o "c:…" si lo creaste tú). */
    val merchant: String? = null,
)

/** ACCOUNT = cuenta o cajita con plata tuya. CREDIT = tarjeta/crédito (su saldo negativo es lo que debes). */
enum class AccountKind { ACCOUNT, CREDIT }

/**
 * Una cuenta (Nu, Nequi, Falabella...) o una cajita dentro de una cuenta (parentId = id de la cuenta).
 * Saldo = initialBalanceCents + ingresos - gastos ± movimientos entre cuentas.
 */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    /** App cuyas notificaciones se asignan a esta cuenta. */
    val packageName: String? = null,
    val initialBalanceCents: Long = 0,
    val isPrimary: Boolean = false,
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "'ACCOUNT'") val kind: AccountKind = AccountKind.ACCOUNT,
    /** Cupo total, solo para créditos. */
    @ColumnInfo(defaultValue = "0") val creditLimitCents: Long = 0,
    /** Solo cajitas: false = guarda plata de otra persona y no se suma a tu ahorro ni a tu total. */
    @ColumnInfo(defaultValue = "1") val countsInTotal: Boolean = true,
) {
    val isCredit: Boolean get() = kind == AccountKind.CREDIT
}

/**
 * Notificaciones que ya se procesaron (su dedupKey). Se guardan aparte para que, aunque juntes o borres el
 * movimiento, la misma notificación no se vuelva a registrar si sigue en la barra.
 */
/** Comercio que creaste tú (se suma al catálogo de la app). */
@Entity(tableName = "custom_merchants")
data class CustomMerchant(
    @PrimaryKey val key: String,
    val name: String,
    val category: String,
    val color: Long,
) {
    fun toMerchant() = Merchant(key, name, category, color, listOf(MerchantMatcher.norm(name)), custom = true)
}

/** "Este texto de notificación es este comercio" (lo aprende cuando eliges el comercio de un movimiento). */
@Entity(tableName = "merchant_aliases")
data class MerchantAlias(@PrimaryKey val alias: String, val merchantKey: String)

@Entity(tableName = "seen_keys")
data class SeenKey(@PrimaryKey val key: String, val at: Long)

enum class LogStatus { REGISTERED, UNRECOGNIZED, NOT_MONITORED, DUPLICATE }

/** Notificación con un monto en $ que vio la app (sirve para revisar qué se detecta). */
@Entity(tableName = "notification_log")
data class NotificationLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val status: LogStatus,
)

object Categories {
    const val NEEDS = "Necesidades"
    const val WANTS = "Gustos"
    const val SAVINGS = "Ahorro"
    const val OTHER = "Otras"

    /** Transporte por gusto (taxi/Uber de salida). Se guarda distinto para saber su sección. */
    const val TRANSPORT_WANT = "Transporte (gusto)"

    /** Nombre a mostrar dentro del menú de su sección. */
    fun shortName(category: String) = category.removeSuffix(" (gusto)")

    /** Secciones de gasto (regla 50/30/20) y sus categorías. */
    val expenseGroups: LinkedHashMap<String, List<String>> = linkedMapOf(
        NEEDS to listOf("Mercado", "Transporte", "Salud", "Educación"),
        WANTS to listOf("Comida", "Ropa", TRANSPORT_WANT, "Entretenimiento", "Compras", "Viajes"),
        SAVINGS to listOf("Ahorro", "Inversión"),
    )
    val expenseOther = listOf("Transferencias")
    val expense = expenseGroups.values.flatten() + expenseOther
    val income = listOf("Salario", "Transferencias", "Ventas", "Otros")
    fun forType(type: TxType) = if (type == TxType.INCOME) income else expense

    /** "Comida" -> "Gustos"; null si no pertenece a ninguna sección. */
    fun groupOf(category: String): String? = expenseGroups.entries.firstOrNull { category in it.value }?.key
}

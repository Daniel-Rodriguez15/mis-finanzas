package com.finanzas.app.notif

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.finanzas.app.MainActivity
import com.finanzas.app.R
import com.finanzas.app.data.AppDatabase
import com.finanzas.app.data.LogStatus
import com.finanzas.app.data.Movement
import com.finanzas.app.data.NotificationLog
import com.finanzas.app.data.MerchantCatalog
import com.finanzas.app.data.MerchantMatcher
import com.finanzas.app.data.Prefs
import com.finanzas.app.data.SeenKey
import com.finanzas.app.data.TxType
import com.finanzas.app.ui.formatMoney
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Servicio que Android llama cada vez que llega una notificación (requiere "Acceso a notificaciones"). */
class TransactionListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, recovering = false)

    /**
     * Cada vez que Android (re)conecta el lector —al encender el celular, si el sistema lo cerró, o al
     * actualizar la app— se revisan las notificaciones que siguen en la barra. Así no se pierden las que
     * llegaron mientras el lector estaba apagado. Las que ya se habían guardado se ignoran (mismo dedupKey).
     */
    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it, recovering = true) }
        // Las marcas de "ya visto" solo hacen falta mientras la notificación pueda seguir en la barra.
        scope.launch { AppDatabase.get(this@TransactionListenerService).seenKeyDao().trimOlderThan(System.currentTimeMillis() - 30L * 24 * 3600_000) }
    }

    private fun handle(sbn: StatusBarNotification, recovering: Boolean) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (text.isBlank() && title.isBlank()) return
        val pkg = sbn.packageName
        if (!NotificationParser.containsAmount("$title $text")) {
            // Sin monto: no se registra, pero si es de un banco que lees y parece un movimiento,
            // queda en el historial para poder revisarlo (ej. "Recibiste plata" sin valor).
            if (!recovering && Prefs.isMonitored(this, pkg) && !KnownApps.isSmsApp(pkg) && NotificationParser.looksLikeTransaction(title, text)) {
                val label = appLabel(this, pkg)
                val at = sbn.postTime
                scope.launch {
                    val db = AppDatabase.get(this@TransactionListenerService)
                    db.logDao().insert(NotificationLog(0, pkg, label, title, text, at, LogStatus.UNRECOGNIZED))
                    db.logDao().trim()
                }
            }
            return
        }

        val monitored = Prefs.isMonitored(this, pkg)
        val label = appLabel(this, pkg)
        val postTime = sbn.postTime

        scope.launch {
            val ctx = this@TransactionListenerService
            val db = AppDatabase.get(ctx)
            val raw = listOf(title, text).filter { it.isNotBlank() }.joinToString("\n")
            val dedupBase = "$pkg|${(title + text).hashCode()}|${postTime / 120_000}"

            val status: LogStatus = if (!monitored) {
                LogStatus.NOT_MONITORED
            } else {
                val account = db.accountDao().findByPackage(pkg)
                val cajitas = account?.let { acc -> db.accountDao().getAll().filter { it.parentId == acc.id && !it.isCredit } }.orEmpty()
                val cajitaMove = if (cajitas.isNotEmpty()) NotificationParser.parseCajita(title, text, cajitas.map { it.name }) else null

                val movement: Movement? = when {
                    cajitaMove != null && account != null -> {
                        val cajita = cajitas[cajitaMove.cajitaIndex]
                        Movement(
                            amountCents = cajitaMove.amountCents,
                            type = TxType.TRANSFER,
                            category = "Cajitas",
                            description = if (cajitaMove.toCajita) "${account.name} → ${cajita.name}" else "${cajita.name} → ${account.name}",
                            source = label,
                            timestamp = postTime,
                            rawText = raw,
                            dedupKey = "$dedupBase|cajita",
                            accountId = if (cajitaMove.toCajita) account.id else cajita.id,
                            toAccountId = if (cajitaMove.toCajita) cajita.id else account.id,
                        )
                    }
                    // Menciona una cajita pero no sabemos cuál: mejor no inventar un gasto.
                    "cajita" in NotificationParser.normalize("$title $text") -> null
                    else -> NotificationParser.parse(title, text, KnownApps.isSmsApp(pkg))?.let { p ->
                        // ¿En qué comercio? (catálogo + los que creaste + los nombres que la app aprendió de ti)
                        val merchantKey = if (p.type == TxType.EXPENSE) {
                            val md = db.merchantDao()
                            MerchantMatcher.match(
                                NotificationParser.withoutBankNames("$title $text"),
                                learned = md.getAliases().associate { it.alias to it.merchantKey },
                                custom = md.getCustom().map { it.toMerchant() },
                            )
                        } else null
                        val merchant = MerchantCatalog.byKey(merchantKey)
                            ?: merchantKey?.let { k -> db.merchantDao().getCustom().firstOrNull { it.key == k }?.toMerchant() }
                        // Si habla de "crédito" y la cuenta tiene una tarjeta de crédito, va a la tarjeta.
                        val credit = account?.let { acc ->
                            if ("credito" in NotificationParser.normalize("$title $text"))
                                db.accountDao().getAll().firstOrNull { it.parentId == acc.id && it.isCredit } else null
                        }
                        // Plata: "Depósito de Ana a tu Bolsillo" entra a la cajita, no a la cuenta.
                        val pocket = NotificationParser.pocketIndex("$title $text", cajitas.map { it.name })?.let(cajitas::get)
                        Movement(
                            amountCents = p.amountCents,
                            type = p.type,
                            category = merchant?.category?.takeIf { it.isNotBlank() } ?: p.category,
                            description = p.counterparty ?: title.ifBlank { label }.take(40),
                            source = label,
                            timestamp = postTime,
                            rawText = raw,
                            dedupKey = "$dedupBase|${p.amountCents}",
                            accountId = credit?.id ?: pocket?.id ?: account?.id,
                            needsReview = true,
                            merchant = merchantKey,
                        )
                    }
                }

                if (movement == null) {
                    LogStatus.UNRECOGNIZED
                } else {
                    // Primero se anota la notificación como vista: si ya se había procesado antes
                    // (aunque luego la juntaras o borraras), no se vuelve a registrar.
                    val firstTime = db.seenKeyDao().insert(SeenKey(movement.dedupKey!!, postTime)) != -1L
                    val id = if (firstTime) db.movementDao().insert(movement) else -1L
                    if (id == -1L) {
                        LogStatus.DUPLICATE
                    } else {
                        // ¿Ya llegó el mismo monto por otra app hace poco? (transferencia entre tus cuentas,
                        // o Google Wallet + el banco). Se marca para que puedas juntarlos con un toque.
                        if (movement.type != TxType.TRANSFER) {
                            val window = 15 * 60_000L
                            db.movementDao().findTwin(id, movement.amountCents, movement.source, postTime, postTime - window, postTime + window)
                                ?.let { twin -> db.movementDao().setLink(id, twin.id) }
                        }
                        if (Prefs.notifyOnRegister(ctx) && !recovering) {
                            showRegistered(ctx, movement.copy(id = id), account?.name ?: label)
                        }
                        LogStatus.REGISTERED
                    }
                }
            }
            // Al recuperar, solo se anota en el historial lo que sí se registró (para no repetir el resto).
            if (status == LogStatus.REGISTERED || (!recovering && status != LogStatus.DUPLICATE)) {
                db.logDao().insert(NotificationLog(0, pkg, label, title, text, postTime, status))
                db.logDao().trim()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "registrados"

        fun appLabel(context: Context, pkg: String): String =
            KnownApps.labelFor(pkg) ?: try {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) {
                pkg
            }

        /** Aviso propio: "Gasto registrado: -$50.000 · EXITO (Nu)". */
        fun showRegistered(context: Context, m: Movement, accountName: String) {
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return

            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Movimientos registrados", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val (titleText, sign) = when (m.type) {
                TxType.INCOME -> "Ingreso registrado" to "+"
                TxType.EXPENSE -> "Gasto registrado" to "-"
                TxType.TRANSFER -> "Movimiento entre cuentas" to ""
            }
            val intent = PendingIntent.getActivity(
                context, m.id.toInt(),
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_MOVEMENT_ID, m.id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_money)
                .setContentTitle("$titleText: $sign${formatMoney(m.amountCents)}")
                .setContentText(
                    if (m.needsReview) "${m.description} · $accountName — toca para elegir dónde va"
                    else "${m.description} · $accountName"
                )
                .setContentIntent(intent)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(m.id.toInt(), notif)
        }
    }
}

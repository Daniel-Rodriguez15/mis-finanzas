package com.finanzas.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.finanzas.app.data.Account
import com.finanzas.app.data.AppDatabase
import com.finanzas.app.data.Movement
import com.finanzas.app.data.computeBalances
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.room.withTransaction

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)

    val movements = db.movementDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val accounts = db.accountDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** id de cuenta/cajita -> saldo actual en centavos */
    val balances = combine(db.accountDao().observeAll(), db.movementDao().observeAll(), ::computeBalances)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val logs = db.logDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Todos los comercios: genéricos + catálogo + los que creaste. */
    val merchants = db.merchantDao().observeCustom()
        .map { custom -> com.finanzas.app.data.MerchantCatalog.generics + custom.map { it.toMerchant() } + com.finanzas.app.data.MerchantCatalog.brands }
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.finanzas.app.data.MerchantCatalog.all)

    fun save(m: Movement) = viewModelScope.launch {
        if (m.id == 0L) {
            db.movementDao().insert(m)
        } else {
            val before = movements.value.firstOrNull { it.id == m.id }
            db.movementDao().update(m)
            learnMerchant(before, m)
        }
    }

    /**
     * Si a un movimiento que llegó por notificación le pones (o cambias) el comercio, la app recuerda
     * el nombre con que vino ("DLO*SPTFY BOGOTA" → Spotify) para reconocerlo sola la próxima vez.
     */
    private suspend fun learnMerchant(before: Movement?, after: Movement) {
        val key = after.merchant ?: return
        if (before == null || before.merchant == key || after.rawText == null) return
        val title = after.rawText.lineSequence().firstOrNull().orEmpty()
        val original = before.description
        if (original.isBlank() || original == title) return // texto genérico del título: no sirve como nombre
        val alias = com.finanzas.app.data.MerchantMatcher.norm(original)
        if (alias.length >= 3) db.merchantDao().upsertAlias(com.finanzas.app.data.MerchantAlias(alias, key))
    }

    /** Crea o edita un comercio tuyo. Devuelve su clave. */
    fun saveMerchant(key: String?, name: String, category: String, color: Long): String {
        val k = key ?: ("c:" + java.util.UUID.randomUUID().toString().take(8))
        viewModelScope.launch { db.merchantDao().upsertCustom(com.finanzas.app.data.CustomMerchant(k, name.trim(), category, color)) }
        return k
    }

    fun deleteMerchant(key: String) = viewModelScope.launch {
        db.merchantDao().detachMerchant(key)
        db.merchantDao().deleteAliasesFor(key)
        db.merchantDao().deleteCustom(key)
    }

    /** Junta varios movimientos en uno (ver data/Merge.kt). */
    fun merge(ids: Collection<Long>) = viewModelScope.launch {
        val items = movements.value.filter { it.id in ids }.sortedBy { it.timestamp }
        if (items.size < 2) return@launch
        val names = accounts.value.associate { it.id to accountLabel(it, accounts.value) }
        val r = com.finanzas.app.data.Merge.merge(items, names)
        db.withTransaction {
            db.movementDao().update(r.keep)
            items.filter { it.id in r.deleteIds }.forEach {
                db.movementDao().clearLinks(it.id)
                db.movementDao().delete(it)
            }
        }
    }

    /** "Son distintos": quita la marca de posible duplicado. */
    fun dismissDuplicate(id: Long) = viewModelScope.launch { db.movementDao().clearLinks(id) }

    fun delete(m: Movement) = viewModelScope.launch { db.movementDao().delete(m) }

    /** Escribe la copia de seguridad en el archivo que elegiste. */
    fun exportTo(uri: android.net.Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            val json = com.finanzas.app.data.Backup.export(db)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
            }
            "Copia guardada"
        }.getOrElse { "No se pudo guardar: ${it.message}" }
        onDone(msg)
    }

    /** Reemplaza tus datos por los de una copia de seguridad. */
    fun importFrom(uri: android.net.Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            val json = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            }
            val (a, m) = com.finanzas.app.data.Backup.import(db, json)
            "Copia restaurada: $a cuentas y $m movimientos"
        }.getOrElse { "No se pudo restaurar: ${it.message}" }
        onDone(msg)
    }

    fun clearLogs() = viewModelScope.launch { db.logDao().clear() }

    /**
     * Guarda una cuenta/cajita. [currentBalanceCents] es lo que el usuario dice que tiene hoy:
     * se ajusta el saldo inicial para que el saldo calculado coincida.
     */
    fun saveAccount(a: Account, currentBalanceCents: Long) = viewModelScope.launch {
        val computedWithoutInitial = (balances.value[a.id] ?: a.initialBalanceCents) - a.initialBalanceCents
        val fixed = a.copy(initialBalanceCents = currentBalanceCents - if (a.id == 0L) 0 else computedWithoutInitial)
        // Si la cuenta se enlaza a una app, esa app se empieza a leer.
        if (a.packageName != null && accounts.value.none { it.id == a.id && it.packageName == a.packageName }) {
            com.finanzas.app.data.Prefs.setMonitored(getApplication(), a.packageName, true)
        }
        if (fixed.isPrimary) db.accountDao().clearPrimary()
        if (fixed.id == 0L) db.accountDao().insert(fixed) else db.accountDao().update(fixed)
    }

    fun deleteAccount(a: Account) = viewModelScope.launch {
        val ids = listOf(a.id) + accounts.value.filter { it.parentId == a.id }.map { it.id }
        ids.forEach {
            db.movementDao().detachFrom(it)
            db.movementDao().detachTo(it)
        }
        db.accountDao().deleteWithChildren(a.id)
    }
}

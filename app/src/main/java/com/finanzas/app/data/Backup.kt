package com.finanzas.app.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

/** Copia de seguridad en un archivo JSON (cuentas + movimientos). */
object Backup {
    private const val VERSION = 1

    suspend fun export(db: AppDatabase): String {
        val root = JSONObject().put("app", "MisFinanzas").put("version", VERSION).put("exportedAt", System.currentTimeMillis())
        root.put("accounts", JSONArray().apply {
            db.accountDao().getAll().forEach { a ->
                put(JSONObject()
                    .put("id", a.id).put("name", a.name).put("parentId", a.parentId ?: JSONObject.NULL)
                    .put("packageName", a.packageName ?: JSONObject.NULL)
                    .put("initialBalanceCents", a.initialBalanceCents).put("isPrimary", a.isPrimary)
                    .put("sortOrder", a.sortOrder).put("kind", a.kind.name).put("creditLimitCents", a.creditLimitCents)
                    .put("countsInTotal", a.countsInTotal))
            }
        })
        root.put("movements", JSONArray().apply {
            db.movementDao().getAll().forEach { m ->
                put(JSONObject()
                    .put("id", m.id).put("amountCents", m.amountCents).put("type", m.type.name)
                    .put("category", m.category).put("description", m.description).put("source", m.source)
                    .put("timestamp", m.timestamp).put("rawText", m.rawText ?: JSONObject.NULL)
                    .put("dedupKey", m.dedupKey ?: JSONObject.NULL)
                    .put("accountId", m.accountId ?: JSONObject.NULL).put("toAccountId", m.toAccountId ?: JSONObject.NULL)
                    .put("needsReview", m.needsReview).put("merchant", m.merchant ?: JSONObject.NULL))
            }
        })
        root.put("customMerchants", JSONArray().apply {
            db.merchantDao().getCustom().forEach { put(JSONObject().put("key", it.key).put("name", it.name).put("category", it.category).put("color", it.color)) }
        })
        root.put("merchantAliases", JSONArray().apply {
            db.merchantDao().getAliases().forEach { put(JSONObject().put("alias", it.alias).put("merchantKey", it.merchantKey)) }
        })
        return root.toString(2)
    }

    private fun JSONObject.longOrNull(k: String): Long? = if (isNull(k)) null else getLong(k)
    private fun JSONObject.strOrNull(k: String): String? = if (isNull(k)) null else getString(k)

    /** Reemplaza todos los datos por los del archivo. Devuelve (cuentas, movimientos) importados. */
    suspend fun import(db: AppDatabase, json: String): Pair<Int, Int> {
        val root = JSONObject(json)
        require(root.optString("app") == "MisFinanzas") { "El archivo no es una copia de Mis Finanzas" }
        val accounts = root.getJSONArray("accounts").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Account(
                    id = o.getLong("id"), name = o.getString("name"), parentId = o.longOrNull("parentId"),
                    packageName = o.strOrNull("packageName"), initialBalanceCents = o.getLong("initialBalanceCents"),
                    isPrimary = o.getBoolean("isPrimary"), sortOrder = o.getInt("sortOrder"),
                    kind = AccountKind.valueOf(o.optString("kind", "ACCOUNT")), creditLimitCents = o.optLong("creditLimitCents", 0),
                    countsInTotal = o.optBoolean("countsInTotal", true),
                )
            }
        }
        val movements = root.getJSONArray("movements").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Movement(
                    id = o.getLong("id"), amountCents = o.getLong("amountCents"), type = TxType.valueOf(o.getString("type")),
                    category = o.getString("category"), description = o.getString("description"), source = o.getString("source"),
                    timestamp = o.getLong("timestamp"), rawText = o.strOrNull("rawText"), dedupKey = o.strOrNull("dedupKey"),
                    accountId = o.longOrNull("accountId"), toAccountId = o.longOrNull("toAccountId"),
                    needsReview = o.optBoolean("needsReview", false),
                    merchant = o.strOrNull("merchant"),
                )
            }
        }
        val customs = root.optJSONArray("customMerchants")?.let { arr ->
            (0 until arr.length()).map { i -> arr.getJSONObject(i).let { CustomMerchant(it.getString("key"), it.getString("name"), it.getString("category"), it.getLong("color")) } }
        }.orEmpty()
        val aliases = root.optJSONArray("merchantAliases")?.let { arr ->
            (0 until arr.length()).map { i -> arr.getJSONObject(i).let { MerchantAlias(it.getString("alias"), it.getString("merchantKey")) } }
        }.orEmpty()
        db.withTransaction {
            customs.forEach { db.merchantDao().upsertCustom(it) }
            aliases.forEach { db.merchantDao().upsertAlias(it) }
            db.movementDao().deleteAll()
            db.accountDao().deleteAll()
            db.accountDao().insertAll(accounts)
            db.movementDao().insertAll(movements)
        }
        return accounts.size to movements.size
    }
}

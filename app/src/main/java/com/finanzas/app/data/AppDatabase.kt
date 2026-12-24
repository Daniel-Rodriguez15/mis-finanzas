package com.finanzas.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface MovementDao {
    @Query("SELECT * FROM movements")
    suspend fun getAll(): List<Movement>

    @Insert
    suspend fun insertAll(list: List<Movement>)

    @Query("DELETE FROM movements")
    suspend fun deleteAll()

    @Query("SELECT * FROM movements ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<Movement>>

    /** Devuelve -1 si ya existía (mismo dedupKey). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(m: Movement): Long

    @Update
    suspend fun update(m: Movement)

    @Delete
    suspend fun delete(m: Movement)

    /** Otro movimiento con el mismo monto, de otra app, en la ventana de tiempo dada. */
    @Query(
        "SELECT * FROM movements WHERE id != :id AND amountCents = :amount AND source != :source " +
            "AND timestamp BETWEEN :from AND :to AND type != 'TRANSFER' ORDER BY ABS(timestamp - :at) LIMIT 1"
    )
    suspend fun findTwin(id: Long, amount: Long, source: String, at: Long, from: Long, to: Long): Movement?

    @Query("UPDATE movements SET linkedId = :linkedId WHERE id = :id")
    suspend fun setLink(id: Long, linkedId: Long?)

    @Query("UPDATE movements SET linkedId = NULL WHERE linkedId = :id OR id = :id")
    suspend fun clearLinks(id: Long)

    @Query("UPDATE movements SET accountId = NULL WHERE accountId = :accountId")
    suspend fun detachFrom(accountId: Long)

    @Query("UPDATE movements SET toAccountId = NULL WHERE toAccountId = :accountId")
    suspend fun detachTo(accountId: Long)
}

@Dao
interface AccountDao {
    @Insert
    suspend fun insertAll(list: List<Account>)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Query("SELECT * FROM accounts ORDER BY isPrimary DESC, sortOrder, id")
    fun observeAll(): Flow<List<Account>>

    @Query("SELECT * FROM accounts ORDER BY isPrimary DESC, sortOrder, id")
    suspend fun getAll(): List<Account>

    @Query("SELECT * FROM accounts WHERE packageName = :pkg AND parentId IS NULL LIMIT 1")
    suspend fun findByPackage(pkg: String): Account?

    @Insert
    suspend fun insert(a: Account): Long

    @Update
    suspend fun update(a: Account)

    @Query("UPDATE accounts SET isPrimary = 0")
    suspend fun clearPrimary()

    @Query("DELETE FROM accounts WHERE id = :id OR parentId = :id")
    suspend fun deleteWithChildren(id: Long)
}

@Dao
interface MerchantDao {
    @Query("SELECT * FROM custom_merchants ORDER BY name")
    fun observeCustom(): Flow<List<CustomMerchant>>

    @Query("SELECT * FROM custom_merchants")
    suspend fun getCustom(): List<CustomMerchant>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustom(m: CustomMerchant)

    @Query("DELETE FROM custom_merchants WHERE `key` = :key")
    suspend fun deleteCustom(key: String)

    @Query("SELECT * FROM merchant_aliases")
    suspend fun getAliases(): List<MerchantAlias>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlias(a: MerchantAlias)

    @Query("DELETE FROM merchant_aliases WHERE merchantKey = :key")
    suspend fun deleteAliasesFor(key: String)

    @Query("UPDATE movements SET merchant = NULL WHERE merchant = :key")
    suspend fun detachMerchant(key: String)
}

@Dao
interface SeenKeyDao {
    /** Devuelve -1 si ya se había visto. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(k: SeenKey): Long

    @Query("DELETE FROM seen_keys WHERE at < :before")
    suspend fun trimOlderThan(before: Long)
}

@Dao
interface LogDao {
    @Query("SELECT * FROM notification_log ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<NotificationLog>>

    @Insert
    suspend fun insert(l: NotificationLog)

    @Query("DELETE FROM notification_log WHERE id NOT IN (SELECT id FROM notification_log ORDER BY timestamp DESC LIMIT 200)")
    suspend fun trim()

    @Query("DELETE FROM notification_log")
    suspend fun clear()
}

@Database(entities = [Movement::class, NotificationLog::class, Account::class, SeenKey::class, CustomMerchant::class, MerchantAlias::class], version = 8, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun movementDao(): MovementDao
    abstract fun logDao(): LogDao
    abstract fun accountDao(): AccountDao
    abstract fun seenKeyDao(): SeenKeyDao
    abstract fun merchantDao(): MerchantDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        private const val CREATE_ACCOUNTS =
            "CREATE TABLE IF NOT EXISTS `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `parentId` INTEGER, `packageName` TEXT, " +
                "`initialBalanceCents` INTEGER NOT NULL, `isPrimary` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL)"

        /** Cuentas iniciales: Nu (principal, con cajitas), Nequi, Banco Falabella y Efectivo. */
        private fun seedAccounts(db: SupportSQLiteDatabase) {
            val rows = listOf(
                "(1, 'Nu', NULL, 'com.nu.production', 0, 1, 0)",
                "(2, 'Nequi', NULL, 'com.nequi.MobileApp', 0, 0, 1)",
                "(3, 'Banco Falabella', NULL, 'co.com.bancofalabella.mobile.omc', 0, 0, 2)",
                "(4, 'Efectivo', NULL, NULL, 0, 0, 3)",
                "(5, 'Mío', 1, NULL, 0, 0, 0)",
                "(6, 'Compartida', 1, NULL, 0, 0, 1)",
                "(7, 'Ahorro', 1, NULL, 0, 0, 2)",
            )
            db.execSQL(
                "INSERT OR IGNORE INTO accounts (id, name, parentId, packageName, initialBalanceCents, isPrimary, sortOrder) VALUES " +
                    rows.joinToString(", ")
            )
        }

        private fun seedCredit(db: SupportSQLiteDatabase) {
            db.execSQL(
                "INSERT OR IGNORE INTO accounts (id, name, parentId, packageName, initialBalanceCents, isPrimary, sortOrder, kind, creditLimitCents) " +
                    "VALUES (8, 'Tarjeta de crédito', 1, NULL, 0, 0, 10, 'CREDIT', 0)"
            )
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN kind TEXT NOT NULL DEFAULT 'ACCOUNT'")
                db.execSQL("ALTER TABLE accounts ADD COLUMN creditLimitCents INTEGER NOT NULL DEFAULT 0")
                seedCredit(db)
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN countsInTotal INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE movements ADD COLUMN merchant TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS `custom_merchants` (`key` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `color` INTEGER NOT NULL, PRIMARY KEY(`key`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `merchant_aliases` (`alias` TEXT NOT NULL, `merchantKey` TEXT NOT NULL, PRIMARY KEY(`alias`))")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `seen_keys` (`key` TEXT NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`key`))")
                // Lo ya registrado cuenta como visto
                db.execSQL("INSERT OR IGNORE INTO seen_keys (`key`, `at`) SELECT dedupKey, timestamp FROM movements WHERE dedupKey IS NOT NULL")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE movements ADD COLUMN linkedId INTEGER")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movements_timestamp` ON `movements` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movements_accountId` ON `movements` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movements_toAccountId` ON `movements` (`toAccountId`)")
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_ACCOUNTS)
                db.execSQL("ALTER TABLE movements ADD COLUMN accountId INTEGER")
                db.execSQL("ALTER TABLE movements ADD COLUMN toAccountId INTEGER")
                db.execSQL("ALTER TABLE movements ADD COLUMN needsReview INTEGER NOT NULL DEFAULT 0")
                seedAccounts(db)
                db.execSQL("UPDATE movements SET accountId = 1 WHERE source = 'Nu'")
                db.execSQL("UPDATE movements SET accountId = 2 WHERE source = 'Nequi'")
                db.execSQL("UPDATE movements SET accountId = 3 WHERE source = 'Banco Falabella'")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext, AppDatabase::class.java, "finanzas.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            seedAccounts(db)
                            seedCredit(db)
                        }
                    })
                    .build().also { instance = it }
            }
    }
}

/** Saldo de cada cuenta/cajita según sus movimientos. */
fun computeBalances(accounts: List<Account>, movements: List<Movement>): Map<Long, Long> {
    val bal = accounts.associate { it.id to it.initialBalanceCents }.toMutableMap()
    for (m in movements) {
        val from = m.accountId
        when (m.type) {
            TxType.INCOME -> if (from != null && from in bal) bal[from] = bal[from]!! + m.amountCents
            TxType.EXPENSE -> if (from != null && from in bal) bal[from] = bal[from]!! - m.amountCents
            TxType.TRANSFER -> {
                if (from != null && from in bal) bal[from] = bal[from]!! - m.amountCents
                val to = m.toAccountId
                if (to != null && to in bal) bal[to] = bal[to]!! + m.amountCents
            }
        }
    }
    return bal
}

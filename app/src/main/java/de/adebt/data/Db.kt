package de.adebt.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Entity(tableName = "person")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    /** Profile picture: 0 = the name's initial, 1..[PERSON_ICONS] = one of the built-in pictograms. */
    @ColumnInfo(defaultValue = "0") val icon: Int = 0,
)

/** Number of built-in pictograms a person can get as profile picture (see ui/Components.kt). */
const val PERSON_ICONS = 24

/** A single debt. Amounts in cents. [dueAt] = UTC midnight of the due date. */
@Entity(tableName = "debt", indices = [Index("personId")])
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val amount: Long,
    val reason: String? = null,
    val createdAt: Long,
    val dueAt: Long? = null,
    val manualSettledAt: Long? = null,
    /** How the entry was made: [SOURCE_MANUAL] or [SOURCE_NFC]. */
    @ColumnInfo(defaultValue = "0") val source: Int = SOURCE_MANUAL,
    /**
     * 1..31: this entry is the newest of a monthly series and is copied again on that day of
     * the next month (see `dueRepeats` in Logic.kt). 0: no repetition.
     */
    @ColumnInfo(defaultValue = "0") val repeatDay: Int = 0,
) {
    companion object {
        const val SOURCE_MANUAL = 0
        const val SOURCE_NFC = 1
    }
}

val Debt.viaNfc: Boolean get() = source == Debt.SOURCE_NFC

/** Partial or full payment by a person; applied FIFO to the oldest open items. */
@Entity(tableName = "payment", indices = [Index("personId")])
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val amount: Long,
    val createdAt: Long,
)

@Dao
interface AdebtDao {
    @Query("SELECT * FROM person") fun persons(): Flow<List<Person>>
    @Query("SELECT * FROM debt") fun debts(): Flow<List<Debt>>
    @Query("SELECT * FROM payment") fun payments(): Flow<List<Payment>>

    @Query("SELECT * FROM person") suspend fun allPersons(): List<Person>
    @Query("SELECT * FROM debt") suspend fun allDebts(): List<Debt>
    @Query("SELECT * FROM payment") suspend fun allPayments(): List<Payment>

    @Query("SELECT * FROM person WHERE name = :name COLLATE NOCASE LIMIT 1") suspend fun personByName(name: String): Person?
    @Query("SELECT COUNT(*) FROM debt WHERE personId = :pid") suspend fun debtCount(pid: Long): Int
    @Query("SELECT COUNT(*) FROM payment WHERE personId = :pid") suspend fun paymentCount(pid: Long): Int
    @Query("SELECT * FROM person WHERE id = :id") suspend fun person(id: Long): Person?

    @Insert suspend fun insertPerson(p: Person): Long
    @Insert suspend fun insertDebt(d: Debt): Long
    @Insert suspend fun insertPayment(p: Payment): Long
    @Insert suspend fun insertPersons(p: List<Person>)
    @Insert suspend fun insertDebts(d: List<Debt>)
    @Insert suspend fun insertPayments(p: List<Payment>)
    @Update suspend fun updateDebt(d: Debt)
    @Update suspend fun updatePerson(p: Person)

    @Query("DELETE FROM debt WHERE id = :id") suspend fun deleteDebt(id: Long)
    @Query("DELETE FROM payment WHERE id = :id") suspend fun deletePayment(id: Long)
    @Query("DELETE FROM person WHERE id = :id") suspend fun deletePersonRow(id: Long)
    @Query("DELETE FROM debt WHERE personId = :id") suspend fun deleteDebtsOf(id: Long)
    @Query("DELETE FROM payment WHERE personId = :id") suspend fun deletePaymentsOf(id: Long)
    @Query("DELETE FROM person") suspend fun clearPersons()
    @Query("DELETE FROM debt") suspend fun clearDebts()
    @Query("DELETE FROM payment") suspend fun clearPayments()

    @Transaction
    suspend fun deletePerson(id: Long) { deletePaymentsOf(id); deleteDebtsOf(id); deletePersonRow(id) }

    /**
     * Books all monthly repetitions that are due at [now]. One transaction, so a series is never
     * copied twice. Returns the new entries with their ids (for reminders).
     */
    @Transaction
    suspend fun applyRepeats(now: Long, zone: java.time.ZoneId): List<Debt> {
        val out = ArrayList<Debt>()
        for ((old, copies) in dueRepeats(allDebts(), now, zone)) {
            updateDebt(old.copy(repeatDay = 0))
            copies.forEach { out += it.copy(id = insertDebt(it)) }
        }
        return out
    }

    @Transaction
    suspend fun replaceAll(p: List<Person>, d: List<Debt>, pay: List<Payment>) {
        clearPayments(); clearDebts(); clearPersons()
        insertPersons(p); insertDebts(d); insertPayments(pay)
    }
}

@Database(entities = [Person::class, Debt::class, Payment::class], version = 3, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AdebtDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(ctx: Context): AppDb = instance ?: synchronized(this) {
            instance ?: build(ctx.applicationContext).also { instance = it }
        }

        private fun build(c: Context): AppDb =
            Room.databaseBuilder(c, AppDb::class.java, DbKey.DB_NAME)
                .openHelperFactory(LazyCipherFactory(c))
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        /** 1 -> 2: debts remember whether they were booked by NFC. Existing entries count as manual. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(SQL_1_2)
            }
        }

        /**
         * 2 -> 3: monthly repetition of debts (0 = off) and a pictogram per person (0 = initial).
         * Existing data keeps its behaviour and look.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                SQL_2_3.forEach { db.execSQL(it) }
            }
        }

        internal const val SQL_1_2 = "ALTER TABLE debt ADD COLUMN source INTEGER NOT NULL DEFAULT 0"
        internal val SQL_2_3 = listOf(
            "ALTER TABLE debt ADD COLUMN repeatDay INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE person ADD COLUMN icon INTEGER NOT NULL DEFAULT 0",
        )
    }
}

/**
 * Opens SQLCipher only when Room first touches the database, which Room always does on a
 * background thread. Loading the native library, the Keystore and a possible key migration
 * then never block the main thread while the app starts.
 */
private class LazyCipherFactory(private val ctx: Context) : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper =
        object : SupportSQLiteOpenHelper {
            @Volatile private var wal: Boolean? = null
            private val helper = lazy {
                SupportOpenHelperFactory(DbKey.cipherKey(ctx)).create(configuration)
                    .also { h -> wal?.let { h.setWriteAheadLoggingEnabled(it) } }
            }

            override val databaseName: String? get() = configuration.name

            // Room calls this while building, before the first query: remember it until then.
            override fun setWriteAheadLoggingEnabled(enabled: Boolean) {
                if (helper.isInitialized()) helper.value.setWriteAheadLoggingEnabled(enabled) else wal = enabled
            }

            override val writableDatabase: SupportSQLiteDatabase get() = helper.value.writableDatabase
            override val readableDatabase: SupportSQLiteDatabase get() = helper.value.readableDatabase
            override fun close() { if (helper.isInitialized()) helper.value.close() }
        }
}

/** SQLCipher's raw key form `x'<64 hex digits>'` for a 64-hex-digit secret, else null. */
internal fun rawCipherKey(pass: ByteArray): ByteArray? {
    val hex = String(pass, Charsets.US_ASCII)
    if (hex.length != 64 || hex.any { it !in '0'..'9' && it !in 'a'..'f' }) return null
    return "x'$hex'".toByteArray(Charsets.US_ASCII)
}

/** Random DB key, protected by a non-exportable key in the Android Keystore. */
internal object DbKey {
    const val DB_NAME = "adebt.db"
    private const val ALIAS = "adebt_db_key"
    private const val RAW = "raw"

    /**
     * The key handed to SQLCipher. The stored secret is 32 random bytes as 64 hex digits.
     * Up to 1.9.0 it was used as a passphrase, so SQLCipher ran PBKDF2 (256,000 rounds) on
     * every connection, which took a second or more on old phones. Since 1.9.1 the same
     * secret is used as a raw 256-bit key (`x'…'`), which skips that step. Its strength is
     * unchanged: a random 256-bit key gains nothing from key stretching.
     * An existing database is re-encrypted once; if that fails, the old passphrase stays in use.
     */
    fun cipherKey(ctx: Context): ByteArray {
        System.loadLibrary("sqlcipher")
        val pass = get(ctx)
        val raw = rawCipherKey(pass) ?: return pass
        val prefs = ctx.getSharedPreferences("adebt_key", Context.MODE_PRIVATE)
        if (prefs.getBoolean(RAW, false)) return raw
        val file = ctx.getDatabasePath(DB_NAME)
        if (!file.exists() || toRawKey(file, pass, raw)) {
            prefs.edit().putBoolean(RAW, true).commit()
            return raw
        }
        return pass
    }

    /** Re-encrypts [file] from the passphrase to the raw key. True if it opens with the raw key afterwards. */
    private fun toRawKey(file: File, pass: ByteArray, raw: ByteArray): Boolean {
        if (opens(file, raw)) return true // re-encrypted earlier, but the flag was not saved
        runCatching { open(file, pass).use { it.changePassword(raw) } }
        return opens(file, raw)
    }

    private fun opens(file: File, key: ByteArray): Boolean = runCatching {
        open(file, key).use { db -> db.rawQuery("SELECT count(*) FROM sqlite_master", arrayOf<String>()).use { it.moveToFirst() } }
    }.getOrDefault(false)

    // Never let a wrong key or a failed check delete the database file.
    private val keepFile = DatabaseErrorHandler { _, _ -> }

    private fun open(file: File, key: ByteArray): SQLiteDatabase =
        SQLiteDatabase.openDatabase(file.path, key, null, SQLiteDatabase.OPEN_READWRITE, keepFile, null)

    fun get(ctx: Context): ByteArray {
        val prefs = ctx.getSharedPreferences("adebt_key", Context.MODE_PRIVATE)
        val key = keystoreKey()
        prefs.getString("k", null)?.let { stored ->
            val raw = Base64.decode(stored, Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw, 0, 12))
            return c.doFinal(raw, 12, raw.size - 12)
        }
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val pass = bytes.joinToString("") { "%02x".format(it) }.toByteArray()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key)
        val out = c.iv + c.doFinal(pass)
        prefs.edit().putString("k", Base64.encodeToString(out, Base64.NO_WRAP)).commit()
        return pass
    }

    private fun keystoreKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return g.generateKey()
    }
}

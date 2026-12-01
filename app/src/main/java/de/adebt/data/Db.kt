package de.adebt.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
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
)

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

    @Transaction
    suspend fun replaceAll(p: List<Person>, d: List<Debt>, pay: List<Payment>) {
        clearPayments(); clearDebts(); clearPersons()
        insertPersons(p); insertDebts(d); insertPayments(pay)
    }
}

@Database(entities = [Person::class, Debt::class, Payment::class], version = 2, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AdebtDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(ctx: Context): AppDb = instance ?: synchronized(this) {
            instance ?: build(ctx.applicationContext).also { instance = it }
        }

        private fun build(c: Context): AppDb {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(c, AppDb::class.java, "adebt.db")
                .openHelperFactory(SupportOpenHelperFactory(DbKey.get(c)))
                .addMigrations(MIGRATION_1_2)
                .build()
        }

        /** 1 -> 2: debts remember whether they were booked by NFC. Existing entries count as manual. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE debt ADD COLUMN source INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}

/** Random DB key, protected by a non-exportable key in the Android Keystore. */
internal object DbKey {
    private const val ALIAS = "adebt_db_key"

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

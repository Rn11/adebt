package de.adebt

import android.content.Context
import android.net.Uri
import de.adebt.data.AppDb
import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import de.adebt.data.PERSON_ICONS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted backup file: magic(6) | salt(16) | IV(12) | AES-256-GCM(JSON).
 *
 * - "ADEBT2" (written since 1.3.1): PBKDF2-HMAC-SHA256 with 600,000 rounds; magic and salt are
 *   authenticated as GCM associated data.
 * - "ADEBT1" (older files, still readable): 210,000 rounds, no associated data.
 *
 * The crypto and the JSON (de)serialisation are pure functions so they can be unit tested.
 */
object Backup {
    private val MAGIC_V1 = "ADEBT1".toByteArray(Charsets.US_ASCII)
    private val MAGIC_V2 = "ADEBT2".toByteArray(Charsets.US_ASCII)
    private const val SALT_END = 22
    private const val HEADER = 34
    private const val ROUNDS_V1 = 210_000
    private const val ROUNDS_V2 = 600_000

    /** Upper bounds that only exist to reject absurd or hostile files early. */
    const val MAX_FILE_BYTES = 32 * 1024 * 1024
    const val MAX_ROWS = 200_000
    const val MAX_NAME = 1_000
    const val MAX_REASON = 4_000
    /** 1900-01-01 .. 2200-01-01 (UTC), in milliseconds. */
    val TIME_RANGE = -2_208_988_800_000L..7_258_118_400_000L

    class WrongPassword : Exception(L.wrongPassword)
    class BadFile : Exception(L.badFile)

    class Data(val persons: List<Person>, val debts: List<Debt>, val payments: List<Payment>)

    private fun key(pw: CharArray, salt: ByteArray, rounds: Int): SecretKeySpec {
        val spec = PBEKeySpec(pw, salt, rounds, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    fun encrypt(plain: ByteArray, pw: CharArray): ByteArray {
        val salt = newSalt()
        return encryptWithKey(plain, salt, deriveKey(pw, salt))
    }

    fun newSalt() = ByteArray(16).also { SecureRandom().nextBytes(it) }

    /** The AES key of an "ADEBT2" file for this password and salt (the slow PBKDF2 step). */
    fun deriveKey(pw: CharArray, salt: ByteArray): ByteArray = key(pw, salt, ROUNDS_V2).encoded

    /**
     * Same file format as [encrypt], with a key derived earlier by [deriveKey]. Used by the
     * automatic backup, which keeps the derived key (never the password) and so needs no password
     * each week. Every file gets a fresh IV; the file still opens with the password alone.
     */
    fun encryptWithKey(plain: ByteArray, salt: ByteArray, key: ByteArray): ByteArray {
        require(salt.size == 16 && key.size == 32)
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIC_V2 + salt)
        return MAGIC_V2 + salt + iv + c.doFinal(plain)
    }

    /** @throws BadFile if this is not a backup file, [WrongPassword] if it cannot be decrypted. */
    fun decrypt(raw: ByteArray, pw: CharArray): ByteArray {
        if (raw.size < HEADER + 16) throw BadFile()
        val magic = raw.copyOfRange(0, 6)
        val v2 = magic.contentEquals(MAGIC_V2)
        if (!v2 && !magic.contentEquals(MAGIC_V1)) throw BadFile()
        val salt = raw.copyOfRange(6, SALT_END)
        try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(pw, salt, if (v2) ROUNDS_V2 else ROUNDS_V1), GCMParameterSpec(128, raw, SALT_END, 12))
            if (v2) c.updateAAD(raw, 0, SALT_END)
            return c.doFinal(raw, HEADER, raw.size - HEADER)
        } catch (e: GeneralSecurityException) {
            // Wrong password and a damaged or manipulated file look the same to AES-GCM.
            throw WrongPassword()
        }
    }

    private fun Long?.orNull(): Any = this ?: JSONObject.NULL
    private fun JSONObject.longOrNull(k: String): Long? = if (isNull(k)) null else getLong(k)

    fun toJson(d: Data): String = JSONObject()
        .put("v", 1)
        .put("persons", JSONArray(d.persons.map {
            JSONObject().put("id", it.id).put("name", it.name).put("c", it.createdAt).put("icon", it.icon)
        }))
        .put("debts", JSONArray(d.debts.map {
            JSONObject().put("id", it.id).put("p", it.personId).put("a", it.amount)
                .put("r", it.reason ?: JSONObject.NULL).put("c", it.createdAt)
                .put("due", it.dueAt.orNull()).put("s", it.manualSettledAt.orNull())
                .put("src", it.source).put("rep", it.repeatDay)
        }))
        .put("payments", JSONArray(d.payments.map {
            JSONObject().put("id", it.id).put("p", it.personId).put("a", it.amount).put("c", it.createdAt)
        }))
        .toString()

    /** Parses and validates the whole file content. Nothing is imported unless everything is consistent. */
    fun parse(json: String): Data {
        val data = try {
            val o = JSONObject(json)
            if (o.optInt("v", 1) != 1) throw BadFile()
            fun arr(k: String): List<JSONObject> {
                val a = o.getJSONArray(k)
                if (a.length() > MAX_ROWS) throw BadFile()
                return (0 until a.length()).map { a.getJSONObject(it) }
            }
            Data(
                // "icon" was added in 1.10.0; older backups show the initial.
                arr("persons").map { Person(it.getLong("id"), it.getString("name"), it.getLong("c"), if (it.has("icon")) it.getInt("icon") else 0) },
                arr("debts").map {
                    Debt(
                        it.getLong("id"), it.getLong("p"), it.getLong("a"),
                        if (it.isNull("r")) null else it.getString("r"), it.getLong("c"),
                        it.longOrNull("due"), it.longOrNull("s"),
                        // "src" was added in 1.5.0; older backups have no source = manual.
                        if (it.has("src")) it.getInt("src") else Debt.SOURCE_MANUAL,
                        // "rep" (monthly repetition day) was added in 1.10.0; older backups: none.
                        if (it.has("rep")) it.getInt("rep") else 0,
                    )
                },
                arr("payments").map { Payment(it.getLong("id"), it.getLong("p"), it.getLong("a"), it.getLong("c")) },
            )
        } catch (e: JSONException) {
            throw BadFile()
        } catch (e: StackOverflowError) {
            throw BadFile() // absurdly deep nesting in a crafted file
        }
        if (!valid(data)) throw BadFile()
        return data
    }

    private fun valid(d: Data): Boolean {
        fun time(t: Long?) = t == null || t in TIME_RANGE
        fun unique(ids: List<Long>) = ids.all { it > 0 } && ids.toSet().size == ids.size
        val persons = d.persons.map { it.id }.toSet()
        return unique(d.persons.map { it.id }) && unique(d.debts.map { it.id }) && unique(d.payments.map { it.id }) &&
            d.persons.all { it.name.isNotBlank() && it.name.length <= MAX_NAME && time(it.createdAt) && it.icon in 0..PERSON_ICONS } &&
            d.debts.all {
                it.personId in persons && it.amount in 1..MAX_CENTS && (it.reason?.length ?: 0) <= MAX_REASON &&
                    time(it.createdAt) && time(it.dueAt) && time(it.manualSettledAt) && it.source in Debt.SOURCE_MANUAL..Debt.SOURCE_NFC &&
                    it.repeatDay in 0..31
            } &&
            d.payments.all { it.personId in persons && it.amount in 1..MAX_CENTS && time(it.createdAt) }
    }

    /** Reads at most [MAX_FILE_BYTES]; a larger file cannot be an Adebt backup. */
    fun readCapped(input: InputStream, max: Int = MAX_FILE_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > max) throw BadFile()
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    suspend fun currentJson(ctx: Context): String {
        val dao = AppDb.get(ctx).dao()
        return toJson(Data(dao.allPersons(), dao.allDebts(), dao.allPayments()))
    }

    suspend fun export(ctx: Context, uri: Uri, pw: CharArray) = withContext(Dispatchers.IO) {
        val json = currentJson(ctx)
        // Encrypt first: if anything fails, the target file is not touched.
        val file = encrypt(json.toByteArray(Charsets.UTF_8), pw)
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(file) }
    }

    suspend fun import(ctx: Context, uri: Uri, pw: CharArray) = withContext(Dispatchers.IO) {
        val raw = ctx.contentResolver.openInputStream(uri)?.use { readCapped(it) } ?: throw BadFile()
        val data = parse(String(decrypt(raw, pw), Charsets.UTF_8))
        val dao = AppDb.get(ctx).dao()
        val old = dao.allDebts()
        dao.replaceAll(data.persons, data.debts, data.payments) // one transaction: all or nothing
        // Only touch the reminders once the new data is really in place.
        old.forEach { Reminders.cancel(ctx, it.id) }
        Reminders.rescheduleAll(ctx)
    }
}

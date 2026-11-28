package de.adebt

import android.content.Context
import android.net.Uri
import de.adebt.data.AppDb
import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-encrypted backup file: "ADEBT1" | Salt(16) | IV(12) | AES-256-GCM(JSON). */
object Backup {
    private val MAGIC = "ADEBT1".toByteArray()

    class WrongPassword : Exception(L.wrongPassword)
    class BadFile : Exception(L.badFile)

    private fun key(pw: CharArray, salt: ByteArray) = SecretKeySpec(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pw, salt, 210_000, 256)).encoded, "AES",
    )

    private fun Long?.orNull(): Any = this ?: JSONObject.NULL
    private fun JSONObject.longOrNull(k: String): Long? = if (isNull(k)) null else getLong(k)

    suspend fun export(ctx: Context, uri: Uri, pw: CharArray) = withContext(Dispatchers.IO) {
        val dao = AppDb.get(ctx).dao()
        val json = JSONObject()
            .put("v", 1)
            .put("persons", JSONArray(dao.allPersons().map {
                JSONObject().put("id", it.id).put("name", it.name).put("c", it.createdAt)
            }))
            .put("debts", JSONArray(dao.allDebts().map {
                JSONObject().put("id", it.id).put("p", it.personId).put("a", it.amount)
                    .put("r", it.reason ?: JSONObject.NULL).put("c", it.createdAt)
                    .put("due", it.dueAt.orNull()).put("s", it.manualSettledAt.orNull())
            }))
            .put("payments", JSONArray(dao.allPayments().map {
                JSONObject().put("id", it.id).put("p", it.personId).put("a", it.amount).put("c", it.createdAt)
            }))
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(pw, salt))
        val ct = c.doFinal(json.toString().toByteArray())
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use {
            it.write(MAGIC); it.write(salt); it.write(c.iv); it.write(ct)
        }
    }

    suspend fun import(ctx: Context, uri: Uri, pw: CharArray) = withContext(Dispatchers.IO) {
        val raw = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        if (raw.size < 34 || !raw.copyOfRange(0, 6).contentEquals(MAGIC)) throw BadFile()
        val salt = raw.copyOfRange(6, 22)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(pw, salt), GCMParameterSpec(128, raw, 22, 12))
        val plain = try { c.doFinal(raw, 34, raw.size - 34) } catch (e: AEADBadTagException) { throw WrongPassword() }
        val o = runCatching { JSONObject(String(plain)) }.getOrElse { throw BadFile() }
        fun arr(k: String) = o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val persons = arr("persons").map { Person(it.getLong("id"), it.getString("name"), it.getLong("c")) }
        val debts = arr("debts").map {
            Debt(
                it.getLong("id"), it.getLong("p"), it.getLong("a"),
                if (it.isNull("r")) null else it.getString("r"), it.getLong("c"),
                it.longOrNull("due"), it.longOrNull("s"),
            )
        }
        val pays = arr("payments").map { Payment(it.getLong("id"), it.getLong("p"), it.getLong("a"), it.getLong("c")) }
        // Reject inconsistent files instead of silently importing orphaned rows
        val ids = persons.map { it.id }.toSet()
        if (ids.size != persons.size ||
            debts.any { it.personId !in ids || it.amount !in 1..MAX_CENTS } ||
            pays.any { it.personId !in ids || it.amount !in 1..MAX_CENTS }
        ) throw BadFile()
        val dao = AppDb.get(ctx).dao()
        dao.allDebts().forEach { Reminders.cancel(ctx, it.id) }
        dao.replaceAll(persons, debts, pays)
        Reminders.rescheduleAll(ctx)
    }
}

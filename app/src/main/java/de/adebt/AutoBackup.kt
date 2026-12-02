package de.adebt

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.KeyStore
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Optional weekly backup into a folder the user picked once (Storage Access Framework, e.g. an
 * SD card or USB folder). The files have the normal backup format and open with "Restore".
 *
 * Only the key derived from the backup password is kept (wrapped by a non-exportable Android
 * Keystore key), never the password itself. Nothing leaves the device.
 */
object AutoBackup {
    const val INTERVAL_MS = 7 * 24 * 60 * 60 * 1000L
    /** After a failure (folder gone, card removed) try again a day later. */
    const val RETRY_MS = 24 * 60 * 60 * 1000L
    /** Inexact alarms may fire a little early or late; a backup counts as due within this slack. */
    const val SLACK_MS = 60 * 60 * 1000L
    /** Number of automatic backups kept in the folder; older ones are deleted. */
    const val KEEP = 4

    private val NAME = Regex("""adebt-auto-\d{4}-\d{2}-\d{2}\.adebt""")
    private const val ALIAS = "adebt_autobackup_key"
    private const val CHANNEL = "backup"
    private const val NOTIF_ID = -1001
    private val lock = Mutex()

    class Status(val enabled: Boolean, val lastSuccess: Long, val failed: Boolean)

    // ---- pure helpers (unit tested) ----

    fun fileName(day: LocalDate) = "adebt-auto-$day.adebt"

    /** Automatic backup files to delete so that only the newest [keep] remain. Other files are never touched. */
    fun toDelete(names: Collection<String>, keep: Int = KEEP): List<String> =
        names.filter { NAME.matches(it) }.distinct().sortedDescending().drop(keep)

    fun isDue(lastSuccess: Long, now: Long) = lastSuccess <= 0 || now >= lastSuccess + INTERVAL_MS - SLACK_MS

    /** When the next attempt should happen. */
    fun nextAt(lastSuccess: Long, lastAttempt: Long, failed: Boolean, now: Long): Long = when {
        failed -> maxOf(now, lastAttempt + RETRY_MS)
        lastSuccess <= 0 -> now
        else -> maxOf(now, lastSuccess + INTERVAL_MS)
    }

    // ---- settings ----

    private fun p(c: Context) = c.getSharedPreferences("adebt_autobackup", Context.MODE_PRIVATE)
    private fun folder(c: Context): Uri? = p(c).getString("folder", null)?.let(Uri::parse)

    fun status(c: Context) = Status(
        enabled = folder(c) != null && p(c).contains("key"),
        lastSuccess = p(c).getLong("last", 0),
        failed = p(c).getBoolean("failed", false),
    )

    /** Turns the automatic backup on. Slow (password key derivation), call off the main thread. */
    suspend fun enable(c: Context, tree: Uri, pw: CharArray) = withContext(Dispatchers.Default) {
        val salt = Backup.newSalt()
        val key = Backup.deriveKey(pw, salt)
        takePermission(c, tree)
        val old = folder(c)
        p(c).edit()
            .putString("folder", tree.toString())
            .putString("key", wrap(salt + key))
            .putLong("last", 0).putBoolean("failed", false)
            .commit()
        key.fill(0)
        if (old != null && old != tree) releasePermission(c, old)
    }

    /** Picks another folder, keeping the password. */
    fun setFolder(c: Context, tree: Uri) {
        takePermission(c, tree)
        val old = folder(c)
        p(c).edit().putString("folder", tree.toString()).putBoolean("failed", false).putLong("last", 0).commit()
        if (old != null && old != tree) releasePermission(c, old)
    }

    fun disable(c: Context) {
        folder(c)?.let { releasePermission(c, it) }
        p(c).edit().clear().commit()
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c))
        NotificationManagerCompat.from(c).cancel(NOTIF_ID)
    }

    private fun takePermission(c: Context, tree: Uri) = c.contentResolver.takePersistableUriPermission(
        tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
    )

    private fun releasePermission(c: Context, tree: Uri) {
        runCatching {
            c.contentResolver.releasePersistableUriPermission(
                tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    // ---- running ----

    /** Backs up now if a week has passed (or it was never done), then plans the next run. */
    suspend fun runIfDue(c: Context) {
        val s = status(c)
        if (!s.enabled) return
        if (isDue(s.lastSuccess, System.currentTimeMillis())) run(c) else schedule(c)
    }

    /** Writes one backup now. Returns true on success. Never throws. */
    suspend fun run(c: Context): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val tree = folder(c) ?: return@withLock false
            val stored = p(c).getString("key", null) ?: return@withLock false
            val now = System.currentTimeMillis()
            val ok = runCatching {
                val raw = unwrap(stored)
                try {
                    val json = Backup.currentJson(c)
                    write(c, tree, fileName(LocalDate.now()), Backup.encryptWithKey(json.toByteArray(Charsets.UTF_8), raw.copyOfRange(0, 16), raw.copyOfRange(16, 48)))
                } finally {
                    raw.fill(0)
                }
            }.isSuccess
            val wasFailed = p(c).getBoolean("failed", false)
            val e = p(c).edit().putBoolean("failed", !ok).putLong("attempt", now)
            if (ok) e.putLong("last", now)
            e.commit()
            if (ok) NotificationManagerCompat.from(c).cancel(NOTIF_ID)
            else if (!wasFailed) notifyFailed(c) // once per failure streak
            schedule(c)
            ok
        }
    }

    fun schedule(c: Context) {
        val s = status(c)
        val am = c.getSystemService(AlarmManager::class.java)
        if (!s.enabled) { am.cancel(alarm(c)); return }
        val at = nextAt(s.lastSuccess, p(c).getLong("attempt", 0), s.failed, System.currentTimeMillis())
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(c))
    }

    private fun alarm(c: Context) = PendingIntent.getBroadcast(
        c, 0, Intent(c, AutoBackupReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun write(c: Context, tree: Uri, name: String, bytes: ByteArray) {
        val r = c.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val children = children(c, tree)
        // Same day again: replace that file instead of creating "name (1)".
        val target = children[name]?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it) }
            ?: DocumentsContract.createDocument(r, parent, "application/octet-stream", name)
            ?: throw IOException("cannot create file")
        (r.openOutputStream(target, "wt") ?: throw IOException("cannot write file")).use { it.write(bytes) }
        // Only delete old files once the new one is written.
        toDelete(children.keys + name).forEach { old ->
            children[old]?.let { id -> runCatching { DocumentsContract.deleteDocument(r, DocumentsContract.buildDocumentUriUsingTree(tree, id)) } }
        }
    }

    /** Display name → document id of the files directly in the folder. */
    private fun children(c: Context, tree: Uri): Map<String, String> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val out = HashMap<String, String>()
        c.contentResolver.query(uri, cols, null, null, null)?.use { cur ->
            while (cur.moveToNext()) {
                val id = cur.getString(0) ?: continue
                val n = cur.getString(1) ?: continue
                out[n] = id
            }
        } ?: throw IOException("folder not reachable")
        return out
    }

    private fun notifyFailed(c: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        c.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, L.backup, NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            c, 3, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(L.autoBackupNotifTitle)
            .setContentText(L.autoBackupNotifText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(L.autoBackupNotifText))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(c).notify(NOTIF_ID, n)
    }

    // ---- key wrapping (same scheme as the database key in data/Db.kt) ----

    private fun wrap(plain: ByteArray): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, keystoreKey())
        return Base64.encodeToString(c.iv + c.doFinal(plain), Base64.NO_WRAP)
    }

    private fun unwrap(stored: String): ByteArray {
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, keystoreKey(), GCMParameterSpec(128, raw, 0, 12))
        return c.doFinal(raw, 12, raw.size - 12)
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

class AutoBackupReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { AutoBackup.runIfDue(ctx) } catch (_: Exception) { } finally { pending.finish() }
        }
    }
}

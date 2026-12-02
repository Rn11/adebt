package de.adebt

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import androidx.core.content.FileProvider
import de.adebt.data.Overview
import de.adebt.data.PersonState
import de.adebt.data.overview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.format.DateTimeFormatter

/**
 * "Share as image": a plain PNG with a person's open items, recent payments and the open total,
 * handed to the Android share sheet (messenger, mail …). It is drawn with the platform Canvas,
 * so no extra library is needed, and it is always light so it reads well in any chat.
 * The file lives in cache/share/ and is replaced by the next share.
 */
object ShareImage {
    private const val W = 1080
    private const val PAD = 56f
    private const val CARD = 48f

    private const val BG = 0xFFF5F7FB.toInt()
    private const val TEXT = 0xFF12151C.toInt()
    private const val MUTED = 0xFF667085.toInt()
    private const val LINE = 0xFFE4E7EE.toInt()
    private const val ACCENT = 0xFF2F6BFF.toInt()
    private const val GREEN = 0xFF12A37F.toInt()

    /** Renders [s] and opens the share sheet. [color] is the person's avatar color. */
    suspend fun share(ctx: Context, s: PersonState, color: Int) {
        val uri = withContext(Dispatchers.IO) {
            val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "adebt.png")
            val bmp = render(s.overview(), color)
            try {
                file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally {
                bmp.recycle()
            }
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.share", file)
        }
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        runCatching { ctx.startActivity(Intent.createChooser(send, L.shareImage)) }
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textLocale = appLocale()
    }

    private fun date(t: Long): String = t.localDate().format(DateTimeFormatter.ofPattern(L.datePattern, appLocale()))

    fun render(o: Overview, color: Int): Bitmap {
        val rtl = TextUtils.getLayoutDirectionFromLocale(appLocale()) == View.LAYOUT_DIRECTION_RTL
        val name = paint(52f, TEXT, bold = true)
        val label = paint(32f, MUTED)
        val total = paint(92f, ACCENT, bold = true)
        val section = paint(30f, MUTED, bold = true)
        val row = paint(40f, TEXT)
        val rowAmount = paint(40f, TEXT, bold = true)
        val sub = paint(30f, MUTED)
        val payAmount = paint(40f, GREEN, bold = true)
        val avatarText = paint(48f, Color.WHITE, bold = true)

        val itemH = 112f
        val payH = 80f
        val moreH = 56f
        var h = PAD + CARD + 112f + 24f + 60f + 52f + 100f + 40f
        if (o.items.isNotEmpty()) h += 72f + o.items.size * itemH + (if (o.moreItems > 0) moreH else 0f)
        if (o.payments.isNotEmpty()) h += 72f + o.payments.size * payH + (if (o.morePayments > 0) moreH else 0f)
        h += 40f + CARD + 70f + PAD

        val bmp = Bitmap.createBitmap(W, h.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        val card = RectF(PAD, PAD, W - PAD, h - PAD - 70f)
        c.drawRoundRect(card, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })

        val left = card.left + CARD
        val right = card.right - CARD
        val width = right - left
        // Start/end of a line, mirrored for right-to-left languages.
        fun start(text: String, y: Float, p: TextPaint, max: Float = width) {
            val t = TextUtils.ellipsize(text, p, max, TextUtils.TruncateAt.END).toString()
            p.textAlign = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
            c.drawText(t, if (rtl) right else left, y, p)
        }
        fun end(text: String, y: Float, p: TextPaint) {
            p.textAlign = if (rtl) Paint.Align.LEFT else Paint.Align.RIGHT
            c.drawText(text, if (rtl) left else right, y, p)
        }
        fun center(text: String, y: Float, p: TextPaint) {
            p.textAlign = Paint.Align.CENTER
            c.drawText(TextUtils.ellipsize(text, p, width, TextUtils.TruncateAt.END).toString(), W / 2f, y, p)
        }
        val divider = Paint().apply { this.color = LINE; strokeWidth = 2f }

        // Header: avatar, name, open total
        var y = card.top + CARD
        c.drawCircle(W / 2f, y + 56f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        center(o.person.name.trim().take(1).uppercase(), y + 56f + 17f, avatarText)
        y += 112f + 24f + 52f
        center(o.person.name, y, name)
        y += 52f
        center(if (o.open > 0) L.stillOpen else L.allSettled, y, label)
        y += 100f
        center(o.open.money(), y, total)
        y += 40f

        if (o.items.isNotEmpty()) {
            y += 56f
            start(L.imageOpenItems.uppercase(appLocale()), y, section)
            y += 16f
            for (d in o.items) {
                c.drawLine(left, y, right, y, divider)
                val amount = d.open.money()
                val amountW = rowAmount.measureText(amount) + 24f
                start(d.debt.reason ?: L.noReason, y + 50f, row, width - amountW)
                end(amount, y + 50f, rowAmount)
                val detail = date(d.debt.createdAt) + if (d.paid > 0) " · " + L.paidOf(d.paid.money(), d.debt.amount.money()) else ""
                start(detail, y + 92f, sub)
                y += itemH
            }
            if (o.moreItems > 0) { start(L.imageMore(o.moreItems), y + 44f, sub); y += moreH }
        }

        if (o.payments.isNotEmpty()) {
            y += 56f
            start(L.imagePayments.uppercase(appLocale()), y, section)
            y += 16f
            for (p in o.payments) {
                c.drawLine(left, y, right, y, divider)
                start(date(p.createdAt), y + 54f, row)
                end(p.amount.money(), y + 54f, payAmount)
                y += payH
            }
            if (o.morePayments > 0) { start(L.imageMore(o.morePayments), y + 44f, sub); y += moreH }
        }

        center(L.imageAsOf(date(System.currentTimeMillis())) + " · Adebt", h - PAD - 20f, sub)
        return bmp
    }
}

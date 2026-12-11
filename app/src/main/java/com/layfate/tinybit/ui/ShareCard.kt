package com.layfate.tinybit.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.layfate.tinybit.R
import com.layfate.tinybit.data.ItemEntity
import com.layfate.tinybit.engine.CardArt
import com.layfate.tinybit.scan.Images
import java.io.File

/** Renders an item card to a PNG and opens the share sheet. */
object ShareCard {
    private const val CELL = 16

    fun share(context: Context, item: ItemEntity) {
        val png = render(context, item)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", png)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "I found a ${item.rarityEnum.title}: ${item.name} on Tinybit!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun render(context: Context, item: ItemEntity): File {
        val rarity = item.rarityEnum
        val w = CardArt.W * CELL
        val h = CardArt.H * CELL
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pixel = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
        val full = Rect(0, 0, w, h)
        canvas.drawBitmap(Images.toBitmap(CardArt.background(rarity), CardArt.W, CardArt.H), null, full, pixel)
        BitmapFactory.decodeFile(item.spritePath)?.let { sprite ->
            val x = CardArt.SPRITE_X * CELL
            val y = CardArt.SPRITE_Y * CELL
            val span = CardArt.SPRITE_SPAN * CELL
            canvas.drawBitmap(sprite, null, Rect(x, y, x + span, y + span), pixel)
        }
        canvas.drawBitmap(Images.toBitmap(CardArt.frame(rarity), CardArt.W, CardArt.H), null, full, pixel)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8EAED.toInt()
            textAlign = Paint.Align.CENTER
            typeface = ResourcesCompat.getFont(context, R.font.pixelify_sans)
            textSize = CELL * 5.5f
        }
        var name = item.name
        while (text.measureText(name) > w - CELL * 8 && name.length > 4) name = name.dropLast(2) + "…"
        val plateMid = (CardArt.PLATE_TOP + 1 + (CardArt.H - 3 - CardArt.PLATE_TOP) / 2f) * CELL
        canvas.drawText(name, w / 2f, plateMid + text.textSize * 0.35f, text)

        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "tinybit-${item.id.take(8)}.png")
        Images.savePng(out, file)
        return file
    }
}

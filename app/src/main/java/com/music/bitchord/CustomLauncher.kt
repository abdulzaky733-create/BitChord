package com.music.bitchord

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import java.io.File
import java.io.FileOutputStream

enum class CustomIconShape {
    SQUIRCLE, SAMSUNG, CIRCLE, ROUNDED
}

object CustomLauncher {
    private const val ICON_FILE = "custom_launcher_icon.png"
    private const val SHORTCUT_ID = "bitchord_custom_shortcut"
    private const val OUTPUT_PX = 256

    fun iconFile(context: Context): File = File(context.filesDir, ICON_FILE)

    fun saveCustomIcon(context: Context, uri: Uri, shape: CustomIconShape): File? {
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: return null
        val cropped = cropCenterSquare(raw, OUTPUT_PX)
        val masked = applyShapeMask(cropped, shape)
        val out = iconFile(context)
        FileOutputStream(out).use { stream ->
            masked.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        return out
    }

    fun loadSavedIcon(context: Context): Bitmap? {
        val file = iconFile(context)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    fun clearCustomIcon(context: Context) {
        val file = iconFile(context)
        if (file.exists()) file.delete()
    }

    fun pinCustomShortcut(
        context: Context,
        customName: String,
        customBitmap: Bitmap? = loadSavedIcon(context),
    ): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }
        val label = customName.trim().ifEmpty { context.getString(R.string.app_name) }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val icon = if (customBitmap != null) {
            IconCompat.createWithBitmap(customBitmap)
        } else {
            IconCompat.createWithResource(context, R.mipmap.ic_launcher)
        }
        val info = ShortcutInfoCompat.Builder(context, "${SHORTCUT_ID}_${label.hashCode()}")
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(icon)
            .setIntent(launchIntent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    private fun cropCenterSquare(src: Bitmap, size: Int): Bitmap {
        val edge = minOf(src.width, src.height)
        val x = (src.width - edge) / 2
        val y = (src.height - edge) / 2
        val square = Bitmap.createBitmap(src, x, y, edge, edge)
        return Bitmap.createScaledBitmap(square, size, size, true)
    }

    private fun applyShapeMask(src: Bitmap, shape: CustomIconShape): Bitmap {
        val size = src.width
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        val radius = when (shape) {
            CustomIconShape.SQUIRCLE -> size * 0.225f
            CustomIconShape.SAMSUNG -> size * 0.30f
            CustomIconShape.CIRCLE -> size * 0.50f
            CustomIconShape.ROUNDED -> size * 0.18f
        }
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        canvas.drawBitmap(src, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))
        return output
    }
}

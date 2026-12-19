package com.right9code.anyhome.engine

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import com.right9code.anyhome.data.PreferencesManager

object IconProcessor {

    enum class IconMode(val value: Int) {
        TEXT_ONLY(0),
        MONOGRAM(1),
        SYSTEM_DEFAULT(2)
    }

    fun processIcon(
        context: Context,
        appInfo: android.content.pm.ApplicationInfo,
        mode: Int,
        sizePx: Int = (48 * context.resources.displayMetrics.density).toInt(),
        inkColor: Int = Color.BLACK
    ): android.graphics.drawable.Drawable? {
        return when (mode) {
            IconMode.TEXT_ONLY.value -> null
            IconMode.MONOGRAM.value -> generateMonogram(context, appInfo, PreferencesManager.monogramShape, sizePx, inkColor)
            IconMode.SYSTEM_DEFAULT.value -> {
                val d = appInfo.loadIcon(context.packageManager)
                if (d == null) {
                    generateMonogram(context, appInfo, PreferencesManager.monogramShape, sizePx, inkColor)
                } else {
                    d
                }
            }
            else -> {
                val d = appInfo.loadIcon(context.packageManager)
                if (d == null) {
                    generateMonogram(context, appInfo, PreferencesManager.monogramShape, sizePx, inkColor)
                } else {
                    d
                }
            }
        }
    }

    private fun squircle(cx: Float, cy: Float, r: Float): Path {
        val k = r * 0.72f
        return Path().apply {
            moveTo(cx, cy - r)
            cubicTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
            cubicTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
            cubicTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
            cubicTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
            close()
        }
    }

    private fun generateMonogram(
        context: Context,
        appInfo: android.content.pm.ApplicationInfo,
        shape: Int,
        sizePx: Int,
        inkColor: Int
    ): android.graphics.drawable.Drawable {
        val label = appInfo.loadLabel(context.packageManager).toString().trim()
        val words = label.split("\\s+".toRegex()).filter { it.isNotEmpty() }
        val display = when {
            words.size >= 2 -> {
                val first = words.first().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '?'
                val second = words[1].firstOrNull { it.isLetterOrDigit() }?.lowercaseChar() ?: ""
                first.toString() + second
            }
            else -> {
                val letters = label.filter { it.isLetterOrDigit() }.take(2)
                letters.ifEmpty { "?" }
            }
        }
        val safeSize = sizePx.coerceAtLeast(16)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeWidth = safeSize * 0.06f
        }
        val centerX = safeSize / 2f
        val centerY = safeSize / 2f
        val radius = safeSize * 0.4f
        when (shape) {
            1 -> canvas.drawPath(squircle(centerX, centerY, radius), strokePaint)
            2 -> canvas.drawRect(centerX - radius, centerY - radius, centerX + radius, centerY + radius, strokePaint)
            else -> canvas.drawCircle(centerX, centerY, radius, strokePaint)
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = safeSize * 0.35f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            style = Paint.Style.FILL
        }

        val x = safeSize / 2f
        val y = safeSize / 2f - (textPaint.descent() + textPaint.ascent()) / 2
        canvas.drawText(display, x, y, textPaint)

        return android.graphics.drawable.BitmapDrawable(context.resources, bitmap)
    }
}

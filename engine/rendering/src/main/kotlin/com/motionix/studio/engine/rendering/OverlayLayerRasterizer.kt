package com.motionix.studio.engine.rendering

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.ClipType
import com.motionix.studio.core.projectmodel.ParticleKind
import com.motionix.studio.core.projectmodel.TextAnimationKind
import com.motionix.studio.core.projectmodel.VectorShapeKind
import java.io.File
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Software/Skia GPU-Texture Overlay Rasterizer for Rich Kinetic Text, Captions, SDF-style Vector Shapes,
 * and Deterministic Seeded Procedural Particles. Renders identically to Canvas texture for GL upload.
 */
object OverlayLayerRasterizer {

    fun loadTypeface(context: Context, fontName: String): Typeface {
        return runCatching {
            val customFile = File(context.filesDir, "fonts/$fontName")
            if (customFile.exists()) Typeface.createFromFile(customFile)
            else Typeface.createFromAsset(context.assets, "fonts/$fontName")
        }.getOrElse { Typeface.DEFAULT_BOLD }
    }

    fun renderOverlayBitmap(
        context: Context,
        clip: Clip,
        localTimeUs: Long,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        return when (clip.clipType) {
            ClipType.TEXT, ClipType.CAPTION -> renderTextLayerBitmap(context, clip, localTimeUs, targetW, targetH)
            ClipType.SHAPE, ClipType.STICKER -> renderShapeLayerBitmap(clip, targetW, targetH)
            ClipType.PARTICLE -> renderParticleBitmap(clip, localTimeUs, targetW, targetH)
            else -> null
        }
    }

    fun renderTextLayerBitmap(
        context: Context,
        clip: Clip,
        localTimeUs: Long,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        val spec = clip.textSpec ?: return null
        val bmp = Bitmap.createBitmap(targetW.coerceAtLeast(64), targetH.coerceAtLeast(64), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        var rawText = spec.text
        if (rawText.isEmpty()) return bmp

        // Apply In/Out/Loop Kinetic Text Animation
        val durUs = clip.timelineDurationUs.coerceAtLeast(1L)
        val inProg = if (spec.inDurationUs > 0) (localTimeUs.toFloat() / spec.inDurationUs.toFloat()).coerceIn(0f, 1f) else 1f
        val outProg = if (spec.outDurationUs > 0 && localTimeUs > durUs - spec.outDurationUs) {
            ((durUs - localTimeUs).toFloat() / spec.outDurationUs.toFloat()).coerceIn(0f, 1f)
        } else 1f

        var alphaMult = 1f
        var scaleMult = 1f
        var offsetX = 0f
        var offsetY = 0f

        when (spec.inAnimation) {
            TextAnimationKind.FADE -> alphaMult *= inProg
            TextAnimationKind.SLIDE_UP -> { alphaMult *= inProg; offsetY += (1f - inProg) * targetH * 0.08f }
            TextAnimationKind.SLIDE_DOWN -> { alphaMult *= inProg; offsetY -= (1f - inProg) * targetH * 0.08f }
            TextAnimationKind.SLIDE_LEFT -> { alphaMult *= inProg; offsetX += (1f - inProg) * targetW * 0.12f }
            TextAnimationKind.SCALE_POP, TextAnimationKind.BOUNCE -> scaleMult *= (0.4f + 0.6f * inProg)
            TextAnimationKind.TYPEWRITER, TextAnimationKind.CHARACTER_REVEAL -> {
                val visibleChars = (rawText.length * inProg).toInt().coerceIn(0, rawText.length)
                rawText = rawText.substring(0, visibleChars)
            }
            TextAnimationKind.WORD_REVEAL -> {
                val words = rawText.split(" ")
                val count = (words.size * inProg).toInt().coerceIn(0, words.size)
                rawText = words.take(count).joinToString(" ")
            }
            TextAnimationKind.WAVE -> {
                offsetY += sin(localTimeUs / 180_000.0).toFloat() * 14f
            }
            TextAnimationKind.PULSE -> {
                scaleMult *= (1f + 0.08f * sin(localTimeUs / 150_000.0).toFloat())
            }
            else -> Unit
        }
        alphaMult *= outProg
        if (rawText.isEmpty()) return bmp

        val scaleFactor = targetW / 1080f
        val tf = loadTypeface(context, spec.fontAssetName)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = spec.fontSizeSp * 2.2f * scaleFactor
            letterSpacing = spec.letterSpacing
            color = spec.colorArgb.toInt()
            alpha = (alphaMult * 255f).toInt().coerceIn(0, 255)
        }

        val maxBoxW = (targetW * 0.86f).toInt().coerceAtLeast(100)
        val align = when (spec.alignment) {
            -1 -> Layout.Alignment.ALIGN_NORMAL
            1 -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_CENTER
        }
        val layout = StaticLayout.Builder.obtain(rawText, 0, rawText.length, tp, maxBoxW)
            .setAlignment(align)
            .setLineSpacing(0f, spec.lineHeightMultiplier)
            .build()

        canvas.save()
        val cx = targetW * 0.5f + offsetX
        val cy = targetH * 0.5f + offsetY
        canvas.translate(cx, cy)
        canvas.scale(scaleMult, scaleMult)
        canvas.translate(-maxBoxW * 0.5f, -layout.height * 0.5f)

        // Optional Background Pill
        spec.backgroundColorArgb?.let { bgCol ->
            val pad = 22f * scaleFactor
            val rect = RectF(-pad, -pad * 0.7f, maxBoxW + pad, layout.height + pad * 0.7f)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgCol.toInt()
                alpha = (Color.alpha(bgCol.toInt()) * alphaMult).toInt().coerceIn(0, 255)
            }
            canvas.drawRoundRect(rect, spec.backgroundCornerRadius * scaleFactor, spec.backgroundCornerRadius * scaleFactor, bgPaint)
        }

        // Shadow & Glow
        if (spec.shadowRadiusPx > 0.1f) {
            tp.setShadowLayer(
                spec.shadowRadiusPx * scaleFactor,
                spec.shadowOffsetX * scaleFactor,
                spec.shadowOffsetY * scaleFactor,
                spec.shadowColorArgb.toInt()
            )
        }

        // Stroke pass
        if (spec.strokeWidthPx > 0.1f) {
            tp.style = Paint.Style.STROKE
            tp.strokeWidth = spec.strokeWidthPx * scaleFactor * 2f
            tp.color = spec.strokeColorArgb.toInt()
            tp.shader = null
            layout.draw(canvas)
        }

        // Fill / Gradient pass
        tp.style = Paint.Style.FILL
        tp.color = spec.colorArgb.toInt()
        spec.gradientEndColorArgb?.let { gradEnd ->
            tp.shader = LinearGradient(
                0f, 0f, 0f, layout.height.toFloat().coerceAtLeast(1f),
                spec.colorArgb.toInt(), gradEnd.toInt(), Shader.TileMode.CLAMP
            )
        }
        layout.draw(canvas)
        canvas.restore()
        return bmp
    }

    fun renderShapeLayerBitmap(clip: Clip, targetW: Int, targetH: Int): Bitmap? {
        val shape = clip.shapeSpec ?: return null
        val bmp = Bitmap.createBitmap(targetW.coerceAtLeast(64), targetH.coerceAtLeast(64), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = targetW * 0.5f
        val cy = targetH * 0.5f
        val hw = targetW * shape.widthNorm * 0.5f
        val hh = targetH * shape.heightNorm * 0.5f
        val rect = RectF(cx - hw, cy - hh, cx + hw, cy + hh)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = shape.fillColorArgb.toInt()
            shape.gradientEndColorArgb?.let { endCol ->
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, shape.fillColorArgb.toInt(), endCol.toInt(), Shader.TileMode.CLAMP)
            }
        }

        when (shape.kind) {
            VectorShapeKind.RECTANGLE -> canvas.drawRect(rect, paint)
            VectorShapeKind.ROUNDED_RECT -> {
                val r = minOf(hw, hh) * shape.cornerRadius * 2f
                canvas.drawRoundRect(rect, r, r, paint)
            }
            VectorShapeKind.CIRCLE -> canvas.drawOval(rect, paint)
            VectorShapeKind.TRIANGLE -> {
                val path = Path().apply {
                    moveTo(cx, rect.top)
                    lineTo(rect.right, rect.bottom)
                    lineTo(rect.left, rect.bottom)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            VectorShapeKind.STAR -> {
                val path = Path()
                val outer = minOf(hw, hh)
                val inner = outer * 0.42f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outer else inner
                    val ang = (i * PI / 5.0) - PI / 2.0
                    val px = cx + (cos(ang) * r).toFloat()
                    val py = cy + (sin(ang) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            VectorShapeKind.POLYGON -> {
                val path = Path()
                val r = minOf(hw, hh)
                for (i in 0 until 6) {
                    val ang = (i * PI / 3.0) - PI / 2.0
                    val px = cx + (cos(ang) * r).toFloat()
                    val py = cy + (sin(ang) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            VectorShapeKind.LINE -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = maxOf(6f, shape.strokeWidthPx)
                canvas.drawLine(rect.left, cy, rect.right, cy, paint)
            }
            VectorShapeKind.ARROW -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = maxOf(8f, shape.strokeWidthPx)
                canvas.drawLine(rect.left, cy, rect.right - 24f, cy, paint)
                paint.style = Paint.Style.FILL
                val head = Path().apply {
                    moveTo(rect.right, cy)
                    lineTo(rect.right - 36f, cy - 22f)
                    lineTo(rect.right - 36f, cy + 22f)
                    close()
                }
                canvas.drawPath(head, paint)
            }
        }
        if (shape.strokeWidthPx > 0.5f && shape.kind != VectorShapeKind.LINE && shape.kind != VectorShapeKind.ARROW) {
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = shape.strokeWidthPx
            paint.color = shape.strokeColorArgb.toInt()
            canvas.drawRoundRect(rect, minOf(hw, hh) * shape.cornerRadius * 2f, minOf(hw, hh) * shape.cornerRadius * 2f, paint)
        }
        return bmp
    }

    /**
     * Deterministic seeded procedural particle renderer (identical output in preview and export).
     */
    fun renderParticleBitmap(clip: Clip, localTimeUs: Long, targetW: Int, targetH: Int): Bitmap? {
        val spec = clip.particleSpec ?: return null
        val bmp = Bitmap.createBitmap(targetW.coerceAtLeast(64), targetH.coerceAtLeast(64), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val count = (24 + (spec.density * 80)).toInt().coerceIn(12, 120)
        val tSec = (localTimeUs / 1_000_000f) * spec.speed
        val rng = Random(clip.id.hashCode().toLong())
        val palette = intArrayOf(
            Color.rgb(255, 80, 120), Color.rgb(60, 220, 255),
            Color.rgb(255, 220, 70), Color.rgb(170, 110, 255), Color.rgb(80, 255, 170)
        )

        for (i in 0 until count) {
            val baseX = rng.nextFloat()
            val baseY = rng.nextFloat()
            val v = 0.25f + rng.nextFloat() * 0.75f
            val sz = (4f + rng.nextFloat() * 10f) * spec.size * (targetW / 1080f)
            val xNorm = ((baseX + spec.wind * tSec * 0.25f + sin(tSec * 2.0 + i).toFloat() * 0.02f) % 1f + 1f) % 1f
            val yNorm = when (spec.kind) {
                ParticleKind.EMBERS, ParticleKind.BOKEH -> ((baseY - tSec * v * 0.35f) % 1f + 1f) % 1f
                else -> ((baseY + tSec * v * 0.35f) % 1f + 1f) % 1f
            }
            val px = xNorm * targetW
            val py = yNorm * targetH

            when (spec.kind) {
                ParticleKind.SNOW, ParticleKind.BOKEH -> {
                    paint.color = Color.WHITE
                    paint.alpha = if (spec.kind == ParticleKind.BOKEH) 75 else 190
                    canvas.drawCircle(px, py, if (spec.kind == ParticleKind.BOKEH) sz * 2.5f else sz, paint)
                }
                ParticleKind.EMBERS, ParticleKind.SPARKS -> {
                    paint.color = if (i % 2 == 0) Color.rgb(255, 130, 30) else Color.rgb(255, 225, 90)
                    paint.alpha = 210
                    canvas.drawCircle(px, py, sz * 0.8f, paint)
                }
                ParticleKind.RAIN, ParticleKind.SPEED_LINES -> {
                    paint.color = Color.WHITE
                    paint.alpha = 150
                    paint.strokeWidth = maxOf(2f, sz * 0.25f)
                    canvas.drawLine(px, py, px + spec.wind * 18f, py + sz * 4.5f, paint)
                }
                ParticleKind.CONFETTI -> {
                    paint.color = palette[i % palette.size]
                    paint.alpha = 225
                    canvas.save()
                    canvas.translate(px, py)
                    canvas.rotate((tSec * 140f + i * 37f) % 360f)
                    canvas.drawRect(-sz, -sz * 0.55f, sz, sz * 0.55f, paint)
                    canvas.restore()
                }
            }
        }
        return bmp
    }
}

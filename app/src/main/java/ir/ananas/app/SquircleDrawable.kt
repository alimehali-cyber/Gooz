package ir.ananas.app

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.PixelFormat
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sign

/** Lightweight n=4 superellipse surface: a real squircle, not a large-radius round rectangle. */
internal class SquircleDrawable(
    fillColor: Int,
    strokeColor: Int? = null,
    strokeWidthPx: Float = 0f,
) : Drawable() {
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor ?: fillColor
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
    }
    private val hasStroke = strokeColor != null && strokeWidthPx > 0f

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        path.reset()
        val inset = if (hasStroke) stroke.strokeWidth / 2f else 0f
        val left = bounds.left + inset
        val top = bounds.top + inset
        val right = bounds.right - inset
        val bottom = bounds.bottom - inset
        val centerX = (left + right) / 2f
        val centerY = (top + bottom) / 2f
        val radiusX = (right - left) / 2f
        val radiusY = (bottom - top) / 2f
        if (radiusX <= 0f || radiusY <= 0f) return

        // The superellipse equation |x/a|^4 + |y/b|^4 = 1 gives the soft-square profile.
        val segments = 96
        for (index in 0..segments) {
            val angle = (2.0 * Math.PI * index / segments)
            val c = cos(angle)
            val s = sin(angle)
            val x = centerX + radiusX * sign(c).toFloat() * abs(c).pow(0.5).toFloat()
            val y = centerY + radiusY * sign(s).toFloat() * abs(s).pow(0.5).toFloat()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    override fun draw(canvas: Canvas) {
        canvas.drawPath(path, fill)
        if (hasStroke) canvas.drawPath(path, stroke)
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
        stroke.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
        stroke.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Android graphics API")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

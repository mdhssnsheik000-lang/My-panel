package com.abyss.ffesp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

@SuppressLint("ViewConstructor")
class OverlayView(context: Context) : View(context) {
    private val list = ArrayList<Detection>()
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f; color = 0xFF39FF14.toInt()
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 28f; setShadowLayer(4f, 0f, 0f, Color.BLACK)
    }
    private var sw = 1; private var sh = 1
    private var frame = RectF(); private var lw = 0; private var lh = 0

    fun setDetections(d: List<Detection>, w: Int, h: Int) {
        list.clear(); list.addAll(d)
        if (w > 0) sw = w
        if (h > 0) sh = h
        recalc(lw, lh); invalidate()
    }

    private fun recalc(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val s = minOf(w.toFloat() / sw, h.toFloat() / sh)
        val dx = (w - sw * s) / 2f
        val dy = (h - sh * s) / 2f
        frame = RectF(dx, dy, dx + sw * s, dy + sh * s)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh); lw = w; lh = h; recalc(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (list.isEmpty() || frame.width() <= 0f) return
        val k = frame.width() / sw
        for (d in list) {
            val r = RectF(
                frame.left + d.rect.left * k,
                frame.top + d.rect.top * k,
                frame.left + d.rect.right * k,
                frame.top + d.rect.bottom * k
            )
            canvas.drawRect(r, boxPaint)
            canvas.drawText("${(d.score * 100).toInt()}%", r.left,
                (r.top - 8f).coerceAtLeast(24f), textPaint)
        }
    }
}

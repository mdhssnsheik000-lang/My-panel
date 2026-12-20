package com.abyss.ffesp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class Detection(val label: String, val score: Float, val rect: RectF)

class TFLiteHelper(context: Context) : AutoCloseable {
    companion object { private const val N = 300; private const val B = 10 }

    private var itp: Interpreter? = null
    private var quant = false
    private var input: ByteBuffer? = null

    private val boxes = Array(1) { Array(B) { FloatArray(4) } }
    private val classes = Array(1) { FloatArray(B) }
    private val scores = Array(1) { FloatArray(B) }
    private val count = FloatArray(1)
    private val map = HashMap<Int, Any>().apply {
        put(0, boxes); put(1, classes); put(2, scores); put(3, count)
    }

    init {
        try {
            val m = FileUtil.loadMappedFile(context, "ssd_mobilenet.tflite")
            val i = Interpreter(m, Interpreter.Options().setNumThreads(4))
            quant = i.getInputTensor(0).dataType() == DataType.UINT8
            itp = i
            val size = if (quant) N * N * 3 else N * N * 3 * 4
            input = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } catch (t: Throwable) { Log.e("TFLite", "load failed", t) }
    }

    fun detect(bitmap: Bitmap, minScore: Float = 0.45f): List<Detection> {
        val interp = itp ?: return emptyList()
        val buf = input ?: return emptyList()
        buf.rewind()

        val scaled = Bitmap.createScaledBitmap(bitmap, N, N, true)
        val px = IntArray(N * N)
        scaled.getPixels(px, 0, N, 0, 0, N, N)
        if (scaled !== bitmap) scaled.recycle()

        for (p in px) {
            if (quant) {
                buf.put(((p shr 16) and 0xFF).toByte())
                buf.put(((p shr 8) and 0xFF).toByte())
                buf.put((p and 0xFF).toByte())
            } else {
                buf.putFloat(((p shr 16) and 0xFF) / 255f)
                buf.putFloat(((p shr 8) and 0xFF) / 255f)
                buf.putFloat((p and 0xFF) / 255f)
            }
        }
        buf.rewind()

        try { interp.runForMultipleInputsOutputs(arrayOf(buf), map) }
        catch (t: Throwable) { return emptyList() }

        val n = count[0].toInt().coerceIn(0, B)
        val sw = bitmap.width.toFloat()
        val sh = bitmap.height.toFloat()
        val out = ArrayList<Detection>(n)

        for (i in 0 until n) {
            val s = scores[0][i]; if (s < minScore) continue
            val c = classes[0][i].toInt(); if (c != 0 && c != 1) continue
            val b = boxes[0][i]
            val top = b[0].coerceIn(0f, 1f); val left = b[1].coerceIn(0f, 1f)
            val bottom = b[2].coerceIn(0f, 1f); val right = b[3].coerceIn(0f, 1f)
            if (right <= left || bottom <= top) continue
            out.add(Detection("TARGET", s, RectF(left * sw, top * sh, right * sw, bottom * sh)))
        }
        return out
    }

    override fun close() {
        try { itp?.close() } catch (_: Throwable) {}
        itp = null
    }
}

package com.h.imagelab
import ai.onnxruntime.*
import android.content.Context
import android.graphics.*
import java.nio.FloatBuffer

// Model: Real-ESRGAN x4, input NCHW 0..1, ukuran 128x128, satu file di assets
fun aiUpscale(c: Context, src: Bitmap, progress: (Float, Bitmap) -> Unit): Bitmap {
    val model = runCatching { c.assets.open("realesrgan_x4.onnx").use { it.readBytes() } }
        .getOrElse { error("Model AI belum ada. Baca README.") }
    val env = OrtEnvironment.getEnvironment()
    val size = 128; val pad = 8; val core = size - pad * 2
    val out = Bitmap.createBitmap(src.width * 4, src.height * 4, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    env.createSession(model).use { session ->
        val input = FloatArray(3 * size * size)
        for (y in 0 until src.height step core) for (x in 0 until src.width step core) {
            for (j in 0 until size) for (i in 0 until size) {
                val px = src.getPixel((x + i - pad).coerceIn(0, src.width - 1), (y + j - pad).coerceIn(0, src.height - 1))
                val k = j * size + i
                input[k] = Color.red(px) / 255f; input[size * size + k] = Color.green(px) / 255f; input[2 * size * size + k] = Color.blue(px) / 255f
            }
            OnnxTensor.createTensor(env, FloatBuffer.wrap(input), longArrayOf(1, 3, size.toLong(), size.toLong())).use { t ->
                session.run(mapOf(session.inputNames.first() to t)).use { r ->
                    val f = (r[0] as OnnxTensor).floatBuffer
                    val o = size * 4
                    val px = IntArray(o * o) { k ->
                        fun v(ch: Int) = (f.get(ch * o * o + k).coerceIn(0f, 1f) * 255).toInt()
                        Color.rgb(v(0), v(1), v(2))
                    }
                    val b = Bitmap.createBitmap(px, o, o, Bitmap.Config.ARGB_8888)
                    val w = minOf(core, src.width - x) * 4; val h = minOf(core, src.height - y) * 4
                    canvas.drawBitmap(b, Rect(pad * 4, pad * 4, pad * 4 + w, pad * 4 + h), Rect(x * 4, y * 4, x * 4 + w, y * 4 + h), null)
                    progress(((y + (x + core).coerceAtMost(src.width).toFloat() / src.width * core) / src.height).coerceAtMost(1f), out)
                }
            }
        }
    }
    return out
}

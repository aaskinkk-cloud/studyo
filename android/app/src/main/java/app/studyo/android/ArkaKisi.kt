package app.studyo.android

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** 5.62: video kişi kesme modeli — Robust Video Matting (MobileNetV3; Lin ve ark. 2021, GPL-3.0, ücretsiz). Telefonda çalışır, video dışarı gitmez.
 *  assets/model/kisi.onnx: özgün modelin yalnız maske çıktısı, ağırlıklar yarım duyarlıkta saklanmış (7,5 MB). Önceki karelerin belleğini (r1…r4) taşır. */
class ArkaKisi(ctx: Context) : KesModel, AutoCloseable {
    private val ort = OrtEnvironment.getEnvironment()
    private val oturum: OrtSession = OrtSession.SessionOptions().use { s ->
        s.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        s.setIntraOpNumThreads((Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4))
        ort.createSession(ctx.assets.open("model/kisi.onnx").use { it.readBytes() }, s) }
    /** Her akışın belleği: son çalışmanın sonucu (r1o…r4o açık tutulur), yoksa boş. */
    private val son = arrayOfNulls<OrtSession.Result>(2)
    private val bos = OnnxTensor.createTensor(ort, tampon(1), longArrayOf(1, 1, 1, 1))
    private var giris: FloatBuffer = tampon(1)
    private var seri = FloatArray(0)

    private fun tampon(n: Int): FloatBuffer = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    override fun sifirla(akis: Int) { son[akis]?.close(); son[akis] = null }

    override fun kes(akis: Int, px: IntArray, w: Int, h: Int, oran: Float): ByteArray {
        val n = w * h; if (giris.capacity() != n * 3) { giris = tampon(n * 3); seri = FloatArray(n * 3) }
        val f = seri; for (i in 0 until n) { val p = px[i]; f[i] = (p shr 16 and 255) / 255f; f[n + i] = (p shr 8 and 255) / 255f; f[2 * n + i] = (p and 255) / 255f }
        giris.clear(); giris.put(f); giris.flip()
        val o = son[akis]; fun r(j: Int): OnnxTensor = o?.get("r${j}o")?.get() as? OnnxTensor ?: bos
        OnnxTensor.createTensor(ort, giris, longArrayOf(1, 3, h.toLong(), w.toLong())).use { src ->
            OnnxTensor.createTensor(ort, tampon(1).also { it.put(0, oran) }, longArrayOf(1)).use { d ->
                val c = oturum.run(mapOf("src" to src, "r1i" to r(1), "r2i" to r(2), "r3i" to r(3), "r4i" to r(4), "downsample_ratio" to d), CIKTI)
                son[akis] = c; o?.close()
                val a = (c.get("pha").get() as OnnxTensor).floatBuffer
                return ByteArray(n) { (a.get(it) * 255f + 0.5f).toInt().coerceIn(0, 255).toByte() }
            } }
    }
    override fun close() { sifirla(0); sifirla(1); try { bos.close() } catch (_: Throwable) {}; try { oturum.close() } catch (_: Throwable) {} }
    companion object { private val CIKTI = setOf("pha", "r1o", "r2o", "r3o", "r4o") }
}

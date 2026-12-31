package app.studyo.android

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** 5.83: "Ana nesne geri çekilsin" — Arkada taramasının maskesindeki nesne sona doğru bulanıklaşıp saydamlaşır; açılan yer karenin kendi
 *  çevresinden doldurulur. Hesap AnaHesap'ta (önizlemeyle ortak). ArkaEtki'den önce uygulanır.
 *  Adımlar: (1) kare küçük bir yüzeye nesnesiz çizilir ve okunur, nesnenin yeri çevresiyle doldurulur; (2) nesne tek başına küçültülür (geniş bulanıklık
 *  büyük karede de pürüzsüz olsun ve az örnekle bitsin); (3) asıl kare bunlarla birleştirilir.
 *  Etki başlamadan önceki karelere hiç dokunulmaz (ek yük yok). */
class AnaEtki(private val k: Klip, private val W: Int, private val H: Int, private val i: Int, private val tamMs: Long, cizelgeBas: Long,
              private val ofsMs: Long, private val dogrudan: Boolean) : GlEffect {
    val boyut = W to H
    private val saat = Saat(cizelgeBas)
    val a: Arkada = k.arkada!!
    val maske: ArkaMaske? = ArkaMaske.al(a.maske)
    val firca: ArkaFircaIz? = maske?.let { ArkaFircaIz.al(a.fircalar, it.w, it.h) }
    class Durum(val ms: Long, val guc: Float, val harita: FloatArray)
    fun durum(us: Long): Durum? {
        val m = maske ?: return null
        val yerel = if (dogrudan) us / 1000 else ofsMs + saat.yerelMs(us)
        val g = AnaHesap.guc(a, k, if (k.foto) yerel else k.basMs + yerel); if (g <= 0.002f) return null
        val ms = if (k.foto) 0L else k.basMs + yerel; if (!m.kapsar(ms)) return null
        return Durum(ms, g, Arka.harita(k, Yuz.an(k, W, H, if (k.kenBurns) yerel.toFloat() / tamMs.coerceAtLeast(1) else 0f, i, tamMs / 1000f), W, H))
    }
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = AnaProgram(useHdr, this)

    companion object {
        fun olustur(k: Klip, W: Int, H: Int, i: Int, tamMs: Long, cizelgeBas: Long, ofsMs: Long, dogrudan: Boolean = false): List<GlEffect> =
            if (k.arkada?.ana != true || k.arkada.maske.isEmpty()) emptyList() else listOf(AnaEtki(k, W, H, i, tamMs, cizelgeBas, ofsMs, dogrudan))
    }
}

private class AnaProgram(useHdr: Boolean, private val e: AnaEtki) : BaseGlShaderProgram(useHdr, 1) {
    private val kucukP = GlProgram(KENAR_VS, AnaGolge.KUCUK_FS)
    private val nesneP = GlProgram(KENAR_VS, AnaGolge.NESNE_FS)
    private val anaP = GlProgram(KENAR_VS, AnaGolge.ANA_FS)
    private val W = e.boyut.first; private val H = e.boyut.second
    private val kw = if (W >= H) AnaHesap.KUCUK else (AnaHesap.KUCUK.toFloat() * W / H).roundToInt().coerceAtLeast(8)
    private val kh = if (H >= W) AnaHesap.KUCUK else (AnaHesap.KUCUK.toFloat() * H / W).roundToInt().coerceAtLeast(8)
    private val nw = if (W >= H) NESNE_BOY else (NESNE_BOY.toFloat() * W / H).roundToInt().coerceAtLeast(8); private val nh = if (H >= W) NESNE_BOY else (NESNE_BOY.toFloat() * H / W).roundToInt().coerceAtLeast(8)
    private val nesneTex = doku(); private val kucukTex = doku(); private val dolguTex = doku(); private val bosTex = doku(); private val fbo = IntArray(1)
    private val maskeTex = intArrayOf(doku(), doku()); private val maskeNo = intArrayOf(-1, -1)
    private val tampon = e.maske?.let { ByteArray(it.w * it.h) }; private val bb = e.maske?.let { ByteBuffer.allocateDirect(it.w * it.h) }
    private val oku = ByteBuffer.allocateDirect(kw * kh * 4).order(ByteOrder.nativeOrder()); private val rgba = IntArray(kw * kh * 4)
    private var once: FloatArray? = null; private var onceMs = Long.MIN_VALUE

    init {
        for (p in listOf(kucukP, nesneP, anaP)) p.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bosTex); GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4))
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, kucukTex); GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, kw, kh, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, nesneTex); GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, nw, nh, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0); GLES20.glGenFramebuffers(1, fbo, 0)
    }
    private fun doku(): Int { val t = IntArray(1); GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
        for ((ad, d) in listOf(GLES20.GL_TEXTURE_MIN_FILTER to GLES20.GL_LINEAR, GLES20.GL_TEXTURE_MAG_FILTER to GLES20.GL_LINEAR, GLES20.GL_TEXTURE_WRAP_S to GLES20.GL_CLAMP_TO_EDGE, GLES20.GL_TEXTURE_WRAP_T to GLES20.GL_CLAMP_TO_EDGE)) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, ad, d)
        return t[0] }
    private fun maskeDoku(m: ArkaMaske, no: Int, koru: Int): Int {
        for (j in 0..1) if (maskeNo[j] == no) return maskeTex[j]
        val j = if (maskeNo[0] == koru) 1 else 0
        m.coz(no, tampon!!); e.firca?.uygula(m.ms[no], tampon, m); bb!!.clear(); bb.put(tampon); bb.flip()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, maskeTex[j]); GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, m.w, m.h, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, bb)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4); maskeNo[j] = no; return maskeTex[j]
    }
    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    private fun ortak(p: GlProgram, girdi: Int, t0: Int, t1: Int, oran: Float, d: AnaEtki.Durum?) {
        p.setSamplerTexIdUniform("uTexSampler", girdi, 0); p.setSamplerTexIdUniform("uM0", t0, 1); p.setSamplerTexIdUniform("uM1", t1, 2)
        val (e0, e1) = Arka.esik(e.a, e.maske); p.setFloatUniform("uOran", oran); p.setFloatsUniform("uEsik", floatArrayOf(e0, e1)); p.setFloatsUniform("uHar", d?.harita ?: floatArrayOf(1f, 0f, 1f, 0f))
    }
    /** Kareyi nesnesiz küçültür, okur, nesnenin yerini çevresiyle doldurup dokuya yükler. */
    private fun dolgu(girdi: Int, t0: Int, t1: Int, oran: Float, d: AnaEtki.Durum) {
        val eskiF = IntArray(1); val eskiV = IntArray(4); GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, eskiF, 0); GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, eskiV, 0)
        try {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0]); GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, kucukTex, 0); GLES20.glViewport(0, 0, kw, kh)
            kucukP.use(); ortak(kucukP, girdi, t0, t1, oran, d); kucukP.setFloatsUniform("uHucre", floatArrayOf(1f / kw, 1f / kh)); kucukP.bindAttributesAndUniforms(); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            oku.clear(); GLES20.glReadPixels(0, 0, kw, kh, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, oku)
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, nesneTex, 0); GLES20.glViewport(0, 0, nw, nh)
            nesneP.use(); ortak(nesneP, girdi, t0, t1, oran, d); nesneP.setFloatsUniform("uHucre", floatArrayOf(1f / nw, 1f / nh)); nesneP.bindAttributesAndUniforms(); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } finally { GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, eskiF[0]); GLES20.glViewport(eskiV[0], eskiV[1], eskiV[2], eskiV[3]) }
        for (j in rgba.indices) rgba[j] = oku.get(j).toInt() and 255
        val y = AnaHesap.doldur(rgba, kw, kh); val c = AnaHesap.cevre(rgba, kw, kh)
        // art arda karelerde dolgu yumuşakça değişir (titremesin)
        val o = once; if (o != null && kotlin.math.abs(d.ms - onceMs) in 0..150) for (j in y.indices) y[j] = o[j] * 0.6f + y[j] * 0.4f
        once = y; onceMs = d.ms
        oku.clear(); for (j in 0 until kw * kh) { for (q in 0..2) oku.put(y[j * 3 + q].roundToInt().coerceIn(0, 255).toByte()); oku.put((c[j] * 255f).roundToInt().coerceIn(0, 255).toByte()) }; oku.flip()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, dolguTex); GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, kw, kh, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, oku); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }
    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        GLES20.glDisable(GLES20.GL_BLEND)
        var d = try { e.durum(presentationTimeUs) } catch (_: Throwable) { null }; val m = e.maske; var t0 = bosTex; var t1 = bosTex; var oran = 0f
        if (d != null && m != null) try {
            val i = m.sira(d.ms); val s = (i + 1).coerceAtMost(m.sayi - 1); oran = m.oran(d.ms, i); t0 = maskeDoku(m, i, s); t1 = maskeDoku(m, s, i); dolgu(inputTexId, t0, t1, oran, d)
        } catch (x: Throwable) { Kayit.hata("ana nesne etkisi", x); d = null }
        val g = d?.guc ?: 0f
        anaP.use(); ortak(anaP, inputTexId, t0, t1, oran, d); anaP.setSamplerTexIdUniform("uDolgu", if (d == null) bosTex else dolguTex, 3)
        val r = minOf(W, H) * AnaHesap.YARICAP * g * e.a.anaBulanik
        anaP.setSamplerTexIdUniform("uNesne", if (d == null) bosTex else nesneTex, 4)
        val rk = minOf(r, 14f); anaP.setFloatsUniform("uRk", floatArrayOf(rk / W, rk / H)); anaP.setFloatUniform("uAlt", IzHesap.yum((r - 6f) / 8f)); anaP.setFloatUniform("uGS", g * e.a.anaSaydam)
        anaP.setFloatsUniform("uR", floatArrayOf(r / W, r / H)); anaP.setFloatUniform("uKal", 1f - g * e.a.anaSaydam); anaP.setFloatUniform("uHazir", AnaHesap.yumusakBas(g)); anaP.setFloatUniform("uAcik", if (d == null) 0f else 1f)
        anaP.bindAttributesAndUniforms(); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }
    override fun release() {
        super.release(); for (p in listOf(kucukP, nesneP, anaP)) try { p.delete() } catch (_: Exception) {}
        val l = intArrayOf(nesneTex, kucukTex, dolguTex, bosTex, maskeTex[0], maskeTex[1]); GLES20.glDeleteTextures(l.size, l, 0); GLES20.glDeleteFramebuffers(1, fbo, 0)
    }
}

private const val NESNE_BOY = 480

/** Gölgelendiriciler ayrı durur: masaüstünde (WebGL) aynı metinle denenir. */
internal object AnaGolge {
    private const val BAS = """
precision highp float;
uniform sampler2D uTexSampler;
uniform sampler2D uM0;
uniform sampler2D uM1;
uniform float uOran;
uniform vec2 uEsik;
uniform vec4 uHar;
varying vec2 vTexSamplingCoord;
float maske(vec2 t) {
  vec2 m = vec2(t.x * uHar.x + uHar.y, (1.0 - t.y) * uHar.z + uHar.w);
  if (m.x < 0.0 || m.x > 1.0 || m.y < 0.0 || m.y > 1.0) return 0.0;
  return smoothstep(uEsik.x, uEsik.y, mix(texture2D(uM0, m).r, texture2D(uM1, m).r, uOran));
}
"""
    /** Küçük kare: 5×5 örnek ortalaması, renk (1 − maske) ile çarpılı. */
    const val KUCUK_FS = BAS + """
uniform vec2 uHucre;
void main() {
  vec4 o = vec4(0.0);
  for (int j = 0; j < 5; j++) for (int i = 0; i < 5; i++) {
    vec2 t = vTexSamplingCoord + (vec2(float(i), float(j)) - 2.0) * 0.2 * uHucre;
    float q = 1.0 - maske(t);
    o += vec4(texture2D(uTexSampler, t).rgb * q, q);
  }
  gl_FragColor = o / 25.0;
}
"""
    /** Nesne tek başına: renk maskeyle çarpılı, alfa = maske. */
    const val NESNE_FS = BAS + """
uniform vec2 uHucre;
void main() {
  vec4 o = vec4(0.0);
  for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) {
    vec2 t = vTexSamplingCoord + (vec2(float(i), float(j)) - 1.5) * 0.25 * uHucre;
    float q = maske(t);
    o += vec4(texture2D(uTexSampler, t).rgb * q, q);
  }
  gl_FragColor = o / 16.0;
}
"""
    const val ANA_FS = BAS + """
uniform sampler2D uDolgu;
uniform sampler2D uNesne;
uniform vec2 uR;
uniform vec2 uRk;
uniform float uAlt;
uniform float uGS;
uniform float uKal;
uniform float uHazir;
uniform float uAcik;
void main() {
  vec2 t = vTexSamplingCoord;
  vec3 c = texture2D(uTexSampler, t).rgb;
  vec4 d = texture2D(uDolgu, t);
  if (uAcik < 0.5 || d.a < 0.004) { gl_FragColor = vec4(c, 1.0); return; }
  vec4 k = vec4(0.0); vec4 a = vec4(0.0);
  for (int i = 0; i < 40; i++) {
    float ac = float(i) * 2.399963;
    vec2 yon = vec2(cos(ac), sin(ac)) * sqrt((float(i) + 0.5) / 40.0);
    if (uAlt < 0.999) { vec2 q = t + yon * uRk; float z = maske(q); k += vec4(texture2D(uTexSampler, q).rgb * z, z); }
    if (uAlt > 0.001) a += texture2D(uNesne, t + yon * uR);
  }
  k = mix(k, a, uAlt) / 40.0;
  if (k.a < 0.002) { gl_FragColor = vec4(c, 1.0); return; }
  float ka = k.a; vec3 b = k.rgb / ka;
  float A = ka * uKal;
  float y = clamp(2.0 * ka, 0.0, 1.0); y = y * y * (3.0 - 2.0 * y);
  float f = max(maske(t), mix(ka, y, uGS)) * uHazir;
  gl_FragColor = vec4(mix(mix(c, d.rgb, f), b, A), 1.0);
}
"""
}

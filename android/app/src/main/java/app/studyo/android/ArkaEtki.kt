package app.studyo.android

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import java.nio.ByteBuffer

/** 5.56: Arkada yazı / renkli arka plan — klibin çıktı karesinde (Presentation'dan sonra, geçişten önce: geçişte klip ile birlikte gider).
 *  Sıra: görüntü → zemin rengi → yazı → öndeki nesne (maskeyle görüntünün kendisi). Yer/eşik hesabı Arka (önizlemeyle ortak).
 *  dogrudan = true: damga doğrudan klip içi zamandır (tek tuval geçişte gelen klip, bkz. TekTuval.kt). */
class ArkaEtki(private val k: Klip, private val W: Int, private val H: Int, private val i: Int, private val tamMs: Long, cizelgeBas: Long,
               private val ofsMs: Long, private val dogrudan: Boolean = false) : GlEffect {
    val boyut: Pair<Int, Int> = W to H
    private val saat = Saat(cizelgeBas)   // kompozisyon kurulurken (zaman kipi doğru okunsun)
    val a: Arkada = k.arkada!!
    val maske: ArkaMaske? = ArkaMaske.al(a.maske)
    val firca: ArkaFircaIz? = maske?.let { ArkaFircaIz.al(a.fircalar, it.w, it.h) }
    val yazi: ArkaYaziResim? = ArkaYazi.ciz(a, W, H)
    private fun an(yerelMs: Long) = Yuz.an(k, W, H, if (k.kenBurns) yerelMs.toFloat() / tamMs.coerceAtLeast(1) else 0f, i, tamMs / 1000f)
    private val bas = an(0)

    /** Bir karenin çizim durumu; null = klip olduğu gibi. */
    class Durum(val ms: Long, /** yazının zamanı (fotoğrafta fotoğrafın kendi zamanı) */ val yaziMs: Long, val alfa: Float, val yer: Arka.Yer?, val harita: FloatArray, val cizgi: FloatArray?)
    val zeminResim: android.graphics.Bitmap? = Arka.zeminResim(Arka.zemin(a.zemin), W, H)
    fun yaziKare(ms: Long): android.graphics.Bitmap? = yazi?.let { Arka.yaziKare(it, a, k, ms, false) }
    fun durum(us: Long): Durum? {
        val yerel = if (dogrudan) us / 1000 else ofsMs + saat.yerelMs(us)
        val ms = if (k.foto) 0L else k.basMs + yerel
        val m = maske
        if (m != null && !m.kapsar(ms)) return null
        val alfa = if (yazi == null) 0f else Arka.yaziAlfa(a, k, if (k.foto) yerel else ms, false)
        val s = an(yerel); val cz = Arka.cizgi(a, k, m, ms, s, W, H)
        if (alfa <= 0.004f && cz == null && (m == null || Arka.zemin(a.zemin) == null)) return null
        return Durum(ms, if (k.foto) yerel else ms, alfa, yazi?.let { Arka.yer(a, k, m, ms, s, bas, it, W, H) }, Arka.harita(k, s, W, H), cz)
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = ArkaProgram(useHdr, this)

    companion object {
        fun olustur(k: Klip, W: Int, H: Int, i: Int, tamMs: Long, cizelgeBas: Long, ofsMs: Long, dogrudan: Boolean = false): List<GlEffect> =
            if (k.arkada?.asil != true) emptyList() else listOf(ArkaEtki(k, W, H, i, tamMs, cizelgeBas, ofsMs, dogrudan))
    }
}

private class ArkaProgram(useHdr: Boolean, private val e: ArkaEtki) : BaseGlShaderProgram(useHdr, 1) {
    private val program = GlProgram(KENAR_VS, FS)
    private val gen = e.boyut.first.toFloat(); private val yuk = e.boyut.second.toFloat()
    private val yaziTex: Int
    private val bosTex: Int
    private val zeminTex: Int
    private val maskeTex = IntArray(2)
    private val maskeNo = intArrayOf(-1, -1)      // dokularda hangi kare var
    private val tampon: ByteArray? = e.maske?.let { ByteArray(it.w * it.h) }
    private val bb: ByteBuffer? = e.maske?.let { ByteBuffer.allocateDirect(it.w * it.h) }

    init {
        program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        bosTex = doku(); GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4))
        yaziTex = e.yazi?.let { y -> doku().also { GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, y.bmp, 0) } } ?: -1
        zeminTex = e.zeminResim?.let { b -> doku().also { GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0) } } ?: -1
        if (e.maske != null) for (j in 0..1) maskeTex[j] = doku()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }
    /** 5.79: yazılarak gelirken dokudaki yazı yenilenir; yazı tamamlanınca bir kez daha yüklenir ve durur. */
    private var yuklu: android.graphics.Bitmap? = e.yazi?.bmp
    private fun yaziGuncelle(ms: Long) {
        if (e.yazi?.gelis == null || yaziTex < 0) return
        val b = e.yaziKare(ms) ?: return; if (b === e.yazi.bmp && yuklu === b) return
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, yaziTex); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0); yuklu = b
    }
    private fun doku(): Int {
        val t = IntArray(1); GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
        for ((ad, d) in listOf(GLES20.GL_TEXTURE_MIN_FILTER to GLES20.GL_LINEAR, GLES20.GL_TEXTURE_MAG_FILTER to GLES20.GL_LINEAR,
            GLES20.GL_TEXTURE_WRAP_S to GLES20.GL_CLAMP_TO_EDGE, GLES20.GL_TEXTURE_WRAP_T to GLES20.GL_CLAMP_TO_EDGE)) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, ad, d)
        return t[0]
    }
    /** no. karenin maskesi dokuda; koru: bu çizimde gereken öbür kare (üstüne yazılmaz). */
    private fun maskeDoku(m: ArkaMaske, no: Int, koru: Int): Int {
        for (j in 0..1) if (maskeNo[j] == no) return maskeTex[j]
        val j = if (maskeNo[0] == koru) 1 else 0
        m.coz(no, tampon!!); e.firca?.uygula(m.ms[no], tampon, m); bb!!.clear(); bb.put(tampon); bb.flip()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, maskeTex[j]); GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, m.w, m.h, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, bb)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4)
        maskeNo[j] = no; return maskeTex[j]
    }
    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)
    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val d = try { e.durum(presentationTimeUs) } catch (_: Throwable) { null }
        val m = e.maske; var t0 = bosTex; var t1 = bosTex; var oran = 0f
        if (d != null && m != null) {
            val i = m.sira(d.ms); val s = (i + 1).coerceAtMost(m.sayi - 1); oran = m.oran(d.ms, i)
            t0 = maskeDoku(m, i, s); t1 = maskeDoku(m, s, i)
        }
        val z = if (d != null && m != null) Arka.zemin(e.a.zemin) else null
        val (e0, e1) = Arka.esik(e.a, m); val y = d?.yer
        if (d != null && y != null && d.alfa > 0f) yaziGuncelle(d.yaziMs)
        GLES20.glDisable(GLES20.GL_BLEND)
        program.use()
        program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        program.setSamplerTexIdUniform("uM0", t0, 1)
        program.setSamplerTexIdUniform("uM1", t1, 2)
        program.setSamplerTexIdUniform("uYazi", if (yaziTex < 0) bosTex else yaziTex, 3)
        program.setSamplerTexIdUniform("uZemR", if (zeminTex < 0) bosTex else zeminTex, 4)
        program.setFloatUniform("uResim", if (zeminTex < 0) 0f else 1f)
        val cz = d?.cizgi
        program.setFloatsUniform("uCiz", if (cz == null) floatArrayOf(0f, 0f, 0f, 1f) else floatArrayOf(cz[0] * cz[1], -0.3f * cz[1] * gen / yuk, cz[3], cz[4]))
        program.setFloatUniform("uCizIsik", cz?.get(2) ?: 0f)
        program.setFloatUniform("uCizVar", if (cz == null) 0f else 1f)
        program.setFloatsUniform("uCizRenk", rgb(e.a.cizgiRenk))
        program.setFloatUniform("uOran", oran)
        program.setFloatsUniform("uTeksel", if (m == null) floatArrayOf(0f, 0f) else floatArrayOf(0.4f / m.w, 0.4f / m.h))
        // kenar rengi örneklerinin adımı (maske 0…1): 1024'lük maskede 1 px; 0 = kapalı (eski maskeler)
        val adim = if (m?.surum == Arka.KISI) maxOf(m.w, m.h) / 1024f else 0f
        program.setFloatsUniform("uKenar", if (m == null) floatArrayOf(0f, 0f) else floatArrayOf(adim / m.w, adim / m.h))
        program.setFloatsUniform("uEsik", floatArrayOf(e0, e1))
        // nesnenin dönüşümünün tersi: çıktı noktası → özgün karedeki nokta (dönüşüm yoksa aynısı)
        val dn = Arka.donusum(e.a)?.takeIf { d != null && m != null }
        program.setFloatsUniform("uNes", if (dn == null) floatArrayOf(1f, 0f, 0f) else floatArrayOf(1f / dn[0], 0.5f - (0.5f + dn[1]) / dn[0], 0.5f - (0.5f + dn[2]) / dn[0]))
        program.setFloatsUniform("uHar", d?.harita ?: floatArrayOf(1f, 0f, 1f, 0f))
        program.setFloatUniform("uAlfa", if (y == null || yaziTex < 0) 0f else d.alfa)
        program.setFloatsUniform("uKutu", if (y == null) floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f) else floatArrayOf(y.cx, y.cy, y.hw, y.hh))
        program.setFloatUniform("uZemin", if (z == null) 0f else 1f)
        val g = if (z?.capraz == true) floatArrayOf(gen * gen / (gen * gen + yuk * yuk), yuk * yuk / (gen * gen + yuk * yuk)) else floatArrayOf(0f, 1f)
        program.setFloatsUniform("uYon", g)
        program.setFloatsUniform("uZ0", rgb(z?.a)); program.setFloatsUniform("uZ1", rgb(z?.b)); program.setFloatsUniform("uZ2", rgb(z?.c))
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }
    private fun rgb(r: Long?): FloatArray { val c = (r ?: 0L).toInt(); return floatArrayOf((c shr 16 and 255) / 255f, (c shr 8 and 255) / 255f, (c and 255) / 255f) }
    override fun release() {
        super.release()
        try { program.delete() } catch (_: Exception) {}
        val l = listOf(bosTex, yaziTex, zeminTex, maskeTex[0], maskeTex[1]).filter { it > 0 }.toIntArray()
        GLES20.glDeleteTextures(l.size, l, 0)
    }

    companion object {
        const val FS = """
precision highp float;
uniform sampler2D uTexSampler;
uniform sampler2D uM0;
uniform sampler2D uM1;
uniform sampler2D uYazi;
uniform sampler2D uZemR;
uniform float uResim;
uniform vec4 uCiz;
uniform float uCizIsik;
uniform float uCizVar;
uniform vec3 uCizRenk;
uniform float uOran;
uniform vec2 uEsik;
uniform vec4 uHar;
uniform vec3 uNes;
uniform float uAlfa;
uniform vec4 uKutu;
uniform float uZemin;
uniform vec2 uYon;
uniform vec3 uZ0;
uniform vec3 uZ1;
uniform vec3 uZ2;
varying vec2 vTexSamplingCoord;
uniform vec2 uTeksel;
uniform vec2 uKenar;
float ham(vec2 m) { return mix(texture2D(uM0, m).r, texture2D(uM1, m).r, uOran); }
// n: özgün karedeki nokta (0…1, y aşağı) → maske (ışık çizgisi için yumuşak eşik)
float maske(vec2 n) {
  vec2 m = vec2(n.x * uHar.x + uHar.y, n.y * uHar.z + uHar.w);
  if (m.x < 0.0 || m.x > 1.0 || m.y < 0.0 || m.y > 1.0) return 0.0;
  return smoothstep(0.15, 0.85, ham(m));
}
void main() {
  vec3 c = texture2D(uTexSampler, vTexSamplingCoord).rgb;
  vec2 p = vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y);
  vec2 n = p * uNes.x + uNes.yz;
  vec3 cn = texture2D(uTexSampler, vec2(n.x, 1.0 - n.y)).rgb;
  vec2 m = vec2(n.x * uHar.x + uHar.y, n.y * uHar.z + uHar.w);
  float ic = (m.x < 0.0 || m.x > 1.0 || m.y < 0.0 || m.y > 1.0) ? 0.0 : 1.0;
  // dört örnek: küçük maske büyük karede basamaklı görünmesin
  float k = 0.25 * (ham(m + uTeksel) + ham(m - uTeksel) + ham(m + vec2(uTeksel.x, -uTeksel.y)) + ham(m + vec2(-uTeksel.x, uTeksel.y)));
  k = ic * smoothstep(uEsik.x, uEsik.y, k);
  if (n.x < -0.0005 || n.x > 1.0005 || n.y < -0.0005 || n.y > 1.0005) { k = 0.0; ic = 0.0; }
  vec3 a = c;
  float g = clamp(dot(p, uYon), 0.0, 1.0);
  vec3 z = g < 0.55 ? mix(uZ0, uZ1, g / 0.55) : mix(uZ1, uZ2, (g - 0.55) / 0.45);
  z = mix(z, texture2D(uZemR, p).rgb, uResim);
  a = mix(a, z, uZemin);
  vec2 q = (p - uKutu.xy) / (2.0 * uKutu.zw) + 0.5;
  vec4 y = texture2D(uYazi, q) * uAlfa;
  if (q.x < 0.0 || q.x > 1.0 || q.y < 0.0 || q.y > 1.0) y = vec4(0.0);
  a = a * (1.0 - y.a) + y.rgb;
  float yeni = max(uZemin, y.a);
  if (uCizVar > 0.5 && ic > 0.5 && k < 0.995) {
    float t = clamp((n.y - uCiz.z) / (uCiz.w - uCiz.z), 0.0, 1.0);
    vec2 kay = uCiz.xy * (0.18 + 0.82 * t * t * (3.0 - 2.0 * t));
    float en = 0.0;
    for (int i = 1; i <= 18; i++) {
      float f = float(i) / 18.0;
      float ag = f <= 0.62 ? 1.0 : uCizIsik * 0.75 * (1.0 - (f - 0.62) / 0.38);
      en = max(en, maske(n - kay * f) * ag);
    }
    a = mix(a, uCizRenk, en);
    yeni = max(yeni, en);
  }
  // kenardaki yarı saydam piksele eski arka planın rengi bulaşmıştır (parlak çizgi): kişinin içerideki rengiyle değiştir. Arkası değişmeyen yerde dokunma.
  if (uKenar.x > 0.0 && yeni > 0.01 && k > 0.0) {
    float h0 = ham(m);
    if (h0 > 0.05 && h0 < 0.985) {
      vec3 top = vec3(0.0); float t = 0.0;
      for (int i = 0; i < 16; i++) {
        float ac = float(i) * 0.7853982; float u = i < 8 ? 3.0 : 6.5;
        vec2 dm = vec2(cos(ac), sin(ac)) * u * uKenar;
        float q = ham(m + dm);
        if (q > h0) { q = q * q; q = q * q; q = q * q; vec2 nn = n + dm / uHar.xz; top += q * texture2D(uTexSampler, vec2(nn.x, 1.0 - nn.y)).rgb; t += q; }
      }
      if (t > 0.05) cn = mix(cn, top / t, (1.0 - smoothstep(0.75, 0.985, h0)) * yeni);
    }
  }
  gl_FragColor = vec4(mix(a, cn, k), 1.0);
}
"""
    }
}

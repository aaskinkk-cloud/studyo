package app.studyo.android

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import kotlin.math.max
import kotlin.math.roundToInt

/** 5.03: Bokeh açılışı — gerçek mercek bulanıklığı (CapCut örneği). Eski 4.80/4.81 yöntemi (Gauss + üstüne çizilen süzülen halkalar)
 *  örnekteki görünümü vermiyordu: orada halkalar görüntünün KENDİ parlak noktalarından oluşur. Hesap [LensCekirdek] ile aynıdır.
 *  r: (kare zamanı µs, kısa kenar px) → bulanıklık yarıçapı px. */
object LensBokeh {
    fun etkiler(us: Float, r: (Long, Float) -> Float): List<GlEffect> =
        listOf(LensOnEtki(true, r), LensOnEtki(false, r), LensEtki(us, r))

    /** Durağan önizleme: bitmap'e (kaynak karesi) uygular. rOran: yarıçap / görüntünün kısa kenarı. Hız için ≤540 px'te işlenir. */
    fun uygula(src: Bitmap, rOran: Float, us: Float): Bitmap {
        if (rOran <= 0.0005f) return src
        val o = minOf(1f, 540f / maxOf(src.width, src.height))
        val b = if (o < 1f) Bitmap.createScaledBitmap(src, max(8, (src.width * o).roundToInt()), max(8, (src.height * o).roundToInt()), true) else src
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val r = rOran * minOf(w, h)
        val out = Bitmap.createBitmap(LensCekirdek.uygula(px, w, h, r, us), w, h, Bitmap.Config.ARGB_8888)
        return if (o < 1f) Bitmap.createScaledBitmap(out, src.width, src.height, true) else out
    }
}

/** Ön yumuşatma (σ ≈ 0,08·r) — halka örnekleri arasındaki boşlukları doldurur. */
class LensOnEtki(private val yatay: Boolean, private val r: (Long, Float) -> Float) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = LensOnProgram(useHdr, yatay, r)
}

private class LensOnProgram(useHdr: Boolean, private val yatay: Boolean, private val r: (Long, Float) -> Float) : BaseGlShaderProgram(useHdr, 1) {
    private val program = GlProgram(KENAR_VS, FS)
    private var gen = 1; private var yuk = 1
    init { program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE) }
    override fun configure(inputWidth: Int, inputHeight: Int): Size { gen = inputWidth.coerceAtLeast(1); yuk = inputHeight.coerceAtLeast(1); return Size(inputWidth, inputHeight) }
    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val s = r(presentationTimeUs, minOf(gen, yuk).toFloat()) * 0.08f
        program.use()
        program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        program.setFloatsUniform("uAdim", if (yatay) floatArrayOf(s / 4f / gen, 0f) else floatArrayOf(0f, s / 4f / yuk))
        program.setFloatUniform("uAcik", if (s > 0.3f) 1f else 0f)
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }
    override fun release() { super.release(); try { program.delete() } catch (_: Exception) {} }
    companion object {
        const val FS = """
precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uAdim;
uniform float uAcik;
varying vec2 vTexSamplingCoord;
void main() {
  vec2 t = vTexSamplingCoord;
  vec4 c = texture2D(uTexSampler, t);
  if (uAcik < 0.5) { gl_FragColor = c; return; }
  vec3 s = c.rgb * 0.1585;
  s += (texture2D(uTexSampler, t + uAdim).rgb + texture2D(uTexSampler, t - uAdim).rgb) * 0.1465;
  s += (texture2D(uTexSampler, t + uAdim * 2.0).rgb + texture2D(uTexSampler, t - uAdim * 2.0).rgb) * 0.1162;
  s += (texture2D(uTexSampler, t + uAdim * 3.0).rgb + texture2D(uTexSampler, t - uAdim * 3.0).rgb) * 0.0791;
  s += (texture2D(uTexSampler, t + uAdim * 4.0).rgb + texture2D(uTexSampler, t - uAdim * 4.0).rgb) * 0.0463;
  gl_FragColor = vec4(s / 0.9347, c.a);
}
"""
    }
}

/** Halka çekirdekli toplama (doğrusal ışıkta, parlak örnek ağırlıklı). */
class LensEtki(private val us: Float, private val r: (Long, Float) -> Float) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = LensProgram(useHdr, us, r)
}

private class LensProgram(useHdr: Boolean, private val us: Float, private val r: (Long, Float) -> Float) : BaseGlShaderProgram(useHdr, 1) {
    private val program = GlProgram(KENAR_VS, FS)
    private var gen = 1; private var yuk = 1
    init { program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE) }
    override fun configure(inputWidth: Int, inputHeight: Int): Size { gen = inputWidth.coerceAtLeast(1); yuk = inputHeight.coerceAtLeast(1); return Size(inputWidth, inputHeight) }
    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        program.use()
        program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        program.setFloatsUniform("uBoy", floatArrayOf(gen.toFloat(), yuk.toFloat()))
        program.setFloatUniform("uR", r(presentationTimeUs, minOf(gen, yuk).toFloat()))
        program.setFloatUniform("uUs", us)
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }
    override fun release() { super.release(); try { program.delete() } catch (_: Exception) {} }
    companion object {
        // LensCekirdek ile birebir: 6 halka, halka i'de 6+4i örnek, yarıçap (i+0,5)/6, faz 0,7·i; çekirdek 0,05 + kenar halkası (kalınlık 0,30)
        const val FS = """
precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uBoy;
uniform float uR;
uniform float uUs;
varying vec2 vTexSamplingCoord;
vec3 lin(vec3 c) { return pow(max(c, vec3(0.0)), vec3(2.2)); }
float parlak(vec3 l) { float x = max(0.0, (l.r + l.g + l.b) / 3.0 - 0.15); return 1.0 + uUs * x * sqrt(x); }
float cekirdek(float d) { float e = (d - 0.85) / 0.15; return 0.05 + exp(-e * e); }
void main() {
  vec2 t = vTexSamplingCoord;
  vec4 c = texture2D(uTexSampler, t);
  if (uR < 0.6) { gl_FragColor = c; return; }
  vec2 px = vec2(1.0) / uBoy;
  vec3 l0 = lin(c.rgb);
  float w0 = cekirdek(0.0) * 0.02 * parlak(l0);
  vec3 s = l0 * w0;
  float sw = w0;
  for (int i = 0; i < 6; i++) {
    float fi = float(i);
    float n = 6.0 + 4.0 * fi;
    float d = (fi + 0.5) / 6.0;
    float aw = cekirdek(d) * d / n;
    float faz = fi * 0.7;
    for (int j = 0; j < 26; j++) {
      float fj = float(j);
      if (fj >= n) break;
      float a = faz + 6.2831853 * fj / n;
      vec2 q = clamp(t + vec2(cos(a), sin(a)) * d * uR * px, vec2(0.0), vec2(1.0));
      vec3 l = lin(texture2D(uTexSampler, q).rgb);
      float w = aw * parlak(l);
      s += l * w; sw += w;
    }
  }
  gl_FragColor = vec4(pow(s / sw, vec3(1.0 / 2.2)), c.a);
}
"""
    }
}

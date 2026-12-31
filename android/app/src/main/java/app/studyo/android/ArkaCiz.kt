package app.studyo.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** 5.56: Arkada yazının hazır stili (sohbette onaylanan altı örnek). renk/renk2: stil seçilince gelen renkler. */
class ArkaStil(val kod: String, val ad: String, val renk: Long, val renk2: Long, val iki: Boolean, val ornek: String)

/** Arka plan rengi: üç duraklı geçiş (0 · 0,55 · 1); düz renkte üçü aynı. capraz: köşeden köşeye. */
class ArkaZemin(val kod: String, val ad: String, val a: Long, val b: Long, val c: Long, val capraz: Boolean = false, /** 5.60: kendi resmi (dosya yolu) */ val yol: String = "")

object Arka {
    val STILLER = listOf(
        ArkaStil("manset", "Manşet", 0xFFFFFFFF, 0xFFFFFFFF, false, "KÖYDE\nSABAH"),
        ArkaStil("dev", "Dev kelime", 0xFFFFE9C9, 0xFFFFE9C9, false, "ORDU"),
        ArkaStil("kontur", "Kontur", 0xFFFFFFFF, 0xFFFFFFFF, false, "DOĞA"),
        ArkaStil("firca", "Fırça", 0xFFFFD34D, 0xFFFFFFFF, true, "Güzel\nGünler"),
        ArkaStil("el", "El yazısı", 0xFFFFFFFF, 0xFFFFE08A, true, "Yayla\nhavası"),
        ArkaStil("bant", "Bant", 0xFFE3101B, 0xFFFFD60A, true, "BUGÜN\nNE VAR?"),
        ArkaStil("bant_uzun", "Uzun bant", 0xFFE3101B, 0xFFFFD60A, true, "BUGÜN\nNE VAR?"),   // 5.57: yana taşınınca uçları görünmez
        ArkaStil("akan2", "Akan", 0xFFFFFFFF, 0xFFFFC83D, true, "Selam\nOlsun"),   // 5.79: gerçek fırça yazı + fırça darbesi, yazılarak gelir (AkanCiz)
        ArkaStil("akan", "Akan sade", 0xFFFFFFFF, 0xFFFFFFFF, true, "Selam\nOlsun"),   // 5.78: Ahmet'in videosundaki fırça yazı; satırlar aynı boyda
    )
    fun bantMi(k: String) = k == "bant" || k == "bant_uzun"
    fun stil(k: String) = STILLER.firstOrNull { it.kod == k } ?: STILLER[0]

    val ZEMINLER = listOf(
        ArkaZemin("gece", "Gece", 0xFF39424F, 0xFF262C36, 0xFF171B22, true),
        ArkaZemin("gunbatimi", "Gün batımı", 0xFFE59A62, 0xFFA2553F, 0xFF3A2430),
        ArkaZemin("yayla", "Yayla", 0xFF7FB0C9, 0xFF4F7F74, 0xFF26443A),
        ArkaZemin("lila", "Lila", 0xFFE9E2F7, 0xFFC9BBE6, 0xFFA795D0),
        ArkaZemin("krem", "Krem", 0xFFFFFBF3, 0xFFF1E6D2, 0xFFDCC9A8),
        ArkaZemin("beyaz", "Beyaz", 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF),
        ArkaZemin("siyah", "Siyah", 0xFF000000, 0xFF000000, 0xFF000000),
        ArkaZemin("sari", "Sarı", 0xFFFFD34D, 0xFFFFD34D, 0xFFFFD34D),
        ArkaZemin("kirmizi", "Kırmızı", 0xFFE3101B, 0xFFE3101B, 0xFFE3101B),
        ArkaZemin("turkuaz", "Turkuaz", 0xFF2EC5D3, 0xFF2EC5D3, 0xFF2EC5D3),
    )
    const val RESIM = "resim:"
    /** Resim dosyası bulunamazsa Gece rengi görünür (eski arka plan geri gelmez). */
    fun zemin(k: String): ArkaZemin? = if (k.startsWith(RESIM)) ZEMINLER[0].let { ArkaZemin(k, "Resim", it.a, it.b, it.c, true, k.removePrefix(RESIM)) } else ZEMINLER.firstOrNull { it.kod == k }

    private val resimler = object : LinkedHashMap<String, Bitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 3 }
    /** Arka plan resmi: karenin oranında, kareyi dolduracak biçimde ortadan kırpılmış (en çok 1440 px en). */
    @Synchronized fun zeminResim(z: ArkaZemin?, W: Int, H: Int): Bitmap? {
        if (z == null || z.yol.isEmpty()) return null
        val o = min(1f, 1440f / W); val w = (W * o).roundToInt(); val h = (H * o).roundToInt(); val anahtar = "${z.yol}|$w|$h"
        resimler[anahtar]?.let { return it }
        val s = try { BitmapFactory.decodeFile(z.yol) } catch (_: Throwable) { null } ?: return null
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val k = max(w / s.width.toFloat(), h / s.height.toFloat())
        val gw = s.width * k; val gh = s.height * k
        Canvas(b).drawBitmap(s, null, RectF((w - gw) / 2f, (h - gh) / 2f, (w + gw) / 2f, (h + gh) / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
        resimler[anahtar] = b; return b
    }

    // ---- 5.60: yandan ışık çizgisi — maskenin yana (ve hafif yukarı) kaydırılmış izleri; kayma üstte küçük, aşağı indikçe büyük → inceden kalına ----
    const val CIZGI_ADIM = 18
    private const val CIZGI_DOLU = 0.62f       // kaymanın bu kadarı dolu çizgi, kalanı sönen ışık
    /** Çizgi ayarları: [yön, kalınlık (kare eni oranı), ışık, incelikten kalınlığa geçişin başı y, sonu y] — y özgün karede (dönüşümden önce) 0…1. */
    fun cizgi(a: Arkada, k: Klip, m: ArkaMaske?, ms: Long, an: Yuz.An, W: Int, H: Int): FloatArray? {
        if (m == null || a.cizgi.isEmpty()) return null
        val ust = m.konum(ms)?.let { Geometri.ciktiya(k, it.x, it.ust, W, H, an).second / H } ?: return null
        val bas = ust.coerceIn(0f, 0.9f)
        return floatArrayOf(if (a.cizgi == "sol") -1f else 1f, a.cizgiKalin.coerceIn(0.01f, 0.15f), a.cizgiIsik.coerceIn(0f, 1f), bas, bas + max(0.3f, (1f - bas) * 0.75f))
    }
    /** y yüksekliğindeki kayma payı: üstte %18, altta %100. */
    fun cizgiPay(c: FloatArray, y: Float): Float { val t = ((y - c[3]) / (c[4] - c[3])).coerceIn(0f, 1f); return 0.18f + 0.82f * t * t * (3f - 2f * t) }
    /** i. izin ağırlığı: çizginin dolu kısmı 1; dışı ışık ayarına göre söner. */
    fun cizgiAgirlik(i: Int, isik: Float): Float { val f = i / CIZGI_ADIM.toFloat(); return if (f <= CIZGI_DOLU) 1f else { val s = 1f - (f - CIZGI_DOLU) / (1f - CIZGI_DOLU); isik * 0.75f * s } }

    /** Çizginin maske ızgarasındaki görüntüsü (önizleme). mask: 0…1 eşiklenmiş, s: harita. */
    private fun cizgiResmi(mask: FloatArray, w: Int, h: Int, c: FloatArray, s: FloatArray, renk: Int, W: Int, H: Int): Bitmap {
        val px = IntArray(w * h); val ag = FloatArray(CIZGI_ADIM + 1) { cizgiAgirlik(it, c[2]) }
        val dx = c[0] * c[1] * s[0] * w; val dy = -0.3f * c[1] * W / H * s[2] * h     // tam kayma (maske pikseli)
        for (y in 0 until h) {
            val pay = cizgiPay(c, ((y + 0.5f) / h - s[3]) / s[2])
            for (x in 0 until w) {
                var en = 0f
                for (i in 1..CIZGI_ADIM) { if (ag[i] <= en) continue
                    val f = pay * i / CIZGI_ADIM; val u = (x - dx * f).roundToInt(); val v = (y - dy * f).roundToInt()
                    if (u in 0 until w && v in 0 until h) { val d = mask[v * w + u] * ag[i]; if (d > en) en = d } }
                if (en > 0.004f) px[y * w + x] = ((en * 255f).roundToInt() shl 24) or (renk and 0xFFFFFF)
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.setPixels(px, 0, w, 0, 0, w, h) }
    }

    /** Kişi motorunun maskesi: kenardaki yarı saydam piksellere bulaşan eski arka plan rengi (parlak çizgi) kişinin kendi rengiyle değiştirilir. */
    const val KISI = 4
    /** Kenar rengi örneklerinin uzaklıkları (1024'lük maskede px) ve yönleri — dışa aktarmadaki gölgelendirici ile aynı. */
    private val HALKA = floatArrayOf(3f, 6.5f)

    /** Son kenar katmanı: kişiyi parmakla taşırken / büyütürken kare ve maske aynıdır, yeniden hesaplanmaz. */
    private var kenarSon: Pair<List<Any>, Bitmap>? = null
    private fun kenarBellek(anahtar: List<Any>, f: () -> Bitmap): Bitmap = kenarSon?.takeIf { it.first == anahtar }?.second ?: f().also { kenarSon = anahtar to it }

    /** Kaynak karenin kenar pikselleri temizlenmiş hali (önizleme). v: ham maske 0…1. Kare maske ızgarasında ele alınır; dönen: yalnız kenarda dolu, saydam katman. */
    private fun kenarRengi(kare: Bitmap, v: FloatArray, w: Int, h: Int): Bitmap {
        val kw = kare.width; val kh = kare.height; val kp = IntArray(kw * kh).also { kare.getPixels(it, 0, kw, 0, 0, kw, kh) }; val o = max(w, h) / 1024f; val px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { val a = v[y * w + x]; if (a < 0.05f || a > 0.985f) continue
            var r = 0f; var g = 0f; var b = 0f; var t = 0f
            for (u in HALKA) for (j in 0 until 8) { val xx = (x + cos(j * PI / 4) * u * o).roundToInt(); val yy = (y + sin(j * PI / 4) * u * o).roundToInt(); if (xx !in 0 until w || yy !in 0 until h) continue
                val q = v[yy * w + xx]; if (q <= a) continue; val q4 = q * q * q * q; val c = q4 * q4
                val X = ((xx + 0.5f) / w * kw).toInt(); val Y = ((yy + 0.5f) / h * kh).toInt()
                val p = kp[Y * kw + X]; r += c * (p shr 16 and 255); g += c * (p shr 8 and 255); b += c * (p and 255); t += c }
            if (t < 0.05f) continue
            val e = ((a - 0.75f) / 0.235f).coerceIn(0f, 1f); val al = 1f - e * e * (3f - 2f * e)
            px[y * w + x] = ((al * 255f).roundToInt() shl 24) or ((r / t).roundToInt() shl 16) or ((g / t).roundToInt() shl 8) or (b / t).roundToInt() }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.setPixels(px, 0, w, 0, 0, w, h) }
    }

    /** Maske eşiği: renkli zeminde kenar biraz içeriden kesilir (eski arka planın ince halesi kalmasın). */
    fun esik(a: Arkada, m: ArkaMaske? = null): Pair<Float, Float> = if (m?.surum == KISI) (if (zemin(a.zemin) != null || a.cizgi.isNotEmpty()) 0.16f to 0.94f else 0.08f to 0.92f)      // 5.62: kenarın yumuşaklığı gerçek; içeriden kesmek gerekmez
        else if (zemin(a.zemin) != null || a.cizgi.isNotEmpty()) 0.5f to 0.88f else 0.42f to 0.82f

    /** 5.58: kesilen nesnenin taşıma/büyütme dönüşümü [ölçek, kayma x, kayma y]; yoksa null. Videonun kendi arka planında uygulanmaz:
     *  nesne yerinden oynarsa asıl görüntüdeki hali de arkada görünürdü. Çıktı noktası = 0,5 + (p − 0,5)·ölçek + kayma. */
    fun donusum(a: Arkada): FloatArray? =
        if (zemin(a.zemin) == null || a.maske.isEmpty() || (abs(a.nX) < 1e-4f && abs(a.nY) < 1e-4f && abs(a.nOlcek - 1f) < 1e-4f)) null
        else floatArrayOf(a.nOlcek.coerceIn(EN_KUCUK, EN_BUYUK), a.nX, a.nY)
    const val EN_KUCUK = 0.2f
    const val EN_BUYUK = 5f
    fun ileri(t: FloatArray?, x: Float, y: Float): Pair<Float, Float> = if (t == null) x to y else (0.5f + (x - 0.5f) * t[0] + t[1]) to (0.5f + (y - 0.5f) * t[0] + t[2])
    fun geri(t: FloatArray?, x: Float, y: Float): Pair<Float, Float> = if (t == null) x to y else (0.5f + (x - 0.5f - t[1]) / t[0]) to (0.5f + (y - 0.5f - t[2]) / t[0])

    /** Parmak hareketi: (qx,qy) parmakların ortası, z yakınlaştırma, (dx,dy) kayma — hepsi kare oranı. Parmağın altındaki yer parmakla gider. */
    fun nesneOynat(a: Arkada, qx: Float, qy: Float, z: Float, dx: Float, dy: Float): Arkada {
        val o0 = a.nOlcek.coerceIn(EN_KUCUK, EN_BUYUK); val o = (o0 * z).coerceIn(EN_KUCUK, EN_BUYUK); val c = o / o0
        return a.copy(nOlcek = o, nX = (qx + dx - 0.5f - (qx - 0.5f - a.nX) * c).coerceIn(-2f, 2f), nY = (qy + dy - 0.5f - (qy - 0.5f - a.nY) * c).coerceIn(-2f, 2f))
    }

    /** Çıktı karesindeki nokta (0…1) kesilen nesnenin üstünde mi (küçük pay ile). */
    fun nesnede(a: Arkada, k: Klip, m: ArkaMaske, ms: Long, an: Yuz.An, x: Float, y: Float, W: Int, H: Int): Boolean {
        if (!m.kapsar(ms)) return false
        val (px, py) = geri(donusum(a), x, y); if (px !in 0f..1f || py !in 0f..1f) return false
        val s = harita(k, an, W, H); val i = m.sira(ms); val v = m.coz(i); ArkaFircaIz.al(a.fircalar, m.w, m.h)?.uygula(m.ms[i], v, m)
        val mx = ((px * s[0] + s[1]) * m.w).roundToInt(); val my = ((py * s[2] + s[3]) * m.h).roundToInt(); val r = max(2, m.w / 40)
        for (yy in my - r..my + r step max(1, r / 2)) for (xx in mx - r..mx + r step max(1, r / 2))
            if (xx in 0 until m.w && yy in 0 until m.h && (v[yy * m.w + xx].toInt() and 255) >= 128) return true
        return false
    }

    /** 5.67: maskenin gerektiği aralık (kaynak ms). Yalnız yazı varsa yazının göründüğü süre; arka plan ya da ışık çizgisi varsa bütün klip. null: hiçbir yerde gerekmez. */
    fun gerekli(a: Arkada, k: Klip): LongRange? {
        val et = a.etraf.filter { it.metin.isNotBlank() }
        if (k.foto || a.zemin.isNotEmpty() || a.cizgi.isNotEmpty() || (a.metin.isBlank() && et.isEmpty() && !a.ana)) return k.basMs..k.sonMs
        fun ar(b0: Long, s0: Long): LongRange? { val b = max(k.basMs, b0); val s = if (s0 < 0) k.sonMs else min(k.sonMs, s0); return if (s - b < 100) null else b..s }
        val l = et.mapNotNull { ar(it.basMs, it.sonMs) } + listOfNotNull(if (a.metin.isBlank()) null else ar(a.basMs, a.sonMs), if (a.ana) ar(AnaHesap.aralik(a, k).first.coerceAtMost(k.sonMs - 100), -1) else null)      // 5.79: hepsini kapsayan aralık
        return if (l.isEmpty()) null else l.minOf { it.first }..l.maxOf { it.last }
    }
    /** Taranacak aralık: gereken süre + uçlarda pay (küçük ayarda yeniden tarama istemesin); ekranda seçilen nesnenin anı da içinde kalır. */
    fun taranacak(a: Arkada, k: Klip): LongRange {
        val g = gerekli(a, k) ?: return k.basMs..k.sonMs
        var b = g.first - TARA_PAY; var s = g.last + TARA_PAY
        if (a.hedefX >= 0f && a.hedefMs in k.basMs..k.sonMs) { b = min(b, a.hedefMs - 100); s = max(s, a.hedefMs + 100) }
        return max(k.basMs, b)..min(k.sonMs, s)
    }
    /** 5.68: yazının göründüğü yerin tamamı taranmış mı (m: klibin maskesi; hiç yoksa null). */
    fun eksik(a: Arkada, k: Klip, m: ArkaMaske?): Boolean {
        if (m == null) return true
        val g = gerekli(a, k) ?: return false
        return !k.foto && (!m.kapsar(g.first) || !m.kapsar(g.last - 100))
    }
    private const val TARA_PAY = 500L

    private const val GIR = 300f
    private const val CIK = 250f

    /** Yazının o andaki görünürlüğü (kaynak ms). tam: durağan önizlemede solma yok. */
    fun yaziAlfa(a: Arkada, k: Klip, ms: Long, tam: Boolean): Float {
        // 5.68: fotoğrafta da aralık seçilebilir (ms = fotoğrafın kendi zamanı); seçilmediyse bütün fotoğraf boyunca, solmasız
        if (k.foto && a.basMs <= 0 && a.sonMs < 0) return 1f
        val kb = if (k.foto) 0L else k.basMs; val ks = if (k.foto) k.fotoSureMs else k.sonMs
        val b = max(kb, a.basMs); val s = if (a.sonMs < 0) ks else min(ks, a.sonMs)
        if (ms < b || ms > s) return 0f
        if (tam) return 1f
        // yazı bütün klip boyunca ise sonda solmaz (klibin kendi geçişi vardır); başta kısa bir belirme
        val g = if (a.stil == "akan2" && a.yazil) 1f else ((ms - b) / GIR).coerceIn(0f, 1f); val c = if (a.sonMs < 0 || a.sonMs >= ks) 1f else ((s - ms) / CIK).coerceIn(0f, 1f)
        val f = min(g, c); return f * f * (3f - 2f * f)
    }

    /** 5.79: yazının o andaki görseli (yazılarak geliyorsa gelen kadarı). ms: yaziAlfa ile aynı zaman; tam: durağan önizleme. */
    fun yaziKare(y: ArkaYaziResim, a: Arkada, k: Klip, ms: Long, tam: Boolean): Bitmap { val g = y.gelis; if (g == null || tam) return y.bmp
        return g.kare((ms - max(if (k.foto) 0L else k.basMs, a.basMs)).toFloat()) }

    /** Yazının karedeki yeri: merkez ve yarı boyutlar (0…1, y aşağı) + ölçek (takipte nesneyle büyür). */
    class Yer(val cx: Float, val cy: Float, val hw: Float, val hh: Float, val olcek: Float, val tabanX: Float, val tabanY: Float)

    /** Yer elle seçilmediyse: yazının alt üçte biri kişinin/nesnenin üst kısmının arkasında kalır (okunur ve "arkada" görünür). */
    private fun tabanY(a: Arkada, k: Klip, m: ArkaMaske?, bas: Yuz.An, hh: Float, W: Int, H: Int): Float {
        if (a.y >= 0f) return a.y
        val ust = m?.konum(ilkAn(a, k))?.let { ileri(donusum(a), 0f, Geometri.ciktiya(k, it.x, it.ust, W, H, bas).second / H).second } ?: return 0.36f
        val enUst = min(0.07f + hh, 0.5f)      // kareye sığmayacak kadar yüksek yazı ortalanır (1:1 / 16:9'da aşağı kaymaz)
        val enAlt = max(enUst, 0.88f - hh)
        return (ust + hh * 0.7f - hh).coerceIn(enUst, enAlt)
    }
    private fun ilkAn(a: Arkada, k: Klip) = if (k.foto) 0L else max(k.basMs, a.basMs)

    fun yer(a: Arkada, k: Klip, m: ArkaMaske?, ms: Long, an: Yuz.An, bas: Yuz.An, y: ArkaYaziResim, W: Int, H: Int): Yer {
        val hw = y.hw; val hh = y.hh; val yh = y.yh; val uzun = a.stil == "bant_uzun"
        val r = if (a.takip) m?.konum(ilkAn(a, k)) else null; val t = donusum(a)
        val ty = tabanY(a, k, m, bas, yh, W, H)
        val tx = if (a.y < 0f && r != null) sinir(ileri(t, Geometri.ciktiya(k, r.x, r.y, W, H, bas).first / W, 0f).first, if (uzun) y.yw else hw, 0f) else a.x   // takipte yer seçilmediyse nesnenin arkasından başlar
        val c = if (r != null) m?.konum(ms) else null
        if (r == null || c == null) return Yer(tx, ty, hw, hh, 1f, tx, ty)
        val (x0, y0) = Geometri.ciktiya(k, r.x, r.y, W, H, bas).let { ileri(t, it.first / W, it.second / H) }
        val (x1, y1) = Geometri.ciktiya(k, c.x, c.y, W, H, an).let { ileri(t, it.first / W, it.second / H) }
        val o = ((c.s / r.s.coerceAtLeast(0.01f)).coerceIn(0.6f, 1.7f) * an.s / bas.s.coerceAtLeast(0.01f)).coerceIn(if (uzun) 0.85f else 0.4f, 2.5f)      // uzun bant: küçülünce de kareyi boydan boya örter
        // nesne kenara gidince yazı da gider ama neredeyse tamamı karede kalır (okunur kalır)
        return Yer(sinir(x1 + (tx - x0) * o, (if (uzun) y.yw else hw) * o, 0.08f), sinir(y1 + (ty - y0) * o, yh * o, 0.08f), hw * o, hh * o, o, tx, ty)
    }
    /** Merkezi, yarı boyu h olan kutunun en çok `tasma` oranı kare dışında kalacak biçimde sınırlar. */
    private fun sinir(c: Float, h: Float, tasma: Float): Float { val p = h * (1f - 2f * tasma); return if (p >= 0.5f) 0.5f else c.coerceIn(p, 1f - p) }

    /** Çıktı karesi (0…1, y aşağı) → maske (0…1): u = x·s[0] + s[1], v = y·s[2] + s[3]. */
    fun harita(k: Klip, an: Yuz.An, W: Int, H: Int): FloatArray {
        val (dw, dh) = Geometri.boyut(k, W, H)
        val au = W / (dw * an.s); val av = H / (dh * an.s)
        return floatArrayOf(au, 0.5f - au * (0.5f + an.tx * dw / 2f / W), av, 0.5f - av * (0.5f - an.ty * dh / 2f / H))
    }

    /** 5.83: durağan önizlemede "ana nesne geri çekilsin" katmanı (dışa aktarmadaki AnaEtki ile aynı hesap). kare: kaynak görüntü (renk uygulanmış). */
    fun anaKatman(a: Arkada, k: Klip, m: ArkaMaske, kare: Bitmap, ms: Long, g: Float, an: Yuz.An, W: Int, H: Int, olcek: Float): Bitmap? {
        if (!m.kapsar(ms) || g <= 0.002f) return null
        val w = (W * olcek).roundToInt().coerceAtLeast(2); val h = (H * olcek).roundToInt().coerceAtLeast(2); val s = harita(k, an, W, H); val kutu = RectF(-s[1] / s[0] * w, -s[3] / s[2] * h, (1f - s[1]) / s[0] * w, (1f - s[3]) / s[2] * h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(android.graphics.Color.BLACK); c.drawBitmap(kare, null, kutu, Paint(Paint.FILTER_BITMAP_FLAG))
        val i = m.sira(ms); val f = m.oran(ms, i); val a0 = m.coz(i); val a1 = if (f > 0f) m.coz(i + 1) else a0
        ArkaFircaIz.al(a.fircalar, m.w, m.h)?.let { z -> z.uygula(m.ms[i], a0, m); if (a1 !== a0) z.uygula(m.ms[i + 1], a1, m) }
        val (e0, e1) = esik(a, m); val mp = IntArray(m.w * m.h) { j -> val v = ((a0[j].toInt() and 255) * (1f - f) + (a1[j].toInt() and 255) * f) / 255f; val t = ((v - e0) / (e1 - e0)).coerceIn(0f, 1f); (t * t * (3f - 2f * t) * 255f).roundToInt() shl 24 }
        val mb = Bitmap.createBitmap(m.w, m.h, Bitmap.Config.ARGB_8888).also { it.setPixels(mp, 0, m.w, 0, 0, m.w, m.h) }; val mc = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas(mc).drawBitmap(mb, null, kutu, Paint(Paint.FILTER_BITMAP_FLAG))
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h); val q = IntArray(w * h); mc.getPixels(q, 0, w, 0, 0, w, h)
        val o = AnaHesap.katman(px, FloatArray(w * h) { (q[it] ushr 24) / 255f }, w, h, g, a.anaSaydam, a.anaBulanik)
        return b.also { it.setPixels(o, 0, w, 0, 0, w, h) }
    }

    /** Durağan önizleme: görüntünün üstüne konacak saydam katman (zemin + yazı, öndeki nesnenin yeri boş).
     *  Nesne taşınmış/büyütülmüşse kare gerekir (kaynak görüntü): nesne yeni yerine çizilir, katman tamamen örter.
     *  Dışa aktarmadaki ArkaEtki ile aynı yer, eşik ve sıra. olcek: çıktı karesine göre küçültme (hız). */
    fun katman(a: Arkada, k: Klip, m: ArkaMaske?, yazi: ArkaYaziResim?, ms: Long, an: Yuz.An, bas: Yuz.An, W: Int, H: Int, olcek: Float, tam: Boolean, kare: Bitmap? = null): Pair<Bitmap, Yer?>? {
        if (m != null && !m.kapsar(ms)) return null
        val z = if (m != null) zemin(a.zemin) else null
        val alfa = if (yazi != null) yaziAlfa(a, k, ms, tam) else 0f
        val cz = cizgi(a, k, m, ms, an, W, H)
        if (z == null && alfa <= 0.004f && cz == null) return null
        val w = (W * olcek).roundToInt().coerceAtLeast(2); val h = (H * olcek).roundToInt().coerceAtLeast(2)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val zr = zeminResim(z, W, H)
        if (zr != null) c.drawBitmap(zr, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        else if (z != null) c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, if (z.capraz) w.toFloat() else 0f, h.toFloat(), intArrayOf(z.a.toInt(), z.b.toInt(), z.c.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP) })
        var y: Yer? = null
        if (yazi != null) {
            y = yer(a, k, m, ms, an, bas, yazi, W, H)
            if (alfa > 0.004f) c.drawBitmap(yaziKare(yazi, a, k, ms, tam), null, RectF((y.cx - y.hw) * w, (y.cy - y.hh) * h, (y.cx + y.hw) * w, (y.cy + y.hh) * h),
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { alpha = (alfa * 255).roundToInt() })
        }
        if (m != null) {
            val i = m.sira(ms); val f = m.oran(ms, i); val a0 = m.coz(i); val a1 = if (f > 0f) m.coz(i + 1) else a0
            ArkaFircaIz.al(a.fircalar, m.w, m.h)?.let { z -> z.uygula(m.ms[i], a0, m); if (a1 !== a0) z.uygula(m.ms[i + 1], a1, m) }
            val (e0, e1) = esik(a, m); val px = IntArray(m.w * m.h); val mf = if (cz != null) FloatArray(px.size) else null
            if (f == 0f && mf == null) { // tek maske (oynatırken hız): tablo ile
                val tb = IntArray(256) { val t = ((it / 255f - e0) / (e1 - e0)).coerceIn(0f, 1f); (t * t * (3f - 2f * t) * 255f).roundToInt() shl 24 }
                for (j in px.indices) px[j] = tb[a0[j].toInt() and 255]
            } else for (j in px.indices) {
                val v = ((a0[j].toInt() and 255) * (1f - f) + (a1[j].toInt() and 255) * f) / 255f
                val t = ((v - e0) / (e1 - e0)).coerceIn(0f, 1f); val q = t * t * (3f - 2f * t); px[j] = (q * 255f).roundToInt() shl 24; if (mf != null) { val g = ((v - 0.15f) / 0.7f).coerceIn(0f, 1f); mf[j] = g * g * (3f - 2f * g) }     // çizginin kenarı daha yumuşak: basamak görünmesin
            }
            val mb = Bitmap.createBitmap(m.w, m.h, Bitmap.Config.ARGB_8888).also { it.setPixels(px, 0, m.w, 0, 0, m.w, m.h) }
            val s = harita(k, an, W, H)     // tersi: maskenin çıktıdaki dikdörtgeni
            val t = donusum(a)
            fun kutu(t: FloatArray?): RectF { val (l, u) = ileri(t, -s[1] / s[0], -s[3] / s[2]); val (r, d) = ileri(t, (1f - s[1]) / s[0], (1f - s[3]) / s[2]); return RectF(l * w, u * h, r * w, d * h) }
            fun kip(x: PorterDuff.Mode) = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(x) }
            val dn = if (kare == null) null else t
            if (cz != null && mf != null) {
                c.save(); val (l, u) = ileri(dn, 0f, 0f); val (r, d) = ileri(dn, 1f, 1f); c.clipRect(l * w, u * h, r * w, d * h)
                c.drawBitmap(cizgiResmi(mf, m.w, m.h, cz, s, a.cizgiRenk.toInt(), W, H), null, kutu(dn), Paint(Paint.FILTER_BITMAP_FLAG)); c.restore()
            }
            if (kare == null || (t == null && m.surum != KISI)) c.drawBitmap(mb, null, kutu(null), kip(PorterDuff.Mode.DST_OUT))
            else {
                val nb = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val nc = Canvas(nb)
                val (l, u) = ileri(t, 0f, 0f); val (r, d) = ileri(t, 1f, 1f); nc.clipRect(l * w, u * h, r * w, d * h)   // dışa aktarma gibi: karenin dışında kalan kısım yok
                nc.drawBitmap(kare, null, kutu(t), Paint(Paint.FILTER_BITMAP_FLAG))
                if (m.surum == KISI) nc.drawBitmap(kenarBellek(listOf(kare, m, i, f, a.fircalar)) { kenarRengi(kare, FloatArray(px.size) { ((a0[it].toInt() and 255) * (1f - f) + (a1[it].toInt() and 255) * f) / 255f }, m.w, m.h) }, null, kutu(t), Paint(Paint.FILTER_BITMAP_FLAG))
                nc.drawBitmap(mb, null, kutu(t), kip(PorterDuff.Mode.DST_IN))
                c.drawBitmap(nb, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), null)
            }
        }
        return b to y
    }
}

/** Hazır yazı görseli ve karedeki yarı boyutları (0…1). */
class ArkaYaziResim(val bmp: Bitmap, val hw: Float, val hh: Float, /** yazının kendi yarı eni (bant hariç) */ val yw: Float = hw,
                    /** 5.59: yerleşimde sayılan yarı boy — uzun bantta eğimin uçlarda eklediği yükseklik sayılmaz */ val yh: Float = hh, /** 5.79: yazılarak gelen yazı */ val gelis: YaziGelis? = null)

/** Yazıyı seçilen stilde çizer. Her satır karenin enine yayılır (örnekteki gibi büyük, satırlar sıkı). */
object ArkaYazi {
    private val TR = java.util.Locale("tr")
    private const val KAYMA = 0.03f
    private class Satir(val s: String, val fs: Float, val gen: Float, val ust: Float, val alt: Float, val bosluk: Float, /** akan: mürekkebin sol boşluğu */ val sol: Float = 0f)

    private fun tip(stil: String): Typeface = when (stil) {
        "manset" -> Yazilar.mont900; "firca" -> Yazilar.shrikhand; "el" -> Yazilar.kaushan; "akan" -> Yazilar.damion; else -> Yazilar.anton }

    /** Enter ile bölünmüşse aynen (en çok 5 satır). Tek satır uzunsa kelimeler dengeli bölünür. */
    fun satirlar(metin: String, stil: String): List<String> {
        val buyuk = stil in setOf("manset", "dev", "kontur", "bant", "bant_uzun")
        val l = metin.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { if (buyuk) it.uppercase(TR) else it }
        if (l.size != 1) return l.take(5)
        val k = l[0].split(Regex("\\s+")); val hedef = when (stil) { "dev" -> 7; "manset" -> 6; else -> 11 }
        if (k.size < 2 || l[0].length <= hedef) return l
        val adet = min(min(4, k.size), ceil(l[0].length / hedef.toFloat()).toInt().coerceAtLeast(2))
        // en uzun satırı en kısa yapan bölme (kelime sayısı az: bütün bölmeler denenir)
        var en: List<String> = l; var enU = Int.MAX_VALUE
        fun dene(i: Int, kalan: Int, o: List<String>) {
            if (kalan == 1) { val t = o + k.drop(i).joinToString(" "); val u = t.maxOf { it.length } * 100 + (t.maxOf { it.length } - t.minOf { it.length }); if (u < enU) { enU = u; en = t }; return }
            for (j in i + 1..k.size - kalan + 1) dene(j, kalan - 1, o + k.subList(i, j).joinToString(" "))
        }
        if (k.size <= 14) dene(0, adet, emptyList()) else return k.chunked((k.size + 4) / 5).map { it.joinToString(" ") }.take(5)
        return en
    }

    fun ciz(a: Arkada, W0: Int, H0: Int): ArkaYaziResim? {
        var l = satirlar(a.metin, a.stil); if (l.isEmpty()) return null
        if (a.stil == "kontur" && l.size == 1) l = listOf(l[0], l[0], l[0])
        if (a.stil == "akan2") {
            val W = min(W0, 1440).toFloat(); val H = W * H0 / W0; val kisa = min(W, H); val b = a.boyut.coerceIn(0.3f, 1.6f); val gr = ((0.75f * a.golge.coerceIn(0f, 1f) * 255).roundToInt() shl 24)
            val y = AkanCiz.kur(l, kisa * 0.42f * b, min(W * (if (a.takip) 0.62f else 0.88f), H * 1.5f) * b, a.renk.toInt(), a.renk2.toInt(), a.darbe, a.yazil, a.golge, gr, H * 0.8f) ?: return null
            return ArkaYaziResim(y.tam, y.gen / W / 2f, y.yuk / H / 2f, gelis = if (a.yazil) y else null)
        }
        val bant = Arka.bantMi(a.stil); val uzun = a.stil == "bant_uzun"
        val W = min(W0, if (uzun) 1080 else 1440).toFloat(); val H = W * H0 / W0       // 4K'da bellek: yazı 1440 ölçeğinde çizilir, karede büyütülür
        val kisa = min(W, H); val tf = tip(a.stil)
        val genis = min(W * (if (a.takip) 0.64f else 0.92f), H * 1.5f) * a.boyut.coerceIn(0.3f, 1.6f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf }
        val dikey = if (a.stil == "dev") when (l.size) { 1 -> 1.55f; 2 -> 1.2f; else -> 1f } else 1f
        val r = Rect()
        val tavan = kisa * (if (a.stil == "dev") 0.6f else 0.42f) * a.boyut.coerceIn(0.3f, 1.6f)
        // 5.78: akan yazıda her satır karenin enine yayılmaz; hepsi en uzun satırın boyunda, alt satır hafif sağdan başlar.
        // Harf uçları yazı genişliğinin dışına taştığından en, gerçek mürekkep sınırından ölçülür (kenara yapışmasın, ortalı dursun)
        val akan = a.stil == "akan"
        fun en(s: String): Float = if (akan) { p.getTextBounds(s, 0, s.length, r); r.width().toFloat() } else p.measureText(s)
        fun sigan(s: String): Float { p.textSize = 100f; return min(genis / max(1f, en(s)) * 100f, tavan) }
        val esit = if (akan) l.minOf { sigan(it) } / (1f + KAYMA * (l.size - 1)) else 0f
        fun olc(carpan: Float): List<Satir> = l.map { s ->
            val fs = (if (akan) esit else sigan(s)) * carpan
            p.textSize = fs; p.getTextBounds(s, 0, s.length, r)
            val gen = en(s); val sol = if (akan) r.left.toFloat() else 0f; val u = -r.top * dikey; val d = max(0, r.bottom) * dikey
            p.getTextBounds("H", 0, 1, r); val cap = -r.top * dikey
            Satir(s, fs, gen, max(u, cap * 0.7f), d, cap * when (a.stil) { "bant", "bant_uzun" -> 0.36f; "firca" -> 0.1f; "el", "akan" -> 0.05f; "dev" -> 0.1f; else -> 0.13f }, sol)
        }
        fun boy(o: List<Satir>): Float = o.sumOf { (it.ust + it.alt).toDouble() }.toFloat() + o.drop(1).sumOf { it.bosluk.toDouble() }.toFloat()
        var o = olc(1f); val b0 = boy(o); if (b0 > H * 0.8f) o = olc(H * 0.8f / b0)
        val bh = boy(o); val aci = when (a.stil) { "firca" -> -6f; "el", "bant", "bant_uzun" -> -5f; else -> 0f }
        // uzun bant: merkezi karenin bir kenarına kadar taşınsa da iki ucu dışarıda kalır (yarı en ≥ 1 kare)
        val enGenis = if (uzun) W * 2.4f else if (bant) W * 1.2f else if (akan) { val m = o.maxOf { it.gen }; o.withIndex().maxOf { (i, s) -> s.gen + i * m * KAYMA } } else o.maxOf { it.gen }
        val pay = kisa * 0.05f; val ek = if (bant) o.maxOf { it.bosluk } else 0f
        val rad = abs(aci) * PI.toFloat() / 180f; val ic = bh + ek * 2
        val bw = ceil(enGenis * cos(rad) + ic * sin(rad) + pay * 2).toInt(); val bb = ceil(ic * cos(rad) + enGenis * sin(rad) + pay * 2).toInt()
        val bmp = Bitmap.createBitmap(bw.coerceIn(2, 3000), bb.coerceIn(2, 4000), Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
        c.rotate(aci, bw / 2f, bb / 2f)
        val g = a.golge.coerceIn(0f, 1f); val gr = ((0.75f * g * 255).roundToInt() shl 24)
        fun golge(q: Paint) { if (g > 0.02f) q.setShadowLayer(kisa * 0.022f, 0f, kisa * 0.009f, gr) else q.clearShadowLayer() }
        var y = (bb - bh) / 2f; val mx = bw / 2f
        o.forEachIndexed { i, s ->
            if (i > 0) y += s.bosluk
            val taban = y + s.ust; val renk = (if (i % 2 == 0) a.renk else a.renk2).toInt()
            if (bant) {
                val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = renk }; golge(q)
                c.drawRect(mx - enGenis / 2f, y - s.bosluk * 0.42f, mx + enGenis / 2f, y + s.ust + s.alt + s.bosluk * 0.42f, q)
            }
            p.textSize = s.fs; p.style = Paint.Style.FILL; p.clearShadowLayer()
            when {
                bant -> p.color = if (parlak(renk)) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
                a.stil == "firca" || a.stil == "el" || akan -> { p.color = renk; golge(p) }
                a.stil == "kontur" && i % 2 == 0 -> { p.color = a.renk.toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = max(2f, s.fs * 0.022f); p.strokeJoin = Paint.Join.ROUND }
                else -> { p.color = a.renk.toInt(); golge(p) }
            }
            c.save(); c.translate(if (akan) mx - enGenis / 2f + i * o.maxOf { it.gen } * KAYMA - s.sol else mx - s.gen / 2f, taban); if (dikey != 1f) c.scale(1f, dikey)
            c.drawText(s.s, 0f, 0f, p); c.restore()
            y += s.ust + s.alt
        }
        return ArkaYaziResim(bmp, bmp.width / W / 2f, bmp.height / H / 2f, if (uzun) o.maxOf { it.gen } / W / 2f else bmp.width / W / 2f,
            if (uzun) min(ic + W * sin(rad), H) / H / 2f else bmp.height / H / 2f)
    }
    private fun parlak(r: Int) = ((r shr 16 and 255) * 0.299f + (r shr 8 and 255) * 0.587f + (r and 255) * 0.114f) > 150f
}

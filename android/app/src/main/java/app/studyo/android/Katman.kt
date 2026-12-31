package app.studyo.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.media3.common.OverlaySettings
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Kaynak karedeki (0…1) bir noktanın çıktı karesindeki (piksel) yeri. Presentation'ın sığdır/doldur hesabıyla aynı;
 *  önizlemedeki PlayerView (FIT/ZOOM) de aynı geometriyi kullanır. */
object Geometri {
    /** a: o andaki kadraj/hareket (Yuz.an); verilmezse hareketsiz akıllı kadraj. */
    fun ciktiya(k: Klip, x: Float, y: Float, W: Int, H: Int, a: Yuz.An = Yuz.an(k, W, H, 0f)): Pair<Float, Float> {
        val (dw, dh) = boyut(k, W, H)
        return (W / 2f + a.tx * dw / 2f + (x - 0.5f) * dw * a.s) to (H / 2f - a.ty * dh / 2f + (y - 0.5f) * dh * a.s)
    }

    fun boyut(k: Klip, W: Int, H: Int): Pair<Float, Float> {
        val g = (if (k.gen > 0) k.gen else W).toFloat()
        val h = (if (k.yuk > 0) k.yuk else H).toFloat()
        val s = if (k.doldur) max(W / g, H / h) else min(W / g, H / h)
        return g * s to h * s
    }

    /** Çıktı karesindeki (piksel) noktayı kaynak kareye (0…1) çevirir; kaynak dışındaysa null. */
    fun kaynaga(k: Klip, px: Float, py: Float, W: Int, H: Int, a: Yuz.An = Yuz.an(k, W, H, 0f)): Pair<Float, Float>? {
        val (dw, dh) = boyut(k, W, H)
        val x = (px - W / 2f - a.tx * dw / 2f) / (dw * a.s) + 0.5f
        val y = (py - H / 2f + a.ty * dh / 2f) / (dh * a.s) + 0.5f
        return if (x in 0f..1f && y in 0f..1f) x to y else null
    }
}

/** 4.12: arka plandaki fotoğrafa yapışık nesne — fotoğrafın karesi (kx, ky, kw) ↔ çıktı karesi (x, y, olcek). */
object NesneBag {
    /** O andaki görünüşüyle (an) çıktı karesindeki konum ve ölçek. */
    fun ekranda(n: Nesne, k: Klip, W: Int, H: Int, an: Yuz.An): Nesne {
        val (px, py) = Geometri.ciktiya(k, n.kx, n.ky, W, H, an)
        val (dw, _) = Geometri.boyut(k, W, H)
        return n.copy(x = px / W, y = py / H, olcek = n.kw * dw * an.s / W)
    }
    /** Çıktı karesindeki konum/ölçekten fotoğraf karesine (sınır yok: nesne fotoğrafın dışına da taşabilir). */
    fun kaynaktan(n: Nesne, k: Klip, W: Int, H: Int, an: Yuz.An, x: Float, y: Float, olcek: Float): Nesne {
        val (dw, dh) = Geometri.boyut(k, W, H)
        val kx = (x * W - W / 2f - an.tx * dw / 2f) / (dw * an.s) + 0.5f
        val ky = (y * H - H / 2f + an.ty * dh / 2f) / (dh * an.s) + 0.5f
        return n.copy(kx = kx, ky = ky, kw = (olcek * W / (dw * an.s)).coerceIn(0.01f, 4f), x = x, y = y, olcek = olcek)
    }
    /** 5.83: taban bitmabin çizildiği büyüme payı — takipli resim yaklaşınca büyür; taban en büyük haliyle çizilir ki bulanıklaşmasın. */
    fun payB(n: Nesne): Float = if (!n.takipli || !n.izBuyu) 1f else n.iz.maxOf { it.b }.coerceIn(1f, 2.5f)
    /** s = 1'deki (hareketsiz) bitmap genişliği oranı — taban bitmap bununla bir kez çizilir, hareketle ölçeklenir. */
    fun tabanOlcek(n: Nesne, k: Klip, W: Int, H: Int): Float = n.kw * Geometri.boyut(k, W, H).first / W
}

/** 4.12: fotoğrafa yapışık nesne dışa aktarmada/akıcı önizlemede — klibe aittir (geçişte klip ile birlikte gider), her karede
 *  klibin o anki hareketine (yüz turu, yakınlaşma) göre yer ve ölçek alır. Ölçek %0,5 adımlarla önbelleklenir. */
class BagliNesneBindirme(private val n: Nesne, private val k: Klip, private val taban: Bitmap, private val W: Int, private val H: Int,
                         private val cizelgeBas: Long, private val ofsMs: Long, private val tamMs: Long, private val i: Int) : OlcBindirme() {
    private val saat = Saat(cizelgeBas)
    /** 4.65 KÖK NEDEN (dışa aktarma ölçümü: 8 nesne 372 sn'nin 344 sn'si, kare başına ~128 ms; telefon ısınıyordu): yüz turu/yakınlaşma
     *  ölçeği her karede değiştiği için bitmap her karede yeniden ölçekleniyor (createScaledBitmap, 4K'da birkaç MB) ve GPU'ya yeniden
     *  yükleniyordu. Artık taban bitmap bir kez yüklenir; ölçek getOverlaySettings'te GPU'da uygulanır (ekrandaki sonuç aynı). */
    private val bmp: Bitmap = taban
    private var sonUs = Long.MIN_VALUE; private var an: Yuz.An? = null; private var yerel = 0L
    private val kon: FloatArray? = if (n.isik) Elektrik.kontur(taban, n.id) else null   // 4.37: elektrik ışığı
    private var isikBuf: Bitmap? = null
    private var poz = n; private val payB = NesneBag.payB(n)      // 5.83: takip resminde poz ve büyüme her karede değişir
    private fun hazirla(us: Long) {
        if (us == sonUs) return; sonUs = us
        yerel = saat.yerelMs(us)
        if (n.takipli) poz = IzHesap.poz(n, k.basMs + yerel + ofsMs)
        an = Yuz.an(k, W, H, (yerel + ofsMs).toFloat() / tamMs.coerceAtLeast(1), i, tamMs / 1000f)
    }
    override fun getBitmap(presentationTimeUs: Long): Bitmap { hazirla(presentationTimeUs); return isikliBmp() }
    private var isikUs = Long.MIN_VALUE
    private fun isikliBmp(): Bitmap {
        val k = kon ?: return bmp
        if (isikUs != sonUs) { isikUs = sonUs; isikBuf = Elektrik.kare(bmp, k, (cizelgeBas + yerel) / 1000f, n.isikRenk.toInt(), minOf(W, H) / 1080f, isikBuf) }
        return isikBuf ?: bmp
    }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        hazirla(presentationTimeUs)
        val a = an ?: return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        val (px, py) = Geometri.ciktiya(k, poz.kx, poz.ky, W, H, a)
        return NesneAnim.ayar(Yerlesim(isikliBmp(), px / W * 2f - 1f, 1f - py / H * 2f, 0f, 0f), NesneAnim.an(n, cizelgeBas + yerel), W, H, alfa = if (n.takipli) IzHesap.gorunurluk(n.iz, k.basMs + yerel + ofsMs) else 1f, s = (a.s * poz.kw / n.kw / payB).coerceAtLeast(0.005f))   // 4.39 · 4.65: ölçek GPU'da
    }
}

object Katman {
    /** Takip noktasının klip içi andaki konumu (kaynak karede 0…1); takip o andan önce başlamadıysa null. */
    fun takipKonum(t: Takip, ms: Long): Pair<Float, Float>? {
        if (ms < t.basMs || ms > takipSon(t)) return null
        val n = t.noktalar
        if (n.isEmpty()) return t.basX to t.basY
        if (ms <= n.first().ms) return n.first().x to n.first().y
        if (ms >= n.last().ms) return n.last().x to n.last().y
        var lo = 0; var hi = n.lastIndex
        while (hi - lo > 1) { val m = (lo + hi) / 2; if (n[m].ms <= ms) lo = m else hi = m }
        val a = n[lo]; val b = n[hi]
        val f = if (b.ms == a.ms) 0f else (ms - a.ms).toFloat() / (b.ms - a.ms)
        return (a.x + (b.x - a.x) * f) to (a.y + (b.y - a.y) * f)
    }

    /** Takip yazısının bittiği an (kaynak ms): elle ayarlandıysa o, yoksa izlemenin son noktası. */
    fun takipSon(t: Takip): Long = when {
        t.sonMs >= 0 -> t.sonMs
        t.noktalar.isNotEmpty() -> t.noktalar.last().ms
        else -> Long.MAX_VALUE
    }

    /** 4.94: satır genişliği sınırı — yanlara (sol/sağ, otomatik çizgili) dar, üste geniş. */
    private fun takipEnGen(t: Takip, W: Int): Float = when {
        !t.satirOto -> W * 0.95f
        t.yer == "ust" || t.yer == "elle" || (t.yer == "oto" && (t.stil == "igne" || t.stil == "kutu")) -> W * 0.6f
        else -> W * 0.42f
    }

    /** 4.95: el yazısı tipleri aynı punto ile küçük görünür — gözle eşit boyuta getirir. */
    fun takipBoyCarpani(t: Takip): Float = when (t.yaziTipi) { "kalem" -> 1.3f; "el" -> 1.12f; "defter" -> 1.08f; "manset" -> 1.18f; "akan" -> 1.3f; "akan2" -> 1.25f; "fisilti" -> 1.5f; "alinti" -> 1.15f; else -> 1f }

    /** 4.94: Enter her zaman böler; satirOto açıksa uzun satır kelime sınırından dengeli bölünür. */
    fun takipSatirlar(s: String, p: Paint, enGen: Float, oto: Boolean): List<String> {
        val out = ArrayList<String>()
        for (ham in s.split('\n')) {
            val sat = ham.trim().replace(Regex("\\s+"), " ")
            if (sat.isEmpty()) continue
            if (!oto || p.measureText(sat) <= enGen) { out += sat; continue }
            val kel = sat.split(' ')
            fun bol(g: Float): List<String> {
                val r = ArrayList<String>(); var cur = ""
                for (w in kel) { val d = if (cur.isEmpty()) w else "$cur $w"; if (cur.isEmpty() || p.measureText(d) <= g) cur = d else { r += cur; cur = w } }
                if (cur.isNotEmpty()) r += cur
                return r
            }
            val ilk = bol(enGen); val n = ilk.size
            // dengeli: aynı satır sayısını veren en dar genişlik (son satırda tek kelime kalmasın)
            var g = (p.measureText(sat) / n).coerceAtLeast(kel.maxOf { p.measureText(it) })
            var sonuc = ilk
            while (g < enGen) { val d = bol(g); if (d.size <= n) { sonuc = d; break }; g *= 1.04f }
            out += sonuc
        }
        return out
    }

    private val INCE = setOf("akan", "akan2", "fisilti", "alinti")
    /** 5.79: çizgisiz ve kutusuz yeni Akan — fırça darbeli, yazılarak gelir. */
    private fun akanTakip(t: Takip, W: Int, H: Int): YaziGelis? {
        val boy = t.boyut * min(W, H) * takipBoyCarpani(t); val enGen = takipEnGen(t, W); val p = Paint().apply { typeface = Yazilar.yesteryear; textSize = boy }
        val sat = takipSatirlar(t.metin, p, enGen, t.satirOto) + takipSatirlar(t.alt, p, enGen, t.satirOto)
        return AkanCiz.kur(sat, boy, if (t.satirOto) null else W * 0.92f, t.renk.toInt(), t.cizgiRenk.toInt(), t.darbe, t.yazil, 1f, 0x99000000.toInt(), H * 0.9f)
    }
    fun takipYazisi(t: Takip, W: Int, H: Int): Bitmap? {
        if (t.metin.isBlank()) return null
        val k = min(W, H).toFloat()
        val boy = t.boyut * k * takipBoyCarpani(t)
        val enGen = takipEnGen(t, W)
        val tip = Yazilar.takip(t.yaziTipi)
        val akan = t.yaziTipi in INCE; val sat = when (t.yaziTipi) { "akan", "akan2" -> 0.68f; "fisilti" -> 0.72f; "alinti" -> 0.86f; else -> 1.04f }; val sade = t.kutu || akan   // 5.78: fırça ve ince el yazısında kalın siyah kenar yok, yalnız yumuşak gölge
        // Enter'lar korunur; satirOto kapalıysa StaticLayout yalnız çok uzun satırı (kare kenarında) böler
        return Cizim.bloklar(listOf(
            Blok(t.metin.trim(), boy, t.renk.toInt(), zemin = if (t.kutu) 0xB3000000.toInt() else null, kontur = if (sade) 0f else boy * 0.14f, golge = if (t.kutu) null else 0xAA000000.toInt(), tip = tip, satir = sat),
            Blok(t.alt.trim(), boy * 0.62f, t.renk.toInt(), zemin = if (t.kutu) 0xB3000000.toInt() else null, kalin = false, kontur = if (sade) 0f else boy * 0.1f, tip = tip, satir = sat),
        ), enGen.toInt(), bosluk = 0.1f)
    }

    /** Çizgili takip yazısı: iki yön (sağa / sola açılan) bitmap ve her birinde noktanın piksel yeri.
     *  sabit = kullanıcı yeri seçti (sol/üst/sağ): yalnız [sag] kullanılır. yer: kutulu stilde yerleşim. */
    class TakipGorsel(val sag: Bitmap, val sagX: Float, val sagY: Float, val sol: Bitmap, val solX: Float, val solY: Float, val kutu: Boolean = false,
                      val sabit: Boolean = false, val yer: String = "oto", val ofsX: Float = 0f, val ofsY: Float = 0f, /** 5.79: yazılarak gelen yazı */ val gelis: YaziGelis? = null)

    fun takipGorsel(t: Takip, W: Int, H: Int): TakipGorsel? {
        if (t.metin.isBlank()) return null
        if (t.stil == "kutu" && !t.kutu && t.yaziTipi == "akan2") { val g = akanTakip(t, W, H) ?: return null; return TakipGorsel(g.tam, 0f, 0f, g.tam, 0f, 0f, kutu = true, yer = t.yer, ofsX = t.ofsX, ofsY = t.ofsY, gelis = if (t.yazil) g else null) }
        if (t.stil == "kutu") { val b = takipYazisi(t, W, H) ?: return null; return TakipGorsel(b, 0f, 0f, b, 0f, 0f, kutu = true, yer = t.yer, ofsX = t.ofsX, ofsY = t.ofsY) }
        val yon = when (t.yer) { "sag" -> 1; "sol" -> -1; "ust" -> 0; "elle" -> 2; else -> null }
        if (yon != null) { val (a, ax, ay) = cizgili(t, W, H, yon); return TakipGorsel(a, ax, ay, a, ax, ay, sabit = true, yer = t.yer) }
        if (t.stil == "igne") { val (a, ax, ay) = cizgili(t, W, H, 0); return TakipGorsel(a, ax, ay, a, ax, ay) }
        val (a, ax, ay) = cizgili(t, W, H, 1)
        val (b, bx, by) = cizgili(t, W, H, -1)
        return TakipGorsel(a, ax, ay, b, bx, by)
    }

    /** Otomatik: nokta sağ kenara yakınsa çizgi sola açılır. Bitmap'in nokta pikseli tam takip noktasına oturur. */
    fun takipYerlesimG(g: TakipGorsel, px: Float, py: Float, W: Int, H: Int): Yerlesim {
        if (g.kutu) return takipYerlesim(g.sag, px, py, W, H, g.yer, g.ofsX, g.ofsY)
        // 5.22: kadraj içinde tut (Ahmet'in onayı). Taşma = görselin kare dışına çıkan pikselleri (dört kenar toplamı).
        fun tasma(b: Bitmap, dx: Float, dy: Float): Float { val l = px - dx; val t = py - dy
            return max(0f, -l) + max(0f, l + b.width - W) + max(0f, -t) + max(0f, t + b.height - H) }
        var sol = !g.sabit && px > W * 0.6f
        if (!g.sabit) {   // seçilen yan taşıyorsa ve öbür yan daha az taşıyorsa öbür yana açılır
            val tSag = tasma(g.sag, g.sagX, g.sagY); val tSol = tasma(g.sol, g.solX, g.solY)
            if (sol && tSol > 0f && tSag < tSol) sol = false else if (!sol && tSag > 0f && tSol < tSag) sol = true
        }
        val b = if (sol) g.sol else g.sag; val dx = if (sol) g.solX else g.sagX; val dy = if (sol) g.solY else g.sagY
        // hâlâ taşıyorsa görsel bütünüyle kareye itilir (nokta takip noktasından en fazla taşma kadar ayrılır; yazı kesilmez)
        val l = (px - dx).let { if (b.width >= W) (W - b.width) / 2f else it.coerceIn(0f, (W - b.width).toFloat()) }
        val t = (py - dy).let { if (b.height >= H) (H - b.height) / 2f else it.coerceIn(0f, (H - b.height).toFloat()) }
        return Yerlesim(b, ((l + b.width / 2f) / W) * 2f - 1f, 1f - ((t + b.height / 2f) / H) * 2f, 0f, 0f)
    }

    /** yon: 1 = sağda, -1 = solda, 0 = üstte (dikey iğne). */
    private fun cizgili(t: Takip, W: Int, H: Int, yon: Int): Triple<Bitmap, Float, Float> {
        val k = min(W, H).toFloat()
        val boy = t.boyut * k * takipBoyCarpani(t)
        val tip = Yazilar.takip(t.yaziTipi)
        val baslik = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = t.renk.toInt(); textSize = boy; typeface = tip ?: android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setShadowLayer(boy * 0.12f, 0f, boy * 0.04f, 0x99000000.toInt())
        }
        val altP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = t.renk.toInt(); textSize = boy * 0.6f; typeface = tip ?: android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            setShadowLayer(boy * 0.1f, 0f, boy * 0.03f, 0x99000000.toInt())
        }
        val cr = t.cizgiRenk.toInt()
        val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cr; style = Paint.Style.STROKE; strokeWidth = (k * 0.0035f).coerceAtLeast(2f); strokeCap = Paint.Cap.ROUND
            setShadowLayer(k * 0.004f, 0f, 0f, 0x66000000) }
        val halka = Paint(cizgi).apply { strokeWidth = (k * 0.0028f).coerceAtLeast(1.5f); color = (cr and 0x00FFFFFF) or 0xCC000000.toInt() }
        val nokta = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); setShadowLayer(k * 0.004f, 0f, 0f, 0x88000000.toInt()) }
        val m = k * 0.02f; val R = k * 0.024f; val r0 = k * 0.0065f
        val enGen = takipEnGen(t.copy(yer = when (yon) { 0, 2 -> "ust"; else -> if (t.yer == "oto") "sag" else t.yer }), W)
        val bS = takipSatirlar(t.metin, baslik, enGen, t.satirOto)
        val aS = takipSatirlar(t.alt, altP, enGen, t.satirOto)
        val BA = boy * (when (t.yaziTipi) { "akan", "akan2" -> 0.92f; "fisilti" -> 0.9f; "alinti" -> 1f; else -> 1.1f }); val AA = boy * 0.78f        // satır aralıkları (başlık / alt)
        val metinW = max(bS.maxOfOrNull { baslik.measureText(it) } ?: 0f, aS.maxOfOrNull { altP.measureText(it) } ?: 0f)
        val metinH = (if (bS.isEmpty()) 0f else (bS.size - 1) * BA + boy * 1.05f) + aS.size * AA
        val bosluk = boy * 0.28f            // yazı ile çizgi arası
        /** Alt kenarı (son satır tabanı) y olan yazı bloğunu aşağıdan yukarı çizer. */
        fun blokAlttan(c: Canvas, x: Float, yAlt: Float) {
            var y = yAlt
            for (s in aS.asReversed()) { c.drawText(s, x, y, altP); y -= AA }
            for (s in bS.asReversed()) { c.drawText(s, x, y, baslik); y -= BA }
        }
        return when {
            yon == 2 -> {
                // 4.95: elle taşınan yazı — blok merkezi noktadan (ofsX·W, ofsY·H) uzakta; çizgi noktadan bloğa uzanır.
                // Kaydırma kare pikselinde sabit olduğundan bitmap tek: nokta hareket ettikçe her şey birlikte kayar.
                val ox = t.ofsX * W; val oy = t.ofsY * H
                val bl = ox - metinW / 2f; val br = ox + metinW / 2f; val bt = oy - metinH / 2f; val bb = oy + metinH / 2f
                val minX = min(-R, bl - bosluk) - m; val maxX = max(R, br + bosluk) + m
                val minY = min(-R, bt - bosluk) - m; val maxY = max(R, bb + bosluk) + m
                val bm = Bitmap.createBitmap((maxX - minX).toInt() + 1, (maxY - minY).toInt() + 1, Bitmap.Config.ARGB_8888); val c = Canvas(bm)
                val nx = -minX; val ny = -minY
                c.drawCircle(nx, ny, R, halka); c.drawCircle(nx, ny, r0, nokta)
                // bloğun (bosluk kadar genişletilmiş) noktaya en yakın kenar noktası
                val el = bl - bosluk; val er = br + bosluk; val et = bt - bosluk; val eb = bb + bosluk
                val tx = 0f.coerceIn(el, er); val ty = 0f.coerceIn(et, eb)
                val ic = tx == 0f && ty == 0f
                if (!ic && kotlin.math.hypot(tx, ty) > R * 1.5f) {
                    val yanda = (tx == el || tx == er) && ty > et && ty < eb
                    if (t.stil == "kose") {
                        // dik açı: önce kenara dik olmayan yönde, sonra kenara dik
                        val (kx, ky) = if (yanda) 0f to ty else tx to 0f
                        val ul = kotlin.math.hypot(kx, ky).coerceAtLeast(1f)
                        if (ul > R) c.drawLine(nx + kx / ul * R, ny + ky / ul * R, nx + kx, ny + ky, cizgi)
                        c.drawLine(nx + kx, ny + ky, nx + tx, ny + ty, cizgi)
                    } else {
                        val ul = kotlin.math.hypot(tx, ty)
                        c.drawLine(nx + tx / ul * R, ny + ty / ul * R, nx + tx, ny + ty, cizgi)
                    }
                    // kenar çizgisi: üst/alt kenarda yatay (yazı genişliğinde), yanda dikey kısa çizgi
                    if (yanda) { val cap = min(metinH / 2f, k * 0.05f); c.drawLine(nx + tx, ny + ty - cap, nx + tx, ny + ty + cap, cizgi) }
                    else if (t.stil != "igne") c.drawLine(nx + bl, ny + ty, nx + br, ny + ty, cizgi)
                    else { val cap = min(metinW / 2f, k * 0.06f); c.drawLine(nx + tx - cap, ny + ty, nx + tx + cap, ny + ty, cizgi) }
                }
                baslik.textAlign = Paint.Align.CENTER; altP.textAlign = Paint.Align.CENTER
                blokAlttan(c, nx + ox, ny + bt + boy * 0.95f + (bS.size - 1).coerceAtLeast(0) * BA + aS.size * AA)
                Triple(bm, nx, ny)
            }
            yon == 0 -> {
                val L = k * 0.10f
                val gw = max(metinW, R * 2) + m * 2; val gh = metinH + bosluk + L + R + m * 2
                val bm = Bitmap.createBitmap(gw.toInt() + 1, gh.toInt() + 1, Bitmap.Config.ARGB_8888); val c = Canvas(bm)
                val nx = gw / 2f; val ny = gh - m - R
                c.drawCircle(nx, ny, R, halka); c.drawCircle(nx, ny, r0, nokta)
                val ust = ny - R - L
                c.drawLine(nx, ny - R, nx, ust, cizgi)
                c.drawLine(nx - min(metinW / 2f, k * 0.06f), ust, nx + min(metinW / 2f, k * 0.06f), ust, cizgi)
                baslik.textAlign = Paint.Align.CENTER; altP.textAlign = Paint.Align.CENTER
                // eskiden olduğu gibi: alt satır varsa tabanı ust-bosluk; yoksa başlık tabanı
                blokAlttan(c, nx, ust - bosluk)
                Triple(bm, nx, ny)
            }
            t.stil == "igne" -> {
                // 4.94: yatay iğne — yazı noktanın tam yanında, dikeyde ortalı
                val L = k * 0.08f
                val gw = m + R * 2 + L + bosluk + metinW + m; val gh = max(R * 2, metinH) + m * 2
                val bm = Bitmap.createBitmap(gw.toInt() + 1, gh.toInt() + 1, Bitmap.Config.ARGB_8888); val c = Canvas(bm)
                val nx = if (yon > 0) m + R else gw - m - R; val ny = gh / 2f
                c.drawCircle(nx, ny, R, halka); c.drawCircle(nx, ny, r0, nokta)
                val ex = nx + yon * (R + L)
                c.drawLine(nx + yon * R, ny, ex, ny, cizgi)
                val cap = min(metinH / 2f, k * 0.05f)
                c.drawLine(ex, ny - cap, ex, ny + cap, cizgi)
                val hiza = if (yon > 0) Paint.Align.LEFT else Paint.Align.RIGHT
                baslik.textAlign = hiza; altP.textAlign = hiza
                // blok dikeyde ortalı: üst = ny - metinH/2; ilk başlık tabanı ≈ üst + 0,95·boy
                val ust = ny - metinH / 2f
                val sonTaban = ust + boy * 0.95f + (bS.size - 1).coerceAtLeast(0) * BA + aS.size * AA
                blokAlttan(c, ex + yon * bosluk, sonTaban)
                Triple(bm, nx, ny)
            }
            else -> {
                // cagri: eğik + yatay; kose: dikey + yatay
                val dx = if (t.stil == "kose") 0f else k * 0.10f
                val dy = if (t.stil == "kose") k * 0.12f else k * 0.09f
                val yatay = max(metinW + k * 0.03f, k * 0.18f)
                val gw = R + dx + yatay + m * 2 + R; val gh = R + dy + bosluk + metinH + m * 2
                val bm = Bitmap.createBitmap(gw.toInt() + 1, gh.toInt() + 1, Bitmap.Config.ARGB_8888); val c = Canvas(bm)
                val nx = if (yon > 0) m + R else gw - m - R; val ny = gh - m - R
                c.drawCircle(nx, ny, R, halka); c.drawCircle(nx, ny, r0, nokta)
                // halkanın kenarından çık
                val ux = if (t.stil == "kose") 0f else yon * dx; val uy = -dy
                val ul = kotlin.math.sqrt(ux * ux + uy * uy).coerceAtLeast(1f)
                val sx = nx + ux / ul * R; val sy = ny + uy / ul * R
                val dirX = nx + yon * dx; val dirY = ny - dy
                c.drawLine(sx, sy, dirX, dirY, cizgi)
                val sonX = dirX + yon * yatay
                c.drawLine(dirX, dirY, sonX, dirY, cizgi)
                val hiza = if (yon > 0) Paint.Align.LEFT else Paint.Align.RIGHT
                baslik.textAlign = hiza; altP.textAlign = hiza
                blokAlttan(c, dirX + yon * k * 0.012f, dirY - bosluk)
                Triple(bm, nx, ny)
            }
        }
    }

    /** Kutulu stil. üst/oto: yazının alt ortası noktanın biraz üstünde (noktayı kapatmaz); sol/sağ: noktanın yanında, dikeyde ortalı. */
    fun takipYerlesim(bmp: Bitmap, px: Float, py: Float, W: Int, H: Int, yer: String = "oto", ofsX: Float = 0f, ofsY: Float = 0f): Yerlesim {
        val ara = min(W, H) * 0.03f
        if (yer == "elle") return Yerlesim(bmp, ((px + ofsX * W) / W) * 2f - 1f, 1f - ((py + ofsY * H) / H) * 2f, 0f, 0f)
        if (yer == "sol" || yer == "sag") {
            val cx0 = if (yer == "sol") px - ara - bmp.width / 2f else px + ara + bmp.width / 2f
            val cx = cx0.coerceIn(bmp.width / 2f, (W - bmp.width / 2f).coerceAtLeast(bmp.width / 2f))
            val cy = py.coerceIn(bmp.height / 2f, (H - bmp.height / 2f).coerceAtLeast(bmp.height / 2f))
            return Yerlesim(bmp, (cx / W) * 2f - 1f, 1f - (cy / H) * 2f, 0f, 0f)
        }
        val ust = (py - ara).coerceIn(bmp.height.toFloat(), H.toFloat())
        val cx = px.coerceIn(bmp.width / 2f, W - bmp.width / 2f)
        return Yerlesim(bmp, (cx / W) * 2f - 1f, 1f - (ust / H) * 2f, 0f, -1f)
    }

    fun kareNo(n: Nesne, ms: Long): Int = (((ms - n.basMs).coerceAtLeast(0)) / n.kareMs.coerceAtLeast(1)).toInt().coerceIn(0, (n.kareSayi - 1).coerceAtLeast(0))
    fun kareYolu(n: Nesne, i: Int): String = java.io.File(n.kareDizin, String.format(java.util.Locale.US, "%04d.png", i)).path

    /** Hareketli nesnenin i. karesi, çıktı genişliğinin n.olcek oranında. */
    fun nesneKaresi(n: Nesne, i: Int, W: Int): Bitmap? {
        val k = BitmapFactory.decodeFile(kareYolu(n, i)) ?: return null
        val gen = (n.olcek * W).roundToInt().coerceAtLeast(8)
        val yuk = (k.height * gen.toFloat() / k.width).roundToInt().coerceAtLeast(8)
        return Bitmap.createScaledBitmap(k, gen, yuk, true).also { if (it !== k) k.recycle() }
    }

    /** Nesne PNG'sini çıktı ölçeğinde hazırlar (isteğe bağlı yumuşak gölgeyle). */
    fun nesne(n: Nesne, W: Int, H: Int): Yerlesim? {
        val kaynak = BitmapFactory.decodeFile(n.yol) ?: return null
        val gen = (n.olcek * W).roundToInt().coerceAtLeast(8)
        val yuk = (kaynak.height * gen.toFloat() / kaynak.width).roundToInt().coerceAtLeast(8)
        val olc = Bitmap.createScaledBitmap(kaynak, gen, yuk, true)
        val b = if (!n.golge) olc else {
            val pay = (min(W, H) * 0.025f).roundToInt().coerceAtLeast(2)   // 3.72: Kareden Videoya'daki yumuşak gölge (bulanık 2,5 %, aşağı 1,2 %, %45)
            val o = Bitmap.createBitmap(gen + pay * 2, yuk + pay * 2, Bitmap.Config.ARGB_8888)
            val c = Canvas(o)
            val alfa = olc.extractAlpha()
            c.drawBitmap(alfa, pay.toFloat(), pay * 1.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x73000000; maskFilter = BlurMaskFilter(pay.toFloat(), BlurMaskFilter.Blur.NORMAL) })
            c.drawBitmap(olc, pay.toFloat(), pay.toFloat(), null)
            o
        }
        return Yerlesim(b, n.x * 2f - 1f, 1f - n.y * 2f, 0f, 0f)
    }
}

/** Takip eden yazı bindirmesi (klibin kendi efektlerinde). */
class TakipBindirme(private val k: Klip, private val t: Takip, private val g: Katman.TakipGorsel, private val W: Int, private val H: Int, private val klipBasMs: Long, private val ofsMs: Long = 0L, private val an: (Long) -> Yuz.An) : OlcBindirme() {
    private val saat = Saat(klipBasMs)
    private fun yer(us: Long): Yerlesim? {
        val yerel = saat.yerelMs(us) + ofsMs      // ofsMs: bu parçanın klip içindeki başlangıcı (geçiş öncesi/sonrası parça)
        val p = Katman.takipKonum(t, k.basMs + yerel) ?: return null
        val (px, py) = Geometri.ciktiya(k, p.first, p.second, W, H, an(yerel))
        return Katman.takipYerlesimG(g, px, py, W, H)
    }
    override fun getBitmap(presentationTimeUs: Long): Bitmap { val b = yer(presentationTimeUs)?.bmp ?: return g.sag
        return g.gelis?.kare((k.basMs + saat.yerelMs(presentationTimeUs) + ofsMs - max(k.basMs, t.basMs)).toFloat()) ?: b }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val y = yer(presentationTimeUs) ?: return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        // 5.84: belirginlik, belirme/solma ve nesne ekrandan çıkınca gizlenme
        return y.ayar(StaticOverlaySettings.Builder(), W, H).setAlphaScale(IzHesap.yazi(t, min(Katman.takipSon(t), k.sonMs), k.basMs + saat.yerelMs(presentationTimeUs) + ofsMs)).build()
    }
}

/** Üst üste binen geçiş: birincil (üst) dizide giden klibin kuyruğu var; pencere içinde solar/kayar/büyür, dışında görünmez. */
class GecisBirlestirici(private val turlar: List<String>, private val pencereler: List<LongArray>, private val W: Int, private val H: Int) : androidx.media3.common.VideoCompositorSettings {
    override fun getOutputSize(inputSizes: MutableList<androidx.media3.common.util.Size>): androidx.media3.common.util.Size = androidx.media3.common.util.Size(W, H)
    override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
        if (inputId != 0) return StaticOverlaySettings.Builder().build()
        val ms = presentationTimeUs / 1000
        val j = pencereler.indexOfFirst { ms >= it[0] && ms < it[0] + it[1] }
        if (j < 0) return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        val p = pencereler[j]
        val f = ((ms - p[0]).toFloat() / p[1]).coerceIn(0f, 1f)
        return Gecisler.ustKatman(turlar[j], f).let { a ->
            StaticOverlaySettings.Builder().setAlphaScale(a.alfa).setBackgroundFrameAnchor(a.zx, 0f).setOverlayFrameAnchor(a.kx, 0f).setScale(a.olcek, a.olcek).build()
        }
    }
}

/** Videodan kesilmiş hareketli nesne: o anki kareyi (PNG) yükler; son kareden sonra son karede durur. */
class NesneKareBindirme(private val n: Nesne, private val klipBasMs: Long, private val W: Int, private val H: Int) : OlcBindirme() {
    private val saat = Saat(klipBasMs)
    private val bos: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private var sonIdx = -1
    private var bmp: Bitmap? = null
    // 4.43: elektrik ışığı — kontur her kare için bir kez (n.id#kare), ışık her sunum anında (önizlemeyle aynı Elektrik.ciz)
    private var kon: FloatArray? = null; private var isikBuf: Bitmap? = null; private var cikti: Bitmap? = null; private var sonUs = Long.MIN_VALUE
    private fun hazirla(t: Long): Long {
        val ms = klipBasMs + saat.yerelMs(t)
        val idx = Katman.kareNo(n, ms)
        if (idx != sonIdx) {
            sonIdx = idx
            bmp = Katman.nesneKaresi(n, idx, W)
            kon = if (n.isik) bmp?.let { Elektrik.kontur(it, n.id + "#" + idx) } else null
        }
        if (t != sonUs) {
            sonUs = t
            val b = bmp; val k = kon
            cikti = if (b != null && k != null) Elektrik.kare(b, k, ms / 1000f, n.isikRenk.toInt(), minOf(W, H) / 1080f, isikBuf).also { isikBuf = it } else b
        }
        return ms
    }
    override fun getBitmap(presentationTimeUs: Long): Bitmap { hazirla(presentationTimeUs); return cikti ?: bos }
    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val ms = hazirla(presentationTimeUs)
        val an = NesneAnim.an(n, ms, 200)   // 4.39: hareketli nesnede de giriş/çıkış/bekleme
        if (bmp == null || an.alfa <= 0f) return StaticOverlaySettings.Builder().setAlphaScale(0f).build()
        return StaticOverlaySettings.Builder().setBackgroundFrameAnchor((n.x * 2f - 1f).coerceIn(-1f, 1f), (1f - n.y * 2f - an.dy * 2f).coerceIn(-1f, 1f)).setOverlayFrameAnchor(0f, 0f)
            .setScale(an.olcek, an.olcek).setRotationDegrees(-an.aci).setAlphaScale(an.alfa).build()
    }
}


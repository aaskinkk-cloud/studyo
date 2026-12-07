package app.studyo.android

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** 4.85: FRAGMAN — "Bu videoda izleyecekleriniz"in görüntülü hâli (Ahmet'in tarifi): videodaki en çarpıcı anlardan kısa kesitler,
 *  hızlı kurgu, YAZISIZ. Giriş başlığından hemen sonra gerçek klipler olarak zaman çizelgesine girer (klip.fragman = true), böylece
 *  önizleme, dışa aktarma, geçişler, süre ve müzik hesapları kendiliğinden doğru çalışır.
 *
 *  Çarpıcılık puanı (cihazda, ücretsiz, model yok):
 *   - netlik   : küçültülmüş karede Laplace büyüklüğü ortalaması (bulanık / sarsıntılı kare düşük)
 *   - renk     : Hasler–Süsstrunk renk canlılığı (gri, soluk kare düşük)
 *   - hareket  : videoda komşu örnek kareler arasındaki fark (durağan çekim düşük; fotoğrafta yok)
 *   - parlaklık: çok karanlık / patlamış kare cezalı (çarpan 0,25…1)
 *   - yüz      : fotoğrafta yüz bulunmuşsa artı
 *  Her ölçü bütün adaylar içinde 90. yüzdeliğe göre ölçeklenir (tek uç değer ötekileri ezmesin). */
object FragmanSecici {
    /** Kesit uzunluğu (ms) — 15 sn'de 8 kesit; gerçek uzunluk geçiş örtüşmesine göre yeniden ayarlanır. */
    const val KESIT_MS = 1900L
    private const val BOY = 96

    class Kare(val netlik: Float, val renk: Float, val parlak: Float, val gri: FloatArray, val w: Int = 0)
    /** ham: netlik, renk, hareket, parlaklık çarpanı, yüz (0/1) */
    class Aday(val ix: Int, val klip: Klip, val basMs: Long, val ham: FloatArray) { var puan = 0f }

    private fun yazilim(b: Bitmap): Bitmap =
        if (Build.VERSION.SDK_INT >= 26 && b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b

    fun olc(b0: Bitmap): Kare {
        val b = yazilim(b0); val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val g = FloatArray(w * h)
        var srg = 0.0; var syb = 0.0; var srg2 = 0.0; var syb2 = 0.0; var sg = 0.0
        for (i in px.indices) {
            val c = px[i]; val r = (c shr 16 and 255) / 255f; val gg = (c shr 8 and 255) / 255f; val bb = (c and 255) / 255f
            val y = 0.299f * r + 0.587f * gg + 0.114f * bb; g[i] = y; sg += y
            val rg = r - gg; val yb = 0.5f * (r + gg) - bb
            srg += rg; syb += yb; srg2 += rg * rg; syb2 += yb * yb
        }
        val n = max(1, px.size).toDouble(); val mrg = srg / n; val myb = syb / n
        val renk = (sqrt(max(0.0, srg2 / n - mrg * mrg) + max(0.0, syb2 / n - myb * myb)) + 0.3 * sqrt(mrg * mrg + myb * myb)).toFloat()
        var lap = 0.0; var m = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x; lap += abs(4 * g[i] - g[i - 1] - g[i + 1] - g[i - w] - g[i + w]); m++
        }
        val ort = (sg / n).toFloat()
        return Kare((lap / max(1, m)).toFloat(), renk, (1f - abs(ort - 0.5f) * 1.4f).coerceIn(0.25f, 1f), g, w)
    }

    private fun fark(a: Kare, b: Kare): Float {
        if (a.gri.size != b.gri.size || a.gri.isEmpty()) return 0f
        var s = 0.0; for (i in a.gri.indices) s += abs(a.gri[i] - b.gri[i])
        return (s / a.gri.size).toFloat()
    }

    /** iki kare arasındaki genel kayma (kamera hareketi), küçük karenin pikseli cinsinden: ±4 piksel içinde en iyi örtüşen kaydırma. */
    private fun kayma(a: Kare, b: Kare): Pair<Float, Float> {
        val w = a.w; if (w <= 12 || a.gri.size != b.gri.size) return 0f to 0f
        val h = a.gri.size / w; if (h <= 12) return 0f to 0f
        val R = 4; var enIyi = Double.MAX_VALUE; var bx = 0; var by = 0
        for (dy in -R..R) for (dx in -R..R) {
            var s = 0.0; var y = R
            while (y < h - R) { var x = R; val o = y * w; val o2 = (y + dy) * w + dx
                while (x < w - R) { s += abs(a.gri[o + x] - b.gri[o2 + x]); x += 2 }
                y += 2 }
            if (s < enIyi) { enIyi = s; bx = dx; by = dy }
        }
        return bx.toFloat() to by.toFloat()
    }

    private fun kareAl(r: MediaMetadataRetriever, ms: Long, tam: Boolean = false): Bitmap? = try {
        val sec = if (tam) MediaMetadataRetriever.OPTION_CLOSEST else MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        if (Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(ms * 1000, sec, BOY, BOY)
        else r.getFrameAtTime(ms * 1000, sec)?.let { b ->
            val s = BOY.toFloat() / max(b.width, b.height); Bitmap.createScaledBitmap(b, max(1, (b.width * s).toInt()), max(1, (b.height * s).toInt()), true) }
    } catch (e: Exception) { null }

    /** Bütün kaynak kliplerden aday kesitler (fragman kesitleri ve "Alma" denenler hariç). ilerleme: 0…1 */
    suspend fun adaylar(ctx: Context, p: Proje, ilerleme: (Float) -> Unit): List<Aday> = withContext(Dispatchers.IO) {
        val l = ArrayList<Aday>()
        val kaynak = p.klipler.withIndex().filter { !it.value.fragman && it.value.fragmanSecim >= 0 }
        for ((sira, iv) in kaynak.withIndex()) {
            val (ix, k) = iv
            ilerleme(sira.toFloat() / max(1, kaynak.size))
            try {
                if (k.foto) {
                    val b = Medya.kucukResim(ctx, k, 128) ?: continue
                    val q = olc(b)
                    l += Aday(ix, k, 0L, floatArrayOf(q.netlik, q.renk, 0f, q.parlak, if (k.yuzB > 0f) 1f else 0f))
                } else {
                    val dur = k.sonMs - k.basMs
                    if (dur < 700) continue
                    val r = MediaMetadataRetriever()
                    try {
                        r.setDataSource(ctx, Uri.parse(k.uri))
                        val adet = (dur / 3000).toInt().coerceIn(2, 30)   // 4.91: uzun videoda daha sık örnek (önce en çok 10)
                        val kareler = ArrayList<Pair<Long, Kare>>()
                        for (j in 0 until adet) {
                            val t = k.basMs + dur * (2 * j + 1) / (2 * adet)
                            val b = kareAl(r, t) ?: continue
                            kareler += t to olc(b)
                        }
                        if (kareler.isEmpty()) continue
                        val L = min(KESIT_MS, dur)
                        for (i in kareler.indices) {
                            val (t, q) = kareler[i]
                            val once = if (i > 0) fark(kareler[i - 1].second, q) else -1f
                            val sonra = if (i < kareler.size - 1) fark(q, kareler[i + 1].second) else -1f
                            val har = listOf(once, sonra).filter { it >= 0f }.let { if (it.isEmpty()) 0f else it.average().toFloat() }
                            val bas = (t - L / 2).coerceIn(k.basMs, max(k.basMs, k.sonMs - L))
                            l += Aday(ix, k, bas, floatArrayOf(q.netlik, q.renk, har, q.parlak, 0f))
                        }
                    } finally { try { r.release() } catch (_: Exception) {} }
                }
            } catch (e: Exception) { Kayit.hata("fragman ölçüm", e) }
        }
        puanla(l)
        titremeCezasi(ctx, l, ilerleme)
        ilerleme(1f)
        l
    }

    /** 4.91 KÖK NEDEN ("fragmandaki videolar titreyerek geçiyor"): hareket puanı yalnız uzak örnek kareler arasındaki farka bakıyordu;
     *  elde çekilmiş sarsıntılı bölüm de "hareketli" sayılıp seçiliyordu. Artık en iyi video adaylarında kesit penceresinden 4 gerçek kare
     *  (anahtar kare değil) alınır; ardışık karelerin genel kayması bulunur. Kayma kare kare yön/hız değiştiriyorsa (el titremesi) puan
     *  düşer; düzgün kaydırma (pan) cezalanmaz, çok hızlı savrulma az cezalanır. */
    private fun titremeCezasi(ctx: Context, l: List<Aday>, ilerleme: (Float) -> Unit) {
        val vid = l.filter { !it.klip.foto }.sortedByDescending { it.puan }.take(36)
        if (vid.isEmpty()) return
        var say = 0
        for ((uri, grup) in vid.groupBy { it.klip.uri }) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(ctx, Uri.parse(uri))
                for (a in grup) {
                    ilerleme(0.85f + 0.15f * say++ / vid.size)
                    val k = a.klip; val L = min(KESIT_MS, k.sonMs - k.basMs); val c = a.basMs + L / 2
                    val kr = listOf(-600L, -200L, 200L, 600L).mapNotNull { o -> kareAl(r, (c + o).coerceIn(k.basMs, k.sonMs), true)?.let { olc(it) } }
                    if (kr.size < 3) continue
                    val s = (0 until kr.size - 1).map { kayma(kr[it], kr[it + 1]) }
                    var deg = 0f; for (i in 0 until s.size - 1) deg += abs(s[i + 1].first - s[i].first) + abs(s[i + 1].second - s[i].second)
                    deg /= max(1, s.size - 1)
                    val ort = s.map { abs(it.first) + abs(it.second) }.average().toFloat()
                    val titreme = deg + 0.25f * ort
                    a.puan *= (1f - titreme / 5f).coerceIn(0.35f, 1f)
                }
            } catch (e: Exception) { Kayit.hata("fragman titreme", e) } finally { try { r.release() } catch (_: Exception) {} }
        }
    }

    private fun p90(v: List<Float>): Float {
        if (v.isEmpty()) return 1f
        val s = v.sorted(); return max(1e-6f, s[((s.size - 1) * 0.9f).toInt()])
    }

    fun puanla(l: List<Aday>) {
        if (l.isEmpty()) return
        val nN = p90(l.map { it.ham[0] }); val nR = p90(l.map { it.ham[1] }); val nH = p90(l.filter { !it.klip.foto }.map { it.ham[2] })
        for (a in l) {
            val n = (a.ham[0] / nN).coerceIn(0f, 1.5f); val r = (a.ham[1] / nR).coerceIn(0f, 1.5f); val h = (a.ham[2] / nH).coerceIn(0f, 1.5f)
            val taban = if (a.klip.foto) 0.55f * n + 0.45f * r else 0.40f * n + 0.30f * r + 0.30f * h
            a.puan = taban * a.ham[3] + 0.15f * a.ham[4]
        }
    }

    /** n kesit seçer: önce "Al" denen klipler, sonra en yüksek puanlılar — klip başına bir kesit; yetmezse uzun videolardan ikinci kesit
     *  (ilkinden en az iki kesit uzakta). Sonuç videodaki sıraya dizilir. */
    fun sec(a: List<Aday>, n: Int, kesit: Long = KESIT_MS): List<Aday> {
        if (a.isEmpty() || n <= 0) return emptyList()
        val enIyi = a.groupBy { it.ix }.mapValues { e -> e.value.maxByOrNull { it.puan }!! }.values
        val secim = ArrayList<Aday>()
        enIyi.filter { it.klip.fragmanSecim == 1 }.sortedByDescending { it.puan }.take(n).forEach { secim += it }
        for (x in enIyi.filter { it.klip.fragmanSecim != 1 }.sortedByDescending { it.puan }) { if (secim.size >= n) break; secim += x }
        if (secim.size < n) for (x in a.filter { !it.klip.foto }.sortedByDescending { it.puan }) {
            if (secim.size >= n) break
            if (secim.none { it.ix == x.ix && abs(it.basMs - x.basMs) < kesit * 2 }) secim += x
        }
        return secim.sortedWith(compareBy<Aday>({ it.ix }, { it.basMs }))
    }

    /** Seçilen adaydan fragman klibi: video → sessiz kısa kesit; fotoğraf → kısa süre, yavaş yakınlaşma. Yazı yok; aralarda erime geçişi.
     *  Yüz turu ve kadraj yolu kapatılır (1–2 sn'ye sıkışmasın); yüz gizleme (mahremiyet) ve renk/filtre korunur. */
    /** 4.88: önizleme ve dışa aktarma kompozisyonu kurulurken fragman kesitlerine canlı renk + hafif vinyet eklenir (kayıtlı klibe
     *  dokunulmaz; ayar kapatılınca iz kalmaz). Klibin kendi renk ayarı/filtresi korunur, üstüne eklenir; kendi efekti varsa vinyet eklenmez. */
    fun renklendir(p: Proje): Proje {
        val f = p.fragman
        val (cn, kt) = when (f.canli) { "hafif" -> 0.25f to 0.06f; "orta" -> 0.45f to 0.10f; else -> 0f to 0f }
        if ((cn == 0f && !f.vinyet) || (!f.tumune && p.klipler.none { it.fragman })) return p
        return p.copy(klipler = p.klipler.map { k ->
            if (!k.fragman && !f.tumune) k else {   // 4.92: "tüm fotoğraf ve videolara da" açıksa her klibe
                var y = k
                if (cn > 0f) { val r = k.renk ?: RenkAyar(); y = y.copy(renk = r.copy(canlilik = r.canlilik + cn, kontrast = r.kontrast + kt)) }
                if (f.vinyet && (k.efekt == "yok" || k.efektGuc <= 0.001f)) y = y.copy(efekt = "vinyet", efektGuc = 0.35f)
                y
            }
        })
    }

    /** 4.92 KÖK NEDEN ("kesitlerin sonuna doğru duraksayıp devam ediyor", ▶ önizleme): her video kesitinin kendi öğesi, geçişten sonra
     *  kaynakta basMs + geçiş süresinden başlar. O an anahtar kare değilse çözücü önceki anahtar kareden başlayıp aradakileri atmak
     *  zorunda — oynatırken kısa duraksama. Kesit penceresi (süresi aynı kalarak) en yakın anahtar kareye kaydırılır: öğe tam anahtar
     *  karede başlar. En çok ±1,2 sn kayar; zaman çizelgesi değişmez. */
    suspend fun anahtaraHizala(ctx: Context, p: Proje): Proje = withContext(Dispatchers.IO) {
        val exler = HashMap<String, MediaExtractor?>()
        fun ex(uri: String): MediaExtractor? = exler.getOrPut(uri) {
            runCatching { MediaExtractor().apply {
                setDataSource(ctx, Uri.parse(uri), null)
                val v = (0 until trackCount).firstOrNull { getTrackFormat(it).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true }
                if (v == null) { release(); throw IllegalStateException("video izi yok") }
                selectTrack(v)
            } }.getOrNull()
        }
        fun anahtar(e: MediaExtractor, ms: Long, kip: Int): Long? { e.seekTo(ms * 1000, kip); val t = e.sampleTime; return if (t >= 0) t / 1000 else null }
        try {
            p.copy(klipler = p.klipler.mapIndexed { i, k ->
                if (!k.fragman || k.foto) return@mapIndexed k
                val e = ex(k.uri) ?: return@mapIndexed k
                val tIn = if (i > 0) p.ortusme(i - 1) else 0L
                val s = k.basMs + tIn; val L = k.sonMs - k.basMs
                val ust = if (k.kaynakSureMs > 0) k.kaynakSureMs else Long.MAX_VALUE
                val aday = listOfNotNull(anahtar(e, s, MediaExtractor.SEEK_TO_PREVIOUS_SYNC), anahtar(e, s, MediaExtractor.SEEK_TO_NEXT_SYNC))
                    .map { it - s }.filter { d -> abs(d) <= 1200 && k.basMs + d >= 0 && k.sonMs + d <= ust }
                val d = aday.minByOrNull { abs(it) } ?: return@mapIndexed k
                if (d == 0L) k else k.copy(basMs = k.basMs + d, sonMs = k.basMs + d + L)
            })
        } finally { exler.values.forEach { runCatching { it?.release() } } }
    }

    fun kesit(a: Aday, L: Long, fotoL: Long = L): Klip {
        val k = a.klip
        val ortak = k.copy(id = yeniId(), yazi = null, gecis = "erime", fragman = true, fragmanKaynak = k.id, fragmanSecim = 0, fragmanBolum = "",
            yuzTur = null, yol = emptyList(), ad = "Fragman · " + k.ad.ifBlank { if (k.foto) "fotoğraf" else "video" })
        return if (k.foto) ortak.copy(fotoSureMs = fotoL, kenBurns = true)
        else { val bas = a.basMs.coerceIn(k.basMs, max(k.basMs, k.sonMs - L)); ortak.copy(basMs = bas, sonMs = min(k.sonMs, bas + L), sessiz = true) }
    }
}

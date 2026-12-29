package app.studyo.android

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

/**
 * 3.81: Google Fotoğraflar paylaşılan albüm bağlantısından fotoğrafları (ve videoları) almak — ücretsiz, hesap/anahtar gerekmez.
 * Bağlantı (photos.app.goo.gl/… ya da photos.google.com/share/…) "bağlantıya sahip olan herkes" ile paylaşılmış olmalı.
 * Albüm sayfasının içindeki görsel adresleri (lh3.googleusercontent.com/pw/…) okunur; her biri özgün boyutunda (=d) indirilir.
 * Google'ın resmî bir arayüzü değildir: Google sayfa yapısını değiştirirse çalışmayabilir (o zaman Google Fotoğraflar'dan
 * fotoğrafları seçip Paylaş › Stüdyo yolu her zaman çalışır).
 */
object AlbumIndir {
    /** Paylaşılan metinden gelen albüm isteği (Ana ekran ↔ editör). */
    val istek = MutableStateFlow<String?>(null)

    // 5.73: Flickr albümü — flic.kr/s/… kısa bağlantısı ya da flickr.com/photos/<ad>/albums/<no>
    private val LINK = Regex("""https?://(?:(?:photos\.app\.goo\.gl|photos\.google\.com|goo\.gl/photos|flic\.kr/s)/\S+|(?:www\.|m\.)?flickr\.com/photos/[^/\s]+/(?:sets|albums)/\d+\S*)""")
    fun flickrMi(link: String) = link.contains("flic.kr/") || link.contains("flickr.com/")
    private const val MASAUSTU = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
    private val GORSEL = Regex(""""(https://lh3\.googleusercontent\.com/pw/[A-Za-z0-9_\-]+)",(\d+),(\d+)""")
    private const val TARAYICI = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    fun bagla(metin: String?): String? = metin?.let { LINK.find(it)?.value?.trimEnd('.', ',', ')', '"') }
    /** 3.96: metindeki bütün albüm bağlantıları (sırayla, tekrarsız). */
    fun baglar(metin: String?): List<String> = metin?.let { m -> LINK.findAll(m).map { it.value.trimEnd('.', ',', ')', '"') }.distinct().toList() } ?: emptyList()

    private fun ac(adres: String, kimlik: String = TARAYICI): HttpURLConnection {
        var u = adres
        repeat(6) {          // yönlendirmeleri elle izle (goo.gl → photos.google.com)
            val c = URL(u).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            if (kimlik == MASAUSTU) { c.connectTimeout = 8_000; c.readTimeout = 12_000 }   // Flickr: küçük dosyalar; takılan istek uzun beklenmez, yinelenir
            else { c.connectTimeout = 15_000; c.readTimeout = 30_000 }
            c.setRequestProperty("User-Agent", kimlik); c.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9")
            val kod = c.responseCode
            if (kod in 300..399) { val y = c.getHeaderField("Location"); c.disconnect(); if (y.isNullOrEmpty()) throw Exception("yönlendirme boş"); u = URL(URL(u), y).toString() }
            else return c
        }
        throw Exception("çok fazla yönlendirme")
    }

    /** 5.75: gövdeyi dosyaya yazar. Başarıda bağlantı kapatılmaz, sıradaki istek aynı bağlantıyı kullanır (her fotoğrafta yeni TLS el
     *  sıkışması kopmaları artırıyordu); hatada kapatılır ve yarım dosya silinir. Sunucu meşgulse (429, 5xx) ağ hatası sayılır. */
    private fun mesgulse(c: HttpURLConnection) { val k = c.responseCode; if (k == 429 || k >= 500) { c.disconnect(); throw java.io.IOException("sunucu yanıtı $k") } }
    private fun govdeyi(c: HttpURLConnection, gecici: File, hedef: File) {
        try {
            c.inputStream.use { g -> gecici.outputStream().use { g.copyTo(it, 256 * 1024) } }
            val beklenen = c.contentLengthLong
            if (gecici.length() <= 0 || beklenen > 0 && gecici.length() != beklenen) throw java.io.IOException("eksik indi")
        } catch (e: java.io.IOException) { c.disconnect(); gecici.delete(); throw e }
        if (!gecici.renameTo(hedef)) { gecici.delete(); throw java.io.IOException("dosya yazılamadı") }
    }

    /** @return indirilen dosyaların adresleri ve (varsa) hata metni. ilerleme(sıra, toplam). */
    suspend fun indir(ctx: Context, link: String, ilerleme: (Int, Int) -> Unit): Pair<List<Uri>, String?> = withContext(Dispatchers.IO) {
        if (flickrMi(link)) return@withContext flickr(ctx, link, ilerleme)
        val kopma = AtomicInteger(); var yanit = 200
        val html = try { YenidenDene.yap(koptu = { kopma.incrementAndGet() }) {
            val c = ac(link); mesgulse(c)
            try { if (c.responseCode != 200) { yanit = c.responseCode; "" } else c.inputStream.bufferedReader().readText() }
            finally { c.disconnect() }
        } } catch (e: java.util.concurrent.CancellationException) { throw e } catch (e: Exception) { Kayit.hata("albüm sayfası", e); return@withContext emptyList<Uri>() to "Albüm açılamadı: internet bağlantısını kontrol et." }
        if (yanit != 200) return@withContext emptyList<Uri>() to "Albüm açılamadı (kod $yanit)."
        val adresler = GORSEL.findAll(html).map { it.groupValues[1] }.distinct().toList()
        Kayit.yaz("Google Fotoğraflar albümü: ${adresler.size} öğe (${html.length} bayt sayfa)")
        if (adresler.isEmpty()) return@withContext emptyList<Uri>() to "Albümde fotoğraf bulunamadı. Bağlantı paylaşımı açık mı? (Google Fotoğraflar › albüm › Paylaş › Bağlantı oluştur)"
        val dizin = File(ctx.filesDir, "albumler/" + (link.hashCode().toLong() and 0xffffffffL).toString(16)).apply { mkdirs() }
        val biten = AtomicInteger(); ilerleme(0, adresler.size)
        val gelen = YenidenDene.kosut(adresler, 3) { i, a ->   // 5.76: üçü birden (özgün dosyalar ve videolar büyük)
            ensureActive()
            var son: Uri? = null
            run {
            val hazir = dizin.listFiles()?.firstOrNull { it.nameWithoutExtension == "%03d".format(i + 1) && it.length() > 0 }
            if (hazir != null) { son = Uri.fromFile(hazir); return@run }
            try {
                // 4.36 KÖK NEDEN ("albümdeki video fotoğraf olarak geliyor"): =d video öğesinde videonun kapak resmini verir. Önce =dv
                // (video dosyası) denenir; video gelirse o indirilir, değilse =d (fotoğrafın özgün dosyası).
                // 5.75: =dv isteği koparsa video, kapak resmi sanılıyordu → önce yeniden denenir
                val cv = try { YenidenDene.yap(4, koptu = { kopma.incrementAndGet() }) { ac("$a=dv").also { mesgulse(it) } } } catch (e: java.io.IOException) { null }
                val videoMu = cv != null && runCatching { cv.responseCode == 200 && (cv.contentType ?: "").startsWith("video/") }.getOrDefault(false)
                if (!videoMu) runCatching { cv?.disconnect() }
                var ilk = if (videoMu) cv else null
                val f = YenidenDene.yap(koptu = { kopma.incrementAndGet() }) {
                    val c = ilk ?: ac(if (videoMu) "$a=dv" else "$a=d"); ilk = null          // =d: özgün dosya (çekim tarihi bilgisiyle)
                    mesgulse(c)
                    val tur = c.contentType ?: ""
                    val uz = when {
                        tur.startsWith("video/") -> ".mp4"
                        tur.contains("png") -> ".png"
                        tur.contains("webp") -> ".webp"
                        tur.contains("heic") || tur.contains("heif") -> ".heic"
                        tur.startsWith("image/") -> ".jpg"
                        else -> null
                    }
                    if (c.responseCode != 200 || uz == null) { c.disconnect(); null }
                    else File(dizin, "%03d$uz".format(i + 1)).also { govdeyi(c, File(dizin, "%03d.yarim".format(i + 1)), it) }
                }
                if (f != null) son = Uri.fromFile(f)
            } catch (e: java.util.concurrent.CancellationException) { throw e } catch (e: Exception) { Kayit.hata("albüm öğesi ${i + 1}", e) }
            }
            ilerleme(biten.incrementAndGet(), adresler.size); son
        }
        val sonuc = gelen.filterNotNull(); val hata = gelen.size - sonuc.size
        if (kopma.get() > 0) Kayit.yaz("Albüm: bağlantı ${kopma.get()} kez koptu, yeniden denendi; inemeyen $hata")
        sonuc to (if (hata > 0) "$hata öğe indirilemedi. Aynı bağlantıyı yeniden eklersen inenler hazır gelir, eksikler denenir." else null)
    }

    /** 5.73 (Ahmet: "direkt linkten çeksek, Google Photos mantığı"): herkese açık Flickr albümü. Flickr'ın girişsiz ziyaretçiye verdiği en büyük boyut alınır. */
    private suspend fun flickr(ctx: Context, link: String, ilerleme: (Int, Int) -> Unit): Pair<List<Uri>, String?> {
        val is_ = currentCoroutineContext(); val kopma = AtomicInteger()
        suspend fun sayfa(adres: String): Pair<Int, String> = YenidenDene.yap(koptu = { kopma.incrementAndGet() }) { val c = ac(adres, MASAUSTU); mesgulse(c)
            try { c.responseCode.let { k -> k to if (k == 200) c.inputStream.bufferedReader().readText() else "" } } finally { c.disconnect() } }
        val (kul, no) = FlickrOku.album(link) ?: try { YenidenDene.yap(koptu = { kopma.incrementAndGet() }) { val c = ac(link, MASAUSTU); mesgulse(c); try { FlickrOku.album(c.url.toString()) } finally { c.disconnect() } } }
            catch (e: java.util.concurrent.CancellationException) { throw e } catch (e: Exception) { Kayit.hata("flickr bağlantısı", e); return emptyList<Uri>() to "Albüm açılamadı: internet bağlantısını kontrol et." }
            ?: return emptyList<Uri>() to "Bu bir Flickr albüm bağlantısı değil. Flickr'da albümü aç › Paylaş › bağlantıyı kopyala."
        var kod = 0
        val s = FlickrOku.listele(kul, no) { a -> is_.ensureActive()
            try { val (k, h) = sayfa(a); if (kod == 0 || k != 200) kod = k; h.ifEmpty { null } } catch (e: java.io.IOException) { Kayit.hata("flickr sayfası", e); null } }
        Kayit.yaz("Flickr albümü $no: ${s?.sira?.size ?: 0} / ${s?.toplam ?: 0} fotoğraf (yanıt $kod)")
        if (s == null || s.sira.isEmpty()) return emptyList<Uri>() to when (kod) {
            0 -> "Albüm açılamadı: internet bağlantısını kontrol et."
            403, 404 -> "Albüm açılamadı. Flickr'da herkese açık (Public) olmalı."
            429 -> "Flickr çok sık istek nedeniyle beklemeye aldı. Birkaç dakika sonra yeniden dene."
            else -> "Albümde fotoğraf okunamadı. Flickr'dan ZIP indirip buradan seçebilirsin." }
        // albüm sayfasında büyük boyut yazmıyorsa ilk fotoğrafın kendi sayfasına bakılır; orada varsa her fotoğrafta sorulur
        suspend fun fotoSayfasi(id: String): List<FlickrOku.Gorsel> = try { FlickrOku.gorseller(FlickrOku.duz(sayfa("https://www.flickr.com/photos/$kul/$id/").second))[id] } catch (e: java.io.IOException) { null } ?: emptyList()
        val tekTek = s.sira.none { id -> s.gorsel[id]!!.any { FlickrOku.buyukMu(it.ek) } } && fotoSayfasi(s.sira[0]).any { FlickrOku.buyukMu(it.ek) }
        val dizin = File(ctx.filesDir, "albumler/flickr_$no").apply { mkdirs() }
        val biten = AtomicInteger(); ilerleme(0, s.sira.size); val bas = System.currentTimeMillis()
        val gelen = YenidenDene.kosut(s.sira, 6) { _, id ->   // 5.76 (Ahmet: "çok yavaş alıyor"): tek tek değil, altısı birden; sıra korunur
            is_.ensureActive()
            val adaylar = FlickrOku.adaylar(s.gorsel[id]!! + if (tekTek) fotoSayfasi(id) else emptyList())
            // 5.75 KÖK NEDEN ("38 fotoğrafın 18'i küçük geldi"): bağlantı kopunca sıradaki KÜÇÜK boyuta geçiliyordu. Küçük boyuta yalnız sunucu
            // "bu boyut yok" derse geçilir; ağ hatasında aynı boyut yeniden denenir.
            var f: File? = null
            try {
                for (g in adaylar) {
                    val hedef = File(dizin, "${id}_${g.ek.ifEmpty { "500" }}." + g.adres.substringAfterLast('.'))
                    if (hedef.length() > 0) { f = hedef; break }
                    val indi = YenidenDene.yap(koptu = { kopma.incrementAndGet() }) {
                        is_.ensureActive()
                        val c = ac(g.adres, MASAUSTU); mesgulse(c)
                        if (c.responseCode == 200 && (c.contentType ?: "").startsWith("image/") && !c.url.toString().contains("unavailable")) { govdeyi(c, File(dizin, "$id.yarim"), hedef); true }
                        else { c.disconnect(); false }
                    }
                    if (indi) { f = hedef; break }
                }
            } catch (e: java.io.IOException) { Kayit.hata("flickr fotoğrafı $id", e) }
            ilerleme(biten.incrementAndGet(), s.sira.size); f
        }
        val sonuc = gelen.filterNotNull().map { Uri.fromFile(it) }; val hata = gelen.size - sonuc.size
        Kayit.yaz("Flickr: ${sonuc.size} fotoğraf ${(System.currentTimeMillis() - bas) / 1000} sn'de")
        val not = listOfNotNull(
            if (s.sira.size < s.toplam) "albümde ${s.toplam} fotoğraf yazıyor, ${s.sira.size} tanesi okunabildi" else null,
            if (hata > 0) "$hata fotoğraf indirilemedi; aynı bağlantıyı yeniden eklersen inenler hazır gelir, eksikler denenir" else null)
        if (kopma.get() > 0) Kayit.yaz("Flickr: bağlantı ${kopma.get()} kez koptu, yeniden denendi; inemeyen $hata")
        return sonuc to not.joinToString(" · ").ifEmpty { null }
    }
}

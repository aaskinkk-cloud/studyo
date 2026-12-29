package app.studyo.android

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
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

    private val LINK = Regex("""https?://(photos\.app\.goo\.gl|photos\.google\.com|goo\.gl/photos)/\S+""")
    private val GORSEL = Regex(""""(https://lh3\.googleusercontent\.com/pw/[A-Za-z0-9_\-]+)",(\d+),(\d+)""")
    private const val TARAYICI = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    fun bagla(metin: String?): String? = metin?.let { LINK.find(it)?.value?.trimEnd('.', ',', ')', '"') }
    /** 3.96: metindeki bütün albüm bağlantıları (sırayla, tekrarsız). */
    fun baglar(metin: String?): List<String> = metin?.let { m -> LINK.findAll(m).map { it.value.trimEnd('.', ',', ')', '"') }.distinct().toList() } ?: emptyList()

    private fun ac(adres: String): HttpURLConnection {
        var u = adres
        repeat(6) {          // yönlendirmeleri elle izle (goo.gl → photos.google.com)
            val c = URL(u).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", TARAYICI); c.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9")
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
}

package app.studyo.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Uygulama içi hata/işlem kaydı (Ana sayfa ⋯ › Hata kaydını paylaş). */
object Kayit {
    private var dosya: File? = null
    fun baslat(ctx: Context) { dosya = File(ctx.filesDir, "kayit.txt") }

    @Synchronized
    fun yaz(s: String) {
        Log.i("Studyo", s)
        val f = dosya ?: return
        try {
            if (f.length() > 512 * 1024) f.writeText(f.readText().takeLast(256 * 1024))
            val z = SimpleDateFormat("dd.MM HH:mm:ss", Locale.US).format(Date())
            f.appendText("$z  $s\n")
        } catch (_: Exception) {
        }
    }

    fun hata(s: String, e: Throwable) =
        yaz("HATA $s: ${e.javaClass.simpleName}: ${e.message}\n" + e.stackTraceToString().lines().take(14).joinToString("\n"))

    /** Paylaşılacak metin 16 bin harfle sınırlı; uzun yığın dökümleri asıl olayları (ör. kayıt hatasını) dışarıda bırakıyordu. Her dökümün ilk 4 satırı yeter; ÇÖKME tam kalır. */
    fun ozet(): String { var n = 0; var tam = false
        return metin().lineSequence().filter { s ->
            if (s.startsWith("\tat ")) { n++; tam || n <= 4 } else { n = 0; if (s.contains("ÇÖKME")) tam = true else if (s.length > 16 && s[2] == '.' && s[8] == ':') tam = false; true }
        }.joinToString("\n") }

    fun metin(): String = try { dosya?.readText()?.takeLast(60_000) ?: "" } catch (_: Exception) { "" }
}

/** Projeler: filesDir/projeler/<id>.json (atomik yazma). Video dosyaları kopyalanmaz; telefondaki yerinden okunur. */
object Depo {
    lateinit var app: Context
        private set

    @Volatile private var cokmeKuruldu = false
    /** Akıcı önizleme oynatıcısının iç iş parçacığı çökerse çağrılır (ana iş parçacığında). Editör açıkken atanır. */
    @Volatile var onizlemeCokmesi: ((Throwable) -> Unit)? = null
    /** 3.78: bu proje açılınca dışa aktarma ekranı hemen gelsin (Yüzler › Ayrı video). */
    @Volatile var acilincaDisa: String? = null

    fun baslat(ctx: Context) {
        app = ctx.applicationContext
        Kayit.baslat(app)
        // 3.32: eski sürümlerin önceden kodlanmış geçiş parçaları artık kullanılmıyor; yer açılır
        Thread { try { File(app.cacheDir, "gecis").deleteRecursively() } catch (_: Throwable) {} }.start()
        // Çökme kaydı (3.22): uygulama kapanmadan önce nedeni hata kaydına yazılır
        if (cokmeKuruldu) return
        cokmeKuruldu = true
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                var neden = ""; var c: Throwable? = e.cause
                while (c != null) { neden += "\n  Neden: ${c.javaClass.name}: ${c.message}\n" + c.stackTraceToString().lines().take(12).joinToString("\n"); c = c.cause.takeIf { it !== c } }
                Kayit.yaz("ÇÖKME [${t.name}] ${e.javaClass.name}: ${e.message}\n" + e.stackTraceToString().lines().take(30).joinToString("\n") + neden)
            } catch (_: Throwable) {}
            // Önizleme oynatıcısının iç iş parçacığı: uygulama kapatılmaz; önizleme bırakılıp standart önizlemeye dönülür
            val kurtar = onizlemeCokmesi
            if (t.name == "CompositionPlaybackThread" && kurtar != null) {
                try { android.os.Handler(android.os.Looper.getMainLooper()).post { kurtar(e) } } catch (_: Throwable) {}
                return@setDefaultUncaughtExceptionHandler
            }
            onceki?.uncaughtException(t, e)
        }
    }

    fun dizin(ad: String) = File(app.filesDir, ad).apply { mkdirs() }
    private fun dosya(id: String) = File(dizin("projeler"), "$id.json")

    fun listele(): List<Proje> =
        (dizin("projeler").listFiles() ?: emptyArray()).filter { it.name.endsWith(".json") }
            .mapNotNull { oku(it) }.sortedByDescending { it.guncelleme }

    private fun oku(f: File): Proje? = try {
        val metin = f.readText()
        JSON.decodeFromString(Proje.serializer(), metin).let { p -> if (metin.contains("\"bekleGoc\"")) p else durak4(p) }
    } catch (e: Exception) {
        Kayit.hata("Proje okunamadı ${f.name}", e); null
    }

    /** 5.22 (Ahmet'in onayı): eski projelerde 3 sn'lik yüz turu durakları 4 sn olur; klip süresi turun yeni süresine ayarlanır
     *  (turDegis'teki kuralla aynı). Elle başka süre verilmiş turlara ve durağa özel sürelere dokunulmaz. */
    private fun durak4(p: Proje): Proje = p.copy(klipler = p.klipler.map { k ->
        val t = k.yuzTur
        if (!k.foto || t == null || kotlin.math.abs(t.bekleSn - 3f) > 0.01f) k else {
            val t2 = t.copy(bekleSn = 4f)
            if (t2.noktalar.isEmpty()) k.copy(yuzTur = t2)
            else k.copy(yuzTur = t2, fotoSureMs = kotlin.math.max(k.fotoSureMs, (kotlin.math.ceil(YuzTur.toplamSn(t2) * 10.0) * 100).toLong()))
        }
    })

    fun yukle(id: String): Proje? = dosya(id).takeIf { it.exists() }?.let { oku(it) }

    @Synchronized
    fun kaydet(p: Proje) {
        try {
            val f = dosya(p.id)
            val t = File(f.path + ".tmp")
            t.writeText(JSON.encodeToString(Proje.serializer(), p))
            if (!t.renameTo(f)) { f.delete(); t.renameTo(f) }
        } catch (e: Exception) {
            Kayit.hata("Proje kaydedilemedi", e)
        }
    }

    fun cogalt(p: Proje): Proje {
        val n = System.currentTimeMillis()
        val k = p.copy(id = yeniId(), ad = p.ad + " (kopya)", olusturma = n, guncelleme = n)
        kaydet(k); return k
    }

    fun sil(p: Proje) { dosya(p.id).delete(); temizle() }

    /** Toplu silme: önce tüm proje dosyaları, sonra bir kez temizlik. */
    fun topluSil(l: Collection<Proje>) { l.forEach { dosya(it.id).delete() }; temizle() }

    /** Arşivle / arşivden çıkar (sıralama bozulmasın diye güncelleme zamanı değişmez). */
    fun arsivle(l: Collection<Proje>, arsiv: Boolean) { l.forEach { kaydet(it.copy(arsiv = arsiv)) } }

    /** Hiçbir projenin kullanmadığı uygulama içi dosyaları ve kalıcı dosya izinlerini bırakır. */
    fun temizle() {
        try {
            val yollar = HashSet<String>(); val uriler = HashSet<String>()
            for (p in listele()) {
                p.klipler.forEach { k -> uriler += k.uri; Uri.parse(k.uri).path?.let { yollar += it }
                    // 4.72: hızın ve döndürmenin özgün kaynakları da korunur (izinleri bırakılmaz, dosyaları silinmez)
                    for (x in listOf(k.asilUri, k.donKaynak)) if (x.isNotEmpty()) { uriler += x; Uri.parse(x).path?.let { yollar += it } } }
                p.klipler.forEach { k -> k.arkada?.maske?.let { if (it.isNotEmpty()) yollar += it } }   // 5.56: arkada yazı maskeleri
                // 5.70: döndürme / hız kopyaları ("hiz") da temizlenir (hiç silinmiyor, birikiyordu); kapağın kaynak karesi korunur
                p.kapak.kaynakUri.takeIf { it.isNotEmpty() }?.let { uriler += it; Uri.parse(it).path?.let { y -> yollar += y } }
                p.muzik?.let { uriler += it.uri }
                p.sesler.forEach { yollar += it.yol; if (it.islenmis.isNotEmpty()) yollar += it.islenmis }   // 3.90: işlenmiş efekt dosyası da korunur
                p.logo?.let { yollar += it.yol }
                p.katmanlar.forEach { if (it.yol.isNotEmpty()) { if (it.tur == "ses") uriler += it.yol else yollar += it.yol } }
                p.nesneler.forEach { yollar += it.yol; if (it.kareDizin.isNotEmpty()) yollar += it.kareDizin; if (it.orjYol.isNotEmpty()) yollar += it.orjYol }
            }
            for (d in listOf("foto", "ses", "logo", "medya", "nesne", "katman", "maske", "hiz")) dizin(d).listFiles()?.forEach { if (it.path !in yollar) { if (it.isDirectory) it.deleteRecursively() else it.delete() } }
            val cr = app.contentResolver
            for (izin in cr.persistedUriPermissions) if (izin.uri.toString() !in uriler) {
                try { cr.releasePersistableUriPermission(izin.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Kayit.hata("temizle", e)
        }
    }
}

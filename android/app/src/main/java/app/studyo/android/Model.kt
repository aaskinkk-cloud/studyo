package app.studyo.android

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.UUID

val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }
val TR: Locale = Locale("tr", "TR")
const val WEB_ADRES = "https://aaskinkk-cloud.github.io/studyo/"

fun yeniId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

fun sureYaz(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60)
    else String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}
fun sureOndalik(ms: Long): String = sureYaz(ms) + "," + ((ms.coerceAtLeast(0) % 1000) / 100)

@Serializable
data class Yazi(
    val metin: String = "",
    val konum: String = "alt",      // ust | orta | alt
    val boyut: Float = 0.07f,       // kısa kenarın oranı
    val renk: Long = 0xFFFFFFFF,
    val kutu: Boolean = true,
)

@Serializable
data class Klip(
    val id: String = yeniId(),
    val tur: String = "video",      // video | foto
    val uri: String,
    val ad: String = "",
    val kaynakSureMs: Long = 0,
    val basMs: Long = 0,
    val sonMs: Long = 0,
    val fotoSureMs: Long = 4000,
    val ses: Float = 1f,
    val sessiz: Boolean = false,
    /** 5.24: klibin kendi sesi — başta yavaşça açılır / sonda yavaşça kısılır (ms; çizelgedeki köşe tutamaçları) */
    val sesGirisMs: Long = 0, val sesCikisMs: Long = 0,
    val doldur: Boolean = false,
    val kenBurns: Boolean = true,
    val yazi: Yazi? = null,
    val gen: Int = 0,
    val yuk: Int = 0,
    val boyutBayt: Long = 0,
    val kodek: String = "",
    val hdr: Boolean = false,
    val sesVar: Boolean = true,
    val takip: Takip? = null,
    /** 5.56: Arkada yazı / renkli arka plan — yazı öndeki kişinin ya da nesnenin arkasında kalır. null = yok. */
    val arkada: Arkada? = null,
    /** 3.49: renk ve ışık ayarı (null = yok) */
    val renk: RenkAyar? = null,
    /** 3.59: filtre (LUT) ve efekt (GL), klip bazında. "yok" = kapalı; güç 0…1. */
    val filtre: String = "yok", val filtreGuc: Float = 0.8f,
    /** 4.29: üst üste eklenen filtreler (ad → güç 0…1); ilk filtre filtre/filtreGuc'te kalır (eski kayıtlarla uyumlu). */
    val ekFiltreler: Map<String, Float> = emptyMap(),
    val efekt: String = "yok", val efektGuc: Float = 0.7f,
    /** 5.03: Parlak silüet efekti (yalnız fotoğraf) — ana kişinin hattı (fotoğrafa göre 0…1, x,y sırayla); bir kez aranır. */
    val parlakHat: List<Float> = emptyList(), val parlakArandi: Boolean = false, val parlakSurum: Int = 0,
    /** 3.61: arka plan bulanıklığı (ekrandan nesne kesilince kendiliğinden; 0 = yok, 0…1). */
    val arkaBulanik: Float = 0f,
    /** Yüz (fotoğrafta): merkez 0…1 ve yüz yüksekliği (fotoğraf yüksekliğinin oranı). yuzB = 0 → yüz yok/bakılmadı. */
    val yuzX: Float = -1f, val yuzY: Float = -1f, val yuzB: Float = 0f, val yuzBakildi: Boolean = false,
    /** Yüze odaklan ve yaklaş (dikey kişi fotoğrafında yavaş yakınlaşma yüze doğru). */
    val yuzOdak: Boolean = true,
    /** Kadraj kaydırma (Doldur'da taşan kısım içinde): -1…1, 0 = orta. x+ sağa, y+ aşağı. Önizlemede parmakla sürüklenir. */
    val kayX: Float = 0f, val kayY: Float = 0f,
    /** Ana nesne odağı (yüz yoksa kadraj buna göre ortalanır): 0…1, -1 = bakılmadı */
    val odakX: Float = -1f, val odakY: Float = -1f,
    /** Çekim tarihi (EXIF / video üstverisi); 0 = bilinmiyor. Giriş başlığındaki tarih bandı için. */
    val tarihMs: Long = 0,
    /** Kaynak videonun kare hızı (0 = bilinmiyor; dışa aktarmada okunur). */
    val kareHizi: Float = 0f,
    /** Bu klipten sonrakine geçiş (klipler arasındaki geçiş simgesiyle seçilir); null = projenin geçişi. */
    val gecis: String? = null,
    /** 3.35 hareket türü (kenBurns açıkken): otomatik | yakin | uzak | sag | sol | yukari | asagi. kenBurns = false → sabit. */
    val hareket: String = "otomatik",
    /** 3.35 elle seçilen yaklaşma noktası (kaynak karede 0…1); -1 = otomatik (yüz → ana nesne → orta). */
    val odakSecX: Float = -1f, val odakSecY: Float = -1f,
    /** 3.70 klip hızı: klip bir kez hızlandırılmış/yavaşlatılmış dosyaya işlenir (uri o dosya). asil* = özgün dosya ve aralığı (1× = geri döner). */
    val hiz: Float = 1f, val asilUri: String = "", val asilBasMs: Long = 0, val asilSonMs: Long = 0, val asilKaynakSureMs: Long = 0,
    /** 3.74: yüzlere (ve seçilen noktalara) sırayla yaklaşma — aynı fotoğrafta numaralı noktalar arasında yumuşak kamera turu. null = yok. */
    val yuzTur: YuzTuru? = null,
    /** 3.83: yüz gizleme (bulanıklaştırma) — bulunan/elle eklenen yüzler, takip izleri ve seçilenler. null = yok. */
    val yuzGizle: YuzGizle? = null,
    /** 4.72: döndürme (saat yönünde 0 · 90 · 180 · 270). Klip bir kez döndürülmüş dosyaya işlenir (uri o dosya); donKaynak = döndürülmemiş
     *  tam dosya (hızlı klipte boş: döndürülmemiş kaynak asilUri'dir). 0 = özgün. */
    val don: Int = 0, val donKaynak: String = "",
    /** 4.75: KADRAJ YOLU — dikey video/fotoğrafta kadraj dışında kalan yerleri göstermek için elle seçilen noktalar (dokunulan an + yer).
     *  Kamera noktalar arasında yumuşak kayar (KadrajYolu.kt). yolGecis: akici (iki nokta arasının tamamı) | yavas | orta | hizli. */
    val yol: List<YolNoktasi> = emptyList(), val yolGecis: String = "akici",
    /** 4.85: FRAGMAN — fragman: bu klip videonun başındaki fragmanın bir kesiti (FragmanSecici üretir); fragmanKaynak: alındığı klibin kimliği.
     *  fragmanSecim (kaynak klipte): 0 otomatik · 1 her zaman al · -1 hiç alma. */
    val fragman: Boolean = false, val fragmanKaynak: String = "", val fragmanSecim: Int = 0,
    /** 4.91: giriş bir klibin ortasında bitince klip orada ikiye bölünür, fragman araya girer; bu, ikinci parçanın taşıdığı ilk parçanın
     *  kimliği. Fragman kaldırılınca / yeniden kurulunca iki parça kendiliğinden birleşir. */
    val fragmanBolum: String = "",
) {
    /** 4.75: kadraj yolu etkin mi (hareket açık, en az bir nokta). Etkinken yüz turu ve otomatik hareket uygulanmaz. */
    val yolEtkin: Boolean get() = kenBurns && yol.isNotEmpty()
    /** 3.83: bu klipte bulanıklaştırılacak yüz var mı. */
    val gizleVar: Boolean get() = yuzGizle?.let { g -> g.guc > 0.01f && g.yuzler.any { it.id in g.secili && it.izler.isNotEmpty() } } == true
    val foto: Boolean get() = tur == "foto"
    /** Yüze yaklaşma bu klipte etkin mi: fotoğraf, yavaş yakınlaşma açık, dikey, yüz bulunmuş. */
    val yuzEtkin: Boolean get() = foto && kenBurns && yuzOdak && yuzB > 0f
    val sureMs: Long get() = if (foto) fotoSureMs else (sonMs - basMs).coerceAtLeast(100)
    /** 3.74: yüz turu bu klipte etkin mi (fotoğraf, hareket açık, en az bir nokta). */
    val turEtkin: Boolean get() = foto && kenBurns && (yuzTur?.noktalar?.isNotEmpty() == true) && yol.isEmpty()
}

/** 4.75: kadraj yolu noktası — ms: klibin ekrandaki başından itibaren an · x, y: görüntüde (0…1) kadrajın ortalanacağı yer. */
@Serializable
data class YolNoktasi(val ms: Long, val x: Float, val y: Float)

/** 3.74: turdaki bir durak. x, y: fotoğrafta 0…1 (durağın merkezi); z: yakınlık (1 = kadrajı dolduran tam görünüm, 2 = iki kat yakın);
 *  yb: yüz yüksekliği (fotoğraf yüksekliğinin oranı; 0 = elle seçilen nokta, yüz değil). */
@Serializable
data class OdakNoktasi(val x: Float, val y: Float, val z: Float = 1.8f, val yb: Float = 0f,
    /** 4.27: bu durakta aynı anda gösterilen kişi sayısı (>1 = grup: kadraja hepsi sığar, durakta ek yaklaşma yapılmaz). */
    val grup: Int = 1,
    /** 3.76: kişinin adı (isim kutusunda görünür; boş = kutu yok) */
    val ad: String = "",
    /** 3.87: kişinin silüet hattı (fotoğrafa göre 0…1, x,y sırayla; soldan sağa). Boş = bulunmadı (ince çizgi kullanılır). */
    val siluet: List<Float> = emptyList(),
    /** 4.07: bu durakta kalma (sn); 0 = turun bekleme süresi. Gruplu duraklarda kişi sayısına göre 2–4 sn. */
    val bekle: Float = 0f)

/** 3.74: yüz turu ayarları (web Kareden Videoya "Odak" sisteminin gelişmiş hâli; karartma/bulanıklık yok).
 *  bekleSn: her durakta kalma · gecis: yavas | orta | hizli (duraklar arası süre) · yaklas: durakta kalırken ek yavaş yaklaşma (0 = yok)
 *  bastaTumu / sondaTumu: tur fotoğrafın tamamıyla başlar / biter · kavis: geçişte hafif geri çekilip yeniden yaklaşma (sinematik)
 *  bulunan: fotoğrafta bulunan yüzler (önizlemede halka olarak gösterilir). */
@Serializable
data class YuzTuru(
    val noktalar: List<OdakNoktasi> = emptyList(),
    val bekleSn: Float = 4f,   // 5.21: 3 → 4 sn (Parlak silüet ışığı yavaş yükselsin)
    /** 5.22: işaret — bu alan dosyada yoksa proje 5.22 öncesidir; 3 sn'lik turlar bir kez 4 sn'ye taşınır (Depo.oku). */
    val bekleGoc: Int = 1,
    val gecis: String = "yavas", val yaklas: Float = 0.12f,
    val bastaTumu: Boolean = true, val sondaTumu: Boolean = true, val kavis: Boolean = true,
    val bulunan: List<OdakNoktasi> = emptyList(), val arandi: Boolean = false,
    /** 3.76: öne çıkarma çizgisi (odaklanan kişinin etrafında ince çizgi dolaşıp kaybolur) · isim kutusu · isimDurak: kutu durak boyunca (false = 2 sn) */
    val vurgu: Boolean = true, val isim: Boolean = true, val isimDurak: Boolean = false,
    /** 3.87: öne çıkarma biçimi — "siluet": ışık kişinin dış hattını iki alt uçtan başın tepesine doğru izler (Samsung Galeri efekti) · "cizgi": baş çevresinde ince çizgi (3.76) */
    val vurguTur: String = "parlak", val siluetArandi: Boolean = false, val siluetSurum: Int = 0,   // 5.12: varsayılan Parlak silüet (Google Fotoğraflar ışığı)
)

@Serializable
data class Muzik(val uri: String, val ad: String = "", val ses: Float = 0.5f, val dongu: Boolean = true, val sureMs: Long = 0,
    /** 3.46: videonun kendi sesi olan kliplerde müzik otomatik kısılır (önizleme ve dışa aktarma). */
    val otoKis: Boolean = true,
    /** 3.70: yumuşak giriş/çıkış (ms; 0 = yok) — müzik başta yavaşça açılır, videonun sonunda yavaşça kısılır. */
    val girisMs: Long = 0, val cikisMs: Long = 0,
    /** 5.23 (Instagram gibi): kaynakBasMs = şarkının çalmaya başlayan yeri (hangi bölüm) · videoBasMs = müziğin videoda başladığı an */
    val kaynakBasMs: Long = 0, val videoBasMs: Long = 0,
    /** 5.23 geçiş: müzik başladığı anda video sesi gecisMs boyunca videoKalan düzeyine süzülür, müzik aynı sürede açılır */
    val gecis: Boolean = false, val gecisMs: Long = 2000, val videoKalan: Float = 0f,
    /** 5.23 geri dönüş: donusMs anında (−1 = yok) müzik gecisMs'de kısılıp susar, video sesi geri gelir */
    val donusMs: Long = -1,
    /** 5.23 video sonu solma: son sonSolmaMs'de müzik ve video sesi birlikte süzülerek biter (0 = yok) */
    val sonSolmaMs: Long = 0,
    /** 5.24: müziğin videoda bittiği an (−1 = video sonu ya da şarkı sonu); çizelgede sağ uçtan kısaltılır */
    val sonMs: Long = -1,
    /** 5.74: kapatılmadan önceki düzey */
    val oncekiSes: Float = 0f)

/** 5.29 KÖK NEDEN ("müziği %9'a indirdim, hâlâ çok çıkıyor"): kaydırıcı değeri doğrudan genlik çarpanıydı; kulak logaritmik duyar,
 *  %9 genlik ≈ −21 dB yüksek sesli bir şarkıda hâlâ belirgin. Artık kulağa göre: %100'e kadar karesi (%50 → −12 dB, %9 → −42 dB),
 *  üstü (yükseltme) doğrusal. Bütün ses düzeyleri (müzik, klip sesi, ses katmanı, seslendirme) önizlemede ve dışa aktarmada bundan geçer. */
fun duyum(s: Float): Float = if (s <= 1f) s.coerceAtLeast(0f).let { it * it } else s

/** 5.24: müziğin videodaki bitişi (ms) */
fun muzikBitis(m: Muzik, toplam: Long): Long {
    val sarki = if (m.dongu || m.sureMs <= 0) toplam else m.videoBasMs + m.sureMs - m.kaynakBasMs
    return minOf(toplam, sarki, if (m.sonMs >= 0) m.sonMs else Long.MAX_VALUE)
}

/** 5.24: bir sesin kendi içindeki yumuşak açılma/kısılma çarpanı (t: sesin başından ms, uz: süresi) */
fun sesSolma(t: Long, uz: Long, giris: Long, cikis: Long): Float {
    var f = 1f
    if (giris > 0) f = minOf(f, kulak(t.toFloat() / giris))   // 5.30: kulağa göre
    if (cikis > 0) f = minOf(f, kulak((uz - t).toFloat() / cikis))
    return f
}

private fun rampa(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/** 5.30 (Ahmet: "çok geç, çok yavaş kısılıyor"): açılma/kısılma kulağa göre — doğrusal genlik rampası kulakta sonuna kadar
 *  yüksek kalıp en sonda düşer. Kare eğri: kısılma hemen duyulur, açılma dengeli. ilerleme 0…1 → çarpan 0…1. */
private fun kulak(x: Float) = x.coerceIn(0f, 1f).let { it * it }

/** 5.30: müziğin açılma/kısılma tutamaçları ya da geçiş açıksa video sesi müzikle TERS ORANTILI çalışır (müzik açılırken video
 *  sesi kısılır, müzik kısılırken geri gelir); otomatik kısma bu durumda devre dışı. */
fun muzikCapraz(m: Muzik?): Boolean = m != null && (m.gecis || !m.otoKis && (m.girisMs > 0 || m.cikisMs > 0))   // 5.39: oto kıs açıkken video sesi kısılmaz, müzik kısılır

/** 3.70 + 5.23: müziğin düzey çarpanı (t: videodaki an, toplam: video süresi; ms) — başlama anı, yumuşak giriş/çıkış, geçiş, geri dönüş, son solma. */
fun muzikSolma(m: Muzik, t: Long, toplam: Long): Float {
    if (t < m.videoBasMs) return 0f
    val y = t - m.videoBasMs
    var f = 1f
    if (m.girisMs > 0) f = minOf(f, kulak(y.toFloat() / m.girisMs))   // 5.30: kulağa göre
    if (m.gecis && m.gecisMs > 0) f = minOf(f, rampa(y.toFloat() / m.gecisMs))
    if (m.cikisMs > 0 && toplam > 0) f = minOf(f, kulak((muzikBitis(m, toplam) - t).toFloat() / m.cikisMs))   // 5.24: müziğin kendi sonuna göre · 5.30 kulak
    if (m.sonMs >= 0 && t >= m.sonMs) return 0f
    if (m.donusMs >= 0 && t >= m.donusMs) f *= 1f - rampa((t - m.donusMs).toFloat() / m.gecisMs.coerceAtLeast(1))
    if (m.sonSolmaMs > 0 && toplam > 0) f *= rampa((toplam - t).toFloat() / m.sonSolmaMs)
    return f
}

/** 5.23: video kliplerinin kendi sesinin çarpanı — müzik geçişinde süzülür, geri dönüşte geri gelir, video sonunda söner. */
fun videoSesKat(m: Muzik?, t: Long, toplam: Long): Float {
    if (m == null) return 1f
    var k = 1f
    val kalan = m.videoKalan.coerceIn(0f, 1f)
    if (m.gecis && t >= m.videoBasMs) k = 1f - rampa((t - m.videoBasMs).toFloat() / m.gecisMs.coerceAtLeast(1)) * (1f - kalan)
    else if (!m.gecis && (m.girisMs > 0 || m.cikisMs > 0) && t >= m.videoBasMs) {
        // 5.30 ters orantı: müzik açılırken (girisMs) video sesi kısılır; müzik kısılırken (cikisMs) video sesi geri gelir
        val E = muzikBitis(m, toplam)
        val ac = if (m.girisMs > 0) ((t - m.videoBasMs).toFloat() / m.girisMs).coerceIn(0f, 1f) else 1f
        val kis = if (m.cikisMs > 0) ((E - t).toFloat() / m.cikisMs).coerceIn(0f, 1f) else 1f
        val mz = minOf(ac, kis)                         // müziğin ilerlemesi (0 = susuk, 1 = tam)
        k = if (t >= E) 1f else 1f - (1f - kalan) * (1f - kulak(1f - mz))   // video: müzik tamken `kalan`, müzik yokken 1
    }
    if (m.donusMs >= 0 && t >= m.donusMs) k += (1f - k) * rampa((t - m.donusMs).toFloat() / m.gecisMs.coerceAtLeast(1))
    if (m.sonSolmaMs > 0 && toplam > 0) k *= rampa((toplam - t).toFloat() / m.sonSolmaMs)
    return k
}

/** 5.23: video sesine zarf gerekiyor mu (yoksa eski sabit düzey yolu) */
fun videoZarfVar(m: Muzik?): Boolean = m != null && (muzikCapraz(m) || m.sonSolmaMs > 0)

/** Otomatik kısmada müziğin inen oranı. */
const val MUZIK_KIS = 0.12f   // 5.39 (Ahmet: "videonun kendi sesi varken müzik kapalı ya da çok hafif"): 0,35 → 0,12

@Serializable
data class SesKaydi(val id: String = yeniId(), val yol: String, val basMs: Long, val sureMs: Long, val ses: Float = 1f,
    /** 3.90: ses efekti (dogal | net | temiz | radyo | kalin) ve özgünden işlenmiş dosya. Özgün kayıt (yol) hiç değişmez. */
    val efekt: String = "dogal", val islenmis: String = "",
    /** 3.95: hız (perde korunur, 0,5–2) · baş/son sessizliği kırp · kırpılan baş (ms; konum hizası için) · özgün kaydın süresi */
    val hiz: Float = 1f, val kirp: Boolean = false, val kirpBasMs: Long = 0, val ozgunMs: Long = 0,
    /** 4.82: çizelgede uçtan kırpma — kesMs: baştan kırpılan (çalınan dosyanın başından, ms) · kesSonMs: sondan kırpılan.
     *  sureMs = çalınacak uzunluk; işleme (efekt/hız) yeniden yapılınca kırpma korunur. */
    val kesMs: Long = 0, val kesSonMs: Long = 0,
    /** 5.33: seslendirme de katman gibi — yavaşça açılma / kısılma (ms; çizelgedeki tutamaçlar ve "5 sn'de kıs") */
    val sesGirisMs: Long = 0, val sesCikisMs: Long = 0,
    /** 5.74: kapatılmadan önceki düzey · satır numarası ("Sesim 1", "Okuyucu 1"; 0 = henüz verilmedi) */
    val oncekiSes: Float = 0f, val no: Int = 0) {
    val islemVar: Boolean get() = efekt != "dogal" || kotlin.math.abs(hiz - 1f) > 0.001f || kirp
    /** Çalınacak dosya: işlem seçili ve işlenmiş dosya duruyorsa o, yoksa özgün kayıt. */
    val calYol: String get() = if (islemVar && islenmis.isNotEmpty() && java.io.File(islenmis).exists()) islenmis else yol
}

@Serializable
data class Logo(
    val yol: String, val konum: String = "solUst", val boyut: Float = 0.09f, val opaklik: Float = 0.5f, val yuvarlak: Boolean = true,   // 4.34 · 5.43: varsayılan sol üst · %9 · %50
    val kutupId: String = "",                 // kütüphanedeki logo (seçili gösterimi için)
    val x: Float = -1f, val y: Float = -1f,   // serbest konum (merkez, 0…1); -1: köşe (konum) kullanılır
    val basMs: Long = 0, val sonMs: Long = -1,   // 5.68: göründüğü aralık (çizelgeden); 0 ve -1 = video boyunca
) {
    val tam: Boolean get() = basMs <= 0 && sonMs < 0
    fun gorunur(ms: Long): Boolean = ms >= basMs && (sonMs < 0 || ms <= sonMs)
}

/** Klip geçişi (tüm projede). Çakışmalı geçişler (çapraz/eriyerek/kaydırma) iki klibi aynı anda oynatmayı gerektirir; henüz yok. */
@Serializable
data class Gecis(val tur: String = "yok", val sureMs: Long = 800, val siyahtanAc: Boolean = false,
                 /** 3.73: logo geçişi — baştaki, ortadaki ve sona yakın üç klip arasında geçiş yerine logo arka plandan büyüyerek gelir */
                 val logo: Boolean = false,
                 /** 3.82: geçiş logosu köşe logosundan bağımsız (kütüphaneden seçilir; köşe logosu kaldırılsa da kalır). Şekil: yuvarlak · kare · ozgun */
                 val logoYol: String = "", val logoSekil: String = "yuvarlak",
                 /** 3.88: logo geçişinin planı (Yayın › Logo) — "bos": baş · orta · son · "orta": yalnız ortada · "aralik": her logoAralikSn saniyede
                  *  · "adet": videoya eşit aralıkla logoAdet kez. logoYakala: hedef ana yakın (±3 sn) klip arası varsa logo oraya oturur (kesme logonun altında kalır). */
                 val logoPlan: String = "bos", val logoAralikSn: Int = 30, val logoAdet: Int = 3, val logoYakala: Boolean = true) {
    // yok | siyah | beyaz | yakin  (tek dizi)  ·  capraz | kaydir | yakincapraz  (üst üste binen: giden klibin devamı üstte solar)
    val cakisma: Boolean get() = tur == "erime" || tur == "capraz" || tur == "kaydir" || tur == "yakincapraz" || tur == "hafif" || tur == "akis"
}

@Serializable
data class Giris(
    /** 4.40: ekranda parmakla taşıma — karenin genişliğine/yüksekliğine oran (sağ/aşağı +). */
    val ofsX: Float = 0f, val ofsY: Float = 0f,
    val acik: Boolean = false, val stil: String = "sinematik", val baslik: String = "", val alt: String = "", val sureMs: Long = 3500,
    val bant: String = "",               // reels stillerinde vurgu bantları (| ile ayrı bant)
    val hareket: String = "kay",         // reels giriş hareketi: trend | dus | kay | yuksel | buyu
    val konum: String = "orta",          // reels yazılarının yeri: ust | orta | alt
    val efektSes: Boolean = true, val sesSeviye: Float = 0.6f,
    val boncuk: Boolean = false,         // ışıklı boncuklar (girişte süzülen ışık noktaları)
    val olcek: Float = 1f,               // 3.58: yazı boyutu çarpanı (0,6…1,6)
    /** 4.42: açılış efektleri (başlıktan bağımsız) — büyük nokta açılışı · logo büyüyerek gelip gider (süreler ayarlı) */
    val nokta: Boolean = false, val noktaRenk: Int = 0xFFFFC107.toInt(),
    val logoBuyu: Boolean = false, val logoGelMs: Long = 600, val logoKalMs: Long = 1400, val logoGitMs: Long = 600,
    /** 4.80 (A7) · 5.03: Bokeh açılışı — gerçek mercek bulanıklığı (her parlak nokta halkaya dönüşür), süre boyunca doğrusal netleşir (LensCekirdek).
     *  bokehGuc: bulanıklık şiddeti (0,2…1) · bokehYog: halkaların belirginliği (0…1) · bokehBoy: halka (bulanıklık) boyutu çarpanı (0,5…2) */
    val bokeh: Boolean = false, val bokehMs: Long = 3000, val bokehGuc: Float = 0.8f, val bokehYog: Float = 0.6f, val bokehBoy: Float = 1f,
    /** 5.68: başlığın çizelgede elle taşındığı an (ms); -1 = kendi yeri (açılış efektinden hemen sonra). */
    val basMs: Long = -1,
) {
    val reels: Boolean get() = stil.startsWith("r_")
}

@Serializable
/** stil: "kart" = koyu hap: yuvarlak logo + başlık + alt satır + kırmızı ABONE OL (varsayılan) · "klasik" = önceki kırmızı/beyaz bant */
data class Hatirlatici(val acik: Boolean = false, val anOran: Float = 0.5f, val yazi: String = "Kanalıma abone ol", val kucuk: String = "Yeni videolar için zili aç",
                       val stil: String = "kart", val dugme: String = "ABONE OL",
                       /** 4.43: ekranda parmakla taşıma (karenin oranı, sağ/aşağı +) ve iki parmakla boyut (0,6…1,6) */
                       val ofsX: Float = 0f, val ofsY: Float = 0f, val olcek: Float = 1f,
                       /** 5.68: ekranda kalma süresi (çizelgede uçtan ayarlanır) */
                       val sureMs: Long = 4000)

/** 4.85: görüntülü fragman ayarı — açıkken kesitler klipler arasında (klip.fragman = true) durur. sureSn: hedef toplam süre. */
@Serializable
data class Fragman(val acik: Boolean = false, val sureSn: Int = 15,
    /** 4.86: fragman boyunca altta popüler bant yazısı · fragman bitince siyah nokta (iris) açılışı · ardından ortada açılış yazısı */
    val yaziAcik: Boolean = true, val yazi: String = "Bu videoda izleyecekleriniz", val renk: Int = 0xFFE53935.toInt(),
    val iris: Boolean = true, val baslaAcik: Boolean = true, val basla: String = "Başlıyoruz", val logo: Boolean = true,
    /** 4.87: fotoğraf kesiti süresi (ms; 0 = otomatik) · bant stili: "hap" renkli hap · "sade" arka plansız gölgeli yazı */
    val fotoKesitMs: Long = 0, val bantStil: String = "hap",
    /** 4.88: fragman kesitlerine canlı renk ("yok" · "hafif" · "orta") ve hafif vinyet — klibin kendi renk/filtresinin üstüne eklenir */
    val canli: String = "hafif", val vinyet: Boolean = true,
    /** 4.89: fragmanın kendi geçişi ve süresi (projenin geçişinden bağımsız) · açılış yazısının ekranda kalma süresi */
    val gecis: String = "erime", val gecisMs: Long = 600, val baslaMs: Long = 2300,
    /** 4.92: fragmanın yeri: "bas" açılıştan hemen sonra (varsayılan) · "orta" videonun ortası · "son" videonun sonu (kapanıştan önce)
     *  · tumune: fragman rengi (canlılık/kontrast/vinyet) bütün fotoğraf ve videolara da (kayda yazılmaz, kapatınca iz kalmaz) */
    val konum: String = "bas", val tumune: Boolean = false)

/** 4.42: "Bu videoda izleyecekleriniz" özeti — giriş başlığından sonra; maddeler (her satır bir madde) sırayla gelir. */
@Serializable
data class Ozet(val acik: Boolean = false, val baslik: String = "Bu videoda izleyecekleriniz", val maddeler: String = "",
                val sureMs: Long = 6000, val olcek: Float = 1f, val renk: Int = 0xFFFFC107.toInt(),
                val ofsX: Float = 0f, val ofsY: Float = 0f,   // 4.43: parmakla taşıma
                val basMs: Long = -1) {   // 5.68: çizelgede elle taşındığı an; -1 = başlıktan hemen sonra
    val maddeListe: List<String> get() = maddeler.lines().map { it.trim() }.filter { it.isNotEmpty() }
}

@Serializable
data class Kapanis(val acik: Boolean = false, val stil: String = "cam", val sureMs: Long = 5000, val kanal: String = "Şefin Doğası", val yazi: String = "İzlediğin için teşekkürler!",
                   /** 4.43: kartın içeriği (logo + yazılar) parmakla taşınır / iki parmakla büyür; arka plan yerinde kalır */
                   val ofsX: Float = 0f, val ofsY: Float = 0f, val olcek: Float = 1f)

@Serializable
data class Kelime(val basMs: Long, val sonMs: Long, val metin: String)

@Serializable
data class Altyazi(val id: String = yeniId(), val basMs: Long, val sonMs: Long, val metin: String = "", val kelimeler: List<Kelime> = emptyList())

@Serializable
data class AltyaziStil(val acik: Boolean = true, val stil: String = "bant", val boyut: Float = 0.05f, val konum: String = "alt", val vurgu: Long = 0xFFFFD400)   // kutu | kenarli | sari | kisa (o anki kelime renkli) | pembe (4.96: kayan kutu)

@Serializable
data class Kapak(
    val kaynakUri: String = "", val kaynakMs: Long = 0, val kaynakFoto: Boolean = false,
    val yazi: String = "", val stil: String = "kalin", val boyut: Float = 0.11f, val konum: String = "alt",
    val vurgu: Long = 0xFFFFD400, val logo: Boolean = true, val canli: Boolean = true, val bant: String = "",
    /** 5.54: stil = "giris" iken kapağa ekrandaki giriş başlığı AYNI çizimle konur (stil, yer, boyut, kaydırma). Yazı/bant/yer/boyut kapakta yine değişir. */
    val giris: Giris? = null,
    /** 5.55: yazı bloğu kapakta parmakla taşınır / iki parmakla boyutlanır — ofs: karenin oranı (sağ/aşağı +), olcek: çarpan.
     *  yer: dokuz hazır yerden biri ("ust-sol" … "alt-sag"); doluysa blok kenara kendi genişliğine göre yaslanır, parmakla taşınınca boşalır. */
    val ofsX: Float = 0f, val ofsY: Float = 0f, val olcek: Float = 1f, val yer: String = "",
) {
    fun yerSifir() = copy(ofsX = 0f, ofsY = 0f, olcek = 1f, yer = "")
    fun girisYazi(): Giris? = giris?.let { g -> g.copy(acik = true, baslik = yazi.replace('\n', '|'), bant = bant.replace('\n', '|'), konum = konum, olcek = g.olcek * (boyut / 0.11f)) }
}

/** 5.54: büyük logonun iki görünüşü arasındaki en az süre (ms). */
private const val LOGO_ARA = 20_000L

/** 5.57: Arkada › temizleme fırçasının bir darbesi. sil: true = arka planda kalan nokta/çizgi silinir, false = yanlış silinen yer geri gelir.
 *  noktalar: kaynak karede x,y sırayla (0…1) · r: yarıçap (kare eninin oranı) · geçerli olduğu aralık kaynak ms (bütün klip: 0…-1). */
@Serializable
data class ArkaFirca(val sil: Boolean = true, val r: Float = 0.03f, val noktalar: List<Float> = emptyList(), val basMs: Long = 0, val sonMs: Long = -1,
    /** 5.62: >= 0 ise darbe kişiyle birlikte gider: bu anda (kaynak ms) çizildi; öbür anlarda kişinin yerine ve boyuna göre taşınır. */ val kisiMs: Long = -1)

/** 5.56: Arkada yazı. Zamanlar KAYNAK dosyanın zamanı (ms). Maske bir kez çıkarılır (ArkaTara) ve dosyada durur (ArkaMaske). */
@Serializable
data class Arkada(
    val metin: String = "", val stil: String = "manset", val renk: Long = 0xFFFFFFFF, val renk2: Long = 0xFFFFFFFF,
    val boyut: Float = 1f, val golge: Float = 0.6f,
    /** Yazı bloğunun merkezi (kare oranı 0…1). y < 0 = otomatik: yazının altı kişinin üst kısmının arkasında kalır. */
    val x: Float = 0.5f, val y: Float = -1f,
    /** true: yazı nesneyle birlikte gider (ve yaklaşınca büyür); false: yerinde durur, nesne önünden geçer. */
    val takip: Boolean = false,
    /** Yazının başlangıcı / bitişi (kaynak ms). 0 ve -1 = klip boyunca. */
    val basMs: Long = 0, val sonMs: Long = -1,
    /** Arka plan: renk kodu (Arka.ZEMINLER) ya da "resim:<dosya>" (kendi resmi); boş = videonun kendi arka planı. */
    val zemin: String = "",
    /** Maske dosyası; boş = henüz taranmadı (yazı önde görünür, zemin uygulanmaz). */
    val maske: String = "",
    /** Ekranda dokunularak seçilen nesne (kaynak karede 0…1, kaynak ms); hedefX < 0 = öndeki her şey. */
    val hedefX: Float = -1f, val hedefY: Float = -1f, val hedefMs: Long = 0,
    /** 5.57: temizleme fırçası darbeleri (maske dosyası değişmez; geri alınabilir). */
    val fircalar: List<ArkaFirca> = emptyList(),
    /** 5.58: kesilen kişinin/nesnenin karedeki kayması (kare oranı) ve boyu. Yalnız renkli arka planda (Arka.donusum). */
    val nX: Float = 0f, val nY: Float = 0f, val nOlcek: Float = 1f,
    /** 5.60: kişinin/nesnenin BİR yanında inceden kalına ışık çizgisi: boş = yok · sol · sag. Kalınlık kare eninin oranı, isik 0…1. */
    val cizgi: String = "", val cizgiRenk: Long = 0xFFFFC400, val cizgiKalin: Float = 0.05f, val cizgiIsik: Float = 0.5f,
    /** 5.62: videoda kesim: boş = otomatik (kişi varsa kişi motoru) · kisi · nesne (ML Kit; araba, hayvan, ürün). */
    val kesim: String = "",
    /** 5.79: "Etrafında" — başın / nesnenin çevresine oturan yazılar (her birinin tarzı, yeri, süresi ayrı). */
    val etraf: List<EtrafYazi> = emptyList(),
    /** 5.79: Akan stilinde fırça darbesi (alt çizgi) ve yazılarak geliş. */
    val darbe: Boolean = true, val yazil: Boolean = true,
    /** 5.83: "ana nesne geri çekilsin" — maskedeki nesne anaBas'tan (videoda kaynak ms, fotoğrafta kendi zamanı; −1 = kendiliğinden, sona doğru)
     *  başlayıp anaSure içinde (0 = kendiliğinden) anaSaydam kadar saydamlaşır, anaBulanik kadar bulanıklaşır. */
    val ana: Boolean = false, val anaBas: Long = -1, val anaSure: Long = 0, val anaSaydam: Float = 0.65f, val anaBulanik: Float = 0.7f,
) {
    /** Arkadaki yazı, arka plan ya da ışık çizgisi var mı (Etrafında yazıları hariç). */
    val asil: Boolean get() = metin.isNotBlank() || ((zemin.isNotEmpty() || cizgi.isNotEmpty()) && maske.isNotEmpty())
    val etkin: Boolean get() = asil || etraf.any { it.metin.isNotBlank() }
    /** Klibin dosyası değişti (hız, döndürme): eski maske ve kaynak zamanları geçersiz; yazı ve görünüm ayarları kalır, yeniden taranır. */
    fun sifirla() = copy(anaBas = -1, maske = "", hedefX = -1f, hedefY = -1f, hedefMs = 0, basMs = 0, sonMs = -1, fircalar = emptyList(), etraf = etraf.map { it.copy(basMs = 0, sonMs = -1) })
}

/** 5.79: başın / nesnenin etrafındaki yazı. Zamanlar kaynağın zamanı (ms); fotoğrafta fotoğrafın kendi zamanı. 0 ve -1 = klip boyunca. */
@Serializable
data class EtrafYazi(
    val id: String = yeniId(), val metin: String = "",
    /** Alıntıda söyleyenin adı */
    val kim: String = "",
    /** fisilti | alinti | kalin | firca */
    val stil: String = "fisilti",
    /** sol | sag | tac (başın üstünde yay) */
    val yer: String = "sol",
    /** true: kelimeler sırayla gelir */
    val kelime: Boolean = true,
    /** Kendiliğinden bulunan boyun çarpanı ve başa uzaklık (0…1) */
    val boyut: Float = 1f, val uzak: Float = 0.25f,
    val renk: Long = 0xFFFFFDF8, val renk2: Long = 0xFFF2C978,
    val basMs: Long = 0, val sonMs: Long = -1,
    /** Parmakla kaydırma (kare oranı) — Taç ve 5.79 projeleri */
    val ofsX: Float = 0f, val ofsY: Float = 0f,
    /** 5.81: elle yerleştirildi: (mx, my) yazının ortası (kare 0…1), anMs yerleştirildiği an (kaynak ms), punto o anki yazı boyu (kısa kenar oranı, boyut = 1 iken).
     *  kenar: o andaki nesne kenarı (kare oranı; önce sol x'ler sonra sağ x'ler, boş sıra -1) — kaydetme ve metin değişikliği aynı yerleşimi verir. */
    val elle: Boolean = false, val mx: Float = 0.5f, val my: Float = 0.5f, val anMs: Long = 0, val punto: Float = 0f, val kenar: List<Float> = emptyList(),
    /** 5.81: konduğu yerde durur (nesneyle birlikte gitmez) */
    val sabit: Boolean = false,
)

/** Takip eden yazı: zamanlar KAYNAK dosyanın zamanı (ms; kırpma değişse de kaymaz), konumlar kaynak karede 0…1. */
@Serializable
data class TakipNokta(val ms: Long, val x: Float, val y: Float, /** 5.83: nesnenin dokunulan ana göre büyümesi (yaklaşınca > 1) */ val b: Float = 1f,
    /** 5.84: nokta bu anda ekranda görünüyor mu; false iken takip yazısı / resmi gizlidir (IzHesap.gorunurluk) */ val g: Boolean = true)

@Serializable
data class Takip(
    val metin: String = "", val alt: String = "", val boyut: Float = 0.05f, val renk: Long = 0xFFFFFFFF, val kutu: Boolean = true,
    val basX: Float = 0.5f, val basY: Float = 0.5f, val basMs: Long = 0, val noktalar: List<TakipNokta> = emptyList(),
    /** kutu (klasik) | cagri (halka + eğik çizgi + yatay çizgi) | igne (dikey çizgi) | kose (dik açılı çizgi) */
    val stil: String = "cagri", val cizgiRenk: Long = 0xFFF2C94C,
    /** Bitiş anı (kaynak ms). -1 = otomatik: izlemenin bittiği yer (nesne kaybolunca) ya da klip sonu. */
    val sonMs: Long = -1,
    /** 4.94: yazının noktaya göre yeri: oto (eski davranış) | sol | ust | sag. */
    val yer: String = "oto",
    /** 4.94: true = uzun satır kendiliğinden bölünür (Enter da böler); false = yalnız Enter böler. */
    val satirOto: Boolean = true,
    /** 4.95: yer = "elle" iken yazı bloğunun merkezi, noktaya göre kaydırma (kare genişliği / yüksekliği oranı). Parmakla taşınır. */
    val ofsX: Float = 0f, val ofsY: Float = 0f,
    /** 4.95: yazı tipi: standart | kalem | el | defter | daktilo | sade | zarif | manset | akan2 | akan | fisilti | alinti */
    val yaziTipi: String = "standart",
    /** 5.79: Akan'da (akan2, çizgisiz) fırça darbesi ve yazılarak geliş */
    val darbe: Boolean = true, val yazil: Boolean = true,
    /** 5.84: belirginlik (0…1); başta belirme ve sonda solma süresi (ms, 0 = yok) */
    val saydam: Float = 1f, val belSure: Long = 0, val solSure: Long = 0,
)

/** Nesne katmanı: fotoğraftan kesilmiş saydam PNG; konum kare içinde 0…1 (merkez), genişlik karenin oranı, zaman çizelgesinde aralık. */
@Serializable
data class Nesne(
    val id: String = yeniId(), val yol: String, val x: Float = 0.5f, val y: Float = 0.55f, val olcek: Float = 0.4f,
    val basMs: Long = 0, val sonMs: Long = 5000, val golge: Boolean = true,
    /** Videodan kesilen hareketli nesne: kare dizini (PNG), kare aralığı, kare sayısı. Boşsa tek fotoğraf. */
    val kareDizin: String = "", val kareMs: Long = 0, val kareSayi: Int = 0,
    /** Kesimden önceki özgün görüntü (aynı kırpımla) — cam fırçası "geri getir/cam" için. */
    val orjYol: String = "",
    /** 4.12: bağlı olduğu klip — klip zaman çizelgesinde kayınca / süresi değişince nesne de birlikte kayar. */
    val klipId: String = "",
    /** 4.12: ekrandaki fotoğraftan kesilen nesne arka plandaki fotoğrafa yapışıktır: konum ve genişlik fotoğrafın kendi karesinde (0…1).
     *  Yüz turu / yakınlaşma fotoğrafı hareket ettirince nesne de aynı hareketle gider (kw > 0 ise). */
    val kx: Float = -1f, val ky: Float = -1f, val kw: Float = 0f,
    /** 4.29: devre dışı (videoda görünmez, çizelgede soluk) · kesildiği klip ("Klibine geri gönder" için). kw < 0 = fotoğraf bağı askıda (ekrana sabit). */
    val gizli: Boolean = false, val asilKlipId: String = "",
    /** 4.37: elektrik tarama ışığı (gövde ve baş çevresinde dönen) ve rengi. */
    val isik: Boolean = false, val isikRenk: Long = 0xFF4FC3F7L,
    /** 4.39: giriş · çıkış ("sol" solarak · "buyu" · "kay" · "yok") ve bekleme ("yok" · "nefes" · "salla") hareketi. */
    val giris: String = "sol", val cikis: String = "sol", val bekleme: String = "yok",
    /** 5.83: belirginlik (0 = görünmez … 1 = tam). belir: belBas anından (zaman çizelgesi ms) başlayıp belSure içinde belIlk'ten tam belirginliğe. */
    val saydam: Float = 1f, val belir: Boolean = false, val belBas: Long = 0, val belSure: Long = 3000, val belIlk: Float = 0f,
    /** 5.84: sonda solma süresi (ms, 0 = yok) */ val solSure: Long = 0,
    /** 5.83: takip resmi — klipId'deki videonun izlenen noktası (kaynak ms, kaynak kare 0…1). izX/izY: resmin merkezinin noktaya uzaklığı (kare oranı);
     *  kw: büyüme 1 iken genişlik. izBuyu: nesne yaklaşınca resim de büyür. Poz: IzHesap.poz. */
    val iz: List<TakipNokta> = emptyList(), val izX: Float = 0f, val izY: Float = 0f, val izBuyu: Boolean = true,
) {
    val takipli: Boolean get() = iz.isNotEmpty() && bagli
    val hareketli: Boolean get() = kareDizin.isNotEmpty() && kareSayi > 0
    val bagli: Boolean get() = klipId.isNotEmpty() && kw > 0f && !hareketli
}

/** Çok katmanlı düzenleme: serbest katman (metin | gorsel | cikartma | ses). Listedeki sıra = alttan üste.
 *  Zamanlar zaman çizelgesi ms'si. Konum kare içinde 0…1 (merkez). */
@Serializable
data class KatmanOge(
    val id: String = yeniId(),
    val tur: String = "metin",
    val ad: String = "",
    val basMs: Long = 0, val sonMs: Long = 4000,
    val yol: String = "",                 // gorsel: uygulama içi dosya · ses: içerik adresi (uri)
    val metin: String = "",               // metin ya da çıkartma (emoji)
    val renk: Long = 0xFFFFFFFF, val kutu: Boolean = false,
    val x: Float = 0.5f, val y: Float = 0.5f,
    val olcek: Float = 0.35f,             // gorsel/çıkartma: karenin genişliğine oran · metin: yazı boyu (kısa kenara oran)
    val aci: Float = 0f,                  // saat yönünde derece
    val opaklik: Float = 1f,
    val gizli: Boolean = false, val kilitli: Boolean = false,
    /** 3.76: bağlı olduğu klip (boş = bağlı değil). Araya klip eklenince / sıra değişince katman klibiyle birlikte kayar. */
    val klipId: String = "",
    /** 3.77: harf biçimi (yazılarda, çizimde uygulanır — klavye ve sesle yazma dahil): "" olduğu gibi · cumle · bas (Baş Harfler) · buyuk · kucuk */
    val harf: String = "",
    val anim: String = "solma",           // yok | solma | kay | buyu | zipla  (giriş ve çıkış)
    val filtre: String = "yok",           // yok | sb | sepya | canli | soguk | sicak
    val kirpL: Float = 0f, val kirpT: Float = 0f, val kirpR: Float = 0f, val kirpB: Float = 0f,
    val ses: Float = 1f, val hiz: Float = 1f, val kaynakBasMs: Long = 0, val kaynakSureMs: Long = 0,
    /** 5.24: ses katmanı — başta yavaşça açılır / sonda yavaşça kısılır (ms; çizelgedeki köşe tutamaçları) */
    val sesGirisMs: Long = 0, val sesCikisMs: Long = 0,
    /** metin stili (3.42): duz | baslik | konum | altbant | etiket. 2. satır (\n sonrası) stilli yazılarda küçük alt satırdır. */
    val stil: String = "duz",
    /** 3.46: katmanın altyazısı — katmanın hemen altında çizilir, katmanla birlikte taşınır/büyür (altyapı). */
    val altyazi: String = "",
    /** 3.47: yalnız çizelgede satırı gizle (videoda görünür/çalar). Gerçek gizleme `gizli`. */
    val satirGizli: Boolean = false,
    /** 3.52: ses katmanı (müzik olarak eklenen) — videoda ses/konuşma varken otomatik kısılır */
    val otoKis: Boolean = true,
    /** 3.92: şablon yazı (stil r_*) parçaları gelirken efekt sesi (vuuş · pop) */
    val efektSes: Boolean = true,
    /** 4.73: ikinci alan — şablon yazıda (r_*) vurgu bantları (| ile ayrı), giriş başlığı stilinde (g_*) alt satır. */
    val alt: String = "",
    /** 5.74: kapatılmadan önceki ses düzeyi */
    val oncekiSes: Float = 0f,
) {
    val gorsel: Boolean get() = tur != "ses"
}

@Serializable
data class Proje(
    val id: String = yeniId(),
    val ad: String = "Yeni video",
    val olusturma: Long = System.currentTimeMillis(),
    val guncelleme: Long = System.currentTimeMillis(),
    val bicim: String = "16:9",     // 16:9 | 9:16 | 1:1
    /** Boş YouTube projesi (3.30): varsayılan ayarlar (giriş, abone, kapanış, kadraj, hareket) kendiliğinden uygulanmaz. */
    val bos: Boolean = false,
    val klipler: List<Klip> = emptyList(),
    val muzik: Muzik? = null,
    val sesler: List<SesKaydi> = emptyList(),
    val logo: Logo? = null,
    val gecis: Gecis = Gecis(),
    val giris: Giris = Giris(),
    val hatirlatici: Hatirlatici = Hatirlatici(),
    val kapanis: Kapanis = Kapanis(),
    val ozet: Ozet = Ozet(),   // 4.42
    val fragman: Fragman = Fragman(),   // 4.85
    val altyazilar: List<Altyazi> = emptyList(),
    val altyaziStil: AltyaziStil = AltyaziStil(),
    val kapak: Kapak = Kapak(),
    val nesneler: List<Nesne> = emptyList(),
    /** Prompter (kayan yazı) metni ve ayarları */
    val okumaMetni: String = "", val okumaHiz: Float = 40f, val okumaBoy: Float = 34f,
    /** 4.05: Yüzler › Yüzleri otomatik bul — açıkken bütün fotoğraflarda (sonradan eklenenler dahil) yüz turu kendiliğinden kurulur. */
    val yuzOto: Boolean = false,
    /** Arşivlenen proje ana listede görünmez (Arşiv bölümünde durur). */
    val arsiv: Boolean = false,
    /** Serbest katmanlar (çok katmanlı düzenleme) — sıra alttan üste. */
    val katmanlar: List<KatmanOge> = emptyList(),
    /** 5.80: boş (Reels) projede sonradan eklenen klipler de kadrajı doldurur. */
    val doldurHep: Boolean = false,
) {
    /** 5.80: kendi varsayılanları olan boş dikey proje (ReelsVarsayilan). */
    val reels: Boolean get() = bos && bicim == "9:16"
    /** Yalnız kliplerin süresi */
    val klipMs: Long get() = klipler.indices.sumOf { zKlip(it).sureMs }

    /** Üst üste binen (yumuşak) geçişte klip i ile sonraki arasındaki örtüşme (ms). Videoyu bu kadar kısaltır. */
    /** Klip i ile sonraki (ya da kapanış) arasındaki geçiş: klibe seçilmişse o, yoksa projenin geçişi. */
    fun gecisAt(i: Int): Gecis = if (i in logoGecisAralari()) gecis.copy(tur = "yok")   // 3.73: logo geçişinde kesme (logo örter)
        else klipler.getOrNull(i)?.let { k -> if (k.fragman) gecis.copy(tur = fragman.gecis, sureMs = fragman.gecisMs) else k.gecis?.let { gecis.copy(tur = it) } } ?: gecis   // 4.89: fragmanın ayrı geçişi

    /** 3.82: geçiş logosunun dosyası: kendi seçilen logo, yoksa köşe logosu. */
    val gecisLogoYol: String get() = gecis.logoYol.ifEmpty { logo?.yol ?: "" }

    /** 3.82: logo geçişinin yapıldığı klip araları (i = klip i ile i+1 arası): 15. saniyeye, ortaya ve bitime 15 sn kalaya EN YAKIN
     *  klip arası (kesme logonun tam ekranda olduğu ana denk gelir). Ham klip süreleriyle hesaplanır (örtüşme hesabıyla döngü olmaz).
     *  Kısa videoda yerler çakışırsa daha az logo olur. Standart geçişler / Tümüne uygula bunları değiştirmez. */
    fun logoGecisAralari(): Set<Int> = logoPlani().mapNotNull { it.second }.toSet()

    /** 3.88: logo geçişi planı (ham klip süreleriyle; örtüşme hesabına bağlı değil → döngü yok). Her öğe: (hedef an ms, oturduğu klip arası ya da null).
     *  Matematik: T = video süresi. Logo girişten (giriş açıksa giriş süresi + 0,5 sn, en az 4 sn) sonra ve bitime 4 sn kalana kadar konur.
     *   - bos (baş·orta·son): 15 sn, T/2, T−15 sn (T < 25 sn ise yalnız T/2)
     *   - orta: T/2
     *   - aralik A sn: A, 2A, 3A, … (T−4 sn'ye kadar)
     *   - adet N: T·k/(N+1), k = 1…N (eşit aralık)
     *  Yakala açıksa her hedef ±3 sn içindeki en yakın klip arasına oturur (o arada kesme yok, logo tam ekrandayken klip değişir); yoksa klibin
     *  ortasında üstte belirir. Logolar arası en az 6 sn (2,8 sn'lik logo üst üste binmez). */
    fun logoPlani(): List<Pair<Long, Int?>> {
        if (!gecis.logo || gecisLogoYol.isEmpty() || klipler.isEmpty()) return emptyList()
        val n = klipler.size - 1
        val sinir = LongArray(n.coerceAtLeast(0)); var t = 0L
        for (i in 0 until n) { t += klipler[i].sureMs; sinir[i] = t }
        val top = klipler.sumOf { it.sureMs }
        val ilk = maxOf(4_000L, if (giris.acik) giris.sureMs + 500 else 0L)
        val son = top - 4_000L
        if (son <= ilk) return emptyList()
        // 5.54 KÖK NEDEN (Ahmet: "logo başlıktan sonra açılıyor, 3–5 sn sonra tekrar açılıyor"): plan, büyük logonun açılışta (Logo büyüyerek) ya da
        // fragman sonundaki açılış yazısında zaten geldiğini bilmiyordu; ilk geçiş logosu 15 sn hedefinden ±3 sn kayıp hemen ardına düşüyordu.
        // Artık logo zaten görünen her yerin (başlık dahil) 20 sn çevresine geçiş logosu konmaz.
        val yasak = ArrayList<LongRange>()
        if (giris.logoBuyu) yasak += 0L..(GirisEfekt.baslikBas(giris) + (if (giris.acik) giris.sureMs else 0L) + LOGO_ARA)
        val f0 = klipler.indexOfFirst { it.fragman }
        if (f0 >= 0 && fragman.logo && fragman.baslaAcik && fragman.basla.isNotBlank()) {
            var fSon = f0; while (fSon < klipler.size && klipler[fSon].fragman) fSon++
            val b = klipler.take(fSon).sumOf { it.sureMs } + GirisEfekt.BASLA_GEC   // ham süreler (zKlip burada kullanılamaz: örtüşme → plan döngüsü)
            yasak += (b - LOGO_ARA)..(b + GirisEfekt.baslaSure(fragman) + LOGO_ARA)
        }
        fun uygun(x: Long) = x in ilk..son && yasak.none { x in it }
        val enAzAra = if (gecis.logoPlan == "aralik") 6_000L else LOGO_ARA   // "aralik"ta süreyi kullanıcı seçer
        val ham: List<Long> = when (gecis.logoPlan) {
            "orta" -> listOf(top / 2)
            "aralik" -> { val a = gecis.logoAralikSn.coerceIn(5, 600) * 1000L; generateSequence(a) { it + a }.takeWhile { it <= son }.toList() }
            "adet" -> { val k = gecis.logoAdet.coerceIn(1, 12); (1..k).map { top * it / (k + 1) } }
            else -> if (top < 25_000) listOf(top / 2) else listOf(15_000L, top / 2, top - 15_000L)
        }
        val sonuc = ArrayList<Pair<Long, Int?>>()
        val kullanilan = HashSet<Int>()
        for (h0 in ham) {
            var h = h0.coerceIn(ilk, son)
            repeat(yasak.size) { yasak.firstOrNull { r -> h in r }?.let { r -> h = r.last + 1 } }   // yasak yere düşen hedef onun hemen sonrasına kayar
            if (!uygun(h)) continue
            val yak = if (gecis.logoYakala) (0 until n).filter { it !in kullanilan && uygun(sinir[it]) && kotlin.math.abs(sinir[it] - h) <= 3_000 }.minByOrNull { kotlin.math.abs(sinir[it] - h) } else null
            val an = yak?.let { sinir[it] } ?: h
            if (sonuc.any { kotlin.math.abs(it.first - an) < enAzAra }) continue
            if (yak != null) kullanilan += yak
            sonuc += an to yak
        }
        return sonuc.sortedBy { it.first }
    }

    /** 3.73: logo geçişlerinin anları (zaman çizelgesi ms; logonun tam ekranda olduğu an). Klip arasına oturanlar gerçek kesme anında. */
    fun logoGecisAnlari(): List<Long> {
        val plan = logoPlani(); if (plan.isEmpty()) return emptyList()
        val kesme = HashMap<Int, Long>(); var t = 0L
        for (i in klipler.indices) { t += zKlip(i).sureMs; kesme[i] = t }
        return plan.map { (an, ara) -> if (ara != null) kesme[ara] ?: an else an }
    }

    fun ortusme(i: Int): Long {
        val g = gecisAt(i)
        if (!g.cakisma || i !in klipler.indices) return 0
        val sonraki = if (i + 1 < klipler.size) klipler[i + 1].sureMs else if (kapanis.acik) kapanis.sureMs else return 0
        val bA = if (klipler[i].fragman) 2 else 3; val bS = if (klipler.getOrNull(i + 1)?.fragman == true) 2 else 3   // 4.89: kısa fragman kesitlerinde geçiş yarıya kadar uzayabilir
        val t = minOf(g.sureMs, klipler[i].sureMs / bA, sonraki / bS)
        return if (t >= 150) t else 0
    }

    /** Zaman çizelgesindeki hâli: sonu örtüşme kadar kısa (son kısmı üst katmanda gelen klibin üstünde solar). */
    fun zKlip(i: Int): Klip {
        val k = klipler[i]; val t = ortusme(i)
        return if (t == 0L) k else if (k.foto) k.copy(fotoSureMs = k.fotoSureMs - t) else k.copy(sonMs = k.sonMs - t)
    }
    /** Kapanış kartı varsa onunla birlikte videonun tamamı */
    val kapanisMs: Long get() = if (kapanis.acik && klipler.isNotEmpty()) kapanis.sureMs else 0L
    val toplamMs: Long get() = klipMs + kapanisMs
}


/** 3.83: yüz gizlemede bir yüzün bir andaki yeri. ms: kaynak dosyada zaman (fotoğrafta 0); x, y: yüz merkezi (0…1);
 *  w, h: yüz kutusunun eni/boyu (karenin eni/boyu oranı); aci: başın yana eğimi (derece). */
@Serializable
data class YuzIz(val ms: Long, val x: Float, val y: Float, val w: Float, val h: Float, val aci: Float = 0f)

/** 3.83: takip edilen bir yüz (videoda kare kare iz; fotoğrafta tek iz). olcek: bulanık alanın büyüklüğü çarpanı. elle: kullanıcı ekledi. */
@Serializable
data class GizliYuz(val id: Int, val izler: List<YuzIz>, val olcek: Float = 1f, val elle: Boolean = false, val resim: String = "")

/** 3.83: Düzenle › Klip › Yüz gizle. secili: bulanıklaşacak yüzler (yalnız seçilenler). guc: bulanıklık gücü 0…1. */
@Serializable
data class YuzGizle(val yuzler: List<GizliYuz> = emptyList(), val secili: Set<Int> = emptySet(), val guc: Float = 0.7f, val arandi: Boolean = false)

/** 4.29: klibin bütün filtreleri tek kodda ("a:0.80|b:0.15"; yoksa "yok") — LUT, önizleme ve dışa aktarma aynı kodu kullanır. */
val Klip.filtreKod: String get() {
    val l = (if (filtre != "yok" && filtreGuc > 0.001f) listOf(filtre to filtreGuc) else emptyList()) + ekFiltreler.filter { it.value > 0.001f && it.key != filtre }.toList()
    return if (l.isEmpty()) "yok" else l.joinToString("|") { "${it.first}:${"%.3f".format(java.util.Locale.US, it.second)}" }
}
val Klip.filtreAcik: Boolean get() = filtreKod != "yok"

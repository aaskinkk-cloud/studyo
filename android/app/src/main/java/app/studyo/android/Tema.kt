package app.studyo.android

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Renkler. Gece (koyu) teması varsayılan; gündüz ve 3.63 siyah-beyaz (VITA tarzı) temalar ⋯ menüsünden seçilir ve hatırlanır. Önceki temalar silinmedi. */
object Renk {
    /** 0 = gece (varsayılan), 1 = gündüz, 2 = siyah-beyaz, 3 = Karanlık Oda (3.84: Karanlık Oda + Kareden Videoya'nın ortak görünümü:
     *  grafit zemin, kehribar vurgu, sıcak kırık beyaz yazı; ana sayfa o uygulamaların düzeninde). */
    var tema by mutableIntStateOf(0)
    /** 5.10: 5 = Açık tema (Ahmet'in isteği) — InShot temasının düzeni ve renk paleti, açık zemin; yazı ve simgeler koyu. Koyu tema (4) aynen durur. */
    /** 5.11: 6 = Ambiyans (zemin seçili klibin baskın renginden türeyen koyu ton), 7 = Kağıt (krem, sıcak), 8 = Pastel (bölüm renkleri).
     *  Kağıt ve Pastel açık temanın düzeniyle çalışır (acik = true); Ambiyans koyu temanın düzeniyle. */
    val acik get() = tema == 5 || tema == 7 || tema == 8
    val pastel get() = tema == 8
    val gunduz get() = tema == 1 || acik
    /** 3.91: 4 = InShot (koyu grafit, gri/beyaz simgeler, turkuaz vurgu) — VITA düzeniyle (sb) aynı yerleşim. */
    val sb get() = tema == 2 || tema >= 4
    val ko get() = tema == 3
    val ins get() = tema >= 4
    private fun s(gece: Long, gun: Long, sbr: Long, kor: Long, ins: Long, ack: Long = gun) = Color(when (tema) { 1 -> gun; 2 -> sbr; 3 -> kor; 4, 6 -> ins; 5, 7, 8 -> ack; else -> gece })
    /** 5.11: yeni temaların ana renkleri — 0 zemin, 1 kart, 2 kart2, 3 çizgi, 4 yazı, 5 soluk */
    private fun ozel(i: Int): Color? = when (tema) {
        6 -> ambRenkler[i]
        7 -> Color(longArrayOf(0xFFF3ECDF, 0xFFFFFBF3, 0xFFEAE1D0, 0xFFD9CDB8, 0xFF3A2E22, 0xFF7D6E5C)[i])
        8 -> bolumRenk.let { c -> when (i) {
            0 -> lerp(Color(0xFFF3F4F6), c, 0.10f); 1 -> lerp(Color.White, c, 0.06f); 2 -> lerp(Color(0xFFEFF1F4), c, 0.18f)
            3 -> lerp(Color(0xFFDDE0E5), c, 0.32f); 4 -> Color(0xFF1E2128); else -> Color(0xFF5F6673) } }
        else -> null
    }
    val zemin get() = ozel(0) ?: s(0xFF121A21, 0xFFF2F5F8, 0xFF000000, 0xFF0F1213, 0xFF1C1C1C, 0xFFF3F4F6)
    val kart get() = ozel(1) ?: s(0xFF1B2833, 0xFFFFFFFF, 0xFF141414, 0xFF171B1D, 0xFF252525, 0xFFFFFFFF)
    val kart2 get() = ozel(2) ?: s(0xFF243444, 0xFFE6ECF1, 0xFF242424, 0xFF21262A, 0xFF2F2F2F, 0xFFEFF1F4)
    val cizgi get() = ozel(3) ?: s(0xFF2E4153, 0xFFC5D1DB, 0xFF343434, 0xFF2D3337, 0xFF3A3A3A, 0xFFDDE0E5)
    val yazi get() = ozel(4) ?: s(0xFFE6EDF3, 0xFF15212C, 0xFFFFFFFF, 0xFFE8E6E0, 0xFFFFFFFF, 0xFF1E2128)
    val soluk get() = ozel(5) ?: s(0xFF8AA0B2, 0xFF5A6E80, 0xFF9E9E9E, 0xFF8A939A, 0xFF9A9A9A, 0xFF6B7280)

    /** 5.11 Ambiyans: seçili klibin baskın rengi → koyu, doygunluğu sınırlı zemin tonları (yazılar hep okunur). Editör yumuşak geçişle günceller. */
    var ambRenkler by mutableStateOf(ambHesapla(Color(0xFF3A5068)))
    fun ambAyarla(c: Color) { ambRenkler = ambHesapla(c) }
    private fun ambHesapla(c: Color): List<Color> {
        val h = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), h)
        val s2 = (h[1] * 0.6f).coerceAtMost(0.4f)
        fun t(v: Float, sk: Float = 1f) = Color.hsv(h[0], (s2 * sk).coerceIn(0f, 1f), v)
        return listOf(t(0.11f), t(0.155f), t(0.205f, 0.95f), t(0.30f, 0.85f), Color(0xFFF4F4F4), t(0.70f, 0.35f))
    }
    /** Küçük resmin baskın rengi: doygun ve parlak pikseller ağır basar (gri alanlar zemini soldurmasın). */
    fun baskin(b: android.graphics.Bitmap): Color {
        val w = b.width; val hh = b.height; val px = IntArray(w * hh); b.getPixels(px, 0, w, 0, 0, w, hh)
        var r = 0.0; var g = 0.0; var bl = 0.0; var top = 0.0; val hsv = FloatArray(3)
        for (q in px) { android.graphics.Color.colorToHSV(q, hsv); val a = 0.05 + hsv[1] * hsv[2]
            r += a * ((q shr 16) and 255); g += a * ((q shr 8) and 255); bl += a * (q and 255); top += a }
        if (top <= 0.0) return Color(0xFF3A5068)
        return Color((r / top / 255).toFloat(), (g / top / 255).toFloat(), (bl / top / 255).toFloat())
    }

    /** 5.11 Pastel: açık bölümün rengi (zemin, kart ve çizgilere hafifçe siner); alt menü haplarının renkleri. */
    var bolumRenk by mutableStateOf(Color(0xFFB9A3E3))
    fun bolumPastel(anahtar: String): Color = Color(when (anahtar) {
        "duzenle" -> 0xFFB9A3E3; "nesne" -> 0xFFF2B49A; "gorunum" -> 0xFF9FD3AE; "hazirb" -> 0xFF9EC3EE; "katman" -> 0xFFF3D27A
        "renk" -> 0xFFF2A7B5; "efekt" -> 0xFF9AD6D2; "ses" -> 0xFFC2B4F0; "metin" -> 0xFFF5C08C; else -> 0xFFB9C3D0 })
    /** Renkli hap yazısı: açık zeminli temalarda rengin koyulaştırılmışı (soluk kalmasın), koyuda rengin kendisi. */
    fun cipYazi(c: Color): Color = if (acik) lerp(c, Color(0xFF1E2128), 0.62f) else c

    /** 5.10: zaman çizelgesinin zemini ve çubuk yazıları (açık temada açık zemin, koyu yazı) · 5.11: yeni temalarda kendi tonları */
    val cizelgeZemin get() = when { tema == 5 -> Color(0xFFF7F8FA); acik -> lerp(zemin, kart, 0.5f); tema == 6 -> lerp(zemin, Color.Black, 0.25f); else -> Color(0xFF14191E) }
    /** 5.11: önizleme alanının (videonun dışında kalan yerin) zemini */
    val onizZemin get() = when { tema == 5 -> Color(0xFFE7E9ED); acik -> kart2; tema == 6 -> lerp(zemin, Color.Black, 0.3f); else -> Color(0xFF1C1E22) }
    val cubukYazi get() = if (acik) Color(0xFF1E2128) else Color.White
    /** 4.01: InShot temasında vurgu rengi (Ayarlar › Tema rengi; varsayılan turkuaz). Yalnız turkuaz olan yerler değişir. */
    var vurgu by mutableStateOf(0xFF3FC1B8L)
    val VURGULAR = listOf(0xFF3FC1B8L to "Turkuaz", 0xFF4C8DF6L to "Mavi", 0xFF9B7BF7L to "Mor", 0xFF4CC38AL to "Yeşil",
        0xFFF5A524L to "Turuncu", 0xFFEF5350L to "Kırmızı", 0xFFEC6FA5L to "Pembe", 0xFFF2C94CL to "Sarı", 0xFFE6E6E6L to "Beyaz")
    /** 4.26 KÖK NEDEN ("tema rengine tıklıyorum, değişmiyor"): seçilen renk yalnız InShot temasında kullanılıyordu. Artık her temada:
     *  elle renk seçilince o renk geçerli; "Tema" seçeneği temanın kendi rengine döndürür. */
    var vurguElle by mutableStateOf(false)
    fun vurguSec(ctx: Context, v: Long) { vurgu = v; vurguElle = true; ctx.getSharedPreferences("ayar", 0).edit().putLong("vurguIns", v).putBoolean("vurguElle", true).apply() }
    fun vurguTema(ctx: Context) { vurguElle = false; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("vurguElle", false).apply() }
    /** 5.10: seçilen paletin rengi; açık temada çok açık renkler (sarı, beyaz) beyaz zeminde okunsun diye koyulaştırılır. */
    private val vurguR: Color get() {
        val c = Color(vurgu); if (!acik) return c
        val l = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return when { l > 0.85f -> Color(0xFF3D424B); l > 0.68f -> Color(c.red * 0.82f, c.green * 0.82f, c.blue * 0.82f); else -> c }
    }
    private val vurguKoyu get() = vurguR.let { 0.299f * it.red + 0.587f * it.green + 0.114f * it.blue } > 0.55f
    /** 5.11 KÖK DÜZELTME: açık temada koyulaştırılan vurgu videonun üstünde gri/siyah kalıyordu (oynat, numaralar, tutamaçlar).
     *  Videonun üstündeki her şey paletin ham rengini kullanır; koyu temalarda turuncu ile aynıdır. */
    val vurguV get() = if (ins || vurguElle) Color(vurgu) else turuncu
    val turuncu get() = if (ins || vurguElle) vurguR else s(0xFFF5A524, 0xFFEE9A0C, 0xFFFFFFFF, 0xFFF0993C, 0xFF3FC1B8)
    val turuncuM get() = if (ins || vurguElle) Color(if (vurguKoyu) 0xFF0E1414 else 0xFFFFFFFF) else s(0xFF1B1204, 0xFF1B1204, 0xFF000000, 0xFF1B1206, 0xFF06201E)
    val turkuaz get() = if (ins || vurguElle) vurguR else s(0xFF2EC5D3, 0xFF0E9FAD, 0xFFD6D6D6, 0xFF6CB8AC, 0xFF3FC1B8)
    val kirmizi get() = s(0xFFEF5350, 0xFFD93A36, 0xFFEF5350, 0xFFE0645A, 0xFFEF5350, 0xFFE5484D)
    val yesil get() = s(0xFF4CC38A, 0xFF16915A, 0xFF4CC38A, 0xFF7FD3A1, 0xFF4CC38A, 0xFF2E9E6A)

    /** Siyah-beyaz temada renkli simge tonları beyaza döner (5.10: açık temada koyu griye); diğer temalarda renk aynen kalır. */
    fun tonla(c: Color): Color = if (sb) Color(if (tema == 7) 0xFF4A3B2C else if (acik) 0xFF3D424B else if (ins) 0xFFDADADA else 0xFFEDEDED) else c

    fun yukle(ctx: Context) {
        val sp = ctx.getSharedPreferences("ayar", 0)
        tema = sp.getInt("tema", if (sp.getBoolean("gunduz", false)) 1 else 0).coerceIn(0, 4)
        vurgu = sp.getLong("vurguIns", 0xFF3FC1B8L)
        vurguElle = sp.getBoolean("vurguElle", false)
        // 3.91 (Ahmet'in isteği): InShot renkleri ve düğmeleri temel tema — bir kez geçilir; önceki temalar seçilebilir
        if (!sp.getBoolean("temaIns1", false)) { tema = 4; sp.edit().putInt("tema", 4).putBoolean("gunduz", false).putBoolean("temaIns1", true).apply() }
        tema = sp.getInt("tema", 4).let { if (it in 5..8) it else 4 }   // 4.62: tek tema InShot · 5.10: açık tema · 5.11: Ambiyans, Kağıt, Pastel
    }
    fun sec(ctx: Context, t: Int) { tema = t.coerceIn(0, 8); ctx.getSharedPreferences("ayar", 0).edit().putInt("tema", tema).putBoolean("gunduz", tema == 1).apply() }
    fun degistir(ctx: Context) = sec(ctx, if (tema == 1) 0 else 1)
}

/** Editör düzeni: sade (önizleme hep büyük, InShot gibi) varsayılan; önceki düzen ⋯ menüsünden seçilebilir. */
object Duzen {
    /** Alt başlıklar: false = simge üstte + küçük yazı (varsayılan), true = önceki yazılı haplar. */
    var yaziliMenu by mutableStateOf(false)
    /** Önizlemenin ekran yüksekliğine oranı (tutamaçla %10–75; çift dokunuş = %50). Yukarı sürükleyerek video küçültülür, ayar alanı büyür. */
    var onizlemeOran by mutableFloatStateOf(0.5f)
    const val ORAN_EN_AZ = 0.10f
    const val ORAN_EN_COK = 0.85f   // 4.11: daha esnek (önceden %75)
    /** 4.11: tutamaçla elle boy verildiyse proje açılışında / ekrana dönüşte videonun oranına yeniden oturtulmaz (çift dokunuş = yeniden oturt). */
    var elleOran by mutableStateOf(false)
    fun oranKaydet(ctx: Context) { ctx.getSharedPreferences("ayar", 0).edit().putFloat("onizlemeOran2", onizlemeOran).putBoolean("elleOran", elleOran).apply() }
    /** 4.59: "Panel videonun üstüne açılsın" — açıkken tutamaç önizlemeyi küçültmez; alttaki menüler videonun üstüne doğru çekilir (ustCek dp). Kapalıyken eski davranış. */
    var ustPanel by mutableStateOf(false)
    var ustCek by mutableFloatStateOf(0f)
    fun ustKaydet(ctx: Context) { ctx.getSharedPreferences("ayar", 0).edit().putBoolean("ustPanel", ustPanel).putFloat("ustCek", ustCek).apply() }
    fun yukle(ctx: Context) {
        val sp = ctx.getSharedPreferences("ayar", 0)
        // 4.23: 4.20'ye dönüş. Menüleri bozan eski "yazılı" düzen seçimi açık kaldıysa bir kez kapatılır (4.21/4.22'nin "renkli" ayarı da sıfırlanır)
        if (sp.getBoolean("yaziliMenu", false)) sp.edit().putBoolean("yaziliMenu", false).putString("menuStil", "renkli").apply()   // 4.24: yazılı isteği = renkli görünüm
        yaziliMenu = false
        onizlemeOran = sp.getFloat("onizlemeOran2", 0.5f).coerceIn(ORAN_EN_AZ, ORAN_EN_COK)
        elleOran = sp.getBoolean("elleOran", false)
        ustPanel = sp.getBoolean("ustPanel", false)
        ustCek = sp.getFloat("ustCek", 0f).coerceAtLeast(0f)
        katmanYuk = sp.getFloat("katmanYuk", 240f).coerceIn(120f, 560f)
        cizelgePps = sp.getFloat("cizelgePps", 48f).coerceIn(4f, 400f)
        seritGizli = sp.getBoolean("seritGizli", false)
        kontrolUstte = sp.getBoolean("kontrolUstte4", false)   // 3.72 · 5.43 (Ahmet: "kontroller varsayılan olarak alt menüye bitişik"): varsayılan videonun altında
        anaStudyo = false   // 4.62 (deneme): tek ana sayfa (Stüdyo · Video düzenleyici); mavi-turuncu ana sayfa seçeneği kaldırıldı
        altUstte = sp.getBoolean("altUstte", true)
        kesilenEski = sp.getBoolean("kesilenEski", false)
        cipTekSatir = sp.getBoolean("cipTekSatir", false)
        sp.getString("yuzBekle", null)?.split(',')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 5 }?.forEachIndexed { i, v -> yuzBekle[i] = v }
        elektrikBulanik = sp.getBoolean("elektrikBulanik", false)   // 4.45
        hazirEski = false   /* 4.62: önceki yerleşim seçeneği kaldırıldı */ && sp.getBoolean("hazirEski", false)   // 4.46
        hazirRenkte = false   /* 4.62: önceki yerleşim seçeneği kaldırıldı */ && sp.getBoolean("hazirRenkte", false)   // 4.61
        cipRenkli = sp.getBoolean("cipRenkli", true)   // 4.47
        logoKutupEski = false   /* 4.62: önceki yerleşim seçeneği kaldırıldı */ && sp.getBoolean("logoKutupEski", false)   // 4.49
        yuzBekleEski = false   /* 4.62: önceki yerleşim seçeneği kaldırıldı */ && sp.getBoolean("yuzBekleEski", false)   // 4.50
        menuSekme = sp.getBoolean("menuSekme", false)   // 4.52
        menuRay = sp.getBoolean("menuRay", false)   // 4.53
        nesneHerYerden = false   /* 4.62: önceki yerleşim seçeneği kaldırıldı */ && sp.getBoolean("nesneHerYerden", false)   // 4.54
        isikTeshis = sp.getBoolean("isikTeshis2", false)   // 4.31: kök neden bulundu, ölçüm varsayılan kapalı
        menuOlcek = sp.getFloat("menuOlcek", 0.92f).coerceIn(0.7f, 1.2f)
        menuStil = sp.getString("menuStil", "ikisi") ?: "ikisi"
        oynaticiTema = sp.getBoolean("oynaticiTema2", true)   // 4.19: varsayılan tema renginde
        kutulu = true   // 5.04 · 5.46: seçenek kaldırıldı (Ahmet onayı) — önceden kapatılmış olsa da hep kutulu
        girisIki = sp.getBoolean("girisIki", true)   // 5.48
        oynaticiSade = sp.getBoolean("oynaticiSade", false)
        hizliGizli = sp.getBoolean("hizliGizli", false); hizliYer = sp.getString("hizliYer", "oto") ?: "oto"
        duzenleSade = sp.getBoolean("duzenleSade", true)   // 4.06: sabit Düzenle sade (çerçevesiz); eski kutulu görünüm Ayarlar'da seçenek
        duzenleSabit = true   // 4.01: Sabitle düğmesi kaldırıldı — Düzenle hep sabit   // 3.89: Düzenle düğmesi varsayılan sabit (yalnız düğme)
    }
    fun degistir(ctx: Context) { yaziliMenu = !yaziliMenu; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("yaziliMenu", yaziliMenu).apply() }
    /** Katman bölümündeki çok satırlı çizelgenin yüksekliği (dp; tutamaçla 120–560, çift dokunuş = 240). */
    var katmanYuk by mutableFloatStateOf(240f)
    fun katmanYukKaydet(ctx: Context) { ctx.getSharedPreferences("ayar", 0).edit().putFloat("katmanYuk", katmanYuk).apply() }
    /** Çok satırlı çizelgenin yakınlığı (dp / saniye; iki parmakla değişir). */
    var cizelgePps by mutableFloatStateOf(48f)
    fun ppsKaydet(ctx: Context) { ctx.getSharedPreferences("ayar", 0).edit().putFloat("cizelgePps", cizelgePps).apply() }
    /** 3.71: siyah-beyaz temada oynatma kontrolleri videonun üstünde mi (şeffaf) yoksa altında mı (VITA satırı). */
    var kontrolUstte by mutableStateOf(true)
    fun kontrolDegis(ctx: Context) { kontrolUstte = !kontrolUstte; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("kontrolUstte4", kontrolUstte).apply() }
    /** 3.85: ana sayfa web Stüdyo görünümünde mi (açık zemin, mavi/turuncu kartlar, alt gezinme). false = önceki ana sayfalar. */
    var anaStudyo by mutableStateOf(true)
    /** 4.06: sabit Düzenle düğmesi — true: sade (diğer menüler gibi, ayırıcı çizgiyle), false: önceki kutulu, renkli çerçeveli görünüm. */
    var duzenleSade by mutableStateOf(true)
    /** 4.14: alt menüler küçük satır olarak üstte (başında bölüm adı sabit), ana menü altta serbest ve seçili bölüm renkli. false = önceki düzen (alt menüler ana menünün yerinde). */
    var altUstte by mutableStateOf(true)
    /** 4.15: Kesilenler'in önceki liste görünümü (seçenek). */
    var kesilenEski by mutableStateOf(false)
    /** 4.16: sayfa çipleri — false (varsayılan) = ayrı satır (4.14 düzeni), true = alt menü satırında tek satır (4.15). */
    var cipTekSatir by mutableStateOf(false)
    /** 4.39: yüz turunda durakta bekleme (sn) — 1…5 kişi (5 = 5 ve fazlası). Varsayılan 2 · 2 · 3 · 4 · 5. */
    val yuzBekle = mutableStateListOf(2f, 2f, 3f, 4f, 5f)
    fun yuzBekleSn(kisi: Int): Float = yuzBekle[(kisi.coerceIn(1, 5)) - 1]
    fun yuzBekleKaydet(ctx: Context) { ctx.getSharedPreferences("ayar", 0).edit().putString("yuzBekle", yuzBekle.joinToString(",")).apply() }
    /** 4.30: geçiş aydınlanması teşhisi — öğe sınırlarında parlaklığı Kayıt'a yazar (sorun çözülünce kaldırılacak). */
    var isikTeshis by mutableStateOf(false)
    /** 4.45: elektrik ışığında eski bulanık ışıma (BlurMaskFilter, her karede yazılımla bulanıklaştırma — 4K'da dışa aktarmayı çok yavaşlatır). Kapalı = katmanlı hızlı ışıma. */
    @Volatile var elektrikBulanik = false
    /** 4.46: açık = önceki yerleşim (Paket ve Hazır Görünüm'ün alt menüsü); kapalı = ana menüde ayrı "Hazır" bölümü. */
    var hazirEski by mutableStateOf(false)
    /** 4.61: Renk hazır ayarları Renk menüsünde (önceki yerleşim). Kapalı (varsayılan) = Efekt › Filtre'de, filtrelerin üstünde. */
    var hazirRenkte by mutableStateOf(false)
    /** 4.47: alt menünün yanındaki sayfa düğmeleri renkli + simgeli (kapalı = önceki tek renk görünüm). */
    var cipRenkli by mutableStateOf(true)
    /** 4.49: açık = logo kütüphanesi Yayın › Logo'da (önceki); kapalı = Hazır › Açılış efektleri'nde. */
    var logoKutupEski by mutableStateOf(false)
    /** 4.50: açık = yüz turu bekleme süreleri Yayın › Ayarlar'da (önceki); kapalı = Nesne › Yüzler › Yüz turu'nda. */
    var yuzBekleEski by mutableStateOf(false)
    /** 4.52: menü düzeni C — alt menü ve sayfa düğmeleri panelin başında sekme olarak; altta yalnız ana menü. */
    var menuSekme by mutableStateOf(false)
    /** 4.53: menü düzeni E — ana menü solda dikey ray, alt menü ve sayfa düğmeleri panelin üstünde. */
    var menuRay by mutableStateOf(false)
    /** 4.54: açık = seçili kesilen nesne ekranın her yerinden sürüklenir (önceki); kapalı = boş yer görüntüyü kaydırır. */
    @Volatile var nesneHerYerden = false
    /** 4.17: menü boyutu (ana menü, alt menü, sayfa düğmeleri): 0,85 küçük · 0,92 orta (varsayılan, bir tık küçük) · 1 büyük · 1,1 daha büyük. */
    var menuOlcek by mutableFloatStateOf(0.92f)
    /** 4.18: menü görünümü — "ikisi" (simge + yazı) · "simge" · "yazi"; bütün menülerde (ana, alt, sayfa düğmeleri). */
    var menuStil by mutableStateOf("ikisi")
    fun menuStilSec(ctx: Context, v: String) { menuStil = v; ctx.getSharedPreferences("ayar", 0).edit().putString("menuStil", v).apply() }
    /** 4.18: önizlemedeki oynatma düğmeleri ve kare çizgisi tema renginde. */
    var oynaticiTema by mutableStateOf(true)
    /** 4.19: oynatıcı sade — Başa / Önceki / Sonraki gizli (oynat, süre, geri al, tam ekran kalır). */
    var oynaticiSade by mutableStateOf(false)
    fun oynaticiSadeSec(ctx: Context, b: Boolean) { oynaticiSade = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("oynaticiSade", b).apply() }
    /** 5.04 (Ahmet'in örnek ekranı): kutulu görünüm — panel düğmeleri çerçeveli kutu (simge + yazı), seçimler kutu, alt sayfa çipleri ayrı
     *  çerçeveli haplar, Kaydet/Dışa aktar hap düğme, oynatıcıda beyaz simgeler + tema renginde oynat ve çubuk, kare çizgisi yok.
     *  Kapalı = önceki sade görünüm (Ayarlar › Kutulu görünüm). */
    var kutulu by mutableStateOf(true)
    /** 5.48: Giriş başlığı şablon kartları alt alta iki satır (false = tek satır). */
    var girisIki by mutableStateOf(true)
    fun girisIkiSec(ctx: Context, b: Boolean) { girisIki = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("girisIki", b).apply() }
    fun kutuluSec(ctx: Context, b: Boolean) { kutulu = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("kutulu", b).apply() }
    fun oynaticiTemaSec(ctx: Context, b: Boolean) { oynaticiTema = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("oynaticiTema2", b).apply() }
    /** 4.18: önizlemenin üstündeki hızlı düğmeler (katman seçiliyken): gizli mi, yeri ("oto" · "ust" · "alt" · "sol" · "sag"). */
    var hizliGizli by mutableStateOf(false)
    var hizliYer by mutableStateOf("oto")
    fun hizliKaydet(ctx: Context) { ctx.getSharedPreferences("ayar", 0).edit().putBoolean("hizliGizli", hizliGizli).putString("hizliYer", hizliYer).apply() }
    fun menuOlcekSec(ctx: Context, v: Float) { menuOlcek = v; ctx.getSharedPreferences("ayar", 0).edit().putFloat("menuOlcek", v).apply() }
    fun cipTekSatirSec(ctx: Context, b: Boolean) { cipTekSatir = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("cipTekSatir", b).apply() }
    fun kesilenEskiSec(ctx: Context, b: Boolean) { kesilenEski = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("kesilenEski", b).apply() }
    fun altUstteSec(ctx: Context, b: Boolean) { altUstte = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("altUstte", b).apply() }
    fun duzenleSadeSec(ctx: Context, b: Boolean) { duzenleSade = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("duzenleSade", b).apply() }
    fun anaStudyoSec(ctx: Context, b: Boolean) { anaStudyo = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("anaStudyo", b).apply() }
    /** 3.87: Düzenle menüsü sabit — başka bölümdeyken de Düzenle'nin menüsü altta durur. */
    var duzenleSabit by mutableStateOf(true)
    fun duzenleSabitSec(ctx: Context, b: Boolean) { duzenleSabit = b; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("duzenleSabit2", b).apply() }
    /** 3.35: büyük klip şeridi gizli (izlerken göz yormasın); seçim hatırlanır. */
    var seritGizli by mutableStateOf(false)
    fun seritDegis(ctx: Context) { seritGizli = !seritGizli; ctx.getSharedPreferences("ayar", 0).edit().putBoolean("seritGizli", seritGizli).apply() }
}

@Composable
fun StudyoTema(icerik: @Composable () -> Unit) {
    val renkler = if (Renk.gunduz) lightColorScheme(
        primary = Renk.turuncu, onPrimary = Renk.turuncuM, secondary = Renk.turkuaz, onSecondary = Color.White,
        background = Renk.zemin, onBackground = Renk.yazi, surface = Renk.kart, onSurface = Renk.yazi,
        surfaceVariant = Renk.kart2, onSurfaceVariant = Renk.soluk, error = Renk.kirmizi,
        surfaceContainerHigh = Renk.kart, surfaceContainer = Renk.kart, outline = Renk.cizgi,
    ) else darkColorScheme(
        primary = Renk.turuncu, onPrimary = Renk.turuncuM, secondary = Renk.turkuaz, onSecondary = Color(0xFF04191B),
        background = Renk.zemin, onBackground = Renk.yazi, surface = Renk.kart, onSurface = Renk.yazi,
        surfaceVariant = Renk.kart2, onSurfaceVariant = Renk.soluk, error = Renk.kirmizi,
        surfaceContainerHigh = Renk.kart, surfaceContainer = Renk.kart,
    )
    // 5.10: açık temada durum/gezinme çubuğu simgeleri koyu (kaydırınca görünen çubuklar okunur)
    val gorunum = androidx.compose.ui.platform.LocalView.current
    val acikT = Renk.gunduz
    if (!gorunum.isInEditMode) androidx.compose.runtime.SideEffect {
        (gorunum.context as? android.app.Activity)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, gorunum).apply { isAppearanceLightStatusBars = acikT; isAppearanceLightNavigationBars = acikT }
        }
    }
    MaterialTheme(colorScheme = renkler, content = icerik)
}

/** Hap düğme (bölümün alt başlıkları): simge + ad; seçili olan turuncu dolgulu ve altı çizgili. */
@Composable
fun Hap(metin: String, secili: Boolean, simge: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val sekil = RoundedCornerShape(22.dp)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().height(42.dp).clip(sekil)
                .background(if (secili) Brush.verticalGradient(listOf(Renk.turuncu, Renk.turuncu.copy(alpha = 0.85f))) else SolidColor(Renk.kart2))
                .border(1.dp, if (secili) Renk.turuncu else Renk.cizgi, sekil)
                .clickable(onClick = onClick).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            val uzun = metin.length > 9
            simge?.let { Simge(it, if (secili) Renk.turuncuM else Renk.yazi, if (uzun) 16.dp else 19.dp); Spacer(Modifier.width(if (uzun) 4.dp else 7.dp)) }
            Text(metin, color = if (secili) Renk.turuncuM else Renk.yazi, fontSize = if (uzun) 12.5.sp else 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Box(Modifier.padding(top = 4.dp).width(28.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (secili) Renk.turuncu else Color.Transparent))
    }
}

/** Geniş hap düğme (ör. "Tüm kliplere uygula ›"). */
@Composable
fun GenisDugme(metin: String, simge: String? = null, modifier: Modifier = Modifier, vurgulu: Boolean = false, onClick: () -> Unit) {
    if (!vurgulu && !Duzen.yaziliMenu) {
        val r = tonRenk(-1, metin)
        Row(modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Simge(simge ?: otoSimge(metin), r, 18.dp); Spacer(Modifier.width(6.dp))
            Text(metin, color = r, fontSize = 12.sp)
        }
        return
    }
    val sekil = RoundedCornerShape(26.dp)
    Row(
        modifier.fillMaxWidth().height(50.dp).clip(sekil).background(if (vurgulu) Renk.turuncu else Renk.kart2)
            .border(1.dp, if (vurgulu) Renk.turuncu else Renk.cizgi, sekil).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val r = if (vurgulu) Renk.turuncuM else Renk.yazi
        simge?.let { Simge(it, r, 20.dp); Spacer(Modifier.width(10.dp)) }
        Text(metin, color = r, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        Simge("ileri", r, 18.dp)
    }
}

/** Açılır-kapanır kart (başlığa dokun = aç/kapat; ad değiştirme menüsü açmaz). */
@Composable
fun Kart(baslik: String, baslangicAcik: Boolean = true, hepsine: (() -> Unit)? = null, buna: (() -> Unit)? = null,
         ton: Color? = null, anahtar: Boolean? = null, anahtarDegis: ((Boolean) -> Unit)? = null,
         yildiz: Int? = null, yildizDegis: (() -> Unit)? = null, icerik: @Composable ColumnScope.() -> Unit) {
    val vurgu = ton ?: Renk.turuncu
    var acik by rememberSaveable(baslik) { mutableStateOf(baslangicAcik) }
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp)).background(Renk.kart)
        .then(if (Duzen.kutulu) Modifier.border(1.dp, Renk.cizgi.copy(alpha = 0.7f), RoundedCornerShape(14.dp)) else Modifier)) {
        Row(
            Modifier.fillMaxWidth().clickable { acik = !acik }.padding(horizontal = 14.dp, vertical = 18.dp),   // 3.68: bant dikeyde daha kalın (12 → 18)
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (acik || ton != null) Box(Modifier.width(3.dp).height(18.dp).background(if (acik) vurgu else vurgu.copy(alpha = 0.5f)))
            if (acik || ton != null) Spacer(Modifier.width(8.dp))
            // ✓✓ başlığın başında: tüm kliplere uygula
            if (hepsine != null) Box(Modifier.padding(end = 6.dp).size(30.dp).clip(CircleShape).clickable { hepsine() }, contentAlignment = Alignment.Center) {
                Simge("cift", Renk.turuncu, 20.dp) }   // 4.14: tema renginde
            // 5.04: kutulu görünümde başlık beyaz (vurgu yalnız soldaki çizgide); renkli kartlar (ton) kendi renginde
            Text(baslik, color = if (ton != null || (acik && !Duzen.kutulu)) vurgu else Renk.yazi, fontWeight = FontWeight.Bold, fontSize = if (Duzen.kutulu) 16.sp else 15.sp, modifier = Modifier.weight(1f))
            // 4.80 (A2): ★ Varsayılan yap — bütün ayar kartlarında aynı yerde: dolu = bu değerler yeni projelerde varsayılan · soluk = işaretli ama değer değişti
            if (yildiz != null && yildizDegis != null) Box(Modifier.padding(end = 4.dp).size(30.dp).clip(CircleShape).clickable { yildizDegis() }, contentAlignment = Alignment.Center) {
                Simge("yildiz", when (yildiz) { 1 -> Renk.turuncu; 2 -> Renk.turuncu.copy(alpha = 0.45f); else -> Renk.soluk.copy(alpha = 0.45f) }, 19.dp) }
            // renkli anahtar: özelliği aç/kapat (kartı açıp kapatmaz)
            if (anahtar != null && anahtarDegis != null) Switch(checked = anahtar, onCheckedChange = anahtarDegis, modifier = Modifier.padding(end = 6.dp).scale(0.8f),
                colors = SwitchDefaults.colors(checkedTrackColor = vurgu, checkedThumbColor = Renk.zemin, uncheckedTrackColor = Renk.kart2, uncheckedThumbColor = Renk.soluk, uncheckedBorderColor = Renk.cizgi))
            // ✓ sağda: yalnız bu klip (seçim zaten bu klibe uygulanır) — onaylar ve kartı kapatır
            if (buna != null) Box(Modifier.padding(end = 4.dp).size(30.dp).clip(CircleShape).clickable { buna(); acik = false }, contentAlignment = Alignment.Center) {
                Simge("uygula", Renk.turuncu, 20.dp) }
            GizleGosterDugmesi(acik, vurgu) { acik = !acik }   // 3.57: belirgin düğme (önce yalnız küçük ▴/▾ işareti vardı)
        }
        if (acik) Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), content = icerik)
    }
}

/** 3.71: uzun açıklama kapalı durur — "Nasıl çalışır?" satırına dokununca açılır. */
@Composable
fun AcilirNot(metin: String, baslik: String = "Nasıl çalışır?") {
    var acik by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable { acik = !acik }.padding(vertical = 4.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            val nr = if (Duzen.kutulu) Renk.turuncu.copy(alpha = 0.9f) else Renk.soluk.copy(alpha = 0.8f)   // 5.04: tema renginde
            Text(baslik, color = nr, fontSize = if (Duzen.kutulu) 12.5.sp else 11.5.sp)
            Spacer(Modifier.width(4.dp))
            Simge(if (acik) "h_yukari" else "h_asagi", if (Duzen.kutulu) nr else Renk.soluk.copy(alpha = 0.55f), if (Duzen.kutulu) 13.dp else 11.dp)
        }
        if (acik) Text(metin, color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

/** 3.57: bölüm başlıklarındaki gizle/göster düğmesi — renk tonlu çerçeveli hap, ok + yazı ("Gizle" / "Göster"). */
@Composable
fun GizleGosterDugmesi(acik: Boolean, ton: Color, tik: () -> Unit) {
    // 3.68: yazısız yuvarlak simge (▴ açık · ▾ kapalı); önceki yazılı hap ⋯ › "Alt başlıklar: yazılı (önceki)" seçiliyken kalır
    if (!Duzen.yaziliMenu) {
        // 3.71: yarı boyda ve silik (zeminsiz, çerçevesiz ok)
        Box(Modifier.size(28.dp).clip(CircleShape).clickable(onClick = tik), contentAlignment = Alignment.Center) {
            Simge(if (acik) "h_yukari" else "h_asagi", Renk.soluk.copy(alpha = 0.55f), 13.dp) }
        return
    }
    val sekil = RoundedCornerShape(14.dp)
    Row(Modifier.height(28.dp).clip(sekil).background(ton.copy(alpha = if (acik) 0.10f else 0.20f)).border(1.dp, ton.copy(alpha = 0.7f), sekil)
        .clickable(onClick = tik).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Simge(if (acik) "h_yukari" else "h_asagi", ton, 14.dp)
        Spacer(Modifier.width(4.dp))
        Text(if (acik) "Gizle" else "Göster", color = ton, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Ortak renk tonları (alt menüyle aynı aile). 3.63: siyah-beyaz temada beyaz/gri tonlar. */
private val TON_RENKLI = longArrayOf(0xFFD9CF5A, 0xFF86C06E, 0xFF3FBFAE, 0xFFE8A06A, 0xFFDB7F93)
private val TON_SB = longArrayOf(0xFFFFFFFF, 0xFFE6E6E6, 0xFFF0F0F0, 0xFFDADADA, 0xFFEBEBEB)
/** 5.12 KÖK DÜZELTME ("Kağıtta düğmeler görünmüyor"): TON_SB beyaz/açık gri — açık zeminli temalarda başlıklar, simgeler, "Ayarla ›" kayboluyordu.
 *  Açık zeminli temalarda koyu tonlar: Açık = grafit, Kağıt = sıcak kahve, Pastel = renklerin koyusu. */
private val TON_ACIK = longArrayOf(0xFF2F333A, 0xFF3D424B, 0xFF353A42, 0xFF454A53, 0xFF3A3F47)
private val TON_KAGIT = longArrayOf(0xFF4A3B2C, 0xFF5A4632, 0xFF3F3326, 0xFF6A4E36, 0xFF52402F)
private val TON_PASTEL = longArrayOf(0xFF7B7841, 0xFF52704B, 0xFF2E706B, 0xFF836049, 0xFF7C505D)
val TON: LongArray get() = when { !Renk.sb -> TON_RENKLI; Renk.tema == 7 -> TON_KAGIT; Renk.pastel -> TON_PASTEL; Renk.acik -> TON_ACIK; else -> TON_SB }
fun tonRenk(sira: Int, metin: String): Color = Color(TON[(if (sira >= 0) sira else (metin.hashCode() and 0x7fffffff)) % TON.size])

/** Başındaki ◀ ▶ ✂ ♪ gibi işaretleri atar. */
fun temizYazi(m: String): String = m.trimStart { !it.isLetterOrDigit() && it != '(' }.trimEnd { it == '▶' || it == ' ' || it == '›' }

/** Yazıdan uygun simge. */
fun otoSimge(m: String): String {
    val t = m.lowercase(java.util.Locale("tr"))
    fun h(vararg k: String) = k.any { t.contains(it) }
    return when {
        h("sola") -> "geri"; h("sağa") -> "sag"; h("çoğalt") -> "cogalt"
        h("srt yükle") -> "bulutindir"   // 5.04
        t == "sil" || t.startsWith("sil ") || t.endsWith(" sil") || h("kaldır", "emin misin") -> "sil"   // 5.04: "Tümünü sil" de çöp kutusu
        h("iptal", "vazgeç", "kapat") -> "kapat"; h("değiştir") -> "degistir"
        h("yükle") -> "yukle"; h("kaydet") -> "kaydet"
        h("duraklat", "durdur") -> "durdur"; h("dinle", "oynat") -> "oynat"
        h("kayıt", "kaydı") -> "mikrofon"; h("müzik") -> "nota"; h("nesne", "cam", "öneri") -> "sihir"
        h("kes", "böl") -> "makas"; h("takip", "nokta") -> "takip"; h("logo") -> "logo"; h("kapak", "kare") -> "kapak"
        h("altyazı", "satır", "srt") -> "altyazi"; h("oku") -> "prompter"; h("pil") -> "pil"
        h("başı") -> "basa"; h("sonu") -> "sonraki"; h("uygula") -> "uygula"
        h("oluştur", "dışa", "paylaş") -> "disa"; h("geri") -> "geri"; h("ekle", "seç") -> "ekle"
        h("sığdır") -> "tuval"; h("doldur") -> "kadraj"; h("youtube") -> "oynat"; h("reels") -> "katman"; h("sinema") -> "klip"
        h("yüksek") -> "yildiz"; h("normal") -> "uygula"
        else -> "ileri"
    }
}

/** Sade düğme: üstte simge, altta küçük ince yazı, arka plan yok (renk = ton). Dolgulu renk verilirse eski vurgulu kutu. */
@Composable
fun Dugme(metin: String, modifier: Modifier = Modifier, renk: Color = Renk.kart2, yaziRenk: Color = Renk.yazi, etkin: Boolean = true, sira: Int = -1, onClick: () -> Unit) {
    if (renk == Renk.kart2 && !Duzen.yaziliMenu && Duzen.kutulu) { KutuDugme(otoSimge(metin), temizYazi(metin), modifier, etkin, onClick = onClick); return }
    if (renk == Renk.kart2 && !Duzen.yaziliMenu) {
        val r = tonRenk(sira, metin).let { if (etkin) it else it.copy(alpha = 0.3f) }
        Column(modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = etkin, onClick = onClick).padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Simge(otoSimge(metin), r, 20.dp)
            Text(temizYazi(metin), color = r, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 13.sp, modifier = Modifier.padding(top = 3.dp))
        }
        return
    }
    val kt = Duzen.kutulu && !Duzen.yaziliMenu   // 5.05: kutuluda büyük, tema renginde parlak geçişli ana düğme
    Box(
        modifier.heightIn(min = if (kt) 54.dp else 46.dp).clip(RoundedCornerShape(if (kt) 14.dp else 12.dp))
            .then(if (kt && renk == Renk.turuncu && etkin) Modifier.background(Brush.horizontalGradient(listOf(renk, renk.copy(red = (renk.red * 0.97f), green = renk.green * 0.80f))))
                else Modifier.background(if (etkin) renk else renk.copy(alpha = 0.35f)))
            .clickable(enabled = etkin, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(metin, color = if (etkin) yaziRenk else yaziRenk.copy(alpha = 0.5f), fontWeight = if (kt) FontWeight.Bold else FontWeight.SemiBold, fontSize = if (kt) 16.sp else 14.sp, textAlign = TextAlign.Center)
    }
}

/** 5.04: kutulu düğme — çerçeveli kutu, ortada simge, altında yazı (Ahmet'in örnek ekranı). secili: tema renginde çerçeve ve renk. */
@Composable
fun KutuDugme(simge: String, metin: String, modifier: Modifier = Modifier, etkin: Boolean = true, secili: Boolean = false, alt: String = "",
              ozel: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val sekil = RoundedCornerShape(14.dp)
    val r = when { !etkin -> Renk.soluk.copy(alpha = 0.4f); secili -> Renk.turuncu; else -> Renk.yazi }
    Column(modifier.heightIn(min = 72.dp).clip(sekil).background(if (secili) Renk.turuncu.copy(alpha = 0.10f) else Renk.kart2.copy(alpha = 0.55f))
        .border(if (secili) 1.5.dp else 1.dp, if (secili) Renk.turuncu else Renk.cizgi, sekil)
        .clickable(enabled = etkin, onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (ozel != null) ozel() else Simge(simge, r, 24.dp)
        Text(metin, color = r, fontSize = 13.5.sp, fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center,
            maxLines = 2, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
        val a = alt.trim().replace("\n", " ")
        if (a.isNotEmpty()) Text(a, color = Renk.soluk, fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 12.sp, maxLines = 2)
    }
}

/** 5.06: kart içinde çerçeveli alt bölüm (kutulu görünüm; önceki görünümde düz sütun). */
@Composable
fun IcKutu(icerik: @Composable ColumnScope.() -> Unit) {
    if (!Duzen.kutulu) { Column(Modifier.fillMaxWidth(), content = icerik); return }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(Renk.kart2.copy(alpha = 0.35f))
        .border(1.dp, Renk.cizgi, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp), content = icerik)
}

/** 5.06: değer rozeti (ör. %8, 0°, 0:03,0); vurgulu = tema renginde. */
@Composable
fun DegerRozet(metin: String, vurgulu: Boolean = false, simge: String? = null) {
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(if (vurgulu) Renk.turuncu.copy(alpha = 0.16f) else Renk.kart2).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        simge?.let { Simge(it, if (vurgulu) Renk.turuncu else Renk.yazi, 14.dp); Spacer(Modifier.width(4.dp)) }
        Text(metin, color = if (vurgulu) Renk.turuncu else Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** 5.06: küçük çerçeveli hap düğme (simge + kısa ad, yan yana). */
@Composable
fun KucukHap(simge: String, metin: String, modifier: Modifier = Modifier, etkin: Boolean = true, secili: Boolean = false, onClick: () -> Unit) {
    val sk = RoundedCornerShape(18.dp)
    val r = when { !etkin -> Renk.soluk.copy(alpha = 0.4f); secili -> Renk.turuncu; else -> Renk.yazi }
    Row(modifier.height(38.dp).clip(sk).background(if (secili) Renk.turuncu.copy(alpha = 0.14f) else Color.Transparent)
        .border(1.dp, if (secili) Renk.turuncu else Renk.cizgi, sk).clickable(enabled = etkin, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Simge(simge, r, 16.dp); Spacer(Modifier.width(5.dp))
        Text(metin, color = r, fontSize = 13.sp, maxLines = 1, softWrap = false)
    }
}

/** 5.11 (Ahmet'in isteği): video oynatıcının üstüne hiçbir bölümde açıklama yazısı konmaz; açıklamalar videonun altındaki satırda.
 *  Önizlemedeki her bölüm kendi ipucunu buraya yazar (anahtar başına bir tane); bölüm kapanınca kendiliğinden silinir. */
object OnizIpucu { val liste = androidx.compose.runtime.mutableStateMapOf<String, String>() }

@Composable
fun OnizlemeIpucu(anahtar: String, metin: String?) {
    androidx.compose.runtime.DisposableEffect(anahtar, metin) {
        if (metin.isNullOrBlank()) OnizIpucu.liste.remove(anahtar) else OnizIpucu.liste[anahtar] = metin
        onDispose { OnizIpucu.liste.remove(anahtar) }
    }
}

/** Videonun hemen altındaki açıklama satırı (yalnız bir ipucu varken görünür). */
@Composable
fun OnizlemeIpucuSatiri() {
    val m = OnizIpucu.liste.values.lastOrNull() ?: return
    Text(m, color = Renk.soluk, fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center, maxLines = 2,
        modifier = Modifier.fillMaxWidth().background(Renk.zemin).padding(horizontal = 12.dp, vertical = 5.dp))
}

/** Sade düğme, simgesi açıkça verilir (Dugme gibi: arka plan yok, simge + küçük ince yazı). */
@Composable
fun SimgeDugme(simge: String, metin: String, modifier: Modifier = Modifier, renk: Color = Renk.yazi, etkin: Boolean = true, onClick: () -> Unit) {
    val r = if (etkin) renk else Renk.soluk.copy(alpha = 0.35f)
    Column(modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = etkin, onClick = onClick).padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Simge(simge, r, 20.dp)
        Text(metin, color = r, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
    }
}

/** Eşit genişlikte düğme sırası (boş hücre bırakmaz), her düğme ayrı ton. */
@Composable
fun DugmeSirasi(vararg d: Pair<String, () -> Unit>) {
    Row(Modifier.fillMaxWidth().padding(vertical = if (Duzen.kutulu) 5.dp else 4.dp), horizontalArrangement = Arrangement.spacedBy(if (Duzen.kutulu) 10.dp else 8.dp)) {
        d.forEachIndexed { i, (m, f) -> Dugme(m, Modifier.weight(1f), sira = i, onClick = f) }
    }
}

/** Seçim: simge + küçük ad + çok küçük açıklama, arka plan yok; seçili olan tam renk, kalın ve altı noktalı. "16:9" gibi oranlar kendi şeklini çizer. */
@Composable
fun SecimKarti(baslik: String, alt: String, secili: Boolean, modifier: Modifier = Modifier, etkin: Boolean = true, sira: Int = -1, simge: String? = null, onClick: () -> Unit) {
    if (Duzen.yaziliMenu) { SecimKartiEski(baslik, alt, secili, modifier, etkin, onClick); return }
    if (Duzen.kutulu) {
        val oran = Regex("""^(\d+):(\d+)$""").find(baslik)
        val r = when { !etkin -> Renk.soluk.copy(alpha = 0.4f); secili -> Renk.turuncu; else -> Renk.yazi }
        val oz: (@Composable () -> Unit)? = if (oran == null) null else { {
            val (a, b) = oran.destructured; val w = a.toFloat(); val h = b.toFloat(); val k = 22f / maxOf(w, h)
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { Box(Modifier.size((w * k).dp, (h * k).dp).border(1.8.dp, r, RoundedCornerShape(2.dp))) }
        } }
        KutuDugme(simge ?: otoSimge(baslik), baslik, modifier, etkin, secili, alt, ozel = oz, onClick = onClick)
        return
    }
    val ton = tonRenk(sira, baslik)
    val r = if (!etkin) Renk.soluk.copy(alpha = 0.4f) else if (secili) ton else ton.copy(alpha = 0.55f)
    Column(modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = etkin, onClick = onClick).padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        val oran = Regex("""^(\d+):(\d+)$""").find(baslik)
        if (oran != null) {
            val (a, b) = oran.destructured; val w = a.toFloat(); val h = b.toFloat(); val k = 20f / maxOf(w, h)
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size((w * k).dp, (h * k).dp).border(1.8.dp, r, RoundedCornerShape(2.dp)))
            }
        } else Simge(simge ?: otoSimge(baslik), r, 20.dp)
        Text(baslik, color = r, fontSize = 11.5.sp, fontWeight = if (secili) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 3.dp))
        val a = alt.trim().replace("\n", " ")
        if (a.isNotEmpty()) Text(a, color = Renk.soluk, fontSize = 9.5.sp, textAlign = TextAlign.Center, lineHeight = 11.sp, maxLines = 2)
        Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(if (secili) ton else Color.Transparent))
    }
}

@Composable
private fun SecimKartiEski(baslik: String, alt: String, secili: Boolean, modifier: Modifier, etkin: Boolean, onClick: () -> Unit) {
    val sekil = RoundedCornerShape(12.dp)
    Column(
        modifier.clip(sekil).background(if (secili) Renk.turuncu.copy(alpha = 0.16f) else Renk.kart2)
            .border(2.dp, if (secili) Renk.turuncu else Color.Transparent, sekil)
            .clickable(enabled = etkin, onClick = onClick).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(baslik, color = if (!etkin) Renk.soluk else if (secili) Renk.turuncu else Renk.yazi, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(alt, color = Renk.soluk, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Etiketli(etiket: String, deger: String) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(etiket, color = Renk.soluk, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(deger, color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Küçük açma-kapama: 32×18, açıkken ton renginde. */
@Composable
fun AnahtarSatiri(metin: String, deger: Boolean, degis: (Boolean) -> Unit) = AnahtarSatiri(metin, "", deger, degis)

/** 5.07: başlık + açıklama satırlı anahtar (kutulu görünümde büyük başlık, soluk açıklama, büyük anahtar — Ahmet'in Arayüz Ayarları örneği). */
@Composable
fun AnahtarSatiri(metin: String, alt: String, deger: Boolean, degis: (Boolean) -> Unit) {
    if (Duzen.kutulu && !Duzen.yaziliMenu) {
        Row(Modifier.fillMaxWidth().clickable { degis(!deger) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(metin, color = Renk.yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (alt.isNotBlank()) Text(alt, color = Renk.soluk, fontSize = 12.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Box(Modifier.size(46.dp, 26.dp).clip(CircleShape).background(if (deger) Color(if (Renk.acik) 0xFF8E939B else 0xFF66666B) else Color(if (Renk.acik) 0xFFD3D6DB else 0xFF2E2E31)),
                contentAlignment = if (deger) Alignment.CenterEnd else Alignment.CenterStart) {
                Box(Modifier.padding(3.dp).size(20.dp).clip(CircleShape).background(Color.White))
            }
        }
        return
    }
    if (alt.isNotBlank()) { AnahtarSatiri0("$metin · $alt", deger, degis); return }
    AnahtarSatiri0(metin, deger, degis)
}

@Composable
private fun AnahtarSatiri0(metin: String, deger: Boolean, degis: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { degis(!deger) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(metin, color = Renk.yazi, fontSize = 13.sp, modifier = Modifier.weight(1f))
        if (Duzen.yaziliMenu) { Switch(checked = deger, onCheckedChange = degis, colors = SwitchDefaults.colors(checkedTrackColor = Renk.turuncu, checkedThumbColor = Renk.turuncuM)); return@Row }
        val ton = tonRenk(-1, metin)
        Box(Modifier.size(32.dp, 18.dp).clip(CircleShape).background(if (deger) ton else Renk.cizgi), contentAlignment = if (deger) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.padding(2.dp).size(14.dp).clip(CircleShape).background(if (deger) Color.White else Renk.soluk))
        }
    }
}

/** İnce kaydırıcı: 3 dp çizgi + 14 dp yuvarlak tutamaç (dokunma alanı Material ile aynı). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InceSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier, valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
               steps: Int = 0, onValueChangeFinished: (() -> Unit)? = null, colors: SliderColors? = null, renk: Color = Renk.turuncu, enabled: Boolean = true) {
    if (Duzen.yaziliMenu) {
        Slider(value = value, onValueChange = onValueChange, modifier = modifier, valueRange = valueRange, steps = steps, enabled = enabled,
            onValueChangeFinished = onValueChangeFinished, colors = colors ?: SliderDefaults.colors(thumbColor = renk, activeTrackColor = renk))
        return
    }
    val rk = if (enabled) renk else Renk.soluk.copy(alpha = 0.4f)
    Slider(value = value, onValueChange = onValueChange, modifier = modifier, valueRange = valueRange, steps = steps, onValueChangeFinished = onValueChangeFinished, enabled = enabled,
        thumb = { Box(Modifier.size(if (Duzen.kutulu) 20.dp else 14.dp).clip(CircleShape).background(rk)) },   // 5.05: kutuluda büyük tutamaç, kalın çubuk
        track = { st ->
            val span = (st.valueRange.endInclusive - st.valueRange.start).takeIf { it > 0f } ?: 1f
            val f = ((st.value - st.valueRange.start) / span).coerceIn(0f, 1f)
            val pasif = Renk.cizgi
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(if (Duzen.kutulu) 5.dp else 3.dp)) {
                val y = size.height / 2
                drawLine(pasif, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), size.height, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(rk, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width * f, y), size.height, androidx.compose.ui.graphics.StrokeCap.Round)
            }
        })
}

@Composable
fun KlipResmi(k: Klip?, modifier: Modifier) {
    val ctx = LocalContext.current
    val b by produceState<Bitmap?>(null, k?.uri, k?.basMs) { value = k?.let { Medya.kucukResim(ctx, it) } }
    Box(modifier.background(Color.Black)) {
        b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

fun kayitPaylas(ctx: Context) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "Stüdyo hata kaydı")
        // Paylaşılan uygulamalar uzun metni ~20 KB'de kesiyor (en yeni satırlar kayboluyordu): yalnız son 16 KB gönderilir
        .putExtra(Intent.EXTRA_TEXT, "Stüdyo ${BuildConfigBilgi.surum(ctx)}\n\n" + Kayit.metin().takeLast(16_000))
    ctx.startActivity(Intent.createChooser(i, "Hata kaydını paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

object BuildConfigBilgi {
    fun surum(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    } catch (e: Exception) { "?" }
}

/** 4.39: "BÜYÜK" menü görünümü (YouTube düzeni gibi) — başlıklar büyük harf, daha iri; simgeler gizli. */
fun menuAd(s: String): String = if (Duzen.menuStil == "buyuk") s.uppercase(java.util.Locale("tr")) else s
val menuYaziK: Float get() = if (Duzen.menuStil == "buyuk") 1.2f else 1f

/** 4.40: yüz turundaki elektrik tarama ışığının rengi (mavi). */
val Renk.ELEKTRIK: Int get() = 0xFF4FC3F7.toInt()

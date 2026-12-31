package app.studyo.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

// 5.10 (Ahmet'in örneği, yalnız şekil): kutulu görünümde ferah çizelge — yüksek satırlar, geniş etiket sütunu, büyük cetvel
private val SATIR_VIDEO get() = if (Duzen.kutulu) 64.dp else 52.dp
private val SATIR get() = if (Duzen.kutulu) 48.dp else 36.dp
private val ETIKET get() = if (Duzen.kutulu) 100.dp else 62.dp
private val CETVEL get() = if (Duzen.kutulu) 30.dp else 18.dp
private val cubukSekil get() = RoundedCornerShape(if (Duzen.kutulu) 10.dp else 6.dp)

private fun katRenk(t: String): Color = when (t) {
    "metin" -> Color(0xFF7E57C2); "gorsel" -> Color(0xFF2EC5D3); "cikartma" -> Color(0xFFF5A524); "ses" -> Color(0xFF4CC38A); else -> Color(0xFF8AA0B2)
}

/** Oynarken her ekran karesinde konum (önizlemeyle aynı yöntem). */
@Composable
private fun akiciKonum(vm: EditorDurum): Long {
    val akis by vm.konum.collectAsState()
    val oyn by vm.oynuyor.collectAsState()
    var kare by remember { mutableLongStateOf(0L) }
    LaunchedEffect(oyn) {
        if (!oyn) return@LaunchedEffect
        var son = vm.anlik()
        while (true) { withFrameNanos { }; val t = vm.anlik(); if (t >= son || son - t > 250) son = t; kare = son }
    }
    return if (oyn) kare else akis
}

/** Çok satırlı zaman çizelgesi (InShot tarzı): oynatma çizgisi ortada sabit, çizelge altından kayar.
 *  1. satır videolar (kareler), altında her katman ayrı satır (üstteki = en üstteki katman), müzik ve seslendirme.
 *  Tek parmak yatay = sar · iki parmak = yakınlaştır · çubuğa dokun = seç · seçili çubuğu sürükle = taşı/başı-sonu/satır. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CokluCizelge(vm: EditorDurum, p: Proje, acMuzik: () -> Unit, acSes: () -> Unit, modifier: Modifier, acKapak: () -> Unit = {}, acPanel: (String, Int) -> Unit = { _, _ -> }, ekle: () -> Unit = {},
                 ayarAc: (String, String, String?) -> Unit = { _, _, _ -> }) {
    var gecisI by remember { mutableStateOf<Int?>(null) }   // 4.20: klipler arasındaki geçiş düğmesi
    gecisI?.let { gi -> if (gi < p.klipler.lastIndex) GecisSecimi(vm, p, gi) { gecisI = null } else gecisI = null }
    val ctx = LocalContext.current
    val yog = LocalDensity.current
    val konum = akiciKonum(vm)
    val secK by vm.seciliKatman.collectAsState()
    val toplam = p.toplamMs.coerceAtLeast(1)
    val pxMs = with(yog) { Duzen.cizelgePps.dp.toPx() } / 1000f
    val konumG by rememberUpdatedState(konum)
    val pxMsG by rememberUpdatedState(pxMs)
    val toplamG by rememberUpdatedState(toplam)

    Column(modifier) {
        // ---- işlemler: tek yerde, tek sıra. Katman seçiliyse katmana, video klibi seçiliyse klibe uygulanır (seçim yoksa soluk) ----
        val ko = p.katmanlar.firstOrNull { it.id == secK }
        val ki = p.katmanlar.indexOfFirst { it.id == secK }
        var gizliGoster by remember { mutableStateOf(false) }
        val gizliSay = p.katmanlar.count { it.satirGizli }
        val secKlip by vm.secili.collectAsState()
        var klipSecili by remember { mutableStateOf(false) }
        LaunchedEffect(secK) { if (secK != null) klipSecili = false }
        val kl = if (ko == null && klipSecili) p.klipler.getOrNull(secKlip) else null
        // 4.68: seslendirme / müzik ve kesilen nesne de seçilir; araç sırası seçilen öğeye uygulanır (Sil, Sessiz, Gizle…)
        val secSes by vm.seciliSes.collectAsState()
        val secNes by vm.seciliNesne.collectAsState()
        LaunchedEffect(secK, secNes) { if (secK != null || secNes != null) vm.seciliSes.value = null }
        LaunchedEffect(klipSecili) { if (klipSecili) vm.seciliSes.value = null }
        LaunchedEffect(secNes) { if (secNes != null) klipSecili = false }
        val sesO = if (ko == null && !klipSecili) p.sesler.firstOrNull { it.id == secSes } else null
        val muzikSec = ko == null && !klipSecili && secSes == "muzik" && p.muzik != null
        val nesO = if (ko == null && !klipSecili && sesO == null && !muzikSec) p.nesneler.firstOrNull { it.id == secNes } else null
        LaunchedEffect(secSes, p.sesler.size, p.muzik == null) { if (secSes != null && sesO == null && !muzikSec) vm.seciliSes.value = null }
        // 4.73: hazır öğeler (giriş başlığı, açılış, özet, abone, kapanış, logo, altyazı) da çizelgede; dokun = seç, araç sırası ona uygulanır
        var projeSec by remember { mutableStateOf<String?>(null) }
        // 5.68: klibin içindeki yazı da (arkada · takip) seçilir: (tür, klip kimliği)
        var ekSec by remember { mutableStateOf<Pair<String, String>?>(null) }
        LaunchedEffect(secK, secNes, secSes, klipSecili) { if (secK != null || secNes != null || secSes != null || klipSecili) { projeSec = null; ekSec = null } }
        fun ekSecYap(tur: String, i: Int) {
            vm.seciliKatman.value = null; vm.seciliNesne.value = null; vm.seciliSes.value = null; klipSecili = false; projeSec = null
            vm.secili.value = i; ekSec = tur to p.klipler[i].id
        }
        val ekI = ekSec?.let { (_, id) -> p.klipler.indexOfFirst { it.id == id } } ?: -1
        val ekAr = if (ekI >= 0) KlipEk.aralik(p.klipler[ekI], p.zKlip(ekI), ekSec!!.first) else null      // seçili yazının klip içindeki yeri
        LaunchedEffect(ekSec, ekAr == null) { if (ekSec != null && ekAr == null) ekSec = null }
        val hazirlar = hazirOgeler(p)
        val hzO = if (ko == null && !klipSecili && sesO == null && !muzikSec && nesO == null) hazirlar.firstOrNull { it.anahtar == projeSec } else null
        // 5.65: altyazıda satır satır seçim (sürükle, kısalt, böl, sil)
        val secAlt by vm.seciliAltyazi.collectAsState()
        val altO = if (hzO?.anahtar == "altyazi") p.altyazilar.firstOrNull { it.id == secAlt } else null
        var altYaz by remember { mutableStateOf<String?>(null) }
        altYaz?.let { id -> p.altyazilar.firstOrNull { it.id == id }?.let { a -> AltyaziDiyalog(a, { m -> vm.altyaziYaz(id, m) }) { altYaz = null } } }
        LaunchedEffect(projeSec, hazirlar.size) { if (projeSec != null && hazirlar.none { it.anahtar == projeSec }) projeSec = null }
        var silOnay by remember(secK, klipSecili, secKlip, secSes, secNes, projeSec, secAlt, ekSec) { mutableStateOf(false) }
        val e = ko != null && !ko.kilitli
        // 3.45: araç sırası tek satır (sağa kayar) ya da alt alta satırlar; seçim hatırlanır
        val tercih = remember { ctx.getSharedPreferences("duzen", 0) }
        var ikiSatir by remember { mutableStateOf(tercih.getBoolean("katmanIkiSatir", false)) }
        val aktifKlip = p.klipler.getOrNull(secKlip)
        // 5.10: araç düğmesi — kutuluda çerçeveli kutu (simge üstte), önceki görünümde ince simge düğmesi
        @Composable fun AD(simge: String, ad: String, renk: Color, etkin: Boolean = true, onClick: () -> Unit) {
            if (!Duzen.kutulu) { SimgeDugme(simge, ad, Modifier.width(62.dp), renk = renk, etkin = etkin, onClick = onClick); return }
            val ana = renk == Renk.turuncu
            val r = when { !etkin -> Renk.soluk.copy(alpha = 0.35f); ana -> Renk.turuncu; renk == Renk.kirmizi -> Renk.kirmizi; else -> Renk.yazi }
            val sk = RoundedCornerShape(12.dp)   // 5.41: 62 dp · 5.43: yükseklik 58 dp (üst/alt boşluk az), uzun ad tek satır — düğme genişler
            Column(Modifier.padding(end = 7.dp).widthIn(min = 62.dp).height(58.dp).clip(sk).background(if (ana && etkin) Renk.turuncu.copy(alpha = 0.14f) else Renk.kart2.copy(alpha = 0.45f))
                .border(if (ana && etkin) 1.5.dp else 1.dp, if (ana && etkin) Renk.turuncu else Renk.cizgi, sk).clickable(enabled = etkin, onClick = onClick).padding(horizontal = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Simge(simge, r, 20.dp)
                Text(ad, color = if (etkin) (if (ana) Renk.turuncu else Renk.yazi.copy(alpha = 0.9f)) else Renk.soluk.copy(alpha = 0.4f), fontSize = 11.sp, lineHeight = 12.sp,
                    maxLines = 1, softWrap = false, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
        }
        val araclar: @Composable () -> Unit = {
            // 3.42: yazı ekleme her zaman ilk sırada; sıra sağa kayar
            AD("metin", "Yazı ekle", renk = Renk.turuncu) { vm.katmanMetinEkle() }
            // 5.39: ekrandaki görüntüden kapak — o anın karesi, ekrandaki yazılar ve biçimi Kapak'a gider
            AD("kapak", "Kapak resmi al", renk = tonRenk(1, "")) { vm.durdur(); vm.kapakBuradan(); acKapak() }
            // 3.45: oynatıcının üstündeki klibi tek dokunuşla kadraja doldur / eski haline (Sığdır) döndür
            if (aktifKlip != null) AD("kadraj", if (aktifKlip.doldur) "Sığdır" else "Doldur", renk = tonRenk(2, "")) {
                vm.klipGuncelle { it.copy(doldur = !it.doldur) }; vm.mesaj.value = if (!KadrajOran.bosluk(aktifKlip.gen, aktifKlip.yuk, p.bicim)) "Klip zaten ${p.bicim}, kareyi dolduruyor · görüntü değişmez" else if (aktifKlip.doldur) "Klip sığdırıldı" else "Klip kadraja dolduruldu"
            }
            if (kl != null) {
                val n = p.klipler.size
                AD("basa", "Başı kes", renk = tonRenk(6, "")) { vm.klipUcKes(bas = true) }   // 4.98: Kırp sayfası kalktı
                AD("makas", "Böl", renk = tonRenk(0, "")) { vm.klipBolSecili() }
                AD("sil", if (silOnay) "Emin misin?" else "Sil", renk = Renk.kirmizi) {   // 5.01: Böl'ün yanında
                    if (silOnay) { vm.klipSil(); silOnay = false; if (vm.proje.value.klipler.isEmpty()) klipSecili = false } else silOnay = true
                }
                AD("sonraki", "Sonu kes", renk = tonRenk(7, "")) { vm.klipUcKes(bas = false) }
                AD("cogalt", "Çoğalt", renk = tonRenk(1, "")) { vm.klipCogalt() }
                AD("yinele", "Döndür", renk = tonRenk(6, "")) { vm.klipDondur(kl.don + 90) }   // 4.72: 90° sağa
                AD("yukle", "Öne al", renk = tonRenk(2, ""), etkin = secKlip > 0) { vm.tasi(-1) }
                AD("asagi", "Sona al", renk = tonRenk(3, ""), etkin = secKlip < n - 1) { vm.tasi(1) }
                AD(if (kl.sessiz) "sessiz" else "ses", if (kl.sessiz) "Sesi aç" else "Sessiz", renk = tonRenk(4, ""),
                    etkin = !kl.foto && kl.sesVar) { vm.sesAcKapat() }
                // 5.26 (Ahmet: "videodan sesi ayırma özelliğini bulamadım"): Katman ekle sayfasındaki Sesi ayır, klip seçiliyken burada da
                if (!kl.foto && kl.sesVar && kl.ses > 0.001f) AD("sessiz", "Sesi ayır", renk = Renk.turuncu) { vm.sesiAyir(); klipSecili = false }
                // 4.20: fotoğraf klibini üst katman yap (PNG gibi, başka klibin üstünde durur)
                if (kl.foto) AD("h_yukari", "Katman yap", renk = Renk.turuncu) { vm.klipUsteAl(); klipSecili = false }
                AD("kapat", "Bırak", renk = tonRenk(5, "")) { klipSecili = false }
            } else if (sesO != null || muzikSec) {
                // 4.68: seçili seslendirme kaydı ya da müzik
                val m = p.muzik
                val kapali = if (sesO != null) sesO.ses <= 0.001f else (m?.ses ?: 1f) <= 0.001f
                AD("oynat", "Dinle", renk = tonRenk(0, "")) { vm.git(sesO?.basMs ?: (m?.videoBasMs ?: 0L)); vm.player.play() }
                if (sesO == null && m != null) {
                    // 5.25 (Ahmet): müzikte de Böl ve oynatıcıdan baş/son kesme — klipteki gibi
                    AD("makas", "Böl", renk = tonRenk(0, "")) { vm.muzikBol() }
                    AD("sessiz", "5 sn'de kıs", renk = Renk.turuncu) { vm.muzikBuradanKis(5000) }   // 5.32
                    AD("basa", "Başı kes", renk = tonRenk(6, "")) { vm.muzikUcDegis(-1, vm.konum.value - m.videoBasMs) }
                    AD("sonraki", "Sonu kes", renk = tonRenk(7, "")) { vm.muzikUcDegis(1, vm.konum.value - muzikBitis(m, p.toplamMs)) }
                }
                AD(if (kapali) "sessiz" else "ses", if (kapali) "Sesi aç" else "Sessiz", renk = if (kapali) Renk.kirmizi else tonRenk(4, "")) {
                    if (sesO != null) vm.sesDegis(sesO.id) { it.acKapa() }
                    else vm.muzikDegis { it.acKapa() }
                }
                if (sesO != null) {
                    AD("geri", "−0,5 sn", renk = tonRenk(2, "")) { vm.sesKaydir(sesO.id, -500) }
                    AD("ileri", "+0,5 sn", renk = tonRenk(3, "")) { vm.sesKaydir(sesO.id, 500) }
                    AD("basa", "Başı=şimdi", renk = tonRenk(6, "")) { vm.sesKaydir(sesO.id, buraya = true) }
                    // 5.33: seslendirme de katman gibi — düzey ve "buradan kıs"
                    AD("ses", "Ses %${(sesO.ses * 100).roundToInt()}", renk = Renk.turuncu) { vm.sesPenceresi.value = sesO.id }
                    AD("sessiz", "5 sn'de kıs", renk = Renk.turuncu) { vm.sesBuradanKis(sesO.id, 5000) }
                    AD("sessiz", "10 sn'de kıs", renk = tonRenk(4, "")) { vm.sesBuradanKis(sesO.id, 10_000) }
                }
                // 5.29: ses düzeyi penceresi araç çubuğundan (çubuğa dokununca açılmaz)
                if (sesO == null && m != null) AD("ses", "Ses %${(m.ses * 100).roundToInt()}", renk = Renk.turuncu) { vm.sesPenceresi.value = "muzik" }
                AD("menu", "Ayarlar", renk = tonRenk(5, "")) { if (sesO != null) acSes() else acMuzik() }
                AD("kapat", "Bırak", renk = tonRenk(1, "")) { vm.seciliSes.value = null }
                AD("sil", if (silOnay) "Emin misin?" else "Sil", renk = Renk.kirmizi) {
                    if (silOnay) {
                        if (sesO != null) { vm.sesSil(sesO.id); vm.mesaj.value = "Seslendirme silindi · geri al ile döner" }
                        else { vm.muzikKaldir(); vm.mesaj.value = "Müzik kaldırıldı · geri al ile döner" }
                        vm.seciliSes.value = null; silOnay = false
                    } else silOnay = true
                }
            } else if (ekAr != null) {
                // 5.68 KÖK NEDEN ("arkadaki yazıyı ileri geri götüremiyorum"): bu yazıların çubuğu yalnız gösterim içindi; seçim, uç ve sürükleme yoktu
                val (tur, id) = ekSec!!; val k = p.klipler[ekI]; val b0 = vm.baslangic(ekI) - KlipEk.lo(k)
                val basi = b0 + ekAr.first; val sonu = b0 + ekAr.second
                AD("degistir", "Düzenle", renk = Renk.turuncu) { vm.sec(ekI); vm.git(basi); acPanel(tur, ekI) }
                if (tur == "arkada" || KlipEk.etrafMi(tur)) k.arkada?.let { a ->
                    val ilerleme by vm.arkaIlerleme.collectAsState()
                    val eksik by produceState(false, a, k.basMs, k.sonMs) { value = withContext(Dispatchers.IO) { Arka.eksik(a, k, ArkaMaske.al(a.maske)) } }
                    ilerleme?.let { (f, _) -> AD("kapat", "İptal · %${(f * 100).roundToInt()}", renk = Renk.turuncu) { vm.arkaIptal() } }
                        ?: if (eksik) AD("kisi", "Tara", renk = Renk.turuncu) { vm.arkaTara(listOf(id)) } else Unit
                }
                AD("oynat", "Başına git", renk = tonRenk(0, "")) { vm.git(basi + 1) }
                AD("kadraj", "Buraya taşı", renk = tonRenk(2, "")) { vm.klipEkZaman(id, tur, 0, konum - basi) }
                AD("basa", "Başı=şimdi", renk = tonRenk(6, ""), etkin = konum < sonu - 300) { vm.klipEkZaman(id, tur, -1, konum - basi) }
                AD("sonraki", "Sonu=şimdi", renk = tonRenk(7, ""), etkin = konum > basi + 300) { vm.klipEkZaman(id, tur, 1, konum - sonu) }
                AD("kapat", "Bırak", renk = tonRenk(5, "")) { ekSec = null }
                AD("sil", if (silOnay) "Emin misin?" else "Kaldır", renk = Renk.kirmizi) {
                    if (silOnay) { silOnay = false; ekSec = null
                        if (tur == "arkada") vm.arkaKaldir(id) else if (KlipEk.etrafMi(tur)) vm.etrafSil(id, tur.removePrefix(KlipEk.ETRAF)) else { vm.klipGuncelleId(id) { it.copy(takip = null) }; vm.mesaj.value = "Takip yazısı kaldırıldı · geri al ile döner" }
                    } else silOnay = true
                }
            } else if (altO != null) {
                // 5.65 KÖK NEDEN ("altyazıyı sürükleyemiyorum, hiçbir işlem yapamıyorum"): altyazı çizelgede yalnız gösteriliyordu; satır seçimi ve sürükleme yoktu
                AD("degistir", "Yazıyı düzenle", renk = Renk.turuncu) { altYaz = altO.id }
                AD("makas", "Böl", renk = tonRenk(0, "")) { vm.altyaziBol(altO.id) }
                AD("sil", if (silOnay) "Emin misin?" else "Sil", renk = Renk.kirmizi) {
                    if (silOnay) { vm.altyaziSil(altO.id); silOnay = false; vm.mesaj.value = "Altyazı silindi · geri al ile döner" } else silOnay = true
                }
                AD("oynat", "Başına git", renk = tonRenk(0, "")) { vm.git(altO.basMs + 1) }
                AD("kadraj", "Buraya taşı", renk = tonRenk(2, "")) { vm.altyaziTasi(altO.id, konum) }
                AD("basa", "Başı=şimdi", renk = tonRenk(6, ""), etkin = konum < altO.sonMs - 300) { vm.altyaziUc(altO.id, -1, konum) }
                AD("sonraki", "Sonu=şimdi", renk = tonRenk(7, ""), etkin = konum > altO.basMs + 300) { vm.altyaziUc(altO.id, 1, konum) }
                AD("cogalt", "Çoğalt", renk = tonRenk(1, "")) { vm.altyaziCogalt(altO.id) }
                AD(if (hzO!!.kapali) "goz" else "gozkapali", if (hzO.kapali) "Göster" else "Gizle", renk = if (hzO.kapali) Renk.kirmizi else tonRenk(4, "")) { vm.altyaziStilDegis { it.copy(acik = !it.acik) } }
                AD("menu", "Ayarlar", renk = tonRenk(5, "")) { val (b, h, a) = hzO.yer; ayarAc(b, h, a) }
                AD("kapat", "Bırak", renk = tonRenk(1, "")) { vm.seciliAltyazi.value = null; projeSec = null }
            } else if (hzO != null) {
                // 4.73: seçili hazır öğe — başına git · ayarlar · (giriş başlığı) katmana kopyala · bırak · kaldır/gizle
                AD("oynat", "Başına git", renk = tonRenk(0, "")) { vm.git(hzO.a + 1) }
                AD("menu", "Ayarlar", renk = tonRenk(5, "")) { val (b, h, a) = hzO.yer; ayarAc(b, h, a) }
                if (hzO.anahtar == "giris") AD("cogalt", "Katmana kopyala", renk = Renk.turuncu) { vm.girisKatmanaKopyala(); projeSec = null }
                AD("kapat", "Bırak", renk = tonRenk(1, "")) { projeSec = null }
                if (hzO.anahtar == "altyazi") AD(if (hzO.kapali) "goz" else "gozkapali", if (hzO.kapali) "Göster" else "Gizle", renk = if (hzO.kapali) Renk.kirmizi else tonRenk(4, "")) { vm.altyaziStilDegis { it.copy(acik = !it.acik) } }
                else AD("sil", if (silOnay) "Emin misin?" else "Kaldır", renk = Renk.kirmizi) {
                    if (silOnay) {
                        when (hzO.anahtar) {
                            "giris" -> vm.girisDegis { it.copy(acik = false) }
                            "acilis" -> vm.girisDegis { it.copy(nokta = false, logoBuyu = false, bokeh = false) }
                            "ozet" -> vm.ozetDegis { it.copy(acik = false) }
                            "abone" -> vm.hatirlaticiDegis { it.copy(acik = false) }
                            "kapanis" -> vm.kapanisDegis { it.copy(acik = false) }
                            "logo" -> vm.logoKaldir()
                        }
                        vm.mesaj.value = "${hzO.ad} kaldırıldı · geri al ile döner"; projeSec = null; silOnay = false
                    } else silOnay = true
                }
            } else if (nesO != null) {
                // 4.68: seçili kesilen nesne (önceden yalnız uzun basınca menüden)
                AD("oynat", "Başına git", renk = tonRenk(0, "")) { vm.git(nesO.basMs + 1) }
                AD(if (nesO.gizli) "goz" else "gozkapali", if (nesO.gizli) "Etkinleştir" else "Devre dışı", renk = if (nesO.gizli) Renk.kirmizi else tonRenk(4, "")) { vm.nesneGizle(nesO.id) }
                AD("cogalt", "Kopyala", renk = tonRenk(1, "")) { vm.nesneCogalt(nesO.id) }
                AD("kapat", "Bırak", renk = tonRenk(5, "")) { vm.seciliNesne.value = null }
                AD("sil", if (silOnay) "Emin misin?" else "Sil", renk = Renk.kirmizi) {
                    if (silOnay) { vm.nesneSil(nesO.id); silOnay = false; vm.mesaj.value = "Nesne silindi · geri al ile döner" } else silOnay = true
                }
            } else {
            if (ko?.tur == "ses") AD("ses", "Ses %${(ko.ses * 100).roundToInt()}", renk = Renk.turuncu) { vm.sesPenceresi.value = ko.id }   // 5.29: ayrılan/eklenen sesin düzeyi
            // 5.32 (Ahmet: "seçtiğim noktadan 5 ya da 10 sn'de sesim kaybolsun"): oynatıcının olduğu yerden kısılıp biter
            if (ko?.tur == "ses") { AD("sessiz", "5 sn'de kıs", renk = Renk.turuncu) { vm.katmanBuradanKis(ko.id, 5000) }
                AD("sessiz", "10 sn'de kıs", renk = tonRenk(4, "")) { vm.katmanBuradanKis(ko.id, 10_000) } }
            AD("makas", "Böl", renk = tonRenk(0, ""), etkin = e) { ko?.let { vm.katmanBol(it.id) } }
            AD("sil", if (silOnay) "Emin misin?" else "Sil", renk = Renk.kirmizi, etkin = e) {   // 5.01: Böl'ün yanında
                if (silOnay) { ko?.let { vm.katmanSil(it.id) }; silOnay = false } else silOnay = true
            }
            // 4.20: katman sırası (üstteki öndedir) ve görsel katmanı yeniden klip yapma
            AD("h_yukari", "Üste al", renk = tonRenk(1, ""), etkin = ko != null && ki < p.katmanlar.lastIndex) { vm.katmanTasi(ki, ki + 1) }
            AD("h_asagi", "Alta al", renk = tonRenk(2, ""), etkin = ko != null && ki > 0) { vm.katmanTasi(ki, ki - 1) }
            if (ko?.tur == "gorsel") AD("klip", "Klip yap", renk = Renk.turuncu) { vm.katmanAltaAl(ko.id) }
            AD("kadraj", "Tüm video", renk = tonRenk(3, ""), etkin = e) { ko?.let { vm.katmanDegis(it.id) { o -> vm.katmanAralik(o, "tum") } } }
            // 3.50: uçlar menüsü her zaman araç sırasında (çubuğun ucuna dokunmak da açar) + süreyi düğmeyle genişlet/daralt
            Box {
                var acUc by remember { mutableStateOf(false) }
                AD("sonraki", "Uçlar", renk = tonRenk(5, ""), etkin = e) { acUc = true }
                DropdownMenu(expanded = acUc && ko != null, onDismissRequest = { acUc = false }, containerColor = Renk.kart) {
                    listOf("klipBas" to "Klip başı  |‹", "videoBas" to "Video başı  |«", "klipSon" to "Klip sonu  ›|", "videoSon" to "Video sonu  »|", "basaTasi" to "Videonun başına taşı  |◀").forEach { (t, ad) ->
                        androidx.compose.material3.DropdownMenuItem(text = { Text(ad, color = Renk.yazi) }, onClick = {
                            ko?.let { vm.katmanDegis(it.id) { o -> vm.katmanUc(o, t) } }; if (t == "basaTasi") vm.git(0); acUc = false })
                    }
                }
            }
            AD("eksi", "Kısalt", renk = tonRenk(6, ""), etkin = e) { ko?.let { vm.katmanUcKaydir(it.id, 0, -500) } }
            AD("ekle", "Uzat", renk = tonRenk(7, ""), etkin = e) { ko?.let { vm.katmanUcKaydir(it.id, 0, 500) } }
            AD("basa", "Başı=şimdi", renk = tonRenk(6, ""), etkin = e && konum < (ko?.sonMs ?: 0) - 300) { ko?.let { vm.katmanDegis(it.id) { o -> o.copy(basMs = konum.coerceAtLeast(0)) } } }
            AD("sonraki", "Sonu=şimdi", renk = tonRenk(7, ""), etkin = e && konum > (ko?.basMs ?: Long.MAX_VALUE) + 300) { ko?.let { vm.katmanDegis(it.id) { o -> o.copy(sonMs = konum.coerceAtMost(toplam)) } } }
            AD("cogalt", "Çoğalt", renk = tonRenk(1, ""), etkin = ko != null) { ko?.let { vm.katmanCogalt(it.id) } }
            AD("yukle", "Öne al", renk = tonRenk(2, ""), etkin = e && ki < p.katmanlar.size - 1) { vm.katmanTasi(ki, ki + 1) }
            AD("asagi", "Arkaya al", renk = tonRenk(3, ""), etkin = e && ki > 0) { vm.katmanTasi(ki, ki - 1) }
            AD("gorunum", if (ko?.gizli == true) "Videoda göster" else "Videoda gizle", renk = tonRenk(4, ""), etkin = e) { ko?.let { vm.katmanDegis(it.id) { o -> o.copy(gizli = !o.gizli) } } }
            // 3.47: yalnız çizelgede satırı gizle — katman videoda görünür/çalar (geniş çalışma alanı için)
            AD("katman", if (ko?.satirGizli == true) "Satırı göster" else "Satırı gizle", renk = tonRenk(6, ""), etkin = ko != null) {
                ko?.let { vm.katmanDegis(it.id) { o -> o.copy(satirGizli = !o.satirGizli) }; if (!it.satirGizli) { vm.seciliKatman.value = null; vm.mesaj.value = "Satır gizlendi · videoda görünmeye devam eder" } }
            }
            AD(if (ko?.kilitli == true) "uygula" else "kapat", if (ko?.kilitli == true) "Kilidi aç" else "Kilitle", renk = tonRenk(5, ""), etkin = ko != null) {
                ko?.let { vm.katmanDegis(it.id) { o -> o.copy(kilitli = !o.kilitli) } }
            }
            }
        }
        // 5.28 KÖK NEDEN ("alt alta yaptım, yan yana dönemiyorum, ekranı kaplıyor"): Tek satır / Alt alta düğmesi araçların EN SONUNDAYDI;
        // alt alta düzende ekranın altında kalıyor, ulaşılamıyordu. Artık her iki düzende de EN BAŞTA. Alt alta düzen en çok ≈2,5 satır
        // yükseklikte kalır (fazlası kaydırılır) — zaman çizelgesi görünür kalır.
        val duzenDugme: @Composable () -> Unit = {
            AD(if (ikiSatir) "sonraki" else "asagi", if (ikiSatir) "Yan yana" else "Alt alta", renk = Renk.turkuaz) {
                ikiSatir = !ikiSatir; tercih.edit().putBoolean("katmanIkiSatir", ikiSatir).apply()
            }
        }
        if (ikiSatir) FlowRow(Modifier.fillMaxWidth().heightIn(max = if (Duzen.kutulu) 220.dp else 130.dp).verticalScroll(rememberScrollState())
            .padding(horizontal = if (Duzen.kutulu) 10.dp else 4.dp, vertical = if (Duzen.kutulu) 3.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(if (Duzen.kutulu) 6.dp else 0.dp)) { duzenDugme(); araclar() }
        else Row(Modifier.fillMaxWidth().height(if (Duzen.kutulu) 64.dp else 50.dp).horizontalScroll(rememberScrollState()).padding(horizontal = if (Duzen.kutulu) 10.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically) { duzenDugme(); araclar() }
        if (Duzen.kutulu) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.cizgi.copy(alpha = 0.7f)))

        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clipToBounds().background(Renk.cizelgeZemin)
            // 5.29 (Ahmet): video oynarken çizelgede herhangi bir katmana/çubuğa dokununca video durur (kaydırma durdurmaz)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val ilk = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    var hareket = false
                    while (true) {
                        val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == ilk.id } ?: break
                        if ((c.position - ilk.position).getDistance() > viewConfiguration.touchSlop) hareket = true
                        if (!c.pressed) break
                    }
                    if (!hareket) vm.durdur()
                }
            }) {
            val izGen = with(yog) { (maxWidth - ETIKET).toPx() }
            val merkez = izGen / 2f
            fun xMs(ms: Long): Float = merkez + (ms - konum) * pxMs

            // ---- sarma (tek parmak yatay) ve yakınlaştırma (iki parmak) ----
            val alan = Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val ilk = awaitFirstDown(requireUnconsumed = false)
                    var kip = 0                 // 0 karar yok · 1 sar · 2 yakınlaştır · 3 dikey (dokunma)
                    var tx = 0f; var ty = 0f; var bas = konumG; var d0 = 1f; var pps0 = Duzen.cizelgePps
                    do {
                        val ev = awaitPointerEvent()
                        val basili = ev.changes.filter { it.pressed }
                        if (basili.size >= 2) {
                            val d = abs(basili[0].position.x - basili[1].position.x).coerceAtLeast(12f)
                            if (kip != 2) { kip = 2; d0 = d; pps0 = Duzen.cizelgePps }
                            else Duzen.cizelgePps = (pps0 * d / d0).coerceIn(4f, 400f)
                            ev.changes.forEach { it.consume() }
                        } else if (basili.size == 1 && kip != 2 && kip != 3) {
                            val c = basili[0]
                            if (c.isConsumed) continue
                            val dx = c.position.x - c.previousPosition.x; val dy = c.position.y - c.previousPosition.y
                            if (kip == 0) {
                                tx += dx; ty += dy
                                if (abs(tx) > viewConfiguration.touchSlop && abs(tx) > abs(ty)) {
                                    kip = 1; bas = konumG; tx = 0f
                                    if (vm.player.isPlaying) vm.player.pause()
                                } else if (abs(ty) > viewConfiguration.touchSlop) kip = 3
                            } else {
                                tx += dx
                                vm.git((bas - tx / pxMsG).toLong().coerceIn(0, toplamG - 1))
                                c.consume()
                            }
                        }
                    } while (ev.changes.any { it.pressed })
                    if (kip == 2) Duzen.ppsKaydet(ctx)
                }
            }

            Column(Modifier.fillMaxSize().then(alan)) {
                // ---- cetvel ----
                Row(Modifier.fillMaxWidth().height(CETVEL)) {
                    // 3.47: köşe = gizli satırları göster/gizle (gizli satır varsa)
                    Box(Modifier.width(ETIKET).fillMaxHeight().then(if (gizliSay > 0) Modifier.clickable { gizliGoster = !gizliGoster } else Modifier),
                        contentAlignment = Alignment.Center) {
                        if (gizliSay == 0) { if (Duzen.kutulu) Row(verticalAlignment = Alignment.CenterVertically) { Simge("sure", Renk.soluk, 15.dp); Text(" Zaman", color = Renk.soluk, fontSize = 12.sp) }
                            else Text("Zaman", color = Renk.soluk, fontSize = 10.sp) }
                        else Text(if (gizliGoster) "◉ Gizle" else "◌ Gizli $gizliSay", color = Renk.turuncu, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Canvas(Modifier.weight(1f).fillMaxHeight()) {
                        val adimlar = longArrayOf(500, 1000, 2000, 5000, 10000, 15000, 30000, 60000, 120000, 300000)
                        val enAz = 56.dp.toPx()
                        val adim = adimlar.firstOrNull { it * pxMs >= enAz } ?: 600000L
                        var t = ((konum - merkez / pxMs).toLong() / adim).coerceAtLeast(0) * adim
                        val paint = android.graphics.Paint().apply { color = Renk.soluk.toArgb(); textSize = (if (Duzen.kutulu) 11.sp else 9.sp).toPx(); isAntiAlias = true }
                        while (true) {
                            val x = xMs(t); if (x > size.width) break
                            if (t <= toplam) {
                                drawLine(Renk.soluk, Offset(x, size.height * 0.55f), Offset(x, size.height), 1.5f)
                                drawContext.canvas.nativeCanvas.drawText(sureYaz(t), x + 3f, size.height * 0.5f, paint)
                            }
                            t += adim
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    // ---- video satırı: yalnız başvuru (kareler); klip işleri Düzenle › Klip'te ----
                    // 4.20: satır başı "+" = yeni klip ekle; klipler arasında boşluk ve geçiş düğmesi (dokun = geçiş seç)
                    IzSatiri("ekle", "Klip ekle", SATIR_VIDEO, Renk.turuncu, onClick = { vm.seciliKatman.value = null; klipSecili = false; ekle() }) {
                        val araPx = with(yog) { 4.dp.toPx() }
                        var bas = 0L
                        for (i in p.klipler.indices) {
                            val zk = p.zKlip(i); val k = p.klipler[i]
                            val b0 = bas; bas += zk.sureMs
                            val x0 = xMs(b0); val x1 = xMs(b0 + zk.sureMs)
                            if (x1 < -50f || x0 > izGen + 50f) continue
                            key(k.id) { KlipCubugu(i, k, x0, (x1 - x0 - araPx).coerceAtLeast(4f), izGen, klipSecili && i == secKlip && secK == null,
                                pxMs = pxMs, kirpUc = { yan, dMs -> vm.secili.value = i; vm.klipKenarKirp(yan, dMs) }, uca = { t -> vm.klipUca(i, t) },
                                sesli = !k.foto && k.sesVar,   // 5.24: ses çizgisi + açılma/kısılma tutamaçları
                                sesDegis = { v -> vm.klipGuncelleId(k.id) { it.copy(ses = if (v <= 0.001f) it.ses else v, sessiz = v <= 0.001f) }; vm.mesaj.value = if (v <= 0.001f) "Klip ${i + 1} sesi kapalı" else "Klip ${i + 1} sesi %${(v * 100).roundToInt()}" },
                                solmaDegis = { bas, v -> vm.klipGuncelleId(k.id) { if (bas) it.copy(sesGirisMs = v) else it.copy(sesCikisMs = v) } },
                                tasi = { dx ->
                                    // 3.46: basılı tut + sağa/sola sürükle = klibi taşı; bırakılan yerdeki klibin sırasına geçer
                                    val hedefMs = (b0 + zk.sureMs / 2 + dx / pxMs).toLong().coerceIn(0, toplam - 1)
                                    var t = 0L; var j = 0
                                    while (j < p.klipler.size - 1 && t + p.zKlip(j).sureMs <= hedefMs) { t += p.zKlip(j).sureMs; j++ }
                                    if (j != i) { vm.klipTasi(i, j); klipSecili = true; vm.mesaj.value = "Klip ${i + 1} → ${j + 1}. sıraya taşındı" }
                                }) {
                                if (vm.oynuyor.value) vm.oynatDurdur()   // 5.01: alttaki klibe dokun = video durur (düzenlemeye hazır)
                                vm.seciliKatman.value = null; vm.secili.value = i; klipSecili = true } }
                            if (i < p.klipler.lastIndex) key(k.id + "g") {
                                val gt = p.gecisAt(i).tur
                                val r = with(yog) { 11.dp.toPx() }
                                Box(Modifier.align(Alignment.CenterStart).offset { IntOffset((x1 - araPx / 2 - r).roundToInt(), 0) }.size(22.dp).clip(CircleShape)
                                    .background(if (gt != "yok") Renk.turuncu else Renk.kart2).border(1.dp, Renk.cizgi, CircleShape)
                                    .clickable { gecisI = i }, contentAlignment = Alignment.Center) {
                                    Simge("gecis", if (gt != "yok") Renk.turuncuM else Renk.yazi, 12.dp)
                                }
                            }
                        }
                    }
                    // ---- katman satırları (üstteki en üstte) ----
                    val n = p.katmanlar.size
                    for (d in 0 until n) {
                        val i = n - 1 - d
                        val o = p.katmanlar[i]
                        if (o.satirGizli && !gizliGoster) continue   // 3.47: yalnız çizelgede gizli satır (videoda görünür); "Zaman" köşesinden gösterilir
                        key(o.id) {
                            val kapaliK = if (o.tur == "ses") o.gizli || o.ses <= 0.001f else o.gizli
                            IzSatiri(if (o.tur == "ses") (if (kapaliK) "sessiz" else "ses") else if (kapaliK) "gozkapali" else "goz", (if (o.satirGizli) "◌ " else "") + o.ad.ifBlank { o.metin }.ifBlank { "Katman" }, SATIR, katRenk(o.tur).copy(alpha = if (o.gizli || o.satirGizli) 0.4f else 1f),
                                kapali = kapaliK, kapat = {
                                    if (o.kilitli) vm.mesaj.value = "Katman kilitli"
                                    else { vm.katmanDegis(o.id) { if (it.gizli) it.copy(gizli = false) else if (it.tur == "ses") it.acKapa() else it.copy(gizli = true) }; vm.mesaj.value = if (kapaliK) "Açıldı" else "Kapatıldı" }
                                },
                                tasi = if (o.kilitli) null else { adim -> vm.katmanTasi(i, (i - adim).coerceIn(0, n - 1)); vm.mesaj.value = if (adim < 0) "Öne alındı" else "Arkaya gönderildi" },
                                onClick = {
                                    // 3.45: simgeye her dokunuşta aynı türdeki bir sonraki öğeye geçer (zamana göre), sahnesine gider
                                    val ayni = p.katmanlar.filter { it.tur == o.tur }.sortedBy { it.basMs }
                                    val simdiki = ayni.indexOfFirst { it.id == secK }
                                    val hedef = if (simdiki >= 0) ayni[(simdiki + 1) % ayni.size] else o
                                    vm.seciliKatman.value = hedef.id; vm.git(hedef.basMs)
                                }) {
                                KatmanCubugu(vm, o, i, n, xMs(o.basMs), (o.sonMs - o.basMs) * pxMs, o.id == secK, pxMs, toplam, izGen)
                            }
                        }
                    }
                    // ---- 4.29: kesilen nesneler (fotoğraftan / videodan) — her biri kendi satırında: dokun = seç (önizlemede çerçeve),
                    // seçiliyken sürükle = taşı (başka klibin üstüne de), uçtan sürükle = kısalt/uzat, uzun bas = menü
                    val secNes2 by vm.seciliNesne.collectAsState()
                    p.nesneler.forEachIndexed { ni, ns -> key("n" + ns.id) {
                        IzSatiri(if (ns.gizli) "gozkapali" else "goz", "Kesilen ${ni + 1}", SATIR, Color(0xFFFF8A65), kapali = ns.gizli, kapat = { vm.nesneGizle(ns.id) },
                            onClick = { vm.seciliKatman.value = null; vm.seciliNesne.value = ns.id; vm.git(ns.basMs + 1) }) {
                            NesneCubugu(vm, ns, xMs(ns.basMs), (ns.sonMs - ns.basMs) * pxMs, secNes2 == ns.id, pxMs, izGen)
                        }
                    } }
                    // ---- klip yazıları ve takip yazıları (3.44): katman değiller ama ekranda görünürler; burada da bulunur ----
                    val yaziK = p.klipler.indices.filter { p.klipler[it].yazi?.metin?.isNotBlank() == true }
                    if (yaziK.isNotEmpty()) IzSatiri("metin", "Klip yazısı", SATIR, Color(0xFFB39DDB), onClick = { val i = yaziK.firstOrNull { it > secKlip } ?: yaziK.first(); vm.sec(i); acPanel("yazi", i) }) {
                        var bas = 0L
                        for (i in p.klipler.indices) {
                            val d = p.zKlip(i).sureMs; val b0 = bas; bas += d
                            if (i !in yaziK) continue
                            key("y" + p.klipler[i].id) {
                                EkCubuk(p.klipler[i].yazi!!.metin.lineSequence().first(), xMs(b0), d * pxMs, izGen, Color(0xFFB39DDB)) { vm.sec(i); acPanel("yazi", i) }
                            }
                        }
                    }
                    // 5.68: klibin içindeki yazı — katmanlarla aynı kural; kay = kaynak zamanı → çizelge zamanı
                    @Composable fun EkYazi(tur: String, i: Int, kay: Long, ar: Pair<Long, Long>, ad: String, renk: Color) { val id = p.klipler[i].id
                        key(tur + id) { AralikCubugu(tur + id, ad, xMs(kay + ar.first), (ar.second - ar.first) * pxMs, izGen, pxMs, renk, ekSec == (tur to id),
                            sec = { ekSecYap(tur, i) }, duzenle = { vm.sec(i); vm.git(kay + ar.first); acPanel(tur, i) },
                            zaman = { yan, d -> vm.klipEkZaman(id, tur, yan, d) }, uca = { t -> vm.klipEkUca(id, tur, t) }) } }
                    val takipK = p.klipler.indices.filter { p.klipler[it].takip != null }
                    if (takipK.isNotEmpty()) IzSatiri("takip", "Takip yazısı", SATIR, Color(0xFFF2C94C), onClick = { val i = takipK.firstOrNull { it > secKlip } ?: takipK.first(); vm.sec(i); acPanel("takip", i) }) {
                        var bas = 0L
                        for (i in p.klipler.indices) {
                            val zk = p.zKlip(i); val b0 = bas; bas += zk.sureMs
                            val t = p.klipler[i].takip ?: continue
                            val k = p.klipler[i]; val ar = KlipEk.aralik(k, zk, "takip") ?: continue
                            EkYazi("takip", i, b0 - KlipEk.lo(k), ar, t.metin.ifBlank { "Takip" }, Color(0xFFF2C94C))
                        }
                    }
                    // ---- 5.56: arkada yazı / renkli arka plan ----
                    val arkaK = p.klipler.indices.filter { p.klipler[it].arkada?.asil == true }
                    if (arkaK.isNotEmpty()) IzSatiri("arkada", "Arkada yazı", SATIR, Color(0xFF9EC3EE), onClick = { val i = arkaK.firstOrNull { it > secKlip } ?: arkaK.first(); vm.sec(i); acPanel("arkada", i) }) {
                        var bas = 0L
                        for (i in p.klipler.indices) {
                            val zk = p.zKlip(i); val b0 = bas; bas += zk.sureMs
                            val k = p.klipler[i]; val a = k.arkada?.takeIf { it.asil } ?: continue
                            val ar = KlipEk.aralik(k, zk, "arkada") ?: continue
                            EkYazi("arkada", i, b0 - KlipEk.lo(k), ar, a.metin.lines().filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Renkli arka plan" }, Color(0xFF9EC3EE))
                        }
                    }
                    // ---- 5.79: etrafındaki yazılar — aynı klipteki her yazının kendi satırı ----
                    val etSira = p.klipler.maxOfOrNull { k -> k.arkada?.etraf?.count { it.metin.isNotBlank() } ?: 0 } ?: 0
                    for (n in 0 until etSira) key("etraf$n") {
                        fun yazi(i: Int) = p.klipler[i].arkada?.etraf?.filter { it.metin.isNotBlank() }?.getOrNull(n)
                        val l = p.klipler.indices.filter { yazi(it) != null }
                        IzSatiri("etraf", if (etSira > 1) "Etrafında ${n + 1}" else "Etrafında", SATIR, Color(0xFFE8B48A), onClick = { val i = l.firstOrNull { it > secKlip } ?: l.first(); vm.sec(i); acPanel(KlipEk.ETRAF + yazi(i)!!.id, i) }) {
                            var bas = 0L
                            for (i in p.klipler.indices) {
                                val zk = p.zKlip(i); val b0 = bas; bas += zk.sureMs
                                val e = yazi(i) ?: continue; val k = p.klipler[i]; val tur = KlipEk.ETRAF + e.id
                                val ar = KlipEk.aralik(k, zk, tur) ?: continue
                                EkYazi(tur, i, b0 - KlipEk.lo(k), ar, e.metin.lines().filter { it.isNotBlank() }.joinToString(" "), Color(0xFFE8B48A))
                            }
                        }
                    }
                    // ---- 4.73: hazır öğeler — her biri kendi satırında (giriş başlığı, açılış efekti, özet, abone, kapanış, logo, altyazı) ----
                    for (h in hazirlar) key("h_" + h.anahtar) {
                        val sec = {
                            vm.seciliKatman.value = null; vm.seciliNesne.value = null; vm.seciliSes.value = null; klipSecili = false
                            projeSec = h.anahtar; ekSec = null
                        }
                        IzSatiri(if (h.anahtar != "altyazi") h.simge else if (h.kapali) "gozkapali" else "goz", h.ad, SATIR, h.renk, kapali = h.kapali,
                            kapat = if (h.anahtar == "altyazi") ({ vm.altyaziStilDegis { it.copy(acik = !it.acik) } }) else null, onClick = { sec()
                            if (h.anahtar == "altyazi") { // başlığa dokun = sıradaki satırı seç, başına git
                                val s = (p.altyazilar.firstOrNull { it.basMs > konum + 100 } ?: p.altyazilar.first()); vm.seciliAltyazi.value = s.id; vm.git(s.basMs + 1)
                            } else vm.git(h.a + 1)
                            if (h.anahtar == "giris") { val (yb, yh, ya) = h.yer; ayarAc(yb, yh, ya) } }) {
                            if (h.anahtar == "altyazi") for (a in p.altyazilar) key(a.id) {
                                AltyaziCubugu(vm, a, xMs(a.basMs), (a.sonMs - a.basMs) * pxMs, izGen, pxMs, h.renk.copy(alpha = if (h.kapali) 0.45f else 1f), projeSec == h.anahtar && secAlt == a.id,
                                    sec = { sec(); vm.seciliAltyazi.value = a.id }) { sec(); vm.seciliAltyazi.value = a.id; altYaz = a.id }
                            } else for ((i, ar) in h.araliklar.withIndex()) key(i) {
                                // 5.68: dokun = seç (sarı uçlar çıkar) · seçiliyken bir daha dokun = düzenleme sayfası · sürükle = taşı · uca bas = menü
                                AralikCubugu("h_${h.anahtar}$i", h.yazi, xMs(ar.first), (ar.second - ar.first) * pxMs, izGen, pxMs, h.renk.copy(alpha = if (h.kapali) 0.45f else 1f),
                                    projeSec == h.anahtar, sec = sec, duzenle = { val (yb, yh, ya) = h.yer; ayarAc(yb, yh, ya) },
                                    zaman = { yan, d -> vm.hazirZaman(h.anahtar, yan, d) }, uca = { t -> vm.hazirUca(h.anahtar, ar.first, ar.second, t) })
                            }
                        }
                    }
                    // ---- müzik ----
                    p.muzik?.let { m ->
                        val son = muzikBitis(m, p.toplamMs)   // 5.24: sağ uçtan kısaltılmış olabilir
                        val muzikiSec = { vm.seciliKatman.value = null; vm.seciliNesne.value = null; klipSecili = false; vm.seciliSes.value = "muzik" }
                        IzSatiri(if (m.ses <= 0.001f) "sessiz" else "ses", "Müzik", SATIR, Color(0xFF4CC38A), kapali = m.ses <= 0.001f, kapat = { vm.muzikDegis { it.acKapa() } }, onClick = { muzikiSec(); vm.git(0) }) {
                            SesCubugu(m.uri, m.ad, xMs(m.videoBasMs), (son - m.videoBasMs).coerceAtLeast(0) * pxMs, izGen, Color(0xFF4CC38A), m.kaynakBasMs, m.sureMs, 1f, pxMs, secili = secSes == "muzik", sessiz = m.ses <= 0.001f, sec = muzikiSec,
                                kirp = { yan, dMs -> vm.muzikUcDegis(yan, dMs) }, solma = m.girisMs to m.cikisMs,
                                solmaDegis = { bas, v -> vm.muzikDegis { if (bas) it.copy(girisMs = v) else it.copy(cikisMs = v) } },
                                uca = { t -> vm.muzikUca(t) }) { muzikiSec() }   // 5.25: ses penceresi çubuktan açılmaz (Ayarlar araç çubuğunda)   // 5.23: başlama anı + şarkı bölümü
                        }
                    }
                    // ---- seslendirme: 5.74 her kayıt kendi satırında; satır başındaki hoparlör = kapat/aç ----
                    for (s in SesSatir.satirlar(p.sesler)) key(s.id) {
                        val sec = { vm.seciliKatman.value = null; vm.seciliNesne.value = null; klipSecili = false; vm.seciliSes.value = s.id }
                        val kapali = !SesSatir.acik(s); val renk = if (SesSatir.okuyucuMu(s)) Color(0xFFF08A3C) else Color(0xFFEF5350)
                        IzSatiri(if (kapali) "sessiz" else "ses", SesSatir.ad(s), SATIR, renk, kapali = kapali,
                            kapat = { vm.sesDegis(s.id) { it.acKapa() }; vm.mesaj.value = SesSatir.ad(s) + if (kapali) " açık" else " kapalı" },
                            onClick = { sec(); vm.git(s.basMs) }) {
                            SesCubugu(android.net.Uri.fromFile(java.io.File(s.yol)).toString(), "", xMs(s.basMs), s.sureMs * pxMs, izGen, renk, s.kesMs, s.sureMs, 1f, pxMs,
                                secili = secSes == s.id, sessiz = kapali, sec = sec, ac = { vm.seciliSes.value = s.id },
                                kirp = { yan, dMs -> vm.sesUcDegis(s.id, yan, dMs) }, solma = s.sesGirisMs to s.sesCikisMs,   // 5.33: katman gibi tutamaçlar; dokununca pencere açılmaz
                                solmaDegis = { bas, v -> vm.sesDegis(s.id) { if (bas) it.copy(sesGirisMs = v) else it.copy(sesCikisMs = v) } },
                                uca = { t -> vm.sesUca(s.id, t) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            // ---- oynatma çizgisi (ortada sabit) + zaman ----
            if (Duzen.kutulu) {
                // 5.10: tema renginde çizgi; zaman rozeti cetvelde, çizginin tam ortasında
                Box(Modifier.offset { IntOffset((with(yog) { ETIKET.toPx() } + merkez - 1.5f).roundToInt(), 0) }.width(3.dp).fillMaxHeight().background(Renk.turuncu))
                Text(sureOndalik(konum), color = Renk.turuncuM, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.offset { IntOffset((with(yog) { ETIKET.toPx() } + merkez).roundToInt(), with(yog) { 2.dp.toPx() }.roundToInt()) }
                        .layout { m, c -> val pl = m.measure(c); layout(pl.width, pl.height) { pl.place(-pl.width / 2, 0) } }
                        .clip(RoundedCornerShape(9.dp)).background(Renk.turuncu).padding(horizontal = 8.dp, vertical = 2.dp))
            } else {
            Box(Modifier.offset { IntOffset((with(yog) { ETIKET.toPx() } + merkez - 1.5f).roundToInt(), 0) }.width(3.dp).fillMaxHeight().background(Renk.yazi))
            Text(sureOndalik(konum), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.offset { IntOffset((with(yog) { ETIKET.toPx() } + merkez + 6f).roundToInt(), 0) }
                    .clip(RoundedCornerShape(4.dp)).background(Color(0xCC000000)).padding(horizontal = 4.dp, vertical = 1.dp))
            }
        }
    }
}

private fun turSimgeC(t: String) = when (t) { "metin" -> "metin"; "gorsel" -> "kapak"; "cikartma" -> "yildiz"; "ses" -> "nota"; else -> "katman" }

/** Bir iz satırı: solda simge + ad (sabit), sağda çubuklar (mutlak konumlu). */
@Composable
private fun IzSatiri(simge: String, ad: String, yuk: androidx.compose.ui.unit.Dp, renk: Color, onClick: () -> Unit,
                     tasi: ((Int) -> Unit)? = null, kapali: Boolean = false, kapat: (() -> Unit)? = null, icerik: @Composable BoxScope.() -> Unit) {
    // 3.47: satır başlığını yukarı/aşağı sürükle = katmanı öne/arkaya taşı (satır parmağı izler)
    var dy by remember { mutableFloatStateOf(0f) }
    val satirPx = with(LocalDensity.current) { yuk.toPx() }
    Row(Modifier.fillMaxWidth().height(yuk).zIndex(if (dy != 0f) 1f else 0f).graphicsLayer { translationY = dy; if (dy != 0f) { shadowElevation = 12f } }
        .background(if (dy != 0f) Renk.kart2 else Color.Transparent).padding(vertical = if (Duzen.kutulu) 4.dp else 2.dp)) {
        val kt = Duzen.kutulu; val ekleHap = kt && simge == "ekle"
        Row(Modifier.width(ETIKET).fillMaxHeight().background(Renk.cizelgeZemin)
            .then(if (kt) Modifier.padding(start = 6.dp, end = 6.dp, top = if (ekleHap) 8.dp else 0.dp, bottom = if (ekleHap) 8.dp else 0.dp)
                .clip(RoundedCornerShape(if (ekleHap) 20.dp else 12.dp))
                .background(if (ekleHap) Renk.turuncu.copy(alpha = 0.14f) else Renk.kart2.copy(alpha = 0.55f))
                .then(if (ekleHap) Modifier.border(1.dp, Renk.turuncu.copy(alpha = 0.7f), RoundedCornerShape(20.dp)) else Modifier) else Modifier)
            .clickable(onClick = onClick)
            .then(if (tasi == null) Modifier else Modifier.pointerInput(tasi) {
                detectVerticalDragGestures(
                    onDragEnd = { val a = (dy / satirPx).roundToInt(); dy = 0f; if (a != 0) tasi(a) },
                    onDragCancel = { dy = 0f },
                ) { ch, d -> ch.consume(); dy += d }
            })
            .padding(start = if (kapat != null) 0.dp else if (kt) 8.dp else 4.dp, end = if (kt) 8.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (ekleHap) Arrangement.Center else Arrangement.Start) {
            // 5.74: satır başında aç/kapa (hoparlör ya da göz) — kapalıyken kırmızı ve çizgili
            if (kapat != null) Box(Modifier.width(if (kt) 32.dp else 24.dp).fillMaxHeight().clickable(onClick = kapat), contentAlignment = Alignment.Center) {
                Simge(simge, if (kapali) Renk.kirmizi else renk, if (kt) 18.dp else 14.dp) }
            else { Simge(simge, renk, if (kt) 17.dp else 14.dp); Spacer(Modifier.width(if (kt) 6.dp else 3.dp)) }
            Text(ad, color = if (ekleHap) Renk.turuncu else if (kapali) Renk.soluk.copy(alpha = 0.7f) else if (kt) Renk.yazi.copy(alpha = 0.9f) else Renk.yazi.copy(alpha = 0.8f), fontSize = if (kt) 12.5.sp else 10.sp,
                fontWeight = if (ekleHap) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds(), content = icerik)
    }
}

/** Görünür parça: çubuk ekrandan uzunsa yalnız ekrandaki kısmı ölçülür. KÖK DÜZELTME (3.41): eskiden tam genişlik verilince
 *  Compose genişliği ekran genişliğine kırpıyordu → uzun klip/katman yarıda bitip arkası siyah görünüyordu. (görünür x, görünür w, kayma) */
private fun gorunur(x: Float, w: Float, izGen: Float): Triple<Float, Float, Float> {
    val pay = 40f
    val v0 = maxOf(x, -pay); val v1 = minOf(x + w, izGen + pay)
    return Triple(v0, (v1 - v0).coerceAtLeast(0f), x - v0)
}

/** 4.29: kesilen nesne çubuğu — katman çubuğuyla aynı kural: dokun = seç · seçiliyken sürükle = taşı · uçtan = kısalt/uzat · uzun bas = menü. */
@Composable
private fun NesneCubugu(vm: EditorDurum, n: Nesne, x: Float, w: Float, secili: Boolean, pxMs: Float, izGen: Float) {
    var menu by remember { mutableStateOf(false) }
    // 5.68: uçlar ince beyaz çizgiydi, uç menüsü yoktu → ortak çubuk (kalın sarı uçlar + menü). Uzun basma menüsü (2 sn) aynen duruyor.
    AralikCubugu("n" + n.id, "✂ " + sureOndalik(n.sonMs - n.basMs), x, w, izGen, pxMs, Color(0xFFFF8A65).copy(alpha = if (n.gizli) 0.45f else 1f), secili,
        sec = { vm.seciliKatman.value = null; vm.seciliNesne.value = n.id }, duzenle = {},
        zaman = { yan, d -> if (abs(d) >= 30) { val (a, b) = UcYer.run { if (yan == 0) tasi(n.basMs, n.sonMs, d, 0, Long.MAX_VALUE / 4) else uc(n.basMs, n.sonMs, yan, (if (yan < 0) n.basMs else n.sonMs) + d, 0, Long.MAX_VALUE / 4) }
            vm.nesneZaman(n.id, a, b) } },
        uca = { t -> vm.nesneUca(n.id, t) }, uzun = { vm.seciliNesne.value = n.id; menu = true }) {
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Renk.kart) {
            @Composable fun Oge(ad: String, renk2: Color = Renk.yazi, f: () -> Unit) = androidx.compose.material3.DropdownMenuItem(text = { Text(ad, color = renk2) }, onClick = { menu = false; f() })
            Oge("Başına git") { vm.git(n.basMs + 1) }
            Oge("Kopyala (önüne)") { vm.nesneCogalt(n.id) }
            Oge(if (n.gizli) "Etkinleştir" else "Devre dışı bırak") { vm.nesneGizle(n.id) }
            Oge("Kesildiği klibe geri gönder") { vm.nesneKlibineGonder(n.id) }
            if (n.bagli) Oge("Ekrana sabitle (hareketi izlemesin)") { vm.nesneSabitle(n.id) }
            Oge("Sil", Renk.kirmizi) { vm.nesneSil(n.id) }
        }
    }
}

/** Video klibi: kareler yan yana, sıra numarası; dokun = seç (araç sırası klibe uygulanır). */
@Composable
private fun KlipCubugu(i: Int, k: Klip, x: Float, w: Float, izGen: Float, secili: Boolean, pxMs: Float = 0f,
                       kirpUc: ((Int, Long) -> Unit)? = null, uca: ((String) -> Unit)? = null, tasi: (Float) -> Unit = {},
                       sesli: Boolean = false, sesDegis: ((Float) -> Unit)? = null, solmaDegis: ((Boolean, Long) -> Unit)? = null, sec: () -> Unit) {
    var surDx by remember { mutableFloatStateOf(0f) }; var surIyor by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val yog = LocalDensity.current
    val resim by produceState<ImageBitmap?>(null, k.uri, k.basMs) { value = Medya.kucukResim(ctx, k, 160)?.asImageBitmap() }
    val sekil = cubukSekil
    // 4.98 (Ahmet: "Kırp bölümü gereksiz; Katmanlar'da klibi seçince sağında solunda kalın çizgiler olsun, sağdan ve soldan kesip kısaltayım"):
    // seçili klibin iki yanında kalın tutamaç. Sol = başı kısalt/uzat, sağ = sonu kısalt/uzat. Sürüklerken çubuk canlı değişir ve süre görünür,
    // bırakınca kırpılır (geri al çalışır). Sınırlar: video kaynağın başı/sonu, en az 0,3 sn; fotoğrafta süre 0,5–60 sn.
    val ucMs = if (k.foto) 500L else 300L
    val solMin = if (k.foto) -(60_000L - k.fotoSureMs).coerceAtLeast(0) else -k.basMs      // sola uzatma sınırı (ms, negatif)
    val solMax = (k.sureMs - ucMs).coerceAtLeast(0)                                        // sağa kısaltma sınırı
    val sagMin = -(k.sureMs - ucMs).coerceAtLeast(0)
    val sagMax = if (k.foto) (60_000L - k.fotoSureMs).coerceAtLeast(0) else (k.kaynakSureMs - k.sonMs).coerceAtLeast(0)
    var gec by remember { mutableStateOf<Pair<Float, Float>?>(null) }   // (sol px, sağ px) — sürüklerken canlı
    val (gsl, gsr) = gec ?: (0f to 0f)
    val gx = x + gsl; val gw = (w - gsl + gsr).coerceAtLeast(6f)
    val (vx, vw, kay) = gorunur(gx, gw, izGen)
    if (vw <= 0f) return
    val tutPx = with(yog) { 26.dp.toPx() }
    var ucMenu by remember { mutableIntStateOf(0) }   // 5.68: sarı uca basınca — -1 baş · 1 son
    val kayG by rememberUpdatedState(kay); val gwG by rememberUpdatedState(gw); val ucaG by rememberUpdatedState(uca); val seciliG by rememberUpdatedState(secili)
    Box(Modifier.offset { IntOffset((vx + surDx).roundToInt(), if (surIyor) -6 else 0) }.width(with(yog) { vw.toDp() }).fillMaxHeight()
        .graphicsLayer { if (surIyor) { alpha = 0.85f; scaleY = 1.06f } }
        .padding(horizontal = 1.dp).clip(sekil).background(Renk.kart2)
        .border(if (secili || surIyor) 2.dp else 0.5.dp, if (surIyor) Renk.turuncu else if (secili) Renk.yazi else Renk.cizgi, sekil)
        .pointerInput(k.id) { detectTapGestures(onTap = { sec() }) }
        .then(if (!secili || kirpUc == null || pxMs <= 0f) Modifier else Modifier.pointerInput(k.id, secili, k.basMs, k.sonMs, k.fotoSureMs, pxMs) {
            awaitEachGesture {
                val ilk = awaitFirstDown(requireUnconsumed = false)
                val g = ilk.position.x - kayG
                val yan = if (g < tutPx) -1 else if (g > gwG - tutPx) 1 else 0
                if (yan == 0) return@awaitEachGesture          // gövde: zaman çizelgesi kayar · uzun basınca klip taşınır (eskisi gibi)
                ilk.consume(); var top = 0f; var enCok = 0f; var kalkti = false; gec = 0f to 0f
                while (true) {
                    val ev = awaitPointerEvent(); val c = ev.changes.firstOrNull { it.id == ilk.id } ?: break
                    if (!c.pressed) { kalkti = true; c.consume(); break }
                    top += c.position.x - c.previousPosition.x; enCok = maxOf(enCok, (c.position - ilk.position).getDistance()); c.consume()
                    if (enCok < viewConfiguration.touchSlop) continue      // 5.68: kıpırdamadan basmak = uç menüsü; sürükleme sayılmaz
                    val ms = (top / pxMs).toLong().coerceIn(if (yan < 0) solMin else sagMin, if (yan < 0) solMax else sagMax)
                    gec = if (yan < 0) (ms * pxMs) to 0f else 0f to (ms * pxMs)
                }
                val (a, b) = gec ?: (0f to 0f); gec = null
                val dMs = ((if (yan < 0) a else b) / pxMs).toLong()
                if (enCok < viewConfiguration.touchSlop) { if (kalkti && ucaG != null) ucMenu = yan }
                else if (kotlin.math.abs(dMs) >= 40) kirpUc(yan, dMs)
            }
        })
        .pointerInput(k.id, i) {
            detectDragGesturesAfterLongPress(
                // 5.68: sarı uçta basılı tutmak klibi taşımaz (uç menüsü / kesme oradadır)
                onDragStart = { t -> val g = t.x - kayG; if (!(seciliG && (g < tutPx || g > gwG - tutPx))) { surIyor = true; surDx = 0f; sec() } },
                onDragEnd = { if (surIyor) { val d = surDx; surIyor = false; surDx = 0f; tasi(d) } },
                onDragCancel = { surIyor = false; surDx = 0f },
            ) { ch, d -> ch.consume(); if (surIyor) surDx += d.x }
        }) {
        resim?.let { im ->
            Canvas(Modifier.fillMaxSize()) {
                val h = size.height; val tw = (h * im.width / im.height.coerceAtLeast(1)).coerceAtLeast(8f)
                // kareler klibin gerçek başına göre dizilir (ekran dışı kısım atlanır), kaydırınca kareler de kayar
                var xx = kay + kotlin.math.floor(-kay / tw) * tw
                while (xx < size.width) {
                    drawImage(im, IntOffset.Zero, IntSize(im.width, im.height), IntOffset(xx.toInt(), 0), IntSize(tw.toInt() + 1, h.toInt()))
                    xx += tw
                }
            }
        }
        val tutVar = secili && kirpUc != null && pxMs > 0f
        if (uca != null) Box(Modifier.align(if (ucMenu < 0) Alignment.BottomStart else Alignment.BottomEnd)) {
            UcMenu(ucMenu < 0, ucMenu != 0, { ucMenu = 0 }, KLIP_UC_NOT) { t -> uca(t) } }
        if (kay > -4f) Text("${i + 1}", color = Color.White, fontSize = if (Duzen.kutulu) 11.sp else 9.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = if (tutVar) 17.dp else if (Duzen.kutulu) 5.dp else 3.dp, top = if (Duzen.kutulu) 5.dp else 3.dp, end = 3.dp, bottom = 3.dp)
                .clip(RoundedCornerShape(if (Duzen.kutulu) 6.dp else 4.dp)).background(Color(0xAA000000)).padding(horizontal = if (Duzen.kutulu) 5.dp else 3.dp))
        if (tutVar) {
            // kalın kesme tutamaçları (eski Kırp sayfasındaki çubuklar gibi) + ortada tutma çizgisi; çerçeve vurgu renginde
            Box(Modifier.matchParentSize().border(2.5.dp, Renk.turuncu, sekil))
            if (kay > -1f) Box(Modifier.align(Alignment.CenterStart).width(14.dp).fillMaxHeight().background(Renk.turuncu), contentAlignment = Alignment.Center) {
                Box(Modifier.width(4.dp).fillMaxHeight(0.5f).clip(RoundedCornerShape(2.dp)).background(Renk.turuncuM)) }
            if (vx + vw >= gx + gw - 1f) Box(Modifier.align(Alignment.CenterEnd).width(14.dp).fillMaxHeight().background(Renk.turuncu), contentAlignment = Alignment.Center) {
                Box(Modifier.width(4.dp).fillMaxHeight(0.5f).clip(RoundedCornerShape(2.dp)).background(Renk.turuncuM)) }
            if (gec != null) Text(sureOndalik((gw / pxMs).toLong()), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        // 5.24 (Ahmet: "videonun sesi kısılır, artırarak açılır, tamamen kapatılır — katmanlarda"): seçili, sesli klipte
        // beyaz ses çizgisi: yukarı/aşağı sürükle = ses düzeyi (%0–150; en alt = kapalı) · üst köşe tutamaçları = yavaşça açılma/kısılma
        if (tutVar && sesli && gec == null) {
            var sv by remember(k.ses, k.sessiz) { mutableFloatStateOf(if (k.sessiz) 0f else k.ses) }
            var surS by remember { mutableStateOf(false) }
            val ucBos = with(yog) { 28.dp.toPx() }
            Canvas(Modifier.matchParentSize()) {
                val h = size.height; val y = h * 0.15f + (h * 0.75f) * (1f - (sv / 1.5f).coerceIn(0f, 1f))
                drawLine(if (sv <= 0.001f) Renk.kirmizi else Color.White, Offset(kay + ucBos * 0.6f, y), Offset(kay + gw - ucBos * 0.6f, y), 3f)
            }
            Box(Modifier.matchParentSize().padding(horizontal = 28.dp).padding(top = 20.dp)
                .pointerInput(k.id) {
                    detectVerticalDragGestures(onDragStart = { surS = true }, onDragEnd = { surS = false; sesDegis?.invoke(sv) }, onDragCancel = { surS = false }) { ch, dy ->
                        ch.consume(); sv = (sv - dy / (size.height * 1.2f) * 1.5f).coerceIn(0f, 1.5f)
                    }
                })
            if (surS) Text(if (sv <= 0.001f) "Ses kapalı" else "Ses %${(sv * 100).roundToInt()}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 2.dp))
            if (solmaDegis != null) SolmaTutamaclari(k.sesGirisMs, k.sesCikisMs, gw, kay, pxMs, degis = solmaDegis)
        }
    }
}

/** Katman çubuğu: dokun = seç; seçiliyken uçlar = başı/sonu, gövde = kaydır (yatay) ve satır değiştir (dikey). */
@Composable
private fun KatmanCubugu(vm: EditorDurum, o: KatmanOge, i: Int, n: Int, x: Float, w: Float, secili: Boolean, pxMs: Float, toplam: Long, izGen: Float) {
    val ctx = LocalContext.current
    val yog = LocalDensity.current
    val renk = katRenk(o.tur)
    val oG by rememberUpdatedState(o); val iG by rememberUpdatedState(i)
    var gec by remember { mutableStateOf<Triple<Float, Float, Float>?>(null) }   // (sol px, sağ px, dikey px)
    val (sl, sr, dy) = gec ?: Triple(0f, 0f, 0f)
    val ucPx = with(yog) { 36.dp.toPx() }   // 5.38: kalın sarı uç (22 dp) + geniş dokunma alanı
    val satirPx = with(yog) { SATIR.toPx() }
    val sekil = cubukSekil
    val kucuk by produceState<ImageBitmap?>(null, o.yol, o.tur) {
        value = if (o.tur == "gorsel" && o.yol.isNotEmpty()) withContext(Dispatchers.IO) {
            try {
                val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(o.yol, op)
                var s = 1; while (maxOf(op.outWidth, op.outHeight) / (s * 2) >= 96) s *= 2
                BitmapFactory.decodeFile(o.yol, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
            } catch (_: Exception) { null }
        } else null
    }
    val dalga by produceState<FloatArray?>(null, o.yol, o.tur) { value = if (o.tur == "ses" && o.yol.isNotEmpty()) Dalga.oku(ctx, o.yol) else null }
    val gx = x + sl; val gw = (w - sl + sr).coerceAtLeast(8f)
    val (vx, vw, kay) = gorunur(gx, gw, izGen)
    val kayG by rememberUpdatedState(kay); val gwG by rememberUpdatedState(gw)
    var ucMenu by remember { mutableIntStateOf(0) }   // -1 baş menüsü · 1 son menüsü (3.44)
    if (vw <= 0f && gec == null) return
    val solGor = kay > -1f; val sagGor = vx + vw >= gx + gw - 1f
    Box(
        Modifier.offset { IntOffset(vx.roundToInt(), dy.roundToInt()) }.width(with(yog) { vw.coerceAtLeast(1f).toDp() }).fillMaxHeight()
            .clip(sekil).background(renk.copy(alpha = (if (secili) 0.85f else if (Duzen.kutulu) 0.42f else 0.55f) * (if (o.gizli) 0.5f else 1f)))
            .border(if (secili) 2.dp else if (Duzen.kutulu) 1.5.dp else 0.dp, if (secili) Renk.yazi else if (Duzen.kutulu) renk.copy(alpha = 0.9f) else Color.Transparent, sekil)
            .pointerInput(o.id, secili) { detectTapGestures(
                // 4.17 (kalıcı kural, bütün katmanlarda): dokun = yalnız seç (uçlarda kalın tutamaçlar çıkar) · seçiliyken sürükle = sağa/sola taşı,
                // uçtan sürükle = kısalt/uzat · uzun bas = menü (başına git, klip/video başı-sonu, başa taşı, ses, Sil; basılan uca göre sıralı) ·
                // çift dokun = ayar (ses → ses düzeyi penceresi, yazı → düzenle, diğerleri → katmanın başına git)
                onTap = { vm.seciliKatman.value = o.id },
                onDoubleTap = {
                    vm.seciliKatman.value = o.id
                    when (o.tur) { "ses" -> vm.sesPenceresi.value = o.id; "metin" -> if (!o.kilitli) vm.katmanDuzenle.value = o.id else vm.git(o.basMs); else -> vm.git(o.basMs) }
                },
                onPress = { t -> val g = t.x - kayG
                    if (!(secili && (g < ucPx || g > gwG - ucPx))) uzunBas(2000) { vm.seciliKatman.value = o.id; ucMenu = if (g < ucPx * 1.6f) -2 else 2 } }) }   // 5.38: uçta dokunma menüsü sesSurukle'de   // 5.30: menü 2 sn basılı tutunca
            .then(if (o.kilitli) Modifier else Modifier.pointerInput(o.id, w, secili) {
                var yan = 0
                // 3.45: seçili değilken basılı tut + sürükle = seç ve taşı (yatay kaydırma çizelgeyi sarar); seçiliyken doğrudan sürükle.
                // Yukarı/aşağı sürükle = satır değiştir (yukarı = öne, aşağı = arkaya)
                val surukle: suspend androidx.compose.ui.input.pointer.PointerInputScope.(
                    (Offset) -> Unit, () -> Unit, () -> Unit, (androidx.compose.ui.input.pointer.PointerInputChange, Offset) -> Unit) -> Unit =
                    if (secili) { bas, bit, ipt, h ->   // 5.33/5.38: bütün katmanlar — sarı uca dokun = menü, uçtan sürükle = kes; ses katmanında gövde basılı tutup taşınır
                        val tutY = 32.dp.toPx(); val tutX = 20.dp.toPx(); val ic = 58.dp.toPx()
                        sesSurukle(uc = { t -> val g = t.x - kayG; val u = minOf(ucPx, gwG / 3f); if (g < u) -1 else if (g > gwG - u) 1 else 0 }, ucMenu = { y -> ucMenu = 3 * y },
                            govdeHemen = oG.tur != "ses",
                            korunan = { t -> val oo = oG; oo.tur == "ses" && t.y < tutY && (kotlin.math.abs(t.x - (kayG + ic + oo.sesGirisMs * pxMs)) < tutX ||
                                kotlin.math.abs(t.x - (kayG + gwG - ic - oo.sesCikisMs * pxMs)) < tutX) },
                            bas = bas, bit = bit, ipt = ipt, h = h) }
                    else { _, _, _, _ -> }   // 4.17: önce dokun = seç, sonra sürükle (uzun bas menüye ayrıldı)
                surukle(
                    { t -> val g = t.x - kayG; val u = minOf(ucPx, gwG / 3f); yan = if (!secili) 0 else if (g < u) -1 else if (g > gwG - u) 1 else 0; gec = Triple(0f, 0f, 0f) },
                    {
                        val (a, b, v) = gec ?: Triple(0f, 0f, 0f); gec = null
                        val oo = oG
                        val enUzun = if (oo.tur == "ses" && oo.kaynakSureMs > 0) ((oo.kaynakSureMs - oo.kaynakBasMs) / oo.hiz.coerceAtLeast(0.25f)).toLong() else Long.MAX_VALUE
                        when (yan) {
                            -1 -> {
                                val d = (a / pxMs).toLong()
                                val yeniBas = (oo.basMs + d).coerceIn(0, oo.sonMs - 300)
                                val fark = yeniBas - oo.basMs
                                vm.katmanDegis(oo.id) { it.copy(basMs = yeniBas, kaynakBasMs = (it.kaynakBasMs + (fark * it.hiz).toLong()).coerceAtLeast(0)) }
                            }
                            1 -> {
                                val d = (b / pxMs).toLong()
                                vm.katmanDegis(oo.id) { it.copy(sonMs = (it.sonMs + d).coerceIn(it.basMs + 300, minOf(toplam, it.basMs + enUzun))) }
                            }
                            else -> {
                                val d = (a / pxMs).toLong(); val L = oo.sonMs - oo.basMs
                                val yb = (oo.basMs + d).coerceIn(0, (toplam - L).coerceAtLeast(0))
                                if (yb != oo.basMs) vm.katmanDegis(oo.id) { it.copy(basMs = yb, sonMs = yb + L) }
                                // dikey: satır (katman sırası) değiştir; aşağı = alttaki katman
                                val adim = (v / satirPx).roundToInt()
                                if (adim != 0) { vm.katmanTasi(iG, (iG - adim).coerceIn(0, n - 1)); vm.mesaj.value = if (adim < 0) "Öne alındı" else "Arkaya gönderildi" }
                            }
                        }
                    },
                    { gec = null },
                ) { ch, d ->
                    ch.consume()
                    val (a, b, v) = gec ?: Triple(0f, 0f, 0f)
                    gec = when (yan) {
                        -1 -> Triple(a + d.x, b, v)
                        1 -> Triple(a, b + d.x, v)
                        else -> Triple(a + d.x, b + d.x, v + d.y)
                    }
                }
            }),
    ) {
        when (o.tur) {
            "ses" -> dalga?.let { DalgaCiz(it, o.kaynakBasMs + (-kay / pxMs * o.hiz).toLong(), o.hiz, Color.White.copy(alpha = 0.85f)) }
            "gorsel" -> kucuk?.let { im ->
                Canvas(Modifier.fillMaxSize()) {
                    val h = size.height; val tw = (h * im.width / im.height.coerceAtLeast(1)).coerceAtLeast(8f)
                    drawImage(im, IntOffset.Zero, IntSize(im.width, im.height), IntOffset((kay + 4f).toInt(), 0), IntSize(tw.toInt(), h.toInt()))
                }
            }
        }
        val yazi = when (o.tur) { "metin" -> o.metin.lineSequence().firstOrNull() ?: ""; "cikartma" -> o.metin; else -> o.ad }
        val cy = Renk.cubukYazi
        if (Duzen.kutulu && o.tur != "gorsel") Row(Modifier.align(Alignment.CenterStart).padding(start = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Simge(turSimgeC(o.tur), cy, 16.dp); Spacer(Modifier.width(7.dp))   // 5.10: başta tür simgesi
            Text(yazi, color = cy, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        } else
        Text(yazi, color = cy, fontSize = if (Duzen.kutulu) 12.5.sp else 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = if (o.tur == "gorsel" && solGor) 40.dp else 12.dp, end = 12.dp))
        if (secili && !o.kilitli) {   // 5.37: her katmanda müzikteki gibi sarı uçlar (3 sn basılı = uç menüsü)
            Box(Modifier.matchParentSize().border(2.5.dp, Renk.turuncu, sekil))
            if (solGor) Box(Modifier.align(Alignment.CenterStart).width(22.dp).fillMaxHeight().background(Renk.turuncu), contentAlignment = Alignment.Center) {
                Box(Modifier.width(4.dp).fillMaxHeight(0.5f).clip(RoundedCornerShape(2.dp)).background(Renk.turuncuM)) }
            if (sagGor) Box(Modifier.align(Alignment.CenterEnd).width(22.dp).fillMaxHeight().background(Renk.turuncu), contentAlignment = Alignment.Center) {
                Box(Modifier.width(4.dp).fillMaxHeight(0.5f).clip(RoundedCornerShape(2.dp)).background(Renk.turuncuM)) }
        }
        // 5.24: ses katmanında yavaşça açılma / kısılma tutamaçları (müzik ve klip sesiyle aynı)
        if (secili && !o.kilitli && o.tur == "ses" && gec == null)
            SolmaTutamaclari(o.sesGirisMs, o.sesCikisMs, gw, kay, pxMs) { bas, v -> vm.katmanDegis(o.id) { if (bas) it.copy(sesGirisMs = v) else it.copy(sesCikisMs = v) } }
        if (o.kilitli) Simge("kapat", Color.White, 12.dp, Modifier.align(Alignment.TopEnd).padding(2.dp))
        Box(Modifier.align(if (ucMenu < 0) Alignment.BottomStart else Alignment.BottomEnd)) {
            val solUc = ucMenu < 0
            if (ucMenu == 3 || ucMenu == -3) UcMenu(solUc, true, { ucMenu = 0 }) { t -> vm.katmanDegis(o.id) { vm.katmanUc(it, t) } }
            DropdownMenu(expanded = ucMenu == 2 || ucMenu == -2 || ucMenu == 1 || ucMenu == -1, onDismissRequest = { ucMenu = 0 }, containerColor = Renk.kart) {
                // 3.51: tek, eksiksiz menü — dokunulan uca göre sıralanır (sağ uç: sonlar önce, sol uç: başlar önce); ses katmanında ses düzeyi
                // 3.72: başta "Katmanın başına git" (oynatıcı), yazıda "Yazıyı düzenle"; uzun basınca en altta Sil. Kilitliyken yalnız gitme/sil.
                fun sec(t: String) { vm.katmanDegis(o.id) { vm.katmanUc(it, t) }; if (t == "basaTasi") vm.git(0); ucMenu = 0 }
                androidx.compose.material3.DropdownMenuItem(text = { Text("Katmanın başına git", color = Renk.yazi) },
                    trailingIcon = { Simge("oynat", Renk.turuncu, 16.dp) }, onClick = { ucMenu = 0; vm.git(o.basMs) })
                if (o.tur == "metin" && !o.kilitli) androidx.compose.material3.DropdownMenuItem(text = { Text("Yazıyı düzenle", color = Renk.yazi) },
                    trailingIcon = { Simge("degistir", Renk.turuncu, 16.dp) }, onClick = { ucMenu = 0; vm.katmanDuzenle.value = o.id })
                val basl = listOf("klipBas" to ("Klip başı" to "|‹"), "videoBas" to ("Video başı" to "|«"))
                val sonl = listOf("klipSon" to ("Klip sonu" to "›|"), "videoSon" to ("Video sonu" to "»|"))
                if (!o.kilitli) (if (solUc) basl + sonl else sonl + basl).plus("basaTasi" to ("Videonun başına taşı" to "|◀")).forEach { (t, ad) ->
                    androidx.compose.material3.DropdownMenuItem(text = { Text(ad.first, color = Renk.yazi) },
                        trailingIcon = { Text(ad.second, color = Renk.turuncu, fontWeight = FontWeight.Bold) }, onClick = { sec(t) })
                }
                if (ucMenu == 2 || ucMenu == -2) androidx.compose.material3.DropdownMenuItem(text = { Text("Sil", color = Renk.kirmizi, fontWeight = FontWeight.SemiBold) },
                    trailingIcon = { Simge("sil", Renk.kirmizi, 16.dp) }, onClick = { ucMenu = 0; vm.katmanSil(o.id); vm.mesaj.value = "Silindi · geri al ile geri gelir" })
                if (o.tur == "ses") androidx.compose.material3.DropdownMenuItem(text = { Text(if (o.ses <= 0.001f) "Ses düzeyi · kapalı" else "Ses düzeyi · %${(o.ses * 100).roundToInt()}", color = Renk.yazi) },
                    trailingIcon = { Simge(if (o.ses <= 0.001f) "sessiz" else "ses", Renk.turkuaz, 18.dp) }, onClick = { ucMenu = 0; vm.sesPenceresi.value = o.id })
            }
        }
    }
}

/** Klip yazısı / takip yazısı çubuğu: dokun = o sahneye git ve düzenleme penceresini aç. */
@Composable
private fun EkCubuk(yazi: String, x: Float, w: Float, izGen: Float, renk: Color, ac: () -> Unit) {
    val yog = LocalDensity.current
    val (vx, vw, _) = gorunur(x, w.coerceAtLeast(6f), izGen)
    if (vw <= 0f) return
    Box(Modifier.offset { IntOffset(vx.roundToInt(), 0) }.width(with(yog) { vw.toDp() }).fillMaxHeight()
        .clip(cubukSekil).background(renk.copy(alpha = 0.5f)).clickable(onClick = ac)) {
        Text(yazi, color = Renk.cubukYazi, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp))
    }
}

/** 4.73: hazır öğe (giriş başlığı, özet…) — çizelgede satırı, çubuk(lar)ı ve ayar sayfasının yeri (bölüm, alt menü, alt sayfa). */
private class HazirOge(val anahtar: String, val ad: String, val simge: String, val renk: Color, val yazi: String,
                       val araliklar: List<Pair<Long, Long>>, val yer: Triple<String, String, String?>, val kapali: Boolean = false) {
    val a: Long get() = araliklar.firstOrNull()?.first ?: 0L
}

private fun hazirOgeler(p: Proje): List<HazirOge> {
    val l = ArrayList<HazirOge>()
    val T = p.toplamMs
    val eski = Duzen.hazirEski
    fun aralik(a: Long, b: Long) = a.coerceIn(0, T) to b.coerceIn(0, T)
    val g = p.giris
    if (g.nokta || g.logoBuyu || g.bokeh) {
        val son = maxOf(if (g.nokta) GirisEfekt.NOKTA_MS else 0L, GirisEfekt.logoAralik(p)?.second ?: 0L, if (g.bokeh) g.bokehMs else 0L)
        l += HazirOge("acilis", "Açılış efekti", "yildiz", Color(0xFFFFC107), listOfNotNull(if (g.nokta) "Nokta" else null, if (g.logoBuyu) "Logo" else null, if (g.bokeh) "Bokeh" else null).joinToString(" · "),
            listOf(aralik(0, son.coerceAtLeast(300))), if (eski) Triple("gorunum", "sablon", "giris") else Triple("hazirb", "hazirlar", "acilis"))
    }
    if (g.acik) {
        val (a, b) = Zaman.girisAralik(p)
        l += HazirOge("giris", "Giriş başlığı", "baslik", Color(0xFFD9CF5A), g.baslik.replace("|", " ").ifBlank { g.alt }.ifBlank { "Başlık" },
            listOf(aralik(a, b)), if (eski) Triple("gorunum", "sablon", "giris") else Triple("hazirb", "hazirlar", "girisb"))
    }
    GirisEfekt.ozetAralik(p)?.let { (a, b) ->
        l += HazirOge("ozet", "Özet", "altyazi", Color(0xFF64B5F6), p.ozet.baslik.ifBlank { "Özet" }, listOf(aralik(a, b)), Triple("gorunum", "sablon", "ozet"))
    }
    if (p.hatirlatici.acik && p.klipler.isNotEmpty()) {
        val (a, b) = Zaman.hatirlaticiAralik(p)
        l += HazirOge("abone", "Abone", "zil", Color(0xFFE53935), p.hatirlatici.yazi.ifBlank { "Abone ol" }, listOf(aralik(a, b)), Triple("gorunum", "sablon", "abone"))
    }
    if (p.kapanisMs > 0) l += HazirOge("kapanis", "Kapanış", "kalp", Color(0xFFEC407A), p.kapanis.yazi.ifBlank { "Kapanış" },
        listOf(aralik(p.klipMs, T)), Triple("gorunum", "sablon", "kapanis"))
    if (p.logo != null && T > 0) l += HazirOge("logo", "Logo", "logo", Color(0xFF26A69A), "Logo", listOf(aralik(p.logo.basMs, if (p.logo.sonMs < 0) T else p.logo.sonMs)), Triple("yayin", "logo", null))
    if (p.altyazilar.isNotEmpty()) l += HazirOge("altyazi", "Altyazı", "altyazi", Color(0xFF90A4AE), "",
        p.altyazilar.map { aralik(it.basMs, it.sonMs) }, Triple("metin", "altyazi", "satir"), kapali = !p.altyaziStil.acik)
    return l
}

/** 5.68 (Ahmet: "katmanlardaki tüm klipler, müzikler, yazılar ne varsa sağda ve solda tutamaçlar olsun; üzerine bastırınca klip başı, klip sonu,
 *  video başı, video sonu gelsin"): kendi çubuğu olmayan bütün öğelerin (arkada yazı, takip yazısı, kesilen nesne, hazır öğeler) ortak çubuğu.
 *  Kural katmanlarla aynı: dokun = seç · seçiliyken bir daha dokun = düzenle · gövdeden sürükle = taşı · sarı uçtan sürükle = kısalt/uzat · sarı uca bas = uç menüsü. */
@Composable
private fun AralikCubugu(anahtar: String, yazi: String, x: Float, w: Float, izGen: Float, pxMs: Float, renk: Color, secili: Boolean,
                         sec: () -> Unit, duzenle: () -> Unit, zaman: (Int, Long) -> Unit, uca: (String) -> Unit, uzun: (() -> Unit)? = null, ek: @Composable BoxScope.() -> Unit = {}) {
    val yog = LocalDensity.current
    val ucPx = with(yog) { 36.dp.toPx() }
    var gec by remember { mutableStateOf<Pair<Float, Float>?>(null) }      // (sol px, sağ px) — sürüklerken canlı
    var menu by remember { mutableIntStateOf(0) }                          // -1 baş ucu · 1 son ucu
    val (sl, sr) = gec ?: (0f to 0f)
    val gx = x + sl; val gw = (w - sl + sr).coerceAtLeast(8f)
    val (vx, vw, kay) = gorunur(gx, gw, izGen)
    // sürükleme sırasında hep güncel değerler okunur (ilk çizimdeki hali ezberlenmez)
    val kayG by rememberUpdatedState(kay); val gwG by rememberUpdatedState(gw); val pxG by rememberUpdatedState(pxMs); val secili_ by rememberUpdatedState(secili)
    val secG by rememberUpdatedState(sec); val duzenleG by rememberUpdatedState(duzenle); val zamanG by rememberUpdatedState(zaman); val uzunG by rememberUpdatedState(uzun)
    if (vw <= 0f && gec == null) return
    val solGor = kay > -1f; val sagGor = vx + vw >= gx + gw - 1f
    Box(Modifier.offset { IntOffset(vx.roundToInt(), 0) }.width(with(yog) { vw.coerceAtLeast(1f).toDp() }).fillMaxHeight().clip(cubukSekil)
        .background(renk.copy(alpha = (if (secili) 0.85f else 0.5f) * renk.alpha))
        .border(if (secili) 2.dp else 0.dp, if (secili) Renk.yazi else Color.Transparent, cubukSekil)
        .pointerInput(anahtar) { detectTapGestures(onTap = { if (secili_) duzenleG() else secG() }, onPress = { t -> val g = t.x - kayG; val ucta = secili_ && (g < ucPx || g > gwG - ucPx)      // uçta basılı tutmak uç menüsüdür
            if (uzunG != null && !ucta) uzunBas(2000) { uzunG?.invoke() } }) }
        .then(if (!secili) Modifier else Modifier.pointerInput(anahtar) {
            var yan = 0
            fun uc(t: Offset): Int { val g = t.x - kayG; val u = minOf(ucPx, gwG / 3f); return if (g < u) -1 else if (g > gwG - u) 1 else 0 }
            sesSurukle(uc = { uc(it) }, korunan = { false }, ucMenu = { y -> menu = y }, govdeHemen = true,
                bas = { t -> yan = uc(t); gec = 0f to 0f },
                bit = { val (l, r) = gec ?: (0f to 0f); gec = null; zamanG(yan, ((if (yan == 1) r else l) / pxG).toLong()) },
                ipt = { gec = null }) { _, d -> val (l, r) = gec ?: (0f to 0f)
                gec = when (yan) { -1 -> (l + d.x) to r; 1 -> l to (r + d.x); else -> (l + d.x) to (r + d.x) } }
        })) {
        if (yazi.isNotEmpty()) Text(yazi, color = Renk.cubukYazi, fontSize = if (Duzen.kutulu) 12.5.sp else 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = if (secili && solGor) 28.dp else 10.dp, end = if (secili && sagGor) 28.dp else 8.dp))
        if (secili) {
            SariUclar(solGor, sagGor, gw)
            if (gec != null) Text(sureOndalik((gw / pxMs).toLong()), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        Box(Modifier.align(if (menu < 0) Alignment.BottomStart else Alignment.BottomEnd)) { UcMenu(menu < 0, menu != 0, { menu = 0 }, sec = uca) }
        ek()
    }
}

/** Seçili çubuğun sarı çerçevesi ve iki ucu. Kısa çubukta uçlar ortada boşluk bırakır (çubuğun dörtte birini geçmez). */
@Composable
private fun BoxScope.SariUclar(solGor: Boolean, sagGor: Boolean, gw: Float) {
    val ucGen = with(LocalDensity.current) { minOf(22.dp.toPx(), gw / 4f).toDp() }
    Box(Modifier.matchParentSize().border(2.5.dp, Renk.turuncu, cubukSekil))
    for ((gor, yer) in listOf(solGor to Alignment.CenterStart, sagGor to Alignment.CenterEnd)) if (gor) Box(Modifier.align(yer).width(ucGen).fillMaxHeight().background(Renk.turuncu), contentAlignment = Alignment.Center) {
        Box(Modifier.width(4.dp).fillMaxHeight(0.5f).clip(RoundedCornerShape(2.dp)).background(Renk.turuncuM)) }
}

/** 5.65: altyazı satırının çubuğu — katmanlarla aynı kural: dokun = seç · seçiliyken gövdeden sürükle = taşı · sarı uçtan sürükle = kısalt/uzat · çift dokun = yazıyı düzenle. */
@Composable
private fun AltyaziCubugu(vm: EditorDurum, a: Altyazi, x: Float, w: Float, izGen: Float, pxMs: Float, renk: Color, secili: Boolean, sec: () -> Unit, duzenle: () -> Unit) {
    val yog = LocalDensity.current
    val ucPx = with(yog) { 36.dp.toPx() }
    var gec by remember { mutableStateOf<Pair<Float, Float>?>(null) }      // (sol px, sağ px) — sürüklerken canlı
    var menu by remember { mutableIntStateOf(0) }                          // 5.68: sarı uca basınca — -1 baş · 1 son
    val (sl, sr) = gec ?: (0f to 0f)
    val gx = x + sl; val gw = (w - sl + sr).coerceAtLeast(8f)
    val (vx, vw, kay) = gorunur(gx, gw, izGen)
    // sürükleme sırasında hep güncel değerler okunur (ilk çizimdeki hali ezberlenmez)
    val kayG by rememberUpdatedState(kay); val gwG by rememberUpdatedState(gw); val aG by rememberUpdatedState(a); val pxG by rememberUpdatedState(pxMs)
    val secG by rememberUpdatedState(sec); val duzenleG by rememberUpdatedState(duzenle)
    if (vw <= 0f && gec == null) return
    val solGor = kay > -1f; val sagGor = vx + vw >= gx + gw - 1f
    Box(Modifier.offset { IntOffset(vx.roundToInt(), 0) }.width(with(yog) { vw.coerceAtLeast(1f).toDp() }).fillMaxHeight().clip(cubukSekil)
        .background(renk.copy(alpha = (if (secili) 0.85f else 0.5f) * renk.alpha))
        .border(if (secili) 2.dp else 0.dp, if (secili) Renk.yazi else Color.Transparent, cubukSekil)
        .pointerInput(a.id) { detectTapGestures(onTap = { secG() }, onDoubleTap = { duzenleG() }) }
        .then(if (!secili) Modifier else Modifier.pointerInput(a.id) {
            var yan = 0
            fun uc(t: Offset): Int { val g = t.x - kayG; val u = minOf(ucPx, gwG / 3f); return if (g < u) -1 else if (g > gwG - u) 1 else 0 }
            sesSurukle(uc = { uc(it) }, korunan = { false }, ucMenu = { y -> menu = y }, govdeHemen = true,
                bas = { t -> yan = uc(t); gec = 0f to 0f },
                bit = { val (l, r) = gec ?: (0f to 0f); gec = null
                    when (yan) { -1 -> vm.altyaziUc(aG.id, -1, aG.basMs + (l / pxG).toLong()); 1 -> vm.altyaziUc(aG.id, 1, aG.sonMs + (r / pxG).toLong())
                        else -> vm.altyaziTasi(aG.id, aG.basMs + (l / pxG).toLong()) } },
                ipt = { gec = null }) { _, d -> val (l, r) = gec ?: (0f to 0f)
                gec = when (yan) { -1 -> (l + d.x) to r; 1 -> l to (r + d.x); else -> (l + d.x) to (r + d.x) } }
        })) {
        Text(a.metin.replace('\n', ' ').ifBlank { "Boş · yazı ekle" }, color = Renk.cubukYazi, fontSize = if (Duzen.kutulu) 12.5.sp else 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = if (secili && solGor) 28.dp else 10.dp, end = if (secili && sagGor) 28.dp else 8.dp))
        if (secili) {
            SariUclar(solGor, sagGor, gw)
            if (gec != null) Text(sureOndalik((a.basMs + (sl / pxMs).toLong()).coerceAtLeast(0)) + " · " + sureOndalik((gw / pxMs).toLong()), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        Box(Modifier.align(if (menu < 0) Alignment.BottomStart else Alignment.BottomEnd)) { UcMenu(menu < 0, menu != 0, { menu = 0 }) { u -> vm.altyaziUca(a.id, u) } }
    }
}

/** 5.65: çizelgeden altyazı yazma / düzeltme. */
@Composable
private fun AltyaziDiyalog(a: Altyazi, yaz: (String) -> Unit, kapat: () -> Unit) {
    var m by remember(a.id) { mutableStateOf(a.metin) }
    AlertDialog(onDismissRequest = kapat, containerColor = Renk.kart,
        title = { Text("Altyazı · ${sureOndalik(a.basMs)} → ${sureOndalik(a.sonMs)}", color = Renk.yazi, fontSize = 15.sp) },
        text = { androidx.compose.material3.OutlinedTextField(m, { m = it }, Modifier.fillMaxWidth(), maxLines = 4, placeholder = { Text("Altyazıyı yaz") }) },
        dismissButton = { androidx.compose.material3.TextButton(onClick = kapat) { Text("Vazgeç", color = Renk.soluk) } },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { yaz(m.trim()); kapat() }) { Text("Tamam", color = Renk.turuncu) } })
}

/** Müzik / seslendirme çubuğu: ses dalgası; dokun = ilgili panel. */
@Composable
private fun SesCubugu(uri: String, ad: String, x: Float, w: Float, izGen: Float, renk: Color, kaynakBas: Long, sure: Long, hiz: Float, pxMs: Float,
                      secili: Boolean = false, sessiz: Boolean = false, sec: (() -> Unit)? = null,
                      kirp: ((Int, Long) -> Unit)? = null, solma: Pair<Long, Long>? = null, solmaDegis: ((Boolean, Long) -> Unit)? = null,
                      uca: ((String) -> Unit)? = null, ac: () -> Unit) {
    val ctx = LocalContext.current
    var menuAcik by remember { mutableStateOf(0) }   // 5.36: sarı uç menüsü — 0 kapalı · -1 baş ucu · 1 son ucu
    val yog = LocalDensity.current
    val dalga by produceState<FloatArray?>(null, uri) { value = Dalga.oku(ctx, uri) }
    // 4.82 KÖK NEDEN ("ses klibinin başından/sonundan tutup kısaltamıyorum"): bu çubukta yalnız dokunma vardı, sürükleme hiç yoktu.
    // Katman çubuğuyla aynı kural: dokun = seç · seçiliyken uçtan sürükle = kısalt/uzat · gövdeden sürükle = taşı (kirp verilmişse).
    var gec by remember { mutableStateOf<Pair<Float, Float>?>(null) }      // (sol px, sağ px) — sürüklerken canlı
    val (sl, sr) = gec ?: (0f to 0f)
    val gx = x + sl; val gw = (w - sl + sr).coerceAtLeast(6f)
    val (vx, vw, kay) = gorunur(gx, gw, izGen)
    val kayG by rememberUpdatedState(kay); val gwG by rememberUpdatedState(gw)
    val ucPx = with(yog) { 36.dp.toPx() }   // 5.25 · 5.38: kalın sarı uç (22 dp) + geniş dokunma alanı
    val acG by rememberUpdatedState(ac); val secG by rememberUpdatedState(sec); val ucaG by rememberUpdatedState(uca)
    if (vw <= 0f) return
    Box(Modifier.offset { IntOffset(vx.roundToInt(), 0) }.width(with(yog) { vw.toDp() }).fillMaxHeight()
        .clip(cubukSekil).background(renk.copy(alpha = (if (secili) 0.85f else 0.45f) * (if (sessiz) 0.45f else 1f)))
        .border(if (secili) 2.dp else 0.dp, if (secili) Renk.yazi else Color.Transparent, cubukSekil)
        // 4.17: dokununca menü açılmaz; uzun bas / çift dokun = ayarlar · 4.68: dokun = seç (araç sırası bu sese uygulanır)
        .pointerInput(Unit) { detectTapGestures(onTap = { secG?.invoke() }, onLongPress = { acG() }, onDoubleTap = { acG() }) }   // 5.37: sabit anahtar
        .then(if (kirp == null || !secili) Modifier else Modifier.pointerInput(secili, x, w, solma) {
            var yan = 0
            val tutY = 32.dp.toPx(); val tutX = 20.dp.toPx(); val ic = 58.dp.toPx()
            sesSurukle(
                uc = { t -> val g = t.x - kayG; val u = minOf(ucPx, gwG / 3f); if (g < u) -1 else if (g > gwG - u) 1 else 0 },
                ucMenu = { y -> if (ucaG != null) menuAcik = y },
                korunan = { t -> solma != null && t.y < tutY && (kotlin.math.abs(t.x - (kayG + ic + solma.first * pxMs)) < tutX ||
                    kotlin.math.abs(t.x - (kayG + gwG - ic - solma.second * pxMs)) < tutX) },
                bas = { t -> val g = t.x - kayG; val u = minOf(ucPx, gwG / 3f); yan = if (g < u) -1 else if (g > gwG - u) 1 else 0; gec = 0f to 0f },
                bit = { val (a, b) = gec ?: (0f to 0f); gec = null; kirp?.invoke(yan, ((if (yan == 1) b else a) / pxMs).toLong()) },
                ipt = { gec = null }) { _, d ->
                val (a, b) = gec ?: (0f to 0f)
                gec = when (yan) { -1 -> (a + d.x) to b; 1 -> a to (b + d.x); else -> (a + d.x) to (b + d.x) }
            }
        })) {
        dalga?.let { DalgaCiz(it, kaynakBas + (-kay / pxMs * hiz).toLong(), hiz, Color.White.copy(alpha = 0.8f), dongu = sure > 0) }
        if (ad.isNotEmpty()) Text(ad, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp))
        if (secili && solma != null && solmaDegis != null) SolmaTutamaclari(solma.first, solma.second, gw, kay, pxMs, degis = solmaDegis)   // 5.24
        if (uca != null) Box(Modifier.align(if (menuAcik < 0) Alignment.BottomStart else Alignment.BottomEnd)) { UcMenu(menuAcik < 0, menuAcik != 0, { menuAcik = 0 }, sec = uca) }
        if (secili && kirp != null) {      // 5.25: kalın turuncu uç tutamaçları + sürüklerken süre (klip çubuğundaki gibi)
            Box(Modifier.matchParentSize().border(2.5.dp, Renk.turuncu, cubukSekil))
            if (kay > -1f) Box(Modifier.align(Alignment.CenterStart).width(22.dp).fillMaxHeight().background(Renk.turuncu), contentAlignment = Alignment.Center) {
                Box(Modifier.width(4.dp).fillMaxHeight(0.5f).clip(RoundedCornerShape(2.dp)).background(Renk.turuncuM)) }
            if (vx + vw >= gx + gw - 1f) Box(Modifier.align(Alignment.CenterEnd).width(22.dp).fillMaxHeight().background(Renk.turuncu), contentAlignment = Alignment.Center) {
                Box(Modifier.width(4.dp).fillMaxHeight(0.5f).clip(RoundedCornerShape(2.dp)).background(Renk.turuncuM)) }
            if (gec != null) Text(sureOndalik((gw / pxMs).toLong()), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
    }
}

/** 5.33 (Ahmet: "kısma noktasına dokunurken ses çubuğu yerinden oynuyor; CapCut gibi sağlam olsun"): ses çubuklarında
 *  sürükleme kuralı — UÇTAN sürükle = kes (hemen) · GÖVDEDEN taşımak için önce ~0,4 sn basılı tut (CapCut/Instagram gibi; kısa dokunuş ya da
 *  hızlı kaydırma çubuğu oynatmaz, çizelge kayar) · korunan alanda (açılma/kısılma tutamaçları) çubuk hiç oynamaz. */
internal suspend fun androidx.compose.ui.input.pointer.PointerInputScope.sesSurukle(
    uc: (Offset) -> Int, korunan: (Offset) -> Boolean, ucMenu: ((Int) -> Unit)? = null, govdeHemen: Boolean = false,
    bas: (Offset) -> Unit, bit: () -> Unit, ipt: () -> Unit, h: (androidx.compose.ui.input.pointer.PointerInputChange, Offset) -> Unit) {
    awaitEachGesture {
        val ilk = awaitFirstDown(requireUnconsumed = false)
        if (korunan(ilk.position)) return@awaitEachGesture
        if (uc(ilk.position) == 0 && govdeHemen) {
            awaitTouchSlopOrCancellation(ilk.id) { c, _ -> c.consume() } ?: return@awaitEachGesture
        } else if (uc(ilk.position) == 0) {
            val erken = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var bitti = false
                while (!bitti) {
                    val ev = awaitPointerEvent(); val c = ev.changes.firstOrNull { it.id == ilk.id }
                    if (c == null || !c.pressed || c.isConsumed || (c.position - ilk.position).getDistance() > viewConfiguration.touchSlop) bitti = true
                }
                true
            }
            if (erken != null) return@awaitEachGesture   // basılı tutulmadı: taşıma yok (çizelge kayar / dokunma seçer)
        } else {
            // 5.38 (Ahmet: "daha stabil… tıkır tıkır"): zamanlayıcı yok — sarı uca DOKUN = uç menüsü · sarı uçtan SÜRÜKLE = kes
            val kay = awaitTouchSlopOrCancellation(ilk.id) { c, _ -> c.consume() }
            if (kay == null) {
                val son = currentEvent.changes.firstOrNull { it.id == ilk.id }
                if (son != null && !son.pressed && !son.isConsumed && ucMenu != null) { son.consume(); ucMenu(uc(ilk.position)) }
                return@awaitEachGesture
            }
        }
        bas(ilk.position)
        val tamam = drag(ilk.id) { c -> h(c, c.positionChange()); c.consume() }
        if (tamam) bit() else ipt()
    }
}

/** 5.68: video klibinin kendi ucunda dört seçeneğin yaptığı iş. */
private val KLIP_UC_NOT = mapOf("klipBas" to "kesilen başı geri getir", "klipSon" to "kesilen sonu geri getir", "videoBas" to "klibi en başa taşı", "videoSon" to "klibi en sona taşı")

/** 5.36 (Ahmet: "her katmanın başındaki ve sonundaki sarı kısma basınca kısa menü"): yalnız uç işlemleri — basılan uca göre sıralı. */
@Composable
internal fun UcMenu(sol: Boolean, acik: Boolean, kapat: () -> Unit, notlar: Map<String, String> = emptyMap(), sec: (String) -> Unit) {
    val basl = listOf("klipBas" to ("Klip başı" to "|‹"), "videoBas" to ("Video başı" to "|«"))
    val sonl = listOf("klipSon" to ("Klip sonu" to "›|"), "videoSon" to ("Video sonu" to "»|"))
    DropdownMenu(expanded = acik, onDismissRequest = kapat, containerColor = Renk.kart) {
        (if (sol) basl + sonl else sonl + basl).forEach { (t, ad) ->
            androidx.compose.material3.DropdownMenuItem(text = { val n = notlar[t]
                    if (n == null) Text(ad.first, color = Renk.yazi) else Column { Text(ad.first, color = Renk.yazi); Text(n, color = Renk.soluk, fontSize = 12.sp) } },
                trailingIcon = { Text(ad.second, color = Renk.turuncu, fontWeight = FontWeight.Bold) }, onClick = { kapat(); sec(t) })
        }
    }
}

/** 5.30 (Ahmet: "taşımak isterken hemen sağ tık menüsü çıkıyor"): menü ancak parmak `ms` boyunca kıpırdamadan basılı kalırsa açılır.
 *  Sürükleme başlarsa (başka bir dinleyici hareketi tüketir) ya da parmak kalkarsa iptal. */
private suspend fun androidx.compose.foundation.gestures.PressGestureScope.uzunBas(ms: Long, ac: () -> Unit) {
    kotlinx.coroutines.coroutineScope {
        val is_ = launch { kotlinx.coroutines.delay(ms); ac() }
        tryAwaitRelease(); is_.cancel()
    }
}

/** 5.24 (Ahmet: "katmanlarda yapılsın, dolaştırmayalım"): seçili ses çubuğunun üst köşelerinde açılma / kısılma tutamaçları.
 *  Tutamacı içeri çek = süre uzar; çubuğun üstünde eğik çizgi (ses rampası) ve karartılmış üçgen görünür; sürüklerken süre yazılır.
 *  gw: çubuğun tam genişliği (px) · kay: çubuğun ekran dışında kalan sol kısmı (≤ 0) · değerler ms. */
@Composable
internal fun BoxScope.SolmaTutamaclari(gMs: Long, cMs: Long, gw: Float, kay: Float, pxMs: Float, degis: (Boolean, Long) -> Unit) {
    if (pxMs <= 0f || gw < 40f) return
    val yog = LocalDensity.current
    val ic = with(yog) { 58.dp.toPx() }; val yar = with(yog) { 13.dp.toPx() }   // 5.25: uç kesme alanının (26 dp) içinden başlar · 5.30: daha büyük
    val uz = (gw / pxMs).toLong()
    var gC by remember(gMs) { mutableLongStateOf(gMs) }; var cC by remember(cMs) { mutableLongStateOf(cMs) }
    var suren by remember { mutableIntStateOf(0) }   // −1 giriş · 1 çıkış
    val gPx = gC * pxMs; val cPx = cC * pxMs
    Canvas(Modifier.matchParentSize()) {
        val h = size.height; val sx = kay
        if (gC > 0) {
            drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(sx, 0f); lineTo(sx + gPx, 0f); lineTo(sx, h); close() }, Color.Black.copy(alpha = 0.35f))
            drawLine(Color.White, Offset(sx, h), Offset(sx + gPx, 0f), 2.5f)
        }
        if (cC > 0) {
            val ex = sx + gw
            drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(ex, 0f); lineTo(ex - cPx, 0f); lineTo(ex, h); close() }, Color.Black.copy(alpha = 0.35f))
            drawLine(Color.White, Offset(ex, h), Offset(ex - cPx, 0f), 2.5f)
        }
    }
    @Composable fun Tutamac(bas: Boolean) {
        val xMerkez = if (bas) kay + ic + gPx else kay + gw - ic - cPx
        // dokunma alanı yalnız üst şerit (alt yarıda uç kesme tutamaçları çalışır)
        Box(Modifier.offset { IntOffset((xMerkez - yar * 1.6f).roundToInt(), 0) }.width(with(yog) { (yar * 3.2f).toDp() }).height(with(yog) { (yar * 2.2f).toDp() })
            .pointerInput(bas, uz) {   // 5.30: dokun = 0 ↔ 3 sn (kolay seçim)
                detectTapGestures { val v = if ((if (bas) gC else cC) > 0) 0L else minOf(3000L, (uz / 2 - 200).coerceAtLeast(0)); if (bas) gC = v else cC = v; degis(bas, v) }
            }
            .pointerInput(bas, uz) {
                detectHorizontalDragGestures(onDragStart = { suren = if (bas) -1 else 1 },
                    onDragEnd = { suren = 0; degis(bas, if (bas) gC else cC) }, onDragCancel = { suren = 0 }) { ch, dx ->
                    ch.consume()
                    // 5.34 (Ahmet: "10 sn'de duruyor, daha fazla açabilmeliyim"): 10 sn sınırı kalktı — ses boyunca, öbür tutamağa kadar
                    if (bas) gC = (gC + (dx / pxMs).toLong()).coerceIn(0, (uz - cC - 200).coerceAtLeast(0))
                    else cC = (cC - (dx / pxMs).toLong()).coerceIn(0, (uz - gC - 200).coerceAtLeast(0))
                }
            }, contentAlignment = Alignment.TopCenter) {
            Box(Modifier.padding(top = 1.dp).size(with(yog) { (yar * 1.5f).toDp() }).clip(CircleShape).background(Color.White).border(3.dp, Renk.turuncu, CircleShape))
        }
    }
    Tutamac(true); Tutamac(false)
    if (suren != 0) Text((if (suren < 0) "Açılma " else "Kısılma ") + sureOndalik(if (suren < 0) gC else cC), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(6.dp)).background(Color(0xCC000000)).padding(horizontal = 6.dp, vertical = 2.dp))
}

/** Dalga çizimi: çubuğun her pikseli için (kaynak zamanı) tepe değeri. dongu: müzik tekrar ederse dalga başa sarar. */
@Composable
private fun DalgaCiz(d: FloatArray, kaynakBas: Long, hiz: Float, renk: Color, dongu: Boolean = false) {
    val pxMs = with(LocalDensity.current) { Duzen.cizelgePps.dp.toPx() } / 1000f
    Canvas(Modifier.fillMaxSize()) {
        val h = size.height; val orta = h / 2f
        val adim = 3f
        // KÖK DÜZELTME (3.48): örnekleme noktaları kaynak zamanına sabitlenir. Eskiden her karede çubuğun başından 3 px'te bir
        // örnekleniyordu; kaydırınca örnek noktaları kayıp dalga her karede değişiyor, müzik çubuğu yanıp sönüyordu.
        val faz = ((kaynakBas / hiz.coerceAtLeast(0.01f)) * pxMs) % adim
        var xx = -faz
        while (xx < size.width) {
            val ms = kaynakBas + ((xx + faz) / pxMs * hiz).toLong() - (faz / pxMs * hiz).toLong()
            var j = (ms / Dalga.ADIM_MS).toInt()
            if (dongu && d.isNotEmpty()) j %= d.size
            val v = d.getOrNull(j) ?: 0f
            val y = (v * h * 0.42f).coerceAtLeast(0.8f)
            drawRoundRect(renk, Offset(xx, orta - y), Size(2f, y * 2), CornerRadius(1f))
            xx += adim
        }
    }
}


/** Katman bölümü: başlığa dokun = çizelgeyi aç/kapat · tutamaç = çizelgeyi büyüt/küçült (çift dokunuş = varsayılan) ·
 *  altında katman ekleme ve seçili katmanın ayarları. Katmanla ilgili her işlem yalnız burada. */
/** 5.41: Katmanlar başlığı tutamaç satırına taşındı — aç/kapa durumu iki yerde ortak. */
object KatmanBaslik { var acik by mutableStateOf(true) }

/** 5.41: tutamaç satırındaki Katmanlar başlığı: dokun = çizelgeyi aç/kapa (akordeon) · sağda geri al / yinele. */
@Composable
fun BoxScope.KatmanBaslikSatiri(vm: EditorDurum, p: Proje, en: androidx.compose.ui.unit.Dp = 160.dp) {
    val n = p.katmanlar.size + p.sesler.size + p.nesneler.size + (if (p.muzik != null) 1 else 0)
    Row(Modifier.align(Alignment.CenterStart).padding(start = 44.dp).widthIn(max = en + 6.dp).clip(RoundedCornerShape(8.dp)).clickable { KatmanBaslik.acik = !KatmanBaslik.acik }
        .padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Katmanlar · $n", color = Renk.yazi, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(4.dp))
        Simge(if (KatmanBaslik.acik) "asagi" else "ileri", Renk.soluk, 14.dp)
    }
    val geriVar by vm.geriVar.collectAsState(); val ileriVar by vm.ileriVar.collectAsState()
    val ks = RoundedCornerShape(10.dp)
    Row(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(34.dp).clip(ks).border(1.dp, Renk.cizgi, ks).clickable(enabled = geriVar) { vm.geriAl() }, contentAlignment = Alignment.Center) {
            Simge("gerial", if (geriVar) Renk.yazi else Renk.soluk.copy(alpha = 0.35f), 18.dp) }
        Box(Modifier.size(34.dp).clip(ks).border(1.dp, Renk.cizgi, ks).clickable(enabled = ileriVar) { vm.yinele() }, contentAlignment = Alignment.Center) {
            Simge("yinele", if (ileriVar) Renk.yazi else Renk.soluk.copy(alpha = 0.35f), 18.dp) }
    }
}

@Composable
fun KatmanBolumu(vm: EditorDurum, p: Proje, acMuzik: () -> Unit, acSes: () -> Unit, acKapak: () -> Unit = {}, sayfa: String = "katmanlar",
                 misafirAc: (String, String, String?) -> Unit = { _, _, _ -> }, ekle: () -> Unit = {}) {
    val ctx = LocalContext.current
    val yog = LocalDensity.current
    val acik = KatmanBaslik.acik
    var ekPanel by remember { mutableStateOf<Pair<String, Int>?>(null) }   // ("yazi"|"takip", klip sırası)
    val takipSecimde by vm.takipSecimde.collectAsState()
    val arkaSecimde by vm.arkaSecimde.collectAsState()
    LaunchedEffect(arkaSecimde) { if (arkaSecimde) ekPanel = null }
    val arkaFirca by vm.arkaFirca.collectAsState()
    LaunchedEffect(arkaFirca) { if (arkaFirca != null && (ekPanel?.first == "arkada" || ekPanel?.first?.startsWith(KlipEk.ETRAF) == true)) { ekPanel = null; misafirAc("metin", "arkada", null) } }   // 5.57: fırça önizlemede çalışır; ayarları altta sayfa olarak kalır
    LaunchedEffect(takipSecimde) { if (takipSecimde) ekPanel = null }      // nokta seçimi önizlemede yapılır
    ekPanel?.let { (tur, i) ->
        val k = p.klipler.getOrNull(i)
        if (k == null) ekPanel = null
        else Dialog(onDismissRequest = { ekPanel = null }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(RoundedCornerShape(14.dp)).background(Renk.zemin).verticalScroll(rememberScrollState()).padding(8.dp)) {
                if (tur == "takip") PanelTakip(vm, k) else if (tur == "arkada" || KlipEk.etrafMi(tur)) PanelArkada(vm, k) else EskiKlipYazisi(vm, k, i)   // 3.53: yazılar tek veri (katman); eski klip yazısı taşınır
                Dugme("Tamam", Modifier.fillMaxWidth().padding(top = 6.dp)) { ekPanel = null }
            }
        }
    }
    YaziDuzenleDiyalog(vm, p)
    SesDiyalog(vm, p, acMuzik)
    val secKat by vm.seciliKatman.collectAsState(); val secNes by vm.seciliNesne.collectAsState()
    LaunchedEffect(secKat) { if (secKat != null) vm.seciliNesne.value = null }
    LaunchedEffect(secNes) { if (secNes != null) vm.seciliKatman.value = null }
    Column(Modifier.fillMaxSize()) {
        // 4.13: başlık ve çizelge yalnız Katman › Katmanlar sayfasında; diğer alt sayfalar (Ekle, Ses · görünür) kendi içerikleriyle
        val cizelgeli = sayfa == "katmanlar" || sayfa.isEmpty()
        // 5.41 (Ahmet: "Katmanlar satırını bir üst satıra taşı, katmanlara yer açalım"): başlık tutamaç satırında (KatmanBaslikSatiri)
        // 3.64 KÖK DÜZELTME: çizelge ile alttaki bölümler ayrı ayrı kayıyordu (sayfa kaymıyordu) → çizelgenin satırları sona gelince
        // kaydırma duruyordu. Artık tek kayan sayfa: çizelge kendi satırlarını kaydırır, sona gelince kalan kaydırma sayfaya geçer (iç içe kaydırma).
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            if (acik && cizelgeli) {
                if (p.klipler.isEmpty()) Text("Önce Düzenle › Ekle ile en az bir klip ekle.", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                else {
                    CokluCizelge(vm, p, acMuzik, acSes, Modifier.fillMaxWidth().height(Duzen.katmanYuk.dp), acKapak, { tur, i -> if (KlipEk.etrafMi(tur)) { vm.arkaSekme.value = "etraf"; vm.etrafSecili.value = tur.removePrefix(KlipEk.ETRAF) } else if (tur == "arkada") vm.arkaSekme.value = "arka"; ekPanel = tur to i }, ekle, ayarAc = misafirAc)
                    Box(Modifier.fillMaxWidth().height(22.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(onDragEnd = { Duzen.katmanYukKaydet(ctx) }) { ch, d ->
                                ch.consume()
                                Duzen.katmanYuk = (Duzen.katmanYuk + with(yog) { d.toDp().value }).coerceIn(120f, 560f)
                            }
                        }
                        .pointerInput(Unit) { detectTapGestures(onDoubleTap = { Duzen.katmanYuk = 240f; Duzen.katmanYukKaydet(ctx) }) },
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.width(56.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Renk.turuncu.copy(alpha = 0.8f)))
                    }
                }
            }
            // 4.20: yazı ekle/düzenle kutusu çizelgenin altında (kliplerin üstünü örtmez)
            p.katmanlar.firstOrNull { it.id == secKat && it.tur == "metin" }?.let { Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) { YaziDuzenleBlok(vm, it) } }
            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                PanelKatmanlar(vm, p, takipAc = { ekPanel = "takip" to vm.secili.value }, arkaAc = { ekPanel = "arkada" to vm.secili.value }, sayfa = if (cizelgeli) "katmanlar" else sayfa, misafirAc = misafirAc)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** 3.75: ayrı yazı düzenleme penceresi kaldırıldı (Ahmet'in isteği: tek kart). Düzenleme isteği seçili katmana çevrilir;
 *  yazı alanı Katman ekle / Metin › Yazı kartının başında açılır ve odaklanır (YaziDuzenleBlok). */
@Composable
internal fun YaziDuzenleDiyalog(vm: EditorDurum, p: Proje) {
    val id by vm.katmanDuzenle.collectAsState()
    LaunchedEffect(id) { val o = p.katmanlar.firstOrNull { it.id == id && it.tur == "metin" }; if (o != null && vm.seciliKatman.value != o.id) vm.seciliKatman.value = o.id }
}

/** Ses düzeyi penceresi (3.48): müzik ya da ses katmanı — düzey, kapat/aç, otomatik kısma; uç işlemleri çubuğun uçlarında. */
@Composable
private fun SesDiyalog(vm: EditorDurum, p: Proje, acMuzik: () -> Unit) {
    val id by vm.sesPenceresi.collectAsState()
    val m = p.muzik.takeIf { id == "muzik" }
    val o = p.katmanlar.firstOrNull { it.id == id && it.tur == "ses" }
    val sk = p.sesler.firstOrNull { it.id == id }   // 5.33: seslendirme kaydı
    if (m == null && o == null && sk == null) return
    val deger = m?.ses ?: o?.ses ?: sk!!.ses
    val tavan = if (m != null) 1f else 1.5f
    var v by remember(id, deger) { mutableFloatStateOf(deger) }
    fun yaz(x: Float) { if (m != null) vm.muzikDegis { it.copy(ses = x) } else if (o != null) vm.katmanDegis(o.id) { it.copy(ses = x) } else vm.sesDegis(sk!!.id) { it.copy(ses = x) } }
    AlertDialog(
        onDismissRequest = { vm.sesPenceresi.value = null },
        containerColor = Renk.kart,
        title = { Text(if (m != null) "Müzik · ${m.ad.ifBlank { "parça" }}" else if (o != null) o.ad.ifBlank { "Ses" } else SesSatir.ad(sk!!), color = Renk.yazi, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(if (v <= 0.001f) "Kapalı" else "Ses %${(v * 100).roundToInt()}", color = Renk.turuncu, fontWeight = FontWeight.SemiBold)
                InceSlider(value = v, onValueChange = { v = it }, valueRange = 0f..tavan, onValueChangeFinished = { yaz(v) })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dugme(if (v <= 0.001f) "Sesi aç" else "Sesi kapat", Modifier.weight(1f)) { val x = if (v <= 0.001f) (if (m != null) 0.5f else 1f) else 0f; v = x; yaz(x) }
                    Dugme("%50", Modifier.weight(1f)) { v = 0.5f; yaz(0.5f) }
                }
                if (o != null) AnahtarSatiri("Videoda ses / konuşma varken otomatik kıs", o.otoKis) { b -> vm.katmanDegis(o.id) { it.copy(otoKis = b) } }
                if (m != null) {
                    AnahtarSatiri("Konuşma / video sesi varken otomatik kıs", m.otoKis) { b -> vm.muzikDegis { it.copy(otoKis = b) } }
                    androidx.compose.material3.TextButton(onClick = { vm.sesPenceresi.value = null; acMuzik() }) { Text("Müzik ayarları (değiştir, döngü…)", color = Renk.turkuaz) }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { vm.sesPenceresi.value = null }) { Text("Tamam", color = Renk.turuncu) } },
    )
}

/** 3.50: başı ve sonu yarım saniyelik adımlarla — solda baş (◀ erken · ▶ geç), sağda son (◀ kısalt · ▶ uzat). */
@Composable
fun UcDugmeleri(vm: EditorDurum, o: KatmanOge) {
    val e = !o.kilitli
    if (Duzen.kutulu) {
        // 5.06: Baş [−0,5s | +0,5s] · Son [−0,5s | +0,5s] — bölümlü haplar
        @Composable fun Cift(a: () -> Unit, b: () -> Unit, m: Modifier) {
            Row(m.height(38.dp).clip(RoundedCornerShape(11.dp)).background(Renk.kart2), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).fillMaxHeight().clickable(enabled = e, onClick = a), contentAlignment = Alignment.Center) {
                    Text("−0,5", color = if (e) Renk.yazi else Renk.soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                Box(Modifier.width(1.dp).height(18.dp).background(Renk.cizgi))
                Box(Modifier.weight(1f).fillMaxHeight().clickable(enabled = e, onClick = b), contentAlignment = Alignment.Center) {
                    Text("+0,5", color = if (e) Renk.yazi else Renk.soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Baş", color = Renk.soluk, fontSize = 13.sp, modifier = Modifier.width(32.dp))
            Cift({ vm.katmanUcKaydir(o.id, -500, 0) }, { vm.katmanUcKaydir(o.id, 500, 0) }, Modifier.weight(1f))
            Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(24.dp).background(Renk.cizgi))
            Text("Son", color = Renk.soluk, fontSize = 13.sp, modifier = Modifier.width(32.dp))
            Cift({ vm.katmanUcKaydir(o.id, 0, -500) }, { vm.katmanUcKaydir(o.id, 0, 500) }, Modifier.weight(1f))
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Baş", color = Renk.soluk, fontSize = 11.sp, modifier = Modifier.width(26.dp))
        SimgeDugme("onceki", "−0,5", Modifier.weight(1f), renk = tonRenk(0, ""), etkin = e) { vm.katmanUcKaydir(o.id, -500, 0) }
        SimgeDugme("sonraki", "+0,5", Modifier.weight(1f), renk = tonRenk(0, ""), etkin = e) { vm.katmanUcKaydir(o.id, 500, 0) }
        Spacer(Modifier.width(8.dp))
        Text("Son", color = Renk.soluk, fontSize = 11.sp, modifier = Modifier.width(26.dp))
        SimgeDugme("onceki", "−0,5", Modifier.weight(1f), renk = tonRenk(1, ""), etkin = e) { vm.katmanUcKaydir(o.id, 0, -500) }
        SimgeDugme("sonraki", "+0,5", Modifier.weight(1f), renk = tonRenk(1, ""), etkin = e) { vm.katmanUcKaydir(o.id, 0, 500) }
    }
}

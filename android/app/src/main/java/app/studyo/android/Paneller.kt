@file:OptIn(ExperimentalMaterial3Api::class)

package app.studyo.android

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import kotlin.math.abs
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.LayoutInflater
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.conflate
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val kaydiriciRenk: SliderColors @Composable get() = SliderDefaults.colors(thumbColor = Renk.turuncu, activeTrackColor = Renk.turuncu, inactiveTrackColor = Renk.cizgi)

/** Seçenek hapları: eşit genişlikte, gerekirse iki sıra (boş hücre yok). */
@Composable
fun Secenekler(liste: List<Pair<String, String>>, secili: String, sutun: Int = 3, rozet: (@Composable (String, Boolean) -> Unit)? = null, sec: (String) -> Unit) {
    if (Duzen.kutulu && !Duzen.yaziliMenu) { SeceneklerKutulu(liste, secili, sutun, rozet, sec); return }
    liste.chunked(sutun).forEach { sira ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sira.forEach { (k, ad) ->
                val on = k == secili
                if (Duzen.yaziliMenu) {
                    val sekil = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.weight(1f).height(40.dp).clip(sekil).background(if (on) Renk.turuncu.copy(alpha = 0.18f) else Renk.kart2)
                            .border(1.5.dp, if (on) Renk.turuncu else Color.Transparent, sekil).clickable { sec(k) },
                        contentAlignment = Alignment.Center,
                    ) { Text(ad, color = if (on) Renk.turuncu else Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                } else {
                    val ton = tonRenk(liste.indexOfFirst { it.first == k }, ad)
                    val sekil = RoundedCornerShape(50)
                    Box(Modifier.weight(1f).clip(sekil).border(if (on) 1.2.dp else 0.7.dp, ton.copy(alpha = if (on) 0.95f else 0.35f), sekil)
                        .background(if (on) ton.copy(alpha = 0.10f) else Color.Transparent).clickable { sec(k) }.padding(vertical = 6.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center) {
                        Text(ad, color = if (on) ton else ton.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** 5.05 (Ahmet'in örnek ekranları): kutulu seçenekler — çerçeveli haplar (seçili = tema renginde çerçeve, beyaz kalın yazı); isteğe bağlı rozet
 *  (ör. altyazı stilinin "Abc" örneği). Altta · Ortada · Üstte üçlüsü tek parça bölümlü seçici olarak çizilir. */
@Composable
private fun SeceneklerKutulu(liste: List<Pair<String, String>>, secili: String, sutun: Int, rozet: (@Composable (String, Boolean) -> Unit)?, sec: (String) -> Unit) {
    val konumlu = liste.map { it.first }.toSet() == setOf("alt", "orta", "ust")
    if (konumlu) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(46.dp).clip(RoundedCornerShape(23.dp)).background(Renk.kart2.copy(alpha = 0.7f)).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            liste.forEach { (k, ad) ->
                val on = k == secili
                Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(19.dp)).background(if (on) Renk.cizgi else Color.Transparent).clickable { sec(k) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Simge(when (k) { "alt" -> "konumalt"; "orta" -> "konumorta"; else -> "konumust" }, if (on) Renk.yazi else Renk.soluk, 17.dp)
                    Text(ad, color = if (on) Renk.yazi else Renk.soluk, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
                        modifier = Modifier.padding(start = 7.dp))
                }
            }
        }
        return
    }
    liste.chunked(sutun).forEach { sira ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            sira.forEach { (k, ad) ->
                val on = k == secili
                val sekil = RoundedCornerShape(23.dp)
                Row(Modifier.weight(1f).height(46.dp).clip(sekil).background(if (on) Renk.turuncu.copy(alpha = 0.10f) else Renk.kart2.copy(alpha = 0.55f))
                    .border(if (on) 1.8.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, sekil).clickable { sec(k) }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (rozet != null) Arrangement.Start else Arrangement.Center) {
                    rozet?.let { it(k, on); Spacer(Modifier.width(9.dp)) }
                    Text(ad, color = Renk.yazi, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
            repeat(sutun - sira.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** 5.05: altyazı stilinin küçük "Abc" örneği (seçeneklerin solunda). */
@Composable
private fun AltyaziRozet(stil: String) {
    val sk = RoundedCornerShape(6.dp)
    val m = Modifier.height(26.dp).widthIn(min = 44.dp)
    when (stil) {
        "bant" -> Box(m.clip(sk).background(Color.Black).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) { Text("Abc", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        "kutu" -> Box(m.clip(sk).background(Color(0xFF15171A)).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) { Text("Abc", color = Color.White, fontSize = 13.sp) }
        "kenarli" -> Box(m.clip(sk).background(Color(0xFF3A3D42)).border(1.2.dp, Color.White.copy(alpha = 0.8f), sk).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
            Text("Abc", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        "sari" -> Box(m.clip(sk).background(if (Renk.acik) Color(0xFF30343A) else Color.Transparent).border(1.2.dp, Color(0xFFFFD400), sk).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) { Text("Abc", color = Color(0xFFFFD400), fontSize = 13.sp) }
        "kisa" -> Box(m.clip(sk).background(Color(0xFF3A3D42)).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) { Text("Abc", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black) }
        else -> Box(m.clip(sk).background(Color(0x40EC1763)).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) { Text("Abc", color = Color(0xFFFF5FA2), fontSize = 13.sp) }
    }
}

@Composable
internal fun Kaydirici(etiket: String, deger: Float, aralik: ClosedFloatingPointRange<Float>, yazi: (Float) -> String, bitti: (Float) -> Unit) {
    var v by remember(deger) { mutableFloatStateOf(deger) }
    if (Duzen.kutulu && !Duzen.yaziliMenu) {
        // 5.05: ad solda, değer sağda rozet; yazı boyutunda kaydırıcının iki ucunda A− / A+
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(etiket, color = Renk.soluk, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(yazi(v), color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Renk.kart2).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        val harf = etiket.lowercase(java.util.Locale("tr")).contains("boyut")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (harf) Text("A−", color = Renk.soluk, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
            InceSlider(value = v, onValueChange = { v = it }, valueRange = aralik, onValueChangeFinished = { bitti(v) }, modifier = Modifier.weight(1f))
            if (harf) Text("A+", color = Renk.soluk, fontSize = 17.sp, modifier = Modifier.padding(start = 8.dp))
        }
        return
    }
    Etiketli(etiket, yazi(v))
    InceSlider(value = v, onValueChange = { v = it }, valueRange = aralik, onValueChangeFinished = { bitti(v) }, colors = kaydiriciRenk)
}

@Composable
private fun Not(m: String) = AcilirNot(m)   // 3.72: bütün açıklamalar kapalı gelir (dokun = aç)

// ===================================================== ÖNİZLEME =====================================================

/** 5.58: Arkada önizleme çiziminin girdileri — eşitlikle karşılaştırılır, aynı girdi yeniden çizilmez. */
private data class ArkaGirdi(val a: Arkada, val k: Klip, val yazi: ArkaYaziResim?, val maske: Pair<String, ArkaMaske?>?, val ms: Long, val s: Float, val tx: Float, val ty: Float, val oynuyor: Boolean, val kare: Bitmap?) { var an: Yuz.An? = null }
private data class ArkaYaziGirdi(val metin: String, val stil: String, val renk: Long, val renk2: Long, val boyut: Float, val golge: Float, val takip: Boolean, val W: Int, val H: Int, val darbe: Boolean = true, val yazil: Boolean = true) { var a: Arkada? = null }
/** 5.81: etrafındaki yazının çizim girdisi; değişmediyse yeniden çizilmez. suruk: parmakla taşınıyor. */
private data class AnaGirdi(val a: Arkada, val k: Klip, val ms: Long, val g: Float, val s: Float, val tx: Float, val ty: Float, val kare: Bitmap, val W: Int, val H: Int) { var an: Yuz.An? = null }      // 5.83
private data class EtrafGirdi(val e: EtrafYazi, val a: Arkada, val k: Klip, val suruk: Boolean, val W: Int, val H: Int, val sira: Int)
private class ArkaKaynakKare(val id: String, val ms: Long, val bmp: Bitmap)

/** Önizleme: dışa aktarmadaki bitmaplerin ve geçiş hesabının AYNISI (1080 ölçeğinde çizilip küçültülür). */
@Composable
fun OnizlemeKatmanli(vm: EditorDurum, p: Proje, nesneSayfasi: Boolean, modifier: Modifier, logoPaneli: Boolean = false, katmanPaneli: Boolean = false, hareketPaneli: Boolean = false, renkPaneli: Boolean = false, izle: Boolean = false,      // 5.85: izle = tam ekran, düzenleme öğesi (seçim, tutamaç) yok
                     sablonSayfa: String? = null, yuzPaneli: Boolean = false, gizlePaneli: Boolean = false, yolPaneli: Boolean = false) {
    val oran = when (p.bicim) { "9:16" -> 9f / 16f; "1:1" -> 1f; else -> 16f / 9f }
    val sira by vm.sira.collectAsState()
    val konumAkis by vm.konum.collectAsState()
    val oynuyorAkis by vm.oynuyor.collectAsState()
    // Oynarken zaman HER EKRAN KARESİNDE oynatıcıdan okunur (eskiden 40 ms'lik döngüyle ~25 kez/sn güncelleniyordu:
    // geçişteki kararma/parlama/yakınlaşma ve üst katman solması basamak basamak ilerliyor, titreme/sıçrama gibi görünüyordu).
    // Klip sınırında oynatıcının birkaç ms'lik geri değeri yok sayılır; gerçek atlama (>250 ms) kabul edilir.
    var kareMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(oynuyorAkis) {
        if (!oynuyorAkis) return@LaunchedEffect
        var son = vm.anlik()
        while (true) {
            withFrameNanos { }
            val t = vm.anlik()
            if (t >= son || son - t > 250) son = t
            kareMs = son
        }
    }
    val konum = if (oynuyorAkis) kareMs else konumAkis
    val takipSecimS by vm.takipSecimde.collectAsState(); val takipSecim = takipSecimS && !izle
    val takipPanelS by vm.takipPaneli.collectAsState(); val takipPanel = takipPanelS && !izle
    var takipOfs by remember { mutableStateOf<Offset?>(null) }      // 4.95: parmakla taşınırken geçici kaydırma (kare oranı)
    val takipKutu = remember { FloatArray(6) { Float.NaN } }        // yazının ekrandaki kutusu (sol, üst, sağ, alt) + nokta (x, y), önizleme pikseli
    val arkaSecimS by vm.arkaSecimde.collectAsState(); val arkaSecim = arkaSecimS && !izle
    val takipSekme by vm.takipSekme.collectAsState()
    val nesnePaneli = nesneSayfasi || (takipPanel && takipSekme == "resim")      // 5.83: Metin › Takip › Resim'de de resim parmakla taşınır
    val arkaPanel by vm.arkaPaneli.collectAsState()
    val arkaFirca by vm.arkaFirca.collectAsState()
    var etSur by remember { mutableStateOf<EtrafYazi?>(null) }        // 5.79: etrafındaki yazı parmakla taşınırken geçici hali
    val etGorsel = remember { HashMap<String, EtrafGorsel?>() }; val etYer = remember { HashMap<String, EtrafGorsel.Yer>() }      // 5.81: son çizim ve yer (sürükleme buradan başlar)
    var takipBoy by remember { mutableStateOf<Float?>(null) }        // 5.81: takip yazısı düğmeyle büyütülürken geçici boy
    val etKutular = remember { ArrayList<Triple<String, androidx.compose.ui.geometry.Rect, EtrafYazi>>() }      // ekrandaki yerleri
    var arkaSur by remember { mutableStateOf<Arkada?>(null) }        // 5.56: parmakla taşınırken / büyütülürken geçici ayar
    val arkaYer = remember { arrayOfNulls<Arka.Yer>(1) }             // yazının o an ekrandaki yeri
    val arkaMk = remember { arrayOfNulls<ArkaMaske>(1) }             // 5.58: önizlemedeki klibin maskesi (dokunulan yer kişi mi)
    val arkaKare = remember { mutableStateOf<ArkaKaynakKare?>(null) } // 5.58: taşınan nesnenin alındığı kaynak kare (renk/filtre uygulanmış)
    val seciliNesne by vm.seciliNesne.collectAsState()
    val k = p.klipler.getOrNull(sira)
    // kare dışı koyu gri, kare sınırı ince açık çizgi: videonun nerede bittiği görünür
    Box(modifier.background(Renk.onizZemin), contentAlignment = Alignment.TopCenter) {   // 5.10: açık temada açık gri   // 4.19: önizleme büyütülünce videonun üstü sabit kalır
        if (p.klipler.isEmpty()) {
            Text("",   // 4.36: klip yokken ortada büyük Play düğmesi (Editor) — dokun = video/fotoğraf ekle
                color = Renk.soluk, textAlign = TextAlign.Center, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
            return@Box
        }
        BoxWithConstraints(Modifier.aspectRatio(oran).clipToBounds().background(Color.Black).then(if (Duzen.kutulu) Modifier else Modifier.border(1.dp, if (Duzen.oynaticiTema) Renk.turuncu.copy(alpha = 0.85f) else Color(0x99FFFFFF)))) {   // 5.04: kutuluda kare çizgisi yok
            // Akıcı önizleme (oynarken): dışa aktarmanın aynısı tek boru hattında; düzenleme çizimleri gerekmez
            // Yüzey en altta durur; ilk kare çizilene kadar düzenleme önizlemesi üstte kalır (siyah ekran görünmez),
            // ilk kare gelince yalnız yüzey kalır.
            val kompA by vm.kompAktif.collectAsState()
            val kompG by vm.kompGorunur.collectAsState()
            val kompD by vm.kompDurgun.collectAsState()
            // 3.80: duraklatılınca da yüzey yerinde kalır (donmuş son kare düzenleme önizlemesinin altında) — siyah ekran yok
            if (kompA || kompD) AndroidView(factory = { c -> android.view.SurfaceView(c).also { vm.kompYuzeyBagla(it) } },
                onRelease = { vm.kompYuzeyBagla(null) }, modifier = Modifier.fillMaxSize())
            // 3.68: akıcı oynatmada önizlemeye dokun = dur
            if (kompA && kompG) { Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { vm.oynatDurdur() } }); return@BoxWithConstraints }
            val ref = remember(p.bicim) { Disa.boyut(p.bicim, 1080) }
            val RW = ref.first; val RH = ref.second
            val olcek = constraints.maxWidth.toFloat() / RW
            val yog = LocalDensity.current
            var kbF by remember { mutableFloatStateOf(0f) }   // fotoğraf klibinde ilerleme 0…1 (yavaş yakınlaşma / yüze yaklaşma)
            LaunchedEffect(k?.id, k?.kenBurns, k?.sureMs) {
                if (k != null && k.kenBurns) {      // fotoğraf ve video: otomatik hareket (Kareden Videoya)
                    while (true) {
                        withFrameNanos { }
                        kbF = (vm.player.currentPosition.toFloat() / k.sureMs.coerceAtLeast(1)).coerceIn(0f, 1f)
                    }
                } else kbF = 0f
            }
            // elle kaydırma: sürüklerken yerel değer, bırakınca klibe yazılır
            var surKay by remember(k?.id) { mutableStateOf<Offset?>(null) }
            // 3.87: videoda sürükleme sırasında (ve bırakınca 1,5 sn) karenin kendisi bitmap olarak gösterilir — oynatıcı yeniden çizerken kararmaz
            var videoDondur by remember(k?.id) { mutableStateOf(false) }
            LaunchedEffect(surKay == null) { if (surKay == null && videoDondur) { kotlinx.coroutines.delay(1500); videoDondur = false } }
            val kG = k?.let { kk -> surKay?.let { kk.copy(kayX = it.x, kayY = it.y) } ?: kk }
            val kbAn = kG?.let { Yuz.an(it, RW, RH, kbF, sira) }
            val an = Gecisler.onizleme(p, konum)
            // 5.03: Bokeh açılışı önizlemesi — durağanken karenin kendisine gerçek mercek bulanıklığı (LensCekirdek, dışa aktarmadaki GL ile aynı
            // hesap); oynarken akıcı önizleme GL'i uygular. Oran = yarıçap / kısa kenar. Açılış (ilk klip) ve klip efekti (klibin ilk 3 sn'si).
            val bokehOran = maxOf(
                if (p.giris.bokeh && sira == 0 && konum < (p.klipler.firstOrNull()?.sureMs ?: 0L)) GirisEfekt.bokehR(p.giris, konum, 1f) else 0f,
                if (k != null && k.efekt == "bokeh") GirisEfekt.klipBokehR(k, (kbF * k.sureMs).toLong().takeIf { k.kenBurns } ?: vm.player.currentPosition.coerceAtLeast(0), 1f) else 0f)
            // KÖK DÜZELTME (3.7): oynatıcı görünümü görüntünün KENDİ boyutunda (s=1'deki dw×dh) ortalanır ve Sığdır modunda tamamını çizer;
            // kaydırma/yaklaşma bu tam görüntüye uygulanır, kare (dış kutu) keser. Eskiden görünüm kareye kırpılıp SONRA kaydırılıyordu:
            // dikey fotoğraf yukarı/aşağı kayarken taşan kısım hiç görünmüyor, yerine siyah bant çıkıyordu (yarım ekran). Dışa aktarma zaten doğruydu.
            fun gorunumGen(a: Yuz.An?) = with(yog) { (constraints.maxWidth / (a?.vx ?: 1f)).toDp() }
            fun gorunumYuk(a: Yuz.An?) = with(yog) { (constraints.maxHeight / (a?.vy ?: 1f)).toDp() }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { c ->
                        (LayoutInflater.from(c).inflate(R.layout.oynatici, null, false) as PlayerView).apply { player = vm.player; kareyiYenile(vm.player) }
                    },
                    update = { v -> v.kadraj(false) },
                    modifier = Modifier.requiredSize(gorunumGen(kbAn), gorunumYuk(kbAn)).graphicsLayer {
                        val kb = kbAn?.s ?: 1f
                        scaleX = kb * an.olcek; scaleY = kb * an.olcek
                        translationX = (kbAn?.tx ?: 0f) * size.width / 2f; translationY = -(kbAn?.ty ?: 0f) * size.height / 2f
                        rotationZ = an.aci   // 3.59: Döndür geçişi
                    }.then(if (an.bulanik > 0.01f) Modifier.blur((24f * an.bulanik).dp) else Modifier),   // 3.59: Bulanık geçişi (Android 12+)
                )
            }
            // 3.56: Renk bölümünde ayarın sonucu doğrudan ana önizlemede (durağanken). Önceden durağan oynatıcı ham görüntüyü gösterdiği için
            // Renk sayfasında ayrı bir önce/sonra kutusu gerekiyordu; o kutu kaldırıldı. Oynarken akıcı önizleme rengi zaten uygular.
            // Aynı yerleşim (requiredSize + graphicsLayer) → kare oynatıcı görüntüsünün tam üstüne oturur. Basılı tut = önce.
            // 4.93: fragman rengi / "tümüne" gibi kompozisyonda eklenen ayarlar da durağan görüntüde (dışa aktarmayla aynı klip)
            val kE = remember(p, k?.id) { k?.let { kk -> FragmanSecici.renklendir(p).klipler.firstOrNull { it.id == kk.id } ?: kk } }
            val goruntuAyari = k != null && kE != null && (kE.renk?.bos == false || kE.filtreAcik || (kE.efekt != "yok" && kE.efektGuc > 0.001f) || k.arkaBulanik > 0.01f || k.gizleVar || bokehOran > 0.0005f)
            // 3.61: arka planı bulanık klip durağanken her bölümde bulanık görünür (kesilen nesne önünde)
            // 3.87 KÖK DÜZELTME (fotoğrafı sürükleyince / düzenleyince ekranın kararması): duraklatılmışken fotoğraf klibi oynatıcının yüzeyine
            // bağlı kalmadan, fotoğrafın kendisinden (aynı yerleşim + aynı kaydırma/yaklaşma) çizilir. Oynatıcı sarma, akıcı oynatıcıyı bırakma,
            // yüzey yeniden kurma gibi anlarda kareyi bir an boşaltıyordu (perde saydam → siyah zemin). Fotoğraf durağan olduğu için görüntü aynıdır.
            val fotoSabit = k != null && k.foto && !(kompA && kompG)
            // 4.93 KÖK NEDEN ("efekt ekranda görünmüyor, kaydedince görünüyor"): durağan VİDEO karesinde renk/filtre/efekt yalnız Efekt/Renk
            // paneli açıkken uygulanıyordu; panel kapanınca oynatıcının ham karesi görünüyordu. Artık ayar varsa durağanken her zaman.
            // 5.83: ana nesne geri çekiliyorsa da kaynak kare gerekir
            val anaGuc = if (k?.arkada?.ana == true && sira < p.klipler.size) AnaHesap.guc(k.arkada, k, if (k.foto) (konum - vm.baslangic(sira)).coerceAtLeast(0) else k.basMs + (konum - vm.baslangic(sira)).coerceAtLeast(0)) else 0f
            // 5.58: Arkada › kişi/nesne taşınıyorsa kaynak kare gerekir (panel açıkken de hazır tutulur ki ilk dokunuşta beklemesin)
            val nesKare = k?.arkada?.let { a -> Arka.zemin(a.zemin) != null && a.maske.isNotEmpty() && (arkaPanel || Arka.donusum(a) != null) } == true || anaGuc > 0.002f
            val ayarGoster = goruntuAyari || nesKare
            if ((ayarGoster || fotoSabit || videoDondur) && !oynuyorAkis && k != null && !gizlePaneli) {
                val ctxR = LocalContext.current
                val kaynakMs = if (k.foto) 0L else k.basMs + vm.player.currentPosition.coerceAtLeast(0)
                val ham by produceState<Bitmap?>(null, k.id, k.uri, kaynakMs) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            if (k.foto) Medya.ornekleCoz(java.io.File(android.net.Uri.parse(k.uri).path ?: ""), 1080)
                            else Medya.kareTam(ctxR, android.net.Uri.parse(k.uri), kaynakMs, 1080)
                        }.getOrNull()
                    }
                }
                // 3.72: Android 12+ arka plan bulanıklığı gerçek Gauss (RenderEffect, dışa aktarmadaki 4 geçişli GL Gauss'un karşılığı) + %10 karartma;
                // eski sürümlerde yazılım bulanıklığı
                val gpuBulanik = android.os.Build.VERSION.SDK_INT >= 31 && k.arkaBulanik > 0.01f
                val kR = kE ?: k
                val bokehQ = (bokehOran / (kbAn?.s ?: 1f) * 4000f).roundToInt()   // 5.03: görüntü yerleşimine göre (yakınlaşmada bitmap büyür)
                val ayarli by produceState<Bitmap?>(null, ham, kR.renk, kR.filtreKod, kR.efekt, kR.efektGuc, k.arkaBulanik, k.yuzGizle, goruntuAyari, bokehQ) {
                    value = if (!goruntuAyari) ham else ham?.let { b -> withContext(Dispatchers.Default) {
                        val r0 = RenkLut.uygula(b, kR.renk ?: RenkAyar(), kR.filtreKod, 1f)
                        // 3.83: yüz gizleme (dışa aktarmadaki ovallerin aynısı)
                        val r = k.yuzGizle?.takeIf { k.gizleVar }?.let { g -> YuzGizleme.uygula(r0, YuzGizleme.anlik(g, kaynakMs, k.foto), g.guc) } ?: r0
                        val e = Efektler.uygula(if (gpuBulanik) r else Efektler.bulaniklastir(r, k.arkaBulanik), kR.efekt, kR.efektGuc)
                        if (bokehQ > 0) LensBokeh.uygula(e, bokehQ / 4000f, LensCekirdek.us(if (sira == 0 && p.giris.bokeh) p.giris.bokehYog else 0.6f)) else e } }
                }
                val bulanikDp = with(yog) { (k.arkaBulanik.coerceIn(0f, 1f) * 0.035f * minOf(constraints.maxWidth, constraints.maxHeight)).toDp() }
                var onceGoster by remember { mutableStateOf(false) }
                val kareMsS by rememberUpdatedState(kaynakMs)
                if (nesKare) ayarli?.let { b -> SideEffect { if (arkaKare.value?.bmp !== b) arkaKare.value = ArkaKaynakKare(k.id, kareMsS, b) } }
                (if (onceGoster) ham else ayarli ?: ham)?.let { bm ->
                    Box(Modifier.fillMaxSize().background(Color.Black).then(if (renkPaneli) Modifier.pointerInput(Unit) { detectTapGestures(onPress = { onceGoster = true; tryAwaitRelease(); onceGoster = false }) } else Modifier),
                        contentAlignment = Alignment.Center) {
                        val gauss = gpuBulanik && !onceGoster
                        Image(bm.asImageBitmap(), null, Modifier.requiredSize(gorunumGen(kbAn), gorunumYuk(kbAn)).graphicsLayer {
                            val kb = kbAn?.s ?: 1f
                            scaleX = kb * an.olcek; scaleY = kb * an.olcek
                            translationX = (kbAn?.tx ?: 0f) * size.width / 2f; translationY = -(kbAn?.ty ?: 0f) * size.height / 2f
                        }.then(if (gauss) Modifier.blur(bulanikDp, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle) else Modifier),
                            contentScale = ContentScale.Fit,
                            colorFilter = if (gauss) androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToScale(0.9f, 0.9f, 0.9f, 1f) }) else null)
                        OnizlemeIpucu("renk", if (renkPaneli) (if (onceGoster) "Önce" else "Basılı tut = önce") else null)   // 5.11: videonun altında
                    }
                }
            }
            if (an.renk > 0f) Box(Modifier.fillMaxSize().background((if (an.beyaz) Color.White else Color.Black).copy(alpha = an.renk.coerceIn(0f, 1f))))
            // 3.59: Silme ve Işık sızması geçişleri (dışa aktarmadaki KenarEtki ile aynı biçim)
            if (an.silme > 0.001f) {
                val yum = 0.04f
                val duraklar: Array<Pair<Float, Color>> = if (an.giris)
                    arrayOf(0f to Color.Transparent, (1f - an.silme - yum).coerceIn(0f, 1f) to Color.Transparent, (1f - an.silme + yum).coerceIn(0f, 1f) to Color.Black, 1f to Color.Black)
                else arrayOf(0f to Color.Black, (an.silme - yum).coerceIn(0f, 1f) to Color.Black, (an.silme + yum).coerceIn(0f, 1f) to Color.Transparent, 1f to Color.Transparent)
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(*duraklar)))
            }
            // 4.51: büyük nokta geçişi (dışa aktarmadaki KenarEtki ile aynı biçim)
            if (an.nokta > 0.001f) Canvas(Modifier.fillMaxSize()) {
                val kisa = minOf(size.width, size.height); val R = kotlin.math.hypot(size.width, size.height) / 2f + kisa * 0.02f
                val renk = Color(p.giris.noktaRenk); val mrk = Offset(size.width / 2f, size.height / 2f)
                if (!an.giris) drawCircle(renk, R * an.nokta, mrk)
                else {
                    val rr = R * (1f - an.nokta)
                    val yol = androidx.compose.ui.graphics.Path().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                        addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)); addOval(androidx.compose.ui.geometry.Rect(mrk, rr)) }
                    drawPath(yol, renk)
                    drawCircle(Color.White.copy(alpha = 0.85f * an.nokta), rr, mrk, style = androidx.compose.ui.graphics.drawscope.Stroke(kisa * 0.012f))
                }
            }
            if (an.sizma > 0.001f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = an.sizma.coerceIn(0f, 1f) }.background(Brush.radialGradient(
                listOf(Color(0xE6FFA040), Color(0x66FF6A00), Color.Transparent), center = Offset(0.15f * constraints.maxWidth, 0.2f * constraints.maxHeight),
                radius = 1.1f * maxOf(constraints.maxWidth, constraints.maxHeight))))

            // üst üste binen geçiş: giden klibin son karesi üstte solar/kayar (çıktıda giden klibin devamı oynar)
            val pencereler = remember(p.klipler, p.gecis, p.kapanis) { Gecisler.pencereler(p) }
            LaunchedEffect(pencereler) { for ((i, _, _) in pencereler) if (i in p.klipler.indices && p.klipler[i].foto) vm.sonKareIste(p.zKlip(i)) }
            val sonKareler by vm.sonKareler.collectAsState()
            val oynuyor by vm.oynuyor.collectAsState()
            // GELEN fotoğraf ALTA (opak) — giden klibin kuyruğundan ÖNCE çizilmeli. Eskiden sonra çiziliyordu:
            // video → fotoğraf geçişinde giden videonun kuyruğunu tamamen örtüyor, geçiş "kesme" gibi görünüyordu.
            LaunchedEffect(pencereler) { for ((i, _, _) in pencereler) p.klipler.getOrNull(i + 1)?.let { if (it.foto) vm.sonKareIste(it) } }
            pencereler.firstOrNull { konum >= it.second && konum < it.second + it.third }?.let { (i, b0, _) ->
                val yerel = (konum - b0).coerceAtLeast(0)
                p.klipler.getOrNull(i + 1)?.takeIf { it.foto }?.let { kg ->
                    sonKareler[vm.sonKareAnahtar(kg)]?.let { bm ->
                        val a = Yuz.an(kg, RW, RH, yerel.toFloat() / kg.sureMs.coerceAtLeast(1), i + 1)
                        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                            Image(bm.asImageBitmap(), null, Modifier.requiredSize(gorunumGen(a), gorunumYuk(a)).graphicsLayer {
                                scaleX = a.s; scaleY = a.s; translationX = a.tx * size.width / 2f; translationY = -a.ty * size.height / 2f
                            }, contentScale = ContentScale.FillBounds)
                        }
                    }
                }
            }
            // video kuyruğu: pencereye 2 sn kala hazırlanır, pencere içinde ana oynatıcıyla eş zamanlı oynar
            val yakin = pencereler.firstOrNull { konum >= it.second - 2000 && konum < it.second + it.third && p.klipler.getOrNull(it.first)?.foto == false }
            if (pencereler.any { p.klipler.getOrNull(it.first)?.foto == false }) {
                val icinde = yakin != null && konum >= yakin.second
                val yTur = yakin?.let { p.gecisAt(it.first).tur } ?: p.gecis.tur
                val u = if (icinde) Gecisler.ustKatman(yTur, ((konum - yakin!!.second).toFloat() / yakin.third).coerceIn(0f, 1f)) else null
                if (yakin != null) {
                    val kk = p.zKlip(yakin.first)
                    LaunchedEffect(kk.id, kk.sonMs, yakin.third, kk.ses, kk.sessiz) { vm.kuyrukHazirla(kk, yakin.third) }
                    SideEffect { if (icinde) vm.kuyrukEsle(konum - yakin.second, oynuyor) else vm.kuyrukBekle() }
                } else SideEffect { vm.kuyrukBekle() }
                val gen = constraints.maxWidth.toFloat()
                val ka = yakin?.let { y -> val kx = p.klipler[y.first]
                    Yuz.an(kx, RW, RH, ((p.zKlip(y.first).sureMs + (konum - y.second).coerceAtLeast(0)).toFloat() / kx.sureMs.coerceAtLeast(1)), y.first) }
                Box(Modifier.fillMaxSize().clipToBounds()
                    .erimeMaskesi(yTur == "erime" && icinde, ((konum - (yakin?.second ?: 0L)).toFloat() / (yakin?.third ?: 1L)).coerceIn(0f, 1f)),
                    contentAlignment = Alignment.Center) {
                    AndroidView(
                        factory = { c -> (LayoutInflater.from(c).inflate(R.layout.oynatici, null, false) as PlayerView).apply { player = vm.kuyrukPl } },
                        update = { v -> v.kadraj(false) },
                        modifier = Modifier.requiredSize(gorunumGen(ka), gorunumYuk(ka))
                            .graphicsLayer {
                            alpha = u?.alfa ?: 0f; scaleX = (u?.olcek ?: 1f) * (ka?.s ?: 1f); scaleY = (u?.olcek ?: 1f) * (ka?.s ?: 1f)
                            translationX = ((u?.zx ?: 0f) - (u?.kx ?: 0f)) * gen / 2f + (ka?.tx ?: 0f) * size.width / 2f
                            translationY = -(ka?.ty ?: 0f) * size.height / 2f
                        },
                    )
                }
            }
            // Giden fotoğraf (üstte, solar/erir) — gelen klip altta.
            pencereler.firstOrNull { konum >= it.second && konum < it.second + it.third }?.let { (i, b0, T) ->
                val gen = constraints.maxWidth.toFloat()
                val yerel = (konum - b0).coerceAtLeast(0)
                p.klipler.getOrNull(i)?.takeIf { it.foto }?.let { kc ->
                    sonKareler[vm.sonKareAnahtar(p.zKlip(i))]?.let { bm ->
                        val gTur = p.gecisAt(i).tur
                        val u = Gecisler.ustKatman(gTur, (yerel.toFloat() / T).coerceIn(0f, 1f))
                        val a = Yuz.an(kc, RW, RH, (p.zKlip(i).sureMs + yerel).toFloat() / kc.sureMs.coerceAtLeast(1), i)
                        Box(Modifier.fillMaxSize().clipToBounds().erimeMaskesi(gTur == "erime", (yerel.toFloat() / T).coerceIn(0f, 1f)), contentAlignment = Alignment.Center) {
                            Image(bm.asImageBitmap(), null, Modifier.requiredSize(gorunumGen(a), gorunumYuk(a)).graphicsLayer {
                                alpha = u.alfa; scaleX = u.olcek * a.s; scaleY = u.olcek * a.s
                                translationX = (u.zx - u.kx) * gen / 2f + a.tx * size.width / 2f; translationY = -a.ty * size.height / 2f
                            }, contentScale = ContentScale.FillBounds)
                        }
                    }
                }
            }

            @Composable
            fun Ciz(y: Yerlesim, alfa: Float) {
                if (alfa <= 0.01f) return
                val (x0, y0) = y.solUst(RW, RH)
                Image(y.bmp.asImageBitmap(), null,
                    Modifier.offset { IntOffset((x0 * olcek).roundToInt(), (y0 * olcek).roundToInt()) }
                        .size(with(yog) { (y.bmp.width * olcek).toDp() }, with(yog) { (y.bmp.height * olcek).toDp() })
                        .alpha((y.alfa * alfa).coerceIn(0f, 1f)))
            }

            // 5.83: ana nesne (videodaki kişi / bardak…) sona doğru bulanıklaşıp saydamlaşır — dışa aktarmadaki AnaEtki ile aynı hesap; oynarken etkiyi akıcı önizleme uygular
            if (k != null && anaGuc > 0.002f && !oynuyorAkis) arkaKare.value?.takeIf { it.id == k.id }?.let { kr -> key("ana" + k.id) {
                val aS = kbAn ?: Yuz.an(k, RW, RH, 0f, sira)
                val gA by rememberUpdatedState(AnaGirdi(k.arkada!!.copy(metin = "", etraf = emptyList()), k.copy(arkada = null, takip = null, yazi = null), if (k.foto) 0L else kr.ms, anaGuc, aS.s, aS.tx, aS.ty, kr.bmp, RW, RH).also { it.an = aS })
                var kat by remember { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(Unit) { snapshotFlow { gA }.conflate().collect { g -> kat = withContext(Dispatchers.Default) { runCatching { ArkaMaske.al(g.a.maske)?.let { m -> Arka.anaKatman(g.a, g.k, m, g.kare, g.ms, g.g, g.an!!, g.W, g.H, 0.4f) } }.onFailure { Kayit.hata("ana nesne önizlemesi", it) }.getOrNull() } } }
                kat?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            } }

            // 5.56: arkada yazı / renkli arka plan — dışa aktarmadaki ArkaEtki ile aynı hesap (Arka.katman); öteki yazıların altında
            arkaYer[0] = null; arkaMk[0] = null
            val arkA = k?.arkada
            if (k != null && arkA != null && arkA.asil && sira < p.klipler.size) key(k.id) {
                val ark = arkaSur ?: arkA
                val ky = kG ?: k
                val mk by produceState<Pair<String, ArkaMaske?>?>(null, ark.maske) { value = ark.maske to withContext(Dispatchers.IO) { ArkaMaske.al(ark.maske) } }
                arkaMk[0] = mk?.takeIf { it.first == ark.maske }?.second
                // 5.58: çizim sırayla ve hep en son duruma göre yapılır; parmakla sürüklerken yarım kalan çizimler görüntüyü bekletmez
                val yGir by rememberUpdatedState(ArkaYaziGirdi(ark.metin, ark.stil, ark.renk, ark.renk2, ark.boyut, ark.golge, ark.takip, RW, RH, ark.darbe, ark.yazil).also { it.a = ark })
                var yz by remember { mutableStateOf<ArkaYaziResim?>(null) }
                LaunchedEffect(Unit) { snapshotFlow { yGir }.conflate().collect { g ->
                    yz = withContext(Dispatchers.Default) { runCatching { ArkaYazi.ciz(g.a!!, g.W, g.H) }.onFailure { Kayit.hata("arkada yazı çizimi", it) }.getOrNull() } } }
                val tasindi = (Arka.donusum(ark) != null || (arkaPanel && arkaMk[0]?.surum == Arka.KISI && Arka.zemin(ark.zemin) != null)) && !oynuyorAkis   // 5.62: panel açıkken kenar rengi de dışa aktarmadaki gibi temizlenir
                val kr = arkaKare.value?.takeIf { tasindi && it.id == k.id }
                val arkMs = if (k.foto) (if (ark.basMs <= 0 && ark.sonMs < 0) 0L else (konum - vm.baslangic(sira)).coerceAtLeast(0)) else kr?.ms ?: (k.basMs + (konum - vm.baslangic(sira)).coerceAtLeast(0))
                val aS = kbAn ?: Yuz.an(ky, RW, RH, 0f, sira)
                val gir by rememberUpdatedState(ArkaGirdi(ark, ky, yz, mk, arkMs, aS.s, aS.tx, aS.ty, oynuyorAkis, kr?.bmp).also { it.an = aS })
                var kat by remember { mutableStateOf<Pair<Bitmap, Arka.Yer?>?>(null) }
                LaunchedEffect(RW, RH, sira) { snapshotFlow { gir }.conflate().collect { g ->
                    val h = g.maske ?: return@collect; if (h.first != g.a.maske) return@collect
                    if (Arka.donusum(g.a) != null && g.kare == null && !g.oynuyor) return@collect      // kaynak kare henüz okunmadı: önceki çizim kalır
                    kat = withContext(Dispatchers.Default) {
                        runCatching { Arka.katman(g.a, g.k, h.second, g.yazi, g.ms, g.an!!, Yuz.an(g.k, RW, RH, 0f, sira), RW, RH, 0.5f, !g.oynuyor, g.kare) }.onFailure { Kayit.hata("arkada yazı katmanı", it) }.getOrNull() }
                } }
                kat?.let { (bm, yer) -> arkaYer[0] = yer; Image(bm.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            }

            // klip yazısı ve logo
            val yaziY = remember(k?.yazi, ref) { k?.yazi?.let { Kaplama.yazi(it, RW, RH) } }
            val logoY = remember(p.logo, ref) { p.logo?.let { Kaplama.logo(it, RW, RH) } }
            yaziY?.let { if (sira < p.klipler.size) Ciz(it, 1f) }
            // 3.76: yüz turu — öne çıkarma çizgisi ve isim kutusu (dışa aktarmadaki TurVurgu hesabının aynısı)
            if (k != null && k.turEtkin) LaunchedEffect(k.id) { vm.turSiluetHazirla(k.id) }   // 3.87: silüet ışığı (eski projelerde bir kez bulunur)
            if (k != null && k.turEtkin && sira < p.klipler.size && !yuzPaneli) {
                val D = k.sureMs / 1000f
                val tv = TurVurgu.durum(k, RW, RH, kbF * D, D)
                if (tv != null) {
                    if (tv.yuz && tv.halkaAlfa > 0.002f) Canvas(Modifier.fillMaxSize()) {
                        val nc = drawContext.canvas.nativeCanvas
                        nc.save(); nc.scale(olcek, olcek)
                        TurVurgu.halkaCiz(nc, tv, kotlin.math.min(RW, RH).toFloat(), RW, RH)
                        nc.restore()
                    }
                    if (tv.adAlfa > 0.002f && tv.ad.isNotEmpty()) TurVurgu.isimOnbellek(tv.ad, RW, RH)?.let { ib ->   // 3.78: koşullu remember yerine önbellek
                        val (ix, iy) = TurVurgu.isimYeri(tv, ib.width, ib.height, RW, RH)
                        val (zx, zy) = TurVurgu.ndc(ix, iy, RW, RH)
                        Ciz(Yerlesim(ib, zx, zy, 0f, 0f), tv.adAlfa)
                    }
                }
            }
            // 5.03: Parlak silüet efekti (fotoğraf) — dışa aktarmadaki ParlakBindirme ile aynı çizim; durağanken tam görünür
            if (k != null && k.foto && k.efekt == "parlak" && k.efektGuc > 0.001f && sira < p.klipler.size) {
                LaunchedEffect(k.id) { vm.parlakHazirla() }
                val D = k.sureMs / 1000f
                val pa = if (oynuyorAkis) ParlakSiluet.alfa(kbF * D, D) else 1f
                val pts = if (pa > 0.002f) ParlakSiluet.noktalar(kG ?: k, RW, RH, kbAn ?: Yuz.an(k, RW, RH, kbF, sira)) else null
                if (pts != null) Canvas(Modifier.fillMaxSize()) {
                    val nc = drawContext.canvas.nativeCanvas
                    nc.save(); nc.scale(olcek, olcek)
                    TurVurgu.parlakCiz(nc, pts, kbF * D, pa, kotlin.math.min(RW, RH).toFloat(), RW, RH, k.efektGuc.coerceIn(0f, 1f), sure = D)
                    nc.restore()
                }
            }
            // nesneler · 3.72: parmakla taşıma/büyütme sırasında geçici dönüşüm (bitmap yeniden çizilmez, parmağı akıcı izler); bırakınca kaydedilir
            var nesGecici by remember { mutableStateOf<NesneGecici?>(null) }
            var girisSur by remember { mutableStateOf(Offset.Zero) }   // 4.40: giriş başlığını sürüklerken geçici kayma (bırakınca kaydedilir)
            val nesBoyut = remember { HashMap<String, Pair<Int, Int>>() }
            // 4.12: fotoğrafa yapışık nesne — bağlı klibin o anki görünüşü (önizlemedeki klipse arka planla AYNI an: kbAn)
            fun bagAn(n: Nesne): Pair<Klip, Yuz.An>? {
                if (!n.bagli) return null
                val j = p.klipler.indexOfFirst { it.id == n.klipId }; if (j < 0) return null
                val kk = if (j == sira && kG != null) kG else p.klipler[j]   // 4.54: sürüklerken yapışık nesne de birlikte kayar
                val a = if (j == sira && kbAn != null) kbAn else Yuz.an(kk, RW, RH, ((konum - vm.baslangic(j)).toFloat() / kk.sureMs.coerceAtLeast(1)).coerceIn(0f, 1f), j)
                return kk to a
            }
            // 5.83: takip resminin o andaki kaynak zamanı (izin zamanı)
            fun izMs(n: Nesne): Long { val j = p.klipler.indexOfFirst { it.id == n.klipId }; return if (j < 0) 0L else p.klipler[j].basMs + (konum - vm.baslangic(j)).coerceAtLeast(0) }
            fun poz(n: Nesne): Nesne = if (n.takipli) IzHesap.poz(n, izMs(n)) else n
            val ekranN: (Nesne) -> Nesne = { n -> bagAn(n)?.let { (kk, a) -> NesneBag.ekranda(poz(n), kk, RW, RH, a) } ?: n }
            val geriYaz: (Nesne, Float, Float, Float) -> Nesne = { n, x, y, o ->
                bagAn(n)?.let { (kk, a) -> NesneBag.kaynaktan(n, kk, RW, RH, a, x, y, o).let { q -> if (n.takipli) IzHesap.pozdan(q, izMs(n), q.kx, q.ky, q.kw) else q } } ?: n.copy(x = x, y = y, olcek = o)
            }
            @Composable
            fun CizN(y: Yerlesim, alfa: Float, n: Nesne, ek: Float = 1f, anim: NesneAnim.An = NesneAnim.NOTR, karKon: FloatArray? = null) {
                if (alfa <= 0.01f) return
                nesBoyut[n.id] = (y.bmp.width * ek).roundToInt() to (y.bmp.height * ek).roundToInt()
                val g = nesGecici?.takeIf { it.id == n.id }
                val (x0, y0) = y.solUst(RW, RH)
                val dx = (g?.dx ?: 0f) * RW; val dy = (g?.dy ?: 0f) * RH
                val secili = nesnePaneli && seciliNesne == n.id
                Image(y.bmp.asImageBitmap(), null,
                    Modifier.offset { IntOffset(((x0 + dx) * olcek).roundToInt(), ((y0 + dy) * olcek).roundToInt()) }
                        .size(with(yog) { (y.bmp.width * olcek).toDp() }, with(yog) { (y.bmp.height * olcek).toDp() })
                        .graphicsLayer { val c = (g?.carpan ?: 1f) * ek * anim.olcek; scaleX = c; scaleY = c; rotationZ = anim.aci; translationY = anim.dy * RH * olcek
                            this.alpha = (y.alfa * alfa).coerceIn(0f, 1f) })
                // 4.37: elektrik tarama ışığı (dışa aktarmayla aynı çizim)
                // 4.43: hareketli (videodan kesilen) nesnede kontur her kare için ayrı (karKon, IO'da hesaplanır)
                val kon: FloatArray? = if (!n.isik) null else if (n.hareketli) karKon else remember(y.bmp) { Elektrik.kontur(y.bmp, n.id) }
                if (kon != null) {
                    val ce = (g?.carpan ?: 1f) * ek * anim.olcek
                    val sw = y.bmp.width * olcek * ce; val sh = y.bmp.height * olcek * ce
                    val scx = (x0 + dx) * olcek + y.bmp.width * olcek / 2f; val scy = (y0 + dy) * olcek + y.bmp.height * olcek / 2f + anim.dy * RH * olcek
                    val tS = konum / 1000f
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().graphicsLayer { this.alpha = (y.alfa * alfa).coerceIn(0f, 1f) }) {
                        Elektrik.ciz(drawContext.canvas.nativeCanvas, scx - sw / 2f, scy - sh / 2f, sw, sh, kon, tS, n.isikRenk.toInt(), minOf(RW, RH) / 1080f * olcek)
                    }
                }
                // 4.08: seçili nesnenin çerçevesi — kesikli çizgi, köşelerde büyüt/küçült tutamaçları, ortada taşıma simgesi (parmağı akıcı izler)
                if (secili && oynuyorAkis) {      // 5.85: dururken çerçeve + düğmeler aşağıda (YaziDugmeleri)
                    val c = (g?.carpan ?: 1f) * ek
                    val w = y.bmp.width * olcek * c; val h = y.bmp.height * olcek * c
                    val cx = (x0 + dx) * olcek + y.bmp.width * olcek / 2f; val cy = (y0 + dy) * olcek + y.bmp.height * olcek / 2f
                    NesneCerceve(cx - w / 2f, cy - h / 2f, w, h)
                }
            }
            p.nesneler.forEach { n -> if (!n.gizli)   // 4.29: devre dışı nesne çizilmez
                key(n.id) {
                    // 4.10 KÖK NEDEN: listeden seçince nesnenin başına (basMs+1) gidiliyordu; orada giriş solması ~0 → nesne önizlemede görünmüyordu
                    // (kısa nesnede hiç tam görünmüyordu). Nesne panelinde seçili nesne, kendi süresi içindeyken ve oynatma dururken tam görünür.
                    val tamGor = nesnePaneli && seciliNesne == n.id && !oynuyorAkis && konum in n.basMs..n.sonMs
                    if (n.hareketli) {
                        val anH = if (tamGor) NesneAnim.duzenle(n, konum) else NesneAnim.an(n, konum, 200)   // 4.39
                        val a = anH.alfa
                        val idx = Katman.kareNo(n, konum)
                        val kb2 by produceState<Pair<Bitmap, FloatArray?>?>(null, n.id, idx, n.olcek, a > 0f, n.isik) {
                            value = if (a > 0f) withContext(Dispatchers.IO) { Katman.nesneKaresi(n, idx, RW)?.let { it to (if (n.isik) Elektrik.kontur(it, n.id + "#" + idx) else null) } } else null
                        }
                        kb2?.let { (bm, kk) -> CizN(Yerlesim(bm, n.x * 2f - 1f, 1f - n.y * 2f, 0f, 0f), a, n, anim = anH, karKon = kk) }
                    } else if (n.bagli) {
                        // 4.12: taban bitmap hareketsiz ölçekte bir kez çizilir; yer ve ölçek her karede arka plandaki fotoğrafın hareketinden
                        val ba = bagAn(n)
                        if (ba != null) {
                            val (kk, a) = ba
                            val pay = NesneBag.payB(n); val pz = poz(n); val to = NesneBag.tabanOlcek(n, kk, RW, RH) * pay      // 5.83: takip resmi yaklaşınca büyür
                            val tb = remember(n.yol, to, n.golge, ref) { Katman.nesne(n.copy(olcek = to, x = 0.5f, y = 0.5f), RW, RH) }
                            val e = NesneBag.ekranda(pz, kk, RW, RH, a)
                            val anB = if (tamGor) NesneAnim.duzenle(n, konum) else NesneAnim.an(n, konum)   // 4.39
                            tb?.let { CizN(Yerlesim(it.bmp, e.x * 2f - 1f, 1f - e.y * 2f, 0f, 0f), anB.alfa * (if (n.takipli) IzHesap.gorunurluk(n.iz, izMs(n)) else 1f), n, a.s * pz.kw / n.kw / pay, anB) }
                        }
                    } else {
                        val ny = remember(n.yol, n.olcek, n.golge, n.x, n.y, ref) { Katman.nesne(n, RW, RH) }
                        val anS = if (tamGor) NesneAnim.duzenle(n, konum) else NesneAnim.an(n, konum)   // 4.39
                        ny?.let { CizN(it, anS.alfa, n, anim = anS) }
                    }
                }
            }
            // takip eden yazı
            val t0 = k?.takip
            takipKutu.fill(Float.NaN)
            if (k != null && t0 != null && !k.foto && sira < p.klipler.size) {
                val t = (takipOfs?.let { o -> t0.copy(yer = "elle", ofsX = o.x, ofsY = o.y) } ?: t0).let { x -> takipBoy?.let { b -> x.copy(boyut = b) } ?: x }
                val tb = remember(t.metin, t.alt, t.boyut, t.renk, t.kutu, t.stil, t.cizgiRenk, t.yer, t.satirOto, t.ofsX, t.ofsY, t.yaziTipi, t.darbe, t.yazil, ref) { Katman.takipGorsel(t, RW, RH) }
                val src = k.basMs + (konum - vm.baslangic(sira)).coerceAtLeast(0)
                val nk = Katman.takipKonum(t, src)
                if (tb != null && nk != null) {
                    val (px, py) = Geometri.ciktiya(k, nk.first, nk.second, RW, RH, kbAn ?: Yuz.an(k, RW, RH, 0f))
                    val y = Katman.takipYerlesimG(tb, px, py, RW, RH)
                    // 5.84: panelde duraklatılmışken henüz belirmemiş yazının yeri hafifçe görünür; nesne ekranda değilse hiç görünmez
                    val gr = IzHesap.gorunurluk(t.noktalar, src)
                    val al = IzHesap.yazi(t, minOf(Katman.takipSon(t), k.sonMs), src).let { if (takipPanel && !oynuyorAkis) maxOf(it, minOf(0.18f, t.saydam) * gr) else it }
                    GelenKare(tb.gelis, (src - maxOf(k.basMs, t.basMs)).toFloat(), oynuyorAkis)?.let { b -> Ciz(Yerlesim(b, y.zx, y.zy, y.kx, y.ky), al) } ?: Ciz(y, al)
                    val (x0, y0) = y.solUst(RW, RH)
                    if (gr > 0.01f) { takipKutu[0] = x0; takipKutu[1] = y0; takipKutu[2] = x0 + y.bmp.width; takipKutu[3] = y0 + y.bmp.height; takipKutu[4] = px; takipKutu[5] = py }
                }
            }
            // 5.79: başın / nesnenin etrafındaki yazılar — dışa aktarmadaki EtrafBindirme ile aynı hesap (Etraf.hazirla + yer)
            etKutular.clear()
            // 5.81: parmakla taşırken yerleşim her karede yeniden kurulur (nesnenin kenarına anında uyar); sırada hep en son durum çizilir, yarım kalan çizim bekletmez
            if (k != null && k.arkada != null && sira < p.klipler.size) for (e0 in k.arkada.etraf) if (e0.metin.isNotBlank()) key(k.id, e0.id) {
                val e = etSur?.takeIf { it.id == e0.id } ?: e0; val a = k.arkada
                val gd by rememberUpdatedState(EtrafGirdi(if (e.elle) e else e.copy(ofsX = 0f, ofsY = 0f, sabit = false, anMs = 0),
                    a.copy(metin = "", etraf = emptyList(), stil = "", renk = 0, renk2 = 0, boyut = 1f, golge = 0f, x = 0f, y = 0f, takip = false, basMs = 0, sonMs = -1), k.copy(arkada = null, takip = null, yazi = null), etSur?.id == e0.id, RW, RH, sira))
                var g by remember { mutableStateOf<EtrafGorsel?>(null) }
                LaunchedEffect(Unit) { snapshotFlow { gd }.conflate().collect { q ->
                    val kn = if (q.suruk && q.e.elle) vm.etrafKenar(q.k, q.a, q.e.anMs) else null
                    val y = withContext(Dispatchers.Default) { runCatching { Etraf.hazirla(q.a, q.e, q.k, q.W, q.H, Etraf.anlar(q.k, q.W, q.H, q.sira), kn, q.suruk)?.also { it.gelis.tam } }.onFailure { Kayit.hata("etrafında yazı çizimi", it) }.getOrNull() }
                    g = y; etGorsel[q.e.id] = y; vm.etrafDar.value = if (y?.sigdi == false) vm.etrafDar.value + q.e.id else vm.etrafDar.value - q.e.id
                } }
                g?.let { r ->
                    val yerel = (konum - vm.baslangic(sira)).coerceAtLeast(0); val ms = if (k.foto) yerel else k.basMs + yerel; val al = r.alfa(ms, !oynuyorAkis)
                    if (al > 0.004f) {
                        val y = r.yer(a, k, ms, kbAn ?: Yuz.an(k, RW, RH, 0f, sira), RW, RH, e.ofsX, e.ofsY, e.sabit, e.anMs)
                        val b = GelenKare(r.gelis, (ms - r.t0).toFloat(), oynuyorAkis) ?: r.gelis.tam
                        Image(b.asImageBitmap(), null, Modifier.offset { IntOffset(((y.cx - y.hw) * RW * olcek).roundToInt(), ((y.cy - y.hh) * RH * olcek).roundToInt()) }
                            .requiredSize(with(yog) { (y.hw * 2 * RW * olcek).toDp() }, with(yog) { (y.hh * 2 * RH * olcek).toDp() }).alpha(al), contentScale = ContentScale.FillBounds)
                        val ix = (y.hw - y.px * 0.75f) * RW * olcek; val iy = (y.hh - y.py * 0.75f) * RH * olcek; val mx = y.cx * RW * olcek; val my = y.cy * RH * olcek
                        etKutular += Triple(e.id, androidx.compose.ui.geometry.Rect(mx - ix, my - iy, mx + ix, my + iy), e); etYer[e.id] = y
                    }
                }
            }
            // bardağın / başın kenarı parmak değmeden hazırlanır (ilk sürüklemede beklemesin)
            if (arkaPanel && !oynuyorAkis && k != null) k.arkada?.takeIf { it.maske.isNotEmpty() && it.etraf.any { e -> e.metin.isNotBlank() } }?.let { a ->
                val msK = if (k.foto) 0L else k.basMs + (konum - vm.baslangic(sira)).coerceAtLeast(0)
                LaunchedEffect(k.id, a.maske, a.fircalar, msK) { delay(350); vm.etrafKenar(k, a, msK) }
            }
            // ekrandaki yazıyı taşıma — parmakla ve ✥ düğmesiyle ortak
            val etKapsam = rememberCoroutineScope()
            val kEt by rememberUpdatedState(k); val konEt by rememberUpdatedState(konum)
            fun etBas(id: String): EtrafYazi? {
                val kk = kEt ?: return null; val e = etSur?.takeIf { it.id == id } ?: kk.arkada?.etraf?.firstOrNull { it.id == id } ?: return null; vm.player.pause()      // bırakma hesabı sürerken yeniden tutulursa kaldığı yerden
                val yerel = (konEt - vm.baslangic(sira)).coerceAtLeast(0); val ms = if (kk.foto) yerel else kk.basMs + yerel
                if (e.yer == "tac") return e.copy(sabit = true, anMs = if (e.sabit) e.anMs else ms)
                val y = etYer[id]; val r = etGorsel[id]
                return if (e.elle && e.sabit) e.copy(anMs = ms) else if (y == null || r == null) e else e.copy(elle = true, sabit = true, anMs = ms, mx = y.cx, my = y.cy, punto = r.punto, ofsX = 0f, ofsY = 0f)
            }
            fun etKay(g: EtrafYazi, dx: Float, dy: Float, zoom: Float): EtrafYazi { val b = if (zoom.isFinite() && zoom > 0f) (g.boyut * zoom).coerceIn(0.4f, 2f) else g.boyut; val w = RW * olcek; val h = RH * olcek
                return if (g.elle) g.copy(mx = (g.mx + dx / w).coerceIn(0f, 1f), my = (g.my + dy / h).coerceIn(0f, 1f), boyut = b) else g.copy(ofsX = (g.ofsX + dx / w).coerceIn(-1f, 1f), ofsY = (g.ofsY + dy / h).coerceIn(-1f, 1f), boyut = b) }
            /** Bırakınca: tam çözünürlükte son yerleşim hesaplanır, yeri ve nesnenin kenarı yazıya kaydedilir (kaydedilen video aynı yerleşimi kullanır). */
            fun etBit(g: EtrafYazi) { val kk = kEt ?: return; val a = kk.arkada ?: return; etSur = g
                etKapsam.launch {
                    var y = g
                    if (g.elle) { val kn = vm.etrafKenar(kk, a, g.anMs); val r = withContext(Dispatchers.Default) { runCatching { Etraf.hazirla(a, g, kk, RW, RH, Etraf.anlar(kk, RW, RH, sira), kn) }.getOrNull() }
                        if (r != null) y = g.copy(mx = r.mx, my = r.my, kenar = r.kenar) }
                    vm.etrafDegis(kk.id, g.id) { y.copy(metin = it.metin, kim = it.kim) }; if (etSur == g) etSur = null
                } }
            // giriş başlığı (klasik ya da reels şeritleri), ışıklı boncuklar
            // 3.72: ekranda görünen giriş yazısının kutuları (dokununca ekranda düzenleme açılsın)
            val girisKutular = remember { ArrayList<androidx.compose.ui.geometry.Rect>() }
            girisKutular.clear()
            val (gA, gB) = Zaman.girisAralik(p)
            if (p.giris.acik && p.giris.boncuk) {
                val sb = Zaman.solma(konum, gA, gB, 600)
                if (sb > 0f) Canvas(Modifier.fillMaxSize()) {
                    val kk = minOf(size.width, size.height)
                    for (nk in Boncuk.noktalar(konum - gA, sb)) {
                        if (nk.alfa <= 0.01f) continue
                        val c = Offset(nk.x * size.width, nk.y * size.height); val rr = nk.r * kk
                        val renk = Color(nk.renk)
                        drawCircle(Brush.radialGradient(listOf(renk.copy(alpha = nk.alfa), renk.copy(alpha = nk.alfa / 3f), Color.Transparent), c, rr), rr, c)
                    }
                }
            }
            if (p.giris.reels) {
                val gSur = if (sablonSayfa == "giris") girisSur else Offset.Zero   // 4.43: kayma yalnız seçili şablona
                val gS = p.giris.copy(ofsX = p.giris.ofsX + gSur.x, ofsY = p.giris.ofsY + gSur.y)
                val seritler = remember(gS, ref) { if (p.giris.acik) Reels.seritler(gS, RW, RH) else emptyList() }
                for (sr in seritler) {
                    val ak = Reels.an(sr, p.giris.hareket, konum, gA, gB) ?: continue
                    val (x0, y0) = ak.solUst(sr.bmp.width, sr.bmp.height, RW, RH)
                    if (ak.alfa > 0.05f) girisKutular += androidx.compose.ui.geometry.Rect(x0 * olcek, y0 * olcek, (x0 + sr.bmp.width * ak.olcek) * olcek, (y0 + sr.bmp.height * ak.olcek) * olcek)
                    Image(sr.bmp.asImageBitmap(), null,
                        Modifier.offset { IntOffset((x0 * olcek).roundToInt(), (y0 * olcek).roundToInt()) }
                            .size(with(yog) { (sr.bmp.width * ak.olcek * olcek).toDp() }, with(yog) { (sr.bmp.height * ak.olcek * olcek).toDp() })
                            .alpha(ak.alfa.coerceIn(0f, 1f)))
                }
            } else {
                val girisY0 = remember(p.giris.copy(ofsX = 0f, ofsY = 0f), ref) { Cizim.giris(p.giris.copy(ofsX = 0f, ofsY = 0f), RW, RH) }
                val gSur = if (sablonSayfa == "giris") girisSur else Offset.Zero   // 4.43
                val gx = p.giris.ofsX + gSur.x; val gy = p.giris.ofsY + gSur.y
                val girisY = girisY0?.let { y -> if (gx == 0f && gy == 0f) y else Yerlesim(y.bmp, y.zx + gx * 2f, y.zy - gy * 2f, y.kx, y.ky, y.alfa) }
                girisY?.let {
                    val a = Zaman.solma(konum, gA, gB)
                    Ciz(it, a)
                    if (a > 0.05f) { val (x0, y0) = it.solUst(RW, RH); girisKutular += androidx.compose.ui.geometry.Rect(x0 * olcek, y0 * olcek, (x0 + it.bmp.width) * olcek, (y0 + it.bmp.height) * olcek) }
                }
            }
            // 5.14: abone kartında logo yoksa kütüphanedeki son kullanılan logo (kapanıştaki gibi) — harf yerine logo
            val ctxHL = LocalContext.current
            val hatLogo by produceState(p.logo, p.logo, p.gecis.logoYol) { value = withContext(Dispatchers.IO) { Disa.kapanisLogo(ctxHL, p) } }
            if (p.hatirlatici.stil == "klasik") {
                val hatY = remember(p.hatirlatici, hatLogo, p.kapanis.kanal, ref) { Cizim.hatirlatici(p.hatirlatici, RW, RH, hatLogo, p.kapanis.kanal) }
                val hs = if (sablonSayfa == "abone") girisSur else Offset.Zero   // 4.43: sürüklerken canlı
                hatY?.let { y -> val (a, b) = Zaman.hatirlaticiAralik(p); Ciz(if (hs == Offset.Zero) y else Yerlesim(y.bmp, y.zx + hs.x * 2f, y.zy - hs.y * 2f, y.kx, y.ky, y.alfa), Zaman.solma(konum, a, b)) }
            } else if (p.hatirlatici.acik) {
                // canlı kart: dışa aktarmadaki HatAnim hesabının aynısı
                val hk = remember(p.hatirlatici, hatLogo, p.kapanis.kanal, ref) { Cizim.hatirlaticiKartSet(p.hatirlatici, RW, RH, hatLogo, p.kapanis.kanal) }
                val (ha, hb) = Zaman.hatirlaticiAralik(p)
                HatAnim.an(konum - ha, hb - ha, hk.normal.width.toFloat() / RW)?.let { x ->
                    val hs = if (sablonSayfa == "abone") girisSur else Offset.Zero   // 4.43: ox/oy + sürüklerken canlı
                    val solX = (HatAnim.SOL + x.dx + hk.ox + hs.x) * RW
                    val ust = (HatAnim.ORTA_Y + hk.oy + hs.y) * RH - hk.normal.height / 2f
                    val kb = if (x.abone) hk.abone else hk.normal
                    Image(kb.asImageBitmap(), null,
                        Modifier.offset { IntOffset((solX * olcek).roundToInt(), (ust * olcek).roundToInt()) }
                            .size(with(yog) { (kb.width * olcek).toDp() }, with(yog) { (kb.height * olcek).toDp() }).alpha(x.alfa.coerceIn(0f, 1f)))
                    if (x.nokta > 0.001f) {
                        val nx = solX + hk.dx * kb.width - hk.nokta.width / 2f
                        val ny = ust + hk.dy * kb.height - hk.nokta.height / 2f
                        Image(hk.nokta.asImageBitmap(), null,
                            Modifier.offset { IntOffset((nx * olcek).roundToInt(), (ny * olcek).roundToInt()) }
                                .size(with(yog) { (hk.nokta.width * olcek).toDp() }, with(yog) { (hk.nokta.height * olcek).toDp() })
                                .graphicsLayer { scaleX = x.bas; scaleY = x.bas; alpha = x.nokta.coerceIn(0f, 1f) })
                    }
                }
            }
            // serbest katmanlar: dışa aktarmadaki bitmap ve animasyonun aynısı; seçili katman panel açıkken çerçeveli
            val seciliK by vm.seciliKatman.collectAsState()
            var katGecici by remember { mutableStateOf<KatmanGecici?>(null) }
            val katBoyut = remember { HashMap<String, Pair<Int, Int>>() }
            for (o in p.katmanlar) {
                if (!o.gorsel) continue
                key(o.id) {
                    // 3.64: hareketli yazı kare kare (dışa aktarmayla aynı kare); seçili ve duraklatılmışken tam görünür (düzenlenebilsin)
                    val adimK = if (oynuyorAkis || !(katmanPaneli && seciliK == o.id)) KatmanCizim.adim(o, konum) else KatmanCizim.ADIM
                    val bm = remember(KatmanCizim.anahtar(o), ref, adimK) { KatmanCizim.bitmap(o, RW, RH, adimK) }
                    if (bm != null) {
                        katBoyut[o.id] = bm.width to bm.height
                        val g = katGecici?.takeIf { it.id == o.id }
                        val a = KatmanCizim.an(o, konum)
                        val secili = katmanPaneli && seciliK == o.id
                        if (a.alfa > 0.01f || (secili && !o.gizli && konum in o.basMs..o.sonMs)) {   // 3.42: süresi dışında hayalet kalmaz
                            fun Float.ok(v: Float) = if (isNaN() || isInfinite()) v else this
                            val x = (g?.x ?: o.x).ok(0.5f); val y = ((g?.y ?: o.y) + a.dy).ok(0.5f)
                            val sk = (a.olcek * (g?.carpan ?: 1f)).ok(1f).coerceIn(0.01f, 20f); val aci = (o.aci + (g?.aci ?: 0f)).ok(0f)
                            val w = bm.width * olcek; val h = bm.height * olcek
                            val alfa = if (a.alfa > 0.01f) a.alfa.coerceIn(0f, 1f) else 0.35f
                            Image(bm.asImageBitmap(), null,
                                Modifier.offset { IntOffset((x * RW * olcek - w / 2f).roundToInt(), (y * RH * olcek - h / 2f).roundToInt()) }
                                    .size(with(yog) { w.toDp() }, with(yog) { h.toDp() })
                                    .graphicsLayer { scaleX = sk; scaleY = sk; rotationZ = aci; this.alpha = alfa }
                                    .then(if (secili) Modifier.border(1.dp, if (o.kilitli) Renk.soluk else Renk.vurguV) else Modifier))
                        }
                    }
                }
            }
            LaunchedEffect(katGecici) {
                val g = katGecici ?: return@LaunchedEffect
                delay(400)
                vm.katmanDegis(g.id) { o ->
                    val (mn, mx) = if (o.tur == "metin") 0.02f to 0.3f else 0.03f to 1.5f
                    var aci = (o.aci + g.aci) % 360f; if (aci > 180f) aci -= 360f; if (aci < -180f) aci += 360f
                    if (!g.x.isFinite() || !g.y.isFinite() || !g.carpan.isFinite() || !aci.isFinite()) o
                    else o.copy(x = g.x, y = g.y, olcek = (o.olcek * g.carpan).coerceIn(mn, mx), aci = aci)
                }
                katGecici = null
            }
            if (p.altyaziStil.acik) {
                val sa = Cizim.altyaziAn(p.altyazilar, konum)
                val pAn = if (p.altyaziStil.stil == "pembe") sa?.first?.let { Cizim.pembeAnahtar(it, konum) } else null
                val ay = remember(sa?.first?.id, sa?.first?.metin, sa?.second, pAn, p.altyaziStil, ref) { sa?.let { Cizim.altyaziCiz(it.first, it.second, p.altyaziStil, RW, RH, konum) } }
                ay?.let { Ciz(it, 1f) }
            }
            // logo: sürüklenirken aynı bitmap parmağı izler (yeniden çizilmez); bırakınca kaydedilir
            var logoSurukle by remember { mutableStateOf<Pair<Float, Float>?>(null) }
            logoY?.let { ly ->
                val s = logoSurukle
                if (sira < p.klipler.size && p.logo?.gorunur(konum) != false || s != null)   // 5.68: çizelgede kısaltılmışsa yalnız o aralıkta
                    Ciz(if (s == null) ly else Yerlesim(ly.bmp, s.first * 2f - 1f, 1f - 2f * s.second, 0f, 0f, ly.alfa), 1f)
            }

            // 3.73: logo geçişi (dışa aktarmadaki LogoGecis hesabının aynısı): arkada koyu hale, logo büyüyerek gelir ve kaybolur
            val logoAnlar = remember(p.klipler, p.gecis, p.logo, p.kapanis, p.giris, p.fragman) { p.logoGecisAnlari() }   // 3.82: köşe logosundan bağımsız
            if (logoAnlar.isNotEmpty()) {
                val lgBmp = remember(p.gecisLogoYol, p.gecis.logoSekil, ref) { runCatching { LogoGecis.bitmap(p.gecisLogoYol, p.gecis.logoSekil, RW, RH) }.getOrNull() }
                val lgAn = LogoGecis.an(logoAnlar, konum)
                if (lgBmp != null && lgAn != null) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = lgAn.alfa }.background(Brush.radialGradient(
                        listOf(Color(0x8C000000), Color(0x59000000), Color(0x26000000)))))
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Image(lgBmp.asImageBitmap(), null,
                            Modifier.size(with(yog) { (lgBmp.width * olcek).toDp() }, with(yog) { (lgBmp.height * olcek).toDp() })
                                .graphicsLayer { scaleX = lgAn.olcek; scaleY = lgAn.olcek; alpha = lgAn.alfa.coerceIn(0f, 1f) })
                    }
                }
            }

            // 4.42: açılış efektleri — giriş logosu büyüyerek (logo geçişiyle aynı görünüm) · büyük nokta · özet (dışa aktarmayla aynı çizim)
            if (p.giris.logoBuyu) {
                val glBmp = remember(p.gecisLogoYol, p.gecis.logoSekil, ref) { runCatching { LogoGecis.bitmap(p.gecisLogoYol, p.gecis.logoSekil, RW, RH) }.getOrNull() }
                val ga = GirisEfekt.logoAn(p.giris, konum)
                if (glBmp != null && ga != null) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ga.alfa }.background(Brush.radialGradient(
                        listOf(Color(0x8C000000), Color(0x59000000), Color(0x26000000)))))
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Image(glBmp.asImageBitmap(), null,
                            Modifier.size(with(yog) { (glBmp.width * olcek).toDp() }, with(yog) { (glBmp.height * olcek).toDp() })
                                .graphicsLayer { scaleX = ga.olcek; scaleY = ga.olcek; alpha = ga.alfa.coerceIn(0f, 1f) })
                    }
                }
            }
            if (GirisEfekt.gorunur(p, konum)) Canvas(Modifier.fillMaxSize()) {
                val pz = if (sablonSayfa == "ozet" && girisSur != Offset.Zero) p.copy(ozet = p.ozet.copy(ofsX = p.ozet.ofsX + girisSur.x, ofsY = p.ozet.ofsY + girisSur.y)) else p   // 4.43
                drawIntoCanvas { cv -> GirisEfekt.ciz(cv.nativeCanvas, size.width, size.height, pz, konum) }
            }

            // dokunma: takip noktası seçimi / seçili nesneyi sürükleme
            // önizlemede parmakla sürükle = klibi kadraj içinde kaydır (yalnız taşan kısım kadar). Klip ve Katman bölümünde ortak (3.41)
            val kSonS by rememberUpdatedState(k)
            val gwS = constraints.maxWidth.toFloat(); val ghS = constraints.maxHeight.toFloat()
            val klipSurukle: Modifier = if (k == null || sira >= p.klipler.size) Modifier else Modifier
                    .pointerInput(k.id, k.doldur, gwS, ghS) {
                        detectDragGestures(
                            onDragStart = { surKay = Offset(kSonS!!.kayX, kSonS!!.kayY); if (kSonS?.foto == false) videoDondur = true },
                            onDragEnd = { surKay?.let { o -> vm.klipGuncelle { it.copy(kayX = o.x, kayY = o.y) } }; surKay = null },
                            onDragCancel = { surKay = null },
                        ) { ch, d ->
                            val ks = kSonS!!; val a = Yuz.an(ks, RW, RH, kbF, sira)
                            if (!Yuz.kayabilir(a)) return@detectDragGestures
                            ch.consume()
                            val pxX = (a.s - a.vx) / a.vx * gwS / 2f; val pxY = (a.s - a.vy) / a.vy * ghS / 2f
                            val o = surKay ?: Offset(ks.kayX, ks.kayY)
                            surKay = Offset(if (pxX > 0.5f) (o.x + d.x / pxX).coerceIn(-1f, 1f) else o.x,
                                if (pxY > 0.5f) (o.y + d.y / pxY).coerceIn(-1f, 1f) else o.y)
                        }
                    }
            // 4.54: aynı kaydırma, kendi dokunma işleyicisi olan ekranlar için (nesne, logo): boş yeri sürükle = görüntüyü kaydır
            val kayVar = k != null && sira < p.klipler.size
            fun kayBas() { val ks = kSonS ?: return; if (!kayVar) return; surKay = Offset(ks.kayX, ks.kayY); if (!ks.foto) videoDondur = true }
            fun kay(d: Offset) {
                val ks = kSonS ?: return; if (!kayVar) return
                val a = Yuz.an(ks, RW, RH, kbF, sira); if (!Yuz.kayabilir(a)) return
                val pxX = (a.s - a.vx) / a.vx * gwS / 2f; val pxY = (a.s - a.vy) / a.vy * ghS / 2f
                val o = surKay ?: Offset(ks.kayX, ks.kayY)
                surKay = Offset(if (pxX > 0.5f) (o.x + d.x / pxX).coerceIn(-1f, 1f) else o.x, if (pxY > 0.5f) (o.y + d.y / pxY).coerceIn(-1f, 1f) else o.y)
            }
            fun kayBit() { surKay?.let { o -> vm.klipGuncelle { it.copy(kayX = o.x, kayY = o.y) } }; surKay = null }
            if (arkaPanel && k != null && arkaFirca == k.id && k.arkada?.maske?.isNotEmpty() == true) {
                // 5.57: temizleme fırçası — sürükle = sil / geri getir (kaynak karede saklanır; kadraj ya da hareket değişse de yerinde kalır)
                val fSil by vm.arkaFircaSil.collectAsState(); val fBoy by vm.arkaFircaBoy.collectAsState()
                val kF by rememberUpdatedState(k); val anF by rememberUpdatedState(kbAn ?: Yuz.an(k, RW, RH, 0f, sira))
                var iz by remember { mutableStateOf<List<Offset>>(emptyList()) }
                val dnF = k.arkada?.let { Arka.donusum(it) }
                val rPx = fBoy * Geometri.boyut(k, RW, RH).first * anF.s * olcek * (dnF?.get(0) ?: 1f)      // fırçanın ekrandaki yarıçapı
                val rG by rememberUpdatedState(rPx)
                Canvas(Modifier.fillMaxSize().pointerInput(k.id, gwS, ghS) {
                    awaitEachGesture {
                        val ilk = awaitFirstDown(requireUnconsumed = false); ilk.consume(); vm.player.pause()
                        var l = listOf(ilk.position); iz = l; var cok = false
                        while (true) {
                            val ev = awaitPointerEvent(); val ch = ev.changes.firstOrNull { it.id == ilk.id } ?: break
                            if (ev.changes.count { it.pressed } > 1) cok = true      // ikinci parmak: darbe sayılmaz
                            if (!ch.pressed) break
                            if ((ch.position - l.last()).getDistance() > maxOf(2f, rG * 0.25f)) { l = l + ch.position; iz = l }
                            ch.consume()
                        }
                        iz = emptyList()
                        if (!cok) {
                            val kk = kF
                            val dn = kk.arkada?.let { Arka.donusum(it) }
                            val n = l.mapNotNull { o -> val (gx, gy) = Arka.geri(dn, o.x / gwS, o.y / ghS); Geometri.kaynaga(kk, gx * RW, gy * RH, RW, RH, anF) }.flatMap { listOf(it.first, it.second) }
                            vm.arkaFircaEkle(kk.id, n, if (kk.foto) 0L else kk.basMs + vm.player.currentPosition.coerceAtLeast(0), kk.foto)
                        }
                    }
                }) {
                    val renk = if (fSil) Color(0x99FF5A5A) else Color(0x9986C06E)
                    if (iz.size == 1) drawCircle(renk, rPx, iz[0])
                    else if (iz.size > 1) drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(iz[0].x, iz[0].y); for (j in 1 until iz.size) lineTo(iz[j].x, iz[j].y) }, renk,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(rPx * 2f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    iz.lastOrNull()?.let { drawCircle(Color.White, rPx, it, style = androidx.compose.ui.graphics.drawscope.Stroke(2f)) }
                }
                OnizlemeIpucu("arkafirca", if (fSil) "Fazla kalan yerin üstünden geç" else "Eksik yerin üstünden geç; geri dolar")
            } else if (arkaSecim && k != null) {
                Box(Modifier.fillMaxSize().border(2.dp, Renk.vurguV).pointerInput(k.id) {
                    detectTapGestures { o -> val (gx, gy) = Arka.geri(k.arkada?.let { Arka.donusum(it) }, o.x / gwS, o.y / ghS)
                        Geometri.kaynaga(k, gx * RW, gy * RH, RW, RH, kbAn ?: Yuz.an(k, RW, RH, 0f))?.let { vm.arkaNesneSec(k.id, it.first, it.second) } }
                }) { OnizlemeIpucu("arkada", "Önde kalacak kişiye ya da nesneye dokun") }
            } else if (arkaPanel && k != null && k.arkada?.etkin == true) {
                // 5.58: renkli arka planda kişiye/nesneye dokun = taşı · iki parmak = büyüt/küçült (yazıdan önce bakılır)
                // 5.56: yazıyı tut = taşı · iki parmak = büyüt/küçült; yazının dışında sürükle = klibi kadrajda kaydır
                val payA = with(yog) { 24.dp.toPx() }
                val kA by rememberUpdatedState(k); val anA by rememberUpdatedState(kbAn ?: Yuz.an(k, RW, RH, 0f, sira)); val konA by rememberUpdatedState(konum)
                Box(Modifier.fillMaxSize().pointerInput(k.id, gwS, ghS) {
                    awaitEachGesture {
                        val ilk = awaitFirstDown(requireUnconsumed = false)
                        // 5.79 · 5.81: etrafındaki yazı — tut = taşı (nesnenin kenarına uyar) · iki parmak = büyüt/küçült · dokun = seç
                        val et = etKutular.lastOrNull { it.second.contains(ilk.position) }?.third
                        if (et != null) {
                            var g: EtrafYazi? = null; var top = Offset.Zero; vm.etrafSecili.value = et.id; vm.arkaSekme.value = "etraf"; vm.ekranYazi.value = KlipEk.ETRAF + et.id
                            do {
                                val ev = awaitPointerEvent(); val zoom = ev.calculateZoom(); val pan = ev.calculatePan()
                                if (!pan.x.isFinite() || !pan.y.isFinite()) continue
                                top += pan
                                if (g == null && (top.getDistance() > viewConfiguration.touchSlop || ev.changes.count { it.pressed } > 1)) g = etBas(et.id)
                                g?.let { x -> val y = etKay(x, pan.x, pan.y, zoom); g = y; etSur = y; ev.changes.forEach { c -> if (c.positionChanged()) c.consume() } }
                            } while (ev.changes.any { it.pressed })
                            g?.let { etBit(it) }
                            return@awaitEachGesture
                        }
                        val yr = arkaYer[0]; val a0 = kA.arkada
                        val tut = yr != null && a0 != null && abs(ilk.position.x - yr.cx * gwS) <= yr.hw * gwS + payA && abs(ilk.position.y - yr.cy * ghS) <= yr.hh * ghS + payA
                        val mA = arkaMk[0]
                        val nesne = a0 != null && mA != null && Arka.zemin(a0.zemin) != null &&
                            Arka.nesnede(a0, kA, mA, if (kA.foto) 0L else kA.basMs + (konA - vm.baslangic(sira)).coerceAtLeast(0), anA, ilk.position.x / gwS, ilk.position.y / ghS, RW, RH)
                        if (nesne && a0 != null) {
                            // yazının yeri otomatikse sabitlenir: kişi oynarken yazı zıplamasın
                            var g = if (a0.y < 0f && yr != null) a0.copy(x = yr.tabanX, y = yr.tabanY) else a0
                            var top = Offset.Zero; var oynadi = false
                            do {
                                val ev = awaitPointerEvent(); val zoom = ev.calculateZoom(); val pan = ev.calculatePan()
                                if (!pan.x.isFinite() || !pan.y.isFinite()) continue
                                top += pan
                                if (!oynadi && (top.getDistance() > viewConfiguration.touchSlop || ev.changes.count { it.pressed } > 1)) { oynadi = true; vm.player.pause() }
                                if (oynadi) {
                                    val bas = ev.changes.filter { it.pressed && it.previousPressed }
                                    if (bas.isNotEmpty()) {
                                        val qx = bas.map { it.previousPosition.x }.average().toFloat() / gwS; val qy = bas.map { it.previousPosition.y }.average().toFloat() / ghS
                                        g = Arka.nesneOynat(g, qx, qy, if (zoom.isFinite() && zoom > 0f) zoom else 1f, pan.x / gwS, pan.y / ghS); arkaSur = g
                                    }
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (ev.changes.any { it.pressed })
                            if (oynadi) vm.arkaDegis(kA.id) { it.copy(nX = g.nX, nY = g.nY, nOlcek = g.nOlcek, x = g.x, y = g.y) }
                            arkaSur = null
                        } else if (tut && yr != null && a0 != null) {
                            vm.ekranYazi.value = "ana"; vm.arkaSekme.value = "arka"
                            var g = a0.copy(x = yr.tabanX, y = yr.tabanY); var top = Offset.Zero; var oynadi = false
                            do {
                                val ev = awaitPointerEvent(); val zoom = ev.calculateZoom(); val pan = ev.calculatePan()
                                if (!pan.x.isFinite() || !pan.y.isFinite()) continue
                                top += pan
                                if (!oynadi && (top.getDistance() > viewConfiguration.touchSlop || ev.changes.count { it.pressed } > 1)) { oynadi = true; vm.player.pause() }
                                if (oynadi) {
                                    g = g.copy(x = (g.x + pan.x / gwS / yr.olcek).coerceIn(0f, 1f), y = (g.y + pan.y / ghS / yr.olcek).coerceIn(0.02f, 1f),
                                        boyut = if (zoom.isFinite() && zoom > 0f) (g.boyut * zoom).coerceIn(0.3f, 1.6f) else g.boyut)
                                    arkaSur = g; ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (ev.changes.any { it.pressed })
                            if (oynadi) vm.arkaDegis(kA.id) { it.copy(x = g.x, y = g.y, boyut = g.boyut) }
                            arkaSur = null
                        } else {
                            kayBas(); var oynadi = false
                            while (true) {
                                val e = awaitPointerEvent(); val ch = e.changes.firstOrNull { it.id == ilk.id } ?: break
                                if (!ch.pressed) break
                                val d = ch.positionChange(); if (d != Offset.Zero) { oynadi = true; ch.consume(); kay(d) }
                            }
                            if (oynadi) kayBit() else { surKay = null; vm.ekranYazi.value = null }      // 5.81: boş yere dokun = düğmeleri gizle
                        }
                    }
                })
            } else if (takipSecim && k != null) {
                // 5.85 KÖK NEDEN ("resim ekleyince hepsi soluk oluyor"): nokta beklenirken bütün kare %20 turkuaza boyanıyordu; dokunulmadan oynatılınca / tam ekrana
                // geçilince boya kalıyor, bu sırada resim de taşınamıyordu. Artık görüntü hiç boyanmaz: ince çerçeve + videonun altında ipucu; resim bu kipte de taşınır.
                val resimIcin by vm.takipResimId.collectAsState(); val kbG by rememberUpdatedState(kbAn ?: Yuz.an(k, RW, RH, 0f)); val kS by rememberUpdatedState(k)
                fun nokta(o: Offset) { Geometri.kaynaga(kS, o.x / olcek, o.y / olcek, RW, RH, kbG)?.let { vm.takipNoktaSec(sira, it.first, it.second) } }
                if (resimIcin != null) NesneDokunma(vm, p, konum, olcek, RW, RH, nesBoyut, { nesGecici }, { nesGecici = it }, Modifier.border(2.dp, Renk.vurguV), ekranN, geriYaz, nokta = ::nokta)
                else Box(Modifier.fillMaxSize().border(2.dp, Renk.vurguV).pointerInput(k.id) { detectTapGestures { o -> nokta(o) } })
                OnizlemeIpucu("takip", if (resimIcin != null) "Resmin yapışacağı yere dokun · resmi tutup istediğin yere taşıyabilirsin" else "Takip edilecek yere dokun")   // 5.11: videonun altında
            } else if (takipPanel && takipSekme != "resim" && k != null && k.takip != null && !k.foto) {
                // 4.95: takip yazısı paneli açıkken yazıyı parmakla tut ve taşı; bırakınca o konumda noktayı izlemeye devam eder.
                // Yazının dışında sürükle = klibi kadrajda kaydır (öbür ekranlardaki gibi).
                val payT = with(yog) { 24.dp.toPx() }
                val kG by rememberUpdatedState(k)
                Box(Modifier.fillMaxSize().pointerInput(k.id, olcek) {
                    awaitEachGesture {
                        val ilk = awaitFirstDown(requireUnconsumed = false)
                        val bx = ilk.position.x / olcek; val by = ilk.position.y / olcek
                        val kt = takipKutu.copyOf(); val pay = payT / olcek
                        val tut = !kt[0].isNaN() && bx >= kt[0] - pay && bx <= kt[2] + pay && by >= kt[1] - pay && by <= kt[3] + pay
                        if (tut) {
                            ilk.consume(); vm.player.pause(); vm.ekranYazi.value = "takip"
                            val tk = kG.takip ?: return@awaitEachGesture
                            // başlangıç: elle ise kayıtlı kaydırma; değilse yazının o anki merkezi (nokta dahil kutunun ortası)
                            var o = if (tk.yer == "elle") Offset(tk.ofsX, tk.ofsY)
                                    else Offset(((kt[0] + kt[2]) / 2f - kt[4]) / RW, ((kt[1] + kt[3]) / 2f - kt[5]) / RH)
                            takipOfs = o
                            while (true) {
                                val e = awaitPointerEvent(); val ch = e.changes.firstOrNull { it.id == ilk.id } ?: break
                                if (!ch.pressed) break
                                val d = ch.positionChange(); ch.consume()
                                o = Offset((o.x + d.x / olcek / RW).coerceIn(-1f, 1f), (o.y + d.y / olcek / RH).coerceIn(-1f, 1f))
                                takipOfs = o
                            }
                            val son = takipOfs; takipOfs = null
                            if (son != null) { vm.takipDegis { it.copy(yer = "elle", ofsX = son.x, ofsY = son.y) }; vm.mesaj.value = "Yazı burada noktayı izleyecek" }
                        } else {
                            kayBas(); var oynadi = false
                            while (true) {
                                val e = awaitPointerEvent(); val ch = e.changes.firstOrNull { it.id == ilk.id } ?: break
                                if (!ch.pressed) break
                                val d = ch.positionChange(); if (d != Offset.Zero) { oynadi = true; ch.consume(); kay(d) }
                            }
                            if (oynadi) kayBit() else surKay = null
                        }
                    }
                })
            } else if (nesnePaneli && katmanPaneli && seciliNesne != null) {
                // 3.45: Katman bölümünde kesilen nesne seçiliyse sürükle = nesneyi taşı · 3.72: iki parmak = büyüt/küçült
                NesneDokunma(vm, p, konum, olcek, RW, RH, nesBoyut, { nesGecici }, { nesGecici = it }, Modifier, ekranN, geriYaz, ::kayBas, ::kay, ::kayBit)   // 3.72: klip kaydırma eklenmez (alttaki bulanık arka plan nesneyle birlikte kayıyordu)
            } else if (katmanPaneli) {
                val pG by rememberUpdatedState(p); val konumG by rememberUpdatedState(konum)
                val payPx = with(yog) { 28.dp.toPx() } / olcek     // 3.45: dokunma alanı katmanın çevresinde genişletilir (küçük yazı kolay tutulur)
                fun isabet(t: Offset): KatmanOge? {
                    val px = t.x / olcek; val py = t.y / olcek
                    return KatmanCizim.gorunenler(pG, konumG).firstOrNull { o ->
                        val (bw, bh) = katBoyut[o.id] ?: return@firstOrNull false
                        val sc = KatmanCizim.an(o, konumG).olcek.let { if (it.isFinite()) it else 1f }
                        katmanIsabet(o, (bw * sc + payPx * 2).toInt(), (bh * sc + payPx * 2).toInt(), px, py, RW, RH)
                    }
                }
                Box(Modifier.fillMaxSize()
                    // 3.45: tek hareket — katmanın üstüne bas ve hemen sürükle (önce seçmek gerekmez); iki parmak = büyüt/döndür;
                    // kısa dokunuş = seç (yazıysa düzenle); boş yere dokun = seçimi kaldır; boş yerde sürükle = klibi kadrajda kaydır
                    .pointerInput(olcek) {
                        awaitEachGesture {
                            val ilk = awaitFirstDown(requireUnconsumed = false)
                            val hedef = isabet(ilk.position)
                            var tasindi = false; var topPan = Offset.Zero
                            if (hedef != null && !hedef.kilitli) {
                                do {
                                    val ev = awaitPointerEvent()
                                    val zoom = ev.calculateZoom(); val pan = ev.calculatePan(); val rot = ev.calculateRotation()
                                    if (!tasindi) {
                                        topPan += pan
                                        if (topPan.getDistance() > viewConfiguration.touchSlop || ev.changes.count { it.pressed } > 1) { tasindi = true; vm.seciliKatman.value = hedef.id }
                                    }
                                    if (tasindi && zoom.isFinite() && rot.isFinite() && pan.x.isFinite() && pan.y.isFinite() && zoom > 0f) {
                                        val g = katGecici?.takeIf { it.id == hedef.id } ?: KatmanGecici(hedef.id, hedef.x, hedef.y, 1f, 0f)
                                        katGecici = g.copy(
                                            x = (g.x + pan.x / (olcek * RW)).coerceIn(0f, 1f), y = (g.y + pan.y / (olcek * RH)).coerceIn(0f, 1f),
                                            carpan = (g.carpan * zoom).coerceIn(0.1f, 8f), aci = g.aci + rot,
                                        )
                                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } while (ev.changes.any { it.pressed })
                            } else {
                                // boşta: yalnız dokunuşu izle (sürükleme klipSurukle'ye kalır)
                                do {
                                    val ev = awaitPointerEvent()
                                    val c = ev.changes.firstOrNull() ?: break
                                    topPan += c.position - c.previousPosition
                                    if (topPan.getDistance() > viewConfiguration.touchSlop) tasindi = true
                                } while (ev.changes.any { it.pressed })
                            }
                            if (!tasindi) {
                                if (hedef != null) vm.seciliKatman.value = hedef.id   // 3.75: yalnız seçer (klavye açılmaz) — yazı kartı açılır, stile dokun = stil değişir
                                else {
                                    // 5.00 KÖK NEDEN ("oynayan videonun üzerine dokununca dursun"): Katman bölümünde boş yere dokunmak yalnız seçimi
                                    // kaldırıyordu; diğer bölümlerdeki dur/oynat (3.68) burada yoktu. Kural: oynarken dokun = dur (seçim de kalkar);
                                    // dururken seçili katman varsa ilk dokunuş yalnız seçimi kaldırır (düzenlerken video kendiliğinden başlamaz),
                                    // seçim yoksa dokun = oynat. Sürükleme (kadraj kaydırma) ve katmana dokunma eskisi gibi.
                                    val secVardi = vm.seciliKatman.value != null
                                    vm.seciliKatman.value = null
                                    if (vm.oynuyor.value || !secVardi) vm.oynatDurdur()
                                }
                            }
                        }
                    }
                    .then(klipSurukle))
            } else if (logoPaneli && logoY != null) {
                val ly = logoY
                var logoKay by remember { mutableStateOf(false) }   // 4.54: logodan başlamayan sürükleme = görüntüyü kaydır
                Box(Modifier.fillMaxSize().pointerInput(ly, olcek) {
                    detectDragGestures(
                        onDragStart = { bas ->
                            val (x0, y0) = ly.solUst(RW, RH); val pay = 24f * density
                            val ust = bas.x >= x0 * olcek - pay && bas.x <= (x0 + ly.bmp.width) * olcek + pay && bas.y >= y0 * olcek - pay && bas.y <= (y0 + ly.bmp.height) * olcek + pay
                            if (ust) logoSurukle = (x0 + ly.bmp.width / 2f) / RW to (y0 + ly.bmp.height / 2f) / RH else { logoKay = true; kayBas() }
                        },
                        onDragEnd = {
                            if (logoKay) { logoKay = false; kayBit() }
                            logoSurukle?.let { (x, y) -> vm.logoDegis { it.copy(x = x, y = y) } }
                            logoSurukle = null
                        },
                        onDragCancel = { logoSurukle = null; if (logoKay) { logoKay = false; kayBit() } },
                    ) { ch, d ->
                        ch.consume()
                        if (logoKay) { kay(d); return@detectDragGestures }
                        val (x, y) = logoSurukle ?: return@detectDragGestures
                        val yx = ly.bmp.width / 2f / RW; val yy = ly.bmp.height / 2f / RH
                        logoSurukle = (x + d.x / (olcek * RW)).coerceIn(yx, 1f - yx) to (y + d.y / (olcek * RH)).coerceIn(yy, 1f - yy)
                    }
                })
            } else if (nesnePaneli && (seciliNesne != null || p.nesneler.isNotEmpty())) {   // 4.08: nesne varken arka plan hiç kaymaz
                // 3.72: Düzenle › Nesne: nesneye dokun = seç · sürükle = taşı · iki parmak = büyüt/küçült (Kareden Videoya'daki gibi);
                // boş yere dokun = seçimi kaldır; arka plan sabit kalır
                NesneDokunma(vm, p, konum, olcek, RW, RH, nesBoyut, { nesGecici }, { nesGecici = it }, Modifier, ekranN, geriYaz, ::kayBas, ::kay, ::kayBit)   // 3.72: klip kaydırma eklenmez (alttaki bulanık arka plan nesneyle birlikte kayıyordu)
            } else if (sablonSayfa != null && sablonGorunur(p, sablonSayfa, konum)) {
                // 3.72: Görünüm › Şablon: ekrandaki giriş/abone/kapanış yazısına dokun = ekranda düzenle (önizlemenin altında);
                // girişte iki parmak = yazı boyutu. Değişiklik anında önizlemeye yansır.
                var birikim by remember { mutableFloatStateOf(1f) }
                Box(Modifier.fillMaxSize()
                    .then(if (sablonSayfa != "ozet") Modifier.pointerInput(sablonSayfa) { detectTapGestures(onTap = { vm.ekranDuzen.value = sablonSayfa }) } else Modifier)
                    .then(Modifier.pointerInput(olcek, sablonSayfa) {
                        // 4.40: tek parmak sürükle = başlığı taşı (bırakınca kaydedilir) · iki parmak = boyut
                        // 4.43: aynısı abone, özet ve kapanış yazılarında da (sablonKaydir / sablonBoyut)
                        awaitEachGesture {
                            val ilkS = awaitFirstDown(requireUnconsumed = false)
                            var top = Offset.Zero
                            // 4.54: girişte başlığın dışından başlayan tek parmak = görüntüyü kaydır (diğer şablonlarda yazı her yerden taşınır)
                            val pay = 20f * density
                            val disarida = sablonSayfa == "giris" && girisKutular.isNotEmpty() && girisKutular.none { r -> ilkS.position.x >= r.left - pay && ilkS.position.x <= r.right + pay && ilkS.position.y >= r.top - pay && ilkS.position.y <= r.bottom + pay }
                            if (disarida) {
                                var basladi = false
                                do {
                                    val ev = awaitPointerEvent()
                                    if (ev.changes.count { it.pressed } > 1) break
                                    val pan = ev.calculatePan(); if (!pan.x.isFinite() || !pan.y.isFinite()) continue
                                    top += pan
                                    if (!basladi && top.getDistance() > viewConfiguration.touchSlop) { basladi = true; kayBas(); kay(top) }
                                    else if (basladi) { kay(pan); ev.changes.forEach { if (it.positionChanged()) it.consume() } }
                                } while (ev.changes.any { it.pressed })
                                if (basladi) kayBit()
                                return@awaitEachGesture
                            }
                            do {
                                val ev = awaitPointerEvent()
                                val zoom = ev.calculateZoom(); val pan = ev.calculatePan()
                                if (zoom.isFinite() && zoom > 0f && zoom != 1f) {
                                    birikim *= zoom
                                    if (kotlin.math.abs(birikim - 1f) > 0.04f) { val c = birikim; birikim = 1f; sablonBoyut(vm, sablonSayfa, c) }
                                }
                                if (pan.x.isFinite() && pan.y.isFinite()) {
                                    top += pan
                                    if (top.getDistance() > viewConfiguration.touchSlop) girisSur += Offset(pan.x / (olcek * RW), pan.y / (olcek * RH))
                                }
                            } while (ev.changes.any { it.pressed })
                            if (girisSur != Offset.Zero) { val s = girisSur; girisSur = Offset.Zero; sablonKaydir(vm, sablonSayfa, s) }
                        }
                    }).then(if (false) Modifier.pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom.isFinite() && zoom > 0f) {
                                birikim *= zoom
                                if (kotlin.math.abs(birikim - 1f) > 0.04f) { val c = birikim; birikim = 1f; vm.girisDegis { g -> g.copy(olcek = (g.olcek * c).coerceIn(0.6f, 1.6f)) } }
                            }
                        }
                    } else Modifier))
                val duzenAcik by vm.ekranDuzen.collectAsState()
                OnizlemeIpucu("sablon", if (duzenAcik == null) when (sablonSayfa) { "ozet" -> "Sürükle = taşı · iki parmak = boyut"; "kapanis" -> "Yazıya dokun = düzenle · sürükle = taşı (bırakınca yerleşir) · iki parmak = boyut"; else -> "Yazıya dokun = düzenle · sürükle = taşı · iki parmak = boyut" } else null)   // 5.11
            } else if (k != null && sira < p.klipler.size) {
                // izlerken de: parmakla sürükle = fotoğrafı/videoyu kadraj içinde kaydır (yalnız taşan kısım kadar); çift dokun = ortala
                val gw = constraints.maxWidth.toFloat(); val gh = constraints.maxHeight.toFloat()
                val kSon by rememberUpdatedState(k); val konG by rememberUpdatedState(konum); val ekranG by rememberUpdatedState(ekranN); val izG by rememberUpdatedState<(Nesne) -> Long>({ q -> izMs(q) })
                // 3.35: Hareket paneli açıkken dokun = yaklaşmanın odak noktası (dokunulan yer kaynak kareye çevrilir)
                if (hareketPaneli && (kSon.kenBurns && kSon.hareket in setOf("otomatik", "yakin", "uzak") || !kSon.kenBurns)) {
                    val an0 = Yuz.an(kSon, RW, RH, kbF, sira)
                    val (ox0, oy0) = Yuz.odakNokta(kSon)
                    val (mx, my) = Geometri.ciktiya(kSon, ox0, oy0, RW, RH, an0)
                    val elle = kSon.odakSecX >= 0f
                    Box(Modifier.offset { IntOffset((mx * olcek).roundToInt() - with(yog) { 14.dp.roundToPx() }, (my * olcek).roundToInt() - with(yog) { 14.dp.roundToPx() }) }
                        .size(28.dp).border(2.dp, if (elle) Color(TON[3]) else Color.White.copy(alpha = 0.75f), CircleShape))
                }
                Box(Modifier.fillMaxSize()
                    .pointerInput(k.id, hareketPaneli, olcek) { detectTapGestures(
                        onTap = { o ->
                            if (!hareketPaneli) {
                                // 3.72: duraklatılmışken ekrandaki giriş başlığına dokun = ekranda düzenleme (her bölümde)
                                val pay = 16f * density
                                if (!vm.oynuyor.value && girisKutular.any { r -> o.x >= r.left - pay && o.x <= r.right + pay && o.y >= r.top - pay && o.y <= r.bottom + pay }) {
                                    vm.ekranDuzen.value = "giris"; return@detectTapGestures
                                }
                                // 5.81: arkadaki / etrafındaki / takip yazısına dokun = kendi sayfası açılır, yazı seçili gelir (ekrandaki düğmeleriyle)
                                if (!vm.oynuyor.value) {
                                    etKutular.lastOrNull { it.second.contains(o) }?.let { x -> vm.arkaSekme.value = "etraf"; vm.etrafSecili.value = x.first; vm.gitIstek.value = Triple("metin", "arkada", null); return@detectTapGestures }
                                    if (!takipKutu[0].isNaN() && o.x / olcek in takipKutu[0]..takipKutu[2] && o.y / olcek in takipKutu[1]..takipKutu[3]) { vm.takipSekme.value = "yazi"; vm.gitIstek.value = Triple("metin", "takip", null); return@detectTapGestures }
                                    vm.proje.value.nesneler.lastOrNull { n -> !n.gizli && !n.hareketli && (n.takipli || !n.bagli) && konG in n.basMs..n.sonMs && (!n.takipli || IzHesap.gorunurluk(n.iz, izG(n)) > 0.01f) && nesBoyut[n.id]?.let { (bw, bh) -> val e = ekranG(n); abs(o.x / olcek - e.x * RW) <= bw / 2f && abs(o.y / olcek - e.y * RH) <= bh / 2f } == true }?.let { n ->
                                        vm.seciliNesne.value = n.id; if (kSon.foto) vm.gitIstek.value = Triple("nesne", "kesilen", null) else { vm.takipSekme.value = "resim"; vm.gitIstek.value = Triple("metin", "takip", null) }; return@detectTapGestures }
                                    arkaYer[0]?.let { y -> if (kSon.arkada?.metin?.isNotBlank() == true && abs(o.x / gw - y.cx) <= y.hw && abs(o.y / gh - y.cy) <= y.hh) { vm.arkaSekme.value = "arka"; vm.gitIstek.value = Triple("metin", "arkada", null); return@detectTapGestures } }
                                }
                                // 3.44: ekrandaki katmana (yazı, logo…) dokun = Katman bölümünde o katman seçilir; yazıysa düzenleme açılır
                                val px = o.x / olcek; val py = o.y / olcek; val km = vm.konum.value
                                val bul = KatmanCizim.gorunenler(vm.proje.value, km).firstOrNull { ko ->
                                    val (bw, bh) = katBoyut[ko.id] ?: return@firstOrNull false
                                    val sc = KatmanCizim.an(ko, km).olcek
                                    katmanIsabet(ko, (bw * sc).toInt(), (bh * sc).toInt(), px, py, RW, RH)
                                } ?: run { vm.oynatDurdur(); return@detectTapGestures }   // 3.68: boş yere dokun = dur / oynat
                                vm.seciliKatman.value = bul.id; vm.katmanSayfasi.value++
                                // 3.75: yazıya dokun = seç; düzenleme Katman ekle kartının başında (klavye ✎ ile açılır)
                                return@detectTapGestures
                            }
                            val ks = kSon
                            val kn = Geometri.kaynaga(ks, o.x / olcek, o.y / olcek, RW, RH, Yuz.an(ks, RW, RH, kbF, sira)) ?: return@detectTapGestures
                            vm.hepsine({ c -> if (c.id != ks.id) c else c.copy(odakSecX = kn.first, odakSecY = kn.second, kenBurns = true,
                                hareket = if (c.kenBurns && c.hareket in setOf("otomatik", "yakin", "uzak")) c.hareket else "yakin") })
                            // 4.82: seçimde mesaj yok — halka noktanın kendisi geri bildirimdir
                        },
                        // 4.82 KÖK NEDEN ("mesaj kaybolana kadar diğer noktayı seçemiyorum"): Hareket panelinde çift dokunma da tanımlıydı →
                        // her dokunuştan sonra ikinci dokunuş bekleniyordu; hızlı ikinci seçim "çift dokunma" sayılıp kadrajı ortalıyor ve
                        // mesaj basıyordu. Hareket panelinde çift dokunma yok (Ortala düğmesi panelde); diğer bölümlerde eskisi gibi.
                        onDoubleTap = if (hareketPaneli) null else ({ _ -> vm.klipGuncelle { it.copy(kayX = 0f, kayY = 0f) } })) }
                    .then(klipSurukle))
            }

            // 3.66: seçili katmanın tutamaçları (InShot gibi): ✕ sil · ✎ düzenle (yazı) · ⤡ tek parmakla büyüt/döndür · ⧉ çoğalt;
            // önizlemenin kenarında hızlı düğmeler (küçült, büyüt, ortala, düzelt, öne al, kilitle). Değişiklik katGecici'den kaydedilir.
            if (katmanPaneli && !takipSecim && !arkaSecim && (arkaFirca == null || !arkaPanel)) {
                val so = p.katmanlar.firstOrNull { it.id == seciliK && it.gorsel && !it.gizli }
                val boy = so?.let { katBoyut[it.id] }
                if (so != null && boy != null && konum >= so.basMs && konum <= so.sonMs) {
                    val g = katGecici?.takeIf { it.id == so.id }
                    val anO = KatmanCizim.an(so, konum).olcek.let { if (it.isFinite() && it > 0f) it else 1f }
                    val sk = anO * (g?.carpan ?: 1f)
                    val cx = (g?.x ?: so.x) * RW * olcek; val cy = (g?.y ?: so.y) * RH * olcek
                    val pay = with(yog) { 6.dp.toPx() }
                    val hw = boy.first * olcek * sk / 2f + pay; val hh = boy.second * olcek * sk / 2f + pay
                    val rad = Math.toRadians((so.aci + (g?.aci ?: 0f)).toDouble())
                    val cs = kotlin.math.cos(rad).toFloat(); val sn = kotlin.math.sin(rad).toFloat()
                    fun kose(sx: Float, sy: Float): Offset { val dx = sx * hw; val dy = sy * hh; return Offset(cx + dx * cs - dy * sn, cy + dx * sn + dy * cs) }
                    val gwT = constraints.maxWidth.toFloat(); val ghT = constraints.maxHeight.toFloat()
                    val rT = with(yog) { 15.dp.toPx() }
                    val koseV by rememberUpdatedState(kose(1f, 1f) - Offset(cx, cy))
                    val soG by rememberUpdatedState(so)
                    if (!so.kilitli) {
                        KatmanTutamac(kose(-1f, -1f), rT, gwT, ghT, "kapat", Renk.kirmizi, Color.White, Modifier.clickable {
                            vm.katmanSil(so.id); vm.mesaj.value = "Silindi · geri al ile geri gelir" })
                        if (so.tur == "metin") KatmanTutamac(kose(1f, -1f), rT, gwT, ghT, "degistir", Color.White, Color.Black, Modifier.clickable { vm.katmanDuzenle.value = so.id })
                        KatmanTutamac(kose(-1f, 1f), rT, gwT, ghT, "cogalt", Color.White, Color.Black, Modifier.clickable {
                            vm.katmanCogalt(so.id); vm.mesaj.value = "Çoğaltıldı (hemen ardından başlar)" })
                        KatmanTutamac(kose(1f, 1f), rT, gwT, ghT, "kadraj", Color.White, Color.Black, Modifier.pointerInput(so.id) {
                            var v0 = Offset(1f, 1f); var v = Offset(1f, 1f)
                            var taban = KatmanGecici(so.id, so.x, so.y, 1f, 0f)
                            detectDragGestures(onDragStart = {
                                v0 = koseV; v = v0
                                val s0 = soG
                                taban = katGecici?.takeIf { it.id == s0.id } ?: KatmanGecici(s0.id, s0.x, s0.y, 1f, 0f)
                            }) { ch, d ->
                                ch.consume()
                                val s0 = soG
                                if (katGecici?.id != s0.id) { taban = KatmanGecici(s0.id, s0.x, s0.y, 1f, 0f); v0 = v }   // ara kayıttan sonra yeniden çapala
                                v += d
                                val l0 = v0.getDistance().coerceAtLeast(1f)
                                val oran = v.getDistance() / l0
                                val aci = Math.toDegrees((kotlin.math.atan2(v.y, v.x) - kotlin.math.atan2(v0.y, v0.x)).toDouble()).toFloat()
                                if (oran.isFinite() && aci.isFinite())
                                    katGecici = taban.copy(carpan = (taban.carpan * oran).coerceIn(0.1f, 8f), aci = taban.aci + aci)
                            }
                        })
                    }
                    // hızlı düğmeler yazının üstünü örtmesin: yazı üst bölgedeyse altta (oynatıcı şeridinin üstünde) dursun
                    // 4.18: gizle/göster ve yer seçimi (Otomatik · Üstte · Altta · Solda dikey · Sağda dikey); seçim hatırlanır
                    val ctxH = LocalContext.current
                    val ustte = cy > ghT * 0.35f
                    val yer = Duzen.hizliYer
                    if (Duzen.hizliGizli) {
                        Box(Modifier.align(Alignment.TopStart).padding(6.dp).size(30.dp).clip(CircleShape).background(Color(0xCC000000))
                            .clickable { Duzen.hizliGizli = false; Duzen.hizliKaydet(ctxH) }, contentAlignment = Alignment.Center) { Simge("goz", Color.White, 16.dp) }
                    } else {
                        val dikey = yer == "sol" || yer == "sag"
                        val hiza = when (yer) { "ust" -> Alignment.TopCenter; "alt" -> Alignment.BottomCenter; "sol" -> Alignment.CenterStart; "sag" -> Alignment.CenterEnd
                            else -> if (ustte) Alignment.TopCenter else Alignment.BottomCenter }
                        val altPay = if (hiza == Alignment.BottomCenter) 48.dp else 6.dp
                        val kap = Modifier.align(hiza).padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = altPay).clip(RoundedCornerShape(16.dp)).background(Color(0xCC000000))
                        @Composable fun Dugmeler() {
                            val (mn, mx) = if (so.tur == "metin") 0.02f to 0.3f else 0.03f to 1.5f
                            if (so.kilitli) HizliTus("Kilidi aç", "kapat") { vm.katmanDegis(so.id) { it.copy(kilitli = false) } }
                            else {
                                HizliTus("Küçült", "eksi") { vm.katmanDegis(so.id) { it.copy(olcek = (it.olcek * 0.9f).coerceIn(mn, mx)) } }
                                HizliTus("Büyüt", "ekle") { vm.katmanDegis(so.id) { it.copy(olcek = (it.olcek * 1.1f).coerceIn(mn, mx)) } }
                                HizliTus("Ortala", "h_odak") { vm.katmanDegis(so.id) { it.copy(x = 0.5f) } }
                                HizliTus("Düzelt", "yinele") { vm.katmanDegis(so.id) { it.copy(aci = 0f) } }
                                val i = p.katmanlar.indexOfFirst { it.id == so.id }
                                if (i in 0 until p.katmanlar.lastIndex) HizliTus("Öne al", "katman") { vm.katmanTasi(i, p.katmanlar.lastIndex) }
                                HizliTus("Kilitle", "kapat") { vm.katmanDegis(so.id) { it.copy(kilitli = true) }; vm.mesaj.value = "Kilitlendi (taşınmaz)" }
                            }
                            val sira = listOf("oto", "ust", "alt", "sol", "sag")
                            val sonraki = sira[(sira.indexOf(yer).coerceAtLeast(0) + 1) % sira.size]
                            HizliTus(when (sonraki) { "ust" -> "Üste"; "alt" -> "Alta"; "sol" -> "Sola"; "sag" -> "Sağa"; else -> "Otomatik" },
                                when (sonraki) { "ust" -> "h_yukari"; "alt" -> "h_asagi"; "sol" -> "h_sol"; "sag" -> "h_sag"; else -> "sihir" }) { Duzen.hizliYer = sonraki; Duzen.hizliKaydet(ctxH) }
                            HizliTus("Gizle", "gozkapali") { Duzen.hizliGizli = true; Duzen.hizliKaydet(ctxH) }
                        }
                        if (dikey) Column(kap.verticalScroll(rememberScrollState()).padding(vertical = 4.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) { Dugmeler() }
                        else Row(kap.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) { Dugmeler() }
                    }
                }
            }
            EkranYaziDiyalog(vm)
            // 5.81: seçili arkadaki / etrafındaki / takip yazısının çevresinde düğmeler (yazı katmanlarıyla aynı biçim):
            // ✕ sil · ✎ düzenle · ⧉ çoğalt · ⤡ büyüt · ✥ taşı · üstte sabit / nesneyle git
            val ekY by vm.ekranYazi.collectAsState()
            if (k != null && ekY != null && !oynuyorAkis && !takipSecim && !arkaSecim && arkaFirca != k.id) {
                val gwD = constraints.maxWidth.toFloat(); val ghD = constraints.maxHeight.toFloat()
                val eid = ekY?.takeIf { KlipEk.etrafMi(it) }?.removePrefix(KlipEk.ETRAF)
                if (arkaPanel && eid != null) etKutular.firstOrNull { it.first == eid }?.let { (_, kutu, e) ->
                    var g by remember(eid) { mutableStateOf<EtrafYazi?>(null) }
                    YaziDugmeleri(kutu, gwD, ghD, eid,
                        sil = { vm.ekranYazi.value = null; vm.etrafSil(k.id, eid) }, duzenle = { vm.ekranDuzenYazi.value = ekY to k.id }, cogalt = { vm.etrafCogalt(k.id, eid) },
                        bas = { g = etBas(eid) }, hareket = { d, z -> g?.let { x -> val y = etKay(x, d.x, d.y, z); g = y; etSur = y } }, bit = { g?.let { etBit(it) }; g = null },
                        sabit = e.sabit, sabitDegis = {
                            if (e.sabit) { val yerel = (konum - vm.baslangic(sira)).coerceAtLeast(0); vm.etrafDegis(k.id, eid) { it.copy(sabit = false, anMs = if (k.foto) yerel else k.basMs + yerel) }; vm.mesaj.value = "Yazı artık nesneyle birlikte gider" }
                            else { etBas(eid)?.let { etBit(it.copy(sabit = true)) }; vm.mesaj.value = "Yazı burada sabit kalır" } })
                } else if (arkaPanel && ekY == "ana" && k.arkada?.metin?.isNotBlank() == true) arkaYer[0]?.let { y -> val a = k.arkada
                    var g by remember(k.id) { mutableStateOf<Arkada?>(null) }
                    YaziDugmeleri(androidx.compose.ui.geometry.Rect((y.cx - y.hw) * gwD, (y.cy - y.hh) * ghD, (y.cx + y.hw) * gwD, (y.cy + y.hh) * ghD), gwD, ghD, "ana" + k.id,
                        sil = { vm.ekranYazi.value = null; vm.arkaDegis(k.id) { it.copy(metin = "") }; vm.yaziSurum.value++; vm.mesaj.value = "Yazı silindi · geri al ile döner" }, duzenle = { vm.ekranDuzenYazi.value = "ana" to k.id }, cogalt = null,
                        bas = { vm.player.pause(); arkaYer[0]?.let { yr -> g = a.copy(x = yr.tabanX, y = yr.tabanY) } },
                        hareket = { d, z -> val yr = arkaYer[0]; val x = g; if (yr != null && x != null) { val n = x.copy(x = (x.x + d.x / gwD / yr.olcek).coerceIn(0f, 1f), y = (x.y + d.y / ghD / yr.olcek).coerceIn(0.02f, 1f), boyut = (x.boyut * z).coerceIn(0.3f, 1.6f)); g = n; arkaSur = n } },
                        bit = { g?.let { x -> vm.arkaDegis(k.id) { it.copy(x = x.x, y = x.y, boyut = x.boyut) } }; g = null; arkaSur = null },
                        sabit = !a.takip, sabitDegis = { vm.arkaDegis(k.id) { it.copy(takip = !a.takip) }; vm.mesaj.value = if (a.takip) "Yazı burada sabit kalır" else "Yazı artık nesneyle birlikte gider" })
                } else if (takipPanel && takipSekme != "resim" && ekY == "takip" && k.takip != null && !takipKutu[0].isNaN()) { val t = k.takip
                    YaziDugmeleri(androidx.compose.ui.geometry.Rect(takipKutu[0] * olcek, takipKutu[1] * olcek, takipKutu[2] * olcek, takipKutu[3] * olcek), gwD, ghD, "takip" + k.id,
                        sil = { vm.ekranYazi.value = null; vm.klipGuncelleId(k.id) { it.copy(takip = null) }; vm.mesaj.value = "Takip yazısı kaldırıldı · geri al ile döner" }, duzenle = { vm.ekranDuzenYazi.value = "takip" to k.id }, cogalt = null,
                        bas = { vm.player.pause(); takipBoy = t.boyut; val kt = takipKutu; takipOfs = if (t.yer == "elle") Offset(t.ofsX, t.ofsY) else Offset(((kt[0] + kt[2]) / 2f - kt[4]) / RW, ((kt[1] + kt[3]) / 2f - kt[5]) / RH) },
                        hareket = { d, z -> takipOfs = takipOfs?.let { o -> Offset((o.x + d.x / olcek / RW).coerceIn(-1f, 1f), (o.y + d.y / olcek / RH).coerceIn(-1f, 1f)) }; takipBoy = ((takipBoy ?: t.boyut) * z).coerceIn(0.03f, 0.1f) },
                        bit = { val o = takipOfs; val b = takipBoy; takipOfs = null; takipBoy = null; if (o != null) vm.takipDegis { it.copy(yer = "elle", ofsX = o.x, ofsY = o.y, boyut = b ?: it.boyut) } }, sabit = null, sabitDegis = {})
                }
            }
            // 5.85: seçili resmin çevresinde de yazıdaki düğmeler: ✕ sil · ◎ noktaya yapıştır / bırak · ⧉ çoğalt · ⤡ büyüt · ✥ taşı
            val nesS = if (nesnePaneli && !oynuyorAkis && !arkaSecim) p.nesneler.firstOrNull { it.id == seciliNesne && !it.gizli && konum in it.basMs..it.sonMs } else null
            if (nesS != null && (!nesS.takipli || IzHesap.gorunurluk(nesS.iz, izMs(nesS)) > 0.01f)) nesBoyut[nesS.id]?.let { (bw, bh) ->
                val e = ekranN(nesS); val g = nesGecici?.takeIf { it.id == nesS.id }; val c = g?.carpan ?: 1f; val mx = (e.x + (g?.dx ?: 0f)) * RW * olcek; val my = (e.y + (g?.dy ?: 0f)) * RH * olcek
                val izleniyor by vm.resimIlerleme.collectAsState(); val videoda = !nesS.hareketli && (nesS.takipli || k?.foto == false)
                YaziDugmeleri(androidx.compose.ui.geometry.Rect(mx - bw * olcek * c / 2f, my - bh * olcek * c / 2f, mx + bw * olcek * c / 2f, my + bh * olcek * c / 2f), constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), "nesne" + nesS.id,
                    sil = { vm.secimKapat(); vm.nesneSil(nesS.id); vm.mesaj.value = "Resim silindi · geri al ile döner" }, duzenle = null, cogalt = { vm.secimKapat(); vm.nesneCogalt(nesS.id) },
                    bas = { vm.player.pause(); nesGecici = NesneGecici(nesS.id, 0f, 0f, 1f) },
                    hareket = { d, z -> nesGecici = (nesGecici?.takeIf { it.id == nesS.id } ?: NesneGecici(nesS.id, 0f, 0f, 1f)).let { it.copy(dx = it.dx + d.x / (olcek * RW), dy = it.dy + d.y / (olcek * RH), carpan = (it.carpan * z).coerceIn(0.1f, 10f)) } },
                    bit = { nesGecici?.takeIf { it.id == nesS.id }?.let { q -> vm.nesneDegis(nesS.id) { n -> val y = ekranN(n); geriYaz(n, (y.x + q.dx).coerceIn(-0.5f, 1.5f), (y.y + q.dy).coerceIn(-0.5f, 1.5f), (y.olcek * q.carpan).coerceIn(0.02f, 3f)) } }; nesGecici = null },
                    sabit = null, sabitDegis = {},
                    nokta = if (!videoda) null else nesS.takipli, noktaDegis = { when { izleniyor?.first == nesS.id -> vm.resimIptal(); nesS.takipli -> { vm.nesneSabitle(nesS.id); vm.mesaj.value = "Takip bırakıldı · resim burada sabit kalır" }; else -> vm.resimNoktaSec(nesS.id) } })
            }
            // 3.74: Düzenle › Klip › Yüzler — duraklatılmışken fotoğrafın tamamı, yüz halkaları ve numaralı duraklar (dokun = ekle, sürükle = taşı)
            if (yuzPaneli && !oynuyorAkis && k != null && k.foto) YuzTuruKatmani(vm, p, k, Modifier.fillMaxSize())
            // 3.83: Düzenle › Klip › Yüz gizle — duraklatılmışken karenin tamamı, bulanık (seçili) ve kesik çizgili (seçilmemiş) ovaller
            if (gizlePaneli && !oynuyorAkis && k != null) YuzGizleKatmani(vm, k, Modifier.fillMaxSize())
            // 4.75: Düzenle › Klip › Kadraj yolu — duraklatılmışken görüntünün tamamı, şu anki kadraj ve numaralı noktalar (dokun = nokta)
            if (yolPaneli && !oynuyorAkis && k != null && sira < p.klipler.size) KadrajYoluKatmani(vm, p, sira, k, Modifier.fillMaxSize())
        }
    }
}

/** 3.72: şablon öğesi o anda ekranda mı (dokununca ekranda düzenleme açılsın). */
/** 4.43: şablon yazısını parmakla taşıma / boyut — giriş, abone, özet, kapanış; değerler kareye oran, sınırlı. */
internal fun sablonKaydir(vm: EditorDurum, tur: String, s: Offset) {
    fun k(v: Float, d: Float) = (v + d).coerceIn(-0.5f, 0.5f)
    when (tur) {
        "giris" -> vm.girisDegis { g -> g.copy(ofsX = k(g.ofsX, s.x), ofsY = k(g.ofsY, s.y)) }
        "abone" -> vm.hatirlaticiDegis { h -> h.copy(ofsX = k(h.ofsX, s.x), ofsY = k(h.ofsY, s.y)) }
        "ozet" -> vm.ozetDegis { o -> o.copy(ofsX = k(o.ofsX, s.x), ofsY = k(o.ofsY, s.y)) }
        "kapanis" -> vm.kapanisDegis(false) { kp -> kp.copy(ofsX = k(kp.ofsX, s.x), ofsY = k(kp.ofsY, s.y)) }
    }
}
internal fun sablonBoyut(vm: EditorDurum, tur: String, c: Float) {
    fun b(v: Float) = (v * c).coerceIn(0.6f, 1.6f)
    when (tur) {
        "giris" -> vm.girisDegis { g -> g.copy(olcek = b(g.olcek)) }
        "abone" -> vm.hatirlaticiDegis { h -> h.copy(olcek = b(h.olcek)) }
        "ozet" -> vm.ozetDegis { o -> o.copy(olcek = b(o.olcek)) }
        "kapanis" -> vm.kapanisDegis(false) { kp -> kp.copy(olcek = b(kp.olcek)) }
    }
}

internal fun sablonGorunur(p: Proje, tur: String, konum: Long): Boolean = when (tur) {
    "giris" -> p.giris.acik && Zaman.girisAralik(p).let { (a, b) -> konum in a..b }
    "abone" -> p.hatirlatici.acik && Zaman.hatirlaticiAralik(p).let { (a, b) -> konum in a..b }
    "kapanis" -> p.kapanisMs > 0 && konum >= p.klipMs
    "ozet" -> GirisEfekt.ozetAralik(p)?.let { (a, b) -> konum in a..b } == true   // 4.43
    else -> false
}

/** 4.08: seçili nesnenin çerçevesi (ekran pikseli): kesikli dikdörtgen + 4 köşe tutamacı (sürükle = büyüt/küçült) + ortada taşıma simgesi. */
@Composable
private fun NesneCerceve(sol: Float, ust: Float, w: Float, h: Float) {
    val yog = LocalDensity.current
    val tut = with(yog) { 9.dp.toPx() }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val kesik = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 9f), 0f)
        val tl = Offset(sol, ust); val sz = androidx.compose.ui.geometry.Size(w, h)
        drawRect(Color(0x99000000), tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.5f, pathEffect = kesik))
        drawRect(Color.White, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f, pathEffect = kesik))
        listOf(tl, Offset(sol + w, ust), Offset(sol, ust + h), Offset(sol + w, ust + h)).forEach { k ->
            drawCircle(Color(0x66000000), tut + 2.5f, k)
            drawCircle(Color.White, tut, k)
            drawCircle(Renk.vurguV, tut * 0.45f, k)
        }
    }
    val r = with(yog) { 15.dp.toPx() }
    if (w > r * 3 && h > r * 3) Box(Modifier.offset { IntOffset((sol + w / 2f - r).roundToInt(), (ust + h / 2f - r).roundToInt()) }.size(30.dp)
        .clip(CircleShape).background(Color(0x99000000)).border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape), contentAlignment = Alignment.Center) {
        Simge("hareket", Color.White, 16.dp)
    }
}

/** 3.72: kesilen nesnenin parmakla geçici dönüşümü (normalleştirilmiş kayma + büyütme çarpanı). */
internal data class NesneGecici(val id: String, val dx: Float, val dy: Float, val carpan: Float)

/** 3.72: önizlemede kesilen nesne: dokun = seç · sürükle = taşı · iki parmak = büyüt/küçült. Bırakınca tek adımda kaydedilir (geri al çalışır).
 *  Nesneye değmeyen kısa dokunuş seçimi kaldırır. Arka plan (klip) bu modda kaymaz. */
@Composable
private fun NesneDokunma(vm: EditorDurum, p: Proje, konum: Long, olcek: Float, RW: Int, RH: Int, boyut: Map<String, Pair<Int, Int>>,
                         gecici: () -> NesneGecici?, geciciYaz: (NesneGecici?) -> Unit, ek: Modifier,
                         ekranN: (Nesne) -> Nesne = { it }, geriYaz: (Nesne, Float, Float, Float) -> Nesne = { n, x, y, o -> n.copy(x = x, y = y, olcek = o) },
                         kayBas: () -> Unit = {}, kay: (Offset) -> Unit = {}, kayBit: () -> Unit = {},   // 4.54: boş yer = görüntüyü kaydır
                         nokta: ((Offset) -> Unit)? = null) {   // 5.85: takip noktası bekleniyor — boş yere dokun = nokta, resim yine taşınır
    val noktaG by rememberUpdatedState(nokta)
    val pG by rememberUpdatedState(p); val konumG by rememberUpdatedState(konum)
    // 4.12: fotoğrafa yapışık nesnede ekrandaki yer o anki harekete göre hesaplanır; bırakınca fotoğrafın karesine geri yazılır
    val ekranG by rememberUpdatedState(ekranN); val geriG by rememberUpdatedState(geriYaz)
    val yog = LocalDensity.current
    val payPx = with(yog) { 22.dp.toPx() } / olcek
    fun isabet(t: Offset, pay: Float = payPx): String? {
        val px = t.x / olcek; val py = t.y / olcek
        return pG.nesneler.lastOrNull { n ->
            if (konumG < n.basMs || konumG > n.sonMs) return@lastOrNull false
            val (bw, bh) = boyut[n.id] ?: return@lastOrNull false
            val e = ekranG(n)
            kotlin.math.abs(px - e.x * RW) <= bw / 2f + pay && kotlin.math.abs(py - e.y * RH) <= bh / 2f + pay
        }?.id
    }
    Box(Modifier.fillMaxSize().pointerInput(olcek, RW, RH) {
        awaitEachGesture {
            val ilk = awaitFirstDown(requireUnconsumed = false)
            // 4.08: seçili nesnenin köşe tutamacına basıldıysa tek parmakla büyüt/küçült (merkeze uzaklık oranı)
            val secN = vm.seciliNesne.value?.let { id -> pG.nesneler.firstOrNull { it.id == id } }?.takeIf { konumG in it.basMs..it.sonMs }
            val merkez = secN?.let { ekranG(it) }?.let { Offset(it.x * RW * olcek, it.y * RH * olcek) }
            val koseYakin = with(yog) { 28.dp.toPx() }
            val kose = secN != null && merkez != null && boyut[secN.id]?.let { (bw, bh) ->
                val hw = bw * olcek / 2f; val hh = bh * olcek / 2f
                listOf(Offset(-hw, -hh), Offset(hw, -hh), Offset(-hw, hh), Offset(hw, hh)).any { (merkez + it - ilk.position).getDistance() <= koseYakin }
            } == true
            if (kose && secN != null && merkez != null) {
                val d0 = (ilk.position - merkez).getDistance().coerceAtLeast(1f)
                ilk.consume()
                var degisti = false
                do {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.pressed } ?: break
                    val c = ((ch.position - merkez).getDistance() / d0).coerceIn(0.1f, 10f)
                    geciciYaz(NesneGecici(secN.id, 0f, 0f, c)); degisti = true
                    ev.changes.forEach { it.consume() }
                } while (ev.changes.any { it.pressed })
                if (degisti) gecici()?.takeIf { it.id == secN.id }?.let { g -> vm.nesneDegis(secN.id) { n -> val e = ekranG(n); geriG(n, e.x, e.y, (e.olcek * g.carpan).coerceIn(0.02f, 3f)) } }
                geciciYaz(null)
                return@awaitEachGesture
            }
            val vurulan = isabet(ilk.position)
            // 4.54: nesne yalnız kendi üstünden sürüklenir; boş yer = görüntüyü (ve ona yapışık nesneleri) kaydır. Önceki: seçili nesne her yerden (Ayarlar)
            val hedef = vurulan ?: (if (Duzen.nesneHerYerden) vm.seciliNesne.value?.takeIf { id -> pG.nesneler.any { it.id == id } } else null)
            var tasindi = false; var topPan = Offset.Zero; var parmak2 = false; var kaydir = false
            do {
                val ev = awaitPointerEvent()
                val zoom = ev.calculateZoom(); val pan = ev.calculatePan()
                if (ev.changes.count { it.pressed } > 1) parmak2 = true
                if (!tasindi) {
                    topPan += pan
                    // seçili nesne ekranın her yerinden sürüklenir (küçük nesne de rahat tutulur); iki parmak = büyüt/küçült
                    if (hedef != null && (parmak2 || topPan.getDistance() > viewConfiguration.touchSlop)) { tasindi = true; vm.seciliNesne.value = hedef }
                    else if (hedef == null && noktaG == null && !parmak2 && topPan.getDistance() > viewConfiguration.touchSlop) { tasindi = true; kaydir = true; kayBas(); kay(topPan) }
                } else if (kaydir && pan.x.isFinite() && pan.y.isFinite()) { kay(pan); ev.changes.forEach { if (it.positionChanged()) it.consume() } }
                if (tasindi && hedef != null && zoom.isFinite() && zoom > 0f && pan.x.isFinite() && pan.y.isFinite()) {
                    val g = gecici()?.takeIf { it.id == hedef } ?: NesneGecici(hedef, 0f, 0f, 1f)
                    geciciYaz(g.copy(dx = g.dx + pan.x / (olcek * RW), dy = g.dy + pan.y / (olcek * RH), carpan = (g.carpan * zoom).coerceIn(0.1f, 10f)))
                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (ev.changes.any { it.pressed })
            // 4.11 KÖK NEDEN (bırakınca yukarı sıçrama): merkez kareye (0…1) kısıtlanıyordu; uzun nesne aşağı çekilince geri itiliyordu. Artık yarısı dışarı taşabilir.
            if (kaydir) kayBit()
            else if (tasindi && hedef != null) {
                gecici()?.takeIf { it.id == hedef }?.let { g ->
                    vm.nesneDegis(hedef) { n -> val e = ekranG(n); geriG(n, (e.x + g.dx).coerceIn(-0.5f, 1.5f), (e.y + g.dy).coerceIn(-0.5f, 1.5f), (e.olcek * g.carpan).coerceIn(0.02f, 3f)) }
                }
                geciciYaz(null)
            } else if (topPan.getDistance() <= viewConfiguration.touchSlop && !parmak2) {
                val nk = noktaG; val ustunde = isabet(ilk.position, 0f)
                if (nk == null) vm.seciliNesne.value = vurulan
                else if (ustunde == null) nk(ilk.position)
                else { vm.seciliNesne.value = ustunde; vm.mesaj.value = "Resmin arkasındaki yere yapıştırmak için resmi önce kenara taşı" }
            }
        }
    }.then(ek))
}

/** 3.66: önizlemedeki katman tutamacı (yuvarlak simge); merkez önizleme sınırlarının içine çekilir. */
@Composable
private fun KatmanTutamac(m: Offset, r: Float, gw: Float, gh: Float, simge: String, zemin: Color, renk: Color, ek: Modifier) {
    val x = m.x.coerceIn(r, (gw - r).coerceAtLeast(r)); val y = m.y.coerceIn(r, (gh - r).coerceAtLeast(r))
    Box(Modifier.offset { IntOffset((x - r).roundToInt(), (y - r).roundToInt()) }.size(30.dp).clip(CircleShape).background(zemin)
        .border(1.dp, Color(0x55000000), CircleShape).then(ek), contentAlignment = Alignment.Center) { Simge(simge, renk, 16.dp) }
}

/** 5.81: önizlemede seçili yazının çerçevesi ve düğmeleri (KatmanTutamac biçimi). hareket(kayma px, büyütme çarpanı): ✥ taşı ve ⤡ büyüt aynı yolu kullanır. */
@Composable
private fun YaziDugmeleri(kutu: androidx.compose.ui.geometry.Rect, gw: Float, gh: Float, anahtar: String, sil: () -> Unit, duzenle: (() -> Unit)?, cogalt: (() -> Unit)?,
                          bas: () -> Unit, hareket: (Offset, Float) -> Unit, bit: () -> Unit, sabit: Boolean?, sabitDegis: () -> Unit,
                          nokta: Boolean? = null, noktaDegis: () -> Unit = {}) {      // 5.85: nokta = resim noktaya yapışık mı (null: düğme yok)
    val yog = LocalDensity.current; val r = with(yog) { 15.dp.toPx() }; val m = kutu.center
    val hw = maxOf(kutu.width / 2f, r * 3.4f); val hh = maxOf(kutu.height / 2f, r * 1.6f)
    val basG by rememberUpdatedState(bas); val harG by rememberUpdatedState(hareket); val bitG by rememberUpdatedState(bit); val koseG by rememberUpdatedState(Offset(hw, hh))
    Canvas(Modifier.fillMaxSize()) {
        val kesik = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 9f), 0f); val tl = Offset(m.x - hw, m.y - hh); val sz = androidx.compose.ui.geometry.Size(hw * 2, hh * 2); val ks = androidx.compose.ui.geometry.CornerRadius(14f)
        drawRoundRect(Color(0x80000000), tl, sz, ks, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f, pathEffect = kesik))
        drawRoundRect(Color.White, tl, sz, ks, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f, pathEffect = kesik))
    }
    KatmanTutamac(Offset(m.x - hw, m.y - hh), r, gw, gh, "kapat", Renk.kirmizi, Color.White, Modifier.clickable(onClick = sil))
    if (duzenle != null) KatmanTutamac(Offset(m.x + hw, m.y - hh), r, gw, gh, "degistir", Color.White, Color.Black, Modifier.clickable(onClick = duzenle))
    if (nokta != null) KatmanTutamac(Offset(m.x + hw, m.y - hh), r, gw, gh, "takip", if (nokta) Renk.vurguV else Color.White, if (nokta) Color.White else Color.Black, Modifier.clickable(onClick = noktaDegis))
    if (sabit != null) KatmanTutamac(Offset(m.x, m.y - hh), r, gw, gh, if (sabit) "h_sabit" else "takip", if (sabit) Color.White else Renk.vurguV, if (sabit) Color.Black else Color.White, Modifier.clickable(onClick = sabitDegis))
    if (cogalt != null) KatmanTutamac(Offset(m.x - hw, m.y + hh), r, gw, gh, "cogalt", Color.White, Color.Black, Modifier.clickable(onClick = cogalt))
    KatmanTutamac(Offset(m.x, m.y + hh), r, gw, gh, "hareket", Color.White, Color.Black, Modifier.pointerInput(anahtar) {
        detectDragGestures(onDragStart = { basG() }, onDragEnd = { bitG() }, onDragCancel = { bitG() }) { ch, d -> ch.consume(); harG(d, 1f) } })
    KatmanTutamac(Offset(m.x + hw, m.y + hh), r, gw, gh, "kadraj", Color.White, Color.Black, Modifier.pointerInput(anahtar) {
        var v = Offset(1f, 1f); var son = 1f
        detectDragGestures(onDragStart = { v = koseG; son = v.getDistance(); basG() }, onDragEnd = { bitG() }, onDragCancel = { bitG() }) { ch, d ->
            ch.consume(); v += d; val y = v.getDistance().coerceAtLeast(20f); harG(Offset.Zero, y / son); son = y } })
}

/** 3.66: önizlemenin kenarındaki hızlı düğme (simge + küçük yazı). */
@Composable
private fun HizliTus(ad: String, simge: String, tik: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = tik).padding(horizontal = 6.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Simge(simge, Color.White, 16.dp)
        Text(ad, color = Color.White, fontSize = 9.5.sp, maxLines = 1)
    }
}

// ===================================================== ŞABLON =====================================================

/** Varsayılan ayarlar: hangi maddelerin uygulanacağı simgeli seçimlerle (dokun = dahil et / çıkar, seçim hatırlanır), altta tek uygula düğmesi.
 *  Görünüm 3.5 düzeninde: arka plansız, üstte simge, altta küçük yazı, alt menüyle aynı ton ailesi; seçili olan tam renk + nokta. */
@Composable
internal fun VarsayilanSayfa(vm: EditorDurum) {
    val ctx = LocalContext.current
    var sec by remember { mutableStateOf(Varsayilan.secili(ctx)) }
    val pp by vm.proje.collectAsState(); val secK by vm.secili.collectAsState()
    // açılış efektleri Hazır › Açılış efektleri'nden de değişebilir: seçim projeyle birlikte tazelenir (tek kaynak)
    LaunchedEffect(pp.giris.nokta, pp.giris.logoBuyu, pp.giris.bokeh) { sec = Varsayilan.secili(ctx) }
    // 4.80 (A4): görünüm — Gruplu (yeni, akordiyon başlıklı) · Yan yana (3.57) · Alt alta (4.76); seçim hatırlanır, eski görünümler seçenek olarak durur
    val tercih = remember { ctx.getSharedPreferences("duzen", 0) }
    var gorunum by remember { mutableStateOf(tercih.getString("varsayilanGorunum", null) ?: if (tercih.getBoolean("varsayilanAltAlta", false)) "alt" else "grup") }
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Görünüm", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.weight(1f))
        listOf("grup" to "Gruplu", "yan" to "Yan yana", "alt" to "Alt alta").forEach { (v, ad) ->
            val on2 = gorunum == v
            Text(ad, color = if (on2) Renk.zemin else Renk.yazi, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(14.dp))
                .background(if (on2) Renk.yazi else Renk.kart).border(1.dp, if (on2) Renk.yazi else Renk.cizgi, RoundedCornerShape(14.dp))
                .clickable { gorunum = v; tercih.edit().putString("varsayilanGorunum", v).putBoolean("varsayilanAltAlta", v == "alt").apply() }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
    // "Ayarla ›": maddenin ayarlandığı bölüm (4.78: kadraj bu sayfada ayarlanır → bağlantısı yok; eski yerleşimde Düzenle › Klip › Kadraj)
    // 5.39 KÖK NEDEN: Giriş başlığı eski yerine (Görünüm › Şablon) gidiyordu; Hazır bölümü açıkken yeri Hazır › Giriş başlığı
    fun ayarla(m: List<String>) = (if (m[0] == "giris" && !Duzen.hazirEski) Triple("hazirb", "hazirlar", "girisb") else Varsayilan.BOLUM[m[0]])?.takeIf { m[0] != "kadraj" || Duzen.hazirEski }
    // 4.80 (A3): bütün maddelerde aynı davranış — dokun = aktif, tekrar dokun = pasif; dokunuş anında projeye uygulanır (uygula düğmesi kalktı).
    // Açılış efektleri Hazır › Açılış efektleri kartlarıyla aynı işlevi çağırır (vm.acilisDegis).
    // 5.71 KÖK NEDEN ("Kadrajı doldur çalışmıyor"): ✓ genel tercihi gösteriyordu, projedeki klipleri değil → ✓ dururken klipler sığdırılmış olabiliyor,
    // dokununca "kapat" sayılıp görüntü değişmiyordu. Artık ✓ = bu projede bütün klipler doldurulmuş.
    val reelsSec = if (pp.reels) ReelsVarsayilan.projedeki(pp) else null      // 5.80: Reels'te anahtarlar bu projeyi gösterir ve değiştirir; YouTube varsayılanları ayrı kalır
    fun acikMi(a: String) = if (reelsSec != null) a in reelsSec else if (a == "kadraj" && pp.klipler.isNotEmpty()) pp.klipler.all { it.doldur } else a in sec
    fun degistir(a: String) {
        if (reelsSec != null) { if (a in Varsayilan.ACILIS) vm.acilisDegis(a, a !in reelsSec) else if (a == "kadraj" && pp.klipler.isNotEmpty()) vm.kadrajTumu(a !in reelsSec) else vm.varsayilanMadde(a); return }
        if (a in Varsayilan.ACILIS) { vm.acilisDegis(a, a !in sec); sec = Varsayilan.secili(ctx); return }
        if (a == "kadraj" && pp.klipler.isNotEmpty()) { vm.kadrajTumu(!acikMi(a)); sec = Varsayilan.secili(ctx); return }
        Varsayilan.degistir(ctx, a); sec = Varsayilan.secili(ctx)
        vm.varsayilanMadde(a)
    }
    fun git(t: Triple<String, String, String?>) { if (t.second == "sablon" && t.third != null) vm.sablonSekme.value = t.third!!; vm.gitIstek.value = t }
    @Composable
    fun Satir(i: Int, m: List<String>) {
        val on = acikMi(m[0])
        val ton = tonRenk(i, m[1])
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Renk.kart2 else Color.Transparent)
            .clickable { degistir(m[0]) }.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp)) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(if (on) Color.Transparent else Renk.kart2)
                    .border(if (on) 2.dp else 0.dp, if (on) Renk.yazi else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                    Simge(m[2], if (on) ton else ton.copy(alpha = 0.45f), 22.dp)
                }
                if (on) OnayIsareti(Modifier.align(Alignment.TopEnd), 14.dp)
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(m[1], color = if (on) Renk.yazi else Renk.soluk, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                Text(m[3], color = Renk.soluk.copy(alpha = if (on) 0.9f else 0.5f), fontSize = 11.sp, maxLines = 2, lineHeight = 13.sp)
            }
            ayarla(m)?.let { t ->
                Text("Ayarla ›", color = ton, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { git(t) }.padding(horizontal = 8.dp, vertical = 6.dp))
            }
        }
    }
    if (pp.reels) {
        var kayitli by remember { mutableStateOf(ReelsVarsayilan.oku(ctx) != null) }
        Dugme("Bu ayarları Reels varsayılanım yap", Modifier.fillMaxWidth().padding(vertical = 6.dp).height(46.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { vm.reelsSakla(); kayitli = true }
        if (kayitli) Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            OnayIsareti(); Spacer(Modifier.width(6.dp)); Text("Yeni Reels kayıtlı ayarlarınla açılıyor", color = Renk.yazi, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            Text("Sil", color = Renk.kirmizi, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { ReelsVarsayilan.sil(ctx); kayitli = false; vm.mesaj.value = "Reels yine boş sayfa, kadraj dolu ve bokeh açılışla açılır" }.padding(8.dp))
        } else Text("Şimdi yeni Reels: boş sayfa · kadraj dolu · bokeh açılış", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
    }
    when (gorunum) {
        "grup" -> {
            val acikG = remember { mutableStateMapOf<String, Boolean>() }
            Varsayilan.GRUPLAR.forEach { (ad, ti, l) ->
                val ton = tonRenk(ti, ad)
                val acik = acikG[ad] ?: tercih.getBoolean("vgAcik_$ad", true)
                val sayi = l.count { acikMi(it) }
                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(Renk.kart2.copy(alpha = 0.45f))) {
                    // akordiyon başlığı: dokun = aç/kapat (ad değiştirme menüsü yok)
                    Row(Modifier.fillMaxWidth().clickable { val y = !acik; acikG[ad] = y; tercih.edit().putBoolean("vgAcik_$ad", y).apply() }
                        .padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(16.dp).background(ton))
                        Spacer(Modifier.width(8.dp))
                        Text(ad, color = ton, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                        Text("$sayi/${l.size}", color = if (sayi > 0) Renk.yazi else Renk.soluk, fontSize = 11.5.sp)
                        Spacer(Modifier.width(6.dp))
                        Simge(if (acik) "h_yukari" else "h_asagi", Renk.soluk.copy(alpha = 0.6f), 13.dp)
                    }
                    if (acik) Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 4.dp)) {
                        l.forEach { a -> val i = Varsayilan.MADDELER.indexOfFirst { it[0] == a }; if (i >= 0) Satir(i, Varsayilan.MADDELER[i]) }
                    }
                }
            }
        }
        "alt" -> Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Varsayilan.MADDELER.forEachIndexed { i, m -> Satir(i, m) } }
        else -> Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Varsayilan.MADDELER.forEachIndexed { i, m ->
                val on = acikMi(m[0])
                val ton = tonRenk(i, m[1])
                Column(Modifier.width(86.dp).clip(RoundedCornerShape(12.dp)).clickable { degistir(m[0]) }
                    .padding(vertical = 4.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(56.dp)) {
                        Box(Modifier.fillMaxSize().clip(CircleShape).background(if (on) Color.Transparent else Renk.kart2)
                            .border(if (on) 2.5.dp else 0.dp, if (on) Renk.yazi else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                            Simge(m[2], if (on) ton else ton.copy(alpha = 0.45f), 26.dp)
                        }
                        if (on) OnayIsareti(Modifier.align(Alignment.TopEnd), 16.dp)
                    }
                    Text(m[1], color = if (on) Renk.yazi else Renk.soluk, fontSize = 11.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.padding(top = 5.dp))
                    Text(m[3], color = Renk.soluk.copy(alpha = if (on) 0.9f else 0.5f), fontSize = 9.5.sp, textAlign = TextAlign.Center, lineHeight = 11.sp, maxLines = 3, minLines = 3)
                    // 4.08: ilgili bölüme giden bağlantı (seçimi değiştirmez; açıklamalar 3 satıra sabit → bağlantılar tek hizada)
                    ayarla(m)?.let { t ->
                        Text("Ayarla ›", color = ton, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).clickable { git(t) }.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
        }
    }
    Text(if (pp.reels) "Dokun = aç / kapat · yalnız bu Reels projesi değişir, YouTube varsayılanların etkilenmez" else "Dokun = aktif · tekrar dokun = pasif · dokunuş hemen projeye uygulanır ve yeni projelerde hatırlanır", color = Renk.soluk, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
    // 4.78 · 4.80 (A5): üstteki "Kadrajı doldur" maddesi BÜTÜN kliplere ve yeni projelere; buradaki iki düğme YALNIZ seçili klibe (işlev farklı → adları ayrıldı)
    pp.klipler.getOrNull(secK)?.let { k ->
        Text("Yalnız seçili klip (${secK + 1})", color = Renk.soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
        Row(Modifier.fillMaxWidth()) {
            SecimKarti("Bu klibi doldur", "kare dolar", k.doldur, Modifier.weight(1f), sira = 1, simge = "kadraj") {
                vm.klipGuncelleId(k.id) { it.copy(doldur = true) }; vm.mesaj.value = "Klip ${secK + 1}: kadrajı doldur" }
            SecimKarti("Bu klibi sığdır", "tamamı görünür", !k.doldur, Modifier.weight(1f), sira = 2, simge = "tuval") {
                vm.klipGuncelleId(k.id) { it.copy(doldur = false) }; vm.mesaj.value = "Klip ${secK + 1}: tamamı görünür" }
        }
    }
    Not("Her zaman: YouTube 16:9, fotoğraf ${String.format(TR, "%.1f", Varsayilan.fotoMs(ctx) / 1000f)} sn, bir yaklaş bir uzaklaş, 0,8 sn yumuşak geçiş, kadraj yüze/ana nesneye göre. Fotoğraf ve video seçince kendiliğinden uygulanır. Kapattığın madde projeden de kalkar (müzik: yalnız uygulamanın eklediği hazır müzik).")
}

/** 4.85: fragman kesitinin küçük resmi (dokun = önizlemede o kesite git). */
@Composable
private fun FragmanKare(k: Klip, no: Int, tik: () -> Unit) {
    val ctx = LocalContext.current
    val b by produceState<android.graphics.Bitmap?>(null, k.id) { value = Medya.kucukResim(ctx, k, 160) }
    Box(Modifier.size(78.dp, 50.dp).clip(RoundedCornerShape(8.dp)).background(Renk.kart).clickable { tik() }) {
        b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Text("$no", color = Color.White, fontSize = 10.sp, modifier = Modifier.align(Alignment.TopStart).background(Color(0x99000000)).padding(horizontal = 4.dp))
        if (!k.foto) Text(String.format(TR, "%.1f", k.sureMs / 1000f), color = Color.White, fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomEnd).background(Color(0x99000000)).padding(horizontal = 3.dp))
    }
}

@Composable
fun PanelSablon(vm: EditorDurum, p: Proje, alt: String? = null) {
    if (Duzen.yaziliMenu) PanelSablonEski(vm, p) else PanelSablonYeni(vm, p, alt)
}

/** 3.27: Şablon sayfası Geçişler paneli biçiminde — her bölüm kendi renk tonunda (Varsayılan ayarlardaki TON ailesi),
 *  seçenekler simge ve önizleme olarak, süreler − kaydırıcı + ile; özellik anahtarı bölüm başlığında. */
@Composable
private fun PanelSablonYeni(vm: EditorDurum, p: Proje, alt: String? = null) {
    val sari = Color(TON[0]); val yesil = Color(TON[1]); val turkuaz = Color(TON[2]); val turuncu = Color(TON[3]); val pembe = Color(TON[4])
    // 4.80 (A2): ★ Varsayılan yap — kart başlığında; dokun = bu bölümün şu anki değerleri yeni projelerde varsayılan (tekrar dokun = kaldır)
    val yCtx = LocalContext.current
    var yTik by remember { mutableIntStateOf(0) }
    fun yd(b: String): Int { yTik; return VarsayilanYap.durum(yCtx, p, b) }
    fun yt(b: String): () -> Unit = { val r = VarsayilanYap.degistir(yCtx, p, b); yTik++; vm.mesaj.value = if (r == 1) "★ Bu ayarlar yeni projelerde varsayılan" else "Varsayılan işareti kaldırıldı" }
    // 3.54: seçenekler tek sayfada yığılmasın — Renk bölümündeki gibi yatay alt düğmeler, her biri kendi sayfası (✓ = özellik açık)
    val sekmeIc by vm.sablonSekme.collectAsState()   // 3.69: dışarıdan da açılır (klip kartı › Giriş)
    // 3.70: alt sayfa üstteki 3. katman çiplerinden gelir (Şablon: giriş/abone/kapanış · Paket: paket/biçim · Hazır: varsayılan/kayıtlı); iç düğme satırı yalnız eski düzende
    val sekme = alt ?: sekmeIc
    if (alt == null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AyarDugmesi("Paketler", "sihir", TON[3], sekme == "paket", false) { vm.sablonSekme.value = "paket" }
        AyarDugmesi("Giriş", "baslik", TON[0], sekme == "giris", p.giris.acik) { vm.sablonSekme.value = "giris" }
        AyarDugmesi("Abone", "zil", TON[4], sekme == "abone", p.hatirlatici.acik) { vm.sablonSekme.value = "abone" }
        AyarDugmesi("Kapanış", "kalp", TON[2], sekme == "kapanis", p.kapanis.acik) { vm.sablonSekme.value = "kapanis" }
        AyarDugmesi("Varsayılan", "uygula", TON[1], sekme == "varsayilan", false) { vm.sablonSekme.value = "varsayilan" }
    }
    if (alt == null) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.cizgi))
    // 3.72: sayfa açılınca o öğe ekrana gelir (tam göründüğü ana gidilir); giriş başlığı boşsa konuya uygun örnek yazı yazılır
    LaunchedEffect(sekme) {
        val pp = vm.proje.value
        val acik = when (sekme) { "giris", "girisb" -> pp.giris.acik; "ozet" -> pp.ozet.acik; "fragman" -> pp.klipler.any { it.fragman }; "abone" -> pp.hatirlatici.acik; "kapanis" -> pp.kapanis.acik; else -> false }
        if (acik) { val t = if (sekme == "girisb") "giris" else sekme; vm.sablonGoster(t); if (t == "giris") vm.girisOneri() }
    }
    if (sekme == "bicim") Kart("Video biçimi", ton = turuncu) { BicimSatiri(vm, p) }
    if (sekme == "kayitli") KayitliAyarlarSayfasi(vm)
    if (sekme == "paket") Kart("Hazır paketler", ton = turuncu) {
        // 3.53: Biçim paketlerin ilk satırı · 3.71: Paket tek sayfa (Biçim + Paketler birlikte)
        Text("Biçim", color = Renk.soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        BicimSatiri(vm, p)
        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(Renk.cizgi))
        Text("Paket", color = Renk.soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
        TonSecici(listOf(Triple("youtube", "YouTube", "oynat"), Triple("reels", "Reels", "yildiz"), Triple("sinema", "Sinema", "kadraj")), "", ilkSira = 3,
            alt = listOf("alt bant · parlama · kapanış", "renkli bant · yakınlaşma", "sinematik · siyahtan")) { vm.paketUygula(it) }
        Not("Giriş, geçiş, abone ve kapanışı tek dokunuşla ayarlar. Klipler, müzik ve yazılar değişmez.")
    }
    val g = p.giris
    if (sekme == "giris" || sekme == "girisb") Kart("Giriş başlığı", ton = sari, anahtar = g.acik, anahtarDegis = { v -> vm.girisDegis { it.copy(acik = v) }; if (v) { vm.girisOneri(); vm.sablonGoster("giris") } }, yildiz = yd("giris"), yildizDegis = yt("giris")) {
        if (!g.acik) { Not("Kapalı. Açmak için başlıktaki anahtara dokun."); return@Kart }
        // 3.72: ekranda düzenle · konuya uygun başka örnek
        // 5.50 (Ahmet: "düğmeler tam okunsun, sığmazsa sağa kayabilir"): kendi genişliğinde düğmeler, yana kayan satır
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            // 5.54 (Ahmet: "yazı kapağa ekranda göründüğü gibi geçsin, küçük şık bir düğme"): o anki kare + başlık aynen Kapak düzenleyiciye
            TonHap("Kapağa aktar", "kapak", false, pembe) { vm.durdur(); vm.kapakGiristen(); vm.gitIstek.value = Triple("kapak", "kapak", null) }
            TonHap("Ekranda düzenle", "degistir", false, sari) { vm.sablonGoster("giris"); vm.ekranDuzen.value = "giris" }
            TonHap("Başka öneri", "sihir", false, turkuaz) { vm.girisOneri(zorla = true); vm.sablonGoster("giris") }
            if (g.ofsX != 0f || g.ofsY != 0f) TonHap("Yerine al", "h_odak", false, pembe) { vm.girisDegis { it.copy(ofsX = 0f, ofsY = 0f) } }   // 4.40
            // 5.48 (Ahmet: "alt alta ikili gösterim de sağla"): şablon kartları iki satır / tek satır
            TonHap(if (Duzen.girisIki) "Tek satır" else "İki satır", "katman", Duzen.girisIki, turkuaz) { Duzen.girisIkiSec(yCtx, !Duzen.girisIki) }
        }
        // 5.48 (Ahmet): Reels tarzı üstte, Klasik altta
        GirisBandi(vm, p, "REELS TARZI · şeritler kayarak gelir", Reels.STILLER, sari, buyuk = sekme == "girisb")
        GirisBandi(vm, p, "KLASİK", GIRIS_KLASIK, sari, buyuk = sekme == "girisb")   // 4.48: Hazır'da büyük önizleme kartları
        // 3.58: kısa metin düzenleyici — Enter = alt satır (| yazmaya gerek yok), A−/A+ = yazı boyutu
        Spacer(Modifier.height(8.dp))
        MetinEditoru(g.baslik, "Başlık", { y -> vm.girisDegis { it.copy(baslik = y) } },
            boyut = g.olcek, boyutAralik = 0.6f..1.6f, boyutAdim = 0.1f, boyutDegis = { v -> vm.girisDegis { it.copy(olcek = v) } }, enCokSatir = 4)
        if (g.reels) {
            Spacer(Modifier.height(6.dp))
            MetinEditoru(g.bant, if (g.stil == "r_haber") "Tarih ve konum (her satır ayrı kutu)" else "Vurgu bantları (her satır ayrı bant)",
                { y -> vm.girisDegis { it.copy(bant = y) } }, enCokSatir = 3)
            Bolum("HAREKET")
            TonSecici(listOf(Triple("trend", "Trend", "sihir"), Triple("dus", "Düşerek", "asagi"), Triple("kay", "Kayarak", "sag"),
                Triple("yuksel", "Yükselerek", "disa"), Triple("buyu", "Büyüyerek", "g_buyu")), g.hareket) { s -> vm.girisDegis { it.copy(hareket = s) } }
            Bolum("KONUM VE EFEKT")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                KonumSecici(g.konum, sari) { s -> vm.girisDegis { it.copy(konum = s) } }
                Spacer(Modifier.weight(1f))
                TonHap("Efekt sesi", "ses", g.efektSes, turkuaz) { vm.girisDegis { it.copy(efektSes = !it.efektSes) } }
                Spacer(Modifier.width(6.dp))
                TonHap("Boncuk", "yildiz", g.boncuk, pembe) { vm.girisDegis { it.copy(boncuk = !it.boncuk) } }
            }
            if (g.efektSes) TonKaydirici("Efekt sesi", g.sesSeviye, 0.1f..1f, 0.1f, turkuaz, { "%${(it * 100).roundToInt()}" }) { v -> vm.girisDegis { it.copy(sesSeviye = v) } }
        } else {
            var alt by remember(p.id) { mutableStateOf(g.alt) }
            LaunchedEffect(g.alt) { if (g.alt != alt) alt = g.alt }   // 3.72: ekranda düzenleme / öneri buraya da yansısın
            OutlinedTextField(alt, { alt = it; vm.girisDegis { gg -> gg.copy(alt = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp),
                label = { Text("Alt başlık (yer, tarih…)") }, singleLine = true)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TonHap("Boncuk", "yildiz", g.boncuk, pembe) { vm.girisDegis { it.copy(boncuk = !it.boncuk) } }
            }
        }
        TonKaydirici("Ekranda", g.sureMs / 1000f, 2f..8f, 0.5f, sari, { String.format(TR, "%.1f sn", it) }) { v -> vm.girisDegis { it.copy(sureMs = (v * 1000).toLong()) } }
    }
    // 4.42: açılış efektleri (başlık kapalıyken de çalışır)
    if (sekme == "giris" || sekme == "acilis") Kart("Açılış efektleri", ton = turuncu, yildiz = yd("acilis"), yildizDegis = yt("acilis")) {
        // 4.48: Hazır › Açılış efektleri — büyük kartlar (dokun = aç/kapat); eski yerde (Şablon › Giriş) önceki haplar
        if (sekme == "acilis") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // 4.80 (A3): aynı işlev Varsayılan ayarlarda da (vm.acilisDegis) — iki görünüm, tek kaynak
            BuyukKart("Büyük nokta", if (g.nokta) "açık · renk aşağıda" else "siyahtan renkli nokta", "yildiz", turuncu, g.nokta, Modifier.weight(1f)) { vm.acilisDegis("nokta", !g.nokta) }
            BuyukKart("Logo büyüyerek", if (g.logoBuyu) "açık · süreler aşağıda" else "ortada büyüyüp gider", "logo", turkuaz, g.logoBuyu, Modifier.weight(1f)) { vm.acilisDegis("logobuyu", !g.logoBuyu) }
            BuyukKart("Bokeh açılış", if (g.bokeh) "açık · ayarlar aşağıda" else "mercek bulanık açılır, netleşir", "yildiz", pembe, g.bokeh, Modifier.weight(1f)) { vm.acilisDegis("bokeh", !g.bokeh) }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TonHap("Büyük nokta", "yildiz", g.nokta, turuncu) { vm.acilisDegis("nokta", !g.nokta) }
            TonHap("Logo büyüyerek", "logo", g.logoBuyu, turkuaz) { vm.acilisDegis("logobuyu", !g.logoBuyu) }
            TonHap("Bokeh", "yildiz", g.bokeh, pembe) { vm.acilisDegis("bokeh", !g.bokeh) }
        }
        // 4.80 (A7): Halka bokeh ayarları — süre, bulanıklık şiddeti, halka yoğunluğu ve boyutu
        if (g.bokeh) {
            Bolum("HALKA BOKEH")
            TonKaydirici("Süre", g.bokehMs / 1000f, 1f..6f, 0.25f, pembe, { String.format(TR, "%.1f sn", it) }) { v -> vm.girisDegis { it.copy(bokehMs = (v * 1000).toLong()) }; vm.git(0L) }
            TonKaydirici("Bulanıklık", g.bokehGuc, 0.2f..1f, 0.05f, pembe, { "%${(it * 100).roundToInt()}" }) { v -> vm.girisDegis { it.copy(bokehGuc = v) }; vm.git(0L) }
            TonKaydirici("Halka belirginliği", g.bokehYog, 0f..1f, 0.05f, pembe, { "%${(it * 100).roundToInt()}" }) { v -> vm.girisDegis { it.copy(bokehYog = v) }; vm.git(0L) }
            TonKaydirici("Halka boyutu", g.bokehBoy, 0.5f..2f, 0.05f, pembe, { "×" + String.format(TR, "%.2f", it) }) { v -> vm.girisDegis { it.copy(bokehBoy = v) }; vm.git(0L) }
        }
        if (g.nokta) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Nokta rengi", color = Renk.soluk, fontSize = 12.sp)
            GirisEfekt.RENKLER.forEach { r -> Box(Modifier.size(26.dp).clip(CircleShape).background(Color(r))
                .then(if (g.noktaRenk == r) Modifier.border(2.dp, Renk.yazi, CircleShape) else Modifier)
                .clickable { vm.girisDegis { it.copy(noktaRenk = r) }; vm.sablonGoster("nokta") }) }
        }
        if (g.logoBuyu) {
            if (p.gecisLogoYol.isEmpty()) Not(if ((sekme == "acilis" || Duzen.hazirEski) && !Duzen.logoKutupEski) "Aşağıdaki Logo kütüphanem'den bir logo seç." else "Önce Yayın › Logo'dan bir logo seç (logo geçişindeki logo kullanılır).")
            val fmt: (Float) -> String = { String.format(TR, "%.1f sn", it) }
            TonKaydirici("Geliş", g.logoGelMs / 1000f, 0.2f..2f, 0.1f, turkuaz, fmt) { v -> vm.girisDegis { it.copy(logoGelMs = (v * 1000).toLong()) }; vm.sablonGoster("glogo") }
            TonKaydirici("Ekranda", g.logoKalMs / 1000f, 0.5f..5f, 0.25f, turkuaz, fmt) { v -> vm.girisDegis { it.copy(logoKalMs = (v * 1000).toLong()) }; vm.sablonGoster("glogo") }
            TonKaydirici("Gidiş", g.logoGitMs / 1000f, 0.2f..2f, 0.1f, turkuaz, fmt) { v -> vm.girisDegis { it.copy(logoGitMs = (v * 1000).toLong()) }; vm.sablonGoster("glogo") }
        }
        Not("Büyük nokta: video siyah ekranda renkli bir noktayla açılır, nokta ekranı doldurup ortadan açılır. Logo: ortada büyüyerek gelir, bekler, büyüyüp kaybolur. Sıra: nokta → logo → başlık → özet. Bokeh açılış: ilk klip, mercek odaktan çıkmış gibi bulanık açılır (parlak noktalar halka olur) ve seçilen sürede netleşir. Her klibe ayrıca Efekt › Efekt › Bokeh açılış ile de eklenir.")
    }
    if ((sekme == "acilis" || sekme == "giris" && Duzen.hazirEski) && !Duzen.logoKutupEski) LogoKutupKarti(vm, p)   // 4.49: logo kütüphanesi burada (Yayın › Logo'da bağlantı)
    val oz = p.ozet
    if (sekme == "ozet") Kart("Özet", ton = yesil, anahtar = oz.acik, anahtarDegis = { v -> vm.ozetDegis { it.copy(acik = v) }; if (v) vm.sablonGoster("ozet") }, yildiz = yd("ozet"), yildizDegis = yt("ozet")) {
        if (!oz.acik) { Not("Kapalı. Açmak için başlıktaki anahtara dokun."); return@Kart }
        if (oz.ofsX != 0f || oz.ofsY != 0f) TonHap("Yerine al", "h_odak", false, pembe) { vm.ozetDegis { it.copy(ofsX = 0f, ofsY = 0f) } }   // 4.43: ekranda parmakla taşındıysa
        var bs by remember(p.id) { mutableStateOf(oz.baslik) }
        OutlinedTextField(bs, { bs = it; vm.ozetDegis { o -> o.copy(baslik = it) } }, Modifier.fillMaxWidth(), label = { Text("Başlık") }, singleLine = true)
        var md by remember(p.id) { mutableStateOf(oz.maddeler) }
        OutlinedTextField(md, { md = it; vm.ozetDegis { o -> o.copy(maddeler = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp),
            label = { Text("Maddeler (her satır bir madde, en çok 6)") }, minLines = 3)
        TonKaydirici("Ekranda", oz.sureMs / 1000f, 3f..12f, 0.5f, yesil, { String.format(TR, "%.1f sn", it) }) { v -> vm.ozetDegis { it.copy(sureMs = (v * 1000).toLong()) } }
        TonKaydirici("Yazı boyutu", oz.olcek, 0.7f..1.4f, 0.05f, yesil, { "%${(it * 100).roundToInt()}" }) { v -> vm.ozetDegis { it.copy(olcek = v) }; vm.sablonGoster("ozet") }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Renk", color = Renk.soluk, fontSize = 12.sp)
            GirisEfekt.RENKLER.forEach { r -> Box(Modifier.size(26.dp).clip(CircleShape).background(Color(r))
                .then(if (oz.renk == r) Modifier.border(2.dp, Renk.yazi, CircleShape) else Modifier)
                .clickable { vm.ozetDegis { it.copy(renk = r) }; vm.sablonGoster("ozet") }) }
        }
        TonHap("Önizlemede göster", "oynat", false, yesil) { vm.sablonGoster("ozet") }
        Not("Giriş başlığından hemen sonra çıkar; maddeler sırayla gelir. Önizleme ve dışa aktarma aynı.")
    }
    // 4.85: FRAGMAN — videodaki en çarpıcı anlardan 15 sn'lik yazısız görüntü kurgusu (giriş başlığından hemen sonra)
    if (sekme == "fragman") {
        val frKes = p.klipler.withIndex().filter { it.value.fragman }
        val uretiyor by vm.fragmanHazirlaniyor.collectAsState()
        val secK by vm.secili.collectAsState()
        Kart("Fragman", ton = turkuaz, anahtar = frKes.isNotEmpty(), anahtarDegis = { v -> if (v) vm.fragmanKur() else vm.fragmanKaldir() }) {
            if (uretiyor) { Text("Fragman hazırlanıyor… klipler taranıyor", color = turkuaz, fontSize = 13.sp); return@Kart }
            // 4.86: üstte Uygula — uygulanınca "Uygulandı · videoda" durumu (fragmanın yayında olduğu açıkça görünsün)
            val kt = Duzen.kutulu   // 5.09: yalnız şekil — bölümler çerçeveli gruplarda, başlıklar beyaz; yazılar ve işlevler aynen
            @Composable fun Bas(t: String, soluk: Boolean = false) = Text(t, color = if (kt && !soluk) Renk.yazi else Renk.soluk, fontSize = if (kt) 16.sp else 12.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = if (kt) 2.dp else 10.dp, bottom = if (kt) 6.dp else 2.dp))
            @Composable fun Ayrac() { if (kt) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(Renk.cizgi)) }
            if (frKes.isEmpty() && kt) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).height(52.dp).clip(RoundedCornerShape(14.dp)).background(Renk.turuncu.copy(alpha = 0.14f))
                .border(1.dp, Renk.turuncu.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).clickable { vm.fragmanKur() },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text("✓ Uygula", color = Renk.turuncu, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else if (frKes.isEmpty()) TonHap("✓ Uygula", "uygula", true, turkuaz, Modifier.fillMaxWidth().padding(bottom = 8.dp)) { vm.fragmanKur() }
            else Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✓ Uygulandı · videoda", color = turkuaz, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TonHap("Kaldır", "sil", false, turkuaz) { vm.fragmanKaldir() }
            }
            if (frKes.isEmpty()) {
                Text("Kapalı. Açınca videodaki en çarpıcı anlardan ${p.fragman.sureSn} saniyelik, yazısız bir fragman giriş başlığından hemen sonra eklenir.",
                    color = Renk.soluk, fontSize = 13.sp, lineHeight = 18.sp,
                    modifier = if (kt) Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Renk.kart2.copy(alpha = 0.5f)).padding(12.dp) else Modifier)
            } else {
                val top = frKes.sumOf { p.zKlip(it.index).sureMs }
                Text("${frKes.size} kesit · ${sureYaz(top)} · giriş başlığından sonra", color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    frKes.forEachIndexed { no, iv -> FragmanKare(iv.value, no + 1) { vm.git((0 until iv.index).sumOf { p.zKlip(it).sureMs }) } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TonHap("Fragmanı izle", "oynat", false, turkuaz, Modifier.weight(1f)) { vm.sablonGoster("fragman") }
                    TonHap("Yeniden seç", "sihir", false, turkuaz, Modifier.weight(1f)) { vm.fragmanKur() }
                }
            }
            IcKutu {
            TonSecici(listOf(Triple("10", "10 sn", "klip"), Triple("15", "15 sn", "klip"), Triple("20", "20 sn", "klip")), p.fragman.sureSn.toString()) { v ->
                vm.guncelle { it.copy(fragman = it.fragman.copy(sureSn = v.toInt())) }; if (frKes.isNotEmpty()) vm.fragmanKur() }
            }
            // 4.92: fragmanın yeri — varsayılan başta (açılıştan hemen sonra)
            IcKutu {
            Bas("Fragmanın yeri")
            TonSecici(listOf(Triple("bas", "Başta", "klip"), Triple("orta", "Ortada", "klip"), Triple("son", "Sonda", "klip")), p.fragman.konum) { v ->
                vm.guncelle { it.copy(fragman = it.fragman.copy(konum = v)) }; if (frKes.isNotEmpty()) vm.fragmanKur() }
            }
            // 4.89: fragmanın kendi geçişi ve süresi (projenin geçişlerinden bağımsız)
            IcKutu {
            Bas("Fragman geçişi")
            val frG = p.fragman.gecis
            val gSec: (String) -> Unit = { v -> vm.guncelle(true) { it.copy(fragman = it.fragman.copy(gecis = v)) }; vm.fragmanHizala(); if (frKes.isNotEmpty()) vm.sablonGoster("fragman") }
            TonSecici(listOf(Triple("yok", "Kesme", "g_yok"), Triple("erime", "Erime", "g_erime"), Triple("capraz", "Yumuşak", "g_capraz"), Triple("akis", "Akış", "g_akis")), frG, onSec = gSec)
            TonSecici(listOf(Triple("kaydir", "Kaydır", "g_kaydir"), Triple("siyah", "Siyahtan", "g_siyah"), Triple("beyaz", "Parlama", "g_beyaz"), Triple("yakincapraz", "Büyüyerek", "g_buyu")), frG, ilkSira = 4, onSec = gSec)
            if (frG != "yok") TonKaydirici("Geçiş süresi", p.fragman.gecisMs / 1000f, 0.2f..1.5f, 0.1f, turkuaz, { String.format(TR, "%.1f sn", it) }) { v ->
                vm.guncelle(true) { it.copy(fragman = it.fragman.copy(gecisMs = (v * 1000).roundToLong())) }; vm.fragmanHizala() }
            }
            // 4.87: fotoğraf kesiti süresi (otomatik ya da elle)
            IcKutu {
            Bas("Fotoğraf kesiti (sn)")
            TonSecici(listOf(Triple("0", "Oto", "sihir"), Triple("1000", "1", "klip"), Triple("1500", "1,5", "klip"), Triple("2000", "2", "klip"), Triple("2500", "2,5", "klip"), Triple("3000", "3", "klip")),
                p.fragman.fotoKesitMs.toString()) { v -> vm.guncelle { it.copy(fragman = it.fragman.copy(fotoKesitMs = v.toLong())) }; if (frKes.isNotEmpty()) vm.fragmanKur() }
            }
            // 4.86: alt bant yazısı · siyah nokta (iris) · açılış yazısı — önizleme ve dışa aktarmada aynı
            val fr = p.fragman
            // 4.88: canlı renk + vinyet (kesitlerin kendi rengine eklenir; kapatınca iz kalmaz)
            IcKutu {
            Bas("Fragman rengi")
            TonSecici(listOf(Triple("yok", "Doğal", "gozkapali"), Triple("hafif", "Hafif canlı", "palet"), Triple("orta", "Orta canlı", "palet")), fr.canli) { v ->
                vm.guncelle { it.copy(fragman = it.fragman.copy(canli = v)) } }
            Ayrac()
            AnahtarSatiri("Kenarları hafif karart (vinyet)", fr.vinyet) { v -> vm.guncelle { it.copy(fragman = it.fragman.copy(vinyet = v)) } }
            Ayrac()
            AnahtarSatiri("✓✓ Tüm fotoğraf ve videolara da uygula", fr.tumune) { v -> vm.guncelle { it.copy(fragman = it.fragman.copy(tumune = v)) } }   // 4.92 (kapatınca iz kalmaz)
            }
            IcKutu {
            Bas("Fragman süsleri")
            AnahtarSatiri("Altta bant yazısı", fr.yaziAcik) { v -> vm.guncelle { it.copy(fragman = it.fragman.copy(yaziAcik = v)) } }
            if (fr.yaziAcik) {
                var fy by remember(p.id) { mutableStateOf(fr.yazi) }
                LaunchedEffect(fr.yazi) { if (fr.yazi != fy) fy = fr.yazi }
                OutlinedTextField(fy, { fy = it; vm.guncelle { q -> q.copy(fragman = q.fragman.copy(yazi = it)) } }, Modifier.fillMaxWidth(), label = { Text("Bant yazısı") }, singleLine = true,
                    shape = RoundedCornerShape(if (kt) 14.dp else 4.dp))
                TonSecici(listOf(Triple("hap", "Renkli hap", "palet"), Triple("sade", "Sade", "metin")), fr.bantStil) { v ->
                    vm.guncelle { it.copy(fragman = it.fragman.copy(bantStil = v)) }; if (frKes.isNotEmpty()) vm.sablonGoster("fragman") }
                TonSecici(listOf(Triple("-1754827", "Kırmızı", "palet"), Triple("-16121", "Sarı", "palet"), Triple("-11549705", "Mavi", "palet")), fr.renk.toString()) { v ->
                    vm.guncelle { it.copy(fragman = it.fragman.copy(renk = v.toInt())) } }
            }
            Ayrac()
            AnahtarSatiri("Bitince siyah nokta açılışı", fr.iris) { v -> vm.guncelle { it.copy(fragman = it.fragman.copy(iris = v)) } }
            Ayrac()
            AnahtarSatiri("Ardından açılış yazısı", fr.baslaAcik) { v -> vm.guncelle { it.copy(fragman = it.fragman.copy(baslaAcik = v)) } }
            if (fr.baslaAcik) {
                TonKaydirici("Açılış süresi", fr.baslaMs / 1000f, 1f..6f, 0.5f, turkuaz, { String.format(TR, "%.1f sn", it) }) { v ->
                    vm.guncelle { it.copy(fragman = it.fragman.copy(baslaMs = (v * 1000).roundToLong())) } }
                Ayrac()
                AnahtarSatiri("Büyük logo da gelsin", fr.logo) { v -> vm.guncelle { it.copy(fragman = it.fragman.copy(logo = v)) } }
                if (fr.logo && p.gecisLogoYol.isEmpty()) Text("Logo seçili değil — Logo panelinden bir logo seç.", color = Renk.soluk, fontSize = 12.sp)
                var bz by remember(p.id) { mutableStateOf(fr.basla) }
                LaunchedEffect(fr.basla) { if (fr.basla != bz) bz = fr.basla }
                OutlinedTextField(bz, { bz = it; vm.guncelle { q -> q.copy(fragman = q.fragman.copy(basla = it)) } }, Modifier.fillMaxWidth(), label = { Text("Açılış yazısı") }, singleLine = true,
                    shape = RoundedCornerShape(if (kt) 14.dp else 4.dp))
            }
            }
            // seçili klip: fragmana otomatik / her zaman al / alma
            p.klipler.getOrNull(secK)?.takeIf { !it.fragman }?.let { sk ->
                IcKutu {
                Bas("Seçili klip (${secK + 1}) fragmanda", soluk = true)
                TonSecici(listOf(Triple("0", "Otomatik", "sihir"), Triple("1", "Al", "uygula"), Triple("-1", "Alma", "gozkapali")), sk.fragmanSecim.toString()) { v ->
                    vm.klipGuncelleId(sk.id) { it.copy(fragmanSecim = v.toInt()) }
                    if (frKes.isNotEmpty()) { vm.fragmanKur() } else { vm.mesaj.value = if (v == "1") "Bu klip fragmana alınacak" else if (v == "-1") "Bu klip fragmana alınmayacak" else "Otomatik seçim" }
                }
                }
            }
            Not("Kesitler: videolarda netliği, rengi ve hareketi en güçlü ~2 saniye; fotoğraflarda en net, en canlı ve yüzlü olanlar. Klip başına bir kesit, videodaki sırayla; aralarda erime geçişi. Videoların sesi kapalı, müzik kesintisiz akar. Kesitler zaman çizelgesinde \"Fragman ·\" adıyla görünür, tek tek kısaltılıp silinebilir. Sonradan klip eklersen \"Yeniden seç\". Yazılı Özet ayrı sayfada, isteğe bağlı.")
        }
    }
    val h = p.hatirlatici
    if (sekme == "abone") Kart("Abone hatırlatıcı", ton = pembe, anahtar = h.acik, anahtarDegis = { v -> vm.hatirlaticiDegis { it.copy(acik = v) }; if (v) vm.sablonGoster("abone") }, yildiz = yd("abone"), yildizDegis = yt("abone")) {
        if (!h.acik) { Not("Kapalı. Açmak için başlıktaki anahtara dokun."); return@Kart }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TonHap("Ekranda düzenle", "degistir", false, pembe) { vm.sablonGoster("abone"); vm.ekranDuzen.value = "abone" }
            if (h.ofsX != 0f || h.ofsY != 0f || h.olcek != 1f) TonHap("Yerine al", "h_odak", false, turkuaz) { vm.hatirlaticiDegis { it.copy(ofsX = 0f, ofsY = 0f, olcek = 1f) } }   // 4.43
        }
        Spacer(Modifier.height(6.dp))
        val ctxHB = LocalContext.current
        val hatLogoB by produceState(p.logo, p.logo, p.gecis.logoYol) { value = withContext(Dispatchers.IO) { Disa.kapanisLogo(ctxHB, p) } }   // 5.14
        OnizlemeBandi(p, listOf("kart" to "Koyu hap", "klasik" to "Kırmızı bant"), h.stil, pembe, h.copy(stil = "") to hatLogoB,
            { s, W, H -> Cizim.hatirlatici(h.copy(acik = true, stil = s), W, H, hatLogoB, p.kapanis.kanal)?.let { yerlesimBmp(it, W, H) } }) { s -> vm.hatirlaticiDegis { it.copy(stil = s) }; vm.sablonGoster("abone") }
        var y by remember(p.id) { mutableStateOf(h.yazi) }
        LaunchedEffect(h.yazi) { if (h.yazi != y) y = h.yazi }   // 3.72: ekranda düzenleme buraya da yansısın
        OutlinedTextField(y, { y = it; vm.hatirlaticiDegis { hh -> hh.copy(yazi = it) } }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Yazı") }, singleLine = true)
        var kc by remember(p.id) { mutableStateOf(h.kucuk) }
        LaunchedEffect(h.kucuk) { if (h.kucuk != kc) kc = h.kucuk }
        OutlinedTextField(kc, { kc = it; vm.hatirlaticiDegis { hh -> hh.copy(kucuk = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Küçük yazı") }, singleLine = true)
        if (h.stil != "klasik") {
            var dg by remember(p.id) { mutableStateOf(h.dugme) }
            LaunchedEffect(h.dugme) { if (h.dugme != dg) dg = h.dugme }
            OutlinedTextField(dg, { dg = it; vm.hatirlaticiDegis { hh -> hh.copy(dugme = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Düğme yazısı") }, singleLine = true)
        }
        TonKaydirici("Zamanı", h.anOran, 0.1f..0.9f, 0.05f, pembe, { "%${(it * 100).roundToInt()}" }) { v -> vm.hatirlaticiDegis { it.copy(anOran = v) } }
    }
    val kp = p.kapanis
    if (sekme == "kapanis") Kart("Kapanış", ton = turkuaz, anahtar = kp.acik, anahtarDegis = { v -> vm.kapanisDegis { it.copy(acik = v) }; if (v) vm.sablonGoster("kapanis") }, yildiz = yd("kapanis"), yildizDegis = yt("kapanis")) {
        if (!kp.acik) { Not("Kapalı. Açmak için başlıktaki anahtara dokun."); return@Kart }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TonHap("Ekranda düzenle", "degistir", false, turkuaz) { vm.sablonGoster("kapanis"); vm.ekranDuzen.value = "kapanis" }
            if (kp.ofsX != 0f || kp.ofsY != 0f || kp.olcek != 1f) TonHap("Yerine al", "h_odak", false, pembe) { vm.kapanisDegis { it.copy(ofsX = 0f, ofsY = 0f, olcek = 1f) } }   // 4.43
        }
        Spacer(Modifier.height(6.dp))
        val ctxKL = LocalContext.current
        val kapLogo by produceState(p.logo, p.logo, p.gecis.logoYol) { value = withContext(Dispatchers.IO) { Disa.kapanisLogo(ctxKL, p) } }   // 5.12: logo yoksa son kullanılan
        OnizlemeBandi(p, listOf("cam" to "Cam kartlar", "cta" to "Renkli haplar", "sade" to "Sade"), kp.stil, turkuaz, kp.copy(stil = "") to kapLogo,
            { s, W, H -> Cizim.kapanis(kp.copy(acik = true, stil = s), kapLogo, W, H, null) }) { s -> vm.kapanisDegis { it.copy(stil = s) }; vm.sablonGoster("kapanis") }
        var kn by remember(p.id) { mutableStateOf(kp.kanal) }
        LaunchedEffect(kp.kanal) { if (kp.kanal != kn) kn = kp.kanal }
        OutlinedTextField(kn, { kn = it; vm.kapanisDegis(false) { k -> k.copy(kanal = it) } }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Kanal adı") }, singleLine = true)
        var yz by remember(p.id) { mutableStateOf(kp.yazi) }
        LaunchedEffect(kp.yazi) { if (kp.yazi != yz) yz = kp.yazi }
        OutlinedTextField(yz, { yz = it; vm.kapanisDegis(false) { k -> k.copy(yazi = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Yazı") }, singleLine = true)
        TonKaydirici("Süre", kp.sureMs / 1000f, 2f..8f, 0.5f, turkuaz, { String.format(TR, "%.1f sn", it) }) { v -> vm.kapanisDegis { it.copy(sureMs = (v * 1000).toLong()) } }
    }
    if (sekme == "varsayilan") Kart("Varsayılan ayarlar", ton = yesil) { VarsayilanSayfa(vm) }
}

@Composable
private fun Bolum(m: String) = Text(m, color = Renk.soluk.copy(alpha = 0.85f), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))

/** Varsayılan ayarlardaki seçici biçimi: renk tonlu simge + ad (+ küçük açıklama), seçilende renkli ve altında nokta. */
@Composable
internal fun TonSecici(liste: List<Triple<String, String, String>>, secili: String, ilkSira: Int = 0, alt: List<String>? = null, onSec: (String) -> Unit) {
    if (Duzen.kutulu && !Duzen.yaziliMenu) { TonSeciciKutulu(liste, secili, alt, onSec); return }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        liste.forEachIndexed { i, (k, ad, simge) ->
            val on = secili == k
            val ton = tonRenk(i + ilkSira, ad)
            val r = if (on || secili.isEmpty()) ton else ton.copy(alpha = 0.55f)
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onSec(k) }.padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Simge(simge, r, 22.dp)
                Text(ad, color = r, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                alt?.getOrNull(i)?.let { Text(it, color = Renk.soluk, fontSize = 9.sp, textAlign = TextAlign.Center, lineHeight = 10.5.sp, maxLines = 2) }
                Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(if (on) ton else Color.Transparent))
            }
        }
    }
}

/** 5.09 (yalnız şekil): kutulu seçici — ≤3 seçenek yan yana hap (simge solda), 4–5 kutu (simge üstte), 6+ birleşik bölmeli şerit.
 *  Seçili = tema renginde çerçeve, hafif dolgu, kalın yazı. Renk değerli seçeneklerde (ör. Kırmızı) simge yerine o rengin noktası. */
@Composable
private fun TonSeciciKutulu(liste: List<Triple<String, String, String>>, secili: String, alt: List<String>?, onSec: (String) -> Unit) {
    val n = liste.size
    @Composable fun Isaret(k: String, simge: String, r: Color, boy: androidx.compose.ui.unit.Dp) {
        val renkDeger = k.toLongOrNull()?.takeIf { simge == "palet" && it < 0 }
        if (renkDeger != null) Box(Modifier.size(boy * 0.7f).clip(CircleShape).background(Color(renkDeger.toInt())))
        else Simge(simge, r, boy)
    }
    if (n >= 6) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(IntrinsicSize.Min).clip(RoundedCornerShape(14.dp)).border(1.dp, Renk.cizgi, RoundedCornerShape(14.dp))) {
            liste.forEachIndexed { i, (k, ad, simge) ->
                val on = secili == k
                val r = if (on) Renk.turuncu else Renk.soluk
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Renk.cizgi))
                Column(Modifier.weight(1f).background(if (on) Renk.turuncu.copy(alpha = 0.16f) else Color.Transparent).clickable { onSec(k) }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Isaret(k, simge, r, 20.dp)
                    Text(ad, color = if (on) Renk.turuncu else Renk.yazi.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        liste.forEachIndexed { i, (k, ad, simge) ->
            val on = secili == k
            val r = if (on) Renk.turuncu else Renk.soluk
            val sk = RoundedCornerShape(14.dp)
            val m = Modifier.weight(1f).clip(sk).background(if (on) Renk.turuncu.copy(alpha = 0.14f) else Color.Transparent)
                .border(if (on) 1.5.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, sk).clickable { onSec(k) }
            if (n <= 3 && alt == null) Row(m.height(48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Isaret(k, simge, r, 18.dp); Spacer(Modifier.width(7.dp))
                Text(ad, color = if (on) Renk.turuncu else Renk.yazi.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            } else Column(m.heightIn(min = 70.dp).padding(vertical = 9.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Isaret(k, simge, r, 22.dp)
                Text(ad, color = if (on) Renk.turuncu else Renk.yazi.copy(alpha = 0.8f), fontSize = 12.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
                alt?.getOrNull(i)?.let { Text(it, color = Renk.soluk, fontSize = 9.5.sp, textAlign = TextAlign.Center, lineHeight = 11.sp, maxLines = 2) }
            }
        }
    }
}

/** Açık/kapalı küçük hap (renk tonlu). */
@Composable
internal fun TonHap(ad: String, simge: String, acik: Boolean, ton: Color, mod: Modifier = Modifier, tik: () -> Unit) {
    // 4.46: yazı tek satır (satıra sığmayınca harf harf alta kırılıyordu — "Yerine al" bozuk görünüyordu)
    Row(mod.clip(RoundedCornerShape(16.dp)).background(if (acik) ton.copy(alpha = 0.18f) else Renk.kart2).clickable { tik() }.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Simge(simge, if (acik) ton else Renk.soluk, 15.dp); Spacer(Modifier.width(4.dp))
        Text(ad, color = if (acik) ton else Renk.soluk, fontSize = 11.5.sp, fontWeight = if (acik) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** Başlığın yeri: üç küçük kare (bant üstte / ortada / altta). */
@Composable
internal fun KonumSecici(secili: String, ton: Color, onSec: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("ust" to "Üstte", "orta" to "Ortada", "alt" to "Altta").forEach { (k, ad) ->
            val on = secili == k
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onSec(k) }.padding(2.dp)) {
                Box(Modifier.size(44.dp, 30.dp).clip(RoundedCornerShape(6.dp)).background(Renk.kart2).border(if (on) 2.dp else 0.dp, if (on) ton else Color.Transparent, RoundedCornerShape(6.dp))) {
                    Box(Modifier.align(when (k) { "ust" -> Alignment.TopCenter; "alt" -> Alignment.BottomCenter; else -> Alignment.Center })
                        .padding(horizontal = 6.dp, vertical = 5.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(2.dp)).background(if (on) ton else Renk.soluk.copy(alpha = 0.6f)))
                }
                Text(ad, color = if (on) ton else Renk.soluk, fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** Geçişler panelindeki süre satırı: etiket · − · kaydırıcı · + · değer (renk tonlu). */
@Composable
internal fun TonKaydirici(etiket: String, deger: Float, aralik: ClosedFloatingPointRange<Float>, adim: Float, ton: Color, yaz: (Float) -> String, altAlta: Boolean = false, bitti: (Float) -> Unit) {
    var v by remember(deger) { mutableFloatStateOf(deger) }
    fun ayarla(x: Float) { val y = (Math.round(x / adim) * adim).coerceIn(aralik.start, aralik.endInclusive); v = y; bitti(y) }
    if (Duzen.kutulu && !Duzen.yaziliMenu) {
        // 5.09 (yalnız şekil): büyük − / + düğmeleri, değer çerçeveli rozette
        @Composable fun Dugme(simge: String, d: Float) = Box(Modifier.size(38.dp).clip(CircleShape).border(1.dp, Renk.cizgi, CircleShape).clickable { ayarla(v + d) }, contentAlignment = Alignment.Center) { Simge(simge, Renk.yazi, 16.dp) }
        @Composable fun Cubuk(m: Modifier) = InceSlider(value = v, onValueChange = { v = it }, valueRange = aralik, onValueChangeFinished = { ayarla(v) }, renk = Renk.yazi.copy(alpha = 0.9f), modifier = m.padding(horizontal = 6.dp))
        @Composable fun Rozet() = Text(yaz(v), color = Renk.yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.padding(start = 8.dp).widthIn(min = 64.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, Renk.cizgi, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 8.dp))
        // 5.52 KÖK NEDEN ("Açılış süresi'nde iki düğme arasında ne olduğu anlaşılmayan kalın çizgi"): iç kutuda ad, düğmeler ve rozetten sonra kaydırıcıya
        // ~18 dp kalıyordu (tutamacından dar) — küt bir çizgi görünüyordu. Yer 36 dp'den azsa ad + değer üstte, kaydırıcı altta tam genişlikte.
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            if (altAlta || maxWidth < 280.dp) Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(etiket, color = Renk.soluk, fontSize = 14.sp, maxLines = 2, lineHeight = 17.sp, modifier = Modifier.weight(1f)); Rozet() }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) { Dugme("eksi", -adim); Cubuk(Modifier.weight(1f)); Dugme("ekle", adim) }
            } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(etiket, color = Renk.soluk, fontSize = 14.sp, maxLines = 2, lineHeight = 17.sp, modifier = Modifier.width(84.dp))
                Dugme("eksi", -adim); Cubuk(Modifier.weight(1f)); Dugme("ekle", adim); Rozet()
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(etiket, color = Renk.soluk, fontSize = 12.5.sp, maxLines = 1, modifier = Modifier.width(64.dp))
        Box(Modifier.size(30.dp).clip(CircleShape).border(1.dp, Renk.cizgi, CircleShape).clickable { ayarla(v - adim) }, contentAlignment = Alignment.Center) { Simge("eksi", Renk.yazi, 15.dp) }
        InceSlider(value = v, onValueChange = { v = it }, valueRange = aralik, onValueChangeFinished = { ayarla(v) }, renk = ton,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            colors = SliderDefaults.colors(thumbColor = ton, activeTrackColor = ton, inactiveTrackColor = Renk.cizgi))
        Box(Modifier.size(30.dp).clip(CircleShape).border(1.dp, Renk.cizgi, CircleShape).clickable { ayarla(v + adim) }, contentAlignment = Alignment.Center) { Simge("ekle", Renk.yazi, 15.dp) }
        Text(yaz(v), color = ton, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
    }
}

/** Stil önizleme bandı (sağa kayar): her kutu ilk klibin resmi üstünde o stilin çizimi; seçili renk tonlu halkalı. */
@Composable
private fun OnizlemeBandi(p: Proje, liste: List<Pair<String, String>>, secili: String, ton: Color, anahtar: Any?, ciz: (String, Int, Int) -> Bitmap?, buyuk: Boolean = false,
                          ikiSatir: Boolean = false, onSec: (String) -> Unit) {
    val (oW, oH) = Disa.boyut(p.bicim, 360)
    val genDp = (if (oW > oH) 128.dp else if (oW == oH) 92.dp else 66.dp) * (if (buyuk) 1.4f else 1f)   // 4.48: büyük önizleme kartları
    val yukDp = genDp * (oH.toFloat() / oW)
    val ilk = p.klipler.firstOrNull()
    // 5.48: kart çizimi ortak; ikiSatir = alt alta iki kart (yatay kayan ızgara)
    @Composable fun Kart(n: Int) {
            val (k, ad) = liste[n]
            val on = secili == k
            val bmp by produceState<Bitmap?>(null, k, anahtar, p.bicim) { value = withContext(Dispatchers.Default) { runCatching { ciz(k, oW, oH) }.getOrNull() } }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(genDp + 6.dp).clip(RoundedCornerShape(12.dp))
                .clickable { onSec(k) }.padding(vertical = 2.dp)) {
                Box(Modifier.size(genDp, yukDp).clip(RoundedCornerShape(10.dp)).background(Renk.kart2)
                    .border(if (on) 2.5.dp else 0.5.dp, if (on) ton else Renk.cizgi, RoundedCornerShape(10.dp))) {
                    if (ilk != null) KlipResmi(ilk, Modifier.fillMaxSize().alpha(0.85f))
                    bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                }
                Text(ad, color = if (on) ton else Renk.soluk, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
    }
    if (ikiSatir) androidx.compose.foundation.lazy.grid.LazyHorizontalGrid(androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
        Modifier.fillMaxWidth().height((yukDp + 26.dp) * 2 + 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 8.dp)) { items(liste.size) { n -> Kart(n) } }
    else androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
        items(liste.size) { n -> Kart(n) }
    }
}

/** Yerlesim'i W×H saydam bitmap üstüne, videodaki yerinde çizer. */
private fun yerlesimBmp(y: Yerlesim, W: Int, H: Int): Bitmap {
    val o = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val (x0, y0) = y.solUst(W, H)
    android.graphics.Canvas(o).drawBitmap(y.bmp, x0, y0, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { alpha = (y.alfa * 255).toInt().coerceIn(0, 255) })
    return o
}

@Composable
private fun PanelSablonEski(vm: EditorDurum, p: Proje) {
    Kart("Varsayılan ayarlar") { VarsayilanSayfa(vm) }
    Kart("Hazır paketler") {
        Not("Giriş başlığı, geçiş, abone hatırlatıcı ve kapanışı tek dokunuşla ayarlar. Klipler, müzik ve yazılar değişmez.")
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecimKarti("YouTube", "alt bant · beyaz\nparlama · kapanış", false, Modifier.weight(1f)) { vm.paketUygula("youtube") }
            SecimKarti("Reels", "renkli bant ·\nyakınlaşma", false, Modifier.weight(1f)) { vm.paketUygula("reels") }
            SecimKarti("Sinema", "sinematik ·\nsiyahtan", false, Modifier.weight(1f)) { vm.paketUygula("sinema") }
        }
    }
    val g = p.giris
    Kart("Giriş başlığı") {
        AnahtarSatiri("Videonun başında başlık göster", g.acik) { v -> vm.girisDegis { it.copy(acik = v) } }
        if (g.acik) {
            if (Duzen.yaziliMenu) {   // önceki görünüm (⋯ › yazılı menü)
                Text("Klasik", color = Renk.soluk, fontSize = 12.5.sp)
                Secenekler(GIRIS_KLASIK, g.stil) { s -> vm.girisDegis { it.copy(stil = s) } }
                Text("Reels tarzı · şeritler sırayla kayarak gelir", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
                Secenekler(Reels.STILLER, g.stil) { s -> vm.girisDegis { it.copy(stil = s) } }
            } else {
                GirisBandi(vm, p, "REELS TARZI · şeritler kayarak gelir", Reels.STILLER)   // 5.48: Reels üstte
                GirisBandi(vm, p, "KLASİK", GIRIS_KLASIK)
            }
            var bas by remember(p.id) { mutableStateOf(g.baslik) }
            OutlinedTextField(bas, { bas = it; vm.girisDegis { gg -> gg.copy(baslik = it) } }, Modifier.fillMaxWidth().padding(top = 6.dp),
                label = { Text("Başlık (satır bölmek için |)") }, maxLines = 2)
            if (g.reels) {
                var bant by remember(p.id) { mutableStateOf(g.bant) }
                OutlinedTextField(bant, { bant = it; vm.girisDegis { gg -> gg.copy(bant = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp),
                    label = { Text(if (g.stil == "r_haber") "Tarih | konum (ör. 26 Eylül 2026|Kabataş, Ordu)" else "Vurgu bantları (| ile ayrı bant)") }, singleLine = true)
                Text("Giriş hareketi", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp))
                Secenekler(listOf("trend" to "Trend", "dus" to "Düşerek", "kay" to "Kayarak", "yuksel" to "Yükselerek", "buyu" to "Büyüyerek"), g.hareket) { s -> vm.girisDegis { it.copy(hareket = s) } }
                Secenekler(listOf("ust" to "Üstte", "orta" to "Ortada", "alt" to "Altta"), g.konum) { s -> vm.girisDegis { it.copy(konum = s) } }
                AnahtarSatiri("Efekt sesleri (vuuş · tok · pop)", g.efektSes) { v -> vm.girisDegis { it.copy(efektSes = v) } }
                if (g.efektSes) Kaydirici("Efekt sesi", g.sesSeviye, 0.1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> vm.girisDegis { it.copy(sesSeviye = v) } }
            } else {
                var alt by remember(p.id) { mutableStateOf(g.alt) }
                OutlinedTextField(alt, { alt = it; vm.girisDegis { gg -> gg.copy(alt = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp),
                    label = { Text("Alt başlık (yer, tarih…)") }, singleLine = true)
            }
            AnahtarSatiri("Işıklı boncuklar (girişte süzülen ışıklar)", g.boncuk) { v -> vm.girisDegis { it.copy(boncuk = v) } }
            Kaydirici("Ekranda kalma", g.sureMs / 1000f, 2f..8f, { String.format(TR, "%.1f sn", it) }) { v -> vm.girisDegis { it.copy(sureMs = (v * 1000).toLong()) } }
        }
    }
    val h = p.hatirlatici
    Kart("Abone hatırlatıcı", baslangicAcik = h.acik) {
        AnahtarSatiri("Videoda “Abone ol” göster (4 sn)", h.acik) { v -> vm.hatirlaticiDegis { it.copy(acik = v) } }
        if (h.acik) {
            Secenekler(listOf("kart" to "Koyu hap · ABONE OL", "klasik" to "Kırmızı bant (önceki)"), h.stil, sutun = 2) { s -> vm.hatirlaticiDegis { it.copy(stil = s) } }
            var y by remember(p.id) { mutableStateOf(h.yazi) }
            OutlinedTextField(y, { y = it; vm.hatirlaticiDegis { hh -> hh.copy(yazi = it) } }, Modifier.fillMaxWidth(), label = { Text("Yazı") }, singleLine = true)
            var kc by remember(p.id) { mutableStateOf(h.kucuk) }
            OutlinedTextField(kc, { kc = it; vm.hatirlaticiDegis { hh -> hh.copy(kucuk = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Küçük yazı") }, singleLine = true)
            if (h.stil != "klasik") {
                var dg by remember(p.id) { mutableStateOf(h.dugme) }
                OutlinedTextField(dg, { dg = it; vm.hatirlaticiDegis { hh -> hh.copy(dugme = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Düğme yazısı") }, singleLine = true)
                Not("Logo eklediysen solda yuvarlak görünür; yoksa kanal adının baş harfi.")
            }
            Kaydirici("Videonun neresinde", h.anOran, 0.1f..0.9f, { "%${(it * 100).roundToInt()}" }) { v -> vm.hatirlaticiDegis { it.copy(anOran = v) } }
        }
    }
    val kp = p.kapanis
    Kart("Kapanış", baslangicAcik = kp.acik) {
        AnahtarSatiri("Videonun sonuna kapanış kartı ekle (aydınlık)", kp.acik) { v -> vm.kapanisDegis { it.copy(acik = v) } }
        if (kp.acik) {
            Secenekler(listOf("cam" to "Cam kartlar", "cta" to "Renkli haplar", "sade" to "Sade"), kp.stil) { s -> vm.kapanisDegis { it.copy(stil = s) } }
            var kn by remember(p.id) { mutableStateOf(kp.kanal) }
            OutlinedTextField(kn, { kn = it; vm.kapanisDegis(false) { k -> k.copy(kanal = it) } }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("Kanal adı") }, singleLine = true)
            var yz by remember(p.id) { mutableStateOf(kp.yazi) }
            OutlinedTextField(yz, { yz = it; vm.kapanisDegis(false) { k -> k.copy(yazi = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Yazı") }, singleLine = true)
            Kaydirici("Süre", kp.sureMs / 1000f, 2f..8f, { String.format(TR, "%.1f sn", it) }) { v -> vm.kapanisDegis { it.copy(sureMs = (v * 1000).toLong()) } }
            Not("Logo eklediysen kartın ortasında yuvarlak olarak görünür. Kart karanlık değildir.")
        }
    }
}

// ===================================================== GEÇİŞ =====================================================

@Composable
fun PanelGecis(vm: EditorDurum, p: Proje) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.kart).padding(vertical = 6.dp)) {
        GecisIcerik(vm, p, ara = null, kapat = null)
        Column(Modifier.padding(horizontal = 14.dp)) {
            AnahtarSatiri("Videoyu siyahtan açarak başlat", p.gecis.siyahtanAc) { v -> vm.gecisDegis { it.copy(siyahtanAc = v) } }
            // 3.82: logo geçişi — 15. saniye · orta · bitime 15 sn kala, klip arasında logo ekrana doğru büyür (2,8 sn).
            // Köşe logosundan bağımsız (köşe logosu kaldırılsa da kalır); Tümüne uygula / standart geçişler bunu değiştirmez.
            // 3.88: logo geçişinin bütün ayarları Yayın › Logo'da (aynı iş iki yerde olmasın); burada yalnız durum
            val nL = p.logoGecisAnlari().size
            Text(if (p.gecis.logo) "Logo geçişi açık · $nL yerde (ayarları: Yayın › Logo › Büyük logo geçişi)" else "Logo geçişi: Yayın › Logo › Büyük logo geçişi",
                color = Renk.soluk, fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        }
    }
}

private val GIRIS_KLASIK = listOf("sinematik" to "Sinematik", "altbant" to "Alt bant", "kutulu" to "Kutulu", "neon" to "Neon", "bantlar" to "Renkli bant", "minimal" to "Sade")

/** Giriş başlığı stilleri (3.26, Geçişler paneli biçiminde): sağa kayan bant; her stil ilk klibin resmi üstünde kendi
 *  başlığınla önizlenir, seçili olan beyaz halkalı, adı altında. */
@Composable
private fun GirisBandi(vm: EditorDurum, p: Proje, baslik: String, liste: List<Pair<String, String>>, ton: Color = Renk.yazi, buyuk: Boolean = false) {
    val g = p.giris
    val metin = g.baslik.ifBlank { "Başlığın burada" }
    Bolum(baslik)
    OnizlemeBandi(p, liste, g.stil, ton, listOf(metin, g.bant, g.alt, g.konum),
        { k, W, H -> girisOrnek(g.copy(acik = true, stil = k, baslik = metin), W, H) }, buyuk = buyuk, ikiSatir = Duzen.girisIki) { k ->
        // 3.72: stile dokun = başlık ekrana gelir (tam göründüğü an), boşsa konuya uygun örnek yazı; yazıya dokunup ekranda düzenlenir
        vm.girisDegis { it.copy(stil = k) }; vm.girisOneri(); vm.sablonGoster("giris")
    }
}

/** Giriş başlığının son (yerleşmiş) hâli, oW×oH saydam bitmap üstünde — videodaki konum ve boyutla. */
private fun girisOrnek(g: Giris, W: Int, H: Int): Bitmap? {
    val o = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    return if (Cizim.girisCiz(android.graphics.Canvas(o), g, W, H)) o else null
}

/** 3.59: popüler geçişler (klip sınırında, önizlemeli küçük resimlerle). */
internal val GECIS_POPULER = listOf("dondur" to "Döndür", "bulanik" to "Bulanık", "silme" to "Silme", "dalis" to "Dalış", "sizma" to "Işık sızması")

/** Geçiş türleri (3.25): (anahtar, ad, simge, renk). Üst üste binenler TEMEL'de, klip sınırındakiler IŞIK VE HAREKET'te. */
internal val GECIS_TEMEL = listOf(
    Triple("yok", "Yok", "g_yok") to 0xFFE6EDF3, Triple("erime", "Erime", "g_erime") to 0xFFF5A524,
    Triple("capraz", "Yumuşak", "g_capraz") to 0xFF5DCAA5, Triple("kaydir", "Kaydır", "g_kaydir") to 0xFF85B7EB,
)
/** 3.39: kesme hissi vermeyen akıcı geçişler. */
internal val GECIS_AKICI = listOf(
    Triple("hafif", "Hafif erime", "g_hafif") to 0xFFD9CF5A, Triple("akis", "Akış", "g_akis") to 0xFF3FBFAE,
)
private val GECIS_ISIK = listOf(
    Triple("yakincapraz", "Büyüyerek", "g_buyu") to 0xFFED93B1, Triple("siyah", "Siyahtan", "g_siyah") to 0xFFB4B2A9,
    Triple("beyaz", "Parlama", "g_beyaz") to 0xFFFAC775, Triple("yakin", "Yakınlaşma", "g_yakin") to 0xFFAFA9EC,
    Triple("nokta", "Büyük nokta", "yildiz") to 0xFFFFC107,   // 4.51
)

/** Geçişler paneli (Ahmet'in görseli, 14.11.2026): solda "Tümüne", ortada başlık, sağda ✓; altında süre (− kaydırıcı +),
 *  sonra yuvarlak simgeli türler. ara = klipler arasındaki simgeden açıldıysa o ara (i → i+1); null = projenin geçişi. */
@Composable
fun GecisIcerik(vm: EditorDurum, p: Proje, ara: Int?, kapat: (() -> Unit)?) {
    val simdiki = if (ara != null) p.gecisAt(ara).tur else p.gecis.tur
    var sec by remember(ara, simdiki) { mutableStateOf(simdiki) }
    fun uygula(t: String) {
        sec = t
        if (ara == null) vm.gecisDegis { it.copy(tur = t, sureMs = if (t == "nokta" && it.tur != "nokta") 1200 else it.sureMs) }   // 4.51: nokta varsayılan 1,2 sn
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.gecisHepsine(sec); kapat?.invoke() }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Simge("cift", Renk.yazi, 26.dp)
                Text("Tümüne", color = Renk.soluk, fontSize = 10.5.sp)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Geçişler", color = Renk.yazi.copy(alpha = 0.8f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text(if (ara != null) "Klip ${ara + 1} → ${ara + 2}" else "Bütün klipler", color = Renk.soluk, fontSize = 11.sp)
            }
            if (kapat != null) Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                    if (ara != null) vm.klipGecis(ara, if (sec == p.gecis.tur) null else sec)
                    kapat()
                }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Simge("uygula", Renk.yazi, 26.dp)
                Text("Tamam", color = Renk.soluk, fontSize = 10.5.sp)
            } else Spacer(Modifier.width(48.dp))
        }
        // süre: standart 0,8 sn (Kareden Videoya "YouTube anı videosu"), 0,2–2,0 sn, ± 0,1 sn
        var sn by remember(p.gecis.sureMs) { mutableFloatStateOf(p.gecis.sureMs / 1000f) }
        fun sureYaz(v: Float) { val y = (Math.round(v * 10f) / 10f).coerceIn(0.2f, 2f); sn = y; vm.gecisDegis { it.copy(sureMs = (y * 1000).toLong()) } }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Süre", color = Renk.soluk, fontSize = 13.sp, modifier = Modifier.width(38.dp))
            Box(Modifier.size(32.dp).clip(CircleShape).border(1.dp, Renk.cizgi, CircleShape).clickable { sureYaz(sn - 0.1f) }, contentAlignment = Alignment.Center) { Simge("eksi", Renk.yazi, 16.dp) }
            InceSlider(value = sn, onValueChange = { sn = (Math.round(it * 10f) / 10f) }, valueRange = 0.2f..2f,
                onValueChangeFinished = { sureYaz(sn) }, modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                colors = SliderDefaults.colors(thumbColor = Renk.turuncu, activeTrackColor = Renk.turuncu, inactiveTrackColor = Renk.cizgi))
            Box(Modifier.size(32.dp).clip(CircleShape).border(1.dp, Renk.cizgi, CircleShape).clickable { sureYaz(sn + 0.1f) }, contentAlignment = Alignment.Center) { Simge("ekle", Renk.yazi, 16.dp) }
            Text(String.format(TR, "%.1f sn", sn), color = Renk.turuncu, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.cizgi))
        // 3.59: kategori hapları (Popüler · Temel · Akıcı · Işık); Popüler'de küçük resimler üstteki videonun o anki karesinden
        var kategori by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if (sec in GECIS_POPULER.map { it.first }) "pop" else if (sec == "yok" || GECIS_TEMEL.any { it.first.first == sec }) "temel" else if (GECIS_AKICI.any { it.first.first == sec }) "akici" else if (GECIS_ISIK.any { it.first.first == sec }) "isik" else "pop") }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("pop" to "Popüler", "temel" to "Temel", "akici" to "Akıcı", "isik" to "Işık ve hareket").forEach { (kk, ad) ->
                val on = kategori == kk
                Text(ad, color = if (on) Renk.turuncuM else Renk.soluk, fontSize = 12.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Renk.turuncu else Color.Transparent)
                        .border(1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(14.dp)).clickable { kategori = kk }.padding(horizontal = 12.dp, vertical = 5.dp))
            }
        }
        if (kategori == "pop") {
            val secK by vm.secili.collectAsState()
            val kare = AnlikKare(vm, p, if (ara != null) ara else secK)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OnizlemeKarti("Yok", sec == "yok", Renk.turuncu, { kare }, kare) { uygula("yok") }
                GECIS_POPULER.forEach { (t, ad) ->
                    OnizlemeKarti(ad, sec == t, Renk.turuncu, { kare?.let { Efektler.gecisOrnek(it, t) } }, kare to t) { uygula(t) }
                }
            }
        }
        listOf(Triple("temel", "TEMEL", GECIS_TEMEL), Triple("akici", "AKICI", GECIS_AKICI), Triple("isik", "IŞIK VE HAREKET", GECIS_ISIK)).filter { it.first == kategori }.forEach { (_, baslik, liste) ->
            Text(baslik, color = Renk.soluk.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (liste.size >= 4) Arrangement.SpaceBetween else Arrangement.spacedBy(14.dp)) {
                liste.forEach { (t, renk) ->
                    val (k, ad, simge) = t
                    val secili = sec == k
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp).clip(RoundedCornerShape(12.dp)).clickable { uygula(k) }.padding(vertical = 2.dp)) {
                        Box(Modifier.size(56.dp).clip(CircleShape).background(if (secili) Color.Transparent else Renk.kart2)
                            .border(if (secili) 2.5.dp else 0.dp, if (secili) Renk.yazi else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center) { Simge(simge, Color(renk), 26.dp) }
                        Text(ad, color = if (secili) Renk.yazi else Renk.soluk, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        Text(if (sec in Gecisler.YENI_KENAR) "Klip sınırında uygulanır: giden klip sonunda, gelen klip başında; süreyi yukarıdan ayarla. Denemek için oynatıcıyı iki klibin birleştiği yerin hemen öncesine getirip oynat."
            else if (sec == "akis") "Giden kare hafifçe yaklaşırken gelen kare yumuşakça yerine oturur; ortada solma yok, kesme hissi vermez."
            else if (sec == "hafif") "Sakin, yumuşak kenarlı bir erime; dokusu Erime'den hafif."
            else if (Gecis(sec).cakisma) "İki klip geçiş süresince birlikte oynar; giden klip gelenin üstünde kaybolur."
            else if (sec == "yok") "Klipler doğrudan kesilerek birleşir." else "Geçiş her klip sınırında uygulanır; videonun sonu karartılmaz.",
            color = Renk.soluk, fontSize = 11.5.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

// ===================================================== ALTYAZI =====================================================

@Composable
fun PanelAltyazi(vm: EditorDurum, p: Proje, alt: String? = null) {
    val ctx = LocalContext.current
    val yukle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.srtYukle(it) } }
    val kaydet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { u ->
        if (u != null) try {
            ctx.contentResolver.openOutputStream(u, "w")?.use { it.write(vm.srt().toByteArray(Charsets.UTF_8)) }
            vm.mesaj.value = "SRT kaydedildi"
        } catch (e: Exception) { vm.uyari.value = "SRT kaydedilemedi: ${e.message}" }
    }
    var silOnay by remember { mutableStateOf(false) }
    val oto by vm.altyaziIlerleme.collectAsState()
    var kaynak by remember { mutableStateOf(if (p.sesler.isNotEmpty()) "ses" else "klip") }
    // 3.55: dört kart tek sayfada yığılmasın — alt düğmeler (✓ = o bölümde içerik/ayar var)
    var sekmeIc by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if (p.altyazilar.isEmpty()) "oto" else "satir") }
    val sekme = alt ?: sekmeIc   // 3.70: yeni düzende 3. katman çiplerinden
    if (alt == null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AyarDugmesi("Otomatik", "sihir", TON[3], sekme == "oto", false) { sekmeIc = "oto" }
        AyarDugmesi("Satırlar", "altyazi", TON[0], sekme == "satir", p.altyazilar.isNotEmpty()) { sekmeIc = "satir" }
        AyarDugmesi("Toplu düzelt", "degistir", TON[4], sekme == "duzelt", false) { sekmeIc = "duzelt" }
        AyarDugmesi("Görünüm", "gorunum", TON[2], sekme == "gorunum", false) { sekmeIc = "gorunum" }
    }
    var oncekiSay by remember { mutableIntStateOf(p.altyazilar.size) }
    LaunchedEffect(p.altyazilar.size) {
        if (oncekiSay == 0 && p.altyazilar.isNotEmpty() && sekme == "oto") { if (alt == null) sekmeIc = "satir" else AltHafiza.sec("altyazi", "satir") }
        oncekiSay = p.altyazilar.size
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.cizgi))
    if (sekme == "duzelt" && p.altyazilar.isEmpty()) Not("Önce altyazı oluştur ya da SRT yükle; sonra bütün satırları burada tek metin olarak düzeltebilirsin.")
    if (sekme == "oto") Kart("Otomatik altyazı") {
        val o = oto
        if (o != null) {
            Text("${o.first} · %${(o.second * 100).roundToInt()}", color = Renk.yazi, fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(progress = { o.second }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Renk.turuncu, trackColor = Renk.cizgi)
            Dugme("İptal", Modifier.fillMaxWidth()) { vm.altyaziIptal() }
        } else {
            Secenekler(listOf("klip" to "Videoların sesi", "ses" to "Seslendirmem"), kaynak, sutun = 2,
                rozet = { k, on -> Simge(if (k == "klip") "dalga" else "mikrofon", if (on) Renk.turuncu else Renk.soluk, 19.dp) }) { kaynak = it }   // rozet yalnız kutulu görünümde çizilir
            Dugme("▶ Altyazıyı oluştur", Modifier.fillMaxWidth().padding(top = 6.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { vm.altyaziOtomatik(kaynak) }
            Not("Konuşma telefonun içinde yazıya dökülür; ses dışarı gitmez. İlk kullanımda Türkçe model (~35 MB) bir kez iner, Wi-Fi önerilir. " +
                "Kelime zamanları tutulur: “Kelime vurgulu” görünümde o an söylenen kelime renklenir. Elle yazdığın satırlar silinmez.")
        }
    }
    // 3.49: tanıma hatalarını toplu düzelt — tümünü kopyala, bir yapay zekâya düzelttir, yapıştır ve uygula
    if (sekme == "duzelt" && p.altyazilar.isNotEmpty()) Kart("Toplu düzelt (kopyala · yapıştır)") {
        val pano = androidx.compose.ui.platform.LocalClipboardManager.current
        var metin by remember(p.altyazilar.size) { mutableStateOf(p.altyazilar.joinToString("\n") { it.metin.replace('\n', ' ') }) }
        Not("Her satır bir altyazı kutusudur (zamanları korunur). \"Kopyala\" → bir yapay zekâya \"satır sayısını ve sırasını koruyarak yazım hatalarını düzelt\" de → düzeltilmiş metni kopyala → \"Yapıştır\" → \"Uygula\".")
        OutlinedTextField(metin, { metin = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp).padding(top = 4.dp),
            label = { Text("${metin.lines().count { it.isNotBlank() }} satır · ${p.altyazilar.size} altyazı") })
        DugmeSirasi(
            "Kopyala" to { pano.setText(androidx.compose.ui.text.AnnotatedString(metin)); vm.mesaj.value = "Altyazılar kopyalandı" },
            "Yapıştır" to { pano.getText()?.text?.let { metin = it } ?: run { vm.mesaj.value = "Panoda metin yok" } },
            "Uygula" to { vm.altyaziTopluYaz(metin) },
        )
    }
    if (sekme == "satir") Kart("Altyazı satırları (${p.altyazilar.size})") {
        DugmeSirasi("＋ Şu anda ekle" to { vm.altyaziEkle() }, "Her klibe satır" to { vm.altyaziHerKlibe() })
        DugmeSirasi("SRT yükle" to { yukle.launch(arrayOf("*/*")) }, "SRT kaydet" to { kaydet.launch(p.ad.take(40) + ".srt") },
            (if (silOnay) "Emin misin?" else "Tümünü sil") to { if (silOnay) { vm.altyaziTumunuSil(); silOnay = false } else silOnay = true })
        Not("Önizlemede istediğin ana gel, “Şu anda ekle”ye dokun (3 sn'lik satır). Otomatik konuşma-yazı bu sürümde yok.")
        p.altyazilar.forEach { a ->
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).background(Renk.kart2).padding(10.dp)) {
                Text("${sureOndalik(a.basMs)} → ${sureOndalik(a.sonMs)}", color = Renk.turuncu, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                var m by remember(a.id) { mutableStateOf(a.metin) }
                OutlinedTextField(m, { m = it; vm.altyaziDegis(a.id) { s -> s.copy(metin = it) } }, Modifier.fillMaxWidth(), maxLines = 3, placeholder = { Text("Altyazı") })
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dugme("Başı = şu an", Modifier.weight(1f), renk = Renk.kart) { val t = vm.anlik(); vm.altyaziDegis(a.id) { it.copy(basMs = t, sonMs = maxOf(it.sonMs, t + 300)) } }
                    Dugme("Sonu = şu an", Modifier.weight(1f), renk = Renk.kart) { val t = vm.anlik(); vm.altyaziDegis(a.id) { it.copy(sonMs = maxOf(t, it.basMs + 300)) } }
                    Dugme("Git", Modifier.weight(0.6f), renk = Renk.kart) { vm.git(a.basMs) }
                    Dugme("Sil", Modifier.weight(0.6f), renk = Renk.kart) { vm.altyaziSil(a.id) }
                }
            }
        }
    }
    val st = p.altyaziStil
    if (sekme == "gorunum") Kart("Altyazı görünümü") {
        AnahtarSatiri("Altyazıları videoya yaz", st.acik) { v -> vm.altyaziStilDegis { it.copy(acik = v) } }
        Secenekler(listOf("bant" to "İnce siyah bant", "kutu" to "Koyu kutu", "kenarli" to "Kenarlı", "sari" to "Sarı kenarlı", "kisa" to "Kelime vurgulu", "pembe" to "Pembe vurgu"), st.stil, sutun = 2,
            rozet = { k, _ -> AltyaziRozet(k) }) { s ->
            vm.altyaziStilDegis { it.copy(stil = s, vurgu = if (s == "pembe" && it.vurgu == 0xFFFFD400) 0xFFEC1763 else it.vurgu) } }
        if (st.stil == "kisa" || st.stil == "pembe") Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0xFFFFD400, 0xFF35E06B, 0xFF27D3FF, 0xFFFF5FA2, 0xFFEC1763, 0xFFFFFFFF).forEach { r ->
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp)).background(Color(r))
                    .border(if (st.vurgu == r) 2.dp else 0.5.dp, if (st.vurgu == r) Renk.yazi else Renk.cizgi, RoundedCornerShape(9.dp))
                    .clickable { vm.altyaziStilDegis { it.copy(vurgu = r) } })
            }
        }
        Secenekler(listOf("alt" to "Altta", "orta" to "Ortada", "ust" to "Üstte"), st.konum) { s -> vm.altyaziStilDegis { it.copy(konum = s) } }
        Kaydirici("Yazı boyutu", st.boyut, 0.03f..0.09f, { "%${(it * 100).roundToInt()}" }) { v -> vm.altyaziStilDegis { it.copy(boyut = v) } }
    }
}

// ===================================================== KAPAK =====================================================

internal val VURGULAR = listOf(0xFFFFD400 to "Sarı", 0xFFFF3B30 to "Kırmızı", 0xFF35E06B to "Yeşil", 0xFF27D3FF to "Mavi", 0xFFFF8A00 to "Turuncu")

/** 3.58: Geçişler panelindeki gibi yuvarlak simgeli seçim (seçili/açık = beyaz halka + ✓). */
@Composable
internal fun YuvarlakSecim(ad: String, simge: String, ton: Color, on: Boolean, modifier: Modifier = Modifier.width(84.dp), tik: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = tik).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp)) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(if (on) Color.Transparent else Renk.kart2)
                .border(if (on) 2.5.dp else if (Duzen.kutulu) 1.dp else 0.dp, if (on) Renk.yazi else if (Duzen.kutulu) Renk.cizgi else Color.Transparent, CircleShape),   // 5.06: kutuluda ince çerçeve
                contentAlignment = Alignment.Center) { Simge(simge, Renk.tonla(ton), 26.dp) }
            if (on) OnayIsareti(Modifier.align(Alignment.TopEnd), 16.dp)
        }
        Text(ad, color = if (on) Renk.yazi else Renk.soluk, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
    }
}

// ===================================================== TAKİP EDEN YAZI =====================================================

private val YAZI_RENK = listOf(0xFFFFFFFF, 0xFFFFD54F, 0xFFF5A524, 0xFF2EC5D3, 0xFF111111)

@Composable
fun PanelTakip(vm: EditorDurum, k: Klip) {
    val ilerleme by vm.takipIlerleme.collectAsState()
    val secimde by vm.takipSecimde.collectAsState()
    DisposableEffect(Unit) { vm.takipPaneli.value = true; vm.ekranYazi.value = "takip"; onDispose { vm.takipPaneli.value = false; if (vm.ekranYazi.value == "takip") vm.ekranYazi.value = null } }
    val surum by vm.yaziSurum.collectAsState()
    // 5.83: Yazı · Resim — ikisi aynı klipte birlikte çalışır, noktaları ayrıdır
    val sekme by vm.takipSekme.collectAsState()
    Secenekler(listOf("yazi" to "Yazı", "resim" to "Resim"), sekme, sutun = 2) { v -> vm.takipSekme.value = v; vm.takipSecimde.value = false; vm.takipResimId.value = null; vm.ekranYazi.value = if (v == "yazi") "takip" else null }
    if (sekme == "resim") { TakipResimSayfasi(vm, k); return }
    Kart("Takip eden yazı (bu klipte)") {
        if (k.foto) { Not("Takip eden yazı yalnız videolarda çalışır. Bir video klibi seç."); return@Kart }
        val t = k.takip
        val f = ilerleme
        when {
            f != null -> {
                Text("Nokta izleniyor… %${(f * 100).roundToInt()}", color = Renk.yazi, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Renk.turuncu, trackColor = Renk.cizgi)
                Dugme("İptal", Modifier.fillMaxWidth()) { vm.takipIptal() }
            }
            secimde -> {
                Text("Önizlemede takip edilecek yere dokun.", color = Renk.turkuaz, fontWeight = FontWeight.SemiBold)
                Not("Yazı o andan noktayı izler; nesne kaybolunca ya da klip bitince kendiliğinden biter. Bitişi sonra elle de ayarlayabilirsin.")
                Dugme("Vazgeç", Modifier.fillMaxWidth().padding(top = 6.dp)) { vm.takipSecimde.value = false }
            }
            t == null -> {
                Dugme("◎ Takip edilecek noktayı seç", Modifier.fillMaxWidth(), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { vm.takipSecAc() }
                Not("Örnek: yürüyen birinin üstünde ad, bir çiçeğin yanında açıklama. İzleme telefonda yapılır.")
            }
            else -> {
                // 5.23 (Ahmet): yeniden takip üstte, geniş düğme (eskiden en altta "Noktayı yeniden seç" idi)
                Dugme("◎ Yeniden takip et · noktayı yeniden seç", Modifier.fillMaxWidth().height(48.dp).padding(bottom = 6.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { vm.takipSecAc() }
                Text(if (t.noktalar.isEmpty()) "Nokta seçildi, izleme yok" else "${t.noktalar.size} karede izlendi · ${sureOndalik(t.basMs - k.basMs)} anından", color = Renk.soluk, fontSize = 12.5.sp)
                var m by remember(k.id, surum) { mutableStateOf(t.metin) }
                OutlinedTextField(m, { m = it; vm.takipDegis { tt -> tt.copy(metin = it) } }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("Yazı (Enter = alt satır)") }, minLines = 1, maxLines = 5)
                var a by remember(k.id, surum) { mutableStateOf(t.alt) }
                OutlinedTextField(a, { a = it; vm.takipDegis { tt -> tt.copy(alt = it) } }, Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text("Alt satır (isteğe bağlı)") }, singleLine = true)
                DugmeSirasi("Takip yazısını kaldır" to { vm.takipKaldir() })
            }
        }
    }
    val t = k.takip; if (k.foto || t == null || ilerleme != null || secimde) return
    val pr by vm.proje.collectAsState()
    SureYaziKarti(vm, pr, k, t)      // 5.84: süre, belirme/solma ve belirginlik tek kartta
    Kart("Yazının görünümü") {
        // görünüm: yan yana, çizgi simgeli
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(Triple("cagri", "Zarif", "t_cagri"), Triple("kose", "Köşe", "t_kose"), Triple("igne", "İğne", "t_igne"), Triple("kutu", "Kutulu", "t_kutu"))
                .forEachIndexed { i, (s, ad, sm) -> SecimKarti(ad, "", t.stil == s, Modifier.weight(1f), sira = i, simge = sm) { vm.takipDegis { it.copy(stil = s) } } }
        }
        // 4.94: yazının noktaya göre yeri ve satır bölme
        Text("Yazının yeri (noktaya göre)", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Secenekler(listOf("oto" to "Oto", "sol" to "Solda", "ust" to "Üstte", "sag" to "Sağda"), t.yer, sutun = 4) { y -> vm.takipDegis { it.copy(yer = y) } }
        Text(if (t.yer == "elle") "✋ Yer elle seçildi · ekranda yazıyı tutup yeniden taşıyabilirsin" else "✋ Ekranda yazıyı parmakla tutup istediğin yere taşı",
            color = if (t.yer == "elle") Renk.turkuaz else Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        Text("Yazı stili", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        TakipYaziTipleri(t.yaziTipi) { ad ->
            // 5.78: Akan onaylanan örnekteki gibi gelir (çizgisiz, kutusuz); çizgi yine üstten açılır
            if (ad in setOf("akan", "akan2") && t.yaziTipi != ad) { vm.takipDegis { it.copy(yaziTipi = ad, stil = "kutu", kutu = false) }; vm.mesaj.value = "Çizgisiz sade yazı · çizgi istersen yukarıdan Zarif, Köşe ya da İğne" }
            else vm.takipDegis { it.copy(yaziTipi = ad) }
        }
        if (t.yaziTipi == "akan2" && t.stil == "kutu" && !t.kutu) {   // 5.79
            AnahtarSatiri("Fırça darbesi", t.darbe) { v -> vm.takipDegis { it.copy(darbe = v) } }
            AnahtarSatiri("Yazılarak gelsin", t.yazil) { v -> vm.takipDegis { it.copy(yazil = v) } }
        }
        Text("Satır bölme", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Secenekler(listOf("oto" to "Otomatik", "enter" to "Yalnız Enter"), if (t.satirOto) "oto" else "enter", sutun = 2) { v -> vm.takipDegis { it.copy(satirOto = v == "oto") } }
        Kaydirici("Boyut", t.boyut, 0.03f..0.1f, { "%${(it * 100).roundToInt()}" }) { v -> vm.takipDegis { it.copy(boyut = v) } }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            YAZI_RENK.forEach { r ->
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp)).background(Color(r))
                    .border(if (t.renk == r) 2.dp else 0.5.dp, if (t.renk == r) Renk.yazi else Renk.cizgi, RoundedCornerShape(9.dp))
                    .clickable { vm.takipDegis { it.copy(renk = r) } })
            }
        }
        val darbeli = t.yaziTipi == "akan2" && t.stil == "kutu" && !t.kutu && t.darbe
        if (t.stil == "kutu") AnahtarSatiri("Arka kutu", t.kutu) { v -> vm.takipDegis { it.copy(kutu = v) } }
        if (t.stil != "kutu" || darbeli) {
            Text(if (darbeli) "Fırça darbesinin rengi" else "Çizgi rengi", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0xFFF2C94C, 0xFFFFFFFF, 0xFF2EC5D3, 0xFFFF6B6B, 0xFF86C06E).forEach { r ->
                    Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp)).background(Color(r))
                        .border(if (t.cizgiRenk == r) 2.dp else 0.5.dp, if (t.cizgiRenk == r) Renk.yazi else Renk.cizgi, RoundedCornerShape(9.dp))
                        .clickable { vm.takipDegis { it.copy(cizgiRenk = r) } })
                }
            }
        }
    }
}

/** 4.95: takip yazısı stilleri — her hap kendi yazı tipiyle görünür; 4'erli üç hizalı sıra (boş hücre yok). */
private val TAKIP_TIPLER = listOf(
    Triple("standart", "Standart", null), Triple("kalem", "Kalem", R.font.caveat_700), Triple("el", "El yazısı", R.font.patrick_hand), Triple("defter", "Defter", R.font.kalam_700),
    Triple("daktilo", "Daktilo", R.font.courier_prime_700), Triple("sade", "Sade", R.font.nunito_800), Triple("zarif", "Zarif", R.font.playfair_700), Triple("manset", "Manşet", R.font.bebas_neue),
    Triple("akan2", "Akan", R.font.yesteryear), Triple("akan", "Akan sade", R.font.damion), Triple("fisilti", "Fısıltı", R.font.mea_culpa), Triple("alinti", "Alıntı", R.font.cormorant_italik),   // 5.79
)

@Composable
private fun TakipYaziTipleri(secili: String, sec: (String) -> Unit) {
    TAKIP_TIPLER.chunked(4).forEach { sira ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sira.forEach { (ad, etiket, font) ->
                val on = ad == secili
                val sekil = RoundedCornerShape(10.dp)
                val aile = remember(font) { font?.let { FontFamily(Font(it)) } ?: FontFamily.SansSerif }
                Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(sekil).background(if (on) Renk.turuncu.copy(alpha = 0.18f) else Renk.kart2)
                    .border(1.5.dp, if (on) Renk.turuncu else Color.Transparent, sekil).clickable { sec(ad) }.padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center) {
                    Text(etiket, color = if (on) Renk.turuncu else Renk.yazi, fontFamily = aile, fontSize = when (ad) { "fisilti" -> 21.sp; "kalem", "akan2", "alinti" -> 17.sp; "akan" -> 15.sp; else -> 14.sp },
                        fontWeight = if (font == null) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ===================================================== NESNE =====================================================

@Composable
fun PanelNesne(vm: EditorDurum, p: Proje, alt: String? = null) {
    val sec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.nesneEkle(it) } }
    var dsn by remember { mutableFloatStateOf(5f) }
    val videoSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.videodanNesneDis(it, (dsn * 1000).toLong()) } }
    val secili by vm.seciliNesne.collectAsState()
    // 4.16: Fotoğraftan / Videodan yeniden — ekrandaki klibin durumu üstte, iki eşit kutu (ekrandaki · galeriden), ayarlar tek bileşenle.
    // Ekrandaki klip uygun değilse o kutu sönük ve nedenini söyler (dokununca uyarı penceresi açılmaz).
    val siraS by vm.sira.collectAsState()
    val ekr = p.klipler.getOrNull(siraS)
    if (alt == null || alt == "foto") Kart("Fotoğraftan nesne kes") {
        EkrandakiKlip(ekr, siraS, istenen = "foto")
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KesKutusu("Ekrandaki fotoğraftan", if (ekr?.foto == true) "Nesne yerinde kalır, arkası bulanıklaşır" else "Önce bir fotoğraf klibine gel",
                "makas", true, ekr?.foto == true, Modifier.weight(1f).fillMaxHeight()) { vm.ekrandanNesne() }
            KesKutusu("Galeriden fotoğraf", "Başka fotoğraftaki nesneyi bu videoya ekler", "kapak", false, true, Modifier.weight(1f).fillMaxHeight()) { sec.launch(arrayOf("image/*")) }
        }
        // arka plan bulanıklığı: ekrandaki fotoğraf klibinin (kesimin yapıldığı klip)
        if (ekr?.foto == true) TonKaydirici("Arka plan bulanıklığı", ekr.arkaBulanik, 0f..1f, 0.05f, Renk.turuncu, { if (it < 0.01f) "yok" else "%${(it * 100).roundToInt()}" }) { v ->
            vm.klipGuncelleId(ekr.id) { it.copy(arkaBulanik = v) } }
        AcilirNot("Fotoğraftaki ana nesne (insan, çay bardağı, hayvan…) telefonda ayrılır (Google ML Kit; ilk kullanımda model bir kez iner). " +
            "Ekrandaki fotoğraftan kesince nesne tam yerinde ön plana gelir, fotoğraf hareketsiz kalır. Kesilenler'de seç, önizlemede sürükle/büyüt.")
    }
    val nIl by vm.nesneIlerleme.collectAsState()
    if (alt == null || alt == "video") Kart("Videodan hareketli nesne", baslangicAcik = alt != null) {
        val f = nIl
        if (f != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Renk.turuncu, strokeWidth = 2.dp)
                Text("Kareler kesiliyor… %${(f * 100).roundToInt()}", color = Renk.yazi, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp).weight(1f))
                Text("İptal", color = Renk.kirmizi, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.nesneIptal() }.padding(horizontal = 10.dp, vertical = 6.dp))
            }
            LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = Renk.turuncu, trackColor = Renk.cizgi)
        } else {
            EkrandakiKlip(ekr, siraS, istenen = "video")
            TonKaydirici("Süre", dsn, 2f..10f, 1f, Renk.turuncu, { "${it.roundToInt()} sn · ≈ ${String.format(TR, "%.0f", it * 12)} sn sürer" }) { v -> dsn = v }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KesKutusu("Ekrandaki videodan", if (ekr != null && !ekr.foto) "Bulunulan andan başlar" else "Önce bir video klibine gel",
                    "makas", true, ekr != null && !ekr.foto, Modifier.weight(1f).fillMaxHeight()) { vm.videodanNesne((dsn * 1000).toLong()) }
                KesKutusu("Galeriden video", "Başka videodaki nesneyi ekler", "klip", false, true, Modifier.weight(1f).fillMaxHeight()) { videoSec.launch(arrayOf("video/*")) }
            }
            AcilirNot("Saniyede 15 kare kesilir; sonuç hareketli katman olur, istediğin klibin üstüne koyabilirsin (örneğin başka bir manzaranın önüne).")
        }
    }
    if (alt == "kesilen" && p.nesneler.isEmpty()) Not("Henüz kesilen nesne yok. Fotoğraftan ya da Videodan sayfasında kes.")
    if ((alt == null || alt == "kesilen") && p.nesneler.isNotEmpty() && !Duzen.kesilenEski) { KesilenlerSayfasi(vm, p, secili); p.nesneler.firstOrNull { it.id == secili }?.let { ResimAyarlari(vm, p, it) }; return }
    if ((alt == null || alt == "kesilen") && p.nesneler.isNotEmpty()) Kart("Katmanlar (${p.nesneler.size})") {
        p.nesneler.forEach { n -> key(n.id) {
            val on = n.id == secili
            Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(if (on) Renk.turuncu.copy(alpha = 0.14f) else Renk.kart2)
                .border(if (on) 2.dp else 0.dp, if (on) Renk.turuncu else Color.Transparent, RoundedCornerShape(10.dp))
                .clickable { vm.seciliNesne.value = n.id; vm.git(n.basMs + 1) }.padding(10.dp)) {   // 3.72: dokun = seç + nesnenin klibine git
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val b by produceState<Bitmap?>(null, n.yol) { value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(n.yol)?.let { Medya.olcekle(it, 160) } } }
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF3A4A5A))) { b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${sureOndalik(n.basMs)} → ${sureOndalik(n.sonMs)}" + if (n.hareketli) " · hareketli" else "", color = Renk.yazi, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(if (on) "Seçili · sürükle = taşı · iki parmak = büyüt" else "Dokun = seç ve klibine git", color = Renk.soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (on) {
                    // 4.12: fotoğrafa yapışık nesnede boyut = fotoğraf genişliğine oran
                    if (n.bagli) Kaydirici("Boyut", n.kw, 0.05f..2f, { "%${(it * 100).roundToInt()}" }) { v -> vm.nesneDegis(n.id) { it.copy(kw = v) } }
                    else Kaydirici("Boyut", n.olcek, 0.05f..2f, { "%${(it * 100).roundToInt()}" }) { v -> vm.nesneDegis(n.id) { it.copy(olcek = v) } }
                    if (!n.hareketli) {
                        AnahtarSatiri("Yumuşak gölge", n.golge) { v -> vm.nesneDegis(n.id) { it.copy(golge = v) } }
                        var firca by remember(n.id) { mutableStateOf(false) }
                        GenisDugme("Cam fırçası (bardak, şişe…)", "takip", Modifier.padding(vertical = 4.dp)) { firca = true }
                        if (firca) CamFircasi(vm, n) { firca = false }
                    }
                    var silOnay by remember(n.id) { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Dugme("Başı = şu an", Modifier.weight(1f), renk = Renk.kart) { val t = vm.anlik(); vm.nesneDegis(n.id) { it.copy(basMs = t, sonMs = maxOf(it.sonMs, t + 500)) } }
                        Dugme("Sonu = şu an", Modifier.weight(1f), renk = Renk.kart) { val t = vm.anlik(); vm.nesneDegis(n.id) { it.copy(sonMs = maxOf(t, it.basMs + 500)) } }
                        Dugme(if (silOnay) "Emin misin?" else "Sil", Modifier.weight(0.8f), renk = if (silOnay) Renk.kirmizi else Renk.kart) { if (silOnay) vm.nesneSil(n.id) else silOnay = true }
                    }
                }
            }
        } }
    }
    if (alt == null || alt == "kesilen") p.nesneler.firstOrNull { it.id == secili }?.let { ResimAyarlari(vm, p, it, sureli = true) }      // 5.83
}


/** 4.16: ekrandaki klibin durumu — kesmeye uygunsa tema renginde, değilse soluk ve ne yapılacağı. */
@Composable
private fun EkrandakiKlip(k: Klip?, i: Int, istenen: String) {
    val uygun = k != null && (if (istenen == "foto") k.foto else !k.foto)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Renk.kart2).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (uygun) Renk.turuncu else Renk.soluk.copy(alpha = 0.5f)))
        Text(when {
            k == null -> "Önizlemede klip yok"
            uygun -> "Ekranda: klip ${i + 1} · ${if (k.foto) "fotoğraf" else "video"}"
            else -> "Ekranda: klip ${i + 1} · ${if (k.foto) "fotoğraf" else "video"} — ${if (istenen == "foto") "fotoğraf" else "video"} klibine git"
        }, color = if (uygun) Renk.yazi else Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

/** 4.16: kesme kutusu — simge, başlık, kısa açıklama; birincil = tema renginde dolgulu, ikincil = çerçeveli; uygun değilse sönük. */
@Composable
private fun KesKutusu(baslik: String, alt: String, simge: String, birincil: Boolean, etkin: Boolean, m: Modifier, tik: () -> Unit) {
    val sekil = RoundedCornerShape(14.dp)
    val zemin = if (birincil && etkin) Renk.turuncu else Renk.kart2
    val yazi = if (birincil && etkin) Renk.turuncuM else if (etkin) Renk.yazi else Renk.soluk.copy(alpha = 0.6f)
    Column(m.clip(sekil).background(zemin).border(1.dp, if (birincil) Color.Transparent else Renk.cizgi, sekil).clickable(enabled = etkin, onClick = tik).padding(12.dp)) {
        Simge(simge, yazi, 22.dp)
        Text(baslik, color = yazi, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        Text(alt, color = yazi.copy(alpha = 0.75f), fontSize = 11.5.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

/** 4.15: Kesilenler yeni görünüm — üstte nesne kutucukları (yana kayar, seçili = tema renginde çerçeve), altta seçili nesnenin
 *  düzenli ayarları: süre satırı (baş · son · klip boyunca), boyut, simge satırı (gölge · cam fırçası · üste al · sil). Eski liste: Ayarlar › Menü görünümü. */
@Composable
private fun KesilenlerSayfasi(vm: EditorDurum, p: Proje, secili: String?) {
    val n = p.nesneler.firstOrNull { it.id == secili }
    Kart("Kesilenler · ${p.nesneler.size}") {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            p.nesneler.asReversed().forEach { m -> key(m.id) {
                val on = m.id == secili
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp).clip(RoundedCornerShape(12.dp))
                    .clickable { vm.seciliNesne.value = m.id; vm.git(m.basMs + 1) }.padding(bottom = 4.dp)) {
                    val b by produceState<Bitmap?>(null, m.yol) { value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(m.yol)?.let { Medya.olcekle(it, 160) } } }
                    Box(Modifier.size(70.dp).clip(RoundedCornerShape(12.dp)).background(Renk.kart2)
                        .border(if (on) 2.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(12.dp)).padding(5.dp), contentAlignment = Alignment.Center) {
                        b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                        if (m.hareketli) Box(Modifier.align(Alignment.BottomEnd).size(16.dp).clip(CircleShape).background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
                            Simge("klip", Color.White, 10.dp) }
                    }
                    Text(sureOndalik(m.basMs), color = if (on) Renk.turuncu else Renk.soluk, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(top = 4.dp))
                }
            } }
        }
        if (n == null) { Text("Bir nesneye dokun: seçilir, önizlemede çerçevesiyle görünür.", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)); return@Kart }
        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(Renk.cizgi))
        // süre, belirme / solma, belirginlik — tek şerit (5.84; "Baş = şu an · Son = şu an · Klip boyunca" düğmeleri şeridin altında)
        SureNesne(vm, p, n)
        // boyut
        if (n.bagli) TonKaydirici("Boyut", n.kw, 0.05f..2f, 0.01f, Renk.turuncu, { "%${(it * 100).roundToInt()}" }) { v -> vm.nesneDegis(n.id) { it.copy(kw = v) } }
        else TonKaydirici("Boyut", n.olcek, 0.05f..2f, 0.01f, Renk.turuncu, { "%${(it * 100).roundToInt()}" }) { v -> vm.nesneDegis(n.id) { it.copy(olcek = v) } }
        // simge satırı — eşit genişlik, tek hizada
        var firca by remember(n.id) { mutableStateOf(false) }
        var silOnay by remember(n.id) { mutableStateOf(false) }
        LaunchedEffect(silOnay) { if (silOnay) { kotlinx.coroutines.delay(3000); silOnay = false } }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            val w = Modifier.weight(1f)
            if (!n.hareketli) {
                SimgeDugme("yarim", if (n.golge) "Gölge açık" else "Gölge kapalı", w, renk = if (n.golge) Renk.turuncu else Renk.soluk) { vm.nesneDegis(n.id) { it.copy(golge = !it.golge) } }
                SimgeDugme("takip", "Cam fırçası", w) { firca = true }
            }
            SimgeDugme("katman", "En üste", w, etkin = p.nesneler.lastOrNull()?.id != n.id) { vm.nesneOneAl(n.id) }
        }
        // 4.39: giriş · çıkış · bekleme hareketi
        @Composable fun Secim(baslik: String, liste: List<Pair<String, String>>, secili: String, sec: (String) -> Unit) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(baslik, color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.width(58.dp))
                liste.forEach { (k, ad) -> val on = k == secili
                    Text(ad, color = if (on) Renk.turuncuM else Renk.yazi, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        .background(if (on) Renk.turuncu else Renk.kart2).clickable { sec(k) }.padding(horizontal = 12.dp, vertical = 7.dp)) }
            }
        }
        Secim("Giriş", NesneAnim.GIRISLER, n.giris) { v -> vm.nesneDegis(n.id) { it.copy(giris = v) } }
        Secim("Çıkış", NesneAnim.GIRISLER, n.cikis) { v -> vm.nesneDegis(n.id) { it.copy(cikis = v) } }
        Secim("Bekleme", NesneAnim.BEKLEMELER, n.bekleme) { v -> vm.nesneDegis(n.id) { it.copy(bekleme = v) } }
        // 4.37: elektrik tarama ışığı (gövde ve baş çevresinde dönen) — aç/kapat ve renk
        run {   // 4.43: hareketli (videodan kesilen) nesnede de açık
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(if (n.isik) Renk.turuncu else Renk.kart2).clickable { vm.nesneDegis(n.id) { it.copy(isik = !it.isik) } }
                    .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Simge("sihir", if (n.isik) Renk.turuncuM else Renk.yazi, 15.dp)
                    Text(" Elektrik ışık", color = if (n.isik) Renk.turuncuM else Renk.yazi, fontSize = 12.5.sp)
                }
                if (n.isik) Elektrik.RENKLER.forEach { (r, _) ->
                    val on = n.isikRenk == r
                    Box(Modifier.size(28.dp).clip(CircleShape).background(Color(r)).border(if (on) 2.5.dp else 1.dp, if (on) Renk.yazi else Renk.cizgi, CircleShape)
                        .clickable { vm.nesneDegis(n.id) { it.copy(isikRenk = r) } })
                }
            }
        }
        // 4.29: katman işlemleri — devre dışı / kesildiği klibe geri / ekrana sabitle
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            val w = Modifier.weight(1f)
            SimgeDugme(if (n.gizli) "goz" else "gozkapali", if (n.gizli) "Etkinleştir" else "Devre dışı", w, renk = if (n.gizli) Renk.turuncu else Renk.yazi) { vm.nesneGizle(n.id) }
            SimgeDugme("geri", "Klibine gönder", w) { vm.nesneKlibineGonder(n.id) }
            SimgeDugme("cogalt", "Kopyala", w) { vm.nesneCogalt(n.id) }
            SimgeDugme("h_odak", if (n.bagli) "Ekrana sabitle" else "Sabit", w, etkin = n.bagli) { vm.nesneSabitle(n.id) }
            SimgeDugme("sil", if (silOnay) "Emin misin?" else "Sil", w, renk = if (silOnay) Renk.kirmizi else Renk.yazi) { if (silOnay) vm.nesneSil(n.id) else silOnay = true }
        }
        if (firca) CamFircasi(vm, n) { firca = false }
        AcilirNot("Önizlemede: sürükle = taşı · köşe tutamacı ya da iki parmak = büyüt/küçült. Fotoğraftan kesilen nesne arkadaki fotoğrafa yapışıktır; " +
            "o fotoğraf hareketsiz kalır, nesne oynarken ve dışa aktarmada ayarladığın yerde durur.")
    }
}

/** Önizlemede erime: içerik ekran dışı katmanda çizilir, sonra gürültü maskesiyle (DstIn) kırpılır — dışa aktarmadaki maskenin aynısı. */
fun Modifier.erimeMaskesi(aktif: Boolean, k: Float): Modifier = if (!aktif) this else this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val m = Erime.maske(k).asImageBitmap()
        drawImage(m, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(m.width, m.height),
            androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
    }

// ===================================================== RENK (3.49) =====================================================

/** Renk ve ışık: parlaklık, kontrast, doygunluk, sıcaklık, vurgular (patlamayı azalt), gölgeler, ton + 8 bantlı HSL.
 *  Klip bazında; Kart'ın "tümüne uygula" düğmesiyle bütün kliplere. Önce/sonra görüntüsü dışa aktarmayla aynı dönüşüm. */
@Composable
fun PanelRenk(vm: EditorDurum, k: Klip) {
    val ctx = LocalContext.current
    val a = k.renk ?: RenkAyar()
    fun d(f: (RenkAyar) -> RenkAyar) = vm.klipGuncelle { it.copy(renk = f(it.renk ?: RenkAyar()).takeIf { r -> !r.bos }) }
    val kaynak by produceState<Bitmap?>(null, k.uri, k.basMs) { value = withContext(Dispatchers.IO) { Medya.kucukResim(ctx, k, 360) } }
    val sonra by produceState<Bitmap?>(null, kaynak, a) { value = kaynak?.let { b -> withContext(Dispatchers.Default) { RenkLut.uygula(b, a) } } }
    var once by remember { mutableStateOf(false) }
    Kart("Renk ve ışık", hepsine = { vm.hepsine({ it.copy(renk = k.renk) }); vm.mesaj.value = "Renk ayarı tüm kliplere uygulandı" }) {
        (if (once) kaynak else sonra ?: kaynak)?.let { b ->
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black)
                .pointerInput(Unit) { detectTapGestures(onPress = { once = true; tryAwaitRelease(); once = false }) }) {
                Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            // 5.11: açıklama görüntünün üstünde değil, altında
            Text(if (once) "Önce" else "Sonra · basılı tut = önce", color = Renk.soluk, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        // hazır ayarlar
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "Patlamayı azalt" to RenkAyar(vurgular = -0.6f, golgeler = 0.15f, kontrast = -0.05f),
                "Doğal" to RenkAyar(kontrast = 0.08f, doygunluk = 0.1f),
                "Canlı" to RenkAyar(kontrast = 0.15f, doygunluk = 0.35f, vurgular = -0.2f),
                "Sıcak" to RenkAyar(sicaklik = 0.4f, doygunluk = 0.1f),
                "Serin" to RenkAyar(sicaklik = -0.35f),
                "Yeşili canlandır" to RenkAyar(hslDoy = List(8) { if (it == 3 || it == 2) 0.35f else 0f }, hslIsik = List(8) { if (it == 3) 0.1f else 0f }),
                "Sıfırla" to RenkAyar(),
            ).forEachIndexed { j, (ad, r) -> SecimKarti(ad, "", a == r && !(ad == "Sıfırla" && !a.bos), Modifier.width(96.dp), sira = j, simge = "gorunum") { d { r } } }
        }
        Kaydirici("Parlaklık", a.parlaklik, -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(parlaklik = v) } }
        Kaydirici("Kontrast", a.kontrast, -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(kontrast = v) } }
        Kaydirici("Vurgular (patlamayı azalt: sola)", a.vurgular, -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(vurgular = v) } }
        Kaydirici("Gölgeler", a.golgeler, -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(golgeler = v) } }
        Kaydirici("Doygunluk", a.doygunluk, -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(doygunluk = v) } }
        Kaydirici("Sıcaklık", a.sicaklik, -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(sicaklik = v) } }
        Kaydirici("Ton (tüm renkler)", a.ton, -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(ton = v) } }
    }
    Kart("HSL · renk renk", baslangicAcik = false, hepsine = { vm.hepsine({ it.copy(renk = k.renk) }); vm.mesaj.value = "Renk ayarı tüm kliplere uygulandı" }) {
        var b by remember { mutableIntStateOf(3) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            RenkLut.BANT_RENK.forEachIndexed { i, r ->
                val degisti = abs(a.hslTon[i]) + abs(a.hslDoy[i]) + abs(a.hslIsik[i]) > 0.005f
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(r))
                    .border(if (b == i) 3.dp else if (degisti) 1.5.dp else 0.dp, if (b == i) Color.White else Renk.turuncu, CircleShape).clickable { b = i })
            }
        }
        Text(RenkLut.BANT_AD[b], color = Color(RenkLut.BANT_RENK[b]), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        fun L(l: List<Float>, v: Float) = l.toMutableList().also { it[b] = v }
        key(b) {
            Kaydirici("Ton", a.hslTon[b], -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(hslTon = L(it.hslTon, v)) } }
            Kaydirici("Doygunluk", a.hslDoy[b], -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(hslDoy = L(it.hslDoy, v)) } }
            Kaydirici("Işık", a.hslIsik[b], -1f..1f, { "%${(it * 100).roundToInt()}" }) { v -> d { it.copy(hslIsik = L(it.hslIsik, v)) } }
        }
        Not("Ayarlar oynatırken önizlemede ve dışa aktarmada uygulanır; durağan önizleme yukarıdaki önce/sonra görüntüsündedir.")
    }
}


/** 3.88: Yayın › Logo › Büyük logo geçişi — aç/kapat, logo (köşe logosuyla aynı ya da kütüphaneden başka), şekil, plan (kaç kez / ne sıklıkla), yerler. */
@Composable
fun LogoGecisKarti(vm: EditorDurum, p: Proje) {
    val g = p.gecis
    Kart("Büyük logo geçişi", baslangicAcik = g.logo, anahtar = g.logo, anahtarDegis = { v -> vm.logoGecisAc(v) }) {
        AcilirNot("Logo ekranın ortasında arka plandan büyüyerek gelir, ~1,6 sn kalır, izleyiciye doğru büyüyüp kaybolur (toplam 2,8 sn). " +
            "Klip arasına denk gelirse kesme logonun altında kalır; değilse fotoğrafın üstünde belirir. Geçiş türünden (geçiş yok dahil) bağımsızdır.")
        if (!g.logo) { Text("Açmak için sağdaki anahtar.", color = Renk.soluk, fontSize = 12.sp); return@Kart }
        LogoGecisAyari(vm, p)
        Text("Ne zaman", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("bos" to "Baş · orta · son", "orta" to "Yalnız ortada", "aralik" to "Belli arayla", "adet" to "Kaç kez").forEach { (k, ad) ->
                val on = g.logoPlan == k
                Text(ad, color = if (on) Renk.zemin else Renk.yazi, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(16.dp))
                    .background(if (on) Renk.yazi else Renk.kart2).border(1.dp, if (on) Renk.yazi else Renk.cizgi, RoundedCornerShape(16.dp))
                    .clickable { vm.gecisDegis { it.copy(logoPlan = k) } }.padding(horizontal = 14.dp, vertical = 7.dp))
            }
        }
        if (g.logoPlan == "aralik") {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15, 20, 30, 45, 50, 60, 90, 120).forEach { s ->
                    val on = g.logoAralikSn == s
                    Text("$s sn", color = if (on) Renk.turuncuM else Renk.yazi, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(16.dp))
                        .background(if (on) Renk.turuncu else Renk.kart2).clickable { vm.gecisDegis { it.copy(logoAralikSn = s) } }.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
        }
        if (g.logoPlan == "adet") {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Kaç kez", color = Renk.yazi, fontSize = 13.sp, modifier = Modifier.weight(1f))
                SimgeDugme("eksi", "Azalt", etkin = g.logoAdet > 1, renk = Renk.turuncu) { vm.gecisDegis { it.copy(logoAdet = (it.logoAdet - 1).coerceAtLeast(1)) } }
                Text("${g.logoAdet}", color = Renk.yazi, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp))
                SimgeDugme("ekle", "Artır", etkin = g.logoAdet < 12, renk = Renk.turuncu) { vm.gecisDegis { it.copy(logoAdet = (it.logoAdet + 1).coerceAtMost(12)) } }
            }
        }
        AnahtarSatiri("Klip arasına denk getir (±3 sn)", g.logoYakala) { v -> vm.gecisDegis { it.copy(logoYakala = v) } }
        // yerler: dokun = o yerin 1 sn öncesinden oynat
        val anlar = p.logoGecisAnlari()
        Text(if (anlar.isEmpty()) "Bu plana uyan yer yok (video kısa olabilir)." else "${anlar.size} yerde · dokun = izle", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            anlar.forEach { t ->
                val sn = t / 1000
                Text(String.format(TR, "%d:%02d", sn / 60, sn % 60), color = Renk.turuncu, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Renk.turuncu.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).clickable { vm.logoGecisGoster(t) }.padding(horizontal = 11.dp, vertical = 6.dp))
            }
        }
    }
}

/** 3.82: logo geçişi ayarı — kütüphaneden logo, şekil, ilkini göster. */
@Composable
private fun LogoGecisAyari(vm: EditorDurum, p: Proje) {
    val kutup by LogoKutup.ogeler.collectAsState()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { LogoKutup.yukle() } }
    Text("Logo", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
    if (kutup.isEmpty()) Text("Kütüphanede logo yok. Yukarıdaki kütüphaneden yükle (köşeye koyman gerekmez).", color = Renk.soluk, fontSize = 12.sp)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // 3.88: köşe logosuyla aynı (köşe logosu değişirse geçiş de değişir)
        p.logo?.yol?.takeIf { it.isNotEmpty() }?.let { ky ->
            val on = g0(p).logoYol.isEmpty()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).border(if (on) 2.5.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(12.dp))
                    .clickable { vm.gecisDegis { it.copy(logoYol = "") } }.padding(4.dp)) { LogoResmi(ky, Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp))) }
                Text("Köşedeki", color = if (on) Renk.turuncu else Renk.soluk, fontSize = 10.sp)
            }
        }
        kutup.forEach { k ->
            val on = p.gecis.logoYol == k.yol
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).border(if (on) 2.5.dp else 1.dp, if (on) Renk.yazi else Renk.cizgi, RoundedCornerShape(12.dp))
                .clickable { vm.gecisDegis { it.copy(logoYol = k.yol) } }.padding(4.dp)) { LogoResmi(k.yol, Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp))) }
        }
    }
    Text("Şekil", color = Renk.soluk, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LogoGecis.SEKILLER.forEach { (k, ad) ->
            val on = p.gecis.logoSekil == k
            Text(ad, color = if (on) Renk.zemin else Renk.yazi, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(16.dp))
                .background(if (on) Renk.yazi else Renk.kart2).border(1.dp, if (on) Renk.yazi else Renk.cizgi, RoundedCornerShape(16.dp))
                .clickable { vm.gecisDegis { it.copy(logoSekil = k) } }.padding(horizontal = 14.dp, vertical = 7.dp))
        }
    }
}
private fun g0(p: Proje) = p.gecis

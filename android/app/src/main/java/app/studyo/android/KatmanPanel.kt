package app.studyo.android

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private fun turSimge(t: String) = when (t) { "metin" -> "metin"; "gorsel" -> "kapak"; "cikartma" -> "yildiz"; "ses" -> "nota"; else -> "katman" }
private fun turAdi(t: String) = when (t) { "metin" -> "Metin"; "gorsel" -> "Görsel"; "cikartma" -> "Çıkartma"; "ses" -> "Ses"; else -> t }

/** Katman bölümü: ekle · zaman çizelgesi (sıra, başlangıç/bitiş) · seçili katmanın ayarları. */
@Composable
fun PanelKatmanlar(vm: EditorDurum, p: Proje, takipAc: () -> Unit = {}, arkaAc: () -> Unit = {}, sayfa: String? = null, misafirAc: ((String, String, String?) -> Unit)? = null) {
    val gorselSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { vm.katmanGorselEkle(it) }
    val sesSec = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.katmanSesEkle(it) } }
    var cikartmaAcik by remember { mutableStateOf(false) }
    var logoAcik by remember { mutableStateOf(false) }
    val secId by vm.seciliKatman.collectAsState()
    val konum by vm.konum.collectAsState()

    if (p.klipler.isEmpty()) {
        Text("Önce en az bir klip ekle; katmanlar videonun üstüne yerleşir.", color = Renk.soluk, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
        return
    }
    val secYazi = p.katmanlar.firstOrNull { it.id == secId && it.tur == "metin" }
    // 4.13: Katman alt sayfaları (sayfa = null → eski tek sayfa düzeni, değişmeden)
    if (sayfa != null) {
        if (sayfa == "kekle") Kart("Katman ekle") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val g = Modifier.width(68.dp)
                SimgeDugme("kapak", "Görsel", g, renk = tonRenk(1, "")) { gorselSec.launch(arrayOf("image/*")) }
                SimgeDugme("logo", "Logo", g, renk = tonRenk(2, "")) { logoAcik = true }
                SimgeDugme("yildiz", "Çıkartma", g, renk = tonRenk(3, "")) { cikartmaAcik = true }
                SimgeDugme("nota", "Ses", g, renk = tonRenk(4, "")) { sesSec.launch(arrayOf("audio/*")) }
                SimgeDugme("sessiz", "Sesi ayır", g, renk = tonRenk(5, "")) { vm.sesiAyir() }   // 4.17: seçili video klibin sesi ayrı katman
            }
            // yazı ve takip yazısı Metin bölümünde: aynı sayfa burada açılır (alttaki Katman menüsü yerinde kalır)
            if (misafirAc != null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (secYazi != null) BaglantiCipi("Seçili yazıyı düzenle", "degistir") { misafirAc("metin", "yazi", "ekle") }
                BaglantiCipi("Yazı ve hazır yazılar", "metin") { misafirAc("metin", "yazi", "ekle") }
                BaglantiCipi("Takip yazısı", "takip") { misafirAc("metin", "takip", null) }
                BaglantiCipi("Arkada yazı", "arkada") { misafirAc("metin", "arkada", null) }   // 5.56
            }
            AcilirNot("Yeni katman oynatıcının bulunduğu andan başlar, kısa süre kalır ve solarak biter. Önizlemede katmana dokun = seç · sürükle = taşı · iki parmak = büyüt/döndür. Seçili katmanın ayarları ve sırası: Katmanlar.")
        }
        if (sayfa == "kekle") p.katmanlar.firstOrNull { it.id == secId && it.tur != "metin" }?.let { KatmanAyarlari(vm, p, it, konum) }
        if (sayfa == "kses") {
            if (p.katmanlar.isEmpty() && p.muzik == null && p.sesler.isEmpty()) Text("Henüz katman ya da müzik yok. Ekle sayfasından katman ekle.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
            TumKatmanlar(vm, p)
        }
        if (sayfa == "katmanlar") p.katmanlar.firstOrNull { it.id == secId }?.let { o ->
            if (o.tur == "metin" && misafirAc != null) Row(Modifier.padding(top = 4.dp)) { BaglantiCipi("Yazıyı düzenle", "degistir") { misafirAc("metin", "yazi", "ekle") } }
            KatmanAyarlari(vm, p, o, konum)
        }
    } else {
    Kart(if (secYazi != null) "Yazıyı düzenle" else "Katman ekle") {
        // 3.75: yazı ekleme ve düzenleme aynı kartta (ayrı pencere yok); stile dokun = seçili yazı o stile geçer
        if (secYazi != null) YaziDuzenleBlok(vm, secYazi)
        // tek sıra, sağa kayar
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val g = Modifier.width(68.dp)
            SimgeDugme("metin", "Yazı ekle", g, renk = tonRenk(0, "")) { vm.katmanMetinEkle() }
            SimgeDugme("takip", "Takip yazısı", g, renk = tonRenk(5, "")) { takipAc() }
            SimgeDugme("arkada", "Arkada yazı", g, renk = tonRenk(6, "")) { arkaAc() }   // 5.56
            SimgeDugme("kapak", "Görsel", g, renk = tonRenk(1, "")) { gorselSec.launch(arrayOf("image/*")) }
            SimgeDugme("logo", "Logo", g, renk = tonRenk(2, "")) { logoAcik = true }
            SimgeDugme("yildiz", "Çıkartma", g, renk = tonRenk(3, "")) { cikartmaAcik = true }
            SimgeDugme("nota", "Ses", g, renk = tonRenk(4, "")) { sesSec.launch(arrayOf("audio/*")) }
        }
        Text("Hazır yazılar", color = Renk.soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        HazirYazilar(vm)
        AcilirNot("Yeni katman oynatıcının bulunduğu andan başlar, kısa süre kalır ve solarak biter; sonunu çizelgede ucundan çekerek ya da \"Sonu = şimdi\" ile ayarlarsın. Önizlemede katmana dokun = seç · sürükle = taşı · iki parmak = büyüt/döndür.")
    }

    p.katmanlar.firstOrNull { it.id == secId }?.let { KatmanAyarlari(vm, p, it, konum) }
    TumKatmanlar(vm, p)
    // 3.45: fotoğraftan / videodan nesne kesme Katmanlar'da da (Düzenle › Nesne ile aynı panel)
    var nesneAcik by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(p.nesneler.isNotEmpty()) }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(Renk.kart).clickable { nesneAcik = !nesneAcik }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Simge("makas", Renk.turuncu, 16.dp); Spacer(Modifier.width(8.dp))
        Text("Nesne kes · fotoğraf / video${if (p.nesneler.isNotEmpty()) " · ${p.nesneler.size}" else ""}", color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        GizleGosterDugmesi(nesneAcik, Renk.turuncu) { nesneAcik = !nesneAcik }   // 3.57
    }
    if (nesneAcik) PanelNesne(vm, p)
    }

    if (cikartmaAcik) AlertDialog(
        onDismissRequest = { cikartmaAcik = false },
        title = { Text("Çıkartma") },
        text = {
            Column {
                KatmanCizim.CIKARTMALAR.chunked(6).forEach { satir ->
                    Row(Modifier.fillMaxWidth()) {
                        satir.forEach { e ->
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable { vm.katmanCikartmaEkle(e); cikartmaAcik = false },
                                contentAlignment = Alignment.Center) { Text(e, fontSize = 26.sp) }
                        }
                        repeat(6 - satir.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { cikartmaAcik = false }) { Text("Kapat") } },
    )
    if (logoAcik) {
        val kutup by LogoKutup.ogeler.collectAsState()
        LaunchedEffect(Unit) { withContext(Dispatchers.IO) { LogoKutup.yukle() } }
        AlertDialog(
            onDismissRequest = { logoAcik = false },
            title = { Text("Kütüphaneden logo") },
            text = {
                if (kutup.isEmpty()) Text("Kütüphanede logo yok. Yayın › Logo bölümünden yükleyebilirsin.")
                else Column {
                    kutup.chunked(4).forEach { satir ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            satir.forEach { k ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { vm.katmanLogoEkle(k); logoAcik = false }.padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    LogoResmi(k.yol, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)))
                                    Text(k.ad, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            repeat(4 - satir.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { logoAcik = false }) { Text("Kapat") } },
        )
    }
}

@Composable
private fun KatSlider(etiket: String, deger: Float, aralik: ClosedFloatingPointRange<Float>, yazi: (Float) -> String, etkin: Boolean, bitti: (Float) -> Unit) {
    var v by remember(deger) { mutableFloatStateOf(deger) }
    if (Duzen.kutulu) {   // 5.06: ad solda, değer rozette; boyutta A− / A+
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(etiket, color = Renk.soluk, fontSize = 14.sp, modifier = Modifier.weight(1f)); DegerRozet(yazi(v))
        }
        val harf = etiket == "Boyut"
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (harf) Text("A−", color = Renk.soluk, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
            InceSlider(value = v, onValueChange = { v = it }, valueRange = aralik, enabled = etkin, onValueChangeFinished = { bitti(v) }, modifier = Modifier.weight(1f))
            if (harf) Text("A+", color = Renk.soluk, fontSize = 17.sp, modifier = Modifier.padding(start = 8.dp))
        }
        return
    }
    Etiketli(etiket, yazi(v))
    InceSlider(value = v, onValueChange = { v = it }, valueRange = aralik, enabled = etkin, onValueChangeFinished = { bitti(v) })
}

/** Seçili katmanın ayarları. Kilitliyken yalnız kilit açılabilir. */
@Composable
private fun KatmanAyarlari(vm: EditorDurum, p: Proje, o: KatmanOge, konum: Long) {
    val e = !o.kilitli
    fun d(f: (KatmanOge) -> KatmanOge) = vm.katmanDegis(o.id, f)
    Kart("Seçili katman · ${turAdi(o.tur)}") {
        if (o.kilitli) Text("Kilitli: değiştirmek için çizelgenin üstündeki “Kilidi aç”a dokun.", color = Renk.turuncu, fontSize = 12.sp)
        val kt = Duzen.kutulu   // 5.06: kutuluda Zaman ayrı çerçeveli bölüm, değerler tema renginde rozet, simgeler beyaz
        IcKutu {
        if (kt) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Zaman", color = Renk.soluk, fontSize = 14.sp, modifier = Modifier.weight(1f))
            DegerRozet("${sureOndalik(o.basMs)} – ${sureOndalik(o.sonMs)}", vurgulu = true); Spacer(Modifier.width(6.dp))
            DegerRozet(sureOndalik(o.sonMs - o.basMs), vurgulu = true, simge = "sure")
        } else Etiketli("Zaman", "${sureOndalik(o.basMs)} – ${sureOndalik(o.sonMs)}  ·  ${sureOndalik(o.sonMs - o.basMs)}")
        if (o.tur != "metin") KlipBagi(vm, o)   // 3.76 (yazılarda üstteki yazı kartında)
        Row(Modifier.fillMaxWidth().padding(top = if (kt) 8.dp else 2.dp)) {
            fun tr(i: Int) = if (kt) Renk.yazi else tonRenk(i, "")
            SimgeDugme("basa", "Başı = şimdi", Modifier.weight(1f), renk = tr(0), etkin = e && konum < o.sonMs - 300) { d { it.copy(basMs = konum.coerceAtLeast(0)) } }
            SimgeDugme("sonraki", "Sonu = şimdi", Modifier.weight(1f), renk = tr(1), etkin = e && konum > o.basMs + 300) { d { it.copy(sonMs = konum.coerceAtMost(p.toplamMs)) } }
            SimgeDugme("oynat", "Başına git", Modifier.weight(1f), renk = tr(2)) { vm.git(o.basMs) }
            SimgeDugme("kadraj", "Tüm video", Modifier.weight(1f), renk = tr(3), etkin = e) { d { vm.katmanAralik(it, "tum") } }
        }
        }
        // 3.46: katman altyazısı (katmanın altında, onunla birlikte taşınır)
        if (o.tur != "ses") {
            var ay by remember(o.id) { mutableStateOf(o.altyazi) }
            OutlinedTextField(ay, { ay = it; d { k -> k.copy(altyazi = it) } }, enabled = e, label = { Text("Altyazı (katmanın altında)") },
                maxLines = 2, modifier = Modifier.fillMaxWidth().padding(top = if (kt) 10.dp else 4.dp),
                shape = RoundedCornerShape(if (kt) 16.dp else 4.dp),
                leadingIcon = if (kt) ({ Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Renk.turuncu.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Simge("metin", Renk.turuncu, 18.dp) } }) else null)
        }
        IcKutu {
        UcDugmeleri(vm, o)   // 3.50: baş/son ± 0,5 sn
        // otomatik baş/son (3.43): tek dokunuşla
        if (kt) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(Renk.cizgi))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KucukHap("klip", "Bu klip boyunca", Modifier.weight(1f), e) { d { vm.katmanAralik(it, "klip") } }
                KucukHap("sonraki", "Şimdiden sona", Modifier.weight(1f), e) { d { vm.katmanAralik(it, "sona") } }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KucukHap("basa", "Baştan şimdiye", Modifier.weight(1f), e) { d { vm.katmanAralik(it, "basa") } }
                if (o.tur == "ses") KucukHap(if (o.ses <= 0.001f) "sessiz" else "ses", if (o.ses <= 0.001f) "Sesi aç" else "Sessiz", Modifier.weight(1f), e) { d { it.copy(ses = if (it.ses <= 0.001f) 1f else 0f) } }
                else KucukHap("gorunum", if (o.gizli) "Göster" else "Gizle", Modifier.weight(1f), e, secili = o.gizli) { d { it.copy(gizli = !it.gizli) } }
            }
        } else
        Row(Modifier.fillMaxWidth()) {
            SimgeDugme("klip", "Bu klip boyunca", Modifier.weight(1f), renk = tonRenk(4, ""), etkin = e) { d { vm.katmanAralik(it, "klip") } }
            SimgeDugme("sonraki", "Şimdiden sona", Modifier.weight(1f), renk = tonRenk(5, ""), etkin = e) { d { vm.katmanAralik(it, "sona") } }
            SimgeDugme("basa", "Baştan şimdiye", Modifier.weight(1f), renk = tonRenk(6, ""), etkin = e) { d { vm.katmanAralik(it, "basa") } }
            if (o.tur == "ses") SimgeDugme(if (o.ses <= 0.001f) "sessiz" else "ses", if (o.ses <= 0.001f) "Sesi aç" else "Sessiz", Modifier.weight(1f), renk = tonRenk(7, ""), etkin = e) {
                d { it.copy(ses = if (it.ses <= 0.001f) 1f else 0f) } }
            else SimgeDugme("gorunum", if (o.gizli) "Göster" else "Gizle", Modifier.weight(1f), renk = tonRenk(7, ""), etkin = e) { d { it.copy(gizli = !it.gizli) } }
        }

        when (o.tur) {
            "metin" -> Text("Yazı, stil ve renk üstteki yazı kartında.", color = Renk.soluk, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))   // 3.75: tek yazı kartı
            "ses" -> {
                KatSlider("Ses seviyesi", o.ses, 0f..1.5f, { "%${(it * 100).roundToInt()}" }, e) { v -> d { it.copy(ses = v) } }
                Etiketli("Hız", "${o.hiz}×")
                // 5.29 (Ahmet): 1,1 ve 1,2 de olsun — iki satır, 4'er (boş hücre yok)
                listOf(0.5f, 0.75f, 1f, 1.1f, 1.2f, 1.25f, 1.5f, 2f).chunked(4).forEachIndexed { sat, satir -> Row(Modifier.fillMaxWidth()) {
                    satir.forEachIndexed { jj, h -> val j = sat * 4 + jj
                        SecimKarti("${h}×", "", o.hiz == h, Modifier.weight(1f), etkin = e, sira = j, simge = "hareket") {
                            d { k ->
                                // hız değişince süre, kaynağın yettiği kadarla sınırlanır
                                val enUzun = if (k.kaynakSureMs > 0) ((k.kaynakSureMs - k.kaynakBasMs) / h).toLong() else Long.MAX_VALUE
                                k.copy(hiz = h, sonMs = minOf(k.sonMs, k.basMs + enUzun).coerceAtLeast(k.basMs + 300))
                            }
                        }
                    }
                } }
                if (o.kaynakSureMs > 1000) KatSlider("Sesin başladığı yer", o.kaynakBasMs.toFloat(), 0f..(o.kaynakSureMs - 500).toFloat(), { sureOndalik(it.toLong()) }, e) { v ->
                    d { it.copy(kaynakBasMs = v.toLong()) }
                }
                AcilirNot("Önizlemede ses en çok %100 duyulur; %100 üstü dışa aktarmada uygulanır.")
            }
        }
        }   // IcKutu (5.06)

        if (o.gorsel) {
            val (mn, mx) = if (o.tur == "metin") 0.02f to 0.3f else 0.03f to 1.5f
            KatSlider("Boyut", o.olcek, mn..mx, { "%${(it * 100).roundToInt()}" }, e) { v -> d { it.copy(olcek = v) } }
            KatSlider("Döndür", o.aci, -180f..180f, { "${it.roundToInt()}°" }, e) { v -> d { it.copy(aci = v) } }
            KatSlider("Opaklık", o.opaklik, 0.05f..1f, { "%${(it * 100).roundToInt()}" }, e) { v -> d { it.copy(opaklik = v) } }
            Row(Modifier.fillMaxWidth()) {
                SimgeDugme("kadraj", "Ortala", Modifier.weight(1f), renk = tonRenk(4, ""), etkin = e) { d { it.copy(x = 0.5f, y = 0.5f) } }
                SimgeDugme("yinele", "Düz (0°)", Modifier.weight(1f), renk = tonRenk(5, ""), etkin = e) { d { it.copy(aci = 0f) } }
                SimgeDugme("gerial", "Boyut sıfırla", Modifier.weight(1f), renk = tonRenk(6, ""), etkin = e) {
                    d { it.copy(olcek = when (it.tur) { "metin" -> 0.08f; "cikartma" -> 0.16f; else -> 0.35f }) }
                }
            }
            Etiketli("Giriş / çıkış", "")
            Row(Modifier.fillMaxWidth()) {
                listOf("yok" to "Yok", "solma" to "Solma", "kay" to "Kayma", "buyu" to "Büyüme", "zipla" to "Zıplama").forEachIndexed { j, (k, ad) ->
                    SecimKarti(ad, "", o.anim == k, Modifier.weight(1f), etkin = e, sira = j,
                        simge = when (k) { "yok" -> "kapat"; "solma" -> "gorunum"; "kay" -> "yukle"; "buyu" -> "kadraj"; else -> "yildiz" }) { d { it.copy(anim = k) } }
                }
            }
            if (o.tur != "metin") {
                Etiketli("Filtre", "")
                Row(Modifier.fillMaxWidth()) {
                    listOf("yok" to "Yok", "sb" to "S/B", "sepya" to "Sepya", "canli" to "Canlı", "soguk" to "Soğuk", "sicak" to "Sıcak").forEachIndexed { j, (k, ad) ->
                        SecimKarti(ad, "", o.filtre == k, Modifier.weight(1f), etkin = e, sira = j, simge = if (k == "yok") "kapat" else "gorunum") { d { it.copy(filtre = k) } }
                    }
                }
            }
            if (o.tur == "gorsel") Kart("Kırp", baslangicAcik = false) {
                KatSlider("Soldan", o.kirpL, 0f..0.45f, { "%${(it * 100).roundToInt()}" }, e) { v -> d { it.copy(kirpL = v) } }
                KatSlider("Sağdan", o.kirpR, 0f..0.45f, { "%${(it * 100).roundToInt()}" }, e) { v -> d { it.copy(kirpR = v) } }
                KatSlider("Üstten", o.kirpT, 0f..0.45f, { "%${(it * 100).roundToInt()}" }, e) { v -> d { it.copy(kirpT = v) } }
                KatSlider("Alttan", o.kirpB, 0f..0.45f, { "%${(it * 100).roundToInt()}" }, e) { v -> d { it.copy(kirpB = v) } }
            }
        }

    }
}

/** Popüler yazı örnekleri (3.42): dokun = oynatıcının olduğu andan kısa süreli yazı ekle (sonra metni düzenlenir). */
private data class HazirYazi(val ad: String, val stil: String, val metin: String, val x: Float, val y: Float, val olcek: Float, val sure: Long, val renk: Long)

@Composable
private fun HazirYazilar(vm: EditorDurum, duz: Boolean = true, hareketli: Boolean = true) {
    val bugun = remember { java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale("tr")).format(java.util.Date()) }
    val pp by vm.proje.collectAsState(); val sId by vm.seciliKatman.collectAsState()
    val secO = pp.katmanlar.firstOrNull { it.id == sId && it.tur == "metin" }
    /** 3.75: yazı seçiliyse aynı yazı bu stile geçer (metin ve yer korunur); değilse yeni yazı eklenir. */
    fun uygula(h: HazirYazi, anim: String) {
        val o = secO
        if (o != null && !o.kilitli) {
            vm.katmanDegis(o.id) { it.copy(stil = h.stil, renk = h.renk, olcek = h.olcek, ad = h.ad,
                anim = when { KatmanCizim.hareketliStil(h.stil) -> "yok"; h.stil == "kanca" -> "pop"; it.anim == "yok" || it.anim == "pop" -> "kay"; else -> it.anim }) }
            vm.mesaj.value = "Stil: ${h.ad}"
        } else {
            vm.katmanMetinEkle(h.stil, h.metin, h.sure, h.x, h.y, h.olcek, anim = anim, ad = h.ad)
            vm.katmanDegis(vm.seciliKatman.value ?: "") { it.copy(renk = h.renk) }
        }
    }
    val l = remember(bugun) { listOf(
        HazirYazi("Konum", "konum", "Kabataş, Ordu\nKaradeniz", 0.3f, 0.84f, 0.055f, 3500, 0xFFF5A524),
        HazirYazi("Başlık", "baslik", "Başlık yazın\n$bugun", 0.5f, 0.5f, 0.085f, 3000, 0xFFF5A524),
        HazirYazi("Alt bant", "altbant", "Ad Soyad\nAçıklama", 0.3f, 0.82f, 0.055f, 4000, 0xFF2EC5D3),
        HazirYazi("Etiket", "etiket", "Doğa", 0.18f, 0.14f, 0.05f, 3000, 0xFF86C06E),
        HazirYazi("Tarih", "etiket", bugun, 0.78f, 0.12f, 0.045f, 3000, 0xFFFFFFFF),
        HazirYazi("Yer adı", "konum", "Yayla yolu", 0.5f, 0.15f, 0.05f, 3000, 0xFFFF6B6B),
        HazirYazi("Kanca", "kanca", "Sonuna kadar izle!\nBu manzarayı kaçırma", 0.5f, 0.5f, 0.07f, 3000, 0xFFFFFFFF),   // 3.75
        HazirYazi("Düz", "duz", "Yazınız", 0.5f, 0.5f, 0.075f, 3000, 0xFFFFFFFF),
    ) }
    if (duz) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        l.forEach { h ->
            val v = Color(if (h.renk == 0xFFFFFFFFL) 0xFFF5A524 else h.renk)
            val ilk = h.metin.substringBefore('\n')
            val on = secO != null && secO.stil == h.stil && secO.renk == h.renk
            val kt = Duzen.kutulu   // 5.05: büyük kutu kartlar, seçili tema renginde
            val ks = RoundedCornerShape(if (kt) 14.dp else 10.dp)
            Column(Modifier.width(if (kt) 136.dp else 96.dp).clip(ks)
                .background(if (kt) (if (on) Renk.turuncu.copy(alpha = 0.12f) else Renk.kart2.copy(alpha = 0.55f)) else Color(0xFF1B242D))
                .border(if (on) (if (kt) 1.8.dp else 2.dp) else if (kt) 1.dp else 0.5.dp, if (on) (if (kt) Renk.turuncu else Color.White) else if (kt) Renk.cizgi else v.copy(alpha = 0.6f), ks)
                .clickable { uygula(h, "kay") }
                .padding(if (kt) 10.dp else 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // 5.10: açık temada örnek, video gibi koyu bir zeminde (beyaz yazılar görünsün)
                Box(Modifier.fillMaxWidth().height(if (kt) 50.dp else 34.dp).then(if (Renk.acik) Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF30343A)) else Modifier)
                    .then(if (kt) Modifier.graphicsLayer { scaleX = 1.3f; scaleY = 1.3f } else Modifier), contentAlignment = Alignment.Center) {
                    when (h.stil) {
                        "konum" -> Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xD9121A22)).padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(v)); Spacer(Modifier.width(4.dp))
                            Text(ilk, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        "altbant" -> Row(Modifier.height(18.dp)) { Box(Modifier.width(3.dp).fillMaxHeight().background(v))
                            Text(ilk, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.background(Color(0xE6121A22)).padding(horizontal = 4.dp)) }
                        "kanca" -> Text(ilk, color = Color(0xFFFFD27A), fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x8C000000)).padding(horizontal = 6.dp, vertical = 3.dp))
                        "etiket" -> Text(ilk.uppercase(), color = Color(0xFF121A22), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(v).padding(horizontal = 7.dp, vertical = 2.dp))
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(ilk, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Box(Modifier.width(26.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(v)) }
                    }
                }
                Text(h.ad, color = Renk.soluk, fontSize = if (Duzen.kutulu) 13.sp else 10.sp, modifier = Modifier.padding(top = if (Duzen.kutulu) 6.dp else 2.dp))
            }
        }
    }
    // 3.64: hareketli yazılar (Ahmet'in örneği: turuncu kareden sağa açılan alıntı) — farklı renkler; renk sonra Renk ayarından değişir
    if (!hareketli) return
    if (duz) Text("Hareketli ve şablon yazılar", color = if (Duzen.kutulu) Renk.yazi else Renk.soluk, fontSize = if (Duzen.kutulu) 16.sp else 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = if (Duzen.kutulu) 18.dp else 10.dp, bottom = if (Duzen.kutulu) 8.dp else 4.dp))
    val hl = remember { listOf(
        HazirYazi("Alıntı açılır", "acilan", "tam sertifikalı organik ürünler", 0.5f, 0.72f, 0.042f, 4000, 0xFFF08A24),
        HazirYazi("Alıntı · mavi", "acilan", "doğanın kalbinden", 0.5f, 0.72f, 0.042f, 4000, 0xFF27D3FF),
        HazirYazi("Kayan şerit", "serit", "BUGÜN YAYLADAYIZ\nKabataş, Ordu", 0.38f, 0.8f, 0.055f, 4000, 0xFFE53935),
        HazirYazi("Şerit · yeşil", "serit", "TAZE FINDIK\nyeni sezon", 0.38f, 0.8f, 0.055f, 4000, 0xFF1FA855),
        HazirYazi("Daktilo", "daktilo", "Sabahın ilk ışıkları…", 0.5f, 0.2f, 0.05f, 4500, 0xFF4CC38A),
        HazirYazi("Çift kutu", "ciftkutu", "Şefin Doğası\nKaradeniz mutfağı", 0.36f, 0.82f, 0.055f, 4000, 0xFF7E57C2),
        HazirYazi("Çift kutu · turuncu", "ciftkutu", "Bölüm 1\nHasat zamanı", 0.36f, 0.82f, 0.055f, 4000, 0xFFF5A524),
        HazirYazi("Altı çizili", "altcizgi", "YAYLA YOLU\nhaziran 2026", 0.5f, 0.45f, 0.08f, 4000, 0xFFFFD400),
        // 3.91: şablon yazılar (giriş başlığındaki stillerin aynısı; satırları Enter ile ayır)
        HazirYazi("Beyaz eğik kutu", "r_bugun", "Bugün\nyaylaya dönüş", 0.5f, 0.3f, 0.055f, 4000, 0xFFFFFFFF),
        HazirYazi("Ateş balon", "r_baloncuk", "Kabataş\nBUGÜN", 0.5f, 0.3f, 0.055f, 4000, 0xFFFF7A1A),
        HazirYazi("Menü bandı", "r_menu", "Bugün\nözel\nmenü", 0.5f, 0.3f, 0.055f, 4000, 0xFFFFD60A),
        HazirYazi("Canlı bant", "r_canli", "Fındık\ncanlı yayın", 0.5f, 0.3f, 0.055f, 4000, 0xFFFF5A1F),
        HazirYazi("Sarı-beyaz italik", "r_cuma", "Taze\nfındık\nyeni sezon", 0.5f, 0.3f, 0.055f, 4000, 0xFFFFD60A),
        HazirYazi("Yıpranmış", "r_hikaye", "Kısa hikâye", 0.5f, 0.3f, 0.055f, 4000, 0xFF111111),
        HazirYazi("Fırça manşet", "r_firca", "İş Çıkışında\nBisikletle\nKampa Kaçtım\n3", 0.5f, 0.3f, 0.055f, 4000, 0xFFFFD21A),
        HazirYazi("Fırça el yazısı", "r_firca_k", "İş Çıkışında\nBisikletle\nKampa Kaçtım\n3", 0.5f, 0.3f, 0.055f, 4000, 0xFFFFD21A),   // 5.51
        HazirYazi("Fırça el yazısı · kalın", "r_firca_k2", "İş Çıkışında\nBisikletle\nKampa Kaçtım\n3", 0.5f, 0.3f, 0.055f, 4000, 0xFFFFD21A),   // 5.47: son satır sayıysa büyük kırmızı numara
    ) }
    // 3.92: seçili şablon yazının efekt sesi (parçalar gelirken vuuş · pop)
    if (secO != null && secO.stil.startsWith("r_")) AnahtarSatiri("Efekt sesi (parçalar gelirken)", secO.efektSes) { v -> vm.katmanDegis(secO.id) { it.copy(efektSes = v) } }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        hl.forEach { h ->
            val ornek = remember(h) { KatmanOge(tur = "metin", metin = h.metin, stil = h.stil, renk = h.renk, olcek = h.olcek * 1.6f) }
            val bmp by produceState<android.graphics.Bitmap?>(null, h) { value = withContext(Dispatchers.Default) { KatmanCizim.bitmap(ornek, 360, 640) } }
            val on = secO != null && secO.stil == h.stil && secO.renk == h.renk
            val kt = Duzen.kutulu
            val ks = RoundedCornerShape(if (kt) 14.dp else 10.dp)
            Column(Modifier.width(if (kt) 168.dp else 120.dp).clip(ks)
                .background(if (kt) (if (on) Renk.turuncu.copy(alpha = 0.12f) else Renk.kart2.copy(alpha = 0.55f)) else Color(0xFF2A2F35))
                .border(if (on) (if (kt) 1.8.dp else 2.dp) else if (kt) 1.dp else 0.5.dp, if (on) (if (kt) Renk.turuncu else Color.White) else if (kt) Renk.cizgi else Color(h.renk).copy(alpha = 0.6f), ks)
                .clickable { uygula(h, "yok") }
                .padding(if (kt) 10.dp else 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(if (kt) 66.dp else 46.dp).then(if (Renk.acik) Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF30343A)) else Modifier), contentAlignment = Alignment.Center) {
                    bmp?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                }
                Text(h.ad, color = Renk.soluk, fontSize = if (Duzen.kutulu) 13.sp else 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (Duzen.kutulu) 6.dp else 2.dp))
            }
        }
    }
}

/** Tüm katmanlar (3.43): müzik ve her katman tek satırda — ses/opaklık düzeyi, kapat/aç, tek dokunuşla tüm video. */
@Composable
private fun TumKatmanlar(vm: EditorDurum, p: Proje) {
    if (p.katmanlar.isEmpty() && p.muzik == null && p.sesler.isEmpty()) return
    Kart("Ses ve görünürlük · tümü") {
        p.muzik?.let { m ->
            HizliSatir("nota", "Müzik · ${m.ad.ifBlank { "parça" }}", Color(0xFF4CC38A), m.ses, 0f..1f, m.ses <= 0.001f, "Ses",
                kapat = { vm.muzikDegis { it.copy(ses = if (it.ses <= 0.001f) 0.5f else 0f) } }, tum = null) { v -> vm.muzikDegis { it.copy(ses = v) } }
            AnahtarSatiri("Videoda ses varken müziği otomatik kıs", m.otoKis) { v -> vm.muzikDegis { it.copy(otoKis = v) } }
        }
        // 4.67: seslendirme kayıtları da burada (önceden yalnız Ses › Seslendirme › Kayıtlar'daydı) — sessize al, ses düzeyi, sil
        for (sk in p.sesler) key("ses_" + sk.id) {
            HizliSatir("mikrofon", "Seslendirme · ${sureYaz(sk.basMs)} → ${sureYaz(sk.basMs + sk.sureMs)}", Color(0xFFEF5350), sk.ses, 0f..1.5f, sk.ses <= 0.001f, "Ses",
                kapat = { vm.sesDegis(sk.id) { it.copy(ses = if (it.ses <= 0.001f) 1f else 0f) } }, tum = null,
                sec = { vm.git(sk.basMs) }, sil = { vm.sesSil(sk.id); vm.mesaj.value = "Seslendirme silindi · geri al ile döner" }) { v -> vm.sesDegis(sk.id) { it.copy(ses = v) } }
        }
        for (o in p.katmanlar.asReversed()) key(o.id) {
            val ses = o.tur == "ses"
            val ad = (if (o.satirGizli) "◌ " else "") + o.ad.ifBlank { o.metin.lineSequence().firstOrNull() ?: "" }.ifBlank { turAdi(o.tur) }
            HizliSatir(turSimge(o.tur), ad, when (o.tur) { "metin" -> Color(0xFF7E57C2); "gorsel" -> Color(0xFF2EC5D3); "cikartma" -> Color(0xFFF5A524); "ses" -> Color(0xFF4CC38A); else -> Renk.soluk },
                if (ses) o.ses else o.opaklik, if (ses) 0f..1.5f else 0.05f..1f, if (ses) o.ses <= 0.001f else o.gizli, if (ses) "Ses" else "Opaklık",
                kapat = { vm.katmanDegis(o.id) { if (ses) it.copy(ses = if (it.ses <= 0.001f) 1f else 0f) else it.copy(gizli = !it.gizli) } },
                tum = { vm.katmanDegis(o.id) { vm.katmanAralik(it, "tum") } }, kilitli = o.kilitli,
                sec = { vm.katmanDegis(o.id) { it.copy(satirGizli = false) }; vm.seciliKatman.value = o.id }) { v -> vm.katmanDegis(o.id) { if (ses) it.copy(ses = v) else it.copy(opaklik = v) } }
        }
        if (p.katmanlar.size > 1) DugmeSirasi(
            "Hepsi tüm video" to { vm.katmanHepsi { vm.katmanAralik(it, "tum") }; vm.mesaj.value = "Tüm katmanlar video boyunca" },
            "Hepsi bu klipte" to { vm.katmanHepsi { vm.katmanAralik(it, "klip") }; vm.mesaj.value = "Tüm katmanlar bu klip boyunca" },
        )
    }
}

@Composable
private fun HizliSatir(simge: String, ad: String, renk: Color, deger: Float, aralik: ClosedFloatingPointRange<Float>, kapali: Boolean, olcu: String,
                       kapat: () -> Unit, tum: (() -> Unit)?, kilitli: Boolean = false, sec: (() -> Unit)? = null, sil: (() -> Unit)? = null, bitti: (Float) -> Unit) {
    var v by remember(deger) { mutableFloatStateOf(deger) }
    var silOnay by remember { mutableStateOf(false) }   // 4.67: ilk dokunuş "Emin?", ikincisi siler
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).then(if (sec != null) Modifier.clickable(onClick = sec) else Modifier), verticalAlignment = Alignment.CenterVertically) {
                Simge(simge, renk, 16.dp); Spacer(Modifier.width(6.dp))
                Text(ad, color = if (kapali) Renk.soluk else Renk.yazi, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("$olcu %${(v * 100).roundToInt()}", color = Renk.soluk, fontSize = 11.sp)
            }
            if (tum != null) SimgeDugme("kadraj", "Tüm video", Modifier.width(60.dp), renk = tonRenk(3, ""), etkin = !kilitli, onClick = tum)
            SimgeDugme(if (olcu == "Ses") (if (kapali) "sessiz" else "ses") else "gorunum",
                if (olcu == "Ses") (if (kapali) "Aç" else "Kapat") else (if (kapali) "Göster" else "Gizle"), Modifier.width(56.dp),
                renk = if (kapali) Renk.kirmizi else tonRenk(4, ""), etkin = !kilitli, onClick = kapat)
            if (sil != null) SimgeDugme("sil", if (silOnay) "Emin?" else "Sil", Modifier.width(56.dp), renk = Renk.kirmizi, etkin = !kilitli) {
                if (silOnay) { silOnay = false; sil() } else silOnay = true }
        }
        InceSlider(value = v, onValueChange = { v = it }, valueRange = aralik, enabled = !kilitli && !kapali, onValueChangeFinished = { bitti(v) })
    }
}

/** 3.53: Metin › Yazı — Katman › Yazı ekle ile ORTAK veri (yazı katmanları) ve aynı ayarlar. İki ayrı yazı sayfası yok:
 *  buradan eklenen yazı Katmanlar çizelgesinde de görünür, oradan eklenen burada. Eski klip yazısı (Klip.yazi) silinmez;
 *  istenirse tek dokunuşla yazı katmanına taşınır. */
@Composable
fun YaziSayfasi(vm: EditorDurum, p: Proje, sec: Int, alt: String? = null) {
    val secId by vm.seciliKatman.collectAsState()
    val konum by vm.konum.collectAsState()
    val duzenle by vm.katmanDuzenle.collectAsState()
    // 3.66: önizlemedeki ✎ tutamacı ve listedeki Düzenle aynı hızlı düzenleme penceresini açar (Katman bölümündekiyle aynı)
    if (p.klipler.isEmpty()) {
        Text("Önce en az bir klip ekle; yazılar videonun üstüne yerleşir.", color = Renk.soluk, fontSize = 13.sp, modifier = Modifier.padding(16.dp)); return
    }
    val yazilar = p.katmanlar.filter { it.tur == "metin" }
    // 3.75: tek yazı kartı — ekle, düzenle ve bütün stiller (sabit + hareketli) bir arada; seçili yazı varken stile dokun = o stile geçer.
    // Alt sayfalar: Yazı · Videodaki (eski "Hareketli" sayfası bu karta katıldı). Seçili yazı varsa kart her alt sayfada en üstte.
    val secYazi = yazilar.firstOrNull { it.id == secId }
    if (secYazi != null || alt == null || alt == "ekle" || alt == "hareketli") Kart(if (secYazi != null) "Yazıyı düzenle" else "Yazı ekle") {
        if (secYazi != null) YaziDuzenleBlok(vm, secYazi)
        if (Duzen.kutulu) {
            // 5.05 (Ahmet'in örnek ekranı): iki kutu düğme + tema renginde çerçeveli ipucu kutusu
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KutuDugme("metin", if (secYazi != null) "Yeni yazı" else "Yazı ekle", Modifier.width(92.dp).fillMaxHeight()) { vm.katmanMetinEkle() }
                KutuDugme("kanca", "Kanca yazısı", Modifier.width(92.dp).fillMaxHeight()) { vm.kancaEkle() }
                Text("💡 " + if (secYazi != null) "Aşağıdaki stile dokun = seçili yazı o stile geçer." else "Yeni yazı oynatıcının olduğu andan başlar; ekrandaki yazıya dokun = düzenle.",
                    color = Renk.yazi.copy(alpha = 0.85f), fontSize = 12.5.sp, lineHeight = 17.sp,
                    modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Renk.turuncu.copy(alpha = 0.08f))
                        .border(1.dp, Renk.turuncu.copy(alpha = 0.45f), RoundedCornerShape(14.dp)).padding(10.dp))
            }
            Text("Stiller", color = Renk.yazi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        } else
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SimgeDugme("metin", if (secYazi != null) "Yeni yazı" else "Yazı ekle", Modifier.width(72.dp), renk = tonRenk(0, "")) { vm.katmanMetinEkle() }
            // 3.74: Kanca yazısı (web Kareden Videoya) — girişten hemen sonra 3 sn, ortada, dikkat çeken kısa söz
            SimgeDugme("kanca", "Kanca yazısı", Modifier.width(78.dp), renk = tonRenk(1, "")) { vm.kancaEkle() }
            Text(if (secYazi != null) "Aşağıdaki stile dokun = seçili yazı o stile geçer." else "Yeni yazı oynatıcının olduğu andan başlar; ekrandaki yazıya dokun = düzenle.",
                color = Renk.soluk, fontSize = 11.5.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
        }
        if (!Duzen.kutulu) Text("Stiller", color = Renk.soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        HazirYazilar(vm)
    }
    yazilar.firstOrNull { it.id == secId }?.let { KatmanAyarlari(vm, p, it, konum) }
    if (alt == "liste" && yazilar.isEmpty()) Text("Videoda henüz yazı yok. Yazı sayfasından ekle.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(8.dp))
    if ((alt == null || alt == "liste") && yazilar.isNotEmpty()) Kart("Videodaki yazılar (${yazilar.size})") {
        if (yazilar.any { it.klipId.isEmpty() }) Text("Hepsini klibine bağla", color = Renk.yazi, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.yazilariKlibeBagla() }.padding(vertical = 6.dp, horizontal = 4.dp))
        for (o in yazilar) key(o.id) {
            val secili = o.id == secId
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                .background(if (secili) Renk.kart2 else Color.Transparent)
                .clickable { vm.seciliKatman.value = o.id; vm.git(o.basMs) }.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Simge("metin", if (secili) Renk.turuncu else Renk.soluk, 16.dp)
                Text(o.metin.lineSequence().firstOrNull()?.ifBlank { null } ?: "Yazı", color = if (o.gizli) Renk.soluk else Renk.yazi, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
                Text("${sureOndalik(o.basMs)} – ${sureOndalik(o.sonMs)}", color = Renk.soluk, fontSize = 11.sp)
                // 3.66: satırdan doğrudan düzenle / sil (sil: iki dokunuş; geri al ile geri gelir)
                Box(Modifier.padding(start = 6.dp).size(34.dp).clip(CircleShape).clickable(enabled = !o.kilitli) {
                    vm.seciliKatman.value = o.id; vm.git(o.basMs); vm.katmanDuzenle.value = o.id
                }, contentAlignment = Alignment.Center) { Simge("degistir", if (o.kilitli) Renk.soluk else Renk.yazi, 18.dp) }
                var silOnay by remember(o.id) { mutableStateOf(false) }
                LaunchedEffect(silOnay) { if (silOnay) { kotlinx.coroutines.delay(3000); silOnay = false } }
                Box(Modifier.size(34.dp).clip(CircleShape).background(if (silOnay) Renk.kirmizi else Color.Transparent).clickable(enabled = !o.kilitli) {
                    if (silOnay) { vm.katmanSil(o.id); vm.mesaj.value = "Yazı silindi · geri al ile geri gelir" } else { silOnay = true; vm.mesaj.value = "Silmek için yine dokun" }
                }, contentAlignment = Alignment.Center) { Simge("sil", if (silOnay) Color.White else if (o.kilitli) Renk.soluk else Renk.kirmizi, 18.dp) }
            }
        }
    }
    p.klipler.getOrNull(sec)?.let { k -> EskiKlipYazisi(vm, k, sec) }
}

/** 3.53: eski "klip yazısı" (3.4 öncesi veri) — görünmeye devam eder; yazı katmanına taşınabilir ya da kaldırılabilir. */
@Composable
fun EskiKlipYazisi(vm: EditorDurum, k: Klip, i: Int) {
    val y = k.yazi?.takeIf { it.metin.isNotBlank() } ?: return
    Kart("Bu klibin eski yazısı") {
        Text(y.metin, color = Renk.yazi, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        AcilirNot("Bu yazı eski biçimde klibe bağlı. Yazı katmanına taşıyınca diğer yazılar gibi düzenlenir.")
        DugmeSirasi(
            "Yazı katmanına taşı" to { vm.klipYazisiniKatmanaTasi(i) },
            "Kaldır" to { vm.klipGuncelle { it.copy(yazi = null) } },
        )
    }
}


/** 3.75: seçili yazının düzenlenmesi — ayrı pencere yok; Katman ekle / Yazı kartının başında açılır.
 *  Yazı alanı (Enter = alt satır), renk, (Düz stilde) arka kutu, Bitti. Stil, altındaki stil kartlarına dokunarak değişir. */
@Composable
internal fun YaziDuzenleBlok(vm: EditorDurum, o: KatmanOge) {
    val e = !o.kilitli
    val istek by vm.katmanDuzenle.collectAsState()
    val odak = remember { androidx.compose.ui.focus.FocusRequester() }
    // 4.19: seçim bilgisi için TextFieldValue — seçili kısım (yoksa tamamı) küçük / BÜYÜK / Baş Harfleri Büyük yapılabilir
    var tv by remember(o.id) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(o.metin)) }
    LaunchedEffect(o.id, o.metin) { if (o.metin != tv.text) tv = androidx.compose.ui.text.input.TextFieldValue(o.metin) }   // ekranda düzenleme vb. başka yerden değişirse
    LaunchedEffect(istek, o.id) { if (istek == o.id) { kotlinx.coroutines.delay(150); runCatching { odak.requestFocus() }; vm.katmanDuzenle.value = null } }
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(Renk.kart2).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Simge("metin", Renk.yazi, 16.dp); Spacer(Modifier.width(6.dp))
            Text("${o.ad.ifBlank { "Yazı" }} · ${sureOndalik(o.basMs)}–${sureOndalik(o.sonMs)}", color = Renk.soluk, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("Bitti", color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.seciliKatman.value = null; vm.katmanDuzenle.value = null }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        if (o.kilitli) Text("Kilitli: değiştirmek için çizelgede kilidi aç.", color = Renk.turuncu, fontSize = 12.sp)
        OutlinedTextField(tv, { v -> val degisti = v.text != tv.text; tv = v; if (degisti) vm.katmanDegis(o.id) { k -> k.copy(metin = v.text) } }, enabled = e, maxLines = 3,
            label = { Text("Yazı (Enter = alt satır)") }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).focusRequester(odak),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = Harf.klavye(o.harf)))
        // 4.73: giriş başlığı stilinde alt satır, şablon yazıda vurgu bantları (giriş başlığındaki ikinci alanın aynısı)
        if (o.stil.startsWith(KatmanCizim.GIRIS_ON) || o.stil.startsWith("r_")) {
            var altT by remember(o.id) { mutableStateOf(o.alt) }
            LaunchedEffect(o.id, o.alt) { if (o.alt != altT) altT = o.alt }
            OutlinedTextField(altT, { v -> altT = v; vm.katmanDegis(o.id) { k -> k.copy(alt = v) } }, enabled = e, maxLines = 2,
                label = { Text(if (o.stil.startsWith("r_")) "Vurgu bantları (| ile ayır)" else "Alt satır") }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        // 4.19: büyük/küçük harf — seçili kısma (seçim yoksa bütün yazıya); seçim korunur
        if (e) Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val tr = java.util.Locale("tr")
            fun uygula(f: (String) -> String) {
                val s = tv.selection; val a = minOf(s.start, s.end); val b = maxOf(s.start, s.end)
                val yeni = if (a == b) f(tv.text) else tv.text.substring(0, a) + f(tv.text.substring(a, b)) + tv.text.substring(b)
                tv = tv.copy(text = yeni); vm.katmanDegis(o.id) { k -> k.copy(metin = yeni) }
            }
            fun basHarf(x: String) = x.lowercase(tr).split(Regex("(?<=\\s)|(?=\\s)")).joinToString("") { w -> w.replaceFirstChar { it.titlecase(tr) } }
            listOf("küçük" to { x: String -> x.lowercase(tr) }, "BÜYÜK" to { x: String -> x.uppercase(tr) }, "Baş Harf" to { x: String -> basHarf(x) }).forEach { (ad, f) ->
                Box(Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(16.dp)).background(Renk.kart).clickable { uygula(f) }, contentAlignment = Alignment.Center) {
                    Text(ad, color = Renk.yazi, fontSize = 12.5.sp, maxLines = 1) }
            }
        }
        // 3.77: harf biçimi — videoda bu biçimde görünür (klavyeyle ya da sesle yazılsa da)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Harf.SECENEK.forEach { (kip, ad) ->
                val on = o.harf == kip
                Text(ad, color = if (on) Renk.zemin else Renk.yazi, fontSize = 12.sp, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(14.dp))
                    .background(if (on) Renk.yazi else Renk.kart).border(1.dp, if (on) Renk.yazi else Renk.cizgi, RoundedCornerShape(14.dp))
                    .clickable(enabled = e) { vm.katmanDegis(o.id) { it.copy(harf = kip) } }.padding(horizontal = 11.dp, vertical = 6.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            KatmanCizim.RENKLER.forEach { r ->
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(r))
                    .border(if (o.renk == r) 3.dp else 1.dp, if (o.renk == r) Renk.yazi else Renk.cizgi, CircleShape)
                    .clickable(enabled = e) { vm.katmanDegis(o.id) { it.copy(renk = r) } })
            }
        }
        if (o.stil == "duz") AnahtarSatiri("Arka kutu", o.kutu) { v -> if (e) vm.katmanDegis(o.id) { it.copy(kutu = v) } }
        KlipBagi(vm, o)
    }
}

/** 3.76: katmanı ait olduğu klibe bağla — araya klip eklenince / sıra değişince katman o klibin üstünde kalır. */
@Composable
internal fun KlipBagi(vm: EditorDurum, o: KatmanOge) {
    val pp by vm.proje.collectAsState()
    val n = pp.klipler.indexOfFirst { it.id == o.klipId } + 1
    AnahtarSatiri(if (n > 0) "Klibine bağlı · klip $n (araya klip eklense de kaymaz)" else "Klibine bağla (araya klip eklenince yerinde kalsın)", o.klipId.isNotEmpty()) { v ->
        if (!o.kilitli) vm.katmanKlibeBagla(o.id, v) }
}

package app.studyo.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private fun yuzde(v: Float) = "%${(v * 100).roundToInt()}"
private fun saniye(v: Float) = String.format(Locale("tr"), "%.1f sn", v)

/** Metin › Takip › Resim — resim seçilir (arka planı temizlenir) ya da kesilenlerden alınır, dokunulan noktaya yapışır.
 *  Resim, Nesne › Kesilenler'deki nesnenin kendisidir (kopya oluşmaz); takip yazısıyla aynı anda çalışır.
 *  5.84 (sadeleşti): resim → nokta → süre şeridi, belirginlik, boyut; kalan her şey kapalı kartlarda. */
@Composable
internal fun TakipResimSayfasi(vm: EditorDurum, k: Klip) {
    val p by vm.proje.collectAsState(); val secili by vm.seciliNesne.collectAsState()
    val sec = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> u?.let { vm.nesneEkle(it, noktayaGec = true) } }
    fun resimSec() = sec.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    val resimler = p.nesneler.filter { !it.hareketli }
    LaunchedEffect(k.id) { if (resimler.none { it.id == secili }) vm.seciliNesne.value = resimler.lastOrNull { it.takipli && it.klipId == k.id }?.id }
    val n = resimler.firstOrNull { it.id == secili }
    Kart("Takip resmi (bu klipte)") {
        if (k.foto) { Text("Takip yalnız videolarda çalışır. Bir video klibi seç.", color = Renk.soluk, fontSize = 13.sp); return@Kart }
        if (resimler.isEmpty()) {
            Dugme("+ Resim seç · arka planı temizlenir", Modifier.fillMaxWidth().height(48.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { resimSec() }
            Text("Kişi ya da eşya fotoğrafını seç, sonra videoda yapışacağı yere dokun.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 8.dp)); return@Kart }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.size(70.dp).clip(RoundedCornerShape(12.dp)).background(Renk.turuncu.copy(alpha = 0.14f)).border(1.5.dp, Renk.turuncu, RoundedCornerShape(12.dp)).clickable { resimSec() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Simge("ekle", Renk.turuncu, 22.dp); Text("Resim", color = Renk.turuncu, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp)) }
            resimler.asReversed().forEach { m -> key(m.id) { ResimKutusu(m, m.id == secili) { vm.seciliNesne.value = m.id; if (m.takipli && m.klipId == k.id) vm.git(m.basMs + 1) } } }
        }
        if (n == null) { Text("Bir resme dokun ya da yenisini ekle.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 8.dp)); return@Kart }
        NoktaAyari(vm, p, n, k, sade = true)
        if (n.bagli) TonKaydirici("Boyut", n.kw, 0.05f..2f, 0.01f, Renk.turuncu, ::yuzde) { v -> vm.nesneDegis(n.id) { it.copy(kw = v) } }
        else TonKaydirici("Boyut", n.olcek, 0.05f..2f, 0.01f, Renk.turuncu, ::yuzde) { v -> vm.nesneDegis(n.id) { it.copy(olcek = v) } }
    }
    if (n != null && !k.foto) {
        Kart("Süre ve belirginlik", hepsine = { belirginlikHepsine(vm, n) }, buna = { vm.mesaj.value = "Bu resme uygulandı" }) { SureNesne(vm, p, n) }
        DigerKarti(vm, n, takipte = true)
        AnaKarti(vm, p, k, n)
    }
}

/** Nesne › Kesilenler'de seçili resmin ek ayarları: ince ayar, takip, ana nesne. sureli: süre şeridi de burada (eski liste görünümü). */
@Composable
internal fun ResimAyarlari(vm: EditorDurum, p: Proje, n: Nesne, sureli: Boolean = false) {
    val k = p.klipler.firstOrNull { it.id == n.klipId }
    if (sureli) Kart("Süre ve belirginlik", hepsine = { belirginlikHepsine(vm, n) }, buna = { vm.mesaj.value = "Bu resme uygulandı" }) { SureNesne(vm, p, n) }
    DigerKarti(vm, n, takipte = false)
    if (!n.hareketli) { val sira by vm.sira.collectAsState(); val ekr = p.klipler.getOrNull(sira)
        Kart("Takip", baslangicAcik = n.takipli) {
            if (n.takipli || ekr?.foto == false) NoktaAyari(vm, p, n, if (n.takipli) k ?: ekr else ekr) else Text("Takip yalnız videolarda çalışır. Önizlemede bir video klibine gel.", color = Renk.soluk, fontSize = 13.sp) } }
    if (k != null) AnaKarti(vm, p, k, n)
}

@Composable
private fun ResimKutusu(m: Nesne, on: Boolean, tik: () -> Unit) {
    val b by produceState<Bitmap?>(null, m.yol) { value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(m.yol)?.let { Medya.olcekle(it, 160) } } }
    Box(Modifier.size(70.dp).clip(RoundedCornerShape(12.dp)).background(Renk.kart2).border(if (on) 2.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(12.dp)).clickable(onClick = tik).padding(5.dp), contentAlignment = Alignment.Center) {
        b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        if (m.takipli) Box(Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(Renk.turuncu), contentAlignment = Alignment.Center) { Simge("takip", Renk.turuncuM, 13.dp) }
    }
}

/** Nokta seçimi, izleme durumu ve "yaklaşınca büyüsün". */
@Composable
private fun NoktaAyari(vm: EditorDurum, p: Proje, n: Nesne, k: Klip?, sade: Boolean = false) {
    var silOnay by remember(n.id) { mutableStateOf(false) }
    LaunchedEffect(silOnay) { if (silOnay) { kotlinx.coroutines.delay(3000); silOnay = false } }
    fun sil() { if (silOnay) vm.nesneSil(n.id) else silOnay = true }
    val silAd = if (silOnay) "Emin misin?" else "Resmi sil"
    val secimde by vm.takipSecimde.collectAsState(); val hedef by vm.takipResimId.collectAsState(); val il by vm.resimIlerleme.collectAsState()
    val f = il?.takeIf { it.first == n.id }?.second
    when {
        f != null -> {
            Text("Nokta izleniyor… ${yuzde(f)}", color = Renk.yazi, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Renk.turuncu, trackColor = Renk.cizgi)
            Dugme("İptal", Modifier.fillMaxWidth()) { vm.resimIptal() }
        }
        secimde && hedef == n.id -> {
            Text("Önizlemede resmin yapışacağı yere dokun.", color = Renk.turkuaz, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            Text("Nesnenin tam kenarına değil, biraz içine dokun.", color = Renk.soluk, fontSize = 12.5.sp)
            Dugme("Vazgeç", Modifier.fillMaxWidth().padding(top = 6.dp)) { vm.takipSecimde.value = false; vm.takipResimId.value = null }
        }
        n.takipli -> {
            Text("Noktaya yapışık · ${n.iz.size} karede izlendi · klip ${p.klipler.indexOfFirst { it.id == n.klipId } + 1}", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 8.dp))
            if (sade) DugmeSirasi("◎ Noktayı yeniden seç" to { vm.resimNoktaSec(n.id) }, "Kopyala" to { vm.nesneCogalt(n.id) }, silAd to { sil() })
            else { DugmeSirasi("◎ Noktayı yeniden seç" to { vm.resimNoktaSec(n.id) }, "Takibi bırak" to { vm.nesneSabitle(n.id) })
                AnahtarSatiri("Nesne yaklaşınca büyüsün", n.izBuyu) { v -> vm.nesneDegis(n.id) { it.copy(izBuyu = v) } } }
        }
        else -> { Dugme("◎ Resmi bir noktaya yapıştır", Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { if (k?.foto == false) vm.resimNoktaSec(n.id) else vm.mesaj.value = "Önce bir video klibine gel" }
            if (sade) DugmeSirasi("Kopyala" to { vm.nesneCogalt(n.id) }, silAd to { sil() }) }
    }
}

/** Kapalı durur: belirmenin ve solmanın kesin değerleri, takibin seyrek kullanılan ayarları. ✓✓ bütün kesilenlere uygular. */
@Composable
private fun DigerKarti(vm: EditorDurum, n: Nesne, takipte: Boolean) = Kart(if (takipte) "Diğer ayarlar" else "Belirme ve solma · ince ayar", baslangicAcik = false,
    hepsine = { belirginlikHepsine(vm, n) }, buna = { vm.mesaj.value = "Bu resme uygulandı" }) {
    AnahtarSatiri("Zamanla belirsin", "Soluktan başlar, yavaşça belirginleşir", n.belir) { v ->
        vm.nesneDegis(n.id) { it.copy(belir = v, belBas = if (v && it.belBas !in it.basMs..it.sonMs) it.basMs else it.belBas) } }
    if (n.belir) {
        DugmeSirasi("Belirme = şu an" to { val t = vm.anlik().coerceIn(n.basMs, maxOf(n.basMs, n.sonMs - 300)); vm.nesneDegis(n.id) { it.copy(belBas = t) }; vm.mesaj.value = "${sureOndalik(t)} anında belirmeye başlar" },
            "Resmin başından" to { vm.nesneDegis(n.id) { it.copy(belBas = it.basMs) } })
        TonKaydirici("Belirmeye başlama anı", n.belBas / 1000f, n.basMs / 1000f..maxOf(n.sonMs - 300, n.basMs + 100) / 1000f, 0.1f, Renk.turuncu, ::saniye) { v -> vm.nesneDegis(n.id) { it.copy(belBas = (v * 1000).toLong()) } }
        TonKaydirici("Belirme süresi", n.belSure / 1000f, 0.1f..maxOf(15f, n.belSure / 1000f), 0.1f, Renk.turuncu, ::saniye) { v -> vm.nesneDegis(n.id) { it.copy(belSure = (v * 1000).toLong()) } }
        TonKaydirici("İlk hali", n.belIlk, 0f..0.9f, 0.01f, Renk.turuncu, { if (it < 0.005f) "görünmez" else yuzde(it) }) { v -> vm.nesneDegis(n.id) { it.copy(belIlk = v) } }
        if (n.belBas + n.belSure > n.sonMs + 50) Text("Resim ${sureOndalik(n.sonMs)} anında bitiyor, tam belirginleşmeye vakti yetmiyor. Süreyi kısalt ya da resmin sonunu uzat.", color = Renk.turkuaz, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
    }
    TonKaydirici("Sonda solma süresi", n.solSure / 1000f, 0f..maxOf(15f, n.solSure / 1000f), 0.1f, Renk.turuncu, { if (it < 0.05f) "yok" else saniye(it) }) { v -> vm.nesneDegis(n.id) { it.copy(solSure = (v * 1000).toLong()) } }
    if (takipte && n.takipli) {
        AnahtarSatiri("Nesne yaklaşınca büyüsün", n.izBuyu) { v -> vm.nesneDegis(n.id) { it.copy(izBuyu = v) } }
        DugmeSirasi("Takibi bırak" to { vm.nesneSabitle(n.id) })
    }
    if (takipte) AcilirNot("Önizlemede resmi tut ve sürükle: noktaya uzaklığı korunur. Köşe tutamacı ya da iki parmak = büyüt/küçült. Nesne ekrandan çıkınca resim gizlenir, nesne dönünce kendiliğinden yeniden bulunup görünür (en çok 30 saniye aranır). " +
        "Aynı klipte takip yazısı da varsa ikisi birlikte çalışır. Gölge, elektrik ışık, giriş ve çıkış hareketi Nesne › Kesilenler'de.")
}

/** Ana nesne geri çekilsin: videodaki asıl kişi / nesne sona doğru saydamlaşır ve bulanıklaşır, resim öne çıkar. Klibin ayarıdır; Arkada taramasını kullanır. */
@Composable
private fun AnaKarti(vm: EditorDurum, p: Proje, k: Klip, n: Nesne) {
    val a = k.arkada ?: Arkada(); val il by vm.arkaIlerleme.collectAsState(); val secimde by vm.arkaSecimde.collectAsState(); val i = p.klipler.indexOfFirst { it.id == k.id }
    val maske by produceState<ArkaMaske?>(null, a.maske) { value = withContext(Dispatchers.IO) { ArkaMaske.al(a.maske) } }
    Kart("Ana nesne geri çekilsin", baslangicAcik = a.ana, buna = { vm.mesaj.value = "Klip ${i + 1} için uygulandı" },
        hepsine = { vm.hepsine({ x -> if (x.id == k.id || x.arkada?.maske.isNullOrEmpty()) x else x.copy(arkada = x.arkada!!.copy(ana = a.ana, anaBas = -1, anaSure = a.anaSure, anaSaydam = a.anaSaydam, anaBulanik = a.anaBulanik)) }); vm.mesaj.value = "Nesnesi ayrılmış tüm kliplere uygulandı" }) {
        AnahtarSatiri("Sona doğru solsun ve bulanıklaşsın", "Videodaki asıl kişi ya da nesne (klip ${i + 1}); resim öne çıkar", a.ana) { v -> vm.anaAc(k.id, v, n.iz.firstOrNull()?.takeIf { n.takipli && !k.foto }) }
        if (!a.ana) return@Kart
        il?.let { (f, et) ->
            Text("$et… ${yuzde(f)}", color = Renk.yazi, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Renk.turuncu, trackColor = Renk.cizgi)
            Dugme("İptal", Modifier.fillMaxWidth()) { vm.arkaIptal() }; return@Kart }
        if (secimde) { Text("Önizlemede geri çekilecek kişiye / nesneye dokun.", color = Renk.turkuaz, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp)); Dugme("Vazgeç", Modifier.fillMaxWidth().padding(top = 6.dp)) { vm.arkaSecimde.value = false }; return@Kart }
        val g = Arka.gerekli(a, k); val eksik = maske?.let { m -> !k.foto && g != null && (!m.kapsar(g.first) || !m.kapsar(g.last - 100)) } == true
        if (a.maske.isEmpty() || eksik) { Dugme(if (eksik) "Eksik bölümü tara" else "Ana nesneyi bul", Modifier.fillMaxWidth().padding(top = 6.dp).height(48.dp), renk = Renk.turuncu, yaziRenk = Renk.turuncuM) { vm.arkaTara(listOf(k.id)) }
            Text(if (eksik) "Solma taranmamış yere uzuyor; o bölümde görünmez." else "Klip bir kez taranır, nesne telefonda ayrılır.", color = Renk.soluk, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp)) }
        val (b, s) = AnaHesap.aralik(a, k); val b0 = if (k.foto) 0L else k.basMs; val uz = if (k.foto) k.fotoSureMs else k.sonMs - k.basMs; val kb = vm.baslangic(i)
        Text("Başlangıç ${sureOndalik(kb + b - b0)} · süre ${sureOndalik(s)}", color = Renk.yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        fun yaz(t: Long) = vm.arkaDegis(k.id) { it.copy(anaBas = b0 + (t - kb).coerceIn(0, (uz - 200).coerceAtLeast(0))) }
        DugmeSirasi(*listOfNotNull("Başı = şu an" to { yaz(vm.anlik()) }, "Sona doğru" to { vm.arkaDegis(k.id) { it.copy(anaBas = -1, anaSure = 0) } },
            if (n.belir) "Resimle birlikte" to { yaz(n.belBas); vm.arkaDegis(k.id) { it.copy(anaSure = n.belSure) } } else null).toTypedArray())
        TonKaydirici("Ne kadar sürede", s / 1000f, 0.3f..15f, 0.1f, Renk.turuncu, ::saniye) { v -> vm.arkaDegis(k.id) { it.copy(anaSure = (v * 1000).toLong()) } }
        TonKaydirici("Saydamlaşma", a.anaSaydam, 0f..1f, 0.01f, Renk.turuncu, { if (it > 0.995f) "tamamen kaybolur" else yuzde(it) }) { v -> vm.arkaDegis(k.id) { it.copy(anaSaydam = v) } }
        TonKaydirici("Bulanıklık", a.anaBulanik, 0f..1f, 0.01f, Renk.turuncu, { if (it < 0.005f) "yok" else yuzde(it) }) { v -> vm.arkaDegis(k.id) { it.copy(anaBulanik = v) } }
        DugmeSirasi("Başka nesne seç" to { vm.player.pause(); vm.arkaSecimde.value = true }, "Sonucu göster" to { vm.git(kb + (b - b0 + s).coerceIn(0, (uz - 50).coerceAtLeast(0))) })
        AcilirNot("Nesne silinen yer, çevresinin yumuşak rengiyle dolar; arkasında gerçekte ne olduğu bilinmediği için tam saydamda hafif sisli görünür. Doğal sonuç için %50–70 saydamlaşma ve bulanıklığı birlikte kullan. Kenarı düzeltmek için Metin › Arkada › Düzeltme fırçası.")
    }
}

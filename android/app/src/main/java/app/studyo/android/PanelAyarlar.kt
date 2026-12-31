package app.studyo.android

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 3.61: Yayın › Ayarlar — son ayarlarımı sakla + yedekle / geri yükle (uygulama silinip kurulsa da ayarlar ve logolar geri gelir). */
@Composable
fun PanelAyarlar(vm: EditorDurum, p: Proje, sec: Int) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var sakli by remember { mutableStateOf(Ayarlar.sakli(ctx)) }
    var yedekUri by remember { mutableStateOf(Ayarlar.otoYedekUri(ctx)) }
    val tarih = { ms: Long -> java.text.SimpleDateFormat("d MMMM yyyy HH:mm", TR).format(java.util.Date(ms)) }

    val yedekOlustur = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u ->
        u ?: return@rememberLauncherForActivityResult
        kapsam.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Ayarlar.yedekYaz(ctx, u) } }
            r.onSuccess { yedekUri = u; vm.mesaj.value = "Yedek oluşturuldu · bundan sonra kendiliğinden güncellenir" }
                .onFailure { Kayit.hata("yedek", it); vm.uyari.value = "Yedek oluşturulamadı: ${it.message}" }
        }
    }
    val yedekAc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        kapsam.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Ayarlar.yedekOku(ctx, u) } }
            r.onSuccess { n -> sakli = Ayarlar.sakli(ctx); yedekUri = Ayarlar.otoYedekUri(ctx)
                vm.uyari.value = "Yedek geri yüklendi ($n logo). Ayarların tamamının etkin olması için uygulamayı kapatıp yeniden aç." }
                .onFailure { Kayit.hata("geri yükle", it); vm.uyari.value = "Geri yüklenemedi: ${it.message}" }
        }
    }

    // 4.01: tema rengi (InShot temasındaki turkuaz vurgunun yerine)
    Kart("Tema rengi") {
        // 5.10: Koyu / Açık tema — renkler (vurgu, yazı ve simgeler) aşağıdaki paletten seçilen renge göre değişir
        // 5.11: Ambiyans · Kağıt · Pastel ikinci satırda
        listOf(listOf(4 to "Koyu tema", 5 to "Açık tema"), listOf(6 to "Ambiyans", 7 to "Kağıt", 8 to "Pastel")).forEach { satir ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            satir.forEach { (t, ad) ->
                val on = Renk.tema == t
                Row(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Renk.turuncu.copy(alpha = 0.14f) else Color.Transparent)
                    .border(if (on) 1.5.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(14.dp)).clickable { Renk.sec(ctx, t) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Box(Modifier.size(18.dp).clip(CircleShape).background(Color(when (t) { 5 -> 0xFFF3F4F6; 6 -> 0xFF2C4A5E; 7 -> 0xFFF3ECDF; 8 -> 0xFFB9A3E3; else -> 0xFF1C1C1C })).border(1.dp, Renk.cizgi, CircleShape))
                    Spacer(Modifier.width(if (satir.size > 2) 6.dp else 8.dp))
                    Text(ad, color = if (on) Renk.turuncu else Renk.yazi, fontSize = if (satir.size > 2) 13.sp else 14.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // 4.26: "Tema" = temanın kendi rengi (elle seçim kalkar)
            if (!Renk.ins) Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable { Renk.vurguTema(ctx) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val on = !Renk.vurguElle
                Box(Modifier.size(34.dp).clip(CircleShape).background(Renk.kart2).border(if (on) 2.5.dp else 1.dp, if (on) Renk.yazi else Renk.cizgi, CircleShape),
                    contentAlignment = Alignment.Center) { Simge("sihir", Renk.yazi, 16.dp) }
                Text("Tema", color = if (on) Renk.yazi else Renk.soluk, fontSize = 10.5.sp, modifier = Modifier.padding(top = 3.dp))
            }
            Renk.VURGULAR.forEach { (v, ad) ->
                val on = (Renk.ins || Renk.vurguElle) && Renk.vurgu == v
                Column(Modifier.clip(RoundedCornerShape(10.dp)).clickable { Renk.vurguSec(ctx, v) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(v)).border(if (on) 2.5.dp else 0.dp, if (on) Renk.yazi else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center) { if (on) Simge("uygula", if (v == 0xFFE6E6E6L || v == 0xFFF2C94CL) Color.Black else Color.White, 18.dp) }
                    Text(ad, color = if (on) Renk.yazi else Renk.soluk, fontSize = 10.5.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
    // 4.06: sabit Düzenle düğmesinin görünümü (önceki kutulu görünüm seçenek olarak kalır)
    Kart("Menü görünümü") {
        // 4.17: menü boyutu — dört seçenek, her birinde o boydaki örnek simge; seçili = tema renginde çerçeve
        Text("Menü boyutu", color = Renk.soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0.75f to "En küçük", 0.85f to "Küçük", 0.92f to "Orta", 1f to "Büyük", 1.1f to "En büyük").forEach { (v, ad) ->
                val on = kotlin.math.abs(Duzen.menuOlcek - v) < 0.01f
                Column(Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Renk.turuncu.copy(alpha = 0.14f) else Renk.kart2)
                    .border(if (on) 1.5.dp else 1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(14.dp)).clickable { Duzen.menuOlcekSec(ctx, v) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Simge("katman", if (on) Renk.turuncu else Renk.yazi, 22.dp * v)
                    Text(ad, color = if (on) Renk.turuncu else Renk.soluk, fontSize = 11.sp * v, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        // 4.18: menü görünümü — simge + yazı · yalnız simge · yalnız yazı (bütün menülerde)
        Text("Menü görünümü", color = Renk.soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        val stiller = listOf("ikisi" to "Simge+yazı", "simge" to "Simge", "yazi" to "Yazı", "renkli" to "Renkli", "buyuk" to "BÜYÜK")
        if (Duzen.kutulu) {
            // 5.07: ayrı haplar, yana kayar (yazılar kesilmez — önceki eşit bölmede "Simge+ya" kesiliyordu)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                stiller.forEach { (v, ad) ->
                    val on = Duzen.menuStil == v
                    Box(Modifier.height(38.dp).clip(RoundedCornerShape(19.dp)).background(if (on) Renk.turuncu else Color.Transparent)
                        .border(1.dp, if (on) Renk.turuncu else Renk.cizgi, RoundedCornerShape(19.dp)).clickable { Duzen.menuStilSec(ctx, v) }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center) {
                        Text(ad, color = if (on) Renk.turuncuM else Renk.yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }
        } else
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(Renk.kart2).padding(3.dp)) {
            stiller.forEach { (v, ad) ->
                val on = Duzen.menuStil == v
                Box(Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(11.dp)).background(if (on) Renk.turuncu else Color.Transparent)
                    .clickable { Duzen.menuStilSec(ctx, v) }, contentAlignment = Alignment.Center) {
                    Text(ad, color = if (on) Renk.turuncuM else Renk.yazi, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
        // 5.07: kutuluda çerçeveli tek grup, aralarında ince çizgi (yazılar aynen — yalnız şekil)
        val sp = ctx.getSharedPreferences("ayar", 0)
        val anahtarlar: List<Triple<Pair<String, String>, Boolean, (Boolean) -> Unit>> = listOf(
            // 5.46 (Ahmet onayı): "Kutulu görünüm" seçeneği kaldırıldı — kapatınca bütün ekranlar eski sade görünüme dönüp bozuluyordu; hep kutulu
            Triple("Oynatma düğmeleri ve kare çizgisi tema renginde" to "", Duzen.oynaticiTema) { v: Boolean -> Duzen.oynaticiTemaSec(ctx, v) },
            Triple("Oynatıcı sade (Başa · Önceki · Sonraki gizli)" to "", Duzen.oynaticiSade) { v: Boolean -> Duzen.oynaticiSadeSec(ctx, v) },   // 4.19
            Triple("Önizlemedeki hızlı düğmeleri gizle" to "", Duzen.hizliGizli) { v: Boolean -> Duzen.hizliGizli = v; Duzen.hizliKaydet(ctx) },
            Triple("Sabit Düzenle düğmesi sade (çerçevesiz)" to "", Duzen.duzenleSade) { v: Boolean -> Duzen.duzenleSadeSec(ctx, v) },
            Triple("Alt menüler üstte, ana menü altta sabit" to "", Duzen.altUstte) { v: Boolean -> Duzen.altUstteSec(ctx, v) },
            Triple("Alt menüler panelin başında sekme (altta yalnız ana menü)" to "", Duzen.menuSekme) { v: Boolean -> Duzen.menuSekme = v; sp.edit().putBoolean("menuSekme", v).apply() },   // 4.52
            Triple("Ana menü solda dikey ray (alt menüler panelin üstünde)" to "", Duzen.menuRay) { v: Boolean -> Duzen.menuRay = v; sp.edit().putBoolean("menuRay", v).apply() },   // 4.53
            Triple("Sayfa düğmeleri tek satırda (alt menünün yanında)" to "", Duzen.cipTekSatir) { v: Boolean -> Duzen.cipTekSatirSec(ctx, v) },   // 4.16
            Triple("Alt menünün yanındaki sayfa düğmeleri renkli ve simgeli" to "", Duzen.cipRenkli) { v: Boolean -> Duzen.cipRenkli = v; sp.edit().putBoolean("cipRenkli", v).apply() },   // 4.47
            Triple("Elektrik ışığı: eski bulanık ışıma (4K'da dışa aktarma yavaşlar)" to "", Duzen.elektrikBulanik) { v: Boolean -> Duzen.elektrikBulanik = v; sp.edit().putBoolean("elektrikBulanik", v).apply() },   // 4.45
            Triple("Geçiş ışık ölçümü (teşhis, Hata kaydına yazar)" to "", Duzen.isikTeshis) { v: Boolean -> Duzen.isikTeshis = v; sp.edit().putBoolean("isikTeshis2", v).apply() },   // 4.30
            Triple("Kesilenler: önceki liste görünümü" to "", Duzen.kesilenEski) { v: Boolean -> Duzen.kesilenEskiSec(ctx, v) },   // 4.15
        )
        IcKutu {
            anahtarlar.forEachIndexed { i, (ad, deger, degis) ->
                if (i > 0 && Duzen.kutulu) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.cizgi.copy(alpha = 0.8f)))
                AnahtarSatiri(ad.first, ad.second, deger, degis)
            }
        }
    }
    // 4.39: yüz turunda durakta bekleme — 4.50: Nesne › Yüzler › Yüz turu'na taşındı; burada bağlantı (önceki yerleşim seçenek)
    if (Duzen.yuzBekleEski) YuzBekleKarti("Yüz turu · durakta bekleme")
    else Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp)).background(Renk.kart)
        .clickable { vm.gitIstek.value = Triple("nesne", "yuz", "yuzler") }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Simge("yuz", Renk.turuncu, 20.dp)
        Text("  Yüz turu bekleme: Nesne › Yüzler", color = Renk.turuncu, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text("›", color = Renk.turuncu, fontSize = 16.sp)
    }
    Kart("Son ayarlarımı sakla", ton = Color(TON[1])) {
        AcilirNot("Bu projedeki giriş stili, abone kartı, kapanış, geçiş, logonun yeri, kapak stili, altyazı görünümü, seçili klibin renk/filtre/efekti ve hazır müzik türü saklanır. Yeni videolarda Varsayılan ayarlar bunlarla uygulanır.")
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).background(Color(TON[1]).copy(alpha = 0.16f))
            .border(1.dp, Color(TON[1]).copy(alpha = 0.7f), RoundedCornerShape(12.dp)).clickable {
                if (p.reels) { vm.reelsSakla(); return@clickable }      // 5.80: Reels projesinden YouTube varsayılanı ezilmesin
                Ayarlar.sakla(ctx, p, p.klipler.getOrNull(sec)); sakli = Ayarlar.sakli(ctx); vm.mesaj.value = "Ayarların saklandı"
            }.padding(vertical = 11.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Simge("kaydet", Color(TON[1]), 18.dp); Spacer(Modifier.width(6.dp))
            Text(if (p.reels) "Bu ayarları Reels varsayılanım yap" else "Bu projedeki ayarları sakla", color = Color(TON[1]), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        sakli?.let { s ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OnayIsareti(); Spacer(Modifier.width(6.dp))
                Text("Saklı: ${tarih(s.zaman)} · giriş ${s.giris.stil}" + (s.muzikTur?.let { " · müzik ${MuzikSentez.tur(it).ad}" } ?: ""), color = Renk.yazi, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("Sil", color = Renk.kirmizi, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { Ayarlar.sil(ctx); sakli = null }.padding(8.dp))
            }
        }
    }
    Kart("Yedek · uygulama silinse de kalır", ton = Color(TON[2])) {
        AcilirNot("Ayarlar ve logo kütüphanen telefonda seçtiğin bir dosyaya (örneğin Belgeler/Stüdyo-yedek.zip) yazılır; sonra her değişiklikte kendiliğinden güncellenir. Uygulamayı silip yeniden kurunca \"Yedekten geri yükle\" ile hepsi geri gelir.")
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            YuvarlakSecim(if (yedekUri != null) "Yedeği yenile" else "Yedek oluştur", "kaydet", Color(TON[2]), yedekUri != null) {
                val u = yedekUri
                if (u != null) kapsam.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { Ayarlar.yedekYaz(ctx, u, kalici = false) } }
                    r.onSuccess { vm.mesaj.value = "Yedek güncellendi" }.onFailure { yedekOlustur.launch("Stüdyo-yedek.zip") }
                } else yedekOlustur.launch("Stüdyo-yedek.zip")
            }
            YuvarlakSecim("Yeni yere yedekle", "disa", Color(TON[3]), false) { yedekOlustur.launch("Stüdyo-yedek.zip") }
            YuvarlakSecim("Yedekten geri yükle", "yukle", Color(TON[0]), false) { yedekAc.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
        }
    }
}


/** 4.50: yüz turunda durakta bekleme — kişi sayısına göre, uygulamanın tamamında geçerli (gruplamada kullanılır). */
@Composable
internal fun YuzBekleKarti(baslik: String = "Durakta bekleme (tüm projeler)") {
    val ctx = LocalContext.current
    Kart(baslik, baslangicAcik = false) {
        listOf("1 kişi", "2 kişi", "3 kişi", "4 kişi", "5+ kişi").forEachIndexed { i, ad ->
            TonKaydirici(ad, Duzen.yuzBekle[i], 1f..8f, 0.5f, Renk.turuncu, { String.format(TR, "%.1f sn", it) }) { v -> Duzen.yuzBekle[i] = v; Duzen.yuzBekleKaydet(ctx) }
        }
        AcilirNot("Süreler bütün projelerde geçerli. Durakları grupla (Otomatik, 2'li… ve Tümüne) bu süreleri kullanır; değişiklik sonraki gruplamada uygulanır.")
    }
}

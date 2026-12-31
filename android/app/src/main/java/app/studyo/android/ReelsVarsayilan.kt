package app.studyo.android

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable

/** 5.80: Ahmet'in "Reels varsayılanım yap" ile kaydettiği ayarlar (YouTube varsayılanlarından ayrı durur). */
@Serializable
data class ReelsAyar(val ayar: SakliAyar, val doldur: Boolean = true, val maddeler: List<String> = emptyList())

/** 5.80: Reels projesinin başlangıcı — boş 9:16 sayfa; yalnız kadrajı doldur ve bokeh açılış açık (Ahmet'in seçimi). Kayıtlı varsayılan varsa onunla açılır. */
object ReelsVarsayilan {
    private const val ANAHTAR = "reelsVarsayilan"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("ayar", 0)      // yedeğe de girer
    fun oku(ctx: Context): ReelsAyar? = try { prefs(ctx).getString(ANAHTAR, null)?.let { JSON.decodeFromString(ReelsAyar.serializer(), it) } } catch (e: Exception) { Kayit.hata("reels varsayılanı", e); null }
    fun sil(ctx: Context) { prefs(ctx).edit().remove(ANAHTAR).apply(); Ayarlar.otoYedek(ctx) }
    fun sakla(ctx: Context, p: Proje, k: Klip?) {
        prefs(ctx).edit().putString(ANAHTAR, JSON.encodeToString(ReelsAyar.serializer(), ReelsAyar(Ayarlar.anlik(p, k), "kadraj" in projedeki(p), projedeki(p).toList()))).apply(); Ayarlar.otoYedek(ctx)
    }

    /** Boş Reels sayfası (kayıtlı ayar yokken). */
    fun bosProje(ad: String): Proje { val y = Proje(ad = ad, bicim = "9:16", bos = true, doldurHep = true)
        return y.copy(giris = y.giris.copy(acik = false, bokeh = true), hatirlatici = y.hatirlatici.copy(acik = false), kapanis = y.kapanis.copy(acik = false),
            logo = null, muzik = null, gecis = y.gecis.copy(tur = "yok", logo = false, siyahtanAc = false)) }

    fun proje(ctx: Context, ad: String): Proje {
        val y = bosProje(ad)
        val r = oku(ctx) ?: return VarsayilanYap.uygula(ctx, y).giris.let { g -> y.copy(giris = y.giris.copy(bokehMs = g.bokehMs, bokehGuc = g.bokehGuc, bokehYog = g.bokehYog, bokehBoy = g.bokehBoy)) }      // ★ ile kaydedilmiş bokeh gücü
        val s = r.ayar; val gl = s.gecis.logoYol.takeIf { it.isNotEmpty() && java.io.File(it).exists() } ?: ""
        return y.copy(doldurHep = r.doldur, giris = s.giris.copy(baslik = if (s.giris.acik) ad else "", basMs = -1), hatirlatici = s.hatirlatici, kapanis = s.kapanis, gecis = s.gecis.copy(logoYol = gl),
            altyaziStil = s.altyaziStil, kapak = s.kapak)
    }

    /** Projede şu an açık olan maddeler (Varsayılan ayarlar sayfasındaki adlarla). Reels'te anahtarlar bunu gösterir; ortak YouTube seçimine dokunmaz. */
    fun projedeki(p: Proje): Set<String> = buildSet {
        if (if (p.klipler.isEmpty()) p.doldurHep else p.klipler.all { it.doldur }) add("kadraj")
        if (p.klipler.isEmpty() || p.klipler.any { it.yuzOdak }) add("yuz")
        if (p.klipler.any { it.yuzTur?.vurguTur == "parlak" }) add("parlak")
        if (p.giris.acik) add("giris"); if (p.hatirlatici.acik) add("abone"); if (p.kapanis.acik) add("kapanis")
        if (p.logo != null) add("logo"); if (p.gecis.logo) add("logogecis"); if (p.muzik != null) add("muzik")
        if (p.giris.nokta) add("nokta"); if (p.giris.logoBuyu) add("logobuyu"); if (p.giris.bokeh) add("bokeh")
    }
}

/** 5.80: yeni projede sorulan video biçimi. dosyali = seçilmiş dosyalar var: yanlışlıkla dışına dokununca seçim boşa gitmesin diye yalnız Vazgeç kapatır. */
class BicimSoru(val dosyali: Boolean, val vazgec: () -> Unit, val sec: (String) -> Unit)

@Composable
fun BicimSorusu(s: BicimSoru) {
    val ctx = LocalContext.current; val kayitli = remember { ReelsVarsayilan.oku(ctx) != null }
    AlertDialog(
        onDismissRequest = { if (!s.dosyali) s.vazgec() },
        title = { Text("Video biçimi") },
        text = {
            Column {
                Text("Yeni proje hangisi için?", color = Renk.soluk, fontSize = 14.sp)
                Row(Modifier.fillMaxWidth().padding(top = 14.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BicimKarti("YouTube", "16:9 yatay", "Varsayılan ayarlarınla", Color(TON[0]), 62.dp, 35.dp, Modifier.weight(1f)) { s.sec("16:9") }
                    BicimKarti("Reels", "9:16 dikey", if (kayitli) "Reels varsayılanınla" else "Boş sayfa · kadraj dolu, bokeh açılış", Color(TON[2]), 35.dp, 62.dp, Modifier.weight(1f)) { s.sec("9:16") }
                }
            }
        },
        confirmButton = { TextButton(onClick = s.vazgec) { Text("Vazgeç") } },
    )
}

@Composable
private fun BicimKarti(ad: String, oran: String, alt: String, ton: Color, en: androidx.compose.ui.unit.Dp, boy: androidx.compose.ui.unit.Dp, m: Modifier, sec: () -> Unit) {
    val sekil = RoundedCornerShape(16.dp)
    Column(m.fillMaxHeight().clip(sekil).background(Renk.kart2).border(2.dp, ton, sekil).clickable(onClick = sec).padding(horizontal = 8.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(66.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(en, boy).border(2.5.dp, ton, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) { Simge("oynat", ton, 16.dp) } }
        Text(ad, color = Renk.yazi, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Text(oran, color = Renk.soluk, fontSize = 12.sp)
        Text(alt, color = ton, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
    }
}

package app.studyo.android

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone

/** Varsayılan ayarlar sayfasındaki maddeler; hangisinin uygulanacağı telefonda saklanır (hepsi açık gelir). */
object Varsayilan {
    /** anahtar, ad, simge, açıklama */
    val MADDELER = listOf(
        listOf("kadraj", "Kadrajı doldur", "kadraj", "Kare dolar · yüz/nesne kesilmez"),
        listOf("yuz", "Yüze yaklaş", "kisi", "Fotoğraf ve videoda yüz kadrajda kalır"),
        listOf("parlak", "Parlak silüet", "yildiz", "Yüzlere yaklaşınca kişinin çevresinde ışık (Google Fotoğraflar gibi)"),   // 5.12
        listOf("giris", "Giriş başlığı", "baslik", "Kırmızı alıntı · tarih · konum"),   // 4.80 (A6)
        listOf("abone", "Abone ol", "zil", "Kanalıma abone ol · zili aç"),
        listOf("kapanis", "Kapanış", "kalp", "Cam kartlar · teşekkür"),
        listOf("logo", "Logo", "logo", "Sol üst · %14 · %70 · son kullanılan"),   // 3.55
        listOf("muzik", "Müzik", "nota", "Konuya göre yerleşik müzik"),   // 3.61
        listOf("logogecis", "Logo geçişi", "logo", "Büyük logo · baş · orta · son"),   // 4.34
        // 4.80 (A3): Hazır › Açılış efektlerindeki düğmeler burada da (aynı kaynak: EditorDurum.acilisDegis)
        listOf("nokta", "Büyük nokta", "yildiz", "Siyahtan renkli nokta açılışı"),
        listOf("logobuyu", "Logo büyüyerek", "logo", "Ortada büyüyüp gider"),
        listOf("bokeh", "Bokeh açılış", "yildiz", "Mercek bulanık açılır, netleşir (CapCut gibi)"),
    )
    /** 4.80: açılış efekti maddeleri (proje alanı Giris.nokta / logoBuyu / bokeh; ilk kurulumda kapalı gelir). */
    val ACILIS = setOf("nokta", "logobuyu", "bokeh")
    /** 4.80 (A4): gruplu görünümün grupları — ad, ton sırası, maddeler. */
    val GRUPLAR = listOf(
        Triple("Kadraj", 0, listOf("kadraj", "yuz", "parlak")),
        Triple("Giriş", 1, listOf("giris")),
        Triple("Açılış efekti", 2, listOf("nokta", "logobuyu", "bokeh")),
        Triple("Logo", 3, listOf("logo", "logogecis")),
        Triple("Abone", 4, listOf("abone")),
        Triple("Kapanış", 0, listOf("kapanis")),
        Triple("Müzik", 1, listOf("muzik")),
    )
    /** 4.08: maddenin ayarlandığı bölüm (bölüm, alt menü, alt sayfa) — düğmenin altındaki "Ayarla ›" bağlantısı. */
    val BOLUM = mapOf(
        "kadraj" to Triple("duzenle", "klip", "kadraj"),
        "yuz" to Triple("nesne", "yuz", "yuzler"),
        "parlak" to Triple("nesne", "yuz", "yuzler"),
        "giris" to Triple("gorunum", "sablon", "giris"),
        "abone" to Triple("gorunum", "sablon", "abone"),
        "kapanis" to Triple("gorunum", "sablon", "kapanis"),
        "logo" to Triple("yayin", "logo", null),
        "muzik" to Triple("ses", "muzik", "hazir"),
        "logogecis" to Triple("efekt", "gecis", null),
        "nokta" to Triple("hazirb", "hazirlar", "acilis"),
        "logobuyu" to Triple("hazirb", "hazirlar", "acilis"),
        "bokeh" to Triple("hazirb", "hazirlar", "acilis"),
    )
    /** Sonradan eklenen maddeler: eski kayıtlı seçime bir kez eklenir (kullanıcı sonra kapatabilir). */
    private val YENI_MADDELER = listOf("logo", "muzik", "logogecis", "bokeh", "parlak")   // 5.12: Parlak silüet varsayılan açık   // 5.03: Bokeh açılış varsayılan olarak açılır (kapatılabilir)
    fun secili(ctx: Context): Set<String> {
        val ay = ctx.getSharedPreferences("ayar", 0)
        val kayitli = ay.getStringSet("varsayilan", null)?.toSet() ?: return MADDELER.map { it[0] }.filter { it !in ACILIS || it == "bokeh" }.toSet()
        val bilinen = ay.getStringSet("varsayilanBilinen", null)?.toSet() ?: emptySet()
        val eksik = YENI_MADDELER.filter { it !in bilinen }
        if (eksik.isEmpty()) return kayitli
        val s = kayitli + eksik
        ay.edit().putStringSet("varsayilan", s).putStringSet("varsayilanBilinen", bilinen + YENI_MADDELER).apply()
        return s
    }
    /** Varsayılan logo: en son projeye uygulanan kütüphane logosu (yoksa en yeni eklenen). */
    /** 5.52: fotoğrafların ekranda kalma süresi (ms) — Hazır › Hazır ayarlar › Fotoğraf süresi; yeni eklenen fotoğraflar da bununla gelir. */
    fun fotoMs(ctx: Context): Long = ctx.getSharedPreferences("ayar", 0).getLong("fotoMs", 5000L).coerceIn(1000L, 15_000L)
    fun fotoMsYaz(ctx: Context, ms: Long) = ctx.getSharedPreferences("ayar", 0).edit().putLong("fotoMs", ms).apply()
    fun sonLogo(ctx: Context): String? = ctx.getSharedPreferences("ayar", 0).getString("sonLogo", null)
    fun sonLogoYaz(ctx: Context, id: String) = ctx.getSharedPreferences("ayar", 0).edit().putString("sonLogo", id).apply()
    /** 4.34: kullanıcının son logo ayarları (yer, boyut, saydamlık) — yeni projelerde varsayılan. Yoksa sol üst · %12 · %60. */
    // 5.43 (Ahmet: "logo varsayılan opaklık %50, boyut 9"): yeni anahtar — önceki kayıtlı boyut/opaklık yerine %9 · %50; yer korunur
    fun logoAyarYaz(ctx: Context, l: Logo) = ctx.getSharedPreferences("ayar", 0).edit().putString("sonLogoAyar2", "${l.konum}|${l.boyut}|${l.opaklik}|${l.x}|${l.y}|${l.yuvarlak}").apply()
    fun logoAyar(ctx: Context, taban: Logo): Logo {
        val sp = ctx.getSharedPreferences("ayar", 0)
        val yeni = sp.getString("sonLogoAyar2", null)?.split('|')
        val p = yeni ?: sp.getString("sonLogoAyar", null)?.split('|') ?: return taban.copy(konum = "solUst", boyut = 0.09f, opaklik = 0.5f, x = -1f, y = -1f)
        return taban.copy(konum = p.getOrNull(0) ?: "solUst", boyut = (if (yeni != null) p.getOrNull(1)?.toFloatOrNull() else null) ?: 0.09f,
            opaklik = (if (yeni != null) p.getOrNull(2)?.toFloatOrNull() else null) ?: 0.5f,
            x = p.getOrNull(3)?.toFloatOrNull() ?: -1f, y = p.getOrNull(4)?.toFloatOrNull() ?: -1f, yuvarlak = p.getOrNull(5)?.toBooleanStrictOrNull() ?: true)
    }
    /** 4.59: hepsini seç (boşken "Uygulanacak madde seç" düğmesi) — tüm varsayılan maddeler açılır, hatırlanır. */
    fun hepsi(ctx: Context) { ctx.getSharedPreferences("ayar", 0).edit().putStringSet("varsayilan", MADDELER.map { it[0] }.toSet()).apply() }
    /** 4.80: maddeyi açık/kapalı yapar (açılış efekti kartlarından da çağrılır; iki görünüm aynı seçimi gösterir). */
    fun ayarla(ctx: Context, anahtar: String, acik: Boolean) {
        val s = secili(ctx).toMutableSet(); if (acik) s.add(anahtar) else s.remove(anahtar)
        ctx.getSharedPreferences("ayar", 0).edit().putStringSet("varsayilan", s).apply(); Ayarlar.otoYedek(ctx)
    }
    fun degistir(ctx: Context, anahtar: String) {
        val s = secili(ctx).toMutableSet(); if (!s.add(anahtar)) s.remove(anahtar)
        ctx.getSharedPreferences("ayar", 0).edit().putStringSet("varsayilan", s).apply()
    }
}

/** 4.80 (A2): "Varsayılan yap" ★ — bir bölümün o anki değerleri yeni projelerde varsayılan olur. Bütün ayar kartlarında başlığın sağında,
 *  aynı yerde ve aynı biçimde. "ayar" tercihinde saklanır → otomatik yedeğe girer (uygulama silinip kurulsa da geri yüklenir).
 *  Metinler (başlık, alt yazı, bantlar) ve ekrandaki elle taşıma saklanmaz; yalnız görünüm. */
object VarsayilanYap {
    private const val ANAHTAR = "yildizli"
    private fun oku(ctx: Context): org.json.JSONObject = try { org.json.JSONObject(ctx.getSharedPreferences("ayar", 0).getString(ANAHTAR, null) ?: "{}") } catch (_: Exception) { org.json.JSONObject() }
    private fun yaz(ctx: Context, o: org.json.JSONObject) { ctx.getSharedPreferences("ayar", 0).edit().putString(ANAHTAR, o.toString()).apply(); Ayarlar.otoYedek(ctx) }
    /** Bölümün projedeki güncel değeri (karşılaştırma ve saklama için JSON). */
    fun deger(p: Proje, bolum: String): String? = when (bolum) {
        "giris" -> JSON.encodeToString(Giris.serializer(), Giris(stil = p.giris.stil, hareket = p.giris.hareket, konum = p.giris.konum, olcek = p.giris.olcek,
            efektSes = p.giris.efektSes, sesSeviye = p.giris.sesSeviye, boncuk = p.giris.boncuk, sureMs = p.giris.sureMs))
        "acilis" -> JSON.encodeToString(Giris.serializer(), Giris(nokta = p.giris.nokta, noktaRenk = p.giris.noktaRenk, logoBuyu = p.giris.logoBuyu, logoGelMs = p.giris.logoGelMs,
            logoKalMs = p.giris.logoKalMs, logoGitMs = p.giris.logoGitMs, bokeh = p.giris.bokeh, bokehMs = p.giris.bokehMs, bokehGuc = p.giris.bokehGuc, bokehYog = p.giris.bokehYog, bokehBoy = p.giris.bokehBoy))
        "abone" -> JSON.encodeToString(Hatirlatici.serializer(), p.hatirlatici.copy(acik = false, ofsX = 0f, ofsY = 0f))
        "kapanis" -> JSON.encodeToString(Kapanis.serializer(), p.kapanis.copy(acik = false, ofsX = 0f, ofsY = 0f))
        "ozet" -> JSON.encodeToString(Ozet.serializer(), p.ozet.copy(acik = false, baslik = "", maddeler = "", ofsX = 0f, ofsY = 0f, basMs = -1))
        else -> null
    }
    /** 0 = işaretsiz · 1 = işaretli ve güncel değerle aynı · 2 = işaretli ama değer sonradan değişti (dokun = güncel değeri varsayılan yap). */
    fun durum(ctx: Context, p: Proje, bolum: String): Int { val k = oku(ctx).optString(bolum, ""); if (k.isEmpty()) return 0; return if (k == deger(p, bolum)) 1 else 2 }
    /** Dokunuş: işaretsiz/eski → güncel değer varsayılan olur · işaretli ve aynı → işaret kalkar. Dönüş: yeni durum. */
    fun degistir(ctx: Context, p: Proje, bolum: String): Int {
        val o = oku(ctx); val d = deger(p, bolum) ?: return 0
        return if (o.optString(bolum, "") == d) { o.remove(bolum); yaz(ctx, o); 0 } else { o.put(bolum, d); yaz(ctx, o); 1 }
    }
    /** Yeni projede: işaretli bölümlerin değerleri uygulanır (açık/kapalı durumu ve metinler projede kalır). */
    fun uygula(ctx: Context, p: Proje): Proje {
        val o = oku(ctx); var r = p
        runCatching { o.optString("giris", "").takeIf { it.isNotEmpty() }?.let { JSON.decodeFromString(Giris.serializer(), it) }?.let { g ->
            r = r.copy(giris = r.giris.copy(stil = g.stil, hareket = g.hareket, konum = g.konum, olcek = g.olcek, efektSes = g.efektSes, sesSeviye = g.sesSeviye, boncuk = g.boncuk, sureMs = g.sureMs)) } }
        runCatching { o.optString("acilis", "").takeIf { it.isNotEmpty() }?.let { JSON.decodeFromString(Giris.serializer(), it) }?.let { g ->
            r = r.copy(giris = r.giris.copy(nokta = g.nokta, noktaRenk = g.noktaRenk, logoBuyu = g.logoBuyu, logoGelMs = g.logoGelMs, logoKalMs = g.logoKalMs, logoGitMs = g.logoGitMs,
                bokeh = g.bokeh, bokehMs = g.bokehMs, bokehGuc = g.bokehGuc, bokehYog = g.bokehYog, bokehBoy = g.bokehBoy)) } }
        runCatching { o.optString("abone", "").takeIf { it.isNotEmpty() }?.let { JSON.decodeFromString(Hatirlatici.serializer(), it) }?.let { h ->
            r = r.copy(hatirlatici = h.copy(acik = r.hatirlatici.acik)) } }
        runCatching { o.optString("kapanis", "").takeIf { it.isNotEmpty() }?.let { JSON.decodeFromString(Kapanis.serializer(), it) }?.let { k ->
            r = r.copy(kapanis = k.copy(acik = r.kapanis.acik)) } }
        runCatching { o.optString("ozet", "").takeIf { it.isNotEmpty() }?.let { JSON.decodeFromString(Ozet.serializer(), it) }?.let { z ->
            r = r.copy(ozet = z.copy(acik = r.ozet.acik, baslik = r.ozet.baslik, maddeler = r.ozet.maddeler)) } }
        return r
    }
}

/** Çekim tarihi: fotoğrafta EXIF, videoda üstveri. Bilinmiyorsa 0. Giriş başlığının tarih bandı için. */
object Tarih {
    fun foto(ctx: Context, uri: Uri): Long = try {
        ctx.contentResolver.openInputStream(uri)?.use { s ->
            val e = ExifInterface(s)
            val m = e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: e.getAttribute(ExifInterface.TAG_DATETIME)
            m?.let { SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US).parse(it)?.time }
        } ?: 0L
    } catch (_: Exception) { 0L }

    /** MediaMetadataRetriever tarihi "20260926T143012.000Z" biçiminde verir. */
    fun video(ctx: Context, uri: Uri): Long = try {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            val m = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)?.trim().orEmpty()
            if (m.length >= 8 && !m.startsWith("1904") && !m.startsWith("1970")) {
                val f = SimpleDateFormat(if (m.length >= 15) "yyyyMMdd'T'HHmmss" else "yyyyMMdd", java.util.Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                f.parse(m.take(if (m.length >= 15) 15 else 8))?.time ?: 0L
            } else 0L
        } finally { r.release() }
    } catch (_: Exception) { 0L }

    /** 4.74: EXIF / dosya içi tarih yoksa galerinin kaydı: çekim tarihi (DATE_TAKEN), o da yoksa dosyanın değişme tarihi. */
    fun galeri(ctx: Context, uri: Uri): Long = try {
        if (uri.scheme != "content") 0L
        else ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (!c.moveToFirst()) 0L else {
                fun al(ad: String, kat: Long): Long { val i = c.getColumnIndex(ad); return if (i >= 0 && !c.isNull(i)) c.getLong(i) * kat else 0L }
                al(android.provider.MediaStore.MediaColumns.DATE_TAKEN, 1L).takeIf { it > 0 }
                    ?: al(android.provider.MediaStore.MediaColumns.DATE_MODIFIED, 1000L)
            }
        } ?: 0L
    } catch (_: Exception) { 0L }

    /** "26 EYLÜL 2026" */
    fun yaz(ms: Long): String = SimpleDateFormat("d MMMM yyyy", TR).format(Date(if (ms > 0) ms else System.currentTimeMillis())).uppercase(TR)
}

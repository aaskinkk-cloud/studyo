package app.studyo.android

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections

/** Bir projenin düzenleme durumu + önizleme oynatıcıları (ExoPlayer). Ekran kapanınca kapat() çağrılır. */
class EditorDurum(private val ctx: Context, id: String) {
    val kapsam = MainScope()
    val proje = MutableStateFlow((Depo.yukle(id) ?: Proje(id = id).also { Depo.kaydet(it) }).let { p ->
        // 3.43: önceki sürümde bozuk (NaN) kaydedilmiş katman değerleri açılışta onarılır
        fun Float.ok(v: Float) = if (isNaN() || isInfinite()) v else this
        p.copy(sesler = SesSatir.numarala(p.sesler), katmanlar = p.katmanlar.map { o -> o.copy(x = o.x.ok(0.5f), y = o.y.ok(0.5f), olcek = o.olcek.ok(if (o.tur == "metin") 0.075f else 0.35f),
            aci = o.aci.ok(0f), opaklik = o.opaklik.ok(1f), ses = o.ses.ok(1f), hiz = o.hiz.ok(1f)) }).let { kopyaNesneTemizle(sabitArkaPlan(nesneGoc(it))) }
    })
    val secili = MutableStateFlow(0)
    val sira = MutableStateFlow(0)          // önizlemede oynayan klip
    val konum = MutableStateFlow(0L)        // zaman çizelgesi (ms)
    val oynuyor = MutableStateFlow(false)
    val mesaj = MutableStateFlow<String?>(null)
    val uyari = MutableStateFlow<String?>(null)
    val mesgul = MutableStateFlow<String?>(null)
    val kaydediyor = MutableStateFlow(false)
    val kayitBas = MutableStateFlow(0L)

    val player: ExoPlayer = ExoPlayer.Builder(ctx).build()
    private val muzikPl: ExoPlayer = ExoPlayer.Builder(ctx).build()
    private val sesPller = ArrayList<ExoPlayer>()                       // 5.74: seslendirme oynatıcıları (gerektikçe açılır)
    private val sesCalan = LinkedHashMap<String, ExoPlayer>()          // çalan kaydın kimliği → oynatıcısı

    /** Önizlemede üst üste binen geçiş: giden klibin gerçek son T ms'si ikinci oynatıcıda (dışa aktarmadaki kuyrukla aynı).
     *  Eskiden son kare MediaMetadataRetriever ile alınıyordu; HDR videoda bu kare soluk/parlak çıktığı için geçişte parlama görünüyordu. */
    val kuyrukPl: ExoPlayer = ExoPlayer.Builder(ctx).build()
    private var kuyrukAnahtar: String? = null
    fun kuyrukHazirla(k: Klip, T: Long) {
        if (videoKapali()) return
        val a = "${k.id}#${k.sonMs}#$T#${k.ses}#${k.sessiz}"
        if (a == kuyrukAnahtar) return
        kuyrukAnahtar = a
        val mi = MediaItem.Builder().setUri(Uri.parse(k.uri)).setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs((k.sonMs - T).coerceAtLeast(k.basMs)).setEndPositionMs(k.sonMs).build()).build()
        kuyrukPl.volume = if (k.sesVar && !k.sessiz) duyum(k.ses).coerceIn(0f, 1f) else 0f
        kuyrukPl.setMediaItem(mi); kuyrukPl.prepare(); kuyrukPl.seekTo(0); kuyrukPl.pause()
    }
    fun kuyrukEsle(ofs: Long, oynat: Boolean) {
        val sapma = kuyrukPl.currentPosition - ofs
        val fark = kotlin.math.abs(sapma)
        if (oynat) {
            // Oynarken atlama (seek) çözücüyü durdurup görüntüyü sıçratıyordu: küçük kaymalar hızla düzeltilir, yalnız büyük kaymada atlanır.
            if (!kuyrukPl.isPlaying) { if (fark > 80) kuyrukPl.seekTo(ofs); kuyrukPl.play() }
            else if (fark > 700) kuyrukPl.seekTo(ofs)
            val hiz = when { sapma < -40 -> 1.12f; sapma > 40 -> 0.9f; else -> 1f }
            if (kuyrukPl.playbackParameters.speed != hiz) kuyrukPl.setPlaybackSpeed(hiz)
        }
        else { if (kuyrukPl.isPlaying) kuyrukPl.pause(); if (kuyrukPl.playbackParameters.speed != 1f) kuyrukPl.setPlaybackSpeed(1f); if (fark > 40) kuyrukPl.seekTo(ofs) }
    }
    fun kuyrukBekle() { if (kuyrukPl.isPlaying) kuyrukPl.pause() }
    private var kaydetIs: Job? = null
    private var tikIs: Job? = null
    private var kaydedici: MediaRecorder? = null
    private var kayitDosya: File? = null
    /** 5.69: dışa aktarma ekranı açık — hiçbir önizleme çözücüsü açılmaz. */
    private var onizlemeKapali = false
    /** 5.69: 8K projede kayıt sürerken açılmayı bekleyen önizleme. */
    private var kayitBekliyor = false

    init {
        muzikSureIzle()
        kapsam.launch { proje.collect { p -> if (p.klipler.any { !it.foto && it.sesVar }) konusmaHazirla() } }   // 5.42
        player.addListener(object : Player.Listener {
            // 3.80: düzenleme oynatıcısı kendi karesini çizdi → alttaki donmuş akıcı kare artık gerekmez (yüzey bırakılır, oynatıcı kalır)
            override fun onRenderedFirstFrame() { if (kompDurgun.value) kompDurgun.value = false }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                sira.value = player.currentMediaItemIndex
                // 3.42: seçili klip = oynatıcının üstündeki klip (izlerken ve sararken); klip şeridi buna göre kayar
                val ix = player.currentMediaItemIndex
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED && ix in proje.value.klipler.indices) secili.value = ix
                sesUygula()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                oynuyor.value = isPlaying
                if (isPlaying) tikBasla() else { muzikPl.pause(); sesDurdur(); katmanSesDurdur(); konum.value = anlik() }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    if (kaydediyor.value) kayitDurdur()
                    muzikPl.pause(); sesDurdur(); katmanSesDurdur()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Kayit.hata("önizleme", error)
                mesaj.value = "Önizleme oynatılamadı (${error.errorCodeName}). Dışa aktarma ayrı motorla yapılır."
            }
        })
        listeKur(0, 0)
        muzikKur()
        // 5.69: kayıt bitince bekletilen önizleme açılır
        kapsam.launch { DisaServisi.durum.collect { if (kayitBekliyor && !kayitSuruyor()) { kayitBekliyor = false; if (!onizlemeKapali) { player.pause(); player.prepare() } } } }
    }

    // ---------- 5.69: önizleme ile kayıt aynı video donanımını paylaşır ----------
    // KÖK NEDEN (26.12 19:45–22:47 kayıtları, 7680×4320 klipler): önizleme aynı anda ÜÇ 8K çözücü açıyordu — düzenleme oynatıcısı (duraklatılmış da olsa
    // çözücüsünü tutar) + akıcı oynatıcının o anki klibi + Media3'ün önceden açtığı sıradaki klip. Telefon üçüncüsünü açamayınca önizleme çöküyor,
    // hemen ardından başlatılan kayıt da kodlayıcıyı açamayabiliyordu (19:46). 4K ve altında davranış aynen eskisi gibidir.
    /** Projede 4K'dan büyük video var mı (8K, 5,3K…). */
    private fun cokBuyuk(): Boolean = proje.value.klipler.any { !it.foto && it.gen.toLong() * it.yuk > 12_000_000L }
    private fun kayitSuruyor() = DisaServisi.durum.value.let { it is DisaDurum.Calisiyor || it is DisaDurum.Dogrulaniyor }
    /** Şu an önizleme için çözücü açılmamalı mı: dışa aktarma ekranı açık ya da 8K projede kayıt sürüyor. */
    private fun videoKapali(): Boolean {
        if (onizlemeKapali) return true
        if (!kayitSuruyor() || !cokBuyuk()) return false
        if (!kayitBekliyor) { kayitBekliyor = true; mesaj.value = "Kayıt sürüyor · 8K önizleme kayıt bitince açılacak" }
        return true
    }
    /** Süren kişi kesme / takip taraması bitene kadar bekler (aynı çözücüyü ve işlemciyi kullanır; bitmeden kaydedilirse yazı arkaya geçmez). */
    fun taramaSuruyor(): Boolean = arkaIs?.isActive == true || takipIs?.isActive == true
    /** 5.70: döndürme / hız işlemi. 8K projede önizlemenin çözücüleri önce boşaltılır (son kare ekranda kalır), iş bitince geri açılır. */
    private suspend fun dosyaIsle(uri: String, basMs: Long, sonMs: Long, hiz: Float, sesli: Boolean, don: Int, ilerle: (Int) -> Unit): File {
        if (!cokBuyuk() || onizlemeKapali) return HizIsleyici.isle(ctx, uri, basMs, sonMs, hiz, sesli, don, ilerle)
        onizlemeKapali = true
        try {
            kompSil(); player.stop(); kuyrukPl.stop(); kuyrukAnahtar = null
            delay(300)      // çözücüler arka planda bırakılır
            return HizIsleyici.isle(ctx, uri, basMs, sonMs, hiz, sesli, don, ilerle)
        } finally {
            onizlemeKapali = false
            if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0 && !videoKapali()) player.prepare()
        }
    }
    suspend fun disaOncesiTarama() { while (taramaSuruyor()) delay(200) }

    // ---------- zaman çizelgesi ----------
    fun baslangic(i: Int): Long { val p = proje.value; return (0 until i.coerceIn(0, p.klipler.size)).sumOf { p.zKlip(it).sureMs } }
    fun anlik(): Long = (if (kompAktif.value) komp?.currentPosition?.coerceAtLeast(0) else null) ?: if (proje.value.klipler.isEmpty()) 0 else baslangic(player.currentMediaItemIndex) + player.currentPosition.coerceAtLeast(0)

    private fun ogeler(p: Proje): List<MediaItem> {
        val l = p.klipler.indices.map { p.zKlip(it) }.map { k ->
            val b = MediaItem.Builder().setUri(Uri.parse(k.uri)).setMediaId(k.id)
            if (k.foto) b.setMimeType(MimeTypes.IMAGE_JPEG).setImageDurationMs(k.fotoSureMs)
            else b.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(k.basMs).setEndPositionMs(k.sonMs).build())
            b.build()
        }.toMutableList()
        if (p.kapanisMs > 0) {
            // Kapanış kartı önizlemede de görünür (çıktıdakiyle aynı çizim, 1080 ölçeğinde)
            val (w, h) = Disa.boyut(p.bicim, 1080)
            val f = try { Disa.kapanisDosyasi(ctx, p, w, h, "kapanis_" + (p.kapanis.hashCode() * 31 + (Disa.kapanisLogo(ctx, p)?.yol.hashCode() + 512) * 7 + p.bicim.hashCode() + (p.klipler.lastOrNull()?.let { it.uri.hashCode() + it.sonMs.hashCode() } ?: 0) * 13).toUInt()) } catch (e: Exception) { Kayit.hata("kapanış kartı", e); null }
            if (f != null) l += MediaItem.Builder().setUri(Uri.fromFile(f)).setMediaId("kapanis").setMimeType(MimeTypes.IMAGE_JPEG).setImageDurationMs(p.kapanisMs).build()
        }
        return l
    }

    fun listeKur(i: Int = player.currentMediaItemIndex, ms: Long = player.currentPosition) {
        val p = proje.value
        if (p.klipler.isEmpty()) { player.clearMediaItems(); konum.value = 0; return }
        val liste = ogeler(p)
        val ii = i.coerceIn(0, liste.lastIndex)
        val sure = if (ii < p.klipler.size) p.zKlip(ii).sureMs else p.kapanisMs
        player.setMediaItems(liste, ii, ms.coerceIn(0, (sure - 1).coerceAtLeast(0)))
        if (!videoKapali()) player.prepare()
        sira.value = ii
        sesUygula()
    }

    /** Dışa aktarma sırasında donanım çözücüleri boşaltılır (büyük videolarda çakışmayı önler). */
    fun onizlemeBirak() { onizlemeKapali = true; kompSil(); player.pause(); player.stop(); kuyrukPl.stop(); kuyrukAnahtar = null; muzikPl.stop(); sesCalan.clear(); sesPller.forEach { it.stop() }; katmanPl.values.forEach { it.stop() } }
    // 5.31 KÖK NEDEN ("kaydettikten sonra taslağa dönünce sesler kayboluyor"): dışa aktarırken ses katmanı ve seslendirme oynatıcıları
    // durduruluyordu (stop = boşta); dönüşte yeniden hazırlanmıyordu — kaynak aynı olduğu için "zaten yüklü" sanılıp sessiz kalıyordu.
    // Artık dönüşte bırakılıp sıfırdan kurulur.
    fun onizlemeGeri() {
        onizlemeKapali = false
        katmanPl.values.forEach { try { it.release() } catch (_: Exception) {} }; katmanPl.clear()
        sesCalan.clear(); sesPller.forEach { try { it.clearMediaItems() } catch (_: Exception) {} }
        MuzikZarf.sar(konum.value)
        listeKur(sira.value, 0); muzikKur(); sesUygula()
    }

    private fun sesUygula() {
        val k = proje.value.klipler.getOrNull(player.currentMediaItemIndex)
        player.volume = if (k == null || kaydediyor.value || k.sessiz) 0f else klipSesDuzey(k, player.currentMediaItemIndex, konum.value)
        proje.value.muzik?.let { muzikPl.volume = muzikSesi(it, k) }
    }

    /** 3.52: t anında videonun kendi sesi (açık) ya da seslendirme var mı */
    private fun konusmaVar(t: Long): Boolean = kisCarpan(konusmaAr(false), t) < 0.99f

    /** 3.46: o anki klibin kendi sesi varsa (ve açıksa) müzik otomatik kısılır. */
    private fun muzikSesi(m: Muzik, @Suppress("UNUSED_PARAMETER") k: Klip? = null): Float {
        val t = konum.value
        val kis = if (m.otoKis && !muzikCapraz(m)) kisCarpan(konusmaAr(true), t) else 1f   // 5.42: konuşma bitince müzik ~0,6 sn'de açılır
        return (duyum(m.ses) * kis * muzikSolma(m, t, proje.value.toplamMs)).coerceIn(0f, 1f)   // 3.70: yumuşak giriş/çıkış
    }
    /** 5.42: konuşma aralıkları (ms) — proje ya da çözümleme değişince yeniden hesaplanır. */
    private var konOnbellek: Triple<Proje, Int, Pair<List<LongArray>, List<LongArray>>>? = null
    private fun konusmaAr(sesKatmanlari: Boolean): List<LongArray> {
        val p = proje.value; val sv = KonusmaBellek.surum
        val c = konOnbellek?.takeIf { it.first === p && it.second == sv } ?: Triple(p, sv,
            Disa.konusmaAraliklari(p, true).map { longArrayOf(it[0] / 1000, it[1] / 1000) } to Disa.konusmaAraliklari(p, false).map { longArrayOf(it[0] / 1000, it[1] / 1000) }).also { konOnbellek = it }
        return if (sesKatmanlari) c.third.first else c.third.second
    }
    /** içeride MUZIK_KIS; dışarıda en yakın konuşmaya uzaklığa göre 0,6 sn'de 1'e çıkar (dışa aktarmadaki yumuşak geçişe yakın). */
    private fun kisCarpan(ar: List<LongArray>, t: Long): Float {
        var en = Long.MAX_VALUE
        for (r in ar) { if (t in r[0]..r[1]) return MUZIK_KIS; en = minOf(en, if (t < r[0]) r[0] - t else t - r[1]) }
        return if (en >= 600) 1f else MUZIK_KIS + (1f - MUZIK_KIS) * (en / 600f)
    }
    /** 5.42: video kliplerin ses çözümlemesi arka planda (müzik kısma için). */
    private fun konusmaHazirla() {
        val u = proje.value.klipler.filter { !it.foto && it.sesVar }.map { it.uri }.distinct()
        if (u.isEmpty()) return
        kapsam.launch { u.forEach { runCatching { KonusmaBellek.hazirla(ctx, it) } } }
    }

    fun git(ms: Long) {
        if (kompAktif.value) { kompDuraklat(ms.coerceAtLeast(0)); return }
        val p = proje.value
        if (p.klipler.isEmpty()) return
        var t = ms.coerceIn(0, (p.toplamMs - 1).coerceAtLeast(0))
        var bulundu = false
        for (i in p.klipler.indices) {
            val d = p.zKlip(i).sureMs
            if (t < d) { player.seekTo(i, t); secili.value = i; bulundu = true; break }
            t -= d
        }
        if (!bulundu) {
            if (p.kapanisMs > 0 && player.mediaItemCount > p.klipler.size) player.seekTo(p.klipler.size, t.coerceIn(0, p.kapanisMs - 1))
            else player.seekTo(p.klipler.lastIndex, (p.zKlip(p.klipler.lastIndex).sureMs - 1).coerceAtLeast(0))
        }
        konum.value = ms
        muzikHizala()
    }

    private fun tikBasla() {
        tikIs?.cancel()
        tikIs = kapsam.launch {
            muzikHizala()
            sonSesKonum = -1L
            while (isActive && player.isPlaying) {
                konum.value = anlik()
                sfxTik(konum.value)
                sesTakip()
                katmanSesTik(konum.value)
                proje.value.muzik?.let { m ->
                    muzikPl.volume = muzikSesi(m)
                    if (muzikBekliyor && konum.value >= m.videoBasMs) muzikHizala()   // 5.23: başlama anı geldi
                }
                // 5.23/5.24: video sesi zarfı (müzik geçişi + klibin kendi açılma/kısılması)
                proje.value.klipler.getOrNull(player.currentMediaItemIndex)?.let { k ->
                    if (!kaydediyor.value && !k.sessiz && (videoZarfVar(proje.value.muzik) || k.sesGirisMs > 0 || k.sesCikisMs > 0))
                        player.volume = klipSesDuzey(k, player.currentMediaItemIndex, konum.value) }
                delay(40)
            }
        }
    }

    /** 5.29: oynuyorsa durdurur (çizelgede bir katmana dokununca); duruyorsa bir şey yapmaz. */
    fun durdur() {
        if (kompHazirlaniyor) { kompSil(); git(konum.value); return }
        if (kompAktif.value) { kompDuraklat(); return }
        if (player.isPlaying) player.pause()
    }

    /** 5.84: oynamıyorsa kaldığı yerden (sondaysa baştan) oynatır; oynuyorsa dokunmaz. */
    fun oynat() { if (!oynuyor.value && !kompAktif.value && !kompHazirlaniyor && !player.isPlaying) oynatDurdur() }

    fun oynatDurdur() {
        if (kompHazirlaniyor) { kompSil(); git(konum.value); return }
        if (kompAktif.value) { kompDuraklat(); return }
        if (player.isPlaying) { player.pause(); return }
        if (videoKapali()) { mesaj.value = "Kayıt sürüyor · 8K önizleme kayıt bitince açılacak"; return }
        if (player.playbackState == Player.STATE_ENDED || konum.value >= proje.value.toplamMs - 60) git(0)
        if (kompBaslat()) return
        player.play()
    }

    // ---------- akıcı önizleme ----------
    // KÖK NEDEN: oynatırken önizleme iki ayrı oynatıcı (ana klip + giden klibin kuyruğu) ve üstünde Compose çizimleriyle
    // birleştiriliyordu; bunlar kare kare eşlenemez → geçişte sıçrama/takılma. Web Kareden Videoya her kareyi TEK tuvalde çizer.
    // Çözüm: oynatırken dışa aktarmadaki kompozisyonun AYNISI tek boru hattında oynatılır (Media3 CompositionPlayer):
    // geçiş, erime, yazılar, katmanlar, müzik — hepsi tek saatle. Durdurunca düzenleme önizlemesine dönülür.
    private var komp: androidx.media3.transformer.CompositionPlayer? = null
    /** Akıcı önizleme oynatılıyor/hazırlanıyor (yüzey ekranda, en altta). */
    val kompAktif = MutableStateFlow(false)
    /** İlk kare çizildi: düzenleme önizlemesi gizlenir (o ana kadar eski görüntü üstte kalır → siyah ekran görünmez). */
    val kompGorunur = MutableStateFlow(false)
    /** 3.80 KÖK DÜZELTME (durdurunca siyah ekran): akıcı oynatıcı duraklatılınca yüzeyi kaldırılmaz; donmuş son kare düzenleme
     *  önizlemesinin ALTINDA kalır. Düzenleme oynatıcısı kendi karesini çizene kadar (ya da hiç çizemezse) bu kare görünür → siyah yok. */
    val kompDurgun = MutableStateFlow(false)
    private var kompYuzey: android.view.SurfaceView? = null
    private var kompHazirlaniyor = false
    private var kompTikIs: Job? = null
    private var kompBekciIs: Job? = null
    private var kompHazirlikIs: Job? = null
    private var kompHata = 0
    /** Üst üste iki kez açılamazsa bu oturumda standart önizleme kullanılır. */
    private var akiciKapali = false

    fun kompYuzeyBagla(sv: android.view.SurfaceView?) {
        val eski = kompYuzey
        kompYuzey = sv
        try {
            if (sv != null) komp?.setVideoSurfaceView(sv)
            else if (eski != null) komp?.clearVideoSurfaceView(eski)
        } catch (e: Exception) { Kayit.hata("akıcı önizleme yüzey", e) }
    }

    private fun kompBaslat(): Boolean {
        if (akiciKapali) return false
        if (kompHazirlaniyor) return true
        val p = proje.value
        if (p.klipler.isEmpty()) return false
        val bas = konum.value.coerceAtLeast(0)
        val hazir = komp
        if (hazir != null) {          // proje değişmedi (her düzenleme kompozisyonu siler): anında devam
            kompOynat(hazir, bas, -1L)
            return true
        }
        kompHazirlaniyor = true
        kompAktif.value = true; kompGorunur.value = false; oynuyor.value = true
        kompHazirlikIs = kapsam.launch {
            val t0 = System.currentTimeMillis()
            val (w, h) = Disa.boyut(p.bicim, 720)
            // 3.32: geçişler kompozisyonun içinde tek tuvalde çizilir (TekTuval.kt); önceden hazırlanan parça ve bekleme yok
            val comp = withContext(Dispatchers.Default) {
                runCatching { Disa.kompozisyon(ctx, p, w, h, Disa.HDR_COZUCU, onizleme = true) }.onFailure { Kayit.hata("akıcı önizleme kur", it) }.getOrNull()
            }
            if (!kompHazirlaniyor) { kompAktif.value = false; return@launch }      // bu arada durduruldu/değiştirildi
            kompHazirlaniyor = false
            if (comp == null) { kompBasarisiz(bas, "kompozisyon kurulamadı"); return@launch }
            try {
                // 3.32: dizide yalnız klipler var (geçiş parçası yok) → Media3'ün varsayılan yolu, cihaz kaydında parçasız
                // projelerde her seferinde çalışan biçim. 3.20–3.31'deki çökme, diziye konan kısa mp4 parçalardan geliyordu.
                // 3.40: fotoğraflar dışa aktarmadaki gibi sRGB'ye çevrilerek açılır (Media3'ün önizleme çözücüsü çevirmiyordu;
                // telefon fotoğrafları Display P3) → önizleme renkleri = kayıt renkleri = geçişteki renkler.
                val buyuk = cokBuyuk()
                if (buyuk) Kayit.yaz("  8K klip: önizleme tek çözücüyle")
                val cp = androidx.media3.transformer.CompositionPlayer.Builder(ctx).also { if (buyuk) androidx.media3.transformer.TekCozucu.uygula(it) }.setImageDecoderFactory(srgbResimCozucu())
                    .setVideoGraphFactory(androidx.media3.effect.SingleInputVideoGraph.Factory(Disa.renkIsleyici()))   // 4.82: kayıtla aynı renk işleyicisi
                    .build()
                cp.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) { if (komp === cp && kompAktif.value) oynuyor.value = isPlaying }
                    override fun onRenderedFirstFrame() { if (komp === cp) kompGorunur.value = true }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED && komp === cp && kompAktif.value) kompDuraklat(proje.value.toplamMs - 1)
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        Kayit.hata("akıcı önizleme", error)
                        var c: Throwable? = error.cause; var n = 0
                        while (c != null && n < 4) { Kayit.hata("  neden ${++n}", c); c = c.cause.takeIf { it !== c } }
                        if (komp === cp) kompBasarisiz(cp.currentPosition.coerceAtLeast(0), "oynatıcı hatası ${error.errorCodeName}")
                    }
                })
                cp.setComposition(comp)
                komp = cp
                Depo.onizlemeCokmesi = { e -> if (komp === cp) { Kayit.yaz("Akıcı önizleme iş parçacığı çöktü (uygulama korundu): ${e.javaClass.simpleName}"); kompBasarisiz(konum.value, "oynatıcı çöktü") } }
                Kayit.yaz("Akıcı önizleme kuruldu: ${p.klipler.size} klip, ${comp.sequences.size} dizi, ${w}x$h, ${System.currentTimeMillis() - t0} ms")
                kompOynat(cp, bas, t0)
            } catch (e: Throwable) {
                Kayit.hata("akıcı önizleme başlat", e)
                kompBasarisiz(bas, "başlatılamadı")
            }
        }
        return true
    }

    @Suppress("DEPRECATION")
    private fun srgbResimCozucu(): androidx.media3.exoplayer.image.ImageDecoder.Factory =
        androidx.media3.exoplayer.image.BitmapFactoryImageDecoder.Factory { veri, uz ->
            val sinir = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(veri, 0, uz, sinir)
            var ss = 1
            while (maxOf(sinir.outWidth, sinir.outHeight) / ss > 4096) ss *= 2
            val o = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = ss
                inPreferredColorSpace = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB)
            }
            android.graphics.BitmapFactory.decodeByteArray(veri, 0, uz, o)
                ?: throw androidx.media3.exoplayer.image.ImageDecoderException("Fotoğraf açılamadı")
        }

    private fun kompOynat(cp: androidx.media3.transformer.CompositionPlayer, bas: Long, t0: Long) {
        kompDurgun.value = false
        kompAktif.value = true
        kompYuzey?.let { try { cp.setVideoSurfaceView(it) } catch (_: Exception) {} }
        MuzikZarf.sar(bas)
        // 5.69: 8K'da düzenleme oynatıcısının çözücüsü boşaltılır; durdurunca (kompDuraklat / kompSil) yeniden hazırlanır, o ana kadar donmuş kare görünür
        if (cokBuyuk()) { player.stop(); kuyrukPl.stop(); kuyrukAnahtar = null }
        cp.seekTo(bas)
        if (cp.playbackState == Player.STATE_IDLE) cp.prepare()
        cp.play()
        kompTikIs?.cancel()
        kompTikIs = kapsam.launch {
            while (isActive && komp === cp && kompAktif.value) {
                val pos = cp.currentPosition.coerceAtLeast(0)
                konum.value = pos
                // ilk kare bildirimi gelmezse: oynatma ilerleyince yüzey öne alınır
                if (!kompGorunur.value && cp.isPlaying && pos > bas + 120) kompGorunur.value = true
                delay(40)
            }
        }
        // Takılma bekçisi: önce HAZIR olmasını bekler (büyük HDR kliplerde çözücüler 2 sn'yi geçebiliyor), sonra 1,5 sn ilerleme arar.
        kompBekciIs?.cancel()
        kompBekciIs = kapsam.launch {
            val b0 = System.currentTimeMillis()
            while (komp === cp && kompAktif.value && cp.playbackState != Player.STATE_READY && System.currentTimeMillis() - b0 < 12_000) delay(100)
            if (komp !== cp || !kompAktif.value) return@launch
            val hazirMs = System.currentTimeMillis() - b0
            Kayit.yaz("Akıcı önizleme hazır: $hazirMs ms (durum=${cp.playbackState})")
            // 3.33: 1,5 sn'lik tek ölçüm, geç ama sağlıklı başlayan oynatmayı da "takıldı" sayıyordu (kayıt 14.11 21:11:55 ve
            // 21:30:32: konum tam kıpırdamaya başlarken kesildi). Artık 5 sn boyunca ilerleme aranır; ne kadar geç başladığı yazılır.
            val p0 = cp.currentPosition
            val i0 = System.currentTimeMillis()
            var ilerledi = false
            while (komp === cp && kompAktif.value && cp.playWhenReady && System.currentTimeMillis() - i0 < 5000) {
                delay(100)
                if (cp.currentPosition > p0 + 150) { ilerledi = true; break }
            }
            val gecen = System.currentTimeMillis() - i0
            if (komp === cp && kompAktif.value && cp.playWhenReady && !ilerledi) {
                Kayit.yaz("Akıcı önizleme ilerlemedi: hazırlık=$hazirMs ms, bekleme=$gecen ms, durum=${cp.playbackState}, oynuyor=${cp.isPlaying}, başlangıç=$p0, konum=${cp.currentPosition}, dizi=${cp.currentTimeline.windowCount}")
                kompBasarisiz(bas, "ilerlemedi")
            } else if (komp === cp) {
                if (ilerledi && gecen > 600) Kayit.yaz("Akıcı önizleme geç başladı: $gecen ms (başlangıç=$p0)")
                kompHata = 0
            }
        }
    }

    /** Akıcı önizleme açılamadı/takıldı: standart önizlemeyle aynı yerden oynamaya devam. İki kez olursa oturum boyunca kapanır. */
    private fun kompBasarisiz(bas: Long, neden: String) {
        kompHata++
        if (kompHata >= 2) akiciKapali = true
        Kayit.yaz("Akıcı önizleme başarısız ($neden), deneme $kompHata${if (akiciKapali) " — bu oturumda kapatıldı" else ""}")
        kompSil()
        git(bas)
        mesaj.value = if (akiciKapali) "Akıcı önizleme bu projede açılamadı; standart önizleme kullanılıyor." else "Akıcı önizleme yeniden hazırlanacak."
        player.play()
    }

    /** Duraklat: akıcı oynatıcı kapatılmaz (bir sonraki ▶ anında başlar); düzenleme önizlemesi aynı kareye gelir. */
    private fun kompDuraklat(konumaGit: Long = -1L) {
        val cp = komp
        val pos = if (konumaGit >= 0) konumaGit else cp?.currentPosition?.coerceAtLeast(0) ?: konum.value
        try { cp?.pause() } catch (_: Exception) {}
        kompTikIs?.cancel(); kompBekciIs?.cancel()
        kompDurgun.value = cp != null
        kompAktif.value = false; kompGorunur.value = false; oynuyor.value = false
        // düzenleme oynatıcısı hata yüzünden durmuşsa (ör. çözücü yetmedi) yeniden hazırlanır; yoksa sarma kare çizmez
        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) { if (!cokBuyuk()) Kayit.yaz("Durdur: önizleme oynatıcısı boştaydı, yeniden hazırlandı"); player.prepare() }
        git(pos)
        // fotoğrafta kare bildirimi gelmeyebilir: fotoğraf hazırsa kısa süre sonra alttaki kare bırakılır (Sığdır'da kenarda görünmesin)
        if (cp != null) kapsam.launch {
            delay(1200)
            val k = proje.value.klipler.getOrNull(player.currentMediaItemIndex)
            if (kompDurgun.value && !kompAktif.value && k?.foto == true && player.playbackState == Player.STATE_READY) kompDurgun.value = false
        }
    }

    /** Kompozisyon değişti ya da ekran kapanıyor: akıcı oynatıcı bırakılır. */
    private fun kompSil() {
        if (kompHazirlaniyor) kompHazirlikIs?.cancel()
        kompHazirlikIs = null
        kompHazirlaniyor = false
        kompTikIs?.cancel(); kompBekciIs?.cancel()
        val cp = komp; komp = null
        kompAktif.value = false; kompGorunur.value = false; kompDurgun.value = false
        oynuyor.value = player.isPlaying
        if (cp != null) try { cp.release() } catch (_: Exception) {}
        // akıcı oynatıcının çözücüleri bırakıldı: düzenleme oynatıcısı o anki kareyi yeniden çizsin (siyah kalmasın)
        if (cp != null && !player.isPlaying && player.mediaItemCount > 0) try {
            if (player.playbackState == Player.STATE_IDLE && !videoKapali()) player.prepare()
            player.seekTo(player.currentMediaItemIndex, player.currentPosition.coerceAtLeast(0))
        } catch (e: Exception) { Kayit.hata("önizleme kare yenile", e) }
    }

    fun sec(i: Int) {
        if (i !in proje.value.klipler.indices) return
        secili.value = i
        git(baslangic(i))
    }
    fun onceki() = sec((secili.value - 1).coerceAtLeast(0))
    fun sonraki() = sec((secili.value + 1).coerceAtMost(proje.value.klipler.lastIndex))

    // ---------- müzik / seslendirme önizlemesi ----------
    private fun muzikKur() {
        val m = proje.value.muzik
        if (m == null) { muzikPl.clearMediaItems(); return }
        muzikPl.setMediaItem(MediaItem.fromUri(m.uri))
        muzikPl.repeatMode = if (m.dongu) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        muzikPl.volume = muzikSesi(m)
        muzikPl.prepare()
    }

    private var muzikBekliyor = false
    /** 5.27: dosyadan müzik eklenince açılan "hangi kısmı çalsın" ekranı */
    val muzikHizli = MutableStateFlow(false)
    /** 5.24: klibin o anki ses düzeyi — ses × müzik geçişi × klibin kendi açılma/kısılması */
    private fun klipSesDuzey(k: Klip, i: Int, t: Long): Float {
        val p = proje.value; val b = baslangic(i); val uz = p.zKlip(i.coerceIn(0, (p.klipler.size - 1).coerceAtLeast(0))).sureMs
        return (duyum(k.ses) * videoSesKat(p.muzik, t, p.toplamMs) * sesSolma(t - b, uz, k.sesGirisMs, k.sesCikisMs)).coerceIn(0f, 1f)
    }
    private fun muzikHizala() {
        val m = proje.value.muzik ?: return
        if (kaydediyor.value) { muzikPl.pause(); return }
        val t = anlik()
        val d = if (m.sureMs > 0) m.sureMs else muzikPl.duration.takeIf { it > 0 } ?: 0L
        // 5.23: müzik videoda videoBasMs'de başlar, şarkının kaynakBasMs'sinden; tekrar şarkının başından
        if (t < m.videoBasMs) { muzikPl.pause(); muzikPl.seekTo(m.kaynakBasMs); muzikBekliyor = true; return }
        muzikBekliyor = false
        val s = m.kaynakBasMs + (t - m.videoBasMs)
        if (!m.dongu && d > 0 && s >= d) { muzikPl.pause(); return }
        muzikPl.seekTo(if (m.dongu && d > 0) (if (s < d) s else (s - d) % d) else s)
        if (player.isPlaying) muzikPl.play() else muzikPl.pause()
    }

    /** 5.74: o anda çalması gereken bütün AÇIK kayıtlar birlikte çalar.
     *  KÖK NEDEN: tek oynatıcı ilk kaydı seçiyordu; üst üste binen kayıtlarda ilki kapalıysa açık olan da duyulmuyordu. */
    private fun sesTakip() {
        if (kaydediyor.value) return
        val t = anlik()
        val aktif = proje.value.sesler.filter { SesSatir.acik(it) && t >= it.basMs && t < it.basMs + it.sureMs }.take(4)
        sesCalan.keys.filter { id -> aktif.none { it.id == id } }.forEach { sesCalan.remove(it)?.pause() }
        for (s in aktif) {
            val yeni = s.id !in sesCalan
            val pl = sesCalan.getOrPut(s.id) { sesPller.firstOrNull { it !in sesCalan.values } ?: ExoPlayer.Builder(ctx).build().also { sesPller += it } }
            pl.volume = (duyum(s.ses) * sesSolma(t - s.basMs, s.sureMs, s.sesGirisMs, s.sesCikisMs)).coerceIn(0f, 1f)   // 5.33: açılma/kısılma
            if (yeni) {
                pl.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(s.calYol))))
                pl.prepare(); pl.seekTo(t - s.basMs + s.kesMs); pl.play()   // 4.82: baştan kırpma
            }
        }
    }
    private fun sesDurdur() { sesPller.forEach { it.pause() }; sesCalan.clear() }

    // ---------- düzenleme ----------
    // geri al / yinele: 40 adım; 800 ms içindeki ardışık değişiklikler (yazı yazma, sürükleme) tek adım sayılır
    private val geriYigin = ArrayDeque<Proje>(); private val ileriYigin = ArrayDeque<Proje>(); private var sonAdim = 0L
    val geriVar = MutableStateFlow(false); val ileriVar = MutableStateFlow(false)
    private fun yiginBildir() { geriVar.value = geriYigin.isNotEmpty(); ileriVar.value = ileriYigin.isNotEmpty() }
    fun geriAl() { val o = geriYigin.removeLastOrNull() ?: return; ileriYigin.addLast(proje.value); geriYukle(o); mesaj.value = "Geri alındı" }
    fun yinele() { val o = ileriYigin.removeLastOrNull() ?: return; geriYigin.addLast(proje.value); geriYukle(o); mesaj.value = "Yinelendi" }
    private fun geriYukle(o: Proje) {
        val i = player.currentMediaItemIndex; val ms = player.currentPosition
        proje.value = o.copy(guncelleme = System.currentTimeMillis()); sonAdim = 0L
        secili.value = secili.value.coerceIn(0, (o.klipler.size - 1).coerceAtLeast(0))
        listeKur(i.coerceAtMost((o.klipler.size - 1).coerceAtLeast(0)), ms); kaydetPlanla(); yiginBildir()
    }

    fun guncelle(yapi: Boolean = false, f: (Proje) -> Proje) {
        if (komp != null || kompHazirlaniyor) { val calisiyor = kompAktif.value; val pos = konum.value; kompSil(); if (calisiyor) git(pos) }
        val i = player.currentMediaItemIndex; val ms = player.currentPosition
        val once = proje.value; val simdi = System.currentTimeMillis()
        if (yapi || simdi - sonAdim > 800) { geriYigin.addLast(once); if (geriYigin.size > 40) geriYigin.removeFirst() }
        sonAdim = simdi; ileriYigin.clear(); yiginBildir()
        val yeni = belTasi(once, izKorun(once, f(once)), true)
        proje.value = sabitArkaPlan(belTasi(yeni, bagliNesneler(once, bagliKatmanlar(once, yeni)), false)).copy(guncelleme = simdi)
        if (yapi) listeKur(i, ms) else sesUygula()
        kaydetPlanla()
    }

    private fun kaydetPlanla() {
        kaydetIs?.cancel()
        kaydetIs = kapsam.launch {
            delay(800)
            val p = proje.value
            withContext(Dispatchers.IO) { Depo.kaydet(p) }
        }
    }

    /** Hemen kaydeder (Kaydet düğmesi, ekrandan çıkış, dışa aktarma öncesi). */
    fun kaydetSimdi(bildir: Boolean = true) {
        kaydetIs?.cancel()
        Depo.kaydet(proje.value)
        if (bildir) mesaj.value = "Kaydedildi"
    }

    // ---------- 3.76: klibe bağlı katmanlar ----------
    private fun klipBaslari(p: Proje): Map<String, Long> {
        val m = HashMap<String, Long>(); var t = 0L
        p.klipler.forEachIndexed { j, k -> m[k.id] = t; t += p.zKlip(j).sureMs }
        return m
    }

    /** Araya klip eklenince, klip silinince/taşınınca/kırpılınca: bağlı katman, klibinin başlangıcı ne kadar kaydıysa o kadar kayar.
     *  Katmanın kendisi bu adımda elle değiştirildiyse dokunulmaz. Klibi silinen katmanın bağı çözülür (katman yerinde kalır). */
    private fun bagliKatmanlar(once: Proje, yeni: Proje): Proje {
        if (yeni.katmanlar.none { it.klipId.isNotEmpty() }) return yeni
        val a = klipBaslari(once); val b = klipBaslari(yeni)
        if (a == b) return yeni
        val eski = once.katmanlar.associateBy { it.id }
        var degisti = false
        val l = yeni.katmanlar.map { o ->
            if (o.klipId.isEmpty()) return@map o
            val bs = b[o.klipId] ?: run { degisti = true; return@map o.copy(klipId = "") }
            val as0 = a[o.klipId] ?: return@map o
            val e = eski[o.id]
            if (e == null || e.basMs != o.basMs || e.sonMs != o.sonMs) return@map o
            val d = bs - as0
            if (d == 0L) o else { degisti = true; o.copy(basMs = (o.basMs + d).coerceAtLeast(0), sonMs = (o.sonMs + d).coerceAtLeast(300)) }
        }
        return if (degisti) yeni.copy(katmanlar = l) else yeni
    }

    /** 4.12 KÖK NEDEN ("yüzleri bulunca süresi uzayan fotoğrafta kesilen nesne başka yere kayıyor"): nesnenin zamanı mutlak
     *  zaman çizelgesi ms'siydi; öndeki klip uzayınca nesne yerinde kalıp başka klibin üstüne düşüyordu. Artık nesne kendi klibine
     *  bağlı: klip kayınca birlikte kayar, klibin tamamını kaplayan nesne klip uzayınca/kısalınca onunla uzar/kısalır.
     *  Klip silinirse bağ çözülür (nesne o anki yerinde kalır). Kullanıcının o adımda değiştirdiği nesne zamanına dokunulmaz. */
    /** 5.83: nesne zaman çizelgesinde kayınca belirme anı da birlikte kayar. butun: yalnız nesne boyu değişmeden taşındıysa (uçtan kısaltmada belirme anı yerinde kalır). */
    private fun belTasi(once: Proje, yeni: Proje, butun: Boolean): Proje {
        if (once === yeni || yeni.nesneler.none { it.belir }) return yeni
        val e = once.nesneler.associateBy { it.id }
        return yeni.copy(nesneler = yeni.nesneler.map { n -> val o = e[n.id]; if (o == null || !n.belir || !o.belir || o.belBas != n.belBas) return@map n
            val d = n.basMs - o.basMs; if (d == 0L || (butun && n.sonMs - o.sonMs != d)) n else n.copy(belBas = (n.belBas + d).coerceAtLeast(0)) })
    }
    /** 5.83: klibin dosyası değişince (hız, döndürme) izlenen nokta geçersizdir: takip resmi o anki yerinde ekrana sabit kalır, noktası yeniden seçilir. */
    private fun izKorun(once: Proje, yeni: Proje): Proje {
        if (yeni.nesneler.none { it.takipli }) return yeni
        val u = once.klipler.associate { it.id to it.uri }; val degisen = yeni.klipler.filter { u[it.id] != null && u[it.id] != it.uri }.map { it.id }.toSet()
        if (degisen.isEmpty()) return yeni
        return yeni.copy(nesneler = yeni.nesneler.map { if (it.takipli && it.klipId in degisen) nesneSabitHal(once, it) else it })
    }
    private fun bagliNesneler(once: Proje, yeni: Proje): Proje {
        if (yeni.nesneler.none { it.klipId.isNotEmpty() }) return yeni
        val a = klipBaslari(once); val b = klipBaslari(yeni)
        val da = klipSureleri(once); val db = klipSureleri(yeni)
        if (a == b && da == db) return yeni
        val eski = once.nesneler.associateBy { it.id }
        var degisti = false
        val l = yeni.nesneler.map { n ->
            if (n.klipId.isEmpty()) return@map n
            val bs = b[n.klipId] ?: run {
                degisti = true
                val j = once.klipler.indexOfFirst { it.id == n.klipId }
                if (n.bagli && j >= 0) {
                    if (n.takipli) return@map nesneSabitHal(once, n).copy(klipId = "")
                    val (RW, RH) = Disa.boyut(yeni.bicim, 1080); val kk = once.klipler[j]
                    return@map NesneBag.ekranda(n, kk, RW, RH, Yuz.an(kk, RW, RH, 0f, j)).copy(klipId = "", kw = 0f)
                }
                return@map n.copy(klipId = "")
            }
            val as0 = a[n.klipId] ?: return@map n
            val e = eski[n.id]
            if (e == null || e.basMs != n.basMs || e.sonMs != n.sonMs) return@map n
            val ad = da[n.klipId] ?: 0L; val bd = db[n.klipId] ?: 0L
            val tamKlip = n.basMs <= as0 + 30 && n.sonMs >= as0 + ad - 30
            val yeniN = if (tamKlip) n.copy(basMs = bs, sonMs = bs + bd)
                else { val d = bs - as0; val bb = (n.basMs + d).coerceAtLeast(0); n.copy(basMs = bb, sonMs = (n.sonMs + d).coerceAtMost(bs + bd).coerceAtLeast(bb + 300)) }
            if (yeniN.basMs != n.basMs || yeniN.sonMs != n.sonMs) degisti = true
            yeniN
        }
        return if (degisti) yeni.copy(nesneler = l) else yeni
    }
    /** 4.15 KÖK NEDEN ("oynarken nesne kayıyor, yukarıda/aşağıda oluyor; durunca ayarladığım yerde"): 4.12'de kesimde klibin otomatik
     *  hareketi artık kapatılmıyordu; Varsayılan ayarlar da fotoğraflara yakınlaşmayı yeniden açıyordu. Oynarken arka plandaki fotoğraf
     *  yakınlaştıkça nesne de onunla kayıyordu. Kural: üstünde kesilmiş nesne olan fotoğraf klibi hareketsizdir — nesne oynarken, durunca
     *  ve dışa aktarmada ayarlandığı yerde durur. Yalnız elle kurulmuş yüz turu (numaralı duraklar) varsa arka plan hareket eder ve nesne
     *  ona yapışık gider. */
    private fun sabitArkaPlan(p: Proje): Proje {
        val ids = p.nesneler.filter { it.bagli && !it.takipli }.map { it.klipId }.toSet()
        if (ids.isEmpty() || p.klipler.none { it.id in ids && it.kenBurns && !it.turEtkin && !it.yolEtkin }) return p
        return p.copy(klipler = p.klipler.map { if (it.id in ids && it.kenBurns && !it.turEtkin && !it.yolEtkin) it.copy(kenBurns = false) else it })
    }
    // ---------- 4.29: nesne ↔ katman işlemleri ----------
    private fun klipBasi(p: Proje, j: Int): Long { var b = 0L; for (i in 0 until j) b += p.zKlip(i).sureMs; return b }
    private fun nesneSabitHal(p: Proje, n: Nesne): Nesne {
        if (!n.bagli) return n
        val j = p.klipler.indexOfFirst { it.id == n.klipId }; if (j < 0) return n
        val (RW, RH) = Disa.boyut(p.bicim, 1080); val kk = p.klipler[j]
        if (n.takipli) { val yerel = (konum.value - klipBasi(p, j)).coerceIn(0, p.zKlip(j).sureMs)      // 5.83: takip bırakılınca o anda göründüğü yerde kalır
            val e = NesneBag.ekranda(IzHesap.poz(n, kk.basMs + yerel), kk, RW, RH, Yuz.an(kk, RW, RH, if (kk.kenBurns) yerel.toFloat() / kk.sureMs.coerceAtLeast(1) else 0f, j))
            return n.copy(x = e.x, y = e.y, olcek = e.olcek, kx = -1f, ky = -1f, kw = 0f, iz = emptyList(), izX = 0f, izY = 0f) }
        val e = NesneBag.ekranda(n, kk, RW, RH, Yuz.an(kk, RW, RH, 0f, j))
        return n.copy(x = e.x, y = e.y, olcek = e.olcek, kw = -n.kw)
    }
    /** Ekrana sabitle: fotoğrafın hareketini izlemez, video boyunca aynı noktada durur (masadaki bardak gibi). */
    fun nesneSabitle(id: String) { val p = proje.value; nesneDegis(id) { nesneSabitHal(p, it) }; mesaj.value = "Nesne ekrana sabitlendi" }
    /** 4.32: kopya — hemen önüne (bir üst katman), aynı zaman, hafif kaydırılmış (üst üste binip kaybolmasın); kopya seçili olur. */
    fun nesneCogalt(id: String) {
        val p = proje.value; val i = p.nesneler.indexOfFirst { it.id == id }; if (i < 0) return
        val n = p.nesneler[i]
        val k = n.copy(id = yeniId(), x = n.x + 0.03f, y = n.y + 0.03f, kx = if (n.kx >= 0f) n.kx + 0.03f else n.kx, ky = if (n.ky >= 0f) n.ky + 0.03f else n.ky, izX = n.izX + 0.03f, izY = n.izY + 0.03f)
        guncelle { pp -> pp.copy(nesneler = pp.nesneler.toMutableList().also { it.add(i + 1, k) }) }
        seciliNesne.value = k.id
        mesaj.value = "Kopya eklendi (önünde)"
    }
    fun nesneGizle(id: String) { nesneDegis(id) { it.copy(gizli = !it.gizli) } }
    /** Kesildiği klibin üstüne geri: o klibin baştan sonuna, fotoğraf bağı (varsa) yeniden. */
    fun nesneKlibineGonder(id: String) {
        val p = proje.value; val n = p.nesneler.firstOrNull { it.id == id } ?: return
        val asil = n.asilKlipId.ifEmpty { n.klipId }
        val j = p.klipler.indexOfFirst { it.id == asil }
        if (j < 0) { uyari.value = "Nesnenin kesildiği klip artık yok."; return }
        val b = baslangic(j)
        nesneDegis(id) { it.copy(klipId = asil, basMs = b, sonMs = b + p.zKlip(j).sureMs, kw = kotlin.math.abs(it.kw), gizli = false) }
        mesaj.value = "Nesne klip ${j + 1}'in üstüne döndü"
    }
    /** Çizelgede taşıma / uç çekme: yeni zaman; başka klibe geçerse o klibe bağlanır (fotoğraf bağı askıya alınır, ekrandaki yerinde kalır). */
    fun nesneZaman(id: String, bas: Long, son: Long) {
        val p = proje.value; val n0 = p.nesneler.firstOrNull { it.id == id } ?: return
        val kid = klipIdAnda(bas)
        val n1 = if (kid != n0.klipId) nesneSabitHal(p, n0) else n0
        nesneDegis(id) { n1.copy(basMs = bas.coerceAtLeast(0), sonMs = son.coerceAtLeast(bas + 300), klipId = kid, asilKlipId = n0.asilKlipId.ifEmpty { n0.klipId }) }
    }

    /** 4.15: nesneyi en üste al (listede son = en üstte çizilir). */
    fun nesneOneAl(id: String) = guncelle { p -> p.nesneler.firstOrNull { it.id == id }?.let { n -> p.copy(nesneler = p.nesneler.filter { it.id != id } + n) } ?: p }
    /** 4.15: nesneyi bulunduğu klibin baştan sona süresine yay. */
    fun nesneKlipBoyunca(id: String) {
        val p = proje.value; val n = p.nesneler.firstOrNull { it.id == id } ?: return
        val kid = n.klipId.ifEmpty { klipIdAnda(n.basMs) }
        val j = p.klipler.indexOfFirst { it.id == kid }.takeIf { it >= 0 } ?: return
        val b = baslangic(j)
        nesneDegis(id) { it.copy(basMs = b, sonMs = b + p.zKlip(j).sureMs, klipId = kid) }
        mesaj.value = "Nesne klip ${j + 1} boyunca"
    }

    private fun klipSureleri(p: Proje): Map<String, Long> = p.klipler.indices.associate { j -> p.klipler[j].id to p.zKlip(j).sureMs }

    /** 4.12: eski projelerdeki nesneler bir kez bağlanır. Ekrandaki fotoğraftan kesilmiş olanlar (özgün kırpımı var, arka planı bulanık
     *  fotoğraf klibi) o fotoğrafa yapışık olur ve klibin tamamını kaplar; diğerleri başladıkları klibe zaman olarak bağlanır. */
    /** 4.65: aynı fotoğraftan aynı yerde kesilmiş (fotoğrafa yapışık) nesne mi — konum ve genişlik fotoğrafın karesinde %2 içinde. */
    private fun nesneAyniYer(n: Nesne, klipId: String, kx: Float, ky: Float, kw: Float): Boolean =
        !n.hareketli && !n.takipli && n.kw > 0f && (n.klipId == klipId || n.asilKlipId == klipId) &&
            kotlin.math.abs(n.kx - kx) < 0.02f && kotlin.math.abs(n.ky - ky) < 0.02f && kotlin.math.abs(n.kw - kw) < 0.02f

    /** 4.65: önceki sürümde tekrar dokunuşla oluşan kopya nesneler açılışta temizlenir. Her kopya grubundan en üstteki (son kesilen;
     *  ayarları genelde ona yapılmıştır) kalır. Dosyalar silinmez (geri al için). */
    private fun kopyaNesneTemizle(p: Proje): Proje {
        val l = p.nesneler
        val kalan = l.filterIndexed { i, n ->
            val k = n.klipId.ifEmpty { n.asilKlipId }
            k.isEmpty() || n.hareketli || n.takipli || n.kw <= 0f || l.subList(i + 1, l.size).none { nesneAyniYer(it, k, n.kx, n.ky, n.kw) }
        }
        if (kalan.size == l.size) return p
        Kayit.yaz("Kopya nesne katmanı temizlendi: ${l.size - kalan.size} (kalan ${kalan.size})")
        return p.copy(nesneler = kalan).also { Depo.kaydet(it) }
    }

    private fun nesneGoc(p: Proje): Proje {
        if (p.nesneler.none { it.klipId.isEmpty() } || p.klipler.isEmpty()) return p
        val bas = klipBaslari(p); val sure = klipSureleri(p)
        val (RW, RH) = Disa.boyut(p.bicim, 1080)
        val l = p.nesneler.map { n ->
            if (n.klipId.isNotEmpty()) return@map n
            val adaylar = p.klipler.indices.filter { p.klipler[it].foto && p.klipler[it].arkaBulanik > 0.01f }
            if (!n.hareketli && n.orjYol.isNotEmpty() && adaylar.isNotEmpty()) {
                val j = adaylar.minBy { kotlin.math.abs((bas[p.klipler[it].id] ?: 0L) - n.basMs) }
                val kk = p.klipler[j]; val b0 = bas[kk.id] ?: 0L
                // kesildiği andaki görünüş: hareketsiz kadraj (kesimde klibin hareketi kapatılıyordu)
                NesneBag.kaynaktan(n.copy(klipId = kk.id), kk, RW, RH, Yuz.an(kk.copy(kenBurns = false), RW, RH, 0f, j), n.x, n.y, n.olcek)
                    .copy(basMs = b0, sonMs = b0 + (sure[kk.id] ?: 5000L))
            } else {
                var t = 0L; var id = p.klipler.last().id
                for (j in p.klipler.indices) { val d = p.zKlip(j).sureMs; if (n.basMs < t + d) { id = p.klipler[j].id; break }; t += d }
                n.copy(klipId = id)
            }
        }
        return p.copy(nesneler = l)
    }

    /** ms anındaki klibin kimliği (yoksa boş). */
    fun klipIdAnda(ms: Long): String {
        val p = proje.value; var t = 0L
        p.klipler.forEachIndexed { j, k -> val d = p.zKlip(j).sureMs; if (ms < t + d) return k.id; t += d }
        return p.klipler.lastOrNull()?.id ?: ""
    }

    fun katmanKlibeBagla(id: String, bagla: Boolean) {
        val o = proje.value.katmanlar.firstOrNull { it.id == id } ?: return
        katmanDegis(id) { it.copy(klipId = if (bagla) klipIdAnda(o.basMs) else "") }
        val n = proje.value.klipler.indexOfFirst { it.id == proje.value.katmanlar.firstOrNull { k -> k.id == id }?.klipId } + 1
        mesaj.value = if (bagla) "Klip $n'e bağlandı · araya klip eklenince birlikte kayar" else "Klip bağı kaldırıldı"
    }

    fun yazilariKlibeBagla() {
        guncelle(yapi = false) { p -> p.copy(katmanlar = p.katmanlar.map { if (it.tur == "metin" && it.klipId.isEmpty()) it.copy(klipId = klipIdAnda(it.basMs)) else it }) }
        mesaj.value = "Bütün yazılar klibine bağlandı"
    }

    /** 3.76: Kırp sayfası — oynatıcı çizgisinden başı ya da sonu kes. */
    fun klipUcKes(bas: Boolean) {
        val s = secili.value; val k = proje.value.klipler.getOrNull(s) ?: return
        val st = baslangic(s); val yerel = konum.value - st
        if (yerel !in 250..(k.sureMs - 250)) { mesaj.value = "Önce çizgiyi klibin içinde kesilecek yere getir"; return }
        if (k.foto) {
            klipGuncelle(true) { it.copy(fotoSureMs = if (bas) k.fotoSureMs - yerel else yerel) }
            git(if (bas) st else st + yerel - 300)
        } else if (bas) kirp(k.basMs + yerel, k.sonMs) else kirp(k.basMs, k.basMs + yerel)
        mesaj.value = if (bas) "Baştan kesildi · geri al ile döner" else "Sondan kesildi · geri al ile döner"
    }

    /** 4.98: Katmanlar'da seçili klibi kenarından kırpar. yan: -1 sol (baş), 1 sağ (son) · dMs: tutamacın kaydığı süre (+ sağa).
     *  Video: kaynakta başı/sonu kayar (uzatma kaynağın sınırına kadar). Fotoğraf: ekranda kalma süresi değişir (0,5–60 sn). Geri al çalışır. */
    fun klipKenarKirp(yan: Int, dMs: Long) {
        val s = secili.value; val k = proje.value.klipler.getOrNull(s) ?: return
        if (k.foto) {
            val yeni = (if (yan < 0) k.fotoSureMs - dMs else k.fotoSureMs + dMs).coerceIn(500L, 60_000L)
            klipGuncelle(true) { it.copy(fotoSureMs = yeni) }
            val st = baslangic(s); git(if (yan < 0) st else st + (yeni - 1500).coerceAtLeast(0))
        } else if (yan < 0) kirp(k.basMs + dMs, k.sonMs) else kirp(k.basMs, k.sonMs + dMs)
        mesaj.value = (if (dMs < 0 == yan < 0) "Uzatıldı" else "Kısaltıldı") + " · geri al ile döner"
    }

    /** 4.16: belli bir klibi (kimliğiyle) günceller — ekrandaki klip seçili klipten farklı olabilir. */
    fun klipGuncelleId(id: String, f: (Klip) -> Klip) = guncelle { p -> p.copy(klipler = p.klipler.map { if (it.id == id) f(it) else it }) }
    fun klipGuncelle(yapi: Boolean = false, f: (Klip) -> Klip) {
        val s = secili.value
        guncelle(yapi) { p -> if (s !in p.klipler.indices) p else p.copy(klipler = p.klipler.toMutableList().also { it[s] = f(it[s]) }) }
    }

    /** 5.52: bütün fotoğrafların süresi + yeni eklenecekler. Yüz turu olan fotoğraf turunun süresinden kısalmaz (tur yarıda kesilmesin). */
    fun fotoSureTumu(ms: Long) {
        Varsayilan.fotoMsYaz(ctx, ms)
        val n = proje.value.klipler.count { it.foto }; if (n == 0) { mesaj.value = "Eklenecek fotoğraflar ${sureOndalik(ms)} görünür"; return }
        var uzun = 0
        hepsine({ k -> if (!k.foto) k else {
            val enAz = k.yuzTur?.takeIf { it.noktalar.isNotEmpty() }?.let { (YuzTur.toplamSn(it) * 1000).toLong() } ?: 0L
            if (enAz > ms) uzun++
            k.copy(fotoSureMs = maxOf(ms, enAz)) } }, yapi = true)
        mesaj.value = "$n fotoğrafa uygulandı" + if (uzun > 0) " · yüz turu olan $uzun fotoğraf turu kadar uzun kaldı" else ""
    }
    fun hepsine(f: (Klip) -> Klip, yapi: Boolean = false) = guncelle(yapi) { p -> p.copy(klipler = p.klipler.map(f)) }

    // ---------- 4.75: kadraj yolu (Düzenle › Klip › Kadraj yolu) ----------
    /** Seçili nokta (sıralı listede; -1 = yok). */
    val yolSecili = MutableStateFlow(-1)
    private fun yolDegis(i: Int, f: (Klip) -> Klip) = guncelle { p ->
        if (i !in p.klipler.indices) p else p.copy(klipler = p.klipler.toMutableList().also { it[i] = f(it[i]) })
    }
    /** Klibin başından oynatıcının olduğu ana kadar (ms; klip içinde sınırlı). */
    fun yolYerel(i: Int): Long { val p = proje.value; if (i !in p.klipler.indices) return 0L
        return (konum.value - baslangic(i)).coerceIn(0L, p.zKlip(i).sureMs) }
    /** Dokunulan yere, oynatıcının olduğu anda nokta. O anın 0,3 sn yakınında nokta varsa yeni nokta eklenmez, o nokta taşınır. */
    fun yolNoktaEkle(i: Int, x: Float, y: Float) {
        val ms = yolYerel(i)
        yolDegis(i) { k ->
            val l = k.yol.sortedBy { it.ms }
            val j = l.indexOfFirst { kotlin.math.abs(it.ms - ms) <= 300 }
            val yeni = if (j >= 0) l.toMutableList().also { it[j] = it[j].copy(x = x, y = y) } else (l + YolNoktasi(ms, x, y)).sortedBy { it.ms }
            k.copy(yol = yeni, kenBurns = true)
        }
        yolSecili.value = proje.value.klipler.getOrNull(i)?.yol?.indexOfFirst { kotlin.math.abs(it.ms - ms) <= 300 } ?: -1
        // 4.79: dokununca ekrana mesaj çıkmaz (önizlemeyi örtüyordu); nokta önizlemede turuncu seçili görünür, anı noktanın altında yazar
    }
    fun yolNoktaTasi(i: Int, j: Int, x: Float, y: Float) = yolDegis(i) { k ->
        val l = k.yol.sortedBy { it.ms }; if (j !in l.indices) k else k.copy(yol = l.toMutableList().also { it[j] = it[j].copy(x = x, y = y) }) }
    /** Noktanın anını oynatıcının olduğu ana taşır. */
    fun yolNoktaSimdi(i: Int, j: Int) {
        val ms = yolYerel(i)
        yolDegis(i) { k -> val l = k.yol.sortedBy { it.ms }; if (j !in l.indices) k else k.copy(yol = l.toMutableList().also { it[j] = it[j].copy(ms = ms) }.sortedBy { it.ms }) }
        yolSecili.value = proje.value.klipler.getOrNull(i)?.yol?.indexOfFirst { it.ms == ms } ?: -1
    }
    fun yolNoktaSil(i: Int, j: Int) {
        yolDegis(i) { k -> val l = k.yol.sortedBy { it.ms }; if (j !in l.indices) k else k.copy(yol = l.filterIndexed { n, _ -> n != j }) }
        yolSecili.value = -1; mesaj.value = "Nokta silindi · geri al ile döner"
    }
    fun yolTemizle(i: Int) { yolDegis(i) { it.copy(yol = emptyList()) }; yolSecili.value = -1; mesaj.value = "Kadraj yolu kaldırıldı · geri al ile döner" }
    fun yolHazir(i: Int, yon: String) {
        val sure = proje.value.let { p -> if (i in p.klipler.indices) p.zKlip(i).sureMs else 0L }
        yolDegis(i) { it.copy(yol = KadrajYolu.hazir(yon, sure), kenBurns = true) }
        yolSecili.value = -1
        git(baslangic(i)); mesaj.value = "Kadraj yolu hazır · oynatıp bak"
    }
    fun yolGecisDegis(i: Int, g: String) = yolDegis(i) { it.copy(yolGecis = g) }
    /** ✓✓: bu klibin yolu bütün kliplere — noktaların anları her klibin süresine oranlanır. */
    fun yolHepsine(i: Int) {
        val p0 = proje.value; val k0 = p0.klipler.getOrNull(i) ?: return
        val d0 = p0.zKlip(i).sureMs.coerceAtLeast(1)
        guncelle { p -> p.copy(klipler = p.klipler.mapIndexed { n, k ->
            if (n == i) k else {
                val d = p.zKlip(n).sureMs
                k.copy(yol = k0.yol.map { it.copy(ms = it.ms * d / d0) }, yolGecis = k0.yolGecis, kenBurns = if (k0.yol.isNotEmpty()) true else k.kenBurns)
            } }) }
        mesaj.value = if (k0.yol.isEmpty()) "Bütün kliplerin kadraj yolu kaldırıldı" else "Kadraj yolu bütün kliplere uygulandı (süreye oranlı)"
    }

    // ---------- 3.83: yüz gizleme (Düzenle › Klip › Yüz gizle) ----------
    val gizleAraniyor = MutableStateFlow(false)
    val gizleIlerleme = MutableStateFlow(0f)
    /** İncelenen an (kaynak zamanı, ms) ve seçili yüz (id; -1 = yok). */
    val gizleAnMs = MutableStateFlow(0L)
    val gizleSecili = MutableStateFlow(-1)
    private var gizleIs: Job? = null

    private fun gizleDegis(f: (YuzGizle) -> YuzGizle) = klipGuncelle { it.copy(yuzGizle = f(it.yuzGizle ?: YuzGizle())) }

    /** Sayfa açılınca: incelenecek an oynatıcının yeri (bu klipteyse). */
    fun gizleBasla() {
        val s = secili.value; val k = proje.value.klipler.getOrNull(s) ?: return
        gizleAnMs.value = if (k.foto) 0L else if (player.currentMediaItemIndex == s) (k.basMs + player.currentPosition.coerceAtLeast(0)).coerceIn(k.basMs, k.sonMs) else k.basMs
    }

    /** Klipteki yüzleri bul (videoda takip izleriyle). Önceki elle eklenenler ve seçimleri korunur. */
    fun gizleAra() {
        val s = secili.value; val k = proje.value.klipler.getOrNull(s) ?: return
        if (gizleAraniyor.value) { gizleIs?.cancel(); gizleAraniyor.value = false; mesaj.value = "Arama durduruldu"; return }
        gizleAraniyor.value = true; gizleIlerleme.value = 0f
        gizleIs = kapsam.launch {
            val l = try { if (k.foto) YuzGizleme.fotoAra(ctx, k) else YuzGizleme.videoAra(ctx, k) { gizleIlerleme.value = it } }
                catch (e: kotlinx.coroutines.CancellationException) { gizleAraniyor.value = false; return@launch }
                catch (e: Throwable) { Kayit.hata("yüz gizle", e); null }
            gizleAraniyor.value = false
            if (l == null) { mesaj.value = "Yüzler aranamadı (hata kaydında)"; return@launch }
            val i = proje.value.klipler.indexOfFirst { it.id == k.id }.takeIf { it >= 0 } ?: return@launch
            guncelle { p -> p.copy(klipler = p.klipler.toMutableList().also { kl ->
                val g = kl[i].yuzGizle ?: YuzGizle()
                val elle = g.yuzler.filter { it.elle }
                val ilk = (elle.maxOfOrNull { it.id } ?: 0)
                val yeni = l.map { it.copy(id = ilk + it.id) }
                kl[i] = kl[i].copy(yuzGizle = g.copy(yuzler = elle + yeni, secili = g.secili.filter { id -> elle.any { it.id == id } }.toSet(), arandi = true))
            }) }
            mesaj.value = if (l.isEmpty()) "Yüz bulunamadı · kaçan yüze basılı tut = elle ekle" else "${l.size} yüz bulundu · gizlenecekleri seç"
        }
    }

    fun gizleSec(id: Int) = gizleDegis { g -> g.copy(secili = if (id in g.secili) g.secili - id else g.secili + id) }
    fun gizleHepsi(ac: Boolean) = gizleDegis { g -> g.copy(secili = if (ac) g.yuzler.map { it.id }.toSet() else emptySet()) }
    fun gizleGuc(v: Float) = gizleDegis { it.copy(guc = v.coerceIn(0.05f, 1f)) }
    fun gizleOlcek(id: Int, v: Float) = gizleDegis { g -> g.copy(yuzler = g.yuzler.map { if (it.id == id) it.copy(olcek = v.coerceIn(0.6f, 2.2f)) else it }) }
    fun gizleSil(id: Int) { gizleDegis { g -> g.copy(yuzler = g.yuzler.filter { it.id != id }, secili = g.secili - id) }; gizleSecili.value = -1 }
    fun gizleTemizle() { klipGuncelle { it.copy(yuzGizle = null) }; gizleSecili.value = -1; mesaj.value = "Yüz gizleme kaldırıldı" }

    /** Kaçan yüzü elle ekle (x, y: karede 0…1, ms: kaynak zamanı). Videoda o andan itibaren takip edilir; eklenen yüz gizlenir. */
    fun gizleElleEkle(x: Float, y: Float, ms: Long) {
        val s = secili.value; val k = proje.value.klipler.getOrNull(s) ?: return
        if (gizleAraniyor.value) return
        gizleAraniyor.value = true; gizleIlerleme.value = 0f
        if (!k.foto) mesaj.value = "Yüz takip ediliyor…"
        gizleIs = kapsam.launch {
            val iz = try { YuzGizleme.elleIz(ctx, k, x, y, ms, YuzGizleme.varsayilanBoy(k.yuzGizle)) { gizleIlerleme.value = it } }
                catch (e: kotlinx.coroutines.CancellationException) { gizleAraniyor.value = false; return@launch }
            gizleAraniyor.value = false
            val i = proje.value.klipler.indexOfFirst { it.id == k.id }.takeIf { it >= 0 } ?: return@launch
            var yeniId = 0
            guncelle { p -> p.copy(klipler = p.klipler.toMutableList().also { kl ->
                val g = kl[i].yuzGizle ?: YuzGizle()
                yeniId = (g.yuzler.maxOfOrNull { it.id } ?: 0) + 1
                kl[i] = kl[i].copy(yuzGizle = g.copy(yuzler = g.yuzler + GizliYuz(yeniId, iz, elle = true), secili = g.secili + yeniId))
            }) }
            gizleSecili.value = yeniId
            mesaj.value = if (k.foto || iz.size < 2) "Yüz eklendi ve gizlendi · boyutu aşağıdan ayarla"
                else "Yüz ${String.format(java.util.Locale("tr"), "%.1f", (iz.last().ms - iz.first().ms) / 1000f)} sn takip edildi ve gizlendi"
        }
    }

    // ---------- 3.74: yüz turu (Düzenle › Klip › Yüzler) ----------
    val yuzAraniyor = MutableStateFlow(false)
    /** Seçili turdaki durak (numara − 1); -1 = yok. */
    val turSecili = MutableStateFlow(-1)
    private var turOnizleIs: Job? = null

    /** Tur değişikliği: klip gerekirse uzatılır (geçişler rahat görünsün; web Kareden Videoya kfSure ile aynı). */
    private fun turDegis(mesajYaz: Boolean = true, f: (YuzTuru) -> YuzTuru) {
        val s = secili.value
        val k0 = proje.value.klipler.getOrNull(s)?.takeIf { it.foto } ?: return
        val eski = k0.yuzTur ?: yeniTur()
        val t = f(eski)
        val gerek = (kotlin.math.ceil(YuzTur.toplamSn(t) * 10.0) * 100).toLong()
        // 4.07 kök neden ("5 durakta 30 sn"): klip yalnız uzatılıyordu, hiç kısalmıyordu; tur klip süresine yayıldığı için durak azalınca
        // her durak uzuyordu. Artık tur planının süresi değişince (durak sayısı, bekleme, geçiş) klip tam o süreye ayarlanır (kısalır da).
        val planDegisti = t.noktalar.isNotEmpty() && kotlin.math.abs(YuzTur.toplamSn(t) - YuzTur.toplamSn(eski)) > 0.05f
        val uzat = t.noktalar.isNotEmpty() && (k0.fotoSureMs + 50 < gerek || (planDegisti && k0.fotoSureMs != gerek))
        klipGuncelle(yapi = uzat) { it.copy(yuzTur = t, kenBurns = if (t.noktalar.isNotEmpty()) true else it.kenBurns, fotoSureMs = if (uzat) gerek else it.fotoSureMs) }
        if (uzat && mesajYaz && gerek > k0.fotoSureMs) mesaj.value = "Geçişler rahat görünsün diye fotoğraf " + String.format(java.util.Locale("tr"), "%.1f", gerek / 1000f) + " sn'ye uzatıldı"
    }

    /** Fotoğraftaki yüzleri bul; tur boşsa hepsini soldan sağa numaralı durak yap. */
    fun turYuzleriBul(ekle: Boolean = true) {
        val s = secili.value
        val k = proje.value.klipler.getOrNull(s)?.takeIf { it.foto } ?: return
        if (yuzAraniyor.value) return
        yuzAraniyor.value = true
        kapsam.launch {
            val l = try { YuzTur.yuzleriBul(k.uri) } catch (e: Throwable) { Kayit.hata("yüz turu", e); emptyList() }
            yuzAraniyor.value = false
            if (proje.value.klipler.getOrNull(s)?.id != k.id || secili.value != s) return@launch
            val (scC, hh, H) = turOlcek(k)
            val bos = k.yuzTur?.noktalar.isNullOrEmpty()
            turDegis { t -> t.copy(bulunan = l, arandi = true,
                noktalar = if (ekle && bos) l.map { it.copy(z = YuzTur.yuzYakinlik(it.yb, hh, scC, H)) } else t.noktalar) }
            mesaj.value = when {
                l.isEmpty() -> "Yüz bulunamadı · yaklaşılacak yerlere dokun"
                ekle && bos -> "${l.size} yüz bulundu ve numaralandı · numaraya dokun = seç"
                else -> "${l.size} yüz bulundu · halkaya dokun = durak ekle"
            }
            if (ekle && bos && l.isNotEmpty()) turSecili.value = 0
            if (l.isNotEmpty()) turSiluetHazirla(k.id)
        }
    }

    /** 3.87: silüet ışığı için kişilerin dış hattı (bulunan yüzler ve duraklar). Bir kez aranır; durağın bulunan yüzle eşleşeni alınır. */
    private var siluetIs: Job? = null
    fun turSiluetHazirla(klipId: String) {
        if (siluetIs?.isActive == true || !Siluet.kullanilabilir()) return
        val k = proje.value.klipler.firstOrNull { it.id == klipId }?.takeIf { it.foto } ?: return
        val t = k.yuzTur ?: return
        if (Siluet.arandi(t) || t.vurguTur !in Siluet.TURLER || !t.vurgu) return
        val hedef = (t.bulunan + t.noktalar).filter { it.yb > 0f && it.siluet.isEmpty() }
        if (hedef.isEmpty()) return
        siluetIs = kapsam.launch { siluetIsle(klipId) }
    }
    /** 5.03: Parlak silüet efekti — efekti seçili fotoğraf kliplerinde ana kişinin hattı (bir kez aranır; sırayla). */
    private var parlakIs: Job? = null
    val parlakAraniyor = MutableStateFlow(false)
    fun parlakHazirla() {
        if (parlakIs?.isActive == true || !Siluet.kullanilabilir()) return
        if (proje.value.klipler.none { it.foto && it.efekt == "parlak" && !(it.parlakArandi && it.parlakSurum >= Siluet.SURUM) }) return
        parlakIs = kapsam.launch {
            parlakAraniyor.value = true
            try {
                while (true) {
                    val k = proje.value.klipler.firstOrNull { it.foto && it.efekt == "parlak" && !(it.parlakArandi && it.parlakSurum >= Siluet.SURUM) } ?: break
                    val hat = try { Siluet.anaKisi(k.uri) } catch (e: Throwable) { Kayit.hata("parlak silüet", e); emptyList() }
                    klipGuncelleId(k.id) { it.copy(parlakHat = hat, parlakArandi = true, parlakSurum = Siluet.SURUM) }
                    if (hat.isEmpty()) mesaj.value = "Parlak silüet: fotoğrafta kişi bulunamadı"
                }
            } finally { parlakAraniyor.value = false }
        }
    }

    /** 4.05: silüet hesabı (askıya alınabilir; toplu işlemde sırayla çağrılır). */
    private suspend fun siluetIsle(klipId: String) {
        val k = proje.value.klipler.firstOrNull { it.id == klipId }?.takeIf { it.foto } ?: return
        val t = k.yuzTur ?: return
        if (Siluet.arandi(t) || t.vurguTur !in Siluet.TURLER || !t.vurgu || !Siluet.kullanilabilir()) return
        val hedef = (t.bulunan + t.noktalar).filter { it.yb > 0f && it.siluet.isEmpty() }
        if (hedef.isEmpty()) return
        run {
            val l = try { Siluet.hesapla(k.uri, hedef) } catch (e: Throwable) { Kayit.hata("silüet", e); hedef.map { emptyList() } }
            fun eslesen(n: OdakNoktasi): List<Float>? = hedef.indices.filter { l[it].isNotEmpty() }
                .minByOrNull { kotlin.math.hypot(hedef[it].x - n.x, hedef[it].y - n.y) }
                ?.takeIf { kotlin.math.hypot(hedef[it].x - n.x, hedef[it].y - n.y) < n.yb.coerceAtLeast(0.02f) * 0.8f }?.let { l[it] }
            val i = proje.value.klipler.indexOfFirst { it.id == klipId }.takeIf { it >= 0 } ?: return
            guncelle { p -> p.copy(klipler = p.klipler.toMutableList().also { kl ->
                val tt = kl[i].yuzTur ?: return@also
                kl[i] = kl[i].copy(yuzTur = tt.copy(siluetArandi = true, siluetSurum = Siluet.SURUM,
                    bulunan = tt.bulunan.map { n -> if (n.siluet.isEmpty() && n.yb > 0f) eslesen(n)?.let { n.copy(siluet = it) } ?: n else n },
                    noktalar = tt.noktalar.map { n -> if (n.siluet.isEmpty() && n.yb > 0f) eslesen(n)?.let { n.copy(siluet = it) } ?: n else n }))
            }) }
        }
    }

    // ---------- 4.05: yüzler — bütün fotoğraflara uygula (✓✓) ve otomatik yüz bulma ----------
    /** Toplu işlem sürerken ilerleme (0…1); null = yok. */
    val turTopluIlerleme = MutableStateFlow<Float?>(null)
    private var turTopluIs: Job? = null
    /** Şablon: seçili fotoğrafın yüz ayarları; yoksa ayarlanmış ilk fotoğrafınki; o da yoksa varsayılan. */
    private fun turSablon(): YuzTuru = proje.value.klipler.getOrNull(secili.value)?.takeIf { it.foto }?.yuzTur
        ?: proje.value.klipler.firstOrNull { it.foto && it.yuzTur?.arandi == true }?.yuzTur ?: yeniTur()
    /** 5.12: yeni yüz turu — Hazır ayarlar'da "Parlak silüet" açıksa ışık Parlak silüet (Google Fotoğraflar), kapalıysa Silüet ışığı. */
    private fun yeniTur() = YuzTuru(vurgu = true, vurguTur = if ("parlak" in Varsayilan.secili(ctx)) "parlak" else "siluet")
    /** Duraklar ve bulunan yüzler hedefte kalır; yalnız ayarlar (bekleme, geçiş, yaklaşma, ışık/çizgi, isim, baş/son, kavis) kopyalanır. */
    private fun turAyarKopya(a: YuzTuru, h: YuzTuru) = h.copy(bekleSn = a.bekleSn, gecis = a.gecis, yaklas = a.yaklas, bastaTumu = a.bastaTumu,
        sondaTumu = a.sondaTumu, kavis = a.kavis, vurgu = a.vurgu, isim = a.isim, isimDurak = a.isimDurak, vurguTur = a.vurguTur,
        siluetArandi = if (a.vurguTur != h.vurguTur || a.vurgu != h.vurgu) false else h.siluetArandi)

    /** ✓✓: bu klibin yüz ayarları bütün fotoğraflara; durağı olmayan fotoğraflarda yüzler bulunup numaralanır. */
    fun turHepsine() = turTopluIsle(turSablon(), bosOlanlar = true, sessiz = false)

    /** "Yüzleri otomatik bul": açıkken bütün fotoğraflarda (sonradan eklenenler dahil) yüzler kendiliğinden bulunur ve tur kurulur. */
    fun turOtomatik(ac: Boolean) {
        guncelle { p -> p.copy(yuzOto = ac) }
        if (ac) turTopluIsle(turSablon(), bosOlanlar = false, sessiz = false)
    }
    /** Yeni klip eklenince (otomatik açıksa): hiç aranmamış fotoğraflar. */
    fun turOtomatikYeni() { if (proje.value.yuzOto) turTopluIsle(turSablon(), bosOlanlar = false, sessiz = true) }

    private fun turTopluIsle(src: YuzTuru, bosOlanlar: Boolean, sessiz: Boolean) {
        if (turTopluIs?.isActive == true) return
        turTopluIs = kapsam.launch {
            // 1) ayarlar: turu olan bütün fotoğraflara (yalnız ✓✓)
            if (bosOlanlar) guncelle { p -> p.copy(klipler = p.klipler.map { k -> val t = k.yuzTur
                if (k.foto && t != null) k.copy(yuzTur = turAyarKopya(src, t)) else k }) }
            // 2) yüz bulma: durağı olmayan fotoğraflar (otomatikte yalnız hiç aranmamış olanlar)
            val hedef = proje.value.klipler.filter { k -> k.foto && k.yuzTur?.noktalar.isNullOrEmpty() && (bosOlanlar || k.yuzTur?.arandi != true) }
            var klipSay = 0; var yuzSay = 0
            for ((n, k) in hedef.withIndex()) {
                turTopluIlerleme.value = n.toFloat() / hedef.size.coerceAtLeast(1)
                val onceki = k.yuzTur?.takeIf { it.arandi }?.bulunan
                val l = onceki ?: try { YuzTur.yuzleriBul(k.uri) } catch (e: Throwable) { Kayit.hata("yüz turu toplu", e); emptyList() }
                val i = proje.value.klipler.indexOfFirst { it.id == k.id }.takeIf { it >= 0 } ?: continue
                val k0 = proje.value.klipler[i]
                val (scC, hh, H) = turOlcek(k0)
                val baz = k0.yuzTur ?: yeniTur()
                val t = turAyarKopya(src, baz).copy(bulunan = l, arandi = true,
                    noktalar = if (baz.noktalar.isEmpty()) l.map { it.copy(z = YuzTur.yuzYakinlik(it.yb, hh, scC, H)) } else baz.noktalar)
                val gerek = (kotlin.math.ceil(YuzTur.toplamSn(t) * 10.0) * 100).toLong()
                val uzat = t.noktalar.isNotEmpty() && k0.fotoSureMs + 50 < gerek
                guncelle(uzat) { p -> p.copy(klipler = p.klipler.map { if (it.id != k0.id) it else it.copy(yuzTur = t,
                    kenBurns = if (t.noktalar.isNotEmpty()) true else it.kenBurns, fotoSureMs = if (uzat) gerek else it.fotoSureMs) }) }
                if (t.noktalar.isNotEmpty()) { klipSay++; yuzSay += t.noktalar.size }
            }
            turTopluIlerleme.value = null
            if (!sessiz || klipSay > 0) mesaj.value = when {
                bosOlanlar && hedef.isEmpty() -> "Yüz ayarları bütün fotoğraflara uygulandı"
                klipSay == 0 -> if (bosOlanlar) "Ayarlar uygulandı · diğer fotoğraflarda yüz bulunamadı" else "Yüz bulunamadı"
                else -> (if (bosOlanlar) "Ayarlar uygulandı · " else "") + "$klipSay fotoğrafta $yuzSay yüz bulundu, yaklaşma kuruldu"
            }
            // 3) silüet ışığı (sırayla, arka planda)
            for (k in proje.value.klipler) if (k.foto && k.yuzTur?.noktalar?.isNotEmpty() == true) try { siluetIsle(k.id) } catch (e: Throwable) { Kayit.hata("silüet toplu", e) }
        }
    }

    /** (kadrajı dolduran ölçek, fotoğraf yüksekliği, çıkış yüksekliği) — 1080 referansında. */
    private fun turOlcek(k: Klip): Triple<Float, Float, Int> {
        val (W, H) = Disa.boyut(proje.value.bicim, 1080)
        val g = (if (k.gen > 0) k.gen else W).toFloat(); val h = (if (k.yuk > 0) k.yuk else H).toFloat()
        return Triple(kotlin.math.max(W / g, H / h), h, H)
    }

    /** Dokunulan yer (fotoğrafta 0…1): bulunan bir yüzün üstündeyse ona yapışır. */
    fun turNoktaEkle(x: Float, y: Float) {
        val k = proje.value.klipler.getOrNull(secili.value)?.takeIf { it.foto } ?: return
        val (scC, hh, H) = turOlcek(k)
        val oran = k.gen.toFloat() / k.yuk.coerceAtLeast(1)
        val yuz = k.yuzTur?.bulunan?.minByOrNull { kotlin.math.hypot((it.x - x) * oran, it.y - y) }
            ?.takeIf { kotlin.math.hypot((it.x - x) * oran, it.y - y) < it.yb * 0.75f }
        val n = yuz?.let { it.copy(z = YuzTur.yuzYakinlik(it.yb, hh, scC, H)) } ?: OdakNoktasi(x, y, 1.8f)
        turDegis { t -> t.copy(noktalar = t.noktalar + n) }
        turSecili.value = (k.yuzTur?.noktalar?.size ?: 0)
    }

    fun turNoktaTasi(i: Int, x: Float, y: Float) = turDegis(false) { t ->
        t.copy(noktalar = t.noktalar.mapIndexed { j, n -> if (j == i) n.copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f)) else n }) }

    fun turYakinlik(i: Int, z: Float, hepsi: Boolean = false) = turDegis(false) { t ->
        t.copy(noktalar = t.noktalar.mapIndexed { j, n -> if (hepsi || j == i) n.copy(z = z.coerceIn(1f, 6f)) else n }) }

    /** 3.76: bütün yüz duraklarına hazır yakınlık (hedef: başın kadraj yüksekliğindeki payı). Elle noktalar değişmez. */
    fun turYuzOdak(hedef: Float) {
        val k = proje.value.klipler.getOrNull(secili.value) ?: return
        val (scC, hh, H) = turOlcek(k)
        turDegis(false) { t -> t.copy(noktalar = t.noktalar.map { n -> if (n.yb > 0f) n.copy(z = YuzTur.yuzYakinlik(n.yb, hh, scC, H, hedef)) else n }) }
    }

    fun turIsim(i: Int, ad: String) = turDegis(false) { t -> t.copy(noktalar = t.noktalar.mapIndexed { j, n -> if (j == i) n.copy(ad = ad) else n }) }

    /** Sırayı değiştir: yon −1 = öne, +1 = sona doğru. */
    fun turSira(i: Int, yon: Int) {
        val l = proje.value.klipler.getOrNull(secili.value)?.yuzTur?.noktalar ?: return
        val h = i + yon; if (i !in l.indices || h !in l.indices) return
        turDegis(false) { t -> t.copy(noktalar = t.noktalar.toMutableList().also { Collections.swap(it, i, h) }) }
        turSecili.value = h
    }

    /** Sürükle-bırak sıralama: i. durağı h. sıraya taşı. */
    fun turSiraTasi(i: Int, h: Int) {
        val l = proje.value.klipler.getOrNull(secili.value)?.yuzTur?.noktalar ?: return
        if (i !in l.indices || h !in l.indices || i == h) return
        turDegis(false) { t -> t.copy(noktalar = t.noktalar.toMutableList().also { m -> val o = m.removeAt(i); m.add(h, o) }) }
        turSecili.value = h
    }

    fun turNoktaSil(i: Int) {
        turDegis(false) { t -> t.copy(noktalar = t.noktalar.filterIndexed { j, _ -> j != i }) }
        turSecili.value = -1
    }

    // ---------- 4.06: gruplu duraklar · seçerek yanaşma · yakınlaşmayı kapat ----------
    /** Yüzleri soldan sağa n'erli gruplara ayırır; her grup tek durak (grubun ortası, grup kadraja sığacak yakınlık). n = 1: her yüz ayrı durak. */
    /** 4.27: otomatik gruplama (Ahmet'in kuralı): 1–3 kişi tek durak · 4 → 2+2 · 5 → 3+2 · 6 → 3+3 · 7 → 3+4 · 8 → 3+3+2 · sonrası üçer,
     *  artan 1 kişi son gruba katılır, artan 2 kişi ayrı durak olur. */
    private fun otoGruplar(n: Int): List<Int> = when {
        n <= 3 -> listOf(n); n == 4 -> listOf(2, 2)
        else -> { val l = MutableList(n / 3) { 3 }; when (n % 3) { 1 -> l[l.lastIndex] = 4; 2 -> l += 2 }; l }
    }
    /** 4.27: hepsi = ekranda olmayan bütün fotoğraflara da (yüzleri bulunmuş olanlara) uygular. n = 0: otomatik. */
    fun turGruplaHepsi(n: Int) {
        val s0 = secili.value
        val l = proje.value.klipler.indices.filter { j -> proje.value.klipler[j].let { it.foto && (it.yuzTur?.bulunan?.size ?: 0) + (it.yuzTur?.noktalar?.count { n -> n.yb > 0f } ?: 0) > 0 } }
        l.forEach { j -> secili.value = j; turGrupla(n) }
        secili.value = s0
        mesaj.value = "${l.size} fotoğrafa uygulandı"
    }
    fun turGrupla(n: Int) {
        val k = proje.value.klipler.getOrNull(secili.value)?.takeIf { it.foto } ?: return
        // 4.27: önceki gruplamada noktalar grup durağına dönüştüğü için yüzler her zaman bulunanlardan (yoksa tekil yüz duraklarından) alınır
        val yuzler = (k.yuzTur?.bulunan?.takeIf { it.isNotEmpty() } ?: k.yuzTur?.noktalar?.filter { it.yb > 0f && it.grup <= 1 }).orEmpty().sortedBy { it.x }
        if (yuzler.isEmpty()) { mesaj.value = "Önce yüzleri bul"; return }
        val (scC, hh, H) = turOlcek(k)
        val (W, _) = Disa.boyut(proje.value.bicim, 1080)
        val g = (if (k.gen > 0) k.gen else W).toFloat()
        val parcalar = if (n <= 0) { var i = 0; otoGruplar(yuzler.size).map { b -> yuzler.subList(i, i + b).also { i += b } } } else yuzler.chunked(n)
        val duraklar = parcalar.map { grup ->
            // 4.39: durakta bekleme kişi sayısına göre (Ayarlar › Yüz turu: varsayılan 1→2 · 2→2 · 3→3 · 4→4 · 5+→5 sn)
            val bek = Duzen.yuzBekleSn(grup.size)
            if (grup.size == 1) { val f = grup[0]; f.copy(z = YuzTur.yuzYakinlik(f.yb, hh, scC, H), bekle = bek) }
            else {
                val ort = grup.maxOf { it.yb }
                // yatay: grubun iki ucundaki yüzler (+ yarım baş payı) kadraja sığsın; dikey: en büyük baş kadrajın ~%30'u
                val gen = (grup.maxOf { it.x } - grup.minOf { it.x }) + ort * (hh / g) * 1.6f
                val zYatay = W / (g * scC * gen.coerceAtLeast(0.05f))
                val zDikey = YuzTur.yuzYakinlik(ort, hh, scC, H, 0.30f)
                // 4.27 KÖK NEDEN ("grupta yine tek tek yaklaşıyor"): grup durağında da tur sonunda ek yaklaşma (yaklaş) uygulanıyor ve sığdırma payı darken
                // uçtaki yüzler kadraj dışına düşüyordu. Artık grup durağı %15 pay ile sığar ve ek yaklaşma yapılmaz (grup = kişi sayısı).
                OdakNoktasi(grup.map { it.x }.average().toFloat(), grup.map { it.y }.average().toFloat(),
                    (minOf(zYatay, zDikey) * 0.85f).coerceIn(1f, 6f).let { Math.round(it * 10f) / 10f }, ort, bekle = bek, grup = grup.size)
            }
        }
        turDegis { t -> t.copy(noktalar = duraklar, siluetArandi = false) }
        turSecim.value = null; turSecili.value = -1
        mesaj.value = if (n == 1) "${duraklar.size} yüz tek tek durak oldu" else "${yuzler.size} yüz ${if (n <= 0) "otomatik" else "${n}'erli"} gruplandı · ${duraklar.size} durak"
    }

    /** Seçerek yanaşma: null = kapalı; açıkken numaralara dokunmak seçer. */
    val turSecim = MutableStateFlow<Set<Int>?>(null)
    fun turSecimDegis(j: Int) { turSecim.value = turSecim.value?.let { if (j in it) it - j else it + j } }
    /** Yalnız seçilen duraklar kalır (sıra korunur). Geri al ile geri gelir. */
    fun turSecilenleriTut() {
        val sec = turSecim.value ?: return
        if (sec.isEmpty()) { mesaj.value = "Önce yanaşılacak numaralara dokun"; return }
        turDegis { t -> t.copy(noktalar = t.noktalar.filterIndexed { j, _ -> j in sec }) }
        turSecim.value = null; turSecili.value = -1
        mesaj.value = "Yalnız ${sec.sorted().joinToString(", ") { "${it + 1}" }} numaralara yanaşılacak · geri al ile eski hâli"
    }

    /** Bu fotoğrafta yakınlaşmayı tamamen kapat: duraklar silinir, yaklaşma hareketi (Ken Burns) kapanır; fotoğraf sabit görünür. */
    fun turKapat() {
        klipGuncelle { it.copy(yuzTur = (it.yuzTur ?: YuzTuru()).copy(noktalar = emptyList(), arandi = true), kenBurns = false) }
        turSecim.value = null; turSecili.value = -1
        mesaj.value = "Bu fotoğrafta yakınlaşma kapatıldı · geri al ile geri gelir"
    }

    fun turAyar(f: (YuzTuru) -> YuzTuru) = turDegis(true, f)

    fun turTemizle() { turDegis(false) { t -> t.copy(noktalar = emptyList()) }; turSecili.value = -1; mesaj.value = "Duraklar temizlendi · geri al ile geri gelir" }

    /** Yalnız bu klibi baştan oynat, klip bitince dur. */
    fun turOnizle() {
        val s = secili.value
        val k = proje.value.klipler.getOrNull(s) ?: return
        if (oynuyor.value) oynatDurdur()
        val bas = baslangic(s); val son = bas + proje.value.zKlip(s).sureMs
        git(bas); oynatDurdur()
        turOnizleIs?.cancel()
        turOnizleIs = kapsam.launch {
            delay(300)
            while (isActive && oynuyor.value && konum.value < son - 80) delay(40)
            if (oynuyor.value && secili.value == s) oynatDurdur()
            if (proje.value.klipler.getOrNull(s)?.id == k.id) git(son - 120)
        }
    }

    fun kirp(bas: Long, son: Long) {
        val s = secili.value
        val k = proje.value.klipler.getOrNull(s) ?: return
        val yeniBas = bas.coerceIn(0, (k.kaynakSureMs - 200).coerceAtLeast(0))
        val yeniSon = son.coerceIn(yeniBas + 200, k.kaynakSureMs.coerceAtLeast(yeniBas + 200))
        val basDegisti = yeniBas != k.basMs
        klipGuncelle(true) { it.copy(basMs = yeniBas, sonMs = yeniSon) }
        val st = baslangic(s)
        git(if (basDegisti) st else st + (yeniSon - yeniBas - 1500).coerceAtLeast(0))
    }

    fun tasi(yon: Int) {
        val s = secili.value; val h = s + yon; val n = proje.value.klipler.size
        if (s !in 0 until n || h !in 0 until n) return
        guncelle(true) { p -> p.copy(klipler = p.klipler.toMutableList().also { Collections.swap(it, s, h) }) }
        sec(h)
    }

    /** 4.74: klipleri çekim tarihine göre sırala — "eski" eskiden yeniye · "yeni" yeniden eskiye · "rastgele". Tarihi bilinmeyen klip
     *  (eski projede eklenmiş, tarihi kaydedilmemiş) için videoda dosyadan/galeriden yeniden okunur ve kaydedilir; fotoğrafta özgün dosya
     *  uygulamada olmadığından okunamaz → tarihsizler kendi aralarındaki sırayla sona gelir. Geçiş ve klibe bağlı katmanlar klibiyle gider;
     *  seçili klip seçili kalır; geri al ile önceki sıra döner. */
    val siralaniyor = MutableStateFlow(false)
    fun kliplerSirala(tur: String) {
        val p0 = proje.value
        if (p0.klipler.size < 2 || siralaniyor.value) return
        siralaniyor.value = true
        kapsam.launch {
            try {
                val tarih: Map<String, Long> = if (tur == "rastgele") emptyMap() else withContext(Dispatchers.IO) {
                    p0.klipler.associate { k ->
                        k.id to (k.tarihMs.takeIf { it > 0 } ?: if (k.foto) 0L else {
                            val kaynak = Uri.parse(k.donKaynak.ifEmpty { k.asilUri.ifEmpty { k.uri } })
                            Tarih.video(ctx, kaynak).takeIf { it > 0 } ?: Tarih.galeri(ctx, kaynak)
                        })
                    }
                }
                val ids = p0.klipler.map { it.id }
                val yeniSira: List<String> = when (tur) {
                    "rastgele" -> { var l = ids.shuffled(); var d = 0; while (l == ids && d++ < 8) l = ids.shuffled(); l }
                    else -> {
                        val (bilinen, bilinmeyen) = ids.partition { (tarih[it] ?: 0L) > 0 }
                        val s = bilinen.sortedBy { tarih[it] }   // eşit tarihlerde mevcut sıra korunur (kararlı sıralama)
                        (if (tur == "yeni") s.reversed() else s) + bilinmeyen
                    }
                }
                val secId = proje.value.klipler.getOrNull(secili.value)?.id
                var degisti = false
                guncelle(true) { p ->
                    val harita = p.klipler.associateBy { it.id }
                    val sirali = yeniSira.mapNotNull { harita[it] } + p.klipler.filter { it.id !in yeniSira }   // bu arada eklenen klip sona
                    val sonuc = sirali.map { k -> tarih[k.id]?.takeIf { it > 0 && k.tarihMs <= 0 }?.let { k.copy(tarihMs = it) } ?: k }
                    degisti = sonuc.map { it.id } != p.klipler.map { it.id }
                    p.copy(klipler = sonuc)
                }
                secId?.let { id -> proje.value.klipler.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { sec(it) } }
                val tarihsiz = if (tur == "rastgele") 0 else p0.klipler.count { (tarih[it.id] ?: 0L) <= 0 }
                mesaj.value = when {
                    tur == "rastgele" -> "Klipler rastgele sıralandı · geri al ile döner"
                    !degisti && tarihsiz == 0 -> "Klipler zaten bu sırada"
                    else -> (if (tur == "eski") "Eskiden yeniye sıralandı" else "Yeniden eskiye sıralandı") +
                        (if (tarihsiz > 0) " · $tarihsiz klibin tarihi yok, sona kondu" else "") + " · geri al ile döner"
                }
            } catch (e: Exception) {
                Kayit.hata("klip sıralama", e); uyari.value = "Sıralanamadı: ${e.message ?: e.javaClass.simpleName}"
            } finally { siralaniyor.value = false }
        }
    }

    /** Parmakla sürükleyerek taşıma (3.25): from sıradaki klip to sırasına. */
    fun klipTasi(from: Int, to: Int) {
        val n = proje.value.klipler.size
        if (from !in 0 until n || to !in 0 until n || from == to) return
        guncelle(true) { p -> p.copy(klipler = p.klipler.toMutableList().also { val k = it.removeAt(from); it.add(to, k) }) }
        sec(to)
    }

    /** Klibin üstündeki makas: çizgi seçili klibin içindeyse oradan, değilse klibin ortasından böler. */
    fun klipBolSecili() {
        val s = secili.value; val p = proje.value
        if (s !in p.klipler.indices) return
        val st = baslangic(s); val d = p.zKlip(s).sureMs
        if (konum.value !in (st + 300)..(st + d - 300)) git(st + d / 2)
        klipBol()
    }

    /** Klibin üstündeki ses simgesi: sesi kapat/aç. */
    fun sesAcKapat() = klipGuncelle(true) { it.copy(sessiz = !it.sessiz) }

    fun klipCogalt() {
        val s = secili.value
        if (s !in proje.value.klipler.indices) return
        guncelle(true) { p -> p.copy(klipler = p.klipler.toMutableList().also { it.add(s + 1, it[s].copy(id = yeniId())) }) }
        sec(s + 1)
    }

    /** Oynatıcının üstündeki klibi o andan ikiye böler. */
    fun klipBol() {
        val p = proje.value
        if (p.klipler.isEmpty()) return
        val t = konum.value
        var i = 0; var bas = 0L
        while (i < p.klipler.size && bas + p.zKlip(i).sureMs <= t) { bas += p.zKlip(i).sureMs; i++ }
        if (i >= p.klipler.size) { mesaj.value = "Bölmek için çizgiyi bir klibin üstüne getir"; return }
        val k = AnaHesap.sabitle(p.klipler[i]); val ofs = t - bas
        if (ofs < 300 || ofs > k.sureMs - 300) { mesaj.value = "Bölmek için çizgiyi klibin ortasına doğru getir"; return }
        val (a, b) = if (k.foto) k.copy(fotoSureMs = ofs) to AnaHesap.kaydir(KlipEk.fotoBol(k, ofs), ofs).copy(id = yeniId(), fotoSureMs = k.fotoSureMs - ofs)
            else k.copy(sonMs = k.basMs + ofs, takip = k.takip?.copy(solSure = 0)) to k.copy(id = yeniId(), basMs = k.basMs + ofs)      // 5.84: solma yalnız son parçada
        // 5.83: takip resmi iki parçada da noktasını izlemeye devam eder (izin zamanı kaynağın zamanıdır)
        guncelle(true) { pp -> pp.copy(klipler = pp.klipler.toMutableList().apply { set(i, a); add(i + 1, b) }, nesneler = pp.nesneler.flatMap { n ->
            if (!n.takipli || n.klipId != k.id || n.sonMs <= t) listOf(n) else if (n.basMs >= t) listOf(n.copy(klipId = b.id))
            else listOf(n.copy(sonMs = t, cikis = "yok", solSure = 0), n.copy(id = yeniId(), klipId = b.id, basMs = t, giris = "yok")) }) }
        secili.value = i + 1
        git(t)
        mesaj.value = "Klip bölündü"
    }

    fun klipSil() {
        val s = secili.value
        if (s !in proje.value.klipler.indices) return
        guncelle(true) { p -> p.copy(klipler = p.klipler.toMutableList().also { it.removeAt(s) }) }
        val n = proje.value.klipler.size
        if (n > 0) sec(s.coerceAtMost(n - 1)) else secili.value = 0
    }

    fun adDegistir(ad: String) = guncelle { it.copy(ad = ad.ifBlank { "Video" }) }
    fun bicim(b: String) = guncelle { it.copy(bicim = b) }

    // ---------- içe aktarma ----------
    /** 3.81: meşgul penceresinde "Vazgeç" (verilirse). */
    val mesgulIptal = MutableStateFlow<(() -> Unit)?>(null)
    private var albumIs: Job? = null

    /** 3.81: Google Fotoğraflar paylaşılan albüm bağlantısından fotoğrafları indirip projeye ekler (AlbumIndir). */
    fun albumAl(link: String) = albumAl(listOf(link))
    /** 3.96: birden fazla albüm — sırayla indirilir, hepsi albüm sırasıyla tek seferde eklenir; biri alınamazsa diğerleri devam eder. */
    fun albumAl(linkler: List<String>) {
        if (albumIs?.isActive == true || linkler.isEmpty()) return
        albumIs = kapsam.launch {
            val l = ArrayList<Uri>(); val notlar = ArrayList<String>(); var iptal = false
            try {
                mesgulIptal.value = { albumIs?.cancel() }
                for ((j, link) in linkler.withIndex()) {
                    val ön = if (linkler.size > 1) "Albüm ${j + 1}/${linkler.size} · " else ""
                    mesgul.value = ön + "Google Fotoğraflar albümü açılıyor…"
                    val r = runCatching { AlbumIndir.indir(ctx, link) { i, n -> mesgul.value = ön + "alınıyor $i / $n…" } }
                    r.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it; Kayit.hata("albüm ${j + 1}", it); notlar += "Albüm ${j + 1}: alınamadı" }
                    r.getOrNull()?.let { (u, h) -> l += u.filter { it !in l }; if (u.isEmpty()) notlar += "Albüm ${j + 1}: ${h ?: "boş"}" else h?.let { notlar += "Albüm ${j + 1}: $it" } }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { iptal = true }
            finally { mesgulIptal.value = null; mesgul.value = null }
            if (iptal) { mesaj.value = "Albüm alma durduruldu"; if (l.isEmpty()) return@launch }
            if (l.isEmpty()) { uyari.value = notlar.joinToString("\n").ifEmpty { "Albümden bir şey alınamadı." }; return@launch }
            if (notlar.isNotEmpty()) uyari.value = "${l.size} dosya alındı.\n" + notlar.joinToString("\n")
            ekle(l)
        }
    }

    /** 5.72: ZIP'lerdeki fotoğraf ve videoları sırayla hazırlar. "Vazgeç" o ana kadar alınanları bırakır. Dönen: durduruldu mu. */
    private suspend fun zipEkle(zipler: List<Pair<Uri, String>>, yeni: ArrayList<Klip>, sorunlar: ArrayList<String>): Boolean {
        var dur = false
        mesgulIptal.value = { dur = true; mesgul.value = "Durduruluyor…" }
        try {
            for ((j, z) in zipler.withIndex()) {
                if (dur) break
                val (u, ad) = z; val on = if (zipler.size > 1) "ZIP ${j + 1}/${zipler.size} · " else ""
                mesgul.value = on + "açılıyor…"
                val acik = withContext(Dispatchers.IO) { runCatching { ZipAlbum.ac(ctx, u) } }
                    .onFailure { Kayit.hata("zip aç $ad", it); sorunlar += "$ad: ${it.message ?: "açılamadı"}" }.getOrNull() ?: continue
                try {
                    val l = acik.oku.ogeler
                    Kayit.yaz("ZIP albümü: $ad · ${l.count { it.tur == "foto" }} fotoğraf, ${l.count { it.tur == "video" }} video, atlanan ${acik.oku.atlanan}")
                    if (l.isEmpty()) { sorunlar += "$ad: içinde fotoğraf ya da video yok"; continue }
                    val yer = withContext(Dispatchers.IO) { runCatching { ZipAlbum.yer(ctx, ZipAlbum.gereken(l)) }.exceptionOrNull() }
                    if (yer != null) { sorunlar += "$ad: ${yer.message}"; continue }
                    for ((n, o) in l.withIndex()) {
                        if (dur) break
                        mesgul.value = on + "Ekleniyor ${n + 1}/${l.size}…"
                        withContext(Dispatchers.IO) { runCatching {
                            val f = ZipAlbum.cikar(ctx, acik, o)
                            var tut = false
                            try { val r = klipHazirla(Uri.fromFile(f)); tut = r.first != null && o.tur == "video"; r.first?.copy(ad = o.kisaAd) to r.second } finally { if (!tut) f.delete() }
                        } }.onSuccess { (k, sorun) -> if (k != null) yeni += k; if (sorun != null) { sorunlar += sorun; Kayit.yaz("ZIP: $sorun") } }
                            .onFailure { e -> Kayit.hata("zip öğesi ${o.kisaAd}", e); sorunlar += "${o.kisaAd}: ${e.message ?: e.javaClass.simpleName}" }
                    }
                } finally { withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { acik.close(); ZipAlbum.temizle(ctx) } }
            }
        } finally { mesgulIptal.value = null }
        return dur
    }

    /** sona = true: projenin sonuna (4.72: galeriden paylaşılanı "projeye ekle"); false: seçili (aktif) klibin arkasına. */
    fun ekle(uriler: List<Uri>, sona: Boolean = false) {
        if (uriler.isEmpty()) return
        kapsam.launch {
            val yeni = ArrayList<Klip>(); val sorunlar = ArrayList<String>()
            // 5.72: ZIP albümü (Flickr vb.) — içindekiler ZIP'teki sırayla, seçilen dosyanın yerine girer
            val zipler = withContext(Dispatchers.IO) { uriler.filter { ZipAlbum.mi(ctx, it) }.map { it to Medya.adBoyut(ctx, it).first }.sortedWith(compareBy(ZipOku.DOGAL) { it.second }) }
            val zipSet = zipler.map { it.first }.toSet()
            for ((n, u) in uriler.filter { it !in zipSet }.withIndex()) {
                mesgul.value = "Ekleniyor ${n + 1}/${uriler.size - zipSet.size}…"
                val sonuc = withContext(Dispatchers.IO) { runCatching { klipHazirla(u) } }
                sonuc.onSuccess { (k, sorun) -> if (k != null) yeni += k; if (sorun != null) sorunlar += sorun }
                    .onFailure { e -> Kayit.hata("ekle", e); sorunlar += "${u.lastPathSegment}: ${e.message ?: e.javaClass.simpleName}" }
            }
            val durduruldu = if (zipler.isNotEmpty()) zipEkle(zipler, yeni, sorunlar) else false
            mesgul.value = null
            val vs = if (proje.value.bos) emptySet() else Varsayilan.secili(ctx)
            if (!proje.value.bos) for (i in yeni.indices) {     // varsayılan ayarlar seçilen her klibe hemen uygulanır
                var kk = yeni[i]
                if ("kadraj" in vs) kk = kk.copy(doldur = true)
                if (kk.foto) kk = kk.copy(kenBurns = true, fotoSureMs = Varsayilan.fotoMs(ctx), yuzOdak = "yuz" in vs)
                yeni[i] = kk
            } else if (proje.value.doldurHep) for (i in yeni.indices) yeni[i] = yeni[i].copy(doldur = true)   // 5.80: Reels
            val ilkEkleme = proje.value.klipler.isEmpty()
            if (yeni.isNotEmpty()) {
                // biçim kendiliğinden değişmez: proje YouTube 16:9 açılır, dikey klipler Doldur ile kareyi doldurur
                val s = if (proje.value.klipler.isEmpty()) 0 else if (sona) proje.value.klipler.size else (secili.value + 1).coerceAtMost(proje.value.klipler.size)
                guncelle(true) { p -> p.copy(klipler = p.klipler.toMutableList().also { it.addAll(s, yeni) }) }
                kaydetSimdi(false)
                sec(s)
                mesaj.value = if (durduruldu) "Durduruldu · ${yeni.size} klip eklendi" else "${yeni.size} klip eklendi"
                if (ilkEkleme && proje.value.reels) reelsIlk()
                if (ilkEkleme && !proje.value.bos) varsayilanUygula()   // ilk seçimde giriş, abone ol, kapanış ve YouTube 16:9 da gelir
                else if (!proje.value.bos && proje.value.muzik?.ad?.startsWith("Hazır müzik") == true) hazirMuzikYenile()   // video uzadı: müzik de uzasın
            }
            if (sorunlar.isNotEmpty()) uyari.value = "Eklenemeyenler:\n\n" + sorunlar.take(12).joinToString("\n\n") + if (sorunlar.size > 12) "\n\n… ve ${sorunlar.size - 12} dosya daha (hata kaydında)" else ""
        }
    }

    private fun klipHazirla(u0: Uri): Pair<Klip?, String?> {
        val cr = ctx.contentResolver
        val tip = (if (u0.scheme == ContentResolver.SCHEME_CONTENT) cr.getType(u0) else null) ?: ""
        val (ad, boy) = Medya.adBoyut(ctx, u0)
        val kucuk = ad.lowercase()
        val foto = tip.startsWith("image/") || (tip.isEmpty() && listOf(".jpg", ".jpeg", ".png", ".webp", ".heic", ".heif", ".gif", ".bmp").any { kucuk.endsWith(it) })
        if (foto) {
            val r = Medya.fotoHazirla(ctx, u0) ?: return null to "$ad: fotoğraf açılamadı (desteklenmeyen biçim)."
            Kayit.yaz("Fotoğraf eklendi: $ad ${Medya.mb(boy)} → ${r.second}x${r.third}")
            val fu = Uri.fromFile(r.first).toString()
            val od = Yuz.bul(fu)   // akıllı kadraj: yüz ya da ana nesne
            Kayit.yaz("Odak: $ad yüz=${od?.yuz} nesne=(${od?.nx}, ${od?.ny})")
            return odakla(Klip(tur = "foto", uri = fu, ad = ad, gen = r.second, yuk = r.third, boyutBayt = boy, tarihMs = Tarih.foto(ctx, u0).takeIf { it > 0 } ?: Tarih.galeri(ctx, u0)), od) to null
        }
        var u = u0
        val kalici = try { cr.takePersistableUriPermission(u0, Intent.FLAG_GRANT_READ_URI_PERMISSION); true } catch (e: Exception) { false }
        if (!kalici && u0.scheme == ContentResolver.SCHEME_CONTENT) {
            u = try { Medya.kopyala(ctx, u0, ad, boy) } catch (e: Exception) { return null to "$ad: kopyalanamadı — ${e.message}" }
                ?: return null to "$ad: dosya okunamadı."
            Kayit.yaz("Kalıcı izin yok, uygulamaya kopyalandı: $ad")
        }
        val b = Medya.incele(ctx, u)
        Kayit.yaz("Video eklendi: $ad ${Medya.mb(boy)} ${b.gen}x${b.yuk} ${b.kodek} hdr=${b.hdr} ses=${b.sesVar} ${b.sureMs} ms sorun=${b.sorun}")
        if (b.sorun != null) return null to "$ad: ${b.sorun}"
        val vk = Klip(tur = "video", uri = u.toString(), ad = ad, kaynakSureMs = b.sureMs, basMs = 0, sonMs = b.sureMs,
            gen = b.gen, yuk = b.yuk, boyutBayt = boy, kodek = b.kodek, hdr = b.hdr, sesVar = b.sesVar, kareHizi = b.kareHizi, tarihMs = Tarih.video(ctx, u).takeIf { it > 0 } ?: Tarih.galeri(ctx, u0))
        return odakla(vk, Yuz.videoBul(ctx, u, b.sureMs * 2 / 5, b.gen, b.yuk)) to null
    }

    private fun odakla(k: Klip, od: Yuz.Odak?): Klip = k.copy(yuzX = od?.yuz?.first ?: -1f, yuzY = od?.yuz?.second ?: -1f, yuzB = od?.yuz?.third ?: 0f,
        odakX = od?.nx ?: -1f, odakY = od?.ny ?: -1f, yuzBakildi = true)

    private fun odakBul(k: Klip): Yuz.Odak? = if (k.foto) Yuz.bul(k.uri)
        else Yuz.videoBul(ctx, Uri.parse(k.uri), k.basMs + (k.sonMs - k.basMs) * 2 / 5, k.gen, k.yuk)

    // ---------- müzik ----------
    fun muzikSec(u: Uri) {
        kapsam.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    try { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                    val ad = Medya.adBoyut(ctx, u).first
                    // 5.27 (Instagram gibi): müzik videonun başından çalar; şarkının hangi kısmı açılan ekranda seçilir. Başka ana taşımak: çizelgede sürükle.
                    Muzik(uri = u.toString(), ad = ad, sureMs = Medya.retrieverSure(ctx, u), ses = proje.value.muzik?.ses ?: 0.5f)
                }
            }
            r.onSuccess { m -> guncelle { it.copy(muzik = m) }; muzikKur(); muzikHizala(); seciliKatman.value = null; seciliSes.value = "muzik"
                muzikHizli.value = true }   // 5.27: tek ekran — kısmı seç, Bitti
                .onFailure { uyari.value = "Müzik eklenemedi: ${it.message}" }
        }
    }

    /** 3.61: yerleşik müzik (uygulamada üretilir, telifsiz). Video süresi kadar (+3 sn); klasik olmayanlar döngüye uygun. */
    val muzikUretiliyor = MutableStateFlow(false)
    fun hazirMuzik(anahtar: String) {
        if (muzikUretiliyor.value) return
        kapsam.launch { hazirMuzikUret(anahtar, bildir = true) }
    }
    /** 4.83: üretimin kendisi (bekletilebilir). Aynı tür yeniden üretilince (video uzadı) kullanıcının ses / tekrarla / oto kıs /
     *  yumuşak giriş-çıkış ayarları korunur — önceden yeni Muzik varsayılanlarla kuruluyor, ayarlar sıfırlanıyordu. */
    private suspend fun hazirMuzikUret(anahtar: String, bildir: Boolean): Boolean {
        muzikUretiliyor.value = true
        val t = MuzikSentez.tur(anahtar)
        val sn = (proje.value.toplamMs / 1000 + 3).toInt()
        // 4.84 KÖK NEDEN ("klasik piyano 5. dakikadan sonra kesiliyor"): üretim en çok ENFAZLA_SN (300 sn) — klasik türler döngüsüz olduğundan
        // 5 dakikadan uzun videoda müziğin bittiği yerden sona kadar sessizlik. Artık video daha uzunsa müzik tekrara alınır.
        val uzun = sn > MuzikSentez.ENFAZLA_SN
        val r = withContext(Dispatchers.Default) { runCatching { MuzikSentez.dosya(ctx, anahtar, sn) } }
        muzikUretiliyor.value = false
        r.onSuccess { f ->
            val ad = "Hazır müzik · ${t.ad}"; val u = Uri.fromFile(f); val sure = Medya.retrieverSure(ctx, u); val eski = proje.value.muzik
            val m = if (eski != null && eski.ad == ad) eski.copy(uri = u.toString(), sureMs = sure, dongu = eski.dongu || uzun)
                else Muzik(uri = u.toString(), ad = ad, ses = eski?.ses ?: 0.5f, dongu = !t.klasik || uzun, sureMs = sure)
            if (uzun && t.klasik && bildir) mesaj.value = "Video 5 dakikadan uzun: ${t.ad} tekrarlanacak"
            guncelle { it.copy(muzik = m) }; muzikKur(); muzikHizala()
            if (bildir) mesaj.value = "Müzik: ${t.ad}"
            Kayit.yaz("Hazır müzik üretildi: ${t.ad}, ${sure} ms (video ${proje.value.toplamMs} ms)")
        }.onFailure { Kayit.hata("müzik üret", it); uyari.value = "Müzik üretilemedi: ${it.message}" }
        return r.isSuccess
    }
    /** 4.83: hazır müzik videodan kısaysa türünün anahtarı (değilse null). */
    private fun hazirMuzikKisaAnahtar(): String? {
        val p = proje.value; val m = p.muzik ?: return null
        if (p.bos || m.sureMs <= 0) return null
        val t = MuzikSentez.TURLER.firstOrNull { m.ad == "Hazır müzik · ${it.ad}" } ?: return null
        if (m.sureMs < p.toplamMs + 1000 && m.sureMs >= MuzikSentez.ENFAZLA_SN * 1000L - 1500) {
            // en uzun üretim zaten var: yeniden üretmek uzatmaz → tekrara al (sessiz kalmasın; sonsuz yeniden üretim de olmasın)
            if (!m.dongu) guncelle { it.copy(muzik = it.muzik?.copy(dongu = true)) }
            return null
        }
        return if (m.sureMs < p.toplamMs + 1000) t.anahtar else null
    }
    /** 3.61: hazır müzik video uzayınca yeniden üretilir (aynı tür). */
    private fun hazirMuzikYenile() { hazirMuzikKisaAnahtar()?.let { hazirMuzik(it) } }
    /** 4.83 KÖK NEDEN ("6 dakikalık videonun sonlarına doğru müzik kesildi"): hazır müzik eklendiği andaki video süresi + 3 sn uzunlukta
     *  üretiliyor, yeniden üretim YALNIZ klip eklenince tetikleniyordu. Fotoğraf süresi, giriş / abone / kapanış kartı, özet, geçiş, hız
     *  değişince video uzuyor, müzik eski uzunlukta kalıyordu; klasik türler döngüsüz olduğundan müziğin bittiği yerden sona kadar sessizlik.
     *  Artık: (1) video süresi NEDEN değişirse değişsin (1,5 sn sakinleşince) hazır müzik kısa kalmışsa arka planda yeniden üretilir;
     *  (2) dışa aktarmadan hemen önce son denetim — kısaysa önce üretilir, kayıt sonra başlar. */
    suspend fun disaOncesiMuzik() {
        while (muzikUretiliyor.value) delay(100)
        val a = hazirMuzikKisaAnahtar() ?: return
        mesaj.value = "Müzik video süresine uzatılıyor…"
        hazirMuzikUret(a, bildir = false)
    }
    private fun muzikSureIzle() {
        kapsam.launch {
            var son = -1L
            proje.collectLatest { p ->
                if (p.toplamMs == son) return@collectLatest
                son = p.toplamMs
                delay(1500)
                if (!muzikUretiliyor.value) hazirMuzikKisaAnahtar()?.let { a -> kapsam.launch { hazirMuzikUret(a, bildir = false) } }
            }
        }
    }

    /** 3.61: konuya göre (ML Kit görüntü etiketleme) müzik türü seçip ekler. */
    fun otomatikMuzik() {
        if (muzikUretiliyor.value) return
        kapsam.launch {
            muzikUretiliyor.value = true
            val tur = runCatching { MuzikSecici.konudanTur(ctx, proje.value) }.getOrDefault("huzur")
            muzikUretiliyor.value = false
            hazirMuzik(tur)
        }
    }

    /** 5.24: çizelgede müzik çubuğu — yan 0: taşı (videoda başlama anı) · −1: sol uçtan kes (şarkının başı) · 1: sağ uçtan kısalt/uzat. */
    fun muzikUcDegis(yan: Int, d: Long) {
        val p = proje.value; val m = p.muzik ?: return; val T = p.toplamMs
        val yeni = when (yan) {
            0 -> { val v = (m.videoBasMs + d).coerceIn(0, (T - 500).coerceAtLeast(0)); val f = v - m.videoBasMs
                m.copy(videoBasMs = v, sonMs = if (m.sonMs >= 0) (m.sonMs + f).coerceAtMost(T) else -1) }
            -1 -> { val f = d.coerceAtLeast(-minOf(m.kaynakBasMs, m.videoBasMs)).coerceAtMost((muzikBitis(m, T) - m.videoBasMs - 500).coerceAtLeast(0))
                m.copy(kaynakBasMs = m.kaynakBasMs + f, videoBasMs = m.videoBasMs + f) }
            else -> { val tavan = if (m.dongu || m.sureMs <= 0) T else minOf(T, m.videoBasMs + m.sureMs - m.kaynakBasMs)
                val s = (muzikBitis(m, T) + d).coerceIn(m.videoBasMs + 500, tavan); m.copy(sonMs = if (s >= tavan) -1 else s) }
        }
        if (yeni == m) return
        muzikDegis { yeni }
        mesaj.value = when (yan) { 0 -> "Müzik ${sureYaz(yeni.videoBasMs)} anında başlar"; -1 -> "Şarkı ${sureYaz(yeni.kaynakBasMs)}'dan çalar"; else -> "Müzik ${sureYaz(muzikBitis(yeni, T))} anında biter" }
    }

    /** 5.25 (Ahmet: "katmanlarda müziğin üzerindeyken Böl çıksın"): müziği oynatıcının olduğu yerden ikiye böler. Ana müzik orada
     *  biter; kalan kısım aynı şarkının devamı olarak ses katmanı olur (taşınır, uçtan kesilir, açılma/kısılma tutamaçları var). */
    fun muzikBol() {
        val p = proje.value; val m = p.muzik ?: return; val T = p.toplamMs; val t = konum.value
        val son = muzikBitis(m, T)
        if (t <= m.videoBasMs + 300 || t >= son - 300) { mesaj.value = "Bölmek için oynatıcıyı müziğin içine getir"; return }
        val d = m.sureMs
        var kb = m.kaynakBasMs + (t - m.videoBasMs)
        if (m.dongu && d > 0 && kb >= d) kb = (kb - d) % d
        val bitis = if (d > 0) minOf(son, t + (d - kb)) else son   // katman tekrar etmez: şarkı biterse orada biter
        guncelle { pp -> pp.copy(muzik = m.copy(sonMs = t, cikisMs = 0)) }
        katmanEkleOge(KatmanOge(tur = "ses", ad = (m.ad.ifBlank { "Müzik" } + " · 2").take(30), yol = m.uri, anim = "yok",
            basMs = t, sonMs = bitis, kaynakBasMs = kb, kaynakSureMs = d, ses = m.ses, otoKis = m.otoKis, sesCikisMs = m.cikisMs))
        seciliSes.value = null
        mesaj.value = "Müzik ${sureYaz(t)} anında bölündü · ikinci parça ses katmanı oldu"
    }

    /** 5.32: ses katmanı oynatıcının olduğu yerden `sure` içinde kısılıp biter (sonu = şimdi + sure, kısılma = sure). */
    fun katmanBuradanKis(id: String, sure: Long) {
        val o = proje.value.katmanlar.firstOrNull { it.id == id } ?: return; val t = konum.value
        if (t <= o.basMs || t >= o.sonMs - 200) { mesaj.value = "Oynatıcıyı sesin içine getir, oradan kısılsın"; return }
        val son = minOf(o.sonMs, t + sure)
        katmanDegis(id) { it.copy(sonMs = son, sesCikisMs = (son - t).coerceAtMost(son - it.basMs - 200)) }
        mesaj.value = "Ses ${sureYaz(t)}'dan ${sure / 1000} sn'de kısılıp biter"
    }
    /** 5.32: müzik oynatıcının olduğu yerden `sure` içinde kısılıp biter. */
    fun muzikBuradanKis(sure: Long) {
        val m = proje.value.muzik ?: return; val t = konum.value; val T = proje.value.toplamMs
        if (t <= m.videoBasMs || t >= muzikBitis(m, T) - 200) { mesaj.value = "Oynatıcıyı müziğin içine getir, oradan kısılsın"; return }
        val son = minOf(muzikBitis(m, T), t + sure)
        muzikDegis { it.copy(sonMs = son, cikisMs = son - t) }
        mesaj.value = "Müzik ${sureYaz(t)}'dan ${sure / 1000} sn'de kısılıp biter"
    }

    fun muzikDegis(f: (Muzik) -> Muzik) {
        guncelle { p -> p.copy(muzik = p.muzik?.let(f)) }
        proje.value.muzik?.let {
            muzikPl.volume = muzikSesi(it)
            muzikPl.repeatMode = if (it.dongu) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }
        muzikHizala()   // 5.23: bölüm / başlama anı değişince eski önizleme yolunda müzik yeni yerden
    }

    fun muzikKaldir() { guncelle { it.copy(muzik = null) }; muzikPl.stop(); muzikPl.clearMediaItems() }

    // ---------- logo ----------
    /** Telefondan bir ya da birkaç logo: kütüphaneye eklenir (şeffaf PNG korunur), sonuncusu projeye uygulanır. */
    fun logoSec(u: Uri) = logolarYukle(listOf(u))
    fun logolarYukle(l: List<Uri>) {
        if (l.isEmpty()) return
        kapsam.launch {
            mesgul.value = "Logo ekleniyor…"
            var son: LogoKaydi? = null; var hata = 0
            for (u in l) {
                val k = withContext(Dispatchers.IO) {
                    runCatching {
                        val f = Medya.fotoHazirla(ctx, u, 2048, png = true, dizinAd = "logolar")?.first ?: error("açılamadı")   // 3.73: logo yazıları net kalsın (PNG, 2048 piksele kadar özgün)
                        LogoKutup.ekle(f, Medya.adBoyut(ctx, u).first)
                    }.onFailure { Kayit.hata("logo ekle", it) }.getOrNull()
                }
                if (k == null) hata++ else son = k
            }
            mesgul.value = null
            son?.let { logoUygula(it) }
            if (hata > 0) uyari.value = "$hata logo açılamadı (desteklenmeyen biçim)."
        }
    }

    fun logoUygula(k: LogoKaydi) {
        kapsam.launch {
            val f = withContext(Dispatchers.IO) { runCatching { LogoKutup.projeKopyasi(k) }.getOrNull() }
            if (f == null) { uyari.value = "Logo dosyası bulunamadı."; return@launch }
            guncelle { p -> p.copy(logo = (p.logo ?: Varsayilan.logoAyar(ctx, Logo(yol = ""))).copy(yol = f.path, kutupId = k.id)) }   // 4.34: boşsa son ayarlarla
            Varsayilan.sonLogoYaz(ctx, k.id)
            mesaj.value = "Logo: ${k.ad}"
        }
    }

    fun logoDegis(f: (Logo) -> Logo) { guncelle { p -> p.copy(logo = p.logo?.let(f)) }; proje.value.logo?.let { Varsayilan.logoAyarYaz(ctx, it) } }   // 4.34: son ayar hatırlanır
    fun logoKaldir() = guncelle { it.copy(logo = null) }

    // ---------- çok katmanlı düzenleme ----------
    val seciliKatman = MutableStateFlow<String?>(null)
    /** 4.68: çizelgede seçili ses: seslendirme kaydının id'si ya da "muzik" — araç sırası (Sil, Sessiz…) buna uygulanır. */
    val seciliSes = MutableStateFlow<String?>(null)
    private val katmanPl = HashMap<String, ExoPlayer>()

    fun katmanDegis(id: String, f: (KatmanOge) -> KatmanOge) =
        guncelle { p -> p.copy(katmanlar = p.katmanlar.map { if (it.id == id) katmanTemiz(runCatching { f(it) }.getOrDefault(it), p.toplamMs) else it }) }

    /** Hızlı yazı düzenleme penceresi açılacak katman (3.44) · katmanSayfasi artınca editör Katman bölümünü açar. */
    val katmanDuzenle = MutableStateFlow<String?>(null)
    /** 3.48: ses düzeyi penceresi — "muzik" ya da ses katmanının kimliği */
    val sesPenceresi = MutableStateFlow<String?>(null)
    val katmanSayfasi = MutableStateFlow(0)
    /** 3.61: Renk bölümünde seçili ayar (alt menü satırı ile Renk sayfası ortak). */
    val renkSekme = MutableStateFlow("hazir")
    /** 3.53: Hazır paketler › Boş proje — editör ekranı ayarlar (yeni boş projeyi açar). */
    var bosProjeAc: (String) -> Unit = {}
    /** 3.78: başka bir projeyi aç (editör yeni projeye geçer). */
    var projeAc: (String) -> Unit = {}

    /** 3.78: Yüzler › Ayrı video — seçilen kişilerden (duraklardan) yeni bir taslak: yalnız bu fotoğraf, seçilen biçimde (Reels 9:16, yatay, kare).
     *  Yüz yakınlıkları yeni biçime çevrilir (baş kadrajda aynı payı kaplar); isim kutusu, öne çıkarma, müzik, logo, geçiş ve renk korunur;
     *  giriş, abone, kapanış ve diğer kliplere ait yazılar alınmaz. Bu proje değişmez. Açılınca dışa aktarma ekranı gelir. */
    fun turAyriVideo(secilen: List<Int>, bicim: String) {
        val p = proje.value; val k = p.klipler.getOrNull(secili.value)?.takeIf { it.foto } ?: return
        val t = k.yuzTur ?: return
        val sec = secilen.filter { it in t.noktalar.indices }.distinct().sorted()
        if (sec.isEmpty()) { mesaj.value = "En az bir kişi seç"; return }
        val (W0, H0) = Disa.boyut(p.bicim, 1080); val (W1, H1) = Disa.boyut(bicim, 1080)
        val g = (if (k.gen > 0) k.gen else W0).toFloat(); val h = (if (k.yuk > 0) k.yuk else H0).toFloat()
        val sc0 = kotlin.math.max(W0 / g, H0 / h); val sc1 = kotlin.math.max(W1 / g, H1 / h)
        val nok = sec.map { t.noktalar[it] }.map { n ->
            if (n.yb > 0f) { val pay = n.z * n.yb * h * sc0 / H0; n.copy(z = (pay / kotlin.math.max(0.01f, n.yb * h * sc1 / H1)).coerceIn(1f, 6f)) } else n }
        val t2 = t.copy(noktalar = nok)
        val sure = (kotlin.math.ceil(YuzTur.toplamSn(t2) * 10.0) * 100).toLong().coerceAtLeast(1500)
        val k2 = k.copy(id = yeniId(), yuzTur = t2, fotoSureMs = sure, kenBurns = true, gecis = null)
        val simdi = System.currentTimeMillis()
        val tur = when (bicim) { "9:16" -> "Reels"; "1:1" -> "Kare"; else -> "Yatay" }
        val y = p.copy(id = yeniId(), ad = p.ad + " · " + (if (sec.size == t.noktalar.size) "Yüzler" else "${sec.size} kişi") + " · " + tur,
            olusturma = simdi, guncelleme = simdi, bicim = bicim, bos = true, arsiv = false, klipler = listOf(k2),
            sesler = emptyList(), katmanlar = emptyList(), altyazilar = emptyList(), nesneler = emptyList(), kapak = Kapak(),
            giris = p.giris.copy(acik = false), hatirlatici = p.hatirlatici.copy(acik = false), kapanis = p.kapanis.copy(acik = false))
        kaydetSimdi(false)
        Depo.kaydet(y)
        Kayit.yaz("Ayrı video taslağı: ${y.ad} · ${sec.size} durak · $bicim · ${sure / 1000} sn")
        Depo.acilincaDisa = y.id
        projeAc(y.id)
    }

    /** InShot tarzı uç seçimi (3.44): klipSon | videoSon | klipBas | videoBas. Klip sonu zaten seçiliyse bir sonraki klibin sonuna uzar. */
    /** 5.36: uç menüsü hedefi (ms) — katmanUc ile aynı mantık: zaten klip sınırındaysa bir önceki/sonraki klibe geçer. */
    fun ucHedef(tur: String, bas: Long, son: Long): Long {
        val p = proje.value; val T = p.toplamMs.coerceAtLeast(500)
        fun sinir(ms: Long): Pair<Long, Long> {
            var b = 0L
            for (i in p.klipler.indices) { val d = p.zKlip(i).sureMs; if (ms < b + d) return b to b + d; b += d }
            return b to T
        }
        return when (tur) {
            "klipSon" -> { var b = sinir(bas).second; if (b <= son + 50 && b < T) b = sinir(b).second; b }
            "videoSon" -> T
            "klipBas" -> { var a = sinir(bas).first; if (a >= bas - 50 && a > 0) a = sinir(a - 1).first; a }
            else -> 0L
        }
    }
    /** 5.36: müziğin sarı ucu → klip/video başı-sonu. Baş: şarkının öncesi yetmezse müzik oraya kaydırılır. */
    fun muzikUca(tur: String) {
        val p = proje.value; val m = p.muzik ?: return; val T = p.toplamMs
        val hedef = ucHedef(tur, m.videoBasMs, muzikBitis(m, T))
        if (tur.endsWith("Son")) muzikUcDegis(1, hedef - muzikBitis(m, T))
        else { val d = hedef - m.videoBasMs; muzikUcDegis(if (d < 0 && m.kaynakBasMs < -d) 0 else -1, d) }
    }
    /** 5.36: seslendirmenin sarı ucu → klip/video başı-sonu. */
    fun sesUca(id: String, tur: String) {
        val s = proje.value.sesler.firstOrNull { it.id == id } ?: return
        val hedef = ucHedef(tur, s.basMs, s.basMs + s.sureMs)
        if (tur.endsWith("Son")) sesUcDegis(id, 1, hedef - (s.basMs + s.sureMs))
        else { val d = hedef - s.basMs; sesUcDegis(id, if (d < 0 && s.kesMs < -d) 0 else -1, d) }
    }
    // ---------- 5.68: çizelgedeki BÜTÜN çubuklarda aynı kural — uçtan sürükle, uca basınca Klip başı / Klip sonu / Video başı / Video sonu ----------
    private fun yanOf(t: String) = if (t.endsWith("Son")) 1 else -1
    /** Klibin sarı ucuna basınca. Klip başı/sonu: kesilen kısmı geri getirir · Video başı/sonu: klibi videonun başına/sonuna taşır. */
    fun klipUca(i: Int, t: String) {
        val l = proje.value.klipler; val k = l.getOrNull(i) ?: return
        when (t) {
            "videoBas", "videoSon" -> { val h = if (t == "videoBas") 0 else l.lastIndex
                if (i == h) mesaj.value = if (h == 0 && t == "videoBas") "Klip zaten videonun başında" else "Klip zaten videonun sonunda"
                else { klipTasi(i, h); mesaj.value = "Klip ${i + 1} videonun ${if (t == "videoBas") "başına" else "sonuna"} taşındı · geri al ile döner" } }
            else -> { val yan = yanOf(t)
                if (k.foto) { mesaj.value = "Fotoğrafın süresi uçtan sürükleyerek değişir"; return }
                val d = if (yan < 0) UcYer.klipKaynakBas(l, i) - k.basMs else UcYer.klipKaynakSon(l, i) - k.sonMs
                if (kotlin.math.abs(d) < 40) mesaj.value = if (yan < 0) "Klibin başında kesilmiş bölüm yok" else "Klibin sonunda kesilmiş bölüm yok"
                else { secili.value = i; klipKenarKirp(yan, d); mesaj.value = "Kesilen ${if (yan < 0) "baş" else "son"} geri geldi · geri al ile döner" } }
        }
    }
    fun nesneUca(id: String, t: String) {
        val p = proje.value; val n = p.nesneler.firstOrNull { it.id == id } ?: return
        val (b, s) = UcYer.uc(n.basMs, n.sonMs, yanOf(t), ucHedef(t, n.basMs, n.sonMs), 0, p.toplamMs); nesneZaman(id, b, s)
    }
    fun altyaziUca(id: String, t: String) {
        val a = proje.value.altyazilar.firstOrNull { it.id == id } ?: return
        val h = ucHedef(t, a.basMs, a.sonMs); altyaziUc(id, yanOf(t), h)
        val y = proje.value.altyazilar.firstOrNull { it.id == id } ?: return
        if (kotlin.math.abs((if (yanOf(t) < 0) y.basMs else y.sonMs) - h) > 50) mesaj.value = "Yandaki altyazıya dayandı"
    }

    /** Klibin içindeki yazı (tur: arkada | takip). yan: -1 başı · 0 taşı · 1 sonu; d: ms. Yazı kendi klibinin dışına çıkamaz. */
    fun klipEkZaman(id: String, tur: String, yan: Int, d: Long) {
        val p = proje.value; val i = p.klipler.indexOfFirst { it.id == id }; val k = p.klipler.getOrNull(i) ?: return
        if (kotlin.math.abs(d) < 30) return
        val zk = p.zKlip(i); val (b, s) = KlipEk.aralik(k, zk, tur) ?: return
        if (tur == "arkada" && k.arkada?.metin.isNullOrBlank()) { mesaj.value = "Arka plan bütün klip boyunca kalır"; return }
        val lo = KlipEk.lo(k); val hi = KlipEk.hi(k, zk); val tam = UcYer.tamMi(b, s, lo, hi)
        val (nb, ns) = if (yan == 0) UcYer.tasi(b, s, d, lo, hi) else UcYer.uc(b, s, yan, (if (yan < 0) b else s) + d, lo, hi)
        klipGuncelleId(id) { KlipEk.yaz(it, zk, tur, if (nb != b) nb else null, if (ns != s) ns else null) }
        mesaj.value = when {
            yan == 0 && tam -> if (d > 0) "Yazı klibin tamamındaydı · başı kısaldı" else "Yazı klibin tamamındaydı · sonu kısaldı"
            kotlin.math.abs((if (yan < 0) nb - b else ns - s) - d) > 100 -> "Yazı kendi klibinin içinde kalır"
            else -> mesaj.value
        }
        if (tur == "arkada" || KlipEk.etrafMi(tur)) arkaKapsamBak(id)
    }
    fun klipEkUca(id: String, tur: String, t: String) {
        val p = proje.value; val i = p.klipler.indexOfFirst { it.id == id }; val k = p.klipler.getOrNull(i) ?: return
        val zk = p.zKlip(i); val (b, s) = KlipEk.aralik(k, zk, tur) ?: return
        val d = if (yanOf(t) < 0) KlipEk.lo(k) - b else KlipEk.hi(k, zk) - s
        if (kotlin.math.abs(d) < 30) mesaj.value = if (d <= 0 && yanOf(t) < 0) "Yazı zaten klibin başından başlıyor" else "Yazı zaten klibin sonuna kadar" else klipEkZaman(id, tur, yanOf(t), d)
        if (t == "videoBas" && i > 0 || t == "videoSon" && i < p.klipler.lastIndex) mesaj.value = "Yazı kendi klibine bağlı · klibin ${if (t == "videoBas") "başına" else "sonuna"} alındı"
    }
    /** Yazı taranmamış bir yere geldiyse haber verir (Tara düğmesi araç sırasında çıkar). */
    private fun arkaKapsamBak(id: String) { kapsam.launch {
        val yol = proje.value.klipler.firstOrNull { it.id == id }?.arkada?.maske ?: return@launch; if (yol.isEmpty()) return@launch
        val m = withContext(Dispatchers.IO) { ArkaMaske.al(yol) }
        val k = proje.value.klipler.firstOrNull { it.id == id } ?: return@launch; val a = k.arkada ?: return@launch
        if (a.maske == yol && Arka.eksik(a, k, m)) mesaj.value = "Yazının yeni yeri henüz taranmadı · üstteki Tara'ya dokun"
    } }

    /** Hazır öğeler (giriş başlığı, özet, abone, logo, kapanış, açılış efekti). yan: -1 başı · 0 taşı · 1 sonu; d: ms. */
    fun hazirZaman(anahtar: String, yan: Int, d: Long) {
        val p = proje.value; val T = p.toplamMs; if (p.klipler.isEmpty() || kotlin.math.abs(d) < 30) return
        fun yeni(r: Pair<Long, Long>, enAz: Long) = if (yan == 0) UcYer.tasi(r.first, r.second, d, 0, T) else UcYer.uc(r.first, r.second, yan, (if (yan < 0) r.first else r.second) + d, 0, T, enAz)
        when (anahtar) {
            "giris" -> { val r = Zaman.girisAralik(p); val (b, s) = yeni(r, 1000); girisDegis { it.copy(basMs = if (b != r.first) b else it.basMs, sureMs = if (yan == 0 && s - b == r.second - r.first) it.sureMs else s - b) } }
            "ozet" -> { val r = GirisEfekt.ozetAralik(p) ?: return; val (b, s) = yeni(r, 1500); ozetDegis { it.copy(basMs = if (b != r.first) b else it.basMs, sureMs = if (yan == 0 && s - b == r.second - r.first) it.sureMs else s - b) } }
            // kartın canlandırması (belirme, dokunma, "Abone olundu") en az 2,5 sn ister
            "abone" -> { val (b, s) = yeni(Zaman.hatirlaticiAralik(p), 2500); hatirlaticiDegis { it.copy(anOran = (b.toDouble() / p.klipMs.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f), sureMs = s - b) } }
            "logo" -> { val l = p.logo ?: return; val (b, s) = yeni(l.basMs.coerceIn(0, T) to (if (l.sonMs < 0) T else l.sonMs.coerceAtMost(T)), UcYer.EN_AZ)
                logoDegis { it.copy(basMs = if (b < 20) 0 else b, sonMs = if (s > T - 20) -1 else s) } }
            "kapanis" -> if (yan == 0) mesaj.value = "Kapanış hep videonun sonunda durur · süresi uçlarından değişir"
                else kapanisDegis { it.copy(sureMs = (it.sureMs + if (yan < 0) -d else d).coerceIn(1000, 20_000)) }
            "acilis" -> when {
                yan <= 0 -> mesaj.value = "Açılış efekti hep videonun başında durur · süresi sağ ucundan değişir"
                p.giris.bokeh -> girisDegis { it.copy(bokehMs = (it.bokehMs + d).coerceIn(1000, 10_000)) }
                p.giris.logoBuyu -> girisDegis { it.copy(logoKalMs = (it.logoKalMs + d).coerceIn(300, 10_000)) }
                else -> mesaj.value = "Nokta açılışının süresi sabittir"
            }
        }
    }
    fun hazirUca(anahtar: String, bas: Long, son: Long, t: String) {
        if (anahtar == "kapanis") { mesaj.value = "Kapanış hep videonun sonunda durur · süresi uçlarından sürükleyerek değişir"; return }
        if (anahtar == "acilis" && yanOf(t) < 0) { hazirZaman(anahtar, 0, 1000); return }
        val h = ucHedef(t, bas, son); hazirZaman(anahtar, yanOf(t), h - if (yanOf(t) < 0) bas else son)
    }

    fun katmanUc(o: KatmanOge, tur: String): KatmanOge {
        val p = proje.value; val T = p.toplamMs.coerceAtLeast(500)
        fun sinir(ms: Long): Pair<Long, Long> {
            var b = 0L
            for (i in p.klipler.indices) { val d = p.zKlip(i).sureMs; if (ms < b + d) return b to b + d; b += d }
            return b to T
        }
        val enUzun = if (o.tur == "ses" && o.kaynakSureMs > 0) ((o.kaynakSureMs - o.kaynakBasMs) / o.hiz.coerceAtLeast(0.25f)).toLong() else Long.MAX_VALUE
        return when (tur) {
            "klipSon" -> { var b = sinir(o.basMs).second; if (b <= o.sonMs + 50 && b < T) b = sinir(b).second; o.copy(sonMs = minOf(b, o.basMs + enUzun)) }
            "videoSon" -> o.copy(sonMs = minOf(T, o.basMs + enUzun))
            "klipBas" -> { var a = sinir(o.basMs).first; if (a >= o.basMs - 50 && a > 0) a = sinir(a - 1).first; o.copy(basMs = a, sonMs = minOf(o.sonMs, a + enUzun)) }
            "basaTasi" -> { val L = (o.sonMs - o.basMs).coerceAtLeast(300); o.copy(basMs = 0, sonMs = minOf(L, T)) }   // 3.45: süresi korunur, videonun başına taşınır
            else -> o.copy(basMs = 0, sonMs = minOf(o.sonMs, enUzun))
        }
    }

    /** 3.50: başı/sonu adım adım (± ms) — düğmelerle genişlet/daralt */
    fun katmanUcKaydir(id: String, bas: Long, son: Long) = katmanDegis(id) { o ->
        val T = proje.value.toplamMs
        val yb = (o.basMs + bas).coerceIn(0, o.sonMs - 300)
        val ys = (o.sonMs + son).coerceIn(yb + 300, T)
        o.copy(basMs = yb, sonMs = ys, kaynakBasMs = if (o.tur == "ses") (o.kaynakBasMs + ((yb - o.basMs) * o.hiz).toLong()).coerceAtLeast(0) else o.kaynakBasMs)
    }

    /** Tüm katmanlar için aynı değişiklik (örn. hepsini tüm video boyunca). */
    fun katmanHepsi(f: (KatmanOge) -> KatmanOge) =
        guncelle { p -> p.copy(katmanlar = p.katmanlar.map { if (it.kilitli) it else katmanTemiz(runCatching { f(it) }.getOrDefault(it), p.toplamMs) }) }

    /** Otomatik aralıklar (3.43): kaynak sesin yettiği kadarla sınırlı. tur: tum | klip | sona | basa */
    fun katmanAralik(o: KatmanOge, tur: String): KatmanOge {
        val p = proje.value; val T = p.toplamMs.coerceAtLeast(500)
        val k = konum.value.coerceIn(0, T - 300)
        val enUzun = if (o.tur == "ses" && o.kaynakSureMs > 0) ((o.kaynakSureMs - o.kaynakBasMs) / o.hiz.coerceAtLeast(0.25f)).toLong() else Long.MAX_VALUE
        val (a, b) = when (tur) {
            "klip" -> { val i = secili.value.coerceIn(0, (p.klipler.size - 1).coerceAtLeast(0)); val st = baslangic(i); st to st + p.zKlip(i).sureMs }
            "sona" -> k to T
            "basa" -> 0L to maxOf(k, 300L)
            else -> 0L to T
        }
        return o.copy(basMs = a, sonMs = minOf(b, a + enUzun).coerceAtLeast(a + 300),
            klipId = if (tur == "klip") (p.klipler.getOrNull(secili.value)?.id ?: o.klipId) else "")   // 3.76: klip boyunca = o klibe bağlı; diğerleri bağsız
    }

    /** KÖK DÜZELTME (3.43): iki parmak hareketinde NaN/sonsuz değer (parmaklar aynı noktadan başlayınca) katmana yazılıp
     *  çizimde roundToInt() ile uygulamayı çökertiyordu ve projeye kaydolup tekrar açılışta da çöküyordu. Her yazımda temizlenir. */
    private fun katmanTemiz(o: KatmanOge, toplam: Long): KatmanOge {
        fun Float.ok(v: Float) = if (isNaN() || isInfinite()) v else this
        val (mn, mx) = when (o.tur) { "metin" -> 0.02f to 0.3f; "ses" -> 0f to 10f; else -> 0.03f to 1.5f }
        val bas = o.basMs.coerceIn(0, (toplam - 300).coerceAtLeast(0))
        return o.copy(
            x = o.x.ok(0.5f).coerceIn(0f, 1f), y = o.y.ok(0.5f).coerceIn(0f, 1f),
            olcek = o.olcek.ok(if (o.tur == "metin") 0.075f else 0.35f).coerceIn(mn, mx),
            aci = o.aci.ok(0f).coerceIn(-360f, 360f), opaklik = o.opaklik.ok(1f).coerceIn(0f, 1f),
            ses = o.ses.ok(1f).coerceIn(0f, 1.5f), hiz = o.hiz.ok(1f).coerceIn(0.25f, 4f),
            basMs = bas, sonMs = o.sonMs.coerceIn(bas + 300, maxOf(toplam, bas + 300)),
        )
    }

    private fun katmanEkleOge(o: KatmanOge) {
        guncelle(yapi = false) { p -> p.copy(katmanlar = p.katmanlar + o) }
        seciliKatman.value = o.id
    }

    /** Yeni katmanın aralığı: oynatıcının olduğu andan itibaren (videonun içinde kalır). */
    private fun yeniAralik(sure: Long): Pair<Long, Long> {
        val T = proje.value.toplamMs.coerceAtLeast(1000)
        val a = konum.value.coerceIn(0, (T - 500).coerceAtLeast(0))
        return a to minOf(T, a + sure).coerceAtLeast(a + 500)
    }

    /** Yazı katmanı (3.42): varsayılan stilli başlık, kısa süre (3 sn) ve belirgin bitiş (solarak çıkar). */
    fun katmanMetinEkle(stil: String = "baslik", metin: String = "Yazınız", sure: Long = 3000, x: Float = 0.5f, y: Float = 0.5f,
                        olcek: Float = 0.075f, anim: String = "kay", ad: String = "Yazı") {
        val (a, b) = yeniAralik(sure)
        val o = KatmanOge(tur = "metin", ad = ad, metin = metin, olcek = olcek, kutu = false, stil = stil, anim = anim, x = x, y = y, basMs = a, sonMs = b,
            klipId = klipIdAnda(a))   // 3.76: yazı bulunduğu klibe bağlı başlar (araya klip eklenince birlikte kayar)
        katmanEkleOge(o)
        katmanDuzenle.value = o.id   // 3.44: eklenince yazı hemen düzenlenir
    }

    /** 3.74: kanca yazısı (web Kareden Videoya "Kanca yazısı videoda"): giriş başlığı bitince 3 sn, ortada (dikeyde biraz yukarıda). */
    fun kancaEkle() {
        val p = proje.value; if (p.klipler.isEmpty()) return
        val T = p.toplamMs.coerceAtLeast(1000)
        val a = (if (p.giris.acik) Zaman.girisAralik(p).second else 0L).coerceIn(0, (T - 1000).coerceAtLeast(0))
        val dikey = p.bicim == "9:16"
        val o = KatmanOge(tur = "metin", ad = "Kanca", metin = "Sonuna kadar izle!\nBu manzarayı kaçırma", olcek = if (dikey) 0.063f else 0.07f, stil = "kanca", anim = "pop",
            y = if (dikey) 0.4f else 0.5f, basMs = a, sonMs = minOf(T, a + 3000), klipId = klipIdAnda(a))
        katmanEkleOge(o); katmanDuzenle.value = o.id
        git(a + 400)
    }

    /** 3.53: eski klip yazısını (Klip.yazi) aynı görünümle yazı katmanına taşır; tek geri alma adımı. */
    fun klipYazisiniKatmanaTasi(i: Int) {
        val p0 = proje.value
        val k = p0.klipler.getOrNull(i) ?: return
        val y = k.yazi?.takeIf { it.metin.isNotBlank() } ?: return
        val bas = baslangic(i); val son = bas + p0.zKlip(i).sureMs
        val yy = when (y.konum) { "ust" -> 0.12f; "orta" -> 0.5f; else -> 0.88f }
        val o = KatmanOge(tur = "metin", ad = "Yazı", metin = y.metin, renk = y.renk, kutu = y.kutu, olcek = y.boyut, stil = "duz", anim = "solma",
            y = yy, basMs = bas, sonMs = son.coerceAtLeast(bas + 500))
        guncelle(yapi = true) { p -> p.copy(klipler = p.klipler.mapIndexed { j, kk -> if (j == i) kk.copy(yazi = null) else kk }, katmanlar = p.katmanlar + o) }
        seciliKatman.value = o.id
        mesaj.value = "Yazı katmana taşındı"
    }

    fun katmanCikartmaEkle(e: String) {
        val (a, b) = yeniAralik(3000)
        katmanEkleOge(KatmanOge(tur = "cikartma", ad = "Çıkartma $e", metin = e, olcek = 0.16f, anim = "zipla", basMs = a, sonMs = b))
    }

    fun katmanGorselEkle(l: List<Uri>) {
        if (l.isEmpty()) return
        kapsam.launch {
            mesgul.value = "Görsel ekleniyor…"
            var hata = 0
            for ((i, u) in l.withIndex()) {
                val r = withContext(Dispatchers.IO) {
                    runCatching {
                        val tip = ctx.contentResolver.getType(u) ?: ""
                        val saydam = tip.contains("png") || tip.contains("webp") || tip.contains("gif")
                        val f = Medya.fotoHazirla(ctx, u, 2048, png = saydam, dizinAd = "katman") ?: error("açılamadı")
                        Triple(f.first, Medya.adBoyut(ctx, u).first, f.second.toFloat() / f.third.coerceAtLeast(1))
                    }.onFailure { Kayit.hata("katman görsel", it) }.getOrNull()
                }
                if (r == null) { hata++; continue }
                val (a, b) = yeniAralik(4000)
                val oran = proje.value.let { val (w, h) = Disa.boyut(it.bicim, 1080); w.toFloat() / h }
                // görsel karenin yüksekliğini taşmasın
                val olc = minOf(0.4f, 0.6f * r.third / oran).coerceAtLeast(0.08f)
                katmanEkleOge(KatmanOge(tur = "gorsel", ad = r.second.substringBeforeLast('.').take(30), yol = r.first.path, olcek = olc,
                    x = 0.5f + 0.04f * i, y = 0.5f + 0.04f * i, basMs = a, sonMs = b))
            }
            mesgul.value = null
            if (hata > 0) uyari.value = "$hata görsel açılamadı."
        }
    }

    fun katmanLogoEkle(k: LogoKaydi) {
        kapsam.launch {
            val f = withContext(Dispatchers.IO) { runCatching { LogoKutup.projeKopyasi(k) }.getOrNull() }
            if (f == null) { uyari.value = "Logo dosyası bulunamadı."; return@launch }
            val a = 0L; val b = proje.value.toplamMs.coerceAtLeast(500)   // 3.43: logo varsayılan olarak tüm video boyunca
            katmanEkleOge(KatmanOge(tur = "gorsel", ad = "Logo · ${k.ad}", yol = f.path, olcek = 0.14f, opaklik = 0.7f, x = 0.85f, y = 0.18f, basMs = a, sonMs = b))   // 3.72: logo %14 · %70
        }
    }

    fun katmanSesEkle(u: Uri) {
        kapsam.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    try { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                    Medya.adBoyut(ctx, u).first to Medya.retrieverSure(ctx, u)
                }.getOrNull()
            }
            if (r == null || r.second <= 0) { uyari.value = "Ses dosyası açılamadı."; return@launch }
            val (a, b) = yeniAralik(r.second)
            katmanEkleOge(KatmanOge(tur = "ses", ad = r.first.substringBeforeLast('.').take(30), yol = u.toString(), anim = "yok",
                basMs = a, sonMs = b, kaynakSureMs = r.second))
        }
    }

    /** 4.17: seçili video klibin sesini ayrı ses katmanına ayırır (klibe bağlı, aynı yerde ve sürede); klibin kendi sesi kapanır. Geri al çalışır. */
    fun sesiAyir() {
        val p = proje.value; val i = secili.value; val k = p.klipler.getOrNull(i)
        if (k == null || k.foto) { uyari.value = "Önce sesi ayrılacak video klibini seç."; return }
        if (k.ses <= 0.001f) { uyari.value = "Bu klibin sesi zaten kapalı (ayrılmış olabilir)."; return }
        val b = baslangic(i)
        val o = KatmanOge(tur = "ses", ad = "Klip ${i + 1} sesi", yol = k.uri, anim = "yok", basMs = b, sonMs = b + p.zKlip(i).sureMs,
            kaynakBasMs = k.basMs, kaynakSureMs = k.kaynakSureMs, hiz = k.hiz, ses = k.ses, klipId = k.id)
        guncelle(true) { pp -> pp.copy(klipler = pp.klipler.mapIndexed { j, kk -> if (j == i) kk.copy(ses = 0f) else kk }, katmanlar = pp.katmanlar + o) }
        seciliKatman.value = o.id
        mesaj.value = "Ses ayrıldı · Katmanlar'da ayrı ses katmanı"
    }

    /** 4.20: seçili fotoğraf klibini üst katmana (görsel) taşır — aynı zamanda, ortada, PNG saydamlığı korunur; klip diziden çıkar. Geri al çalışır. */
    fun klipUsteAl() {
        val p = proje.value; val i = secili.value; val k = p.klipler.getOrNull(i) ?: return
        if (!k.foto) { uyari.value = "Yalnız fotoğraf klibi katman yapılabilir."; return }
        kapsam.launch {
            val u = Uri.parse(k.uri)
            val r = withContext(Dispatchers.IO) { runCatching {
                val tip = ctx.contentResolver.getType(u) ?: ""
                Medya.fotoHazirla(ctx, u, 2048, png = tip.contains("png") || tip.contains("webp") || k.uri.endsWith(".png", true), dizinAd = "katman")
            }.getOrNull() }
            if (r == null) { uyari.value = "Fotoğraf katmana çevrilemedi."; return@launch }
            val b = baslangic(i); val son = b + p.zKlip(i).sureMs
            val oran = Disa.boyut(p.bicim, 1080).let { (w, h) -> w.toFloat() / h }
            val olc = minOf(0.6f, 0.8f * (r.second.toFloat() / r.third.coerceAtLeast(1)) / oran).coerceAtLeast(0.1f)
            val o = KatmanOge(tur = "gorsel", ad = "Klip ${i + 1}", yol = r.first.path, olcek = olc, basMs = b, sonMs = son)
            guncelle(true) { pp -> pp.copy(klipler = pp.klipler.filter { it.id != k.id }, katmanlar = pp.katmanlar + o) }
            seciliKatman.value = o.id
            mesaj.value = "Fotoğraf üst katman oldu · Klip yap ile geri alınır"
        }
    }
    /** 4.20: görsel katmanı, başladığı yerdeki klibin önüne fotoğraf klibi olarak geri koyar (süresi katmanın süresi). */
    fun katmanAltaAl(id: String) {
        val o = proje.value.katmanlar.firstOrNull { it.id == id && it.tur == "gorsel" } ?: return
        kapsam.launch {
            val (k, sorun) = withContext(Dispatchers.IO) { runCatching { klipHazirla(Uri.fromFile(java.io.File(o.yol))) }.getOrElse { null to it.message } }
            if (k == null) { uyari.value = sorun ?: "Klip yapılamadı."; return@launch }
            val p = proje.value
            var t = 0L; var j = p.klipler.size
            for (x in p.klipler.indices) { val d = p.zKlip(x).sureMs; if (o.basMs < t + d) { j = if (o.basMs - t > d / 2) x + 1 else x; break }; t += d }
            val yeni = k.copy(fotoSureMs = (o.sonMs - o.basMs).coerceAtLeast(1000))
            guncelle(true) { pp -> pp.copy(klipler = pp.klipler.toMutableList().also { it.add(j.coerceIn(0, it.size), yeni) }, katmanlar = pp.katmanlar.filter { it.id != id }) }
            seciliKatman.value = null
            mesaj.value = "Katman klip ${j + 1} oldu"
        }
    }

    /** Katmanı oynatıcının olduğu yerden ikiye böler (ses katmanında kaynak başlangıcı da kayar). */
    fun katmanBol(id: String) {
        val o = proje.value.katmanlar.firstOrNull { it.id == id } ?: return
        val t = konum.value
        if (t < o.basMs + 200 || t > o.sonMs - 200) { mesaj.value = "Bölmek için çizgiyi katmanın üstüne getir"; return }
        val a = o.copy(sonMs = t)
        val b = o.copy(id = yeniId(), basMs = t, kaynakBasMs = o.kaynakBasMs + ((t - o.basMs) * o.hiz).toLong())
        guncelle { p -> val i = p.katmanlar.indexOfFirst { it.id == id }
            p.copy(katmanlar = p.katmanlar.toMutableList().apply { set(i, a); add(i + 1, b) }) }
        seciliKatman.value = b.id
        mesaj.value = "Bölündü"
    }

    fun katmanSil(id: String) {
        guncelle { p -> p.copy(katmanlar = p.katmanlar.filter { it.id != id }) }
        if (seciliKatman.value == id) seciliKatman.value = null
        katmanPl.remove(id)?.release()
    }

    /** 4.73: giriş başlığını yazı katmanı olarak kopyalar — aynı stil, yazı, boyut ve ekrandaki yer; kopya serbest bir katmandır
     *  (istenen ana taşınır, yazısı değiştirilir, Çoğalt ile çoğaltılır). Başlangıç: oynatıcının olduğu an; o an giriş başlığının
     *  içindeyse giriş bitince (üst üste binmesin). Giriş başlığının kendisine dokunulmaz. */
    fun girisKatmanaKopyala() {
        val p = proje.value; val g = p.giris
        if (p.klipler.isEmpty() || (g.baslik.isBlank() && g.alt.isBlank())) { mesaj.value = "Giriş başlığında yazı yok"; return }
        val (W, H) = Disa.boyut(p.bicim, 1080)
        val (cx, cy) = runCatching {
            if (g.reels) {
                val og = ReelsCiz.ogeler(g.stil, g.baslik, g.bant, W, H, g.olcek, Reels.cyOran(g.konum))
                if (og.isEmpty()) 0.5f to 0.5f
                else ((og.minOf { it.x } + og.maxOf { it.x + it.w }) / 2f / W) to ((og.minOf { it.y } + og.maxOf { it.y + it.h }) / 2f / H)
            } else {
                val b = KlasikCiz.ciz(g.copy(acik = true), W, H)
                val r = b?.let { KatmanCizim.doluAlan(it) }; b?.recycle()
                if (r == null) 0.5f to 0.5f else (r.exactCenterX() / W) to (r.exactCenterY() / H)
            }
        }.getOrDefault(0.5f to 0.5f)
        val T = p.toplamMs.coerceAtLeast(1000)
        val (gA, gB) = Zaman.girisAralik(p)
        val k0 = konum.value
        val a = (if (g.acik && k0 in gA until gB) gB else k0).coerceIn(0, (T - 500).coerceAtLeast(0))
        val o = KatmanOge(tur = "metin", ad = "Başlık", metin = g.baslik.replace("|", "\n"), alt = if (g.reels) g.bant else g.alt,
            stil = if (g.reels) g.stil else KatmanCizim.GIRIS_ON + g.stil,
            olcek = if (g.reels) 0.055f * g.olcek else KatmanCizim.GIRIS_OLCEK * g.olcek,
            anim = "solma", efektSes = g.efektSes,
            x = (cx + g.ofsX).coerceIn(0.05f, 0.95f), y = (cy + g.ofsY).coerceIn(0.05f, 0.95f),
            basMs = a, sonMs = minOf(T, a + g.sureMs.coerceAtLeast(1000)).coerceAtLeast(a + 500), klipId = klipIdAnda(a))
        katmanEkleOge(o)
        git(a + 300)
        mesaj.value = "Giriş başlığı yazı katmanı olarak eklendi · yazısını değiştir, Çoğalt ile çoğalt"
    }

    fun katmanCogalt(id: String) {
        val o = proje.value.katmanlar.firstOrNull { it.id == id } ?: return
        // 3.48: kopya hemen sağına (orijinal bitince başlar), aynı yerde; sığmazsa üst üste biner (videonun sonu)
        val T = proje.value.toplamMs; val L = o.sonMs - o.basMs
        val yb = if (o.sonMs + 300 <= T) o.sonMs else o.basMs
        val y = o.copy(id = yeniId(), ad = o.ad.removeSuffix(" (kopya)") + " (kopya)", basMs = yb, sonMs = minOf(yb + L, T), kilitli = false,
            kaynakBasMs = if (o.tur == "ses" && yb == o.sonMs) o.kaynakBasMs + (L * o.hiz).toLong() else o.kaynakBasMs)
        guncelle { p -> val i = p.katmanlar.indexOfFirst { it.id == id }; p.copy(katmanlar = p.katmanlar.toMutableList().apply { add(i + 1, y) }) }
        seciliKatman.value = y.id
    }

    /** Sırayı değiştirir (liste alttan üste). */
    fun katmanTasi(nereden: Int, nereye: Int) {
        guncelle { p ->
            val l = p.katmanlar.toMutableList()
            if (nereden !in l.indices || nereye !in l.indices || nereden == nereye) return@guncelle p
            l.add(nereye, l.removeAt(nereden)); p.copy(katmanlar = l)
        }
    }

    /** Önizleme: o anda çalması gereken ses katmanlarını oynatıcılarla eşler (en çok 4 aynı anda). */
    private fun katmanSesTik(t: Long) {
        val p = proje.value
        val idler = p.katmanlar.map { it.id }.toSet()
        katmanPl.keys.filter { it !in idler }.forEach { katmanPl.remove(it)?.release() }
        val aktif = p.katmanlar.filter { it.tur == "ses" && !it.gizli && it.yol.isNotEmpty() && t >= it.basMs && t < it.sonMs }.take(4)
        val aktifId = aktif.map { it.id }.toSet()
        for ((id, pl) in katmanPl) if (id !in aktifId && pl.playWhenReady) pl.pause()
        for (o in aktif) {
            val pl = katmanPl.getOrPut(o.id) { ExoPlayer.Builder(ctx).build() }
            if (pl.currentMediaItem?.localConfiguration?.uri?.toString() != o.yol) { pl.setMediaItem(MediaItem.fromUri(o.yol)); pl.prepare() }
            pl.volume = ((if (o.klipId.isNotEmpty()) videoSesKat(p.muzik, t, p.toplamMs) else 1f) * duyum(o.ses) * (if (o.otoKis && konusmaVar(t)) MUZIK_KIS else 1f) * sesSolma(t - o.basMs, o.sonMs - o.basMs, o.sesGirisMs, o.sesCikisMs)).coerceIn(0f, 1f)   // 3.52: otomatik kısma · 5.24: açılma/kısılma
            val hiz = o.hiz.coerceIn(0.25f, 4f)
            if (pl.playbackParameters.speed != hiz) pl.setPlaybackSpeed(hiz)
            if (kaydediyor.value) { pl.pause(); continue }
            val hedef = o.kaynakBasMs + ((t - o.basMs) * hiz).toLong()
            if (!pl.playWhenReady) { pl.seekTo(hedef); pl.play() }
            else if (pl.playbackState == Player.STATE_READY && kotlin.math.abs(pl.currentPosition - hedef) > 300) pl.seekTo(hedef)
        }
    }

    private fun katmanSesDurdur() { katmanPl.values.forEach { it.pause() } }

    // ---------- seslendirme ----------
    @Suppress("DEPRECATION")
    private fun yeniKaydedici(): MediaRecorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()

    fun kayitBaslat() {
        if (kaydediyor.value || proje.value.klipler.isEmpty()) return
        val f = File(Depo.dizin("ses"), yeniId() + ".m4a")
        val r = yeniKaydedici()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(128000)
            r.setAudioChannels(1)
            r.setOutputFile(f.path)
            r.prepare(); r.start()
        } catch (e: Exception) {
            Kayit.hata("seslendirme", e); r.release(); f.delete()
            uyari.value = "Mikrofon açılamadı: ${e.message}"; return
        }
        if (player.playbackState == Player.STATE_ENDED) git(0)
        kaydedici = r; kayitDosya = f; kayitBas.value = anlik(); kaydediyor.value = true
        sesUygula(); muzikPl.pause(); sesDurdur()
        player.play()
    }

    fun kayitDurdur() {
        val r = kaydedici ?: return
        kaydedici = null
        val f = kayitDosya; kayitDosya = null
        val ok = try { r.stop(); true } catch (e: Exception) { false } finally { r.release() }
        kaydediyor.value = false
        player.pause(); sesUygula()
        if (!ok || f == null || !f.exists() || f.length() < 500) {
            f?.delete(); uyari.value = "Kayıt çok kısa ya da alınamadı."; return
        }
        val sure = Medya.retrieverSure(ctx, Uri.fromFile(f)).takeIf { it > 0 } ?: (anlik() - kayitBas.value).coerceAtLeast(500)
        val s = SesKaydi(yol = f.path, basMs = kayitBas.value, sureMs = sure, no = SesSatir.yeniNo(proje.value.sesler, false))
        guncelle { p -> p.copy(sesler = (p.sesler + s).sortedBy { it.basMs }) }
        kaydetSimdi(false)
        mesaj.value = "Seslendirme eklendi (${sureYaz(sure)})"
    }

    // ---------------- 4.02: sesli okuyucu (metinden ses, DFKI) ----------------
    /** null | "indir" | "dinle" | "ekle" */
    val okuIs = MutableStateFlow<String?>(null)
    val okuIlerleme = MutableStateFlow(0f)
    private var okuJob: Job? = null
    fun okuyucuIndir(ses: String = Okuyucu.DFKI) {
        if (okuIs.value != null) return
        okuIs.value = "indir"; okuIlerleme.value = 0f
        okuJob = kapsam.launch {
            try { if (ses == Okuyucu.DFKI) Okuyucu.indir(ctx) { okuIlerleme.value = it } else Okuyucu.filmIndir(ctx) { okuIlerleme.value = it }; mesaj.value = "Okuyucu sesi indirildi"; Okuyucu.isit(ctx, ses) }
            catch (e: kotlinx.coroutines.CancellationException) { }
            catch (e: Throwable) { Kayit.hata("okuyucu indir", e); uyari.value = "Ses indirilemedi: ${e.message}" }
            finally { okuIs.value = null }
        }
    }
    fun okuyucuDinle(metin: String, hiz: Float, ton: Float, ses: String = Okuyucu.DFKI) {
        if (okuIs.value != null || metin.isBlank()) return
        player.pause(); okuIs.value = "dinle"
        okuJob = kapsam.launch {
            try { Okuyucu.dinle(ctx, metin, hiz, ton, ses) }
            catch (e: kotlinx.coroutines.CancellationException) { }
            catch (e: Throwable) { Kayit.hata("okuyucu dinle", e); uyari.value = "Okunamadı: ${e.message}" }
            finally { okuIs.value = null }
        }
    }
    /** Metni okuyup oynatma çizgisinin olduğu yere seslendirme kaydı olarak ekler; efekt seçiliyse işlenir (özgün WAV korunur). */
    fun okuyucuEkle(metin: String, hiz: Float, ton: Float, efekt: String, ses: String = Okuyucu.DFKI) {
        if (okuIs.value != null || metin.isBlank()) return
        player.pause(); val bas = anlik()
        okuIs.value = "ekle"; okuIlerleme.value = 0f
        okuJob = kapsam.launch {
            val f = File(Depo.dizin("ses"), "okuyucu_" + yeniId() + ".wav")
            try {
                val sure = Okuyucu.dosyaya(ctx, metin, hiz, ton, f, ses) { okuIlerleme.value = it }
                val s = SesKaydi(yol = f.path, basMs = bas, sureMs = sure, ozgunMs = sure, no = SesSatir.yeniNo(proje.value.sesler, true))
                guncelle { p -> p.copy(sesler = (p.sesler + s).sortedBy { it.basMs }) }
                kaydetSimdi(false)
                mesaj.value = "Okunan metin seslendirme olarak eklendi (${sureYaz(sure)}) · Kayıtlar"
                if (efekt != "dogal") sesIsle(s.id) { it.copy(efekt = efekt) }
            } catch (e: kotlinx.coroutines.CancellationException) { f.delete() }
            catch (e: Throwable) { f.delete(); Kayit.hata("okuyucu ekle", e); uyari.value = "Okunamadı: ${e.message}" }
            finally { okuIs.value = null }
        }
    }
    fun okuyucuDurdur() { Okuyucu.durdur(); if (okuIs.value == "indir") okuJob?.cancel() }

    fun okumaDegis(f: (Proje) -> Proje) = guncelle(false, f)
    /** 5.33: seslendirme oynatıcının olduğu yerden `sure` içinde kısılıp biter. */
    fun sesBuradanKis(id: String, sure: Long) {
        val s = proje.value.sesler.firstOrNull { it.id == id } ?: return; val t = konum.value
        if (t <= s.basMs || t >= s.basMs + s.sureMs - 200) { mesaj.value = "Oynatıcıyı kaydın içine getir, oradan kısılsın"; return }
        val yeni = minOf(s.sureMs, t + sure - s.basMs)
        sesDegis(id) { it.copy(sureMs = yeni, kesSonMs = it.kesSonMs + (it.sureMs - yeni), sesCikisMs = (t + sure - it.basMs).coerceAtMost(yeni).let { e -> e - (t - it.basMs) }) }
        mesaj.value = "Seslendirme ${sureYaz(t)}'dan ${sure / 1000} sn'de kısılıp biter"
    }
    fun sesDegis(id: String, f: (SesKaydi) -> SesKaydi) = guncelle { p -> p.copy(sesler = p.sesler.map { if (it.id == id) f(it) else it }) }
    fun sesSil(id: String) = guncelle { p -> p.copy(sesler = p.sesler.filter { it.id != id }) }

    /** 3.90 / 3.95: seslendirme işleme — efekt, hız (perde korunur), baş/son sessizliği kırp. Özgünden bir kez işlenir (arka planda),
     *  özgün kayıt korunur. Süre değişirse kaydın süresi, sessizlik kırpılırsa başlangıcı (konuşma aynı anda kalsın) güncellenir. id = null: bütün kayıtlara. */
    fun sesEfekt(id: String?, efekt: String) = sesIsle(id) { it.copy(efekt = efekt) }
    fun sesIsle(id: String?, f: (SesKaydi) -> SesKaydi) {
        val hedef = proje.value.sesler.filter { id == null || it.id == id }.map { f(it) }
        if (hedef.isEmpty()) return
        kapsam.launch {
            var hata = 0
            val sonuc = HashMap<String, SesKaydi>()
            for ((n, s0) in hedef.withIndex()) {
                val s = s0.copy(ozgunMs = if (s0.ozgunMs > 0) s0.ozgunMs else s0.sureMs)   // ilk işlemde özgün süre saklanır (3.90 efektleri süreyi değiştirmez)
                if (!s.islemVar) { sonuc[s.id] = s.copy(sureMs = (s.ozgunMs - s.kesMs - s.kesSonMs).coerceAtLeast(100), basMs = s.basMs - s.kirpBasMs, kirpBasMs = 0); continue }   // 4.82: çizelge kırpması korunur
                mesgul.value = "Ses işleniyor ${n + 1}/${hedef.size}…"
                val r = withContext(Dispatchers.Default) { runCatching { SesEfekt.isle(s.yol, s.efekt, s.hiz, s.kirp) } }
                r.onSuccess { o -> sonuc[s.id] = s.copy(islenmis = o.dosya.path, sureMs = (o.sureMs - s.kesMs - s.kesSonMs).coerceAtLeast(100), basMs = (s.basMs - s.kirpBasMs + (o.kirpBasMs / s.hiz).toLong()).coerceAtLeast(0), kirpBasMs = (o.kirpBasMs / s.hiz).toLong()) }
                    .onFailure { Kayit.hata("ses işleme", it); hata++ }
            }
            mesgul.value = null
            guncelle { p -> p.copy(sesler = p.sesler.map { s -> sonuc[s.id] ?: s }.sortedBy { it.basMs }) }
            sesDurdur()   // çalan seslendirme yeni dosyadan yeniden başlasın
            mesaj.value = if (hata > 0) "$hata kayıt işlenemedi (hata kaydında); özgün kayıt duruyor" else "Seslendirme güncellendi"
        }
    }
    /** 4.82: çizelgede seslendirme çubuğunu uçtan kırp / gövdeden taşı. yan: −1 baş, 1 son, 0 taşı; d: ms (sağa +). */
    fun sesUcDegis(id: String, yan: Int, d: Long) = guncelle { p -> p.copy(sesler = p.sesler.map { s ->
        if (s.id != id || d == 0L) s else when (yan) {
            -1 -> { val dd = d.coerceIn(-minOf(s.kesMs, s.basMs), (s.sureMs - 300).coerceAtLeast(0)); s.copy(basMs = s.basMs + dd, kesMs = s.kesMs + dd, sureMs = s.sureMs - dd) }
            1 -> { val dd = d.coerceIn(-(s.sureMs - 300).coerceAtLeast(0), s.kesSonMs.coerceAtLeast(0)); s.copy(sureMs = s.sureMs + dd, kesSonMs = s.kesSonMs - dd) }
            else -> s.copy(basMs = (s.basMs + d).coerceIn(0, (p.toplamMs - 200).coerceAtLeast(0)))
        } }.sortedBy { it.basMs }) }
    /** 3.95: kaydın başlangıcını kaydır (ms) ya da oynatıcının bulunduğu ana taşı. */
    fun sesKaydir(id: String, ms: Long? = null, buraya: Boolean = false) = guncelle { p -> p.copy(sesler = p.sesler.map {
        if (it.id != id) it else it.copy(basMs = (if (buraya) anlik() else it.basMs + (ms ?: 0)).coerceIn(0, (p.toplamMs - 200).coerceAtLeast(0)))
    }.sortedBy { it.basMs }) }

    // ---------- görünüm: geçiş ve şablon ----------
    fun gecisDegis(f: (Gecis) -> Gecis) = guncelle(true) { it.copy(gecis = f(it.gecis)) }

    /** Klipler arasındaki geçiş simgesinden: i ile i+1 arası. null = projenin geçişi. */
    fun klipGecis(i: Int, tur: String?) = guncelle(true) { p ->
        if (i !in p.klipler.indices) p else p.copy(klipler = p.klipler.toMutableList().also { it[i] = it[i].copy(gecis = tur) })
    }
    /** Seçilen geçişi bütün klip aralarına uygular (klip başına seçimler temizlenir). */
    fun gecisHepsine(tur: String) = guncelle(true) { p -> p.copy(gecis = p.gecis.copy(tur = tur), klipler = p.klipler.map { it.copy(gecis = null) }) }
    fun girisDegis(f: (Giris) -> Giris) = guncelle { it.copy(giris = f(it.giris)) }
    fun ozetDegis(f: (Ozet) -> Ozet) = guncelle { it.copy(ozet = f(it.ozet)) }   // 4.42

    // ---------- 4.85: FRAGMAN (görüntülü "Bu videoda izleyecekleriniz") ----------
    val fragmanHazirlaniyor = MutableStateFlow(false)

    /** Mutlak zamanlı öğeleri kaydırır: T'den sonrakiler D kadar (D < 0 → geri; aralığın içinde kalanlar T'ye yaslanır).
     *  Klibe bağlı katman/nesneler burada kaydırılmaz — guncelle()'deki bagliKatmanlar/bagliNesneler klipleriyle birlikte kaydırır. */
    private fun zamanKaydir(p: Proje, T: Long, D: Long): Proje {
        if (D == 0L) return p
        fun k(t: Long) = if (t >= T) (t + D).coerceAtLeast(T) else t
        return p.copy(
            katmanlar = p.katmanlar.map { o -> if (o.klipId.isEmpty() && o.basMs >= T) { val b = k(o.basMs); o.copy(basMs = b, sonMs = maxOf(k(o.sonMs), b + 300)) } else o },
            nesneler = p.nesneler.map { n -> if (n.klipId.isEmpty() && n.basMs >= T) { val b = k(n.basMs); n.copy(basMs = b, sonMs = maxOf(k(n.sonMs), b + 300)) } else n },
            altyazilar = p.altyazilar.map { a -> if (a.basMs >= T) { val b = k(a.basMs); a.copy(basMs = b, sonMs = maxOf(k(a.sonMs), b + 200)) } else a },
            sesler = p.sesler.map { v -> if (v.basMs >= T) v.copy(basMs = k(v.basMs)) else v },
            // 5.68: çizelgede elle taşınmış başlık / özet / logo da araya giren bölümle birlikte kayar
            giris = if (p.giris.basMs >= T && p.giris.basMs >= 0) p.giris.copy(basMs = k(p.giris.basMs)) else p.giris,
            ozet = if (p.ozet.basMs >= T && p.ozet.basMs >= 0) p.ozet.copy(basMs = k(p.ozet.basMs)) else p.ozet,
            logo = p.logo?.let { l -> if (l.tam) l else l.copy(basMs = if (l.basMs > 0) k(l.basMs) else 0, sonMs = if (l.sonMs < 0) -1 else k(l.sonMs)) },
        )
    }

    /** Fragman kesitleri çıkarılmış proje (mutlak zamanlı öğeler geri kaydırılmış). 4.91: fragman için bölünmüş klip yeniden birleşir. */
    private fun fragmansiz(p: Proje): Proje {
        val i0 = p.klipler.indexOfFirst { it.fragman }
        var q = p; var dlt = 0L
        if (i0 >= 0) {
            val T = (0 until i0).sumOf { p.zKlip(it).sureMs }
            val r = p.copy(klipler = p.klipler.filter { !it.fragman })
            dlt = r.toplamMs - p.toplamMs
            q = zamanKaydir(r, T, dlt)
        }
        val j = q.klipler.indexOfFirst { it.fragmanBolum.isNotEmpty() }
        if (j > 0 && q.klipler[j - 1].id == q.klipler[j].fragmanBolum) {
            val a = q.klipler[j - 1]; val b = q.klipler[j]
            val ab = if (a.foto) a.copy(fotoSureMs = a.fotoSureMs + b.fotoSureMs, gecis = b.gecis) else a.copy(sonMs = b.sonMs, gecis = b.gecis)
            q = q.copy(klipler = q.klipler.toMutableList().apply { set(j - 1, ab); removeAt(j) },
                katmanlar = q.katmanlar.map { o -> if (o.klipId == b.id) o.copy(klipId = a.id, basMs = (o.basMs + dlt).coerceAtLeast(0), sonMs = (o.sonMs + dlt).coerceAtLeast(300)) else o },
                nesneler = q.nesneler.map { n -> if (n.klipId == b.id) n.copy(klipId = a.id, basMs = (n.basMs + dlt).coerceAtLeast(0), sonMs = (n.sonMs + dlt).coerceAtLeast(300)) else n })
        } else if (j >= 0) q = q.copy(klipler = q.klipler.toMutableList().apply { set(j, get(j).copy(fragmanBolum = "")) })
        return q
    }

    /** Fragmanın gireceği klip sırası: giriş başlığının (yoksa logo / nokta açılışının) bittiği klipten hemen sonra; açılış yoksa en başa. */
    /** 4.91 KÖK NEDEN ("fragman sonda"): fragman, girişin bittiği klipten SONRA giriyordu; proje tek uzun videoysa (ya da giriş uzun bir
     *  videonun ortasında bitiyorsa) fragman o videonun sonuna düşüyordu. Artık giriş bir klibin ortasında bitiyorsa klip tam o anda ikiye
     *  bölünür (Böl ile aynı yol) ve fragman araya girer. İlk parçaya bağlı olup bölme anından sonra başlayan katman/nesneler ikinci parçaya
     *  bağlanır. Dönen: (bölünmüş proje, fragmanın gireceği sıra). */
    private fun fragmanYeri(q: Proje): Pair<Proje, Int> {
        val g = q.giris
        if (q.fragman.konum == "son") return q to q.klipler.size          // 4.92: videonun sonu (kapanış kartından önce)
        val son = if (q.fragman.konum == "orta") q.klipMs / 2 else when {   // 4.92: videonun ortası (gerekirse klip bölünür)
            g.acik -> Zaman.girisOtoSon(q)
            g.logoBuyu -> GirisEfekt.logoAralik(q)?.second ?: 0L
            g.nokta -> GirisEfekt.NOKTA_MS
            else -> 0L
        }
        if (son <= 0L) return q to 0
        var t = 0L; var i = 0
        while (i < q.klipler.size) { val d = q.zKlip(i).sureMs; if (t + d > son) break; t += d; i++ }
        if (i >= q.klipler.size) return q to q.klipler.size
        val ofs = son - t; val k = AnaHesap.sabitle(q.klipler[i])
        if (ofs <= 300) return q to i                      // giriş bu klibin hemen başında bitiyor → klipten önce
        if (k.sureMs - ofs < 1500) return q to i + 1       // klibin sonuna az kalmış → klipten sonra
        val (a, b) = if (k.foto) k.copy(fotoSureMs = ofs) to AnaHesap.kaydir(k, ofs).copy(id = yeniId(), fotoSureMs = k.fotoSureMs - ofs, yazi = null, fragmanBolum = k.id)
            else k.copy(sonMs = k.basMs + ofs) to k.copy(id = yeniId(), basMs = k.basMs + ofs, yazi = null, fragmanBolum = k.id)
        val ts = t + ofs
        return q.copy(klipler = q.klipler.toMutableList().apply { set(i, a); add(i + 1, b) },
            katmanlar = q.katmanlar.map { o -> if (o.klipId == k.id && o.basMs >= ts) o.copy(klipId = b.id) else o },
            nesneler = q.nesneler.map { n -> if (n.klipId == k.id && n.basMs >= ts) n.copy(klipId = b.id) else n }) to i + 1
    }

    /** Fragmanı (yeniden) kurar: kesitleri puanlar, en çarpıcı olanları seçer, giriş başlığından sonra ekler; hedef süreye göre kesit
     *  uzunluğunu geçiş örtüşmesini de hesaba katarak ayarlar. Tek geri alma adımı. */
    fun fragmanKur() {
        if (fragmanHazirlaniyor.value) return
        if (proje.value.klipler.none { !it.fragman }) { mesaj.value = "Önce klip ekle"; return }
        kapsam.launch {
            fragmanHazirlaniyor.value = true
            mesgul.value = "Fragman hazırlanıyor…"
            try {
                val q = fragmansiz(proje.value)
                val aday = FragmanSecici.adaylar(ctx, q) { f -> mesgul.value = "Fragman hazırlanıyor… %${(f * 100).toInt()}" }
                val hedef = q.fragman.sureSn.coerceIn(5, 60) * 1000L
                val fL = q.fragman.fotoKesitMs.takeIf { it > 0 }?.coerceIn(500L, 6000L)   // 4.87: kullanıcının fotoğraf kesiti süresi
                val n = (hedef / (fL ?: FragmanSecici.KESIT_MS)).toInt().coerceIn(3, 24)
                val secim = FragmanSecici.sec(aday, n)
                if (secim.isEmpty()) { uyari.value = "Fragman için uygun kesit bulunamadı (klipler okunamadı)."; return@launch }
                val (qb, idx) = fragmanYeri(q)
                fun kur(L: Long) = qb.copy(klipler = qb.klipler.toMutableList().apply { addAll(idx, secim.map { FragmanSecici.kesit(it, L, fL ?: L) }) })
                var L = FragmanSecici.KESIT_MS; var y = kur(L)
                val d0 = y.toplamMs - qb.toplamMs
                if (fL == null) { if (d0 > 0) { L = (L * hedef / d0).coerceIn(1200L, 3200L); y = kur(L) } }
                else { val v = secim.count { !it.klip.foto }; if (v > 0) { L = (L + (hedef - d0) / v).coerceIn(1200L, 3200L); y = kur(L) } }   // fotoğraflar sabit, videolar hedefi doldurur
                val T = (0 until idx).sumOf { qb.zKlip(it).sureMs }
                val D = y.toplamMs - qb.toplamMs
                y = FragmanSecici.anahtaraHizala(ctx, y)   // 4.92: video kesitleri anahtar karede başlasın (süre aynı)
                val bId = qb.klipler.getOrNull(idx)?.takeIf { it.fragmanBolum.isNotEmpty() }?.id   // 4.91: bölünmüş klibin ikinci parçası
                val son = zamanKaydir(y, T, D).let { z -> if (bId == null) z else z.copy(
                    katmanlar = z.katmanlar.map { o -> if (o.klipId == bId) o.copy(basMs = o.basMs + D, sonMs = o.sonMs + D) else o },
                    nesneler = z.nesneler.map { n -> if (n.klipId == bId) n.copy(basMs = n.basMs + D, sonMs = n.sonMs + D) else n }) }
                    .let { it.copy(fragman = it.fragman.copy(acik = true)) }
                guncelle(true) { son }
                sec(idx.coerceAtMost((son.klipler.size - 1).coerceAtLeast(0)))
                Kayit.yaz("Fragman: ${secim.size} kesit, kesit ${L} ms, toplam ${D} ms, yer klip ${idx + 1}")
                mesaj.value = "Fragman: ${secim.size} kesit · ${sureYaz(D)}"
            } catch (e: Exception) {
                Kayit.hata("fragman", e); uyari.value = "Fragman hazırlanamadı: ${e.message}"
            } finally { fragmanHazirlaniyor.value = false; mesgul.value = null }
        }
    }

    /** 4.92: fragman geçişi/süresi değişince video kesitleri yeniden anahtar kareye hizalanır (geçiş süresi kesitin başladığı anı
     *  değiştirir). Kaydırıcı sürüklenirken her adımda değil, bırakıldıktan kısa süre sonra bir kez. Süreler değişmez. */
    private var hizalaIs: Job? = null
    fun fragmanHizala() {
        if (proje.value.klipler.none { it.fragman && !it.foto }) return
        hizalaIs?.cancel()
        hizalaIs = kapsam.launch {
            delay(450)
            val once = proje.value
            val y = runCatching { FragmanSecici.anahtaraHizala(ctx, once) }.getOrNull() ?: return@launch
            if (proje.value === once && y.klipler != once.klipler) guncelle(true) { y }
        }
    }

    /** Fragmanı kaldırır (kesitler çıkar, sonraki öğeler geri kayar). */
    fun fragmanKaldir() {
        if (proje.value.klipler.none { it.fragman }) { guncelle { it.copy(fragman = it.fragman.copy(acik = false)) }; return }
        guncelle(true) { p -> fragmansiz(p).let { it.copy(fragman = it.fragman.copy(acik = false)) } }
        sec(0)
        mesaj.value = "Fragman kaldırıldı"
    }

    /** Fragmanın başlangıç anı (önizlemede "Fragmanı izle"). */
    fun fragmanBas(p: Proje = proje.value): Long? {
        val i0 = p.klipler.indexOfFirst { it.fragman }
        return if (i0 < 0) null else (0 until i0).sumOf { p.zKlip(it).sureMs }
    }
    /** 3.69: Görünüm › Şablon'un açık alt sayfası (klip kartındaki Giriş simgesine çift dokununca "giris" açılır). */
    val sablonSekme = MutableStateFlow("paket")
    /** 4.08: panellerin içinden başka bölüme gitme isteği (bölüm, alt menü, alt sayfa) — Editor karşılar. */
    val gitIstek = MutableStateFlow<Triple<String, String, String?>?>(null)
    fun hatirlaticiDegis(f: (Hatirlatici) -> Hatirlatici) = guncelle { it.copy(hatirlatici = f(it.hatirlatici)) }

    /** 3.82: logo geçişini aç/kapat. Açarken logo yoksa: köşe logosu, yoksa kütüphanedeki son kullanılan / ilk logo. */
    fun logoGecisAc(ac: Boolean) {
        if (!ac) { gecisDegis { it.copy(logo = false) }; return }
        val p = proje.value
        val yol = p.gecis.logoYol.ifEmpty { p.logo?.yol ?: "" }.ifEmpty {
            LogoKutup.yukle(); val l = LogoKutup.ogeler.value
            val son = runCatching { Varsayilan.sonLogo(ctx) }.getOrNull()
            (l.firstOrNull { it.id == son } ?: l.firstOrNull())?.yol ?: "" }
        if (yol.isEmpty()) { uyari.value = "Kütüphanede logo yok. Yayın › Logo'dan bir logo yükle (köşeye koyman gerekmez)."; return }
        gecisDegis { it.copy(logo = true, logoYol = yol) }
        logoGecisGoster()
    }

    /** 3.73: ilk logo geçişinin 1 sn öncesinden oynatır (nasıl göründüğü hemen izlensin). */
    fun logoGecisGoster(an: Long? = null) {
        val t = an ?: proje.value.logoGecisAnlari().firstOrNull() ?: run { mesaj.value = "Logo geçişi için bir logo ve yeterince uzun video gerekli"; return }
        if (player.isPlaying || kompAktif.value) oynatDurdur()
        git((t - LogoGecis.ONCE - 1000).coerceAtLeast(0))
        oynatDurdur()
    }

    // ---------- 3.72: şablon yazılarını ekranda düzenleme ----------
    /** Önizlemenin altında açık ekran yazı düzenleyicisi: "giris" | "abone" | "kapanis" | null. */
    val ekranDuzen = MutableStateFlow<String?>(null)
    private var konuTur: String? = null
    private var oneriSira = 0

    /** Şablon öğesinin tam göründüğü ana gider ve durur (stil seçince "ekrana gelsin"). */
    fun sablonGoster(tur: String) {
        val p = proje.value
        if (p.klipler.isEmpty()) return
        val ms = when (tur) {
            "giris" -> { val (a, b) = Zaman.girisAralik(p); (a + minOf(1800L, (b - a) / 2)).coerceAtMost((b - 100).coerceAtLeast(a)) }
            "abone" -> { val (a, b) = Zaman.hatirlaticiAralik(p); (a + 1500).coerceAtMost(b - 100) }
            "kapanis" -> if (p.kapanisMs > 0) p.klipMs + minOf(1500L, p.kapanisMs / 2) else return
            "nokta" -> 300L   // 4.42
            "glogo" -> GirisEfekt.logoAralik(p)?.let { (a, b) -> a + p.giris.logoGelMs + p.giris.logoKalMs / 2 } ?: return
            "ozet" -> GirisEfekt.ozetAralik(p)?.let { (a, b) -> (a + 500L + 350L * p.ozet.maddeListe.size.coerceAtMost(6) + 300L).coerceAtMost(b - 450L).coerceAtLeast(a) } ?: return
            "fragman" -> fragmanBas(p) ?: return   // 4.85
            else -> return
        }
        if (player.isPlaying) player.pause()
        git(ms.coerceIn(0, (p.toplamMs - 1).coerceAtLeast(0)))
    }

    /** Giriş başlığı için konuya uygun örnek yazı (ML Kit etiketleri, cihaz içinde). Başlık boşsa doldurur; zorla = başka öneri.
     *  Tarih/konum bandı ve alt başlık boşsa çekim tarihi · Kabataş, Ordu yazılır. Hepsi ekranda düzenlenebilir. */
    fun girisOneri(zorla: Boolean = false) {
        if (!zorla && proje.value.giris.baslik.isNotBlank()) return
        kapsam.launch {
            val tur = konuTur ?: runCatching { MuzikSecici.konudanTur(ctx, proje.value) }.getOrDefault("huzur").also { konuTur = it }
            val liste = KonuOneri.basliklar(tur)
            val baslik = liste[oneriSira++ % liste.size]
            val p = proje.value
            val tarih = p.klipler.firstNotNullOfOrNull { it.tarihMs.takeIf { t -> t > 0 } } ?: p.olusturma
            val gun = java.text.SimpleDateFormat("d MMMM yyyy", TR).format(java.util.Date(tarih))
            girisDegis { g ->
                g.copy(baslik = if (zorla || g.baslik.isBlank()) baslik else g.baslik,
                    bant = g.bant.ifBlank { Tarih.yaz(tarih) + "|Kabataş, Ordu" },
                    alt = g.alt.ifBlank { "$gun · Kabataş, Ordu" })
            }
        }
    }
    private var yapiIs: Job? = null
    /** Kapanış kartı yazısı değişince kart görüntüsü yeniden çizilir; yazarken her harfte değil, 700 ms durunca. */
    fun kapanisDegis(yapi: Boolean = true, f: (Kapanis) -> Kapanis) {
        guncelle(yapi) { it.copy(kapanis = f(it.kapanis)) }
        if (!yapi) { yapiIs?.cancel(); yapiIs = kapsam.launch { delay(700); listeKur() } }
    }

    /** Hazır paket: giriş başlığı, geçiş, hatırlatıcı ve kapanışı birlikte ayarlar. Klipler, müzik ve yazılar değişmez. */
    /** Varsayılan ayarlar (Şablon › Varsayılan ayarlar). Hangi maddelerin uygulanacağı ayarda saklanır (hepsi açık gelir).
     *  4.60: açık maddeler uygulanır, kapalı maddeler projede kapatılır (kadraj → Sığdır, yüz, giriş, abone, kapanış, logo, logo geçişi; müzik silinmez).
     *  - kadraj: bütün klipler ekranı doldurur (Sığdır değil)
     *  - yuz: dikey kişi fotoğraflarında yüz bulunur; yavaş yakınlaşma yüze doğru (her fotoğraf 5 sn)
     *  - giris: "Renkli kutular" giriş başlığı (tarih bandı, renkli kutulu başlık satırları, konum bandı)
     *  - abone: koyu hap "Kanalıma abone ol · Yeni videolar için zili aç · ABONE OL"
     *  - kapanis: cam kartlı kapanış (İzlediğin için teşekkürler! · Beğen · Abone olundu · Paylaş)
     *  Klip sırası, müzik, yazılar değişmez; her şey sonra tek tek değiştirilebilir. */
    fun varsayilanUygula() = varsayilanUygula(null)
    /** 4.80 (A3): Varsayılan ayarlarda dokun = aktif, tekrar dokun = pasif — o madde hemen projeye uygulanır/kaldırılır ("Seçili ayarları uygula" düğmesi kalktı).
     *  Aynı kod yolu: sadece = null → bütün maddeler (yeni projede ilk eklemede); sadece = {madde} → yalnız o madde, diğer ayarlara dokunulmaz. */
    fun varsayilanMadde(a: String) { val p = proje.value
        if (!p.reels) { varsayilanUygula(setOf(a)); return }
        val s = ReelsVarsayilan.projedeki(p); varsayilanUygula(setOf(a), if (a in s) s - a else s + a)      // 5.80: Reels'te anahtar yalnız bu projeyi değiştirir
    }
    /** 5.80: kayıtlı Reels varsayılanı — ilk klipler gelince klibe bağlı ayarlar (renk, filtre, efekt), logo ve hazır müzik de uygulanır. */
    private fun reelsIlk() {
        val r = ReelsVarsayilan.oku(ctx) ?: return; val a = r.ayar
        guncelle(true) { p -> p.copy(klipler = p.klipler.map { it.copy(renk = a.renk, filtre = a.filtre, filtreGuc = a.filtreGuc, efekt = a.efekt, efektGuc = a.efektGuc, yuzOdak = "yuz" in r.maddeler) }) }
        val ek = r.maddeler.filter { it == "logo" || (it == "muzik" && a.muzikTur != null) }.toSet()
        if (ek.isNotEmpty()) varsayilanUygula(ek, ReelsVarsayilan.projedeki(proje.value) + ek, a)
    }
    fun reelsSakla() { ReelsVarsayilan.sakla(ctx, proje.value, proje.value.klipler.getOrNull(secili.value)); mesaj.value = "Yeni Reels projeleri artık bu ayarlarla açılır" }
    /** 5.71: "Kadrajı doldur" bütün kliplere. Kaç klipte görüntünün değiştiğini yazar. Videoların kayıtlı ölçüsü dosyadan denetlenir:
     *  oranı tutmayan ölçü düzeltilir (yanlış ölçüde sığdır/doldur aynı görünürdü). */
    fun kadrajTumu(v: Boolean) {
        if (!proje.value.reels) Varsayilan.ayarla(ctx, "kadraj", v)
        kapsam.launch {
            val olculer = HashMap<String, Pair<Int, Int>>()
            withContext(Dispatchers.IO) { val gorulen = HashMap<String, MedyaBilgi>()
                for (k in proje.value.klipler) if (!k.foto) { val b = gorulen.getOrPut(k.uri) { Medya.incele(ctx, Uri.parse(k.uri)) }
                    if (!KadrajOran.ayni(k.gen, k.yuk, b.gen, b.yuk)) olculer[k.id] = b.gen to b.yuk } }
            fun olculu(k: Klip) = olculer[k.id]?.let { (g, y) -> k.copy(gen = g, yuk = y) } ?: k
            val p0 = proje.value; val once = p0.klipler.map { olculu(it) }
            guncelle { p -> p.copy(klipler = p.klipler.map { olculu(it).copy(doldur = v) }, doldurHep = p.reels && v) }
            mesaj.value = KadrajOran.sonuc(once, p0.bicim, v)
            Kayit.yaz("Kadrajı doldur=$v: ${once.size} klip, biçim ${p0.bicim}, oranı farklı ${once.count { KadrajOran.bosluk(it.gen, it.yuk, p0.bicim) }}, ölçüsü düzeltilen ${olculer.size}" +
                " · " + once.take(12).joinToString { "${it.gen}x${it.yuk}${if (it.don != 0) " d${it.don}" else ""}${if (it.yolEtkin) " yol" else ""}" })
        }
    }
    /** 4.80 (A3): açılış efektleri tek kaynak — Hazır › Açılış efektleri kartları ve Varsayılan ayarlar aynı işlevi çağırır; ikisi de aynı durumu gösterir. */
    fun acilisDegis(a: String, v: Boolean) {
        if (!proje.value.reels) Varsayilan.ayarla(ctx, a, v)
        when (a) {
            "nokta" -> { girisDegis { it.copy(nokta = v) }; if (v) sablonGoster("nokta") }
            "logobuyu" -> { girisDegis { it.copy(logoBuyu = v) }; if (v) sablonGoster("glogo") }
            "bokeh" -> { girisDegis { it.copy(bokeh = v) }; if (v) git(0L) }
        }
    }
    private fun varsayilanUygula(sadece: Set<String>?, hedef: Set<String>? = null, reelsAyar: SakliAyar? = null) {
        val sec = hedef ?: Varsayilan.secili(ctx)
        fun ilgili(a: String) = sadece == null || a in sadece
        if (sadece != null && sadece.any { it in Varsayilan.ACILIS }) { sadece.filter { it in Varsayilan.ACILIS }.forEach { acilisDegis(it, it in sec) }; if (sadece.all { it in Varsayilan.ACILIS }) return }
        kapsam.launch {
            mesgul.value = if (sadece == null) "Varsayılan ayarlar uygulanıyor…" else null
            val p0 = proje.value
            // yüz bulunmamış dikey fotoğraflar (eski projeler) ve çekim tarihi: arka planda
            val yuzler = HashMap<String, Yuz.Odak?>()
            var tarih = 0L
            withContext(Dispatchers.IO) {
                if (ilgili("yuz") || sadece == null) for (k in p0.klipler) if (!k.yuzBakildi || k.odakX < 0f) yuzler[k.id] = odakBul(k)   // eski kliplerde odak yoksa bulunur
                tarih = p0.klipler.firstNotNullOfOrNull { it.tarihMs.takeIf { t -> t > 0 } }
                    ?: p0.klipler.firstOrNull { !it.foto }?.let { Tarih.video(ctx, Uri.parse(it.uri)) }?.takeIf { it > 0 }
                    ?: p0.olusturma
            }
            // varsayılan çıktı YouTube yatay 16:9; dikey video ve fotoğraflar bu kareyi doldurur
            val bicimDegisti = sadece == null && "kadraj" in sec && p0.bicim != "16:9"
            guncelle(true) { p ->
                p.copy(
                    bicim = if (bicimDegisti) "16:9" else p.bicim, doldurHep = if (p.reels && ilgili("kadraj")) "kadraj" in sec else p.doldurHep,
                    gecis = if (sadece == null) p.gecis.copy(tur = "erime", sureMs = 800, logo = "logogecis" in sec)   // 4.60: seçili değilse kapanır   // 4.34: Büyük logo geçişi varsayılanlarda   // fotoğraflar arası yumuşak geçiş, 0,8 sn (kısa klipte kendiliğinden kısalır)
                        else if (ilgili("logogecis")) p.gecis.copy(logo = "logogecis" in sec) else p.gecis,
                    klipler = if (sadece != null && !ilgili("kadraj") && !ilgili("yuz") && !ilgili("parlak")) p.klipler else p.klipler.map { k0 ->
                        var k = k0
                        if (ilgili("kadraj")) k = k.copy(doldur = "kadraj" in sec)   // 4.60: seçili değilse Sığdır
                        if (sadece == null && k.foto) k = k.copy(kenBurns = true, fotoSureMs = Varsayilan.fotoMs(ctx))
                        if (k.id in yuzler) k = odakla(k, yuzler[k.id])
                        if (sadece == null) k = k.copy(kayX = 0f, kayY = 0f)   // akıllı kadraj baştan
                        if (ilgili("yuz")) { if ("yuz" in sec && k.foto) k = k.copy(yuzOdak = true) else if ("yuz" !in sec) k = k.copy(yuzOdak = false) }   // 4.60
                        // 5.12: Parlak silüet — açıkken yüz turlarında ışık açık ve Parlak silüet; kapatılınca Silüet ışığına döner
                        if (ilgili("parlak")) k.yuzTur?.let { t -> k = k.copy(yuzTur = if ("parlak" in sec) t.copy(vurgu = true, vurguTur = "parlak") else if (t.vurguTur == "parlak") t.copy(vurguTur = "siluet") else t) }
                        k
                    },
                    giris = (if (!ilgili("giris")) p.giris
                        else if ("giris" in sec) p.giris.copy(acik = true, stil = "r_alinti", hareket = "trend", konum = "orta", sureMs = maxOf(p.giris.sureMs, 4000),   // 4.80 (A6): varsayılan stil Kırmızı alıntı
                        baslik = p.giris.baslik.ifBlank { p.ad.ifBlank { "Şefin Doğası" } },
                        bant = p.giris.bant.ifBlank { Tarih.yaz(tarih) + "|Kabataş, Ordu" }) else p.giris.copy(acik = false))   // 4.60: kapattığın madde kapanır
                        .let { g -> if (sadece == null) g.copy(nokta = "nokta" in sec, logoBuyu = "logobuyu" in sec, bokeh = "bokeh" in sec) else g },   // 4.80: açılış efektleri de varsayılanlarda
                    hatirlatici = if (!ilgili("abone")) p.hatirlatici else if ("abone" in sec) p.hatirlatici.copy(acik = true, stil = "kart", anOran = 0.8f, yazi = "Kanalıma abone ol",
                        kucuk = "Yeni videolar için zili aç", dugme = "ABONE OL") else p.hatirlatici.copy(acik = false),
                    kapanis = if (!ilgili("kapanis")) p.kapanis else if ("kapanis" in sec) p.kapanis.copy(acik = true, stil = "cam", sureMs = 5000, yazi = "İzlediğin için teşekkürler!") else p.kapanis.copy(acik = false),
                )
            }
            // 3.61: Yayın › Ayarlar'da saklanan son ayarlar varsa onlar uygulanır (stil, geçiş, logo yeri, kapak, altyazı, renk/filtre/efekt)
            val sk = reelsAyar ?: Ayarlar.sakli(ctx)
            if (sk != null) guncelle(true) { p ->
                p.copy(
                    gecis = if (sadece != null) p.gecis else sk.gecis.copy(logo = p.gecis.logo, logoYol = p.gecis.logoYol, logoSekil = p.gecis.logoSekil, logoPlan = p.gecis.logoPlan, logoAralikSn = p.gecis.logoAralikSn, logoAdet = p.gecis.logoAdet, logoYakala = p.gecis.logoYakala),   // 3.82: logo geçişi korunur
                    giris = if (ilgili("giris") && "giris" in sec) p.giris.copy(stil = sk.giris.stil, hareket = sk.giris.hareket, konum = sk.giris.konum, olcek = sk.giris.olcek,
                        efektSes = sk.giris.efektSes, sesSeviye = sk.giris.sesSeviye, boncuk = sk.giris.boncuk, sureMs = sk.giris.sureMs) else p.giris,
                    hatirlatici = if (ilgili("abone") && "abone" in sec) sk.hatirlatici.copy(acik = true) else p.hatirlatici,
                    kapanis = if (ilgili("kapanis") && "kapanis" in sec) sk.kapanis.copy(acik = true) else p.kapanis,
                    altyaziStil = if (sadece != null) p.altyaziStil else sk.altyaziStil,
                    kapak = if (sadece != null) p.kapak else p.kapak.copy(stil = sk.kapak.stil, konum = sk.kapak.konum, vurgu = sk.kapak.vurgu, boyut = sk.kapak.boyut, canli = sk.kapak.canli, logo = sk.kapak.logo),
                    klipler = if (sadece != null) p.klipler else p.klipler.map { k -> k.copy(renk = sk.renk ?: k.renk, filtre = sk.filtre, filtreGuc = sk.filtreGuc, efekt = sk.efekt, efektGuc = sk.efektGuc) },
                )
            }
            // 4.80 (A2): "Varsayılan yap" ★ ile işaretlenen bölüm değerleri en son uygulanır (yalnız yeni projede / tam uygulamada)
            if (sadece == null) guncelle(true) { p -> VarsayilanYap.uygula(ctx, p) }
            // 3.55: logo varsayılanı — logo yoksa son kullanılan (yoksa en yeni) kütüphane logosu eklenir; konum/boyut/opaklık varsayılana döner
            var logoNotu = ""
            if (ilgili("logo") && "logo" in sec) {
                val mevcut = proje.value.logo
                if (mevcut == null) {
                    val f = withContext(Dispatchers.IO) {
                        runCatching {
                            LogoKutup.yukle()
                            val l = LogoKutup.ogeler.value
                            val k = l.firstOrNull { it.id == sk?.logo?.kutupId } ?: l.firstOrNull { it.id == Varsayilan.sonLogo(ctx) } ?: l.maxByOrNull { it.eklenme }
                            k?.let { kk -> LogoKutup.projeKopyasi(kk)?.let { kk to it } }
                        }.onFailure { Kayit.hata("varsayılan logo", it) }.getOrNull()
                    }
                    if (f != null) guncelle { p -> p.copy(logo = (reelsAyar?.logo ?: Varsayilan.logoAyar(ctx, sk?.logo ?: Logo(yol = ""))).copy(yol = f.second.path, kutupId = f.first.id)) }   // 4.34: son ayarlar (yoksa %12 · %60)   // 3.72: varsayılan %14 · %70
                    else logoNotu = " · logo kütüphanesi boş (Yayın › Logo'dan ekle)"
                } else guncelle { p -> p.copy(logo = p.logo?.let { Varsayilan.logoAyar(ctx, it) }) }   // 4.34   // 3.72: varsayılan %14 · %70
            }
            if (ilgili("logo") && "logo" !in sec && proje.value.logo != null) guncelle { p -> p.copy(logo = null) }   // 4.60: logo kapatıldıysa kaldırılır (geri al ile döner)
            if (ilgili("muzik") && "muzik" in sec && proje.value.muzik == null) { val mt = sk?.muzikTur; if (mt != null) hazirMuzik(mt) else otomatikMuzik() }   // 3.61: saklı tür ya da konuya göre
            // 4.80: tek madde kapatılınca yalnız uygulamanın eklediği hazır müzik kalkar (senin seçtiğin müzik silinmez)
            if (sadece != null && "muzik" in sadece && "muzik" !in sec && proje.value.muzik?.ad?.startsWith("Hazır müzik") == true) muzikKaldir()
            mesgul.value = null
            // 5.12: ışık yeni açılan turlarda kişi hattı henüz aranmadıysa sırayla bulunur
            if (ilgili("parlak") && "parlak" in sec) proje.value.klipler.filter { it.foto && it.yuzTur?.let { t -> t.vurgu && !Siluet.arandi(t) && t.noktalar.isNotEmpty() } == true }
                .forEach { runCatching { siluetIsle(it.id) } }
            val yuzSay = proje.value.klipler.count { it.yuzEtkin }
            if (sadece == null) mesaj.value = "Varsayılan ayarlar uygulandı" + logoNotu + (if (bicimDegisti) " · biçim YouTube 16:9" else "") + if ("yuz" in sec && yuzSay > 0) " · $yuzSay fotoğrafta yüze yaklaşılıyor" else ""
            else sadece.firstOrNull()?.let { a -> val ad = Varsayilan.MADDELER.firstOrNull { it[0] == a }?.get(1) ?: a
                mesaj.value = ad + (if (a in sec) " açık" else " kapalı") + logoNotu + (if (a == "yuz" && a in sec && yuzSay > 0) " · $yuzSay fotoğrafta yüze yaklaşılıyor" else "") }
        }
    }

    fun paketUygula(ad: String) {
        guncelle(true) { p ->
            val g = p.giris.copy(acik = true, baslik = p.giris.baslik.ifBlank { "Ahmet Aşkın" }, alt = p.giris.alt.ifBlank { "Şefin Doğası" })
            when (ad) {
                "reels" -> p.copy(giris = g.copy(stil = "bantlar", sureMs = 3000), gecis = p.gecis.copy(tur = "yakin", sureMs = 500, siyahtanAc = false),
                    hatirlatici = p.hatirlatici.copy(acik = true), kapanis = p.kapanis.copy(acik = true, stil = "cta", sureMs = 5000))
                "sinema" -> p.copy(giris = g.copy(stil = "sinematik", sureMs = 4000), gecis = p.gecis.copy(tur = "siyah", sureMs = 900, siyahtanAc = true),
                    hatirlatici = p.hatirlatici.copy(acik = false), kapanis = p.kapanis.copy(acik = true, stil = "sade", sureMs = 4000))
                else -> p.copy(giris = g.copy(stil = "altbant", sureMs = 3500), gecis = p.gecis.copy(tur = "beyaz", sureMs = 700, siyahtanAc = false),
                    hatirlatici = p.hatirlatici.copy(acik = false), kapanis = p.kapanis.copy(acik = true, stil = "cta", sureMs = 5000))
            }
        }
        mesaj.value = "Paket uygulandı"
    }

    // ---------- altyazı ----------
    val seciliAltyazi = MutableStateFlow<String?>(null)

    fun altyaziEkle() {
        val p = proje.value
        if (p.toplamMs <= 0) return
        val a = anlik().coerceIn(0, (p.toplamMs - 500).coerceAtLeast(0))
        val y = Altyazi(basMs = a, sonMs = (a + 3000).coerceAtMost(p.toplamMs), metin = "")
        guncelle { it.copy(altyazilar = (it.altyazilar + y).sortedBy { s -> s.basMs }) }
        seciliAltyazi.value = y.id
    }

    fun altyaziHerKlibe() {
        var bas = 0L
        val pp = proje.value
        val yeni = pp.klipler.indices.map { i -> val d = pp.zKlip(i).sureMs; Altyazi(basMs = bas, sonMs = bas + d, metin = pp.klipler[i].yazi?.metin ?: "").also { bas += d } }
        guncelle { it.copy(altyazilar = (it.altyazilar + yeni).sortedBy { s -> s.basMs }) }
        mesaj.value = "${yeni.size} satır eklendi"
    }

    fun altyaziDegis(id: String, f: (Altyazi) -> Altyazi) = guncelle { p -> p.copy(altyazilar = p.altyazilar.map { if (it.id == id) f(it) else it }.sortedBy { it.basMs }) }
    fun altyaziSil(id: String) = guncelle { p -> p.copy(altyazilar = p.altyazilar.filter { it.id != id }) }
    // 5.65: çizelgede altyazı — taşı, uçtan kısalt/uzat, böl, çoğalt (kurallar AltyaziYer'de)
    /** Yazı değişince kelime zamanları (kelime vurgulu görünüm) yeni kelimelere eşit dağıtılır. */
    fun altyaziYaz(id: String, m: String) = altyaziDegis(id) { a -> val k = m.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (m == a.metin) a else if (a.kelimeler.isEmpty() || k.isEmpty()) a.copy(metin = m, kelimeler = emptyList())
        else { val s = ((a.sonMs - a.basMs) / k.size).coerceAtLeast(1); a.copy(metin = m, kelimeler = k.mapIndexed { j, w -> Kelime(a.basMs + j * s, a.basMs + (j + 1) * s, w) }) } }
    fun altyaziTasi(id: String, bas: Long) {
        val l = proje.value.altyazilar; val y = AltyaziYer.tasi(l, id, bas, proje.value.toplamMs); if (y == l) return
        guncelle(yapi = false) { it.copy(altyazilar = y) }
        val b = y.firstOrNull { it.id == id }?.basMs ?: return
        if (kotlin.math.abs(b - bas.coerceAtLeast(0)) > 400) mesaj.value = "Orada yer yok · en yakın boş yere kondu"
    }
    fun altyaziUc(id: String, yan: Int, ms: Long) { val l = proje.value.altyazilar; val y = AltyaziYer.uc(l, id, yan, ms, proje.value.toplamMs); if (y != l) guncelle { it.copy(altyazilar = y) } }
    fun altyaziBol(id: String) { val p = proje.value; val y = AltyaziYer.bol(p.altyazilar, id, anlik(), yeniId())
        if (y == null) mesaj.value = "Bölmek için oynatıcıyı altyazının içine getir" else guncelle { it.copy(altyazilar = y) } }
    fun altyaziCogalt(id: String) { val p = proje.value; val yeni = yeniId(); val y = AltyaziYer.cogalt(p.altyazilar, id, p.toplamMs, yeni)
        if (y == null) mesaj.value = "Çoğaltmak için boş yer yok" else { guncelle { it.copy(altyazilar = y) }; seciliAltyazi.value = yeni } }
    fun altyaziTumunuSil() = guncelle { it.copy(altyazilar = emptyList()) }

    /** 3.49: toplu düzeltme — her satır sırayla bir altyazıya yazılır (zamanlar korunur); kelime zamanları satır süresine eşit dağıtılır. */
    fun altyaziTopluYaz(metin: String) {
        val satir = metin.replace("\r", "").split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val l = proje.value.altyazilar
        if (satir.isEmpty() || l.isEmpty()) { uyari.value = "Yapıştırılacak satır ya da altyazı yok."; return }
        guncelle { p -> p.copy(altyazilar = p.altyazilar.mapIndexed { i, a ->
            val y = satir.getOrNull(i) ?: return@mapIndexed a
            val k = y.split(Regex("\\s+")).filter { it.isNotEmpty() }
            val d = ((a.sonMs - a.basMs) / k.size.coerceAtLeast(1)).coerceAtLeast(1)
            a.copy(metin = y, kelimeler = if (a.kelimeler.isEmpty()) emptyList() else k.mapIndexed { j, w -> Kelime(a.basMs + j * d, a.basMs + (j + 1) * d, w) })
        }) }
        mesaj.value = if (satir.size == l.size) "${l.size} satır düzeltildi" else "Satır sayısı farklı: ${satir.size} yapıştırıldı, ${l.size} altyazı var — sırayla yazıldı"
    }
    fun altyaziStilDegis(f: (AltyaziStil) -> AltyaziStil) = guncelle { it.copy(altyaziStil = f(it.altyaziStil)) }

    private fun srtZaman(ms: Long): String = String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, ms % 1000)

    fun srt(): String = proje.value.altyazilar.filter { it.metin.isNotBlank() }.withIndex()
        .joinToString("\n") { (i, a) -> "${i + 1}\n${srtZaman(a.basMs)} --> ${srtZaman(a.sonMs)}\n${a.metin}\n" }

    fun srtYukle(u: Uri) {
        kapsam.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val metin = ctx.contentResolver.openInputStream(u)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                    val zaman = Regex("(\\d+):(\\d+):(\\d+)[,.](\\d+)\\s*-->\\s*(\\d+):(\\d+):(\\d+)[,.](\\d+)")
                    fun ms(g: List<String>, o: Int) = g[o].toLong() * 3600000 + g[o + 1].toLong() * 60000 + g[o + 2].toLong() * 1000 + g[o + 3].padEnd(3, '0').take(3).toLong()
                    metin.replace("\r", "").split(Regex("\\n\\s*\\n")).mapNotNull { blok ->
                        val satirlar = blok.trim().lines()
                        val zi = satirlar.indexOfFirst { zaman.containsMatchIn(it) }
                        if (zi < 0) null else {
                            val g = zaman.find(satirlar[zi])!!.groupValues
                            Altyazi(basMs = ms(g, 1), sonMs = ms(g, 5), metin = satirlar.drop(zi + 1).joinToString("\n").trim())
                        }
                    }
                }
            }
            r.onSuccess { l ->
                if (l.isEmpty()) uyari.value = "Dosyada SRT altyazı bulunamadı."
                else { guncelle { it.copy(altyazilar = (it.altyazilar + l).sortedBy { s -> s.basMs }) }; mesaj.value = "${l.size} satır yüklendi" }
            }.onFailure { uyari.value = "SRT okunamadı: ${it.message}" }
        }
    }

    // ---------- kapak ----------
    val kapakResmi = MutableStateFlow<android.graphics.Bitmap?>(null)
    private var kapakIs: Job? = null

    fun kapakDegis(f: (Kapak) -> Kapak) { guncelle { it.copy(kapak = f(it.kapak)) }; kapakCiz() }

    /** Önizlemedeki anı kapak karesi yapar. */
    /** 5.39 (Ahmet: "Katmanlar'dan ekrandaki görüntüyü kapak yap; yazıları, stili ve o anı kapağa götür"):
     *  oynatıcının olduğu anın karesi + o anda ekranda görünen yazılar (yazı katmanları, giriş başlığı) + ilk yazının biçimi. */
    /** 5.54: giriş başlığı kapağa — ekranda başlık görünüyorsa o andaki kare, görünmüyorsa başlığın tam göründüğü an. */
    fun kapakGiristen() {
        val p = proje.value; val (a, b) = Zaman.girisAralik(p); val t = anlik()
        kapakBuradan(if (t in a until b) t else ((a + b) / 2).coerceAtLeast(0))
    }
    fun kapakBuradan(an: Long? = null) {
        val p = proje.value; if (p.klipler.isEmpty()) return
        val t = (an ?: anlik()).coerceIn(0, (p.klipMs - 1).coerceAtLeast(0))
        var b = 0L; var i = p.klipler.lastIndex
        for (j in p.klipler.indices) { val d = p.zKlip(j).sureMs; if (t < b + d) { i = j; break }; b += d }
        if (i == p.klipler.lastIndex && t >= b + p.zKlip(i).sureMs) b = baslangic(i)
        val k = p.klipler[i]
        val yerel = ((t - b).coerceAtLeast(0) * k.hiz).toLong()
        val yazilar = p.katmanlar.filter { it.tur == "metin" && !it.gizli && t >= it.basMs && t < it.sonMs && it.metin.isNotBlank() }.sortedBy { it.y }
        val giris = if (p.giris.acik) Zaman.girisAralik(p).let { (a, c) -> t in a until c } else false
        val satirlar = if (giris) listOf(p.giris.baslik) else yazilar.map { it.metin.trim() }
        val ilk = yazilar.firstOrNull()
        // 5.40 (Ahmet: "ekrandaki yazı şablonuyla birlikte kapağa geç"): ekrandaki şablon (Reels r_* stilleri) kapağa aynen geçer
        kapakDegis { kp ->
            var y = kp.copy(kaynakUri = k.uri, kaynakMs = if (k.foto) 0 else k.basMs + yerel, kaynakFoto = k.foto)
            if (satirlar.any { it.isNotBlank() }) y = y.yerSifir()   // 5.55: yeni aktarılan yazı kendi yerinde başlar
            if (!giris && satirlar.any { it.isNotBlank() }) y = y.copy(yazi = satirlar.filter { it.isNotBlank() }.joinToString("\n"))
            when {
                // 5.54: başlık kapağa ekrandaki çizimin aynısıyla geçer (bütün giriş stilleri, klasikler dahil)
                giris -> y = y.copy(stil = "giris", giris = p.giris, yazi = p.giris.baslik.split('|').joinToString("\n") { it.trim() }.trim(),
                    bant = p.giris.bant.split('|').map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n"),
                    konum = p.giris.konum, boyut = 0.11f)
                ilk != null && ilk.stil.startsWith("r_") -> y = y.copy(stil = ilk.stil,
                    bant = ilk.alt.split('|').map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n"),
                    konum = when { ilk.y < 0.38f -> "ust"; ilk.y > 0.62f -> "alt"; else -> "orta" })
                ilk != null -> y = y.copy(
                    stil = when { ilk.stil == "altbant" -> "bant"; ilk.kutu -> "kutulu"; else -> "kalin" },
                    vurgu = if (ilk.renk != 0xFFFFFFFFL) ilk.renk else kp.vurgu,
                    konum = when { ilk.y < 0.38f -> "ust"; ilk.y > 0.62f -> "alt"; else -> "orta" })
            }
            y
        }
        mesaj.value = if (satirlar.isEmpty()) "Kapak karesi alındı · ${sureYaz(t)}" else "Kapak: ${sureYaz(t)} karesi ve ekrandaki yazı alındı"
    }

    fun kapakKareSec() {
        val p = proje.value
        val i = player.currentMediaItemIndex
        val k = p.klipler.getOrNull(i) ?: p.klipler.lastOrNull() ?: return
        val yerel = if (i < p.klipler.size) player.currentPosition.coerceAtLeast(0) else 0L
        kapakDegis { it.copy(kaynakUri = k.uri, kaynakMs = if (k.foto) 0 else k.basMs + yerel, kaynakFoto = k.foto) }
        mesaj.value = "Kapak karesi seçildi"
    }

    private fun kapakKaynak(kp: Kapak): android.graphics.Bitmap? {
        if (kp.kaynakUri.isEmpty()) return null
        val u = Uri.parse(kp.kaynakUri)
        return if (kp.kaynakFoto) Medya.ornekleCoz(File(u.path ?: ""), 1920) else Medya.kareTam(ctx, u, kp.kaynakMs, 1920)
    }

    /** 3.58: Kapak › Stil önizlemeleri için küçük kaynak kare (seçili kapak karesi; yoksa null = degrade zemin). */
    suspend fun kapakKaynakKucuk(): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        runCatching { kapakKaynak(proje.value.kapak)?.let { b ->
            val o = 480f / maxOf(b.width, b.height)
            if (o < 1f) android.graphics.Bitmap.createScaledBitmap(b, (b.width * o).toInt().coerceAtLeast(1), (b.height * o).toInt().coerceAtLeast(1), true) else b
        } }.getOrNull()
    }

    fun kapakCiz() {
        kapakIs?.cancel()
        kapakIs = kapsam.launch {
            delay(150)
            val p = proje.value
            val b = withContext(Dispatchers.Default) {
                runCatching {
                    val (w, h) = Cizim.kapakBoyut(p.bicim)
                    val olc = 640f / maxOf(w, h)
                    Cizim.kapak(p.kapak.copy(), kapakKaynak(p.kapak), p.logo, (w * olc).toInt(), (h * olc).toInt())
                }.getOrNull()
            }
            kapakResmi.value = b
        }
    }

    /** 5.55: parmakla taşırken anında görünsün diye kapak iki kat: zemin ve (kendi yerindeki) yazı. */
    class KapakKatman(val zemin: android.graphics.Bitmap, val yazi: android.graphics.Bitmap, val sinir: android.graphics.RectF)
    suspend fun kapakKatman(kp: Kapak): KapakKatman? = withContext(Dispatchers.IO) {
        if (kp.yazi.isBlank()) return@withContext null
        runCatching {
            val p = proje.value; val (w, h) = Cizim.kapakBoyut(p.bicim); val o = 640f / maxOf(w, h); val t = kp.yerSifir()
            val sinir = Cizim.kapakSinir(t, w, h) ?: return@runCatching null
            val y = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            Cizim.kapakYaziCiz(android.graphics.Canvas(y), t, w, h)
            KapakKatman(Cizim.kapak(t, kapakKaynak(t), p.logo, (w * o).toInt(), (h * o).toInt(), yazili = false), y, sinir)
        }.onFailure { Kayit.hata("kapak katman", it) }.getOrNull()
    }
    /** Dokuz hazır yer. Sola/sağa yaslanan geniş yazı (karenin %60'ından geniş) %55'e küçülür; yoksa yana kayacak yeri kalmaz. */
    fun kapakYerSec(yer: String) {
        kapsam.launch {
            val p = proje.value; val (w, h) = Cizim.kapakBoyut(p.bicim)
            val s = withContext(Dispatchers.Default) { runCatching { Cizim.kapakSinir(p.kapak, w, h) }.getOrNull() }
            if (s == null) { mesaj.value = "Önce kapak yazısı yaz"; return@launch }
            val yanda = yer.endsWith("sol") || yer.endsWith("sag"); val en = s.width() * p.kapak.olcek
            kapakDegis { it.copy(yer = yer, ofsX = 0f, ofsY = 0f, olcek = if (yanda && en > 0.6f) 0.55f / s.width() else it.olcek) }
        }
    }

    fun kapakKaydet() {
        kapsam.launch {
            mesgul.value = "Kapak kaydediliyor…"
            val p = proje.value
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val (w, h) = Cizim.kapakBoyut(p.bicim)
                    val b = Cizim.kapak(p.kapak, kapakKaynak(p.kapak), p.logo, w, h)
                    val ad = p.ad.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(60) + "_kapak_" +
                        java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date()) + ".jpg"
                    Medya.resimKaydet(ctx, b, ad)
                }
            }
            mesgul.value = null
            r.onSuccess { mesaj.value = "Kapak kaydedildi: Galeri › Pictures/Stüdyo\nYouTube'a yüklerken “Küçük resim” olarak seç" }.onFailure { Kayit.hata("kapak", it); uyari.value = "Kapak kaydedilemedi: ${it.message}" }
        }
    }

    /** Netlik (Laplace varyansı) ve pozlamaya göre kapak için en iyi kareleri önerir. */
    val kapakOnerileri = MutableStateFlow<List<Pair<Kapak, android.graphics.Bitmap>>>(emptyList())
    val kapakOneriHazirlaniyor = MutableStateFlow(false)

    private fun kareSkoru(b: android.graphics.Bitmap): Float {
        val k = Medya.olcekle(b, 160)
        val w = k.width; val h = k.height
        val px = IntArray(w * h); k.getPixels(px, 0, w, 0, 0, w, h)
        val g = FloatArray(w * h) { i -> val c = px[i]; (c shr 16 and 255) * 0.299f + (c shr 8 and 255) * 0.587f + (c and 255) * 0.114f }
        var ort = 0f; for (v in g) ort += v; ort /= g.size
        var t = 0.0; var t2 = 0.0; var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val l = (4 * g[i] - g[i - 1] - g[i + 1] - g[i - w] - g[i + w]).toDouble()
            t += l; t2 += l * l; n++
        }
        val varyans = if (n > 0) (t2 / n - (t / n) * (t / n)).toFloat() else 0f
        val poz = (1f - kotlin.math.abs(ort - 125f) / 150f).coerceIn(0.15f, 1f)
        return varyans * poz
    }

    fun kapakOneriHazirla() {
        if (kapakOneriHazirlaniyor.value) return
        kapakOneriHazirlaniyor.value = true
        kapsam.launch {
            val p = proje.value
            // 5.52 (Ahmet: "öneride farklı giriş başlığı yazısı da üstünde olsun"): her karede ayrı başlık + ayrı stil; "Yeniden ara" sıradakilere geçer
            val tur = konuTur ?: runCatching { MuzikSecici.konudanTur(ctx, p) }.getOrDefault("huzur").also { konuTur = it }
            val basliklar = KonuOneri.kapakBasliklari(tur); val kay = kapakOneriSira
            val kendi = p.giris.baslik.trim().takeIf { p.giris.acik && it.isNotEmpty() && kay == 0 }   // ilk öneride projenin kendi giriş başlığı
            kapakOneriSira += 6
            val l = withContext(Dispatchers.IO) {
                val adaylar = ArrayList<Triple<Kapak, android.graphics.Bitmap, Float>>()
                val kl = p.klipler
                val adim = maxOf(1, kl.size / 12)
                for (i in kl.indices step adim) {
                    val k = kl[i]
                    val anlar = if (k.foto) listOf(0L) else listOf(0.3f, 0.6f).map { k.basMs + (k.sureMs * it).toLong() }
                    for (an in anlar) {
                        val b = try {
                            if (k.foto) Medya.ornekleCoz(File(Uri.parse(k.uri).path ?: ""), 480) else Medya.kare(ctx, Uri.parse(k.uri), an, 480)
                        } catch (e: Exception) { null } ?: continue
                        adaylar += Triple(p.kapak.copy(kaynakUri = k.uri, kaynakMs = if (k.foto) 0 else an, kaynakFoto = k.foto), b, kareSkoru(b))
                    }
                }
                val (w, h) = Cizim.kapakBoyut(p.bicim); val olc = 640f / maxOf(w, h)
                adaylar.sortedByDescending { it.third }.take(6).mapIndexedNotNull { n, a ->
                    val stil = KAPAK_ONERI_STIL[(n + kay / 6) % KAPAK_ONERI_STIL.size]
                    val yazi = if (n == 0 && kendi != null) kendi.replace('|', '\n') else KonuOneri.ikiSatir(basliklar[(n + kay) % basliklar.size])
                    val kp = a.first.copy(yazi = yazi, stil = stil)
                    runCatching { kp to Cizim.kapak(kp, a.second, p.logo, (w * olc).toInt(), (h * olc).toInt()) }.onFailure { Kayit.hata("kapak önerisi", it) }.getOrNull()
                }
            }
            kapakOnerileri.value = l
            kapakOneriHazirlaniyor.value = false
            if (l.isEmpty()) uyari.value = "Kapak önerisi çıkarılamadı."
        }
    }

    private var kapakOneriSira = 0
    private val KAPAK_ONERI_STIL = listOf("r_firca", "kalin", "r_firca_k2", "kutulu", "r_cuma", "bant")
    /** yaziyla = önerinin başlığı ve stili de kapağa geçer; değilse yalnız kare (kapaktaki yazı ve stil kalır). */
    fun kapakOneriSec(k: Kapak, yaziyla: Boolean = true) {
        kapakDegis { it.copy(kaynakUri = k.kaynakUri, kaynakMs = k.kaynakMs, kaynakFoto = k.kaynakFoto).let { y -> if (yaziyla) y.copy(yazi = k.yazi, stil = k.stil) else y } }
        mesaj.value = if (yaziyla) "Kapak seçildi · geri al ile döner" else "Kapak karesi seçildi"
    }
    /** 5.52: önerinin büyük, net hali (kaynak kare tam boy okunur). */
    suspend fun kapakOneriBuyuk(k: Kapak): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        val p = proje.value; val (w, h) = Cizim.kapakBoyut(p.bicim)
        runCatching { Cizim.kapak(k, kapakKaynak(k), p.logo, w, h) }.getOrNull()
    }

    /** 3.70: seçili klibin hızı (0,25×–4×). Video klip bir kez işlenir (HizIsleyici); 1× = özgün dosya ve aralık geri gelir. */
    fun klipHiz(h: Float) {
        val p0 = proje.value
        val k = p0.klipler.getOrNull(secili.value) ?: return
        if (k.foto) { uyari.value = "Fotoğrafta hız yok; ekranda kalma süresini Katmanlar'da klibin kenarından ayarla."; return }
        if (kotlin.math.abs(h - k.hiz) < 0.01f) return
        val ozgun = k.asilUri.isEmpty()
        // 4.72: kaynak her zaman döndürülmemiş dosya; döndürme (k.don) hızla birlikte aynı işlemde yeniden uygulanır
        val aUri = if (ozgun) k.donKaynak.ifEmpty { k.uri } else k.asilUri
        val aBas = if (ozgun) k.basMs else k.asilBasMs
        val aSon = if (ozgun) k.sonMs else k.asilSonMs
        val aKay = if (ozgun) k.kaynakSureMs else k.asilKaynakSureMs
        if (kotlin.math.abs(h - 1f) < 0.01f) {
            if (ozgun) return
            if (k.don != 0) {   // 4.72: döndürülmüş hızlı klip 1×'e dönünce döndürme korunur (özgün tam dosya döndürülür)
                kapsam.launch {
                    player.pause()
                    mesgul.value = "Hız: normal (1×) · döndürme korunuyor…"
                    val r = runCatching { dosyaIsle(aUri, 0, -1, 1f, k.sesVar, k.don) { pr -> mesgul.value = "Hız: normal (1×) · döndürme korunuyor %$pr" } }
                    val f = r.getOrNull()
                    if (f == null) { mesgul.value = null; r.exceptionOrNull()?.let { Kayit.hata("klip hızı 1×", it) }; uyari.value = "Hız geri alınamadı: ${HizIsleyici.neden(r.exceptionOrNull())}"; return@launch }
                    val u = Uri.fromFile(f)
                    val b = withContext(Dispatchers.IO) { runCatching { Medya.incele(ctx, u) }.getOrNull() }
                    mesgul.value = null
                    guncelle(true) { p -> p.copy(klipler = p.klipler.map { if (it.id != k.id) it else it.copy(uri = u.toString(), basMs = aBas, sonMs = aSon, kaynakSureMs = aKay, arkada = it.arkada?.sifirla(),
                        gen = b?.gen?.takeIf { g -> g > 0 } ?: it.gen, yuk = b?.yuk?.takeIf { y -> y > 0 } ?: it.yuk,
                        hiz = 1f, asilUri = "", asilBasMs = 0, asilSonMs = 0, asilKaynakSureMs = 0, donKaynak = aUri) }) }
                    mesaj.value = "Hız: normal (1×)"
                }
                return
            }
            guncelle(true) { p -> p.copy(klipler = p.klipler.map { if (it.id != k.id) it else it.copy(uri = aUri, basMs = aBas, sonMs = aSon, kaynakSureMs = aKay, arkada = it.arkada?.sifirla(),
                hiz = 1f, asilUri = "", asilBasMs = 0, asilSonMs = 0, asilKaynakSureMs = 0) }) }
            mesaj.value = "Hız: normal (1×)"
            return
        }
        kapsam.launch {
            player.pause()
            mesgul.value = "Hız uygulanıyor (${HizIsleyici.yaz(h)})…"
            val r = runCatching { dosyaIsle(aUri, aBas, aSon, h, k.sesVar, k.don) { pr -> mesgul.value = "Hız uygulanıyor (${HizIsleyici.yaz(h)}) %$pr" } }
            val f = r.getOrNull()
            if (f == null) {
                mesgul.value = null
                r.exceptionOrNull()?.let { Kayit.hata("klip hızı", it) }
                uyari.value = "Hız uygulanamadı: ${HizIsleyici.neden(r.exceptionOrNull())}"
                return@launch
            }
            val u = Uri.fromFile(f)
            val b = withContext(Dispatchers.IO) { runCatching { Medya.incele(ctx, u) }.getOrNull() }
            mesgul.value = null
            val sure = b?.sureMs?.takeIf { it > 0 } ?: ((aSon - aBas) / h).toLong().coerceAtLeast(100)
            val takipVardi = k.takip != null
            guncelle(true) { p -> p.copy(klipler = p.klipler.map { if (it.id != k.id) it else it.copy(uri = u.toString(), basMs = 0, sonMs = sure, kaynakSureMs = sure,
                hiz = h, takip = null, arkada = it.arkada?.sifirla(), asilUri = aUri, asilBasMs = aBas, asilSonMs = aSon, asilKaynakSureMs = aKay, donKaynak = "") }) }
            mesaj.value = "Hız: ${HizIsleyici.yaz(h)} · süre ${sureOndalik(sure)}" + if (takipVardi) " · takip yazısını yeniden seç" else ""
        }
    }

    // ---------- 4.72: klip döndürme ----------
    /** Seçili klibi saat yönünde [derece]ye (0 · 90 · 180 · 270; 0 = özgün) döndürür. KÖK TASARIM (hızdaki gibi): döndürme zaman çizgisine,
     *  önizlemeye, kadraja, katmanlara hesap olarak girmez; klip BİR KEZ döndürülmüş dosyaya işlenir ve her yer onu normal klip görür.
     *  Özgün dosya silinmez (donKaynak / asilUri) — 0° özgüne döner, döndürme üst üste binmez (her seferinde özgünden). */
    fun klipDondur(derece: Int) {
        val k = proje.value.klipler.getOrNull(secili.value) ?: return
        dondurIs?.cancel()
        dondurIs = kapsam.launch { if (dondurIsle(k.id, derece, "")) mesaj.value = "Döndürüldü: ${donAdi(derece)}" }
    }
    /** ✓✓ Bütün kliplere: aynı açı sırayla her klibe (fotoğraf anında, video işlenir). Vazgeç ile durur. */
    fun tumunuDondur(derece: Int) {
        val ids = proje.value.klipler.map { it.id }
        dondurIs?.cancel()
        dondurIs = kapsam.launch {
            var n = 0
            for ((i, id) in ids.withIndex()) { if (!dondurIsle(id, derece, "${i + 1}/${ids.size}")) break; n++ }
            if (n > 0) mesaj.value = "$n klip döndürüldü: ${donAdi(derece)}"
        }
    }
    private var dondurIs: Job? = null
    fun donAdi(d: Int): String = when (((d % 360) + 360) % 360) { 90 -> "90° sağa"; 180 -> "180° (ters)"; 270 -> "90° sola"; else -> "özgün" }

    private suspend fun dondurIsle(id: String, derece: Int, sira: String): Boolean {
        val d = ((derece % 360) + 360) % 360
        val k = proje.value.klipler.firstOrNull { it.id == id } ?: return false
        if (d == k.don) return true
        player.pause()
        val ek = if (sira.isNotEmpty()) " · $sira" else ""
        mesgul.value = "Döndürülüyor (${donAdi(d)})$ek…"
        mesgulIptal.value = { dondurIs?.cancel() }
        try {
            if (k.foto) {
                val kaynak = k.donKaynak.ifEmpty { k.uri }
                val (u, g, y) = withContext(Dispatchers.IO) { if (d == 0) DondurIsleyici.olcu(ctx, kaynak) else DondurIsleyici.foto(ctx, kaynak, d) }
                val od = withContext(Dispatchers.IO) { runCatching { Yuz.bul(u) }.getOrNull() }
                val turVardi = k.yuzTur != null
                // yüz, odak, yüz turu ve takip noktaları eski yöne göreydi: yeniden bulunur / sıfırlanır
                guncelle(true) { p -> p.copy(klipler = p.klipler.map { if (it.id != id) it else odakla(it.copy(uri = u, gen = g, yuk = y, don = d, donKaynak = if (d == 0) "" else kaynak,
                    yuzTur = null, yuzGizle = null, takip = null, arkada = it.arkada?.sifirla(), yol = emptyList(), odakSecX = -1f, odakSecY = -1f, kayX = 0f, kayY = 0f), od) }) }
                if (turVardi) uyari.value = "Fotoğraf döndürüldü; yüz turu eski yöne göreydi, kaldırıldı. Nesne › Yüzler'den yeniden kurabilirsin."
            } else {
                val hizli = k.asilUri.isNotEmpty()
                val kaynak = if (hizli) k.asilUri else k.donKaynak.ifEmpty { k.uri }
                if (!hizli && d == 0) {
                    val b = withContext(Dispatchers.IO) { runCatching { Medya.incele(ctx, Uri.parse(kaynak)) }.getOrNull() }
                    guncelle(true) { p -> p.copy(klipler = p.klipler.map { if (it.id != id) it else it.copy(uri = kaynak, don = 0, donKaynak = "", takip = null, arkada = it.arkada?.sifirla(), yol = emptyList(),
                        gen = b?.gen?.takeIf { g -> g > 0 } ?: (if (it.don % 180 != 0) it.yuk else it.gen), yuk = b?.yuk?.takeIf { y -> y > 0 } ?: (if (it.don % 180 != 0) it.gen else it.yuk), kayX = 0f, kayY = 0f) }) }
                } else {
                    val f = if (hizli) dosyaIsle(kaynak, k.asilBasMs, k.asilSonMs, k.hiz, k.sesVar, d) { pr -> mesgul.value = "Döndürülüyor (${donAdi(d)})$ek %$pr" }
                        else dosyaIsle(kaynak, 0, -1, 1f, k.sesVar, d) { pr -> mesgul.value = "Döndürülüyor (${donAdi(d)})$ek %$pr" }
                    val u = Uri.fromFile(f)
                    val b = withContext(Dispatchers.IO) { runCatching { Medya.incele(ctx, u) }.getOrNull() }
                    val ters = (d - k.don) % 180 != 0
                    guncelle(true) { p -> p.copy(klipler = p.klipler.map { if (it.id != id) it else {
                        // 5.70: hızlı 8K klip 4K'ya işlenir; klipte özgün ölçü tutulur (1×'e dönünce özgün dosya geri gelir)
                        val bo = b?.takeIf { _ -> !(hizli && minOf(it.gen, it.yuk) > 2160) }
                        val g = bo?.gen?.takeIf { x -> x > 0 } ?: (if (ters) it.yuk else it.gen); val y = bo?.yuk?.takeIf { x -> x > 0 } ?: (if (ters) it.gen else it.yuk)
                        if (hizli) { val sure = b?.sureMs?.takeIf { x -> x > 0 } ?: it.sonMs
                            it.copy(uri = u.toString(), basMs = 0, sonMs = sure, kaynakSureMs = sure, gen = g, yuk = y, don = d, donKaynak = "", takip = null, arkada = it.arkada?.sifirla(), yol = emptyList(), kayX = 0f, kayY = 0f) }
                        else { val tam = b?.sureMs?.takeIf { x -> x > 0 } ?: it.kaynakSureMs
                            it.copy(uri = u.toString(), kaynakSureMs = tam, sonMs = it.sonMs.coerceAtMost(tam), basMs = it.basMs.coerceAtMost((tam - 100).coerceAtLeast(0)),
                                gen = g, yuk = y, don = d, donKaynak = kaynak, takip = null, arkada = it.arkada?.sifirla(), yol = emptyList(), kayX = 0f, kayY = 0f) }
                    } }) }
                }
                val kk = proje.value.klipler.firstOrNull { it.id == id }
                if (kk != null) { val od = withContext(Dispatchers.IO) { runCatching { odakBul(kk) }.getOrNull() }
                    guncelle(false) { p -> p.copy(klipler = p.klipler.map { if (it.id != id) it else odakla(it, od) }) } }
            }
            kaydetSimdi(false)
            return true
        } catch (e: kotlinx.coroutines.CancellationException) {
            mesaj.value = "Döndürme durduruldu"; throw e
        } catch (e: Throwable) {
            Kayit.hata("döndür", e); uyari.value = "Döndürülemedi: ${HizIsleyici.neden(e)}"; return false
        } finally {
            mesgul.value = null; mesgulIptal.value = null
        }
    }

    // ---------- 3.70: kayıtlı ayarlarım (adlı görünüm ayarları; başka projede tek dokunuş) ----------
    val kayitliAyarlar = MutableStateFlow(Ayarlar.kayitlilar(ctx))
    fun kayitliKaydet(ad: String) {
        Ayarlar.kayitliEkle(ctx, ad.trim().ifBlank { "Ayarlarım" }, proje.value, proje.value.klipler.getOrNull(secili.value))
        kayitliAyarlar.value = Ayarlar.kayitlilar(ctx); mesaj.value = "Kaydedildi: ${ad.trim().ifBlank { "Ayarlarım" }}"
    }
    fun kayitliSil(ad: String) { Ayarlar.kayitliSil(ctx, ad); kayitliAyarlar.value = Ayarlar.kayitlilar(ctx) }
    fun kayitliUygula(ad: String, sk: SakliAyar) {
        guncelle(true) { p ->
            p.copy(
                gecis = sk.gecis.copy(logo = p.gecis.logo, logoYol = p.gecis.logoYol, logoSekil = p.gecis.logoSekil, logoPlan = p.gecis.logoPlan, logoAralikSn = p.gecis.logoAralikSn, logoAdet = p.gecis.logoAdet, logoYakala = p.gecis.logoYakala),   // 3.82: logo geçişi korunur
                giris = p.giris.copy(acik = sk.giris.acik, stil = sk.giris.stil, hareket = sk.giris.hareket, konum = sk.giris.konum, olcek = sk.giris.olcek,
                    efektSes = sk.giris.efektSes, sesSeviye = sk.giris.sesSeviye, boncuk = sk.giris.boncuk, sureMs = sk.giris.sureMs),
                hatirlatici = sk.hatirlatici, kapanis = sk.kapanis, altyaziStil = sk.altyaziStil,
                kapak = p.kapak.copy(stil = sk.kapak.stil, konum = sk.kapak.konum, vurgu = sk.kapak.vurgu, boyut = sk.kapak.boyut, canli = sk.kapak.canli, logo = sk.kapak.logo),
                logo = p.logo?.let { l -> sk.logo?.let { s -> l.copy(konum = s.konum, boyut = s.boyut, opaklik = s.opaklik, x = -1f, y = -1f) } ?: l },
                klipler = p.klipler.map { k -> k.copy(renk = sk.renk, filtre = sk.filtre, filtreGuc = sk.filtreGuc, efekt = sk.efekt, efektGuc = sk.efektGuc) },
            )
        }
        if (proje.value.muzik == null) sk.muzikTur?.let { hazirMuzik(it) }
        mesaj.value = "Uygulandı: $ad"
    }

    /** 3.63: Kapak düzenleyici › İçe aktar — galeriden bir fotoğraf kapak zemini olur (uygulamaya kopyalanır; kaynak silinse de kalır). */
    fun kapakIceAktar(u: Uri) {
        kapsam.launch {
            mesgul.value = "Fotoğraf hazırlanıyor…"
            val r = withContext(Dispatchers.IO) { runCatching { Medya.fotoHazirla(ctx, u) } }
            mesgul.value = null
            val f = r.getOrNull()
            if (f == null) { r.exceptionOrNull()?.let { Kayit.hata("kapak içe aktar", it) }; uyari.value = "Fotoğraf açılamadı."; return@launch }
            kapakDegis { it.copy(kaynakUri = Uri.fromFile(f.first).toString(), kaynakMs = 0, kaynakFoto = true) }
            mesaj.value = "Kapak fotoğrafı içe aktarıldı"
        }
    }

    // ---------- takip eden yazı ----------
    val takipSecimde = MutableStateFlow(false)
    /** 4.95: takip yazısı paneli açık — önizlemede yazı parmakla taşınabilir. */
    val takipPaneli = MutableStateFlow(false)
    val takipIlerleme = MutableStateFlow<Float?>(null)
    private var takipIs: Job? = null
    // ---------- 5.83: takip resmi ----------
    /** Metin › Takip sayfası: yazi | resim. */
    val takipSekme = MutableStateFlow("yazi")
    /** Nokta seçimi bu resim için yapılıyor (null = takip yazısı için). */
    val takipResimId = MutableStateFlow<String?>(null)
    /** İzleme sürüyor: resmin kimliği ve ilerleme. Yazının izlemesinden ayrıdır; ikisi aynı anda sürebilir. */
    val resimIlerleme = MutableStateFlow<Pair<String, Float>?>(null)
    private var resimIs: Job? = null
    /** Bekleyen takip noktası seçiminden çıkar (5.85). */
    fun secimKapat() { takipSecimde.value = false; takipResimId.value = null }
    fun resimNoktaSec(id: String) { seciliNesne.value = id; takipSecAc(); takipResimId.value = id }
    fun resimIptal() { val id = resimIlerleme.value?.first; resimIs?.cancel(); resimIlerleme.value = null; if (id != null) nesneSabitle(id) }

    /** Ekranda dokunulan nokta (i. klibin kaynak karesinde 0…1): resim o noktaya yapışır. Daha önce yerleştirilmiş resim göründüğü yerde kalır, yeni resim noktanın üstüne oturur. */
    private fun resimYapistir(id: String, i: Int, x: Float, y: Float) {
        val p = proje.value; val k = p.klipler.getOrNull(i) ?: return; val n = p.nesneler.firstOrNull { it.id == id } ?: return
        if (k.foto) { uyari.value = "Takip yalnız videolarda çalışır. Bir video klibine gel."; return }
        player.pause()
        val b0 = klipBasi(p, i); val yerel = player.currentPosition.coerceIn(0, (k.sonMs - k.basMs - 100).coerceAtLeast(0)); val ms = k.basMs + yerel
        val (W, H) = Disa.boyut(p.bicim, 1080); val an = Yuz.an(k, W, H, if (k.kenBurns) yerel.toFloat() / k.sureMs.coerceAtLeast(1) else 0f, i)
        val once = if (n.bagli) n.let { q -> val j = p.klipler.indexOfFirst { it.id == q.klipId }; if (j < 0) q else { val kj = p.klipler[j]; val yj = (konum.value - klipBasi(p, j)).coerceIn(0, kj.sureMs)
            NesneBag.ekranda(IzHesap.poz(q, kj.basMs + yj), kj, W, H, Yuz.an(kj, W, H, if (kj.kenBurns) yj.toFloat() / kj.sureMs.coerceAtLeast(1) else 0f, j)) } } else n
        val yeniResim = !n.bagli && n.x == 0.5f && n.y == 0.55f
        val (px, py) = Geometri.ciktiya(k, x, y, W, H, an); var ex = once.x; var ey = once.y
        if (yeniResim) { val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }; android.graphics.BitmapFactory.decodeFile(n.yol, o)
            val yh = n.olcek * W * (if (o.outWidth > 0) o.outHeight.toFloat() / o.outWidth else 1f) / H / 2f; val gh = n.olcek / 2f
            ex = (px / W).coerceIn(minOf(gh, 0.5f), maxOf(1f - gh, 0.5f)); ey = py / H - yh - 0.02f; if (ey - yh < 0f) ey = minOf(py / H + yh + 0.02f, 1f - yh * 0.5f) }      // yukarıda yer yoksa altına
        val q = NesneBag.kaynaktan(n, k, W, H, an, ex, ey, once.olcek); val ilk = listOf(TakipNokta(ms, x, y))
        val bas = b0 + yerel; val klipSon = b0 + p.zKlip(i).sureMs
        guncelle(true) { pp -> pp.copy(nesneler = pp.nesneler.map { if (it.id != id) it else IzHesap.pozdan(q.copy(iz = ilk), ms, q.kx, q.ky, q.kw).copy(klipId = k.id, basMs = bas, sonMs = klipSon.coerceAtLeast(bas + 300), gizli = false) }) }
        seciliNesne.value = id; resimIs?.cancel()
        resimIs = kapsam.launch {
            resimIlerleme.value = id to 0f
            val r = runCatching { Takipci.izle(ctx, k, ms, x, y) { f -> resimIlerleme.value = id to f } }
            if ((r.exceptionOrNull() is kotlinx.coroutines.CancellationException)) return@launch
            resimIlerleme.value = null
            val l = r.getOrNull()
            if (l == null || l.size < 2) { r.exceptionOrNull()?.let { Kayit.hata("takip resmi", it) }; nesneSabitle(id); uyari.value = "Nokta izlenemedi" + (r.exceptionOrNull()?.message?.let { ": $it" } ?: ". Nesnenin biraz içine dokunup yeniden dene."); return@launch }
            guncelle { pp -> val j = pp.klipler.indexOfFirst { it.id == k.id }; val kk = pp.klipler.getOrNull(j); if (kk == null || kk.uri != k.uri) pp else { val kb = klipBasi(pp, j)
                pp.copy(nesneler = pp.nesneler.map { if (it.id != id || !it.takipli) it else it.copy(iz = l, sonMs = (kb + (l.last().ms - kk.basMs)).coerceIn(it.basMs + 300, maxOf(kb + pp.zKlip(j).sureMs, it.basMs + 300))) }) } }
            kaydetSimdi(false); Kayit.yaz("Takip resmi: ${k.ad} ${l.size} nokta, büyüme ${l.minOf { it.b }}–${l.maxOf { it.b }}")
            mesaj.value = izMesaj(l, "Resim noktaya yapıştı (${l.size} kare)")
        }
    }

    // ---------- 5.83: ana nesne geri çekilsin ----------
    /** Açınca nesne henüz ayrılmadıysa klip taranır. nokta: resmin yapıştığı yer; ana nesne oradaki nesnedir. */
    fun anaAc(id: String, acik: Boolean, nokta: TakipNokta? = null) {
        arkaDegis(id) { a -> a.copy(ana = acik).let { if (acik && a.maske.isEmpty() && a.hedefX < 0f && nokta != null) it.copy(hedefX = nokta.x, hedefY = nokta.y, hedefMs = nokta.ms) else it } }
        if (acik && proje.value.klipler.firstOrNull { it.id == id }?.arkada?.maske?.isEmpty() == true) arkaTara(listOf(id))
    }

    /** Nokta seçimi: oynarken durdurulan video bir önceki karede kalabilir; izleme ise bu andan SONRAKİ ilk kareden başlar. Aynı ana kesin gidilir ki dokunulan kare ile izlenen ilk kare aynı olsun (5.82). */
    fun takipSecAc() { val a = anlik(); player.pause(); git(a + 1); takipResimId.value = null; takipSecimde.value = true }

    /** Önizlemede dokunulan nokta (oynayan klibin kaynak karesinde 0…1). İzleme hemen başlar. */
    fun takipNoktaSec(i: Int, x: Float, y: Float) {
        takipResimId.value?.let { id -> takipResimId.value = null; takipSecimde.value = false; resimYapistir(id, i, x, y); return }
        val p = proje.value
        val k = p.klipler.getOrNull(i) ?: return
        if (k.foto) { uyari.value = "Takip eden yazı yalnız videolarda çalışır."; return }
        takipSecimde.value = false
        player.pause()
        val bas = (k.basMs + player.currentPosition.coerceAtLeast(0)).coerceIn(k.basMs, (k.sonMs - 100).coerceAtLeast(k.basMs))
        secili.value = i
        guncelle { pp -> pp.copy(klipler = pp.klipler.toMutableList().also { l ->
            val eski = l[i].takip ?: Takip(metin = "Buraya bak")
            l[i] = l[i].copy(takip = eski.copy(basX = x, basY = y, basMs = bas, noktalar = emptyList(), sonMs = if (eski.sonMs > bas + 300) eski.sonMs else -1))
        }) }
        takipIs?.cancel()
        takipIs = kapsam.launch {
            takipIlerleme.value = 0f
            val r = runCatching { Takipci.izle(ctx, k, bas, x, y) { f -> takipIlerleme.value = f } }
            takipIlerleme.value = null
            r.onSuccess { n ->
                guncelle { pp -> pp.copy(klipler = pp.klipler.map { if (it.id == k.id) it.copy(takip = it.takip?.copy(noktalar = n)) else it }) }
                kaydetSimdi(false)
                Kayit.yaz("Takip: ${k.ad} ${n.size} nokta")
                mesaj.value = izMesaj(n, "Takip tamam (${n.size} kare)")
            }.onFailure { e ->
                if (e !is kotlinx.coroutines.CancellationException) { Kayit.hata("takip", e); uyari.value = "Takip yapılamadı: ${e.message}" }
            }
        }
    }

    /** 5.84: nesne ekrandan çıktıysa ne olduğu söylenir. */
    private fun izMesaj(l: List<TakipNokta>, s: String): String { var ara = 0; for (i in 1 until l.size) if (!l[i].g && l[i - 1].g && i < l.lastIndex) ara++
        return s + (if (ara > 0) " · nesne ekrandan çıktığında $ara kez gizlenir" else if (l.isNotEmpty() && !l.last().g) " · nesne ekrandan çıkınca kaybolur" else "") }

    fun takipIptal() { takipIs?.cancel(); takipIlerleme.value = null }
    fun takipDegis(f: (Takip) -> Takip) = klipGuncelle { it.copy(takip = it.takip?.let(f)) }
    fun takipKaldir() { takipIptal(); klipGuncelle { it.copy(takip = null) } }

    // ---------- 5.56: arkada yazı / renkli arka plan ----------
    /** Önizlemede nesne seçimi bekleniyor (dokunulan nesnenin arkasına yazılır). */
    val arkaSecimde = MutableStateFlow(false)
    /** 5.79: panel sekmesi (arka · etraf), Etrafında seçili yazı ve yanına sığmayan yazılar. */
    val arkaSekme = MutableStateFlow("arka")
    val etrafSecili = MutableStateFlow<String?>(null)
    val etrafDar = MutableStateFlow<Set<String>>(emptySet())
    /** 5.81: ekranda seçili yazı (çevresinde düğmeler): "ana" (arkadaki) · "takip" · "etraf:<kimlik>". */
    val ekranYazi = MutableStateFlow<String?>(null)
    /** Ekrandaki ✎: hızlı düzenleme penceresi (tür, klip) ve kapanınca panel kutularını yenileyen sayaç. */
    val ekranDuzenYazi = MutableStateFlow<Pair<String?, String>?>(null)
    val yaziSurum = MutableStateFlow(0)
    private var kenarSon: Pair<String, Etraf.Kenar?>? = null; private val kenarKilit = kotlinx.coroutines.sync.Mutex()
    /** Nesnenin o andaki kenarı (maske + görüntü). Son sonuç bellekte; sürükleme boyunca bir kez hesaplanır. */
    suspend fun etrafKenar(k: Klip, a: Arkada, ms: Long): Etraf.Kenar? {
        if (a.maske.isEmpty()) return null
        val t = if (k.foto) 0L else ms; val an = "${a.maske}|${a.fircalar.hashCode()}|${t / 40}"
        kenarKilit.lock()
        try {
            kenarSon?.let { if (it.first == an) return it.second }
            val b = withContext(Dispatchers.IO) { runCatching { if (k.foto) Medya.ornekleCoz(java.io.File(Uri.parse(k.uri).path ?: ""), 720) else Medya.kareTam(ctx, Uri.parse(k.uri), t, 720) }.getOrNull() }
            val r = withContext(Dispatchers.Default) { runCatching { Etraf.kenar(a, t, b) }.onFailure { Kayit.hata("yazı kenarı", it) }.getOrNull() }
            kenarSon = an to r; return r
        } finally { kenarKilit.unlock() }
    }
    fun etrafCogalt(id: String, yid: String) {
        val e = proje.value.klipler.firstOrNull { it.id == id }?.arkada?.etraf?.firstOrNull { it.id == yid } ?: return
        val y = e.copy(id = yeniId(), my = (e.my + 0.12f).coerceAtMost(0.95f), ofsY = if (e.elle) e.ofsY else e.ofsY + 0.12f)
        arkaDegis(id) { it.copy(etraf = it.etraf + y) }; etrafSecili.value = y.id; ekranYazi.value = KlipEk.ETRAF + y.id; mesaj.value = "Çoğaltıldı"
    }
    fun etrafDegis(id: String, yid: String, f: (EtrafYazi) -> EtrafYazi) = arkaDegis(id) { a -> a.copy(etraf = a.etraf.map { if (it.id == yid) f(it) else it }) }
    fun etrafSil(id: String, yid: String) {
        klipGuncelleId(id) { k -> val a = k.arkada ?: return@klipGuncelleId k; val y = a.copy(etraf = a.etraf.filter { it.id != yid }); k.copy(arkada = if (y.etraf.isEmpty() && !y.asil && y.maske.isEmpty()) null else y) }
        etrafSecili.value = null; mesaj.value = "Etrafındaki yazı silindi · geri al ile döner"
    }
    /** Panel açık: önizlemede yazı parmakla taşınır, iki parmakla büyür. */
    val arkaPaneli = MutableStateFlow(false)
    /** 5.60: kendi arka plan resimlerim — bütün projelerde ortak liste (files/zemin); en yeni başta. */
    val zeminResimleri = MutableStateFlow<List<String>>(emptyList())
    fun zeminYenile() { kapsam.launch { zeminResimleri.value = withContext(Dispatchers.IO) { Depo.dizin("zemin").listFiles()?.filter { it.isFile && it.length() > 0 }?.sortedByDescending { it.lastModified() }?.map { it.path } ?: emptyList() } } }
    fun zeminEkle(id: String, l: List<Uri>) {
        if (l.isEmpty()) return
        kapsam.launch {
            mesgul.value = "Arka plan resmi ekleniyor…"
            val yol = withContext(Dispatchers.IO) { l.mapNotNull { u -> runCatching { Medya.fotoHazirla(ctx, u, 2048, dizinAd = "zemin")?.first?.path }.onFailure { Kayit.hata("arka plan resmi", it) }.getOrNull() } }
            mesgul.value = null; zeminYenile()
            if (yol.isEmpty()) { uyari.value = "Resim açılamadı. Başka bir resim dene."; return@launch }
            zeminSec(id, Arka.RESIM + yol.first())
            if (yol.size < l.size) mesaj.value = "${l.size - yol.size} resim açılamadı"
        }
    }
    /** Arka planı seçer; klip henüz taranmadıysa tarama başlar. */
    fun zeminSec(id: String, kod: String) {
        arkaDegis(id) { it.copy(zemin = kod) }
        if (kod.isNotEmpty() && proje.value.klipler.firstOrNull { it.id == id }?.arkada?.maske?.isEmpty() == true) arkaTara(listOf(id))
    }
    /** Resmi listeden siler; başka klip ya da proje kullanıyorsa silmez. */
    fun zeminSil(id: String, yol: String) {
        val kod = Arka.RESIM + yol
        if (proje.value.klipler.any { it.id != id && it.arkada?.zemin == kod }) { mesaj.value = "Bu resmi başka bir klip kullanıyor"; return }
        kapsam.launch {
            val bu = proje.value.id
            val dolu = withContext(Dispatchers.IO) { Depo.listele().any { p -> p.id != bu && p.klipler.any { it.arkada?.zemin == kod } } }
            if (dolu) { mesaj.value = "Bu resmi başka bir proje kullanıyor"; return@launch }
            arkaDegis(id) { if (it.zemin == kod) it.copy(zemin = "") else it }
            withContext(Dispatchers.IO) { java.io.File(yol).delete() }; zeminYenile(); mesaj.value = "Resim listeden silindi"
        }
    }

    /** 5.57: temizleme fırçası açık (önizlemede parmakla silinir / geri getirilir) ve ayarları. Değer = fırçanın açık olduğu klip;
     *  başka klipte ya da panel kapalıyken fırça çalışmaz. */
    val arkaFirca = MutableStateFlow<String?>(null)
    val arkaFircaSil = MutableStateFlow(true)
    val arkaFircaBoy = MutableStateFlow(0.025f)
    /** Videoda darbe nerede geçerli: kisi (kişiyle birlikte gider) · tum (bütün klip, yerinde) · an (o anın ±0,5 sn'si). */
    val arkaFircaYer = MutableStateFlow("tum")
    fun arkaFircaEkle(id: String, noktalar: List<Float>, ms: Long, foto: Boolean) {
        if (noktalar.isEmpty()) return
        val yer = if (foto) "tum" else arkaFircaYer.value; val tum = yer != "an"
        arkaDegis(id) { it.copy(fircalar = it.fircalar + ArkaFirca(arkaFircaSil.value, arkaFircaBoy.value, noktalar, if (tum) 0L else (ms - 500).coerceAtLeast(0), if (tum) -1L else ms + 500, if (yer == "kisi") ms else -1L)) }
    }
    /** Tarama: ilerleme 0…1 ve açıklama. */
    val arkaIlerleme = MutableStateFlow<Pair<Float, String>?>(null)
    private var arkaIs: Job? = null
    private var arkaNo = 0

    fun arkaDegis(id: String, f: (Arkada) -> Arkada) = klipGuncelleId(id) { it.copy(arkada = f(it.arkada ?: Arkada())) }
    /** Etrafında yazıları varsa onlar ve tarama kalır. */
    fun arkaKaldir(id: String) { arkaIptal(); klipGuncelleId(id) { k -> k.copy(arkada = k.arkada?.takeIf { it.etraf.isNotEmpty() || it.ana }?.copy(metin = "", zemin = "", cizgi = "", basMs = 0, sonMs = -1)) }; mesaj.value = "Arkada yazı kaldırıldı · geri al ile döner" }
    fun arkaIptal() { arkaNo++; arkaIs?.cancel(); arkaIlerleme.value = null }

    /** Önizlemede dokunulan nesne (kaynak karede 0…1): yalnız o nesne öne alınır, bütün klipte izlenir. */
    fun arkaNesneSec(id: String, x: Float, y: Float) {
        val k = proje.value.klipler.firstOrNull { it.id == id } ?: return
        arkaSecimde.value = false; player.pause()
        val ms = if (k.foto) 0L else (k.basMs + player.currentPosition.coerceAtLeast(0)).coerceIn(k.basMs, k.sonMs)
        arkaDegis(id) { it.copy(hedefX = x, hedefY = y, hedefMs = ms, fircalar = emptyList()) }
        arkaTara(listOf(id))
    }

    /** Klipleri sırayla tarar. Bir klip bulunamazsa diğerlerine devam edilir, sonunda bildirilir. */
    fun arkaTara(idler: List<String>) {
        arkaIptal(); player.pause()
        val no = arkaNo
        arkaIs = kapsam.launch {
            var tamam = 0; val sorun = ArrayList<String>(); var not: String? = null
            for ((n, id) in idler.withIndex()) {
                val k = proje.value.klipler.firstOrNull { it.id == id } ?: continue
                val a = k.arkada ?: continue
                val et = if (idler.size > 1) "Klip ${n + 1}/${idler.size} · kişi / nesne ayrılıyor" else "Kişi / nesne ayrılıyor"
                if (no == arkaNo) arkaIlerleme.value = 0f to et
                try {
                    // 5.67: yalnız yazının göründüğü aralık taranır (bütün klip gerekmiyorsa)
                    val ar = if (k.foto) null else Arka.taranacak(a, k)
                    if (ar != null && ar.last - ar.first < k.sonMs - k.basMs) Kayit.yaz("Arkada yazı: ${k.sureMs / 1000} sn'lik klibin ${(ar.last - ar.first) / 1000} sn'si taranıyor")
                    val r = ArkaTara.tara(ctx, if (ar == null) k else k.copy(basMs = ar.first, sonMs = ar.last), if (a.hedefX >= 0f) Triple(a.hedefMs, a.hedefX, a.hedefY) else null, a.kesim) { f -> if (no == arkaNo) arkaIlerleme.value = f to et }
                    klipGuncelleId(id) { kk -> if (kk.uri != k.uri) kk else kk.copy(arkada = kk.arkada?.copy(maske = r.yol)) }
                    tamam++; r.not?.let { not = it }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) {
                    if (e !is ArkaTara.ArkaHata) Kayit.hata("arkada yazı", e)
                    sorun += (if (idler.size > 1) "Klip ${n + 1}: " else "") + (e.message ?: "Tarama yapılamadı")
                }
            }
            if (no == arkaNo) arkaIlerleme.value = null
            if (tamam > 0) { kaydetSimdi(false); mesaj.value = if (idler.size > 1) "$tamam klipte hazır" else if (proje.value.klipler.firstOrNull { it.id == idler.firstOrNull() }?.arkada?.let { !it.etkin && it.ana } == true) "Hazır: ana nesne ayrıldı" else if (proje.value.klipler.firstOrNull { it.id == idler.firstOrNull() }?.arkada?.asil == false) "Hazır: yazı başın / nesnenin etrafında" else "Hazır: yazı ve arka plan öndekinin arkasında" }
            val u = sorun + listOfNotNull(not)
            if (u.isNotEmpty()) uyari.value = u.joinToString("\n")
        }
    }

    /** ✓✓: bu klibin arkada yazı ayarları bütün kliplere; maskesi olmayan klipler sırayla taranır. */
    fun arkaHepsine(k: Klip) {
        val a = k.arkada ?: return
        hepsine({ x -> if (x.id == k.id) x else x.copy(arkada = a.copy(maske = x.arkada?.takeIf { it.basMs <= 0 && it.sonMs < 0 }?.maske ?: "",      // yalnız bir aralığı taranmış klip bütünüyle yeniden taranır
            basMs = 0, sonMs = -1, etraf = a.etraf.map { it.copy(id = yeniId(), basMs = 0, sonMs = -1, elle = false, sabit = false, kenar = emptyList(), ofsX = 0f, ofsY = 0f) },      // başka klipte nesne başka yerde: yer kendiliğinden
           
            hedefX = x.arkada?.hedefX ?: -1f, hedefY = x.arkada?.hedefY ?: -1f, hedefMs = x.arkada?.hedefMs ?: 0L, fircalar = x.arkada?.fircalar ?: emptyList(),
            nX = x.arkada?.nX ?: 0f, nY = x.arkada?.nY ?: 0f, nOlcek = x.arkada?.nOlcek ?: 1f)) })
        val l = proje.value.klipler.filter { it.arkada?.maske?.isEmpty() == true }.map { it.id }
        if (l.isEmpty()) mesaj.value = "Tüm kliplere uygulandı" else arkaTara(l)
    }

    // ---------- nesne katmanları ----------
    val seciliNesne = MutableStateFlow<String?>(null)

    /** 3.48: ms anındaki klibin bitişi — kesilen nesne kendi klibinde kalır, sonrakine sarkmaz. */
    private fun klipSonu(ms: Long): Long {
        val p = proje.value; var b = 0L
        for (i in p.klipler.indices) { b += p.zKlip(i).sureMs; if (ms < b) return b }
        return p.toplamMs
    }

    /** noktayaGec: kesilince doğrudan takip noktası seçimine geçilir (Metin › Takip › Resim). */
    fun nesneEkle(u: Uri, noktayaGec: Boolean = false) {
        kapsam.launch {
            mesgul.value = "Nesne kesiliyor…"
            val (f, hata) = try { Nesneci.kes(ctx, u) } catch (e: Exception) { Kayit.hata("nesne", e); null to (e.message ?: "bilinmeyen hata") }
            mesgul.value = null
            if (f == null) { uyari.value = hata ?: "Nesne kesilemedi."; return@launch }
            val p = proje.value
            val a = anlik().coerceIn(0, (p.toplamMs - 500).coerceAtLeast(0))
            val orj = File(f.parentFile, f.nameWithoutExtension + "_orj.jpg")
            val n = Nesne(yol = f.path, basMs = a, sonMs = (a + 5000).coerceAtMost(klipSonu(a)).coerceAtLeast(a + 500), orjYol = if (orj.exists()) orj.path else "",
                klipId = klipIdAnda(a))
            guncelle { it.copy(nesneler = it.nesneler + n) }
            kaydetSimdi(false)
            seciliNesne.value = n.id
            if (noktayaGec && proje.value.klipler.firstOrNull { it.id == n.klipId }?.foto == false) { resimNoktaSec(n.id); mesaj.value = "Resim eklendi · taşı ya da yapışacağı yere dokun" }
            else mesaj.value = "Nesne eklendi — önizlemede sürükleyerek yerleştir"
        }
    }

    fun nesneDegis(id: String, f: (Nesne) -> Nesne) = guncelle { p -> p.copy(nesneler = p.nesneler.map { if (it.id == id) f(it) else it }) }
    fun nesneSil(id: String) { guncelle { p -> p.copy(nesneler = p.nesneler.filter { it.id != id }) }; if (seciliNesne.value == id) seciliNesne.value = null }

    // ---------- otomatik altyazı ----------
    val altyaziIlerleme = MutableStateFlow<Pair<String, Float>?>(null)
    private var altyaziIs: Job? = null

    fun altyaziOtomatik(kaynak: String) {
        if (altyaziIs?.isActive == true) return
        val p = proje.value
        if (kaynak == "ses" && p.sesler.none { SesSatir.acik(it) }) { uyari.value = if (p.sesler.isEmpty()) "Projede seslendirme kaydı yok." else "Seslendirme kayıtlarının hepsi kapalı. Katmanlar'da birini aç."; return }
        if (kaynak == "klip" && p.klipler.none { !it.foto && it.sesVar && !it.sessiz }) { uyari.value = "Sesi açık video klip yok."; return }
        altyaziIs = kapsam.launch {
            try {
                if (!Altyazici.modelHazir(ctx)) {
                    altyaziIlerleme.value = "Türkçe model iniyor (~35 MB, bir kez)" to 0f
                    Altyazici.modelIndir(ctx) { f -> altyaziIlerleme.value = "Türkçe model iniyor (~35 MB, bir kez)" to f }
                }
                altyaziIlerleme.value = "Konuşma yazıya dökülüyor" to 0f
                val satirlar = Altyazici.olustur(ctx, p, kaynak) { f -> altyaziIlerleme.value = "Konuşma yazıya dökülüyor" to f }
                // önceki otomatik satırları (kelime zamanlı) değiştir, elle yazılanlar kalır
                guncelle { pp -> pp.copy(altyazilar = (pp.altyazilar.filter { it.kelimeler.isEmpty() } + satirlar).sortedBy { it.basMs }) }
                kaydetSimdi(false)
                mesaj.value = if (satirlar.isEmpty()) "Konuşma bulunamadı" else "${satirlar.size} altyazı satırı oluştu"
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) { Kayit.hata("otomatik altyazı", e); uyari.value = "Altyazı oluşturulamadı: ${e.message}" }
            } finally {
                altyaziIlerleme.value = null
            }
        }
    }

    fun altyaziIptal() { altyaziIs?.cancel() }

    // ---------- videodan hareketli nesne ----------
    val nesneIlerleme = MutableStateFlow<Float?>(null)
    private var nesneIs: Job? = null

    fun videodanNesne(sureMs: Long) {
        val p = proje.value
        val i = player.currentMediaItemIndex
        val k = p.klipler.getOrNull(i)
        if (k == null || k.foto) { uyari.value = "Önce önizlemede nesnenin olduğu video klibe gel."; return }
        player.pause()
        val bas = (k.basMs + player.currentPosition.coerceAtLeast(0)).coerceIn(k.basMs, k.sonMs - 300)
        val sure = minOf(sureMs, k.sonMs - bas)
        val an = anlik()
        nesneIs?.cancel()
        nesneIs = kapsam.launch { videodanKesIsle(k, bas, sure, an) }
    }

    /** 3.47: dışarıdan (galeriden) seçilen videodan hareketli nesne: videonun başından itibaren kesilir. */
    fun videodanNesneDis(u: Uri, sureMs: Long) {
        player.pause()
        val an = anlik()
        nesneIs?.cancel()
        nesneIs = kapsam.launch {
            nesneIlerleme.value = 0f
            val (k, h) = withContext(Dispatchers.IO) { runCatching { klipHazirla(u) }.getOrElse { null to (it.message ?: "video açılamadı") } }
            if (k == null || k.foto) { nesneIlerleme.value = null; uyari.value = h ?: "Bir video seç."; return@launch }
            videodanKesIsle(k, k.basMs, minOf(sureMs, k.sonMs - k.basMs), an)
        }
    }

    /** 3.47: ekrandaki (oynatıcının üstündeki) fotoğraf klibinden nesne kes. */
    /** 3.61: ekrandaki fotoğraftan kesme — arka plan kendiliğinden bulanık, kesilen nesne tam yerinde ön plan katmanı.
     *  Nesne ile arka planın üst üste oturması için bu klibin otomatik hareketi kapatılır (hareket ederse nesne kayardı). */
    fun ekrandanNesne() {
        val i = player.currentMediaItemIndex
        val k0 = proje.value.klipler.getOrNull(i)
        if (k0 == null || !k0.foto) { uyari.value = "Önizlemede bir fotoğraf klibine gel (videoysa \"Ekrandaki videodan\" kullan)."; return }
        kapsam.launch {
            mesgul.value = "Nesne kesiliyor…"
            val alan = FloatArray(4)
            val (f, hata) = try { Nesneci.kes(ctx, Uri.parse(k0.uri), alan) } catch (e: Exception) { Kayit.hata("nesne", e); null to (e.message ?: "bilinmeyen hata") }
            mesgul.value = null
            if (f == null) { uyari.value = hata ?: "Nesne kesilemedi."; return@launch }
            val p = proje.value
            // 4.65 KÖK NEDEN: yeni katman eskisinin tam üstüne oturduğu için kesme "olmamış" görünüyor, tekrar dokunulunca aynı nesne
            // 5-6 kez katman oluyor (dışa aktarmada her biri her karede ayrıca çiziliyor). Aynı fotoğrafta aynı yerdeki nesne varsa yenisi eklenmez.
            val ayni = p.nesneler.lastOrNull { nesneAyniYer(it, k0.id, alan[0] + alan[2] / 2f, alan[1] + alan[3] / 2f, alan[2]) }
            if (ayni != null) {
                withContext(Dispatchers.IO) { f.delete(); File(f.parentFile, f.nameWithoutExtension + "_orj.jpg").delete() }
                Kayit.yaz("Nesne zaten kesilmiş: yeni katman eklenmedi")
                seciliNesne.value = ayni.id
                mesaj.value = "Bu nesne zaten kesildi · seçildi"
                return@launch
            }
            // 5.39 KÖK NEDEN ("kişiyi küçük ve biçimsiz kesiyor, eskiden birebir üstüne oturuyordu"): 4.12'den beri fotoğrafın hareketi
            // (yüz turu / yakınlaşma) açık kalıyordu; kesilen nesne ile hareket eden fotoğraf ayrı ölçekte kalınca nesne küçük ve kaymış
            // görünüyordu. 3.61'deki gibi: kesilen fotoğraf HAREKETSİZ olur, nesne fotoğrafın kendi karesine bağlı ve birebir aynı yerde/boyda.
            val k = (p.klipler.getOrNull(i) ?: k0).copy(kenBurns = false)
            val (RW, RH) = Disa.boyut(p.bicim, 1080)
            val ux = alan[0] + alan[2] / 2f; val uy = alan[1] + alan[3] / 2f
            val yer = NesneBag.ekranda(Nesne(yol = "", kx = ux, ky = uy, kw = alan[2]), k, RW, RH, Yuz.an(k, RW, RH, 0f, i))
            val nx = yer.x; val ny = yer.y; val olc = yer.olcek.coerceIn(0.02f, 3f)
            val bas = baslangic(i); val son = bas + p.zKlip(i).sureMs
            val orj = File(f.parentFile, f.nameWithoutExtension + "_orj.jpg")
            // 4.12: nesne arka plandaki fotoğrafa yapışık (fotoğrafın kendi karesinde konum); klibin hareketi artık kapatılmaz — yüz turu /
            // yakınlaşma fotoğrafı nasıl götürürse nesne de öyle gider, ayrılmaz
            val n = Nesne(yol = f.path, x = nx, y = ny, olcek = olc, basMs = bas, sonMs = son.coerceAtLeast(bas + 500), golge = true, orjYol = if (orj.exists()) orj.path else "",
                klipId = k0.id, kx = ux, ky = uy, kw = alan[2])
            guncelle(true) { pp -> pp.copy(klipler = pp.klipler.mapIndexed { j, kk -> if (j == i) kk.copy(kenBurns = false, arkaBulanik = if (kk.arkaBulanik > 0.01f) kk.arkaBulanik else 0.9f) else kk },   // 5.39: hareketsiz · %90 bulanık
                nesneler = pp.nesneler + n) }
            kaydetSimdi(false)
            seciliNesne.value = n.id
            mesaj.value = "Nesne ön planda · iki parmakla büyüt/küçült, sürükle = taşı"
        }
    }

    private suspend fun videodanKesIsle(k: Klip, bas: Long, sure: Long, an: Long) {
        run {
            nesneIlerleme.value = 0f
            val (n, hata) = try { Nesneci.videodanKes(ctx, k, bas, sure) { f -> nesneIlerleme.value = f } }
                catch (e: kotlinx.coroutines.CancellationException) { nesneIlerleme.value = null; return }
                catch (e: Exception) { null to (e.message ?: "bilinmeyen hata") }
            nesneIlerleme.value = null
            if (n == null) { uyari.value = hata ?: "Nesne kesilemedi."; return }
            val toplam = proje.value.toplamMs
            val yeni = n.copy(basMs = an, sonMs = (an + n.kareSayi * n.kareMs).coerceAtMost(klipSonu(an)).coerceAtLeast(an + 500), klipId = klipIdAnda(an))
            guncelle { it.copy(nesneler = it.nesneler + yeni) }
            kaydetSimdi(false)
            seciliNesne.value = yeni.id
            mesaj.value = "Hareketli nesne eklendi (${n.kareSayi} kare)"
        }
    }

    fun nesneIptal() { nesneIs?.cancel(); nesneIlerleme.value = null }

    // ---------- üst üste binen geçiş önizlemesi: giden klibin son karesi ----------
    val sonKareler = MutableStateFlow<Map<String, android.graphics.Bitmap>>(emptyMap())
    private val sonKareIstenen = HashSet<String>()

    fun sonKareAnahtar(k: Klip) = "${k.id}#${k.sonMs}"
    fun sonKareIste(k: Klip) {
        val a = sonKareAnahtar(k)
        if (!sonKareIstenen.add(a)) return
        kapsam.launch {
            val b = withContext(Dispatchers.IO) {
                runCatching {
                    if (k.foto) Medya.ornekleCoz(File(Uri.parse(k.uri).path ?: ""), 1280)
                    else Medya.kareTam(ctx, Uri.parse(k.uri), (k.sonMs - 40).coerceAtLeast(k.basMs), 1280)
                }.getOrNull()
            }
            if (b != null) sonKareler.value = sonKareler.value + (a to b)
        }
    }

    // ---------- reels efekt sesleri (önizleme) ----------
    private var sesHavuzu: android.media.SoundPool? = null
    private val sesKimlik = HashMap<String, Int>()
    private var sonSesKonum = -1L
    private var sfxAnlari: List<Pair<Long, String>> = emptyList()
    private var sfxAnahtar = 0

    private fun sfxHazirla() {
        val p = proje.value
        val g = p.giris
        val anahtar = g.hashCode() * 31 + p.toplamMs.hashCode() + p.katmanlar.filter { it.stil.startsWith("r_") }.hashCode() * 7
        if (anahtar == sfxAnahtar) return
        sfxAnahtar = anahtar
        sfxAnlari = if (g.acik && g.reels && g.efektSes) {
            val (a, b) = Zaman.girisAralik(p)
            Reels.sesAnlari(g, Reels.seritler(g, 540, 960).size, a, b)
        } else emptyList()
        sfxAnlari = (sfxAnlari + KatmanCizim.sesAnlari(p)).sortedBy { it.first }   // 3.92: şablon yazı sesleri
        if (sfxAnlari.isNotEmpty() && sesHavuzu == null) {
            val h = android.media.SoundPool.Builder().setMaxStreams(4).build()
            for (t in listOf("vuus", "pop", "tok")) sesKimlik[t] = h.load(Sfx.dosya(ctx, t).path, 1)
            sesHavuzu = h
        }
    }

    /** Oynatırken her tikte çağrılır: geçilen efekt anlarında sesi çalar. */
    fun sfxTik(ms: Long) {
        sfxHazirla()
        val onceki = sonSesKonum
        sonSesKonum = ms
        if (onceki < 0 || ms < onceki || ms - onceki > 400) return
        val h = sesHavuzu ?: return
        val v = proje.value.giris.sesSeviye.coerceIn(0f, 1f)
        for ((an, tur) in sfxAnlari) if (an in (onceki + 1)..ms) sesKimlik[tur]?.let { h.play(it, v, v, 1, 0, 1f) }
    }

    fun kapat() {
        Depo.onizlemeCokmesi = null
        kompSil()
        if (kaydediyor.value) kayitDurdur()
        kaydetSimdi(false)
        kapsam.cancel()
        player.release(); muzikPl.release(); sesPller.forEach { it.release() }; kuyrukPl.release()
        katmanPl.values.forEach { try { it.release() } catch (_: Exception) {} }; katmanPl.clear()
        try { sesHavuzu?.release() } catch (_: Exception) {}
    }
}

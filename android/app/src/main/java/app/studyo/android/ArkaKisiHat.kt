package app.studyo.android

import java.io.File
import java.io.RandomAccessFile
import java.util.TreeMap
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min

/** Video kesme modeli. akis: 0 = baştan sona, 1 = sondan başa (her akışın kendi belleği vardır). Dönen: w×h yumuşak maske. */
interface KesModel { fun sifirla(akis: Int); fun kes(akis: Int, px: IntArray, w: Int, h: Int, oran: Float): ByteArray }

/** 5.62 — kişi kesiminin boru hattı (Android bağımlılığı yok).
 *  1) Baştan sona: her kare tam boyda modele girer (60 kare/sn'de iki karede bir; aradaki iki yandan taşınır), tek karelik parlamalar komşularına uydurulur.
 *  2) Sondan başa: her 3. kare yarı boyda okunur. Model eldeki eşyayı (bardak, ekmek) çoğu zaman birkaç saniye sonra tanır; geriye doğru okuyunca başta eksik
 *     kalan yer de dolar. Kareler bu iş için geçici dosyada durur (bellek dolmasın); uzun klipte UZUN_PARCA karelik bölümlerle ilerlenir.
 *  3) Birleştirme: geri okumanın bulduğu, ileri okumanın kaçırdığı PARÇALAR harekete göre taşınıp eklenir; ArkaMat.saglam gövdeyi doldurur, uzak lekeyi siler.
 *  suz: bitmeden son süzgeç (seçilen kişi); sonda: ileri maskeye ara ara bakılır (kişi mi nesne mi kararı); ilerle: 2-3. adımın payı (0…1). */
class ArkaKisiHat(private val model: KesModel, private val gecici: File, private val dur: () -> Boolean, private val suz: (Long, ByteArray, Int, Int) -> ByteArray,
                  private val sonda: (Int, AkKare, ByteArray, Int, Int) -> Unit, private val ilerle: (Float) -> Unit, private val bolum: Int = UZUN_PARCA, private val yaz: (Long, ByteArray, Int, Int) -> Unit) : AutoCloseable {
    /** Modele giren kare: yarı boyu, ileri maskesi (sıkıştırılmış); ara: kendinden önceki, modele girmeyen kareler. */
    private class Kr(val no: Int, val y: AkKare, val a: ByteArray, val ara: List<AkKare>)
    /** Çıkacak kare: ileri maskesi ve en yakın anahtara hareketi (null: kendisi anahtar). */
    private class Cik(val ms: Long, val m: ByteArray, val anahtar: Int, val f: AkAlan?)
    /** Her 3. kare: geçici dosyadaki sırası, önceki anahtarla iki yönlü hareket. */
    private class An(val sira: Int, val a: ByteArray) { @Volatile var once: AkAlan? = null; @Volatile var sonra: AkAlan? = null; var ek: ByteArray? = null }
    private val is1 = Executors.newSingleThreadExecutor()
    private val cpu = Executors.newFixedThreadPool((Runtime.getRuntime().availableProcessors() - 4).coerceIn(2, 4))
    private val yer = Semaphore(6); private val arkaYer = Semaphore(10)
    private val hata = AtomicReference<Throwable?>(null)
    private val bas = ArrayList<AkKare>(); private var isindi = false; private var sayi = 0; private var bolumBas = 0
    private val son = ArrayDeque<Kr>(); private var bekleyenAra = ArrayList<AkKare>(); private var sonMs = Long.MIN_VALUE / 2
    private val cikan = ConcurrentLinkedQueue<Cik>(); private val anlar = TreeMap<Int, An>(); private var sonAnahtar: AkKare? = null
    private val isler = ArrayList<Future<*>>(); private var W = 0; private var H = 0; private var dosya: RandomAccessFile? = null

    private fun asil(e: Throwable): Throwable = if (e is ExecutionException && e.cause != null) e.cause!! else e
    private fun <T> kos(p: ExecutorService, f: () -> T): Future<T> = p.submit(Callable { try { f() } catch (e: Throwable) { hata.compareAndSet(null, asil(e)); throw e } })
    private fun bak() { hata.get()?.let { throw it } }
    private fun al(s: Semaphore): Boolean { while (!s.tryAcquire(200, TimeUnit.MILLISECONDS)) { bak(); if (dur()) return false }; bak(); return true }
    private fun bekle(l: List<Future<*>>) { for (f in l) while (true) { if (dur()) return
        try { f.get(200, TimeUnit.MILLISECONDS); break } catch (_: TimeoutException) { bak() } catch (e: Throwable) { throw hata.get() ?: asil(e) } } }

    fun ekle(k: AkKare) { if (!al(yer)) return; kos(is1) { try { gelen(k) } finally { yer.release() } } }

    // ---- 1: baştan sona (model iş parçacığı) ----
    private fun gelen(k: AkKare) {
        if (dur()) return
        W = k.w; H = k.h
        if (isindi) ileri(k) else { bas += k; if (bas.size >= ISIN) isin() }
    }
    /** İlk kareler tersten bir kez okunur: ilk kare de "bellekli" başlar. */
    private fun isin() { isindi = true; model.sifirla(0); for (k in bas.asReversed()) model.kes(0, k.px, k.w, k.h, 0.5f); val s = bas.toList(); bas.clear(); for (k in s) { if (dur()) return; ileri(k) } }
    private fun ileri(k: AkKare) {
        val y = ArkaMat.yarim(k)
        if (k.ms - sonMs < 25 && bekleyenAra.isEmpty()) { bekleyenAra += y; return }
        val m = model.kes(0, k.px, k.w, k.h, 0.5f); sonMs = k.ms
        sonda(sayi, y, m, k.w, k.h)
        val b = Kr(sayi++, y, ArkaMaske.sikistir(m), bekleyenAra); bekleyenAra = ArrayList()
        if (b.no % ADIM == 0) anahtar(b)
        son.addLast(b); if (son.size > 4) son.removeFirst()
        if (son.size >= 2) ver(son[son.size - 2], son.getOrNull(son.size - 3), b)
        if (sayi - bolumBas >= bolum) { ver(b, son.getOrNull(son.size - 2), null); geri(); son.clear() }
    }
    private fun anahtar(b: Kr) {
        val d = dosya ?: RandomAccessFile(gecici, "rw").also { dosya = it }
        val an = An(anlar.size, b.a); val o = sonAnahtar; val oa = anlar.lastEntry()?.value; anlar[b.no] = an; sonAnahtar = b.y
        val t = ByteArray(b.y.px.size * 3); for (i in b.y.px.indices) { val p = b.y.px[i]; t[i * 3] = (p shr 16).toByte(); t[i * 3 + 1] = (p shr 8).toByte(); t[i * 3 + 2] = p.toByte() }
        d.seek(an.sira.toLong() * t.size); d.write(t)
        if (o != null && oa != null) isler += kos(cpu) { an.once = ArkaAkis.hareket(b.y, o, 10); oa.sonra = ArkaAkis.hareket(o, b.y, 10) }
    }
    /** k'nin komşuları belli oldu: parlama düzeltmesi ve en yakın anahtara hareket. */
    private fun ver(k: Kr, o: Kr?, s: Kr?) {
        if (!al(arkaYer)) return
        val kal = k.no % ADIM; val j = if (kal == 0) k else if (kal == 1 || s == null) son.firstOrNull { it.no == k.no - kal } else s; val oj = son.firstOrNull { it.no == k.no - ADIM + 1 && it.no % ADIM == 0 } ?: j
        isler += kos(cpu) { try { if (!dur()) {
            val a = ac(k.a); val oA = o?.let { ac(it.a) }; val fo = o?.let { ArkaAkis.hareket(k.y, it.y) }; val fs = s?.let { ArkaAkis.hareket(k.y, it.y) }
            val x = if (oA != null && s != null) ArkaMat.anlik(a, ArkaMat.tasi(oA, W, H, fo!!), ArkaMat.tasi(ac(s.a), W, H, fs!!)) else a
            cikan += Cik(k.y.ms, ArkaMaske.sikistir(x), j?.no ?: -1, if (j == null || j === k) null else if (j === o) fo else if (j === s) fs else ArkaAkis.hareket(k.y, j.y))
            for (q in k.ara) { // modele girmeyen ara kare: iki yandan taşınır
                val p1 = ArkaMat.tasi(a, W, H, ArkaAkis.hareket(q, k.y)); val m = if (o == null || oA == null) p1 else ArkaMat.orta(p1, ArkaMat.tasi(oA, W, H, ArkaAkis.hareket(q, o.y)))
                val z = if (kal == 2) oj else if (kal == 1) o else k
                cikan += Cik(q.ms, ArkaMaske.sikistir(m), z?.no ?: -1, z?.let { ArkaAkis.hareket(q, it.y) }) }
        } } finally { arkaYer.release() } }
    }
    private fun ac(v: ByteArray): ByteArray = ByteArray(W * H).also { ArkaMaske.ac(v, it) }

    // ---- 2 + 3: sondan başa, birleştirme (model iş parçacığı) ----
    private fun geri() {
        val d = dosya; val w = W / 2; val h = H / 2; bekle(isler); isler.clear(); if (dur()) return
        val b = HashMap<Int, ByteArray>(); val l = anlar.entries.toList()
        if (d != null) { val t = ByteArray(w * h * 3); val px = IntArray(w * h); model.sifirla(1)
            for ((n, e) in l.asReversed().withIndex()) { if (dur()) return
                d.seek(e.value.sira.toLong() * t.size); d.readFully(t); for (i in px.indices) px[i] = (255 shl 24) or ((t[i * 3].toInt() and 255) shl 16) or ((t[i * 3 + 1].toInt() and 255) shl 8) or (t[i * 3 + 2].toInt() and 255)
                b[e.key] = ArkaMaske.sikistir(model.kes(1, px, w, h, 1f)); ilerle((n + 1f) / l.size * 0.8f) } }
        bekle(l.map { (no, an) -> kos(cpu) { if (!dur()) an.ek = eksik(no, an, b, w, h) } })
        val hepsi = cikan.toList(); cikan.clear(); val biten = java.util.concurrent.atomic.AtomicInteger()
        bekle(hepsi.map { c -> kos(cpu) { if (!dur()) {
            val e = anlar[c.anahtar]?.ek?.let { z -> val u = ByteArray(w * h); ArkaMaske.ac(z, u); if (c.f == null) u else ArkaAkis.tasi(u, w, h, c.f) }
            val m = ac(c.m).let { if (e == null) it else ArkaMat.kat(it, W, H, e, w, h) }
            yaz(c.ms, ArkaMat.saglam(suz(c.ms, m, W, H), W, H), W, H); ilerle(0.8f + 0.2f * biten.incrementAndGet() / hepsi.size) } } })
        anlar.clear(); sonAnahtar = null; bolumBas = sayi; while (bolumBas % ADIM != 0) { bolumBas++; sayi++ }
    }
    /** İleri okumanın kaçırdığı, geri okumanın bulduğu parçalar (yarı boy, sıkıştırılmış); yoksa null. Komşu anahtarda da görünmeyen sayılmaz (parlama olmasın). */
    private fun eksik(no: Int, an: An, b: Map<Int, ByteArray>, w: Int, h: Int): ByteArray? {
        fun g(n: Int): ByteArray? = b[n]?.let { v -> ByteArray(w * h).also { ArkaMaske.ac(v, it) } }
        fun yari(v: ByteArray): ByteArray { val a = ac(v); return ByteArray(w * h) { a[(it / w) * 2 * W + (it % w) * 2] } }
        val b0 = g(no) ?: return null; val a0 = yari(an.a); val aday = ArkaMat.parcalar(a0, b0, w, h) ?: return null
        val ku = listOf(no - ADIM to an.once, no + ADIM to an.sonra).mapNotNull { (n, f) -> val z = anlar[n]; val bz = g(n); if (f == null || z == null || bz == null) null else {
            val az = yari(z.a); ArkaAkis.tasi(ByteArray(w * h) { i -> max(az[i].toInt() and 255, bz[i].toInt() and 255).toByte() }, w, h, f) } }
        if (ku.isNotEmpty()) for (i in aday.indices) { val v = aday[i].toInt() and 255; if (v > 0) aday[i] = min(v, ku.maxOf { it[i].toInt() and 255 } + 30).toByte() }
        return ArkaMaske.sikistir(aday)
    }

    fun bitir() {
        bekle(listOf(kos(is1) { if (!isindi && bas.isNotEmpty()) isin()
            if (son.isNotEmpty() && !dur()) { ver(son.last(), son.getOrNull(son.size - 2), null)
                for (q in bekleyenAra) { val k = son.last(); val z = son.lastOrNull { it.no % ADIM == 0 }; isler += kos(cpu) { cikan += Cik(q.ms, ArkaMaske.sikistir(ArkaMat.tasi(ac(k.a), W, H, ArkaAkis.hareket(q, k.y))), z?.no ?: -1, z?.let { ArkaAkis.hareket(q, it.y) }) } }
                geri() } }))
    }
    override fun close() { is1.shutdownNow(); cpu.shutdownNow(); try { is1.awaitTermination(5, TimeUnit.SECONDS); cpu.awaitTermination(3, TimeUnit.SECONDS) } catch (_: InterruptedException) {}
        try { dosya?.close() } catch (_: Exception) {}; gecici.delete() }

    companion object { const val ISIN = 4; const val ADIM = 3
        /** Geri okuma bölümü (kare): 30 kare/sn'de 40 sn → geçici dosya en çok ~180 MB. */
        const val UZUN_PARCA = 1200 }
}

# Dersler (studyo)

- 12.12.2026 · Telefon uygulaması adımları (ör. Samsung Galeri / Galaxy AI) doğrulanmadan tarif edilmez. Önce resmî kaynaktan kontrol et; emin değilsen [Tahmin] diye belirt. (Kullanıcı "köşelerden küçültülemiyor" diye düzeltti.)
- 12.12.2026 · Kişi/ön plan katmanı gereken işlerde ISNet (genel nesne) kullanılmaz. Kişinin önündeki nesneleri de (kütük vb.) seçiyor ve hayalet görüntü yapıyor. Kişi için `stYZ.insan` (U²-Net human seg) kullanılır.
- 12.12.2026 · "Aynısı olsun" denen bir aktarım, onaylanan çıktıyla kare kare karşılaştırılmadan teslim edilmez. Karşılaştırmada rastgele öğeler (kar vb.) kapatılır.
- 12.12.2026 · Push edilmemiş bir değişiklik "uygulamada şurada" diye anlatılmaz. Kullanıcı canlı uygulamada arar ve bulamaz. Önce durumu söyle: "henüz yalnız indirilen dosyada / push bekliyor". (Kullanıcı "📌 Örneklerimden" bölümünü bulamadı.)
- 12.12.2026 · Kullanıcının ekran görüntüsüyle tarif ettiği ekranı önce doğru uygulamada/dalda ara (yerel Android video uygulaması = yerel-android dalı). Web sürümünde arayıp yanlış yerde sorun aramak zaman kaybettirdi.
- 12.12.2026 · Klip kırpma, uzatma ve kesme Katmanlar'da klibin üstünde yapılır (iki yanında kalın tutamaç, Başı kes / Böl / Sonu kes). Aynı işi ayrı bir sayfaya ya da menüye koyma; kullanıcı bunu defalarca istedi.
- 16.12.2026 · Bir örnekteki efekti (CapCut bokeh, Google ışığı) yaparken önce örnek karelerden ölç: çekirdek biçimi, süre/eğri, koyuluk oranı. Gauss + üstüne çizilen süs gibi yaklaşık taklitler reddedildi; ölçülen değerlerle kur ve örnekle yan yana karşılaştır.
- 17.12.2026 · Yeni örnek ekran gelince yalnız o ekrandaki farkları uygula; önceki sürümlerde yapılmış arayüz düzenlemelerini yeniden yapma, değiştirme ya da tekrar anlatma.
- 17.12.2026 · Örnek (taslak) ekranlar yalnız ŞEKİL içindir: düğme/başlık/anahtar adlarını, açıklama yazılarını, menü yapısını ve işlevleri değiştirme; örnekteki farklı adları uygulama. Yalnız renk, çerçeve, boyut, yerleşim, simge.
- 17.12.2026 · Daha önce kutulu biçime getirilmiş bir yere (ör. anahtar düğmeleri, kart başlığı) yeni örnekte farklı görünse de yeniden dokunma; yalnız henüz düzenlenmemiş bölümleri biçimlendir.
- 17.12.2026 · Video oynatıcının (önizlemenin) üstüne hiçbir bölümde açıklama/ipucu yazısı koyma; açıklamalar `OnizlemeIpucu(...)` ile videonun altındaki satıra yazılır.
- 17.12.2026 · Videonun üstüne çizilen her şey (oynat, ilerleme çubuğu, numaralar, tutamaçlar, seçim çerçevesi) `Renk.vurguV` kullanır. `Renk.turuncu` açık zeminler için koyulaştırılır; videonun üstünde gri/siyah kalıp kaybolur.
- 17.12.2026 · Yeni tema eklerken ortak tonları (`TON`, `Renk.tonla`) ve sabit renkleri o temanın zemininde kontrol et. Açık zeminli temada beyaz/açık gri ton kullanılırsa başlıklar, simgeler ve "Ayarla ›" kaybolur (Kağıt teması).
- 18.12.2026 · Kartın içine çizilen simge/rozet, kartın kenar çizgisinden iç boşlukla başlar; konum yalnız rozet yarıçapına göre verilmez (dikey kapanışta daire sol çizgiyi kapatıyordu). Her yönelimi (dikey/yatay) ayrı kontrol et.
- 18.12.2026 · Seçili menü/alt menü/çip her temada ve her menü stilinde çerçeveyle belli olur; yeni menü bileşeni eklerken `Modifier.aktifCerceve` kullan, seçiliyi yalnız dolgu rengiyle ayırma.
- 18.12.2026 · Logo/kanal bilgisi kullanan her kart (kapanış, abone hatırlatıcı, ileride eklenecekler) aynı kaynaktan alır: `Disa.kapanisLogo`. Bir kartta yapılan yedek-logo düzeltmesi aynı gün diğer kartlara da uygulanır. Ekran görüntüsünde kullanıcının söylemediği görünür hataları (harf yerine logo vb.) kendin yakala.
- 18.12.2026 · Satır içi kod değiştirirken yorum (`//`) eklenecekse satırın en sonuna konur; ortaya konursa satırın kalanı (ör. `else null`) yoruma düşer ve derleme kırılır. Değişen satırları push'tan önce tek tek gözle kontrol et.

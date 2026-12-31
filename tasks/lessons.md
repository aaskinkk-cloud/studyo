# Dersler (studyo)

- 12.12.2026 · Telefon uygulaması adımları (ör. Samsung Galeri / Galaxy AI) doğrulanmadan tarif edilmez. Önce resmî kaynaktan kontrol et; emin değilsen [Tahmin] diye belirt. (Kullanıcı "köşelerden küçültülemiyor" diye düzeltti.)
- 12.12.2026 · Kişi/ön plan katmanı gereken işlerde ISNet (genel nesne) kullanılmaz. Kişinin önündeki nesneleri de (kütük vb.) seçiyor ve hayalet görüntü yapıyor. Kişi için `stYZ.insan` (U²-Net human seg) kullanılır.
- 12.12.2026 · "Aynısı olsun" denen bir aktarım, onaylanan çıktıyla kare kare karşılaştırılmadan teslim edilmez. Karşılaştırmada rastgele öğeler (kar vb.) kapatılır.
- 12.12.2026 · Push edilmemiş bir değişiklik "uygulamada şurada" diye anlatılmaz. Kullanıcı canlı uygulamada arar ve bulamaz. Önce durumu söyle: "henüz yalnız indirilen dosyada / push bekliyor". (Kullanıcı "📌 Örneklerimden" bölümünü bulamadı.)
- 12.12.2026 · Doğrulama döngüsel olmasın: bir filtreyi kendi ürettiğin "sahte önce"ye karşı ölçüp düşük ΔE'yi başarı diye sunma. Karşılaştırma görsellerinde etki zayıfsa teslim etme. (7.43 filtreleri silik ve birbirine benzer çıktı, kullanıcı reddetti.)
- 12.12.2026 · Yeni bir filtre/bölüm eklemeden önce uygulamada aynısı var mı diye bak (7.45'te Drive'daki 5 DNG, 7.34 Lightroom koleksiyonunda zaten vardı; ikinci kopya oluştu).
- 12.12.2026 · Bir filtrenin uygulanışını değiştirirken aynı filtreyi saran bütün katmanları kontrol et (7.46: otomatik beyaz dengesi hem 7.34 çözümünde hem 7.36 filtre kutusunda ekleniyordu; yalnız birini kapatmak sonucu bozdu, uygulamanın içinden ölçmek yakaladı).
- 22.12.2026 · Filtre koleksiyonu eklerken çeşitliliği ölç; birbirine benzeyen yüzlerce hazır ayar kullanıcıya yarar sağlamıyor (7.34/7.43/7.45 koleksiyonları bu yüzden silindi).
- 24.12.2026 · Görünüm/tema değişikliğini yalnız varsayılan ayarla deneme: "Panel görünümü" Düzenli ve Klasik, seçili filtre, açık anahtar durumlarının hepsinde ekran görüntüsüne bak (7.51'de Klasik panelde sekme hapları bozuk çıktı; yalnız Düzenli denenmişti). Toplu üretilen CSS'te özgüllüğü `:where()` ile koru.
- 31.12.2026 · `display:… !important` yazılan her bileşen, gizleme satır içi `display:none` ile yapılıyorsa gizlenemez; yanına `[style*="display: none"]{display:none!important}` konur (Selfi › Kadraj düğmeleri bütün sekmelerde kalmıştı).
- 31.12.2026 · Ahmet bir ekran örneği gönderince biçim, aynı bileşenleri kullanan bütün araçlara ortak katmandan uygulanır; tek ekrana özel yama yazılmaz. Önceki görünüm ⋯ menüsünde seçenek olarak kalır.

# SmpGuard

Paper 1.21.11 için sunucu tarafı hile tespit eklentisi. Türkçe mesajlar, puanlama sistemi ve karantina (SAS) özelliği vardır.

## Önemli sınırlar (lütfen oku)

- Bu eklenti **sunucu tarafında** çalışır. İstemci tarafında yalnızca görsel çalışan hileleri (texture paketi X-ray, ESP, minimap, istemci kamerası) doğrudan göremez. Bunlar yalnızca dolaylı belirtilerle (örneğin imleç ile etkileşim farkı, nadir cevher oranı) tespit edilebilir.
- Freecam'in gerçek kamerasını gizlemek paket seviyesi (ProtocolLib) gerektirir. Bu eklenti onu yapmaz.
- Hiçbir kontrol %100 doğru değildir. **Yanlış pozitif** (masum oyuncuyu hileci sanma) ve **yanlış negatif** (hileyi kaçırma) olabilir. Lag, ping, yetki ve bazı oyun mekanikleri (ör. elytra, riptide, bal, slime) yanlış alarm üretebilir.
- Bu kod gerçek bir sunucuda test edilmiş kabul edilmemelidir. **İlk hafta `plugins/SmpGuard/violations.log` dosyasını izleyin** ve ayarları oyuncu deneyiminize göre kalibre edin.
- Otomatik ban seçilirse yanlış pozitifler oyuncuları gerçekten uzaklaştırabilir. Eşikleri yüksek tutmanız ve ilk günlerde sadece log izlemeniz önerilir.

## Kontroller

- **Hareket:** hız (sızıntılı kova), uçuş (yükselme ve asılı kalma), NoFall, Jesus (su yüzeyi), elytra, zamanlayıcı (timer), kötü paket (NaN/pitch).
- **Dövüş:** erişim (reach), killaura açısı, duvar arkası vuruş (wallhit), otomatik tıklayıcı (CPS ve ritim), knockback yok sayma (antikb).
- **Blok:** nuker, hızlı yerleştirme (fastplace), blok erişimi, freecam tutarsızlığı, xray oranı.
- **Lag/spam:** chunk entity yükü + MSPT, etkileşim paketi spam'i, tabela spam'i.

## Puanlama

Her ihlal bir ağırlık ekler; puan her saniye azalır. Eşikler: uyarı → hareket kontrollerinde geri ışınlama → karantina (SAS) → ban. Karantinadaki oyuncunun ağırlıkları çarpılır ve ban eşiği düşer. Daha önce karantinaya alınmış oyuncu bir sonraki eşikte direkt ban alır.

## Komutlar

| Komut | Açıklama |
|---|---|
| `/sas set` | Karantina merkezini bulunduğun yere ayarla |
| `/sas add <oyuncu>` | Oyuncuyu karantinaya al |
| `/sas remove <oyuncu>` | Karantinadan çıkar (eski konumuna döner) |
| `/sas acquit <oyuncu>` | Temiz çıkar: puanı sıfırla, geçmiş sayacını azalt |
| `/sas list` | Karantinadakileri listele |
| `/sas info <oyuncu>` | Puan ve karantina geçmişi |
| `/sas evidence <oyuncu>` | Son kanıt satırları |
| `/sas ban <oyuncu>` | Elle ban |
| `/sas tp <oyuncu>` | Oyuncuya ışınlan |
| `/sas alerts` | Uyarıları aç/kapat |
| `/sas reload` | config.yml'i yeniden yükle |

Yetkiler: `smpguard.admin` (yönetim, varsayılan op), `smpguard.alerts` (uyarı görme), `smpguard.bypass` (muafiyet, varsayılan kapalı).

## Derleme

Java 21 ve Maven gerekir:

```
mvn clean package
```

Çıktı: `target/SmpGuard.jar`. GitHub Actions her push'ta jar üretir ve `v*` etiketinde GitHub Release oluşturur.

## Sürüm 1.1.0 değişiklikleri
- **Killaura (çoklu hedef):** `window-ms` (600) içinde `max-targets` (3) farklı oyuncuya vuruş şüphe sayılır.
- **Envanter tıklama hızı (`invclick`):** saniyede 40'tan fazla envanter tıklaması.
- **Eşya atma hızı (`dropspam`):** saniyede 15'ten fazla eşya atma.
- **Çıkış koruması:** oyuncu çıkınca puanı `quit-memory-minutes` (10) dakika bellekte kalır; çıkıp girerek puan sıfırlanamaz. Bu süre sonunda veri bellekten silinir.
- Bu eşikler oyunda denenmedi; ilk haftada `violations.log` üzerinden ayarlanmalıdır.

## Sürüm 1.2.0 değişiklikleri
- **Auto-totem (`totem`):** `window-ms` (2000) içinde `max-moves` (4) totem eşya değiştirme (F tuşu veya envanterde offhand'e taşıma). Yalnızca Bukkit'in gördüğü olaylar ölçülür; paket düzeyindeki otomasyon tam yakalanamaz.
- **Scaffold (`scaffold`):** Bakış `min-pitch` (70°) üzerindeyken, yürürken ardışık `streak` (14) aşağı blok. Köprü kurma (bridging) ile karışabilir; ağırlığı düşük (1.0) tutuldu.
- **Yay aimbot (`bowaim`):** 15 bloktan uzak atışların son 20 tanesinde isabet oranı %90'ı geçerse ihlal. İyi okçular da bu eşiğe yaklaşabilir.
- **Discord webhook:** `webhook.enabled: true` ve `webhook.url` ile uyarılar ve cezalar kanala düşer.
- **Web panel:** `panel.enabled: true`, `panel.token` (en az 16 karakter) ile `GET /api/alerts` son uyarıları JSON verir. Düz HTTP'dir; dışarıya açmadan önce güvenlik duvarı veya ters vekil kullanın.
- Bu özellikler oyunda ve sunucuda denenmedi.

## Sürüm 1.3.0 değişiklikleri
- **Bakmadan kırma (nuker):** Kırılan blok bakış yönünden 75°'den fazla uzaktaysa sayılır; 1 saniyede 3 olursa ihlal.
- **Kol sallamasız eylem (`noswing`):** Kırma veya vuruş, son kol sallamasından 600 ms sonra gelirse sayılır; 10 saniyede 4 olursa ihlal. Düşük ağırlıklı; paket gecikmesi yanlış pozitif üretebilir.
- **Yanlış pozitif azaltma:** TPS 18.5'in altındayken hız, uçuş ve yakınlık kontrolleri durur (`tps-exempt-below`). Hız kontrolü, oyuncunun pingine göre tolerans kazanır. Levitasyon etkisindeyken uçuş kontrolü durur.
- **Komutlar:** `/sas help` tüm alt komutları Türkçe açıklar. `/sas status` TPS, MSPT ve açık kontrol sayısını gösterir. `/sas top` en yüksek puanlı oyuncuları listeler. Bilinmeyen alt komutta yardım önerilir.
- Bu değişiklikler oyunda ve sunucuda denenmedi.

## Sürüm 1.4.0 değişiklikleri
- **Düzeltme:** 1.2.0 ve 1.3.0 config dosyası girinti hatası yüzünden geçersiz YAML üretiyordu ve plugin açılamayabilirdi. Bu sürümde düzeltildi. Eski sürümü kullandıysan `plugins/SmpGuard/config.yml` dosyasını silip yeniden başlat (ya da `webhook`/`panel` bölümlerini elle düzelt).
- **İstemci markası (`client-brand`):** Girişte oyuncunun bildirdiği istemci markası `violations.log` dosyasına `MARKA` olarak yazılır. `blocklist` içine yazdığın metinlerden biri markada geçiyorsa oyuncu atılır. Liste varsayılan olarak boştur; hangi markaların yasaklanacağına sen karar verirsin.
- Marka bilgisi istemci tarafından bildirildiği için kolayca değiştirilebilir. Bu yalnızca bir önlemdir, tek başına koruma sağlamaz.
- Bu değişiklik oyunda ve sunucuda denenmedi.

## Sürüm 1.5.0 değişiklikleri
- **Log döndürme:** `violations.log` `log-max-mb` (20 MB) değerine ulaşınca `violations.log.1` olur, eskiler kaydırılır ve `log-keep` (5) dosyadan fazlası silinir.
- Bu değişiklik oyunda ve sunucuda denenmedi.

## Sürüm 1.5.1 değişiklikleri
- **Config tamamlama açılışta da çalışır:** Eski `config.yml` dosyası olan sunucularda, eksik yeni bölümler (`client-brand`, `log-max-mb` vb.) açılışta dosyaya eklenir. Mevcut değerlerin korunur. Not: dosya yeniden yazıldığı için kendi yazdığın yorum satırları silinebilir.
- Bu değişiklik oyunda ve sunucuda denenmedi.

## Sürüm 1.6.0 değişiklikleri
- **Tekne uçma savunması (`boatfly`):** Tekne, yakınında sıvı yokken tick başına 0.25 bloktan fazla yükselirse ya da tek olayda 1.5 bloktan fazla yol alırsa şüpheli sayılır. 3 saniyede 6 şüpheli olay ihlal olur. Eşikler başlangıç tahminidir; gerçek veriyle ayarlanmalıdır.
- Bu kontrol oyunda ve sunucuda denenmedi.

## Sürüm 1.7.0 değişiklikleri
- **Discord webhook embed:** Uyarılar artık renkli Discord embed'i olarak gider. Ban içerenler kırmızı, karantina içerenler turuncu, diğerleri sarıdır. Zaman damgası ve sürüm bilgisi eklenmiştir.
- **Hız sınırı:** `webhook.min-interval-ms` (1200 ms) aralığından sık gelen mesajlar atlanır; bunlar yine `violations.log` ve panelde görünür.
- **Panel filtreleri:** `GET /api/alerts?limit=100&check=killaura&player=ahmet` biçiminde sorgulanabilir. `limit` en fazla 500'dür.
- Bu değişiklikler oyunda ve sunucuda denenmedi.

## Sürüm 1.8.0 değişiklikleri
- **Webhook kuyruğu:** Mesajlar artık düşürülmez. Sıraya alınır ve `webhook.min-interval-ms` (1200 ms) aralığında en çok 10 satırlık tek bir embed olarak gönderilir. Kuyruk en fazla 500 satır tutar; daha eskiler atılır.
- **Durum uç noktası:** `GET /api/status` (aynı Bearer token ile) TPS, MSPT, çevrimiçi sayısı, karantina ve izlenen oyuncu sayısını ve webhook kuyruk uzunluğunu JSON olarak verir. Değerler her saniye güncellenir.
- Bu değişiklikler oyunda ve sunucuda denenmedi.

## Sürüm 1.9.0 değişiklikleri
- **Atma mesajları config'ten gelir:** `messages.kick-cheat` hile tespitinde oyuncuya gösterilir. Varsayılan: "Hile tespit edildi. Tengo'nun selamı var." `messages.kick-brand` yasaklı istemci markasında gösterilir.
- Eski config dosyalarında yeni `messages` bölümü açılışta otomatik eklenir (1.5.1 ile gelen tamamlama).
- Bu değişiklik oyunda ve sunucuda denenmedi.

## Sürüm 1.9.1 değişiklikleri
- **Webhook kuyruğu düzeltmesi:** Tek başına 3800 karakteri aşan bir uyarı kuyruğun başında takılıp kalıyordu ve arkasındaki uyarılar Discord'a hiç gitmiyordu. Artık böyle bir satır kırpılarak gönderiliyor.
- Bu değişiklik oyunda ve sunucuda denenmedi.

# SmpGuard Tasarım ve İşletme Dokümanı (sürüm 1.5.0)

Bu doküman, SmpGuard'ın neyi neden ölçtüğünü, eşiklerin ne anlama geldiğini, bilinen sınırlarını ve bir sunucuda nasıl işletileceğini anlatır. Kodun kendisi `src/main/java/dev/smpguard/SmpGuard.java` dosyasındadır.

**Durum:** Kod CI'da derleniyor, ama hiçbir kontrol gerçek bir sunucuda ya da oyunda denenmedi. Aşağıdaki eşikler başlangıç değerleridir; gerçek oyuncu verisiyle ayarlanmalıdır.

## 1. Temel mantık: puan, uyarı, ceza

Her şüpheli davranış bir ihlal ekler. Ağırlık (`weight`) davranışın ne kadar güçlü bir sinyal olduğunu gösterir. Puan (VL) saniyede `decay-per-second` (1.0) kadar düşer. Yani tek bir yanlış alarm kimseyi cezalandırmaz; ceza ancak kısa sürede birikmiş ihlallerle gelir.

Eşikler sırayla devreye girer:

| Eşik | Değer | Ne olur |
|---|---|---|
| `alert` | 5 | Yetkililere uyarı mesajı gider. |
| `setback` | 10 | Hareket kontrollerinde oyuncu son güvenli konumuna döner. |
| `sas` | 20 | Karantinaya alınır (SAS). |
| `sas-ban` | 35 | Karantinadayken ban. |
| `ban` | 50 | Doğrudan ban. |

Ek kurallar:
- `sas-repeat-limit` (2): Bir oyuncu bu kadar kez karantinaya alındıysa, bir sonraki eşikte doğrudan ban.
- `strict-mode`: Açılırsa tüm ağırlıklar `strict-multiplier` (1.5) ile çarpılır.
- Karantinadaki oyuncunun ağırlıkları `sas-multiplier` (1.5) ile çarpılır.
- `cooldown-seconds` (3): Aynı oyuncu için uyarılar arasında bekleme.

**Tasarım ilkesi:** Ban kararı tek bir ölçüme değil, birikmiş ve tekrar eden davranışa dayanmalıdır. Bu yüzden ban eşikleri yüksek, uyarı eşiği düşük tutuldu.

## 2. Kontroller ve ne ölçüyorlar

Her kontrol bir sinyal kullanır. Yanında bilinen yanlış pozitif kaynağı yazılıdır.

**Hareket**
- `speed`: Sızıntılı kova (leaky bucket). Yatay mesafe tick başına bir sınırı aşarsa ihlal. Ping ve Speed etkisi toleransı artırır. Yanlış pozitif: Buz, yapıştırıcı blok, ani hız değişimleri (muhtemelen yakalanmadı).
- `fly`: Havadayken tick başına fazla yükselme ya da havada asılı kalma. Zıplama gücü ve Levitasyon hesaba katılır. Yanlış pozitif: Elytra ve riptide (yönetilmiyor olabilir), su ve tırmanılabilir bloklar dışarıda tutulur.
- `nofall`: İstemci yerde diyor ama altında katı blok yok. Yanlış pozitif: Kenardan sarkma, slime ve bal bloğu (kısmen hariç tutuluyor).
- `jesus`: Su yüzeyinde desteksiz yatay hareket.
- `elytra`: Planör açıkken göğüslük elytra değilse.
- `timer`: Saniyede çok fazla hareket paketi. Yalnızca TPS 19 üstündeyken çalışır. Yanlış pozitif: Paket birleştirme yapan istemciler.
- `antikb`: Knockback sonrası beklenen yatay hareketin çok altında kalması (anti-knockback sinyali). Duvar ve uçuş durumunda atlanır.

**Dövüş**
- `reach`: Göz ile hedef kutusu arası mesafe, ping toleransıyla birlikte üst sınırı aşarsa.
- `killaura`: İki bağımsız sinyal. (a) Bakış açısı hedeften `max-angle` (70°) üstündeyse. (b) 600 ms içinde en az 3 farklı oyuncuya vuruş. Yanlış pozitif: Takım dövüşleri, kalabalık ortamlar. (b) düşük ağırlıkla değerlendirilir.
- `wallhit`: Göz ile hedef arasında geçirgen olmayan blok varsa. Yanlış pozitif: Köşe vuruşları, bloklar arası kenarlar.
- `autoclicker`: 1 saniyede `max-cps` (20) üstü kol sallama ve ritim standart sapmasının `min-sd` (15 ms) altına düşmesi. Yanlış pozitif: Çok hızlı, düzenli oyuncular (eşikleri gerçek veriyle ayarlayın).
- `noswing`: Kırma veya vuruş, son kol sallamasından 600 ms sonra geliyorsa. 10 saniyede 4 olursa ihlal. Düşük ağırlık (1.0). Yanlış pozitif: Paket sırası ve gecikme.
- `totem`: 2 saniyede 4 totem hareketi (eşya değiştirme veya offhand). Yalnızca Bukkit'in gördüğü olaylar.
- `bowaim`: 15 blok üstü atışların son 20 tanesinde isabet oranı %90'ı geçerse. Yanlış pozitif: İyi okçular.

**Blok**
- `nuker`: Bir saniyede `max-breaks` (25) üstü kırma, veya kırılan bloğun bakış yönünden 75° üstünde olması (1 saniyede 3 kez).
- `fastplace`: Bir saniyede `max-places` (20) üstü yerleştirme.
- `scaffold`: Aşağı bakarak (`min-pitch` 70°) yürürken ardışık 14 aşağı blok. Köprü kurma ile karışabilir; ağırlık 1.0.
- `blockreach`: Göz ile blok merkezi arası mesafe sınırı.
- `freecam`: İmleçteki blok ile etkileşilen blok arasında büyük fark. Yanlış pozitif: Blok yerleştirme yanlışlıkları.
- `xray`: Son `window-minutes` (10) içinde kırılan blokların en az 300'ü ve nadir cevherlerin oranı %8'i geçerse. Bu bir oran kontrolüdür; ormanda gizli cevher ayrımı yapmaz. Bilinen sınır: Maden yapan iyi oyuncular da yüksek oran üretebilir.
- `invclick`: Saniyede 40 üstü envanter tıklaması.
- `dropspam`: Saniyede 15 üstü eşya atma.

**Sunucu sağlığı ve spam**
- `lag`: Sunucu MSPT'si 50 ms üstüne çıkarsa ya da bir chunk'ta 350 üstü entity varsa tarama yapılır. Üst üste 3 tarama aynı sonucu verirse ban. Bu kontrol hile değil, sunucu koruması içindir.
- Paket spam: Saniyede 40 üstü etkileşim paketi 3 saniye üst üste, ya da saniyede 5 üstü tabela değişikliği 3 saniye üst üste.

**İstemci markası** (`client-brand`): Girişte markayı loglar; `blocklist` doluysa eşleşen markayı atar. Marka istemci tarafından bildirildiği için kolayca değiştirilebilir; tek başına koruma değildir.

## 3. Muafiyetler

Şu durumlarda hareket kontrolleri geçici olarak atlanır: uçuş izni, araçtayken, son ışınlanma (1.5 sn), son knockback (1.5 sn), son hasar (0.8 sn), slime/bal üzerindeyken (1 sn), planörde, Levitasyon etkisindeyken, ve sunucu TPS'i `tps-exempt-below` (18.5) altındayken. Yaratıcı ve izleyici modundaki oyuncular ve `smpguard.bypass` yetkisi olanlar hiç kontrol edilmez. `ignored-worlds` içindeki dünyalar atlanır.

## 4. Karantina (SAS)

Karantinaya alınan oyuncu, `sas.radius` (8) dışına çıkarsa merkeze döndürülür; kırma, yerleştirme, etkileşim, saldırı ve izin verilmeyen komutlar engellenir. Yetkili `/sas set` ile merkezi ayarlar. Karantina kalıcıdır: sunucu yeniden başlasa da `sas.yml` ile hatırlanır. `sas.auto-release-minutes` 0 ise otomatik çıkış yoktur.

**Tasarım gerekçesi:** Karantina, yanlış pozitif riskini ban'dan önce yakalamak içindir. Yetkili oyuncuyu inceleyip temiz çıkarabilir (`/sas acquit`).

## 5. Çıkış koruması

Oyuncu çıkınca puanı `quit-memory-minutes` (10) dakika bellekte kalır. Böylece çıkıp girerek puanı sıfırlamak işe yaramaz. Süre dolunca veri silinir ve bellek temizlenir. Karantinadaki oyuncunun verisi silinmez.

## 6. Kanıt ve log

- `violations.log`: Her ihlal, zaman, oyuncu, kontrol, ayrıntı ve konumla bir satır olarak yazılır. Yazma işlemi arka plan iş parçacığında yapılır. Dosya `log-max-mb` (20) değerine ulaşınca döner; en fazla `log-keep` (5) eski dosya tutulur.
- `/sas evidence <oyuncu>`: Oyuncunun son 25 kanıt satırını gösterir.
- Ban ve karantina olayları da aynı log dosyasına yazılır.

## 7. Komutlar

`/sas help` tüm alt komutları listeler. Yetki: `smpguard.admin` (op). Uyarılar için `smpguard.alerts`. Ban ve karantina ile ilgili bütün işlemler log'a yazılır.

## 8. İlk hafta için işletme önerisi

1. Plugin'i test sunucusunda ya da düşük trafikli bir saatte aç.
2. `/sas set` ile karantina merkezini kur (boş bir alan, sınırları kapalı).
3. `/sas status` ile TPS ve açık kontrol sayısını kontrol et.
4. İlk 7 gün `ban` ve `sas-ban` eşiklerini yükseltilmiş tutabilirsin; uyarıları ve karantinayı izle.
5. Her uyarıda `violations.log` satırını ve `/sas evidence` çıktısını kaydet. Yanlış pozitifleri ayrı bir listeye not et.
6. Haftanın sonunda `violations.log` dosyasını geliştiriciyle paylaş; eşikleri veriye göre ayarlarız.
7. Ban komutu sunucunun yasak eklentisine göre değişebilir: `ban-command` değerini kendi sunucu eklentine uyarla (varsayılan: `tempban {player} {duration} SmpGuard: {reason}`).

## 9. Bilinen sınırlar (dürüst liste)

- **Paket düzeyi:** Bukkit yalnızca sunucunun gördüğü olayları verir. Paket seviyesinde çalışan bazı hileler (ör. bazı otomatik totem tipleri) tam görülemez.
- **Tek başına kanıt yok:** Her kontrol bir sinyaldir. Karar, birikmiş ve tekrar eden ihlallerdedir.
- **İstemci markası:** Kolayca taklit edilebilir.
- **Gecikme ve ping:** Yüksek pingli oyuncularda toleranslar kısmen yeterli olabilir, ama her durumda değil.
- **Xray:** Gerçek "gizli cevher" tespiti yapılmıyor; oran kontrolü var.
- **Test edilmedi:** Hiçbir kontrol gerçek bir sunucuda denenmedi. Bu doküman tasarım niyetini anlatır, kanıtlanmış performansı değil.
- **Öğrenme yok:** Eşikler sabittir; sistem oyuncu davranışına göre kendiliğinden uyum sağlamaz.

## 10. Sonraki adımlar (sırayla)

1. Test sunucusunda bir hafta çalıştır, `violations.log` topla.
2. Yanlış pozitifleri listele, hangi kontrolün ne kadar tetiklendiğini say.
3. Eşikleri veriye göre ayarla ve sürümle.
4. Ancak bundan sonra yeni kontrol ekle; önce ölçülmemiş bir kontrol yerine, ölçülmüş olanı iyileştir.

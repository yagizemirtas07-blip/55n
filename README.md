# 55N Menu (Fabric 1.21.11, sadece istemci)

Meteor tarzı sürüklenebilir pencereli bir menü ve iki ekran paneli:

- **Envanter paneli**: envanterini (istersen hotbar'ı da) ekranda gösterir.
- **Yetkili listesi**: tab listesinde herkese görünen yetkilileri otomatik bulup gösterir.

Menü tuşu: **Right Shift** (Ayarlar > Kontroller > 55N Menü). Açılışta 3D dönen 55N logosu oynar.

## Menü

- Sol tık: modülü aç/kapat
- Sağ tık: modülün ayarlarını aç (boyut, hotbar, vb.)
- Pencere başlığını sürükle: pencereyi taşı
- Konumu ayarla: panelleri fareyle istediğin yere koy

## Yetkili listesi nasıl çalışır?

Sadece sunucunun tab listesinde gösterdiği oyunculara bakar, vanish olanları ortaya çıkarmaz.
Oyuncu yetkili sayılır eğer tab'daki rütbe ön eki (veya takım bilgisi) `admin`, `mod`, `helper`, `owner`,
`yetkili` gibi bir kelimeyse. Türkçe harfler (İ, ı, ş, ğ...) ve özel yazı tipleri otomatik düzeltilir.

Otomatik bulamazsa: Menü > ARAÇLAR > **Rütbeleri Seç**. Tab'daki rütbeler listelenir, yetkili
rütbesine bir kez tıkla. O rütbedeki herkes (sonradan girenler dahil) otomatik eklenir.

Ayar dosyası: `.minecraft/config/n55menu.json`.

## Jar

Depoya her push'ta GitHub Actions jar'ı derler ve **Releases** bölümüne koyar.
Jar'ı `.minecraft/mods` içine at. Fabric Loader ve Fabric API gerekir.

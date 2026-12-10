# 55N Menu (Fabric 1.21.11, sadece istemci)

Mavi 55N temalı bir menü. Menüden açılıp kapanan iki panel var:

- **Envanter paneli**: envanterini (ve istersen hotbar'ı) ekranda gösterir.
- **Yetkili listesi (staff list)**: tab listesinde herkese görünen yetkilileri gösterir.

Her ikisi de fareyle sürüklenerek istenen yere konur, boyutu ayarlanır.

Menü tuşu: **Right Shift** (Ayarlar > Kontroller > 55N Menü'den değiştirilebilir).

## Yetkili listesi nasıl çalışır?

Sadece sunucunun tab listesinde gösterdiği oyunculara bakar. Bir oyuncu yetkili sayılır eğer:

- menüden elle eklediğin isimler arasındaysa, ya da
- tab listesindeki ön eki / görünen adı `n55menu.json` içindeki `staffKeywords` kelimelerinden birini içeriyorsa (owner, admin, mod, helper, staff, yetkili ...).

Tab listesinden gizlenen (vanish) yetkililer listede çıkmaz. Bu mod onları ortaya çıkarmaz.
Ayar dosyası: `.minecraft/config/n55menu.json`.

## Jar'ı derleme

**A) GitHub'da (en kolay):** Bu klasörü bir GitHub deposuna yükle. `Actions` sekmesinde
"Jar derle" çalışır, bitince `55N-Menu-1.21.11` dosyasını indir, içinden `.jar` çıkar.
(`.github/workflows/build.yml` hazır, uyumlu Fabric sürümlerini kendi bulur.)

**B) Kendi bilgisayarında:**
1. Java 21 kur.
2. `bash scripts/update-versions.sh` (uyumlu Fabric sürümlerini bulur; Windows'ta Git Bash ile).
3. `gradle/wrapper/gradle-wrapper.properties` içinde `gradle-8.14.3-bin.zip` yazan yeri
   `gradle-9.2.1-bin.zip` yap (Loom 1.14 Gradle 9 ister).
4. `./gradlew build` (Windows: `gradlew.bat build`).
5. Jar: `build/libs/n55-menu-1.0.0.jar` (`-sources` olmayan).

Jar'ı `.minecraft/mods` içine at. Fabric Loader ve Fabric API gerekir.

## Logo rengi

Renkler `src/main/java/com/n55/menu/Theme.java` içinde. Logo mavisinin kodunu `BLUE`, `BLUE_LIGHT`,
`BLUE_DARK` satırlarına yaz.

package com.n55.menu;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Help Center: kategorili, aranabilir yardim sayfalari. */
public class HelpScreen extends Win {
	private record Page(String cat, String title, String body) {
	}

	private static final String[] CATS = {"TÜMÜ", "Başlangıç", "Menü", "HUD", "Ayarlar", "Sorun"};
	private static final Locale TR = Locale.forLanguageTag("tr");
	private static final List<Page> PAGES = List.of(
		new Page("Başlangıç", "55N nedir?", "55N, yalnızca senin ekranında çalışan bir arayüz ve kullanım kolaylığı istemcisidir. HUD, görsel ayarlar ve yardımcı modüller içerir. Rakibe avantaj sağlayan özellik yoktur."),
		new Page("Başlangıç", "Menüyü açma", "Varsayılan tuş Sağ Shift. Tuşu Minecraft Ayarlar > Kontroller > 55N bölümünden değiştirebilirsin. Menü içinde TUŞLAR ekranından modül başına tuş da atayabilirsin."),
		new Page("Menü", "PANEL ve KLASİK", "PANEL, kategorileri sütunlar halinde gösterir; sütunları sürükleyip yerleştirebilirsin. KLASİK soldan sağa üç bölümdür: kategoriler, modül kartları, seçili modülün ayarları. İkisi aynı modülleri ve ayarları kullanır; birinde yaptığın değişiklik diğerinde de görünür."),
		new Page("Menü", "Fare kontrolleri", "Sol tık: modülü aç/kapat.\nSağ tık: ayarları aç (PANEL) veya modülü seç (KLASİK).\nOrta tık: favoriye ekle/çıkar.\nKaydırma: listeyi kaydırır.\nPANEL'de başlığa tıklamak sütunu küçültür, sürüklemek taşır."),
		new Page("Menü", "Arama ve filtre", "Arama kutusu modül adı ve açıklamasında arar. KLASİK menüde FAVORİLER, SON KULLANILAN ve AKTİF görünümleri vardır. PANEL'de SADECE AÇIK düğmesi açık modülleri süzer."),
		new Page("HUD", "HUD düzenleyici", "HUD butonuyla açılır. Modülleri sürükleyerek yerleştir. YAPIŞ 10 piksellik ızgaraya ve ekran ortasına hizalar. KİLİT yanlışlıkla taşımayı engeller. Seçili modülü ok tuşlarıyla 1 piksel oynatabilirsin."),
		new Page("Ayarlar", "Tema değiştirme", "TEMA butonu Tema ve Profil Stüdyosu'nu açar. Hazır temalardan seç ya da #RRGGBB ile ana ve ikincil rengi gir. Beğendiğin temayı kaydedebilir, panoya kopyalayıp başkasına verebilirsin."),
		new Page("Ayarlar", "Profil oluşturma", "Stüdyo'nun PROFİL sekmesinde isim yazıp Kaydet'e bas. Yükle, üzerine yaz, çoğalt ve sil seçenekleri vardır. Panoya kopyala ile ayarlarını paylaşabilir, Panodan profil oluştur ile içe aktarabilirsin."),
		new Page("Ayarlar", "Config dosyaları", "Ayarlar .minecraft/config/n55menu.json dosyasında tutulur. Profiller aynı klasörde n55menu-p-ISIM.json olarak durur. Dosyayı silmek her şeyi varsayılana döndürür; önce yedek almanı öneririz."),
		new Page("Sorun", "Menü çok küçük veya büyük", "Ayarlar'dan Menü ölçeğini değiştir (0.8x - 2x) ya da Hızlı Ayarlar'dan tek yerden ayarla. Ekran çok küçükse menü kendiliğinden sığacak şekilde küçülür."),
		new Page("Sorun", "Bir modül çalışmıyor", "Önce modülün açık olduğundan emin ol. Sağ taraftaki panelden ayarlarını Varsayılana döndür. Sorun sürerse config dosyasını yedekleyip sil ve oyunu yeniden başlat."),
		new Page("Sorun", "FPS düşüyor", "Ayarlar'daki FPS testi ile menü açık ve kapalı durumları karşılaştır. Nebula hareketini ve animasyonları kapatmak menü çizimini hafifletir. Ölçmeden kesin bir kazanç vaat edilmez.")
	);

	private int cat;
	private Page sel = PAGES.get(0);
	private int scroll;
	private int maxScroll;
	private String query = "";

	public HelpScreen() {
		super("55N Yardım");
	}

	@Override
	protected void init() {
		field = makeField("Yardımda ara...", 30);
		field.setChangedListener(s -> {
			query = s.trim().toLowerCase(TR);
			scroll = 0;
		});
	}

	@Override
	String heading() {
		return "YARDIM MERKEZİ";
	}

	@Override
	int prefW() {
		return 600;
	}

	@Override
	int prefH() {
		return 360;
	}

	@Override
	void scrolled(double v) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 20)));
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		int lw = 190;
		// arama
		Ui.surface(ctx, x, y, lw, 20, Ui.INSET, field.isFocused() ? Theme.accent() : Ui.LINE);
		Theme.outline(ctx, x + 6, y + 6, 7, 7, Ui.MUTED);
		ctx.fill(x + 12, y + 12, x + 14, y + 14, Ui.MUTED);
		fieldX = x + 20;
		fieldY = y + 6;
		fieldW = lw - 26;
		// kategori cipleri
		int cy = y + 26;
		int cx = x;
		for (int i = 0; i < CATS.length; i++) {
			final int idx = i;
			int cw = textRenderer.getWidth(CATS[i]) + 10;
			if (cx + cw > x + lw) {
				cx = x;
				cy += 16;
			}
			boolean on = cat == i;
			boolean hov = in(cx, cy, cw, 14, mx, my);
			Theme.round(ctx, cx, cy, cw, 14, on ? Ui.a(Theme.accent(), 0x40) : (hov ? Ui.CARD_HI : Ui.CARD));
			ctx.drawText(textRenderer, CATS[i], cx + 5, cy + 3, on ? Ui.TEXT : Ui.MUTED, false);
			hit(cx, cy, cw, 14, b -> {
				cat = idx;
				scroll = 0;
			});
			cx += cw + 3;
		}
		// sayfa listesi
		int ly = cy + 22;
		List<Page> list = new ArrayList<>();
		for (Page p : PAGES) {
			if (cat != 0 && !p.cat().equals(CATS[cat])) continue;
			if (!query.isEmpty() && !(p.title().toLowerCase(TR).contains(query) || p.body().toLowerCase(TR).contains(query))) continue;
			list.add(p);
		}
		if (list.isEmpty()) ctx.drawText(textRenderer, "Sonuç yok.", x, ly + 4, Ui.DIM, false);
		for (Page p : list) {
			if (ly + 22 > y + h) break;
			boolean on = p == sel;
			boolean hov = in(x, ly, lw, 22, mx, my);
			Theme.round(ctx, x, ly, lw, 22, on ? Ui.a(Theme.accent(), 0x2C) : (hov ? Ui.CARD_HI : Ui.CARD));
			if (on) ctx.fill(x, ly + 3, x + 3, ly + 19, Theme.accent());
			ctx.drawText(textRenderer, textRenderer.trimToWidth(p.title(), lw - 20), x + 10, ly + 7, on ? Ui.TEXT : Ui.MUTED, false);
			hit(x, ly, lw, 22, b -> {
				sel = p;
				scroll = 0;
			});
			ly += 24;
		}
		// icerik
		int rx = x + lw + 12;
		int rw = w - lw - 12;
		Ui.surface(ctx, rx, y, rw, h, Ui.SURFACE, Ui.LINE);
		Ui.badge(ctx, textRenderer, rx + rw - 10, y + 10, sel.cat().toUpperCase(TR), Theme.secondary());
		Ui.text(ctx, textRenderer, net.minecraft.text.Text.literal(sel.title()).styled(st -> st.withBold(true)), rx + 12, y + 10, Ui.TEXT, 1.2f);
		ctx.fill(rx + 10, y + 28, rx + rw - 10, y + 29, Ui.LINE);
		List<String> lines = wrap(sel.body(), rw - 28);
		int viewH = h - 40;
		maxScroll = Math.max(0, lines.size() * 11 - viewH);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		ctx.enableScissor(rx + 2, y + 34, rx + rw - 2, y + h - 4);
		int ty = y + 36 - scroll;
		for (String l : lines) {
			ctx.drawText(textRenderer, l, rx + 12, ty, Ui.MUTED, false);
			ty += 11;
		}
		ctx.disableScissor();
	}
}

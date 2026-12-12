package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

/** Addon Manager: yuklu eklentiler, surum/uyumluluk, etkinlestirme ve hata raporlari. */
public class AddonScreen extends Win {
	private static final Locale TR = Locale.forLanguageTag("tr");
	private AddonHost.Info sel;
	private String query = "";
	private int scroll;
	private int maxScroll;

	public AddonScreen() {
		super("55N Eklentiler");
	}

	@Override
	protected void init() {
		field = makeField("Eklenti ara...", 24);
		field.setChangedListener(s -> query = s.trim().toLowerCase(TR));
	}

	@Override
	String heading() {
		return "EKLENTİ YÖNETİCİSİ";
	}

	@Override
	int prefW() {
		return 580;
	}

	@Override
	int prefH() {
		return 340;
	}

	@Override
	String footer() {
		return "Eklentiler Fabric modu olarak yüklenir. 55N rastgele jar yüklemez ve çevrim içi mağaza yoktur.";
	}

	@Override
	void scrolled(double v) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 20)));
	}

	private static String stateText(AddonHost.State s) {
		return switch (s) {
			case OK -> "ETKİN";
			case DISABLED -> "KAPALI";
			case INCOMPATIBLE -> "UYUMSUZ";
			case ERROR -> "HATA";
		};
	}

	private static int stateColor(AddonHost.State s) {
		return switch (s) {
			case OK -> 0xFF4CE0A0;
			case DISABLED -> Ui.MUTED;
			case INCOMPATIBLE -> 0xFFFFC857;
			case ERROR -> 0xFFFF6B6B;
		};
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		int lw = 210;
		Ui.surface(ctx, x, y, lw, 20, Ui.INSET, field.isFocused() ? Theme.accent() : Ui.LINE);
		fieldX = x + 8;
		fieldY = y + 6;
		fieldW = lw - 16;
		List<AddonHost.Info> all = AddonHost.ADDONS;
		int ly = y + 28;
		int shown = 0;
		for (AddonHost.Info i : all) {
			if (!query.isEmpty() && !(i.addon.name().toLowerCase(TR).contains(query) || i.addon.description().toLowerCase(TR).contains(query))) continue;
			if (sel == null) sel = i;
			boolean on = i == sel;
			boolean hov = in(x, ly, lw, 34, mx, my);
			Ui.surface(ctx, x, ly, lw, 34, on ? Ui.a(Theme.accent(), 0x22) : (hov ? Ui.CARD_HI : Ui.CARD), on ? Theme.accent() : Ui.LINE);
			ctx.drawText(textRenderer, textRenderer.trimToWidth(i.addon.name(), lw - 80), x + 10, ly + 7, Ui.TEXT, false);
			ctx.drawText(textRenderer, "v" + i.addon.version(), x + 10, ly + 20, Ui.DIM, false);
			Ui.badge(ctx, textRenderer, x + lw - 8, ly + 11, stateText(i.state), stateColor(i.state));
			hit(x, ly, lw, 34, b -> sel = i);
			ly += 38;
			shown++;
			if (ly + 34 > y + h) break;
		}
		if (all.isEmpty()) {
			ctx.drawText(textRenderer, "Yüklü eklenti yok.", x, ly, Ui.MUTED, false);
		}
		int rx = x + lw + 12;
		int rw = w - lw - 12;
		Ui.surface(ctx, rx, y, rw, h, Ui.SURFACE, Ui.LINE);
		if (sel == null) {
			int ty = y + 14;
			ctx.drawText(textRenderer, Text.literal("Eklenti sistemi hazır").styled(st -> st.withBold(true)), rx + 12, ty, Ui.TEXT, false);
			ty += 18;
			for (String l : wrap("Bir eklenti yazmak için Fabric modunda 'n55menu-addon' entrypoint'i tanımla ve com.n55.menu.api.N55Addon arayüzünü uygula. Modülleri AddonModule ile kaydet; ayarları menüde otomatik görünür.\n\nAPI sürümü: " + com.n55.menu.api.N55Addon.API_VERSION, rw - 24)) {
				ctx.drawText(textRenderer, l, rx + 12, ty, Ui.MUTED, false);
				ty += 11;
			}
			return;
		}
		AddonHost.Info i = sel;
		Ui.text(ctx, textRenderer, Text.literal(i.addon.name()).styled(st -> st.withBold(true)), rx + 12, y + 12, Ui.TEXT, 1.2f);
		Ui.badge(ctx, textRenderer, rx + rw - 10, y + 12, stateText(i.state), stateColor(i.state));
		int ty = y + 34;
		String[][] rows = {{"Sürüm", i.addon.version()}, {"Geliştirici", i.addon.author()}, {"Mod kimliği", i.modId},
			{"API", String.valueOf(i.addon.apiVersion()) + " (55N: " + com.n55.menu.api.N55Addon.API_VERSION + ")"},
			{"Modül", String.valueOf(i.modules.size())}};
		for (String[] r : rows) {
			ctx.drawText(textRenderer, r[0], rx + 12, ty, Ui.DIM, false);
			ctx.drawText(textRenderer, textRenderer.trimToWidth(r[1], rw - 110), rx + 100, ty, Ui.MUTED, false);
			ty += 12;
		}
		ty += 4;
		for (String l : wrap(i.addon.description(), rw - 24)) {
			ctx.drawText(textRenderer, l, rx + 12, ty, Ui.MUTED, false);
			ty += 11;
		}
		if (!i.error.isEmpty()) {
			ty += 6;
			ctx.drawText(textRenderer, "Hata raporu", rx + 12, ty, 0xFFFF6B6B, false);
			ty += 12;
			for (String l : wrap(i.error, rw - 24)) {
				ctx.drawText(textRenderer, l, rx + 12, ty, Ui.MUTED, false);
				ty += 11;
			}
		}
		if (i.state != AddonHost.State.INCOMPATIBLE) {
			boolean on = i.state == AddonHost.State.OK;
			btn(ctx, rx + 12, y + h - 28, on ? "Devre dışı bırak" : "Etkinleştir", mx, my, on, b -> AddonHost.setEnabled(i, !on));
		}
	}
}

package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Quick Settings: sik kullanilan ayarlar tek yerde. Her kontrol gercek ayari degistirir. */
public class QuickScreen extends Win {
	private final List<Opt> opts = new ArrayList<>();
	private int scroll;
	private int maxScroll;

	public QuickScreen() {
		super("55N Hızlı Ayarlar");
		opts.add(new Opt.Num("Menü ölçeği (GUI)", 0.8f, 2f, 0.05f, 2, "x", () -> N55Config.I.uiScale, v -> N55Config.I.uiScale = v));
		opts.add(new Opt.Num("Arayüz opaklığı", 40, 100, 5, 0, "%", () -> N55Config.I.uiAlpha, v -> N55Config.I.uiAlpha = v));
		opts.add(new Opt.Bool("HUD görünürlüğü", QuickScreen::anyHud, v -> {
			for (Mod m : Modules.ALL) if (m instanceof HudMod && m.enabled() != v) m.setEnabled(v);
		}));
		opts.add(new Opt.Bool("FPS göstergesi", () -> Modules.FPS.enabled(), v -> Modules.FPS.setEnabled(v)));
		opts.add(new Opt.Bool("Bildirimler", () -> N55Config.I.notify, v -> N55Config.I.notify = v));
		opts.add(new Opt.Bool("Animasyonlar", () -> N55Config.I.animations, v -> N55Config.I.animations = v));
		opts.add(new Opt.Num("Animasyon hızı", 0.5f, 2f, 0.1f, 1, "x", () -> N55Config.I.animSpeed, v -> N55Config.I.animSpeed = v));
		opts.add(new Opt.Bool("Nebula arka plan (görsel efekt)", () -> N55Config.I.nebula, v -> N55Config.I.nebula = v));
		opts.add(new Opt.Choice("Tema", Theme.NAMES, () -> N55Config.I.themeIndex, v -> N55Config.I.themeIndex = v));
	}

	private static boolean anyHud() {
		for (Mod m : Modules.ALL) if (m instanceof HudMod && m.enabled()) return true;
		return false;
	}

	@Override
	String heading() {
		return "HIZLI AYARLAR";
	}

	@Override
	int prefW() {
		return 420;
	}

	@Override
	int prefH() {
		return 330;
	}

	@Override
	String footer() {
		return "Değişiklikler anında uygulanır ve kaydedilir.";
	}

	@Override
	void scrolled(double v) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 20)));
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		int total = 0;
		for (Opt o : opts) total += o.height() + 12;
		int viewH = h - 28;
		maxScroll = Math.max(0, total - viewH);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		int oy = y - scroll;
		ctx.enableScissor(x - 2, y, x + w + 2, y + viewH);
		for (Opt o : opts) {
			int bh = o.height() + 10;
			if (oy + bh >= y && oy <= y + viewH) {
				Theme.round(ctx, x, oy, w - 6, bh, Ui.CARD);
				Theme.roundOutline(ctx, x, oy, w - 6, bh, Ui.LINE);
				int y1 = Math.max(oy + 5, y);
				int y2 = Math.min(oy + 5 + o.height(), y + viewH);
				boolean hov = my >= y && my < y + viewH && in(x + 10, oy + 5, w - 26, o.height(), mx, my);
				o.draw(ctx, textRenderer, x + 10, oy + 5, w - 26, hov);
				if (y2 > y1) hits.add(new Hit(x + 10, y1, w - 26, y2 - y1, null, o));
			}
			oy += bh + 2;
		}
		ctx.disableScissor();
		int by = y + h - 22;
		int bx = x;
		bx = btn(ctx, bx, by, "Arayüzü sıfırla", mx, my, false, b -> {
			N55Config.I.uiScale = 1.25f;
			N55Config.I.colW = 150f;
			N55Config.I.uiAlpha = 95;
			N55Config.I.animSpeed = 1f;
			N55Config.I.animations = true;
			N55Config.save();
			Notify.push(Text.literal("Arayüz ayarları varsayılana döndü"));
		});
		bx = btn(ctx, bx, by, "Stüdyo", mx, my, false, b -> client.setScreen(new StudioScreen()));
		btn(ctx, bx, by, "Tüm ayarlar", mx, my, false, b -> client.setScreen(new ClickGuiScreen(false)));
	}
}

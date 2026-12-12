package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Ilk acilis kurulumu: 7 adim, atlanabilir, ayarlardan tekrar acilabilir. */
public class SetupScreen extends Win {
	private static final int STEPS = 7;
	private static final String[] NAMES = {"Hoş geldin", "Tema", "Arayüz", "HUD", "Bildirimler", "Kontroller", "Hazır"};
	private int step;
	private final List<Opt> hudOpts = new ArrayList<>();
	private final List<Opt> notifOpts = new ArrayList<>();

	public SetupScreen() {
		super("55N Kurulum");
		hudOpts.add(new Opt.Bool("HUD göstergelerini aç", () -> {
			for (Mod m : Modules.ALL) if (m instanceof HudMod && m.enabled()) return true;
			return false;
		}, v -> {
			for (Mod m : Modules.ALL) if (m instanceof HudMod && m.enabled() != v) m.setEnabled(v);
		}));
		hudOpts.add(new Opt.Bool("FPS sayacı", () -> Modules.FPS.enabled(), v -> Modules.FPS.setEnabled(v)));
		notifOpts.add(new Opt.Bool("Ekran bildirimleri", () -> N55Config.I.notify, v -> N55Config.I.notify = v));
		notifOpts.add(new Opt.Choice("Bildirim yeri", new String[] {"Sağ alt", "Sağ üst", "Sol alt", "Sol üst"},
			() -> N55Config.I.notifyPos, v -> N55Config.I.notifyPos = v));
	}

	@Override
	String heading() {
		return "KURULUM  " + (step + 1) + "/" + STEPS;
	}

	@Override
	int prefW() {
		return 480;
	}

	@Override
	int prefH() {
		return 330;
	}

	@Override
	String footer() {
		return "İstediğin zaman Atla'ya basabilirsin. Kurulumu Ayarlar'dan tekrar açabilirsin.";
	}

	private void finish() {
		N55Config.I.setupDone = true;
		N55Config.save();
		client.setScreen(new PanelScreen());
	}

	@Override
	public void close() {
		finish();
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		// ilerleme noktalari
		int dx = x;
		for (int i = 0; i < STEPS; i++) {
			int c = i < step ? Theme.secondary() : (i == step ? Theme.accent() : Ui.LINE);
			ctx.fill(dx, y, dx + (w - 6 * 4) / STEPS, y + 3, c);
			dx += (w - 6 * 4) / STEPS + 4;
		}
		int cy = y + 14;
		Ui.text(ctx, textRenderer, Text.literal(NAMES[step]).styled(st -> st.withBold(true)), x, cy, Ui.TEXT, 1.4f);
		cy += 26;
		switch (step) {
			case 0 -> {
				Ui.text(ctx, textRenderer, Ui.brandText(), x, cy, Ui.TEXT, 3f);
				cy += 40;
				for (String l : wrap("55N'e hoş geldin. Birkaç hızlı adımda görünümü ve temel ayarları seçeceksin. Hepsini sonradan değiştirebilirsin.", w)) {
					ctx.drawText(textRenderer, l, x, cy, Ui.MUTED, false);
					cy += 11;
				}
			}
			case 1 -> {
				for (int i = 0; i < Theme.count(); i++) {
					final int idx = i;
					boolean sel = Theme.index() == i;
					int bw = (w - 8) / 2;
					int bx = x + (i % 2) * (bw + 8);
					int by = cy + (i / 2) * 26;
					boolean hov = in(bx, by, bw, 22, mx, my);
					Theme.round(ctx, bx, by, bw, 22, sel ? Ui.a(Theme.accent(), 0x2C) : (hov ? Ui.CARD_HI : Ui.CARD));
					if (sel) ctx.fill(bx, by + 3, bx + 3, by + 19, Theme.accent());
					Theme.round(ctx, bx + 9, by + 5, 12, 12, Theme.presetColor(i));
					ctx.drawText(textRenderer, Theme.NAMES[i], bx + 28, by + 7, sel ? Ui.TEXT : Ui.MUTED, false);
					hit(bx, by, bw, 22, b -> {
						N55Config.I.themeIndex = idx;
						N55Config.save();
					});
				}
			}
			case 2 -> {
				String[] n = {"KLASİK", "PANEL"};
				String[] d = {"Soldan sağa üç bölüm: kategoriler, modüller, ayarlar. Açılış animasyonuyla gelir.",
					"Kategoriler yan yana sütunlar halinde. Sürükleyip düzenleyebilirsin."};
				for (int i = 0; i < 2; i++) {
					final int idx = i;
					boolean sel = N55Config.I.defaultGui == i;
					int bw = (w - 8) / 2;
					int bx = x + i * (bw + 8);
					boolean hov = in(bx, cy, bw, 90, mx, my);
					Ui.surface(ctx, bx, cy, bw, 90, sel ? Ui.a(Theme.accent(), 0x22) : (hov ? Ui.CARD_HI : Ui.CARD), sel ? Theme.accent() : Ui.LINE);
					ctx.drawText(textRenderer, Text.literal(n[i]).styled(st -> st.withBold(true)), bx + 10, cy + 10, Ui.TEXT, false);
					int ty = cy + 26;
					for (String l : wrap(d[i], bw - 20)) {
						ctx.drawText(textRenderer, l, bx + 10, ty, Ui.MUTED, false);
						ty += 11;
					}
					hit(bx, cy, bw, 90, b -> {
						N55Config.I.defaultGui = idx;
						N55Config.save();
					});
				}
			}
			case 3 -> {
				for (Opt o : hudOpts) {
					Theme.round(ctx, x, cy, w, o.height() + 10, Ui.CARD);
					drawOpt(ctx, o, x + 10, cy + 5, w - 20, mx, my);
					cy += o.height() + 14;
				}
				for (String l : wrap("HUD yerlerini sonra HUD butonuyla sürükleyerek ayarlayabilirsin.", w)) {
					ctx.drawText(textRenderer, l, x, cy + 4, Ui.DIM, false);
					cy += 11;
				}
			}
			case 4 -> {
				for (Opt o : notifOpts) {
					Theme.round(ctx, x, cy, w, o.height() + 10, Ui.CARD);
					drawOpt(ctx, o, x + 10, cy + 5, w - 20, mx, my);
					cy += o.height() + 14;
				}
			}
			case 5 -> {
				String[][] k = {{"Sağ Shift", "Menüyü aç/kapat"}, {"Sol tık", "Modülü aç/kapat"}, {"Sağ tık", "Ayarları aç"},
					{"Orta tık", "Favori"}, {"C", "Yakınlaştırma"}, {"Sol Alt", "Freelook (tuşla basılı tut)"}};
				for (String[] r : k) {
					Theme.round(ctx, x, cy, w, 20, Ui.CARD);
					ctx.drawText(textRenderer, r[0], x + 10, cy + 6, Theme.secondary(), false);
					ctx.drawText(textRenderer, r[1], x + 110, cy + 6, Ui.MUTED, false);
					cy += 23;
				}
			}
			default -> {
				for (String l : wrap("Kurulum tamam. Yardım için panelden YARDIM, hızlı ayarlar için HIZLI butonlarını kullan. İyi oyunlar!", w)) {
					ctx.drawText(textRenderer, l, x, cy, Ui.MUTED, false);
					cy += 11;
				}
			}
		}

		int by = y + h - 22;
		btn(ctx, x, by, "ATLA", mx, my, false, b -> finish());
		int rw = textRenderer.getWidth(step == STEPS - 1 ? "BİTİR" : "İLERİ") + 16;
		int bx = x + w - rw;
		btn(ctx, bx, by, step == STEPS - 1 ? "BİTİR" : "İLERİ", mx, my, true, b -> {
			if (step == STEPS - 1) finish();
			else step++;
		});
		if (step > 0) {
			int bw = textRenderer.getWidth("GERİ") + 16;
			btn(ctx, bx - bw - 4, by, "GERİ", mx, my, false, b -> step--);
		}
	}
}

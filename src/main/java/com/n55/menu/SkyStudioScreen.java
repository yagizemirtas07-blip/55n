package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** Gokyuzu Studyosu: hazir profiller, genel kontroller ve her efekt icin ayri ayar/onizleme ekranina gecis. */
public class SkyStudioScreen extends Win {
	public SkyStudioScreen() {
		super("55N Gökyüzü Stüdyosu");
	}

	@Override
	String heading() {
		return "GÖKYÜZÜ STÜDYOSU";
	}

	@Override
	int prefW() {
		return 560;
	}

	@Override
	int prefH() {
		return 330;
	}

	@Override
	String footer() {
		return "Efektler ekran katmanıdır, gökyüzü yönüne sabitlenir. Gerçek gökyüzü render'ı değildir.";
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		boolean adv = N55Config.I.flags.getOrDefault("ui.advanced", false);
		btn(ctx, x + w - 170, y - 4, adv ? "GELİŞMİŞ: AÇIK" : "GELİŞMİŞ: KAPALI", mx, my, adv, b -> {
			N55Config.I.flags.put("ui.advanced", !adv);
			N55Config.save();
		});
		Ui.section(ctx, textRenderer, x, y, w, "HAZIR PROFİLLER (anında geçer)");
		int cw = (w - 12) / 3;
		int cy = y + 18;
		for (int i = 0; i < SkyProfiles.NAMES.length; i++) {
			int cx = x + (i % 3) * (cw + 6);
			int ry = cy + (i / 3) * 44;
			boolean sel = SkyProfiles.current() == i;
			boolean hov = in(cx, ry, cw, 38, mx, my);
			Ui.surface(ctx, cx, ry, cw, 38, hov ? Ui.CARD_HI : Ui.CARD, sel ? Ui.a(Theme.accent(), 0xC0) : Ui.LINE);
			ctx.drawText(textRenderer, SkyProfiles.NAMES[i], cx + 10, ry + 8, sel ? Ui.TEXT : Ui.MUTED, false);
			ctx.drawText(textRenderer, SkyProfiles.DESCS[i], cx + 10, ry + 22, Ui.DIM, false);
			final int idx = i;
			hit(cx, ry, cw, 38, b -> {
				SkyProfiles.apply(idx);
				Notify.push(Text.literal("Gökyüzü profili: " + SkyProfiles.NAMES[idx]));
			});
		}
		int by = cy + 92;
		Ui.section(ctx, textRenderer, x, by, w, "GENEL KONTROL");
		int bx = x;
		by += 18;
		bx = btn(ctx, bx, by, "HEPSİNİ DURDUR", mx, my, false, b -> {
			for (SkyMods.SkyMod m : Modules.SKY) m.setEnabled(false);
			Notify.push(Text.literal("Tüm gökyüzü efektleri kapatıldı"));
		});
		boolean fz = SkyMods.frozen();
		bx = btn(ctx, bx, by, fz ? "ANİMASYONLAR: KAPALI" : "ANİMASYONLAR: AÇIK", mx, my, fz, b -> SkyMods.setFrozen(!SkyMods.frozen()));
		btn(ctx, bx, by, "VARSAYILANA DÖN", mx, my, false, b -> {
			for (SkyMods.SkyMod m : Modules.SKY) {
				m.resetSettings();
				m.setEnabled(false);
			}
			SkyMods.setFrozen(false);
			N55Config.I.picks.remove("sky.profile");
			N55Config.save();
			Notify.push(Text.literal("Gökyüzü ayarları varsayılana döndü"));
		});
		boolean adv = N55Config.I.flags.getOrDefault("ui.advanced", false);
		ctx.drawText(textRenderer, String.format("Ölçülen CPU maliyeti: %.2f ms/kare", SkyMods.costMs), x + w - 170, by + 6, Theme.secondary(), false);
		int ey = by + 30;
		Ui.section(ctx, textRenderer, x, ey, w, "EFEKTLER (tıkla: ayar ve önizleme · anahtar: oyunda aç/kapat)");
		ey += 18;
		int ew = (w - 12) / 3;
		for (int i = 0; i < Modules.SKY.length; i++) {
			SkyMods.SkyMod sm = Modules.SKY[i];
			int cx = x + (i % 3) * (ew + 6);
			int ry = ey + (i / 3) * 30;
			boolean on = sm.enabled();
			boolean hov = in(cx, ry, ew, 26, mx, my);
			Ui.surface(ctx, cx, ry, ew, 26, hov ? Ui.CARD_HI : Ui.CARD, on ? Ui.a(Theme.accent(), 0x90) : Ui.LINE);
			ctx.drawText(textRenderer, sm.name, cx + 8, ry + 9, on ? Ui.TEXT : Ui.MUTED, false);
			hit(cx, ry, ew - 34, 26, b -> client.setScreen(new SkyPreviewScreen(sm)));
			Theme.pillT(ctx, cx + ew - 30, ry + 7, on ? 1f : 0f);
			hit(cx + ew - 34, ry, 34, 26, b -> Modules.toggle(sm));
		}
	}

	@Override
	public void close() {
		N55Config.save();
		client.setScreen(new PanelScreen());
	}
}

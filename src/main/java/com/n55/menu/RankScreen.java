package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Tab listesindeki rutbeleri gosterir. Yetkili rutbesine bir kez tiklarsan o rutbedeki herkes
 * otomatik olarak yetkili listesine girer (yeni girenler dahil).
 */
public class RankScreen extends Screen {
	private static final int ROW = 15;
	private static final int PAGE = 12;
	private static final int PW = 320;

	private List<StaffTracker.Token> list = List.of();
	private int page;
	private int px;
	private int py;
	private int ph;

	public RankScreen() {
		super(Text.literal("55N Rütbe Seç"));
	}

	@Override
	protected void init() {
		list = StaffTracker.tokenSnapshot();
		ph = 52 + PAGE * ROW + 34;
		px = (width - PW) / 2;
		py = Math.max(2, (height - ph) / 2);
		int by = py + ph - 26;

		addDrawableChild(ButtonWidget.builder(Text.literal("Önceki"), b -> {
			if (page > 0) page--;
		}).dimensions(px + 10, by, 70, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Sonraki"), b -> {
			if ((page + 1) * PAGE < list.size()) page++;
		}).dimensions(px + 84, by, 70, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Yenile"), b -> {
			StaffTracker.refreshNow(client);
			list = StaffTracker.tokenSnapshot();
			page = 0;
		}).dimensions(px + 158, by, 70, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Geri"), b -> client.setScreen(new ClickGuiScreen(false)))
			.dimensions(px + PW - 80, by, 70, 20).build());
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ctx.fill(0, 0, width, height, 0xAA02050D);

		Theme.rect(ctx, px, py, PW, ph, 0xF00B0D14);
		Theme.rect(ctx, px, py, PW, 22, 0xFF12141E);
		Theme.rect(ctx, px, py + 21, PW, 1, Theme.accent());
		Theme.outline(ctx, px, py, PW, ph, Theme.alpha(Theme.accent(), 0x90));
		ctx.drawText(textRenderer, Theme.brand(), px + 8, py + 7, Theme.WHITE, false);
		ctx.drawText(textRenderer, "Rütbe Seç", px + 8 + textRenderer.getWidth(Theme.brand()) + 5, py + 7, Theme.WHITE, false);

		ctx.drawText(textRenderer, "Yetkili rütbesine tıkla, o rütbedekiler otomatik eklenir.", px + 8, py + 27, Theme.GRAY, false);
		ctx.drawText(textRenderer, "Yeşil \"oto\" olanlar zaten kendiliğinden bulundu.", px + 8, py + 38, Theme.GRAY, false);

		N55Config cfg = N55Config.I;
		if (list.isEmpty()) {
			ctx.drawText(textRenderer, "Tab listesinde rütbe bulunamadı. Bir sunucuya girip Yenile'ye bas.",
				px + 8, py + 60, Theme.GRAY, false);
		}
		for (int i = 0; i < PAGE; i++) {
			int idx = page * PAGE + i;
			if (idx >= list.size()) break;
			StaffTracker.Token t = list.get(idx);
			int ry = py + 52 + i * ROW;
			boolean sel = cfg.staffRanks.contains(t.key);
			boolean hover = mouseX >= px + 6 && mouseX < px + PW - 6 && mouseY >= ry && mouseY < ry + ROW - 1;
			if (sel) Theme.rect(ctx, px + 6, ry, PW - 12, ROW - 1, Theme.alpha(Theme.accent(), 0x40));
			if (hover) Theme.rect(ctx, px + 6, ry, PW - 12, ROW - 1, 0x22FFFFFF);

			Theme.rect(ctx, px + 10, ry + 3, 8, 8, 0xFF1A1A24);
			Theme.outline(ctx, px + 10, ry + 3, 8, 8, sel ? Theme.accent() : 0xFF4A4A5A);
			if (sel) Theme.rect(ctx, px + 12, ry + 5, 4, 4, Theme.accentLight());

			ctx.drawText(textRenderer, t.sample, px + 24, ry + 3, Theme.WHITE, true);
			String cnt = t.count + " kişi";
			ctx.drawText(textRenderer, cnt, px + PW - 12 - textRenderer.getWidth(cnt), ry + 3, Theme.GRAY, false);
			if (t.auto) {
				ctx.drawText(textRenderer, "oto", px + PW - 70 - textRenderer.getWidth("oto"), ry + 3, Theme.GREEN, false);
			}
		}

		int pages = Math.max(1, (list.size() + PAGE - 1) / PAGE);
		String pg = (page + 1) + " / " + pages;
		ctx.drawText(textRenderer, pg, px + PW - 12 - textRenderer.getWidth(pg), py + 7, Theme.GRAY, false);

		super.render(ctx, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (super.mouseClicked(click, doubled)) return true;
		if (click.button() != 0) return false;

		double mx = click.x();
		double my = click.y();
		for (int i = 0; i < PAGE; i++) {
			int idx = page * PAGE + i;
			if (idx >= list.size()) break;
			int ry = py + 52 + i * ROW;
			if (mx >= px + 6 && mx < px + PW - 6 && my >= ry && my < ry + ROW - 1) {
				String key = list.get(idx).key;
				if (!N55Config.I.staffRanks.remove(key)) N55Config.I.staffRanks.add(key);
				N55Config.save();
				StaffTracker.refreshNow(client);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void removed() {
		N55Config.save();
	}
}

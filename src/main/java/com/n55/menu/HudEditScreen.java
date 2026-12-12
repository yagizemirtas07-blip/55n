package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** HUD duzenleyici: izgara, yapisma, hizalama kilavuzu, kilit ve bilgi cubugu (55N tasarim sistemi). */
public class HudEditScreen extends Screen {
	private static final int BAR = 30;
	private static final int GRID = 10;
	private static boolean showGrid = true;
	private static boolean snap = true;
	private static boolean locked;

	private record Btn(int x, int y, int w, int h, Consumer<Integer> click) {
	}

	private final List<Btn> btns = new ArrayList<>();
	private HudMod dragging;
	private HudMod selected;
	private int grabX;
	private int grabY;
	private int guideX = -1;
	private int guideY = -1;

	public HudEditScreen() {
		super(Text.literal("55N HUD Düzeni"));
	}

	private static boolean in(int x, int y, int w, int h, double mx, double my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private int button(DrawContext ctx, int x, String label, int mx, int my, boolean active, Consumer<Integer> click) {
		int w = textRenderer.getWidth(label) + 16;
		Ui.button(ctx, textRenderer, x, 5, w, 20, label, in(x, 5, w, 20, mx, my), active);
		btns.add(new Btn(x, 5, w, 20, click));
		return x + w + 4;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		btns.clear();
		ctx.fill(0, 0, width, height, 0x66000000);

		if (showGrid) {
			int lc = Ui.a(0xFFFFFF, 0x0C);
			for (int x = 0; x < width; x += GRID * 4) ctx.fill(x, BAR, x + 1, height, lc);
			for (int y = BAR; y < height; y += GRID * 4) ctx.fill(0, y, width, y + 1, lc);
		}
		// ekran ortasi cizgileri
		int mc = Ui.a(Theme.secondary(), 0x30);
		ctx.fill(width / 2, BAR, width / 2 + 1, height, mc);
		ctx.fill(0, height / 2, width, height / 2 + 1, mc);

		HudMod hover = null;
		List<HudMod> list = Modules.enabledHuds();
		for (HudMod h : list) {
			h.renderEdit(ctx, client);
			HudMod.Rect r = h.bounds(client);
			boolean isHover = dragging == null && r.contains(mouseX, mouseY);
			if (isHover) hover = h;
			boolean sel = h == selected || h == dragging;
			int col = sel ? Theme.secondary() : (isHover ? Ui.TEXT : Theme.accentLight());
			Theme.outline(ctx, r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4, col);
			if (sel) {
				String info = h.name + "  " + r.x() + ", " + r.y();
				int iw = textRenderer.getWidth(info) + 10;
				int iy = r.y() - 18 < BAR + 2 ? r.y() + r.h() + 4 : r.y() - 18;
				Ui.surface(ctx, r.x(), iy, iw, 14, Ui.SURFACE, Ui.a(Theme.secondary(), 0xA0));
				ctx.drawText(textRenderer, info, r.x() + 5, iy + 3, Ui.TEXT, false);
			}
		}
		if (dragging != null) {
			if (guideX >= 0) ctx.fill(guideX, BAR, guideX + 1, height, Ui.a(Theme.secondary(), 0xC0));
			if (guideY >= 0) ctx.fill(0, guideY, width, guideY + 1, Ui.a(Theme.secondary(), 0xC0));
		}

		// ust cubuk
		ctx.fill(0, 0, width, BAR, Ui.SURFACE);
		ctx.fill(0, BAR, width, BAR + 1, Ui.LINE);
		ctx.fill(0, BAR - 1, width, BAR, Ui.a(Theme.accent(), 0x60));
		Ui.mark(ctx, 10, 9);
		Ui.text(ctx, textRenderer, Ui.brandText(), 30, 10, Ui.TEXT, 1.2f);
		ctx.drawText(textRenderer, "HUD DÜZENİ", 30 + (int) (textRenderer.getWidth(Ui.brandText()) * 1.2f) + 10, 11, Ui.MUTED, false);
		int rx = width - 8;
		String done = "BİTTİ";
		int dw = textRenderer.getWidth(done) + 16;
		rx -= dw;
		Ui.button(ctx, textRenderer, rx, 5, dw, 20, done, in(rx, 5, dw, 20, mouseX, mouseY), true);
		btns.add(new Btn(rx, 5, dw, 20, b -> close()));
		String rs = "SIFIRLA";
		int sw = textRenderer.getWidth(rs) + 16;
		rx -= sw + 4;
		Ui.button(ctx, textRenderer, rx, 5, sw, 20, rs, in(rx, 5, sw, 20, mouseX, mouseY), false);
		btns.add(new Btn(rx, 5, sw, 20, b -> {
			N55Config.I.resetPositions();
			Notify.push(Text.literal("HUD konumları sıfırlandı"));
		}));
		int bx = rx - 4;
		String[] labels = {"KİLİT", "YAPIŞ", "IZGARA"};
		boolean[] st = {locked, snap, showGrid};
		for (int i = 0; i < 3; i++) {
			int w = textRenderer.getWidth(labels[i]) + 16;
			bx -= w;
			final int id = i;
			Ui.button(ctx, textRenderer, bx, 5, w, 20, labels[i], in(bx, 5, w, 20, mouseX, mouseY), st[i]);
			btns.add(new Btn(bx, 5, w, 20, b -> {
				if (id == 0) locked = !locked;
				else if (id == 1) snap = !snap;
				else showGrid = !showGrid;
			}));
			bx -= 4;
		}

		// alt ipucu
		String tip = list.isEmpty() ? "Açık HUD modülü yok. Panelden bir HUD modülü aç." :
			(locked ? "Kilitli: sürükleme kapalı" : "Sürükle: yerleştir  ·  Yapış: " + (snap ? "açık" : "kapalı") + "  ·  Ok tuşları: 1 px");
		ctx.fill(0, height - 18, width, height, Ui.SURFACE);
		ctx.fill(0, height - 18, width, height - 17, Ui.LINE);
		ctx.drawText(textRenderer, tip, 10, height - 13, Ui.MUTED, false);
		String cnt = list.size() + " HUD aktif";
		ctx.drawText(textRenderer, cnt, width - 10 - textRenderer.getWidth(cnt), height - 13, Theme.secondary(), false);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		for (int i = btns.size() - 1; i >= 0; i--) {
			Btn b = btns.get(i);
			if (in(b.x(), b.y(), b.w(), b.h(), click.x(), click.y())) {
				b.click().accept(click.button());
				return true;
			}
		}
		if (click.button() != 0 || click.y() < BAR) return false;
		List<HudMod> list = Modules.enabledHuds();
		for (int i = list.size() - 1; i >= 0; i--) {
			HudMod h = list.get(i);
			HudMod.Rect r = h.bounds(client);
			if (r.contains(click.x(), click.y())) {
				selected = h;
				if (!locked) {
					dragging = h;
					grabX = (int) (click.x() - r.x());
					grabY = (int) (click.y() - r.y());
				}
				return true;
			}
		}
		selected = null;
		return false;
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (dragging == null) return super.mouseDragged(click, offsetX, offsetY);
		HudMod.Rect r = dragging.bounds(client);
		int nx = (int) click.x() - grabX;
		int ny = (int) click.y() - grabY;
		guideX = -1;
		guideY = -1;
		if (snap) {
			nx = Math.round(nx / (float) GRID) * GRID;
			ny = Math.round(ny / (float) GRID) * GRID;
			int cx = nx + r.w() / 2;
			int cy = ny + r.h() / 2;
			if (Math.abs(cx - width / 2) <= 4) {
				nx = width / 2 - r.w() / 2;
				guideX = width / 2;
			}
			if (Math.abs(cy - height / 2) <= 4) {
				ny = height / 2 - r.h() / 2;
				guideY = height / 2;
			}
		}
		nx = Math.max(0, Math.min(nx, Math.max(0, width - r.w())));
		ny = Math.max(BAR + 2, Math.min(ny, Math.max(BAR + 2, height - 20 - r.h())));
		dragging.setPos(nx, ny);
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragging != null && click.button() == 0) {
			dragging = null;
			guideX = -1;
			guideY = -1;
			N55Config.save();
			return true;
		}
		return super.mouseReleased(click);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
		if (selected != null && !locked) {
			int dx = 0;
			int dy = 0;
			switch (input.key()) {
				case 263 -> dx = -1;
				case 262 -> dx = 1;
				case 265 -> dy = -1;
				case 264 -> dy = 1;
				default -> {
				}
			}
			if (dx != 0 || dy != 0) {
				HudMod.Rect r = selected.bounds(client);
				selected.setPos(Math.max(0, r.x() + dx), Math.max(BAR + 2, r.y() + dy));
				N55Config.save();
				return true;
			}
		}
		return super.keyPressed(input);
	}

	@Override
	public void close() {
		N55Config.save();
		client.setScreen(new PanelScreen());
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

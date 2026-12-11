package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Panelleri fareyle surukleyip yerlestirme ekrani. */
public class HudEditScreen extends Screen {
	private static final int NONE = 0;
	private static final int INV = 1;
	private static final int STAFF = 2;

	private int dragging = NONE;
	private int grabX;
	private int grabY;

	public HudEditScreen() {
		super(Text.literal("55N Konum Düzenle"));
	}

	@Override
	protected void init() {
		addDrawableChild(ButtonWidget.builder(Text.literal("Bitti"), b -> client.setScreen(new ClickGuiScreen(false)))
			.dimensions(width / 2 - 105, height - 30, 100, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Sıfırla"), b -> N55Config.I.resetPositions())
			.dimensions(width / 2 + 5, height - 30, 100, 20).build());
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ctx.fill(0, 0, width, height, 0x55000000);

		// Kapali olsalar bile yerlestirebilmek icin iki paneli de ciz.
		Panels.drawInventory(ctx, client);
		Panels.drawStaff(ctx, client);

		Panels.Rect inv = Panels.invBounds(client);
		Panels.Rect staff = Panels.staffBounds(client);
		frame(ctx, inv, dragging == INV || (dragging == NONE && inv.contains(mouseX, mouseY)));
		frame(ctx, staff, dragging == STAFF || (dragging == NONE && staff.contains(mouseX, mouseY)));

		String hint = "Panelleri fareyle sürükle, sonra Bitti'ye bas";
		ctx.drawText(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, 8, Theme.WHITE, true);

		super.render(ctx, mouseX, mouseY, delta);
	}

	private void frame(DrawContext ctx, Panels.Rect r, boolean active) {
		Theme.outline(ctx, r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4, active ? Theme.WHITE : Theme.accentLight());
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (super.mouseClicked(click, doubled)) return true;
		if (click.button() != 0) return false;

		double mx = click.x();
		double my = click.y();
		Panels.Rect staff = Panels.staffBounds(client);
		Panels.Rect inv = Panels.invBounds(client);
		if (staff.contains(mx, my)) {
			dragging = STAFF;
			grabX = (int) (mx - staff.x());
			grabY = (int) (my - staff.y());
			return true;
		}
		if (inv.contains(mx, my)) {
			dragging = INV;
			grabX = (int) (mx - inv.x());
			grabY = (int) (my - inv.y());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (dragging == NONE) return super.mouseDragged(click, offsetX, offsetY);

		Panels.Rect r = dragging == INV ? Panels.invBounds(client) : Panels.staffBounds(client);
		int nx = (int) click.x() - grabX;
		int ny = (int) click.y() - grabY;
		nx = Math.max(0, Math.min(nx, Math.max(0, width - r.w())));
		ny = Math.max(0, Math.min(ny, Math.max(0, height - r.h())));
		if (dragging == INV) {
			N55Config.I.invX = nx;
			N55Config.I.invY = ny;
		} else {
			N55Config.I.staffX = nx;
			N55Config.I.staffY = ny;
		}
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragging != NONE && click.button() == 0) {
			dragging = NONE;
			N55Config.save();
			return true;
		}
		return super.mouseReleased(click);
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

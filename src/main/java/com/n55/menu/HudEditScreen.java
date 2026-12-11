package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

/** Tum HUD modullerini fareyle surukleyip yerlestirme ekrani. */
public class HudEditScreen extends Screen {
	private HudMod dragging;
	private int grabX;
	private int grabY;

	public HudEditScreen() {
		super(Text.literal("55N HUD Düzeni"));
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
		super.render(ctx, mouseX, mouseY, delta);
		ctx.fill(0, 0, width, height, 0x55000000);

		for (HudMod h : Modules.enabledHuds()) {
			h.renderEdit(ctx, client);
			HudMod.Rect r = h.bounds(client);
			boolean active = h == dragging || (dragging == null && r.contains(mouseX, mouseY));
			Theme.outline(ctx, r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4,
				active ? Theme.WHITE : Theme.accentLight());
		}

		String hint = "Modülleri fareyle sürükle, sonra Bitti'ye bas";
		ctx.drawText(textRenderer, hint, (width - textRenderer.getWidth(hint)) / 2, 8, Theme.WHITE, true);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (super.mouseClicked(click, doubled)) return true;
		if (click.button() != 0) return false;
		List<HudMod> list = Modules.enabledHuds();
		for (int i = list.size() - 1; i >= 0; i--) {
			HudMod h = list.get(i);
			HudMod.Rect r = h.bounds(client);
			if (r.contains(click.x(), click.y())) {
				dragging = h;
				grabX = (int) (click.x() - r.x());
				grabY = (int) (click.y() - r.y());
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (dragging == null) return super.mouseDragged(click, offsetX, offsetY);
		HudMod.Rect r = dragging.bounds(client);
		int nx = (int) click.x() - grabX;
		int ny = (int) click.y() - grabY;
		nx = Math.max(0, Math.min(nx, Math.max(0, width - r.w())));
		ny = Math.max(0, Math.min(ny, Math.max(0, height - r.h())));
		dragging.setPos(nx, ny);
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragging != null && click.button() == 0) {
			dragging = null;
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

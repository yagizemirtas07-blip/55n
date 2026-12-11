package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Sag alttan kayarak giren kucuk bildirimler. */
final class Notify {
	private record Item(Text text, long time) {
	}

	private static final List<Item> LIST = new ArrayList<>();
	private static final long LIFE = 3500L;

	private Notify() {
	}

	static void push(Text text) {
		if (!N55Config.I.notify) return;
		LIST.add(new Item(text, System.currentTimeMillis()));
		while (LIST.size() > 5) LIST.remove(0);
	}

	static void render(DrawContext ctx, MinecraftClient mc) {
		long now = System.currentTimeMillis();
		LIST.removeIf(n -> now - n.time() > LIFE);
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		for (int i = 0; i < LIST.size(); i++) {
			Item n = LIST.get(LIST.size() - 1 - i);
			long age = now - n.time();
			float in = Fx.easeOutCubic(Fx.clamp01(age / 250f));
			float out = Fx.clamp01((age - (LIFE - 300f)) / 300f);
			int w = mc.textRenderer.getWidth(n.text()) + 18;
			int x = (int) (sw - (w + 6) * in + out * (w + 10));
			int y = sh - 52 - i * 20;
			Theme.round(ctx, x, y, w, 16, 0xE00A0612);
			Theme.roundOutline(ctx, x, y, w, 16, Theme.alpha(Theme.accent(), 0xA0));
			ctx.fill(x, y + 3, x + 2, y + 13, Theme.accent());
			ctx.drawText(mc.textRenderer, n.text(), x + 9, y + 4, Theme.WHITE, false);
		}
	}
}

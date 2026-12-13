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

	private Notify() {
	}

	static void push(Text text) {
		if (!N55Config.I.notify) return;
		LIST.add(new Item(text, System.currentTimeMillis()));
		while (LIST.size() > 5) LIST.remove(0);
	}

	static void render(DrawContext ctx, MinecraftClient mc) {
		long now = System.currentTimeMillis();
		final long life = (long) (Math.max(1f, Math.min(8f, N55Config.I.notifyTime)) * 1000f);
		LIST.removeIf(n -> now - n.time() > life);
		int pos = N55Config.I.notifyPos;
		boolean right = pos < 2;
		boolean bottom = pos == 0 || pos == 2;
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		for (int i = 0; i < LIST.size(); i++) {
			Item n = LIST.get(LIST.size() - 1 - i);
			long age = now - n.time();
			boolean anim = N55Config.I.animations && N55Config.I.animNotify;
			float in = anim ? Fx.easeOutCubic(Fx.clamp01(age / 250f)) : 1f;
			float out = anim ? Fx.clamp01((age - (life - 300f)) / 300f) : 0f;
			int w = mc.textRenderer.getWidth(n.text()) + 18;
			int x = right ? (int) (sw - (w + 6) * in + out * (w + 10))
				: (int) (6 - (w + 6) * (1f - in) - out * (w + 10));
			int y = bottom ? sh - 52 - i * 20 : 8 + i * 20;
			Theme.round(ctx, x, y, w, 16, Ui.SURFACE);
			Theme.roundOutline(ctx, x, y, w, 16, Ui.LINE);
			ctx.fill(x, y + 3, x + 2, y + 13, Theme.accent());
			ctx.drawText(mc.textRenderer, n.text(), x + 9, y + 4, Theme.WHITE, false);
		}
	}
}

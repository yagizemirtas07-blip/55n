package com.n55.menu;

import com.n55.menu.api.AddonContext;
import com.n55.menu.api.AddonModule;
import com.n55.menu.api.N55Addon;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Dahili ornek eklenti: Addon API'sini gostermek ve sistemi denemek icin. Varsayilan olarak kapali bir modul ekler. */
final class SampleAddon implements N55Addon {
	@Override
	public String id() {
		return "sample";
	}

	@Override
	public String name() {
		return "55N Örnek Eklenti";
	}

	@Override
	public String version() {
		return "1.0.0";
	}

	@Override
	public String author() {
		return "55N";
	}

	@Override
	public String description() {
		return "Addon API'sinin çalıştığını gösteren örnek eklenti. Ekranda küçük bir rozet çizen bir modül ekler.";
	}

	@Override
	public void onLoad(AddonContext ctx) {
		ctx.log("Örnek eklenti yüklendi.");
		ctx.registerModule(new AddonModule("badge", "Örnek Rozet", "Eklenti API'siyle çizilen küçük bir rozet.", "HUD") {
			{
				addNum("x", "Yatay konum", 0, 400, 5, 8);
				addNum("y", "Dikey konum", 0, 300, 5, 40);
				addBool("accent", "Vurgu rengi", true);
			}

			@Override
			public void onRender(DrawContext c, MinecraftClient mc) {
				int x = (int) num("x");
				int y = (int) num("y");
				String t = "55N Eklenti API";
				int w = mc.textRenderer.getWidth(t) + 10;
				c.fill(x, y, x + w, y + 14, 0xAA0B0D12);
				c.fill(x, y, x + 2, y + 14, flag("accent") ? Theme.accent() : 0xFFFFFFFF);
				c.drawText(mc.textRenderer, t, x + 6, y + 3, 0xFFE9ECF3, false);
			}
		});
	}
}

package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Ekranda cizilen, fareyle yeri degistirilebilen modul. */
abstract class HudMod extends Mod {
	record Rect(int x, int y, int w, int h) {
		boolean contains(double px, double py) {
			return px >= x && px < x + w && py >= y && py < y + h;
		}
	}

	private final int defX;
	private final int defY;

	HudMod(String id, String name, Cat cat, String desc, boolean defaultOn, int defX, int defY, boolean bgOpt) {
		super(id, name, cat, desc, defaultOn);
		this.defX = defX;
		this.defY = defY;
		addNum("scale", "Boyut", 0.5f, 2f, 0.1f, 1f, 1, "x");
		if (bgOpt) {
			addBool("bg", "Arka plan", true);
			addNum("opacity", "Arka plan opaklığı", 10, 100, 5, 60, 0, "%");
		}
	}

	HudMod(String id, String name, String desc, boolean defaultOn, int defX, int defY, boolean bgOpt) {
		this(id, name, Cat.HUD, desc, defaultOn, defX, defY, bgOpt);
	}

	@Override
	boolean isHud() {
		return true;
	}

	/** Olceklenmemis boyut {genislik, yukseklik}. 0 ise cizilecek bir sey yok. */
	abstract int[] size(MinecraftClient mc);

	/** (0,0) noktasindan baslayarak cizer. */
	abstract void paint(DrawContext ctx, MinecraftClient mc, int w, int h);

	float scale() {
		return Math.max(0.5f, Math.min(2f, num("scale")));
	}

	int[] rawPos() {
		int[] p = N55Config.I.pos.get(id);
		return p != null && p.length >= 2 ? p : new int[] {defX, defY};
	}

	void setPos(int x, int y) {
		N55Config.I.pos.put(id, new int[] {x, y});
	}

	Rect bounds(MinecraftClient mc) {
		int[] s = size(mc);
		int w = s[0] > 0 ? s[0] : 60;
		int h = s[1] > 0 ? s[1] : 16;
		float sc = scale();
		int sw = (int) Math.ceil(w * sc);
		int sh = (int) Math.ceil(h * sc);
		int[] p = rawPos();
		int maxX = Math.max(0, mc.getWindow().getScaledWidth() - sw);
		int maxY = Math.max(0, mc.getWindow().getScaledHeight() - sh);
		return new Rect(Math.max(0, Math.min(p[0], maxX)), Math.max(0, Math.min(p[1], maxY)), sw, sh);
	}

	void render(DrawContext ctx, MinecraftClient mc) {
		int[] s = size(mc);
		if (s[0] <= 0 || s[1] <= 0) return;
		Rect r = bounds(mc);
		var m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(r.x(), r.y());
		m.scale(scale(), scale());
		paint(ctx, mc, s[0], s[1]);
		m.popMatrix();
	}

	/** Konum duzenleme ekraninda: bos olsa bile yer tutucu cizer. */
	void renderEdit(DrawContext ctx, MinecraftClient mc) {
		int[] s = size(mc);
		if (s[0] <= 0 || s[1] <= 0) {
			Rect r = bounds(mc);
			Theme.round(ctx, r.x(), r.y(), r.w(), r.h(), 0x88101018);
			ctx.drawText(mc.textRenderer, name, r.x() + 4, r.y() + 4, Theme.GRAY, false);
		} else {
			render(ctx, mc);
		}
	}
}

/** Satirlardan olusan basit bilgi kutusu. */
abstract class TextHud extends HudMod {
	private List<Text> cache = List.of();
	private int[] cachedSize = {0, 0};
	private long lastUpdate;

	TextHud(String id, String name, String desc, boolean defaultOn, int x, int y) {
		super(id, name, Cat.HUD, desc, defaultOn, x, y, true);
		addChoice("tcolor", "Değer rengi", COLORS, 0);
	}

	abstract List<Text> lines(MinecraftClient mc);

	private static final String[] COLORS = {"Beyaz", "Tema", "Kırmızı", "Yeşil", "Sarı", "Cyan", "Pembe", "Turuncu"};
	private static int valueColor = 0xFFFFFF;

	static Text kv(String k, String v) {
		int rgb = Theme.accentLight() & 0xFFFFFF;
		int vc = valueColor;
		return Text.literal(k + " ").styled(s -> s.withColor(rgb))
			.append(Text.literal(v).styled(s -> s.withColor(vc)));
	}

	private int pickColor() {
		return switch (pick("tcolor")) {
			case 1 -> Theme.accentLight() & 0xFFFFFF;
			case 2 -> 0xFF5555;
			case 3 -> 0x55FF55;
			case 4 -> 0xFFE055;
			case 5 -> 0x55FFFF;
			case 6 -> 0xFF77DD;
			case 7 -> 0xFFAA33;
			default -> 0xFFFFFF;
		};
	}

	@Override
	int[] size(MinecraftClient mc) {
		long now = System.currentTimeMillis();
		if (now - lastUpdate >= 100L) {
			lastUpdate = now;
			valueColor = pickColor();
			cache = lines(mc);
			if (cache.isEmpty()) {
				cachedSize = new int[] {0, 0};
			} else {
				int w = 0;
				for (Text t : cache) w = Math.max(w, mc.textRenderer.getWidth(t));
				cachedSize = new int[] {w + 12, cache.size() * 10 + 6};
			}
		}
		return cachedSize;
	}

	@Override
	void paint(DrawContext ctx, MinecraftClient mc, int w, int h) {
		if (flag("bg")) {
			Theme.round(ctx, 0, 0, w, h, ((int) (255 * num("opacity") / 100f) << 24) | 0x080A12);
			Theme.rect(ctx, 0, 2, 2, h - 4, Theme.accent());
		}
		for (int i = 0; i < cache.size(); i++) {
			ctx.drawText(mc.textRenderer, cache.get(i), 7, 3 + i * 10, Theme.WHITE, true);
		}
	}
}

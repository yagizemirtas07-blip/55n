package com.n55.menu;

import net.minecraft.text.Style;
import net.minecraft.text.Text;

/** NameTag Studio modulu: ayarlar ve stil uretimi. Cizim NameTagFx + EntityRendererMixin'dedir. */
final class NameTagMod extends Mod {
	static final String[] COLORS = {"Varsayılan", "Tema", "Mavi", "Mor", "Yeşil", "Amber", "Beyaz", "Kırmızı"};
	static final String[] SHADOWS = {"Varsayılan", "Yok", "Koyu", "Tema rengi"};

	NameTagMod() {
		super("nametag", "İsim Etiketi Stüdyosu", Cat.GORSEL,
			"Oyuncu isim etiketlerinin boyutunu, rengini ve gölgesini değiştirir. Yalnızca zaten görünen etiketleri etkiler.", false);
		addNum("scale", "Boyut", 0.5f, 2.5f, 0.1f, 1f, 1, "x");
		addBool("distscale", "Mesafeye göre büyüt", false);
		addNum("distpow", "Mesafe etkisi", 0f, 2f, 0.25f, 1f, 2, "x");
		addNum("maxdist", "En fazla mesafe (100 = sınırsız)", 10, 100, 5, 100, 0, " blok");
		addChoice("color", "Yazı rengi", COLORS, 0);
		addBool("keepteam", "Takım/rütbe renklerini koru", true);
		addBool("bold", "Kalın", false);
		addBool("italic", "İtalik", false);
		addChoice("shadow", "Gölge", SHADOWS, 0);
		opts.add(new Opt.Action("Önizleme", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new NameTagScreen())));
	}

	float scaleFor(double dist) {
		float s = num("scale");
		if (flag("distscale")) {
			float k = (float) Math.max(0.0, Math.min(1.0, (dist - 6.0) / 40.0));
			s *= 1f + num("distpow") * 1.5f * k;
		}
		return Math.max(0.3f, Math.min(4f, s));
	}

	private int colorRgb() {
		return switch (pick("color")) {
			case 1 -> Theme.accent() & 0xFFFFFF;
			case 2 -> 0x4D9BFF;
			case 3 -> 0xB47CFF;
			case 4 -> 0x4CE0A0;
			case 5 -> 0xFFA23D;
			case 6 -> 0xFFFFFF;
			case 7 -> 0xFF5566;
			default -> -1;
		};
	}

	Style baseStyle() {
		Style st = Style.EMPTY;
		int c = colorRgb();
		if (c >= 0) st = st.withColor(c);
		if (flag("bold")) st = st.withBold(true);
		if (flag("italic")) st = st.withItalic(true);
		switch (pick("shadow")) {
			case 1 -> st = st.withShadowColor(0x00000000);
			case 2 -> st = st.withShadowColor(0xFF000000);
			case 3 -> st = st.withShadowColor(0xFF000000 | (Theme.accent() & 0xFFFFFF));
			default -> {
			}
		}
		return st;
	}

	/** Etiket metnine stil uygular; hicbir degisiklik yoksa null. */
	Text style(Text original) {
		Style st = baseStyle();
		if (st.equals(Style.EMPTY)) return null;
		if (flag("keepteam")) {
			return original.copy().styled(s -> st.withParent(s));
		}
		return Text.literal(original.getString()).setStyle(st);
	}
}

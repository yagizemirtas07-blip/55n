package com.n55.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.Random;

/** Acilis animasyonu: dondurulen 3D 55N logosu, yildiz tuneli ve sok dalgasi. */
final class Fx {
	private static final int N = 90;
	private static final float[] ANGLE = new float[N];
	private static final float[] SPEED = new float[N];
	private static final float[] PHASE = new float[N];

	static {
		Random r = new Random(55);
		for (int i = 0; i < N; i++) {
			ANGLE[i] = (float) (r.nextDouble() * Math.PI * 2.0);
			SPEED[i] = 0.25f + r.nextFloat() * 0.55f;
			PHASE[i] = r.nextFloat();
		}
	}

	private Fx() {
	}

	static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	static float easeOutCubic(float t) {
		float u = 1f - t;
		return 1f - u * u * u;
	}

	static float easeInOut(float t) {
		return t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
	}

	static float easeOutBack(float t) {
		float c1 = 1.70158f;
		float c3 = c1 + 1f;
		float u = t - 1f;
		return 1f + c3 * u * u * u + c1 * u * u;
	}

	/** Merkezden disari akan yildizlar (hiperuzay efekti). */
	static void stars(DrawContext c, int w, int h, float cx, float cy, float t, float alpha) {
		float maxR = (float) Math.hypot(w, h) * 0.55f;
		int base = Theme.accentLight();
		for (int i = 0; i < N; i++) {
			float p = (t * SPEED[i] + PHASE[i]) % 1f;
			int a = (int) (255 * p * alpha);
			if (a < 6) continue;
			float r = 8f + p * p * maxR;
			float cs = (float) Math.cos(ANGLE[i]);
			float sn = (float) Math.sin(ANGLE[i]);
			int sz = 1 + (int) (p * 3);
			int color = i % 5 == 0 ? Theme.WHITE : base;
			int x = (int) (cx + cs * r);
			int y = (int) (cy + sn * r);
			c.fill(x, y, x + sz, y + sz, Theme.alpha(color, a));
			int x2 = (int) (cx + cs * r * 0.93f);
			int y2 = (int) (cy + sn * r * 0.93f);
			c.fill(x2, y2, x2 + sz, y2 + sz, Theme.alpha(base, a / 2));
		}
	}

	/** Logo yerine oturdugunda yayilan sok dalgasi. */
	static void shock(DrawContext c, float cx, float cy, float e, int w, int h) {
		float t = (e - 800f) / 1100f;
		if (t <= 0f || t >= 1f) return;
		float r = t * (float) Math.hypot(w, h) * 0.6f;
		int a = (int) (200 * (1f - t));
		Theme.ring(c, cx, cy, r, Theme.alpha(Theme.accentLight(), a));
		Theme.ring(c, cx, cy, r * 0.82f, Theme.alpha(Theme.accent(), a / 2));
	}

	/**
	 * Katmanli (extrude) 3D "55N" logosu. Y ekseni etrafinda angle kadar doner.
	 * Her katman biraz kaydirilip x ekseninde cos(angle) ile olceklenir, boylece kalinlik hissi olusur.
	 */
	static void logo(DrawContext c, TextRenderer tr, float cx, float cy, float scale, float angle, float alpha) {
		if (scale < 0.05f) return;

		// Yumusak parlama
		int gr = (int) (scale * 12f);
		float pulse = 0.85f + 0.15f * (float) Math.sin(System.currentTimeMillis() / 350.0);
		Theme.disc(c, (int) cx, (int) cy, gr, Theme.alpha(Theme.accent(), (int) (16 * alpha * pulse)));
		Theme.disc(c, (int) cx, (int) cy, (int) (gr * 0.7f), Theme.alpha(Theme.accent(), (int) (22 * alpha * pulse)));
		Theme.disc(c, (int) cx, (int) cy, (int) (gr * 0.4f), Theme.alpha(Theme.accentLight(), (int) (26 * alpha * pulse)));

		Text t = Text.literal("55N").styled(s -> s.withBold(true));
		int tw = tr.getWidth(t);
		final int layers = 14;
		float cos = (float) Math.cos(angle);
		float sin = (float) Math.sin(angle);
		float cs = Math.abs(cos) < 0.03f ? (cos < 0f ? -0.03f : 0.03f) : cos;
		boolean front = cos >= 0f;
		float depth = 0.75f;
		int a255 = Math.max(8, Math.min(255, (int) (255 * alpha)));

		var m = c.getMatrices();
		for (int n = 0; n <= layers; n++) {
			int i = front ? n : layers - n; // 0 = arka, layers = on
			float z = (i - layers / 2f) * depth;
			float k = i / (float) layers;
			boolean top = front ? i == layers : i == 0;
			int color;
			if (top) {
				color = Theme.lerp(Theme.accentLight(), 0xFFFFFFFF, 0.6f);
			} else {
				color = Theme.lerp(Theme.accentDark(), Theme.accent(), front ? k : 1f - k);
			}
			color = Theme.alpha(color, a255);

			m.pushMatrix();
			m.translate(cx + z * sin * scale, cy - z * 0.15f * scale);
			m.scale(scale * cs, scale);
			c.drawText(tr, t, -tw / 2, -4, color, false);
			m.popMatrix();
		}
	}
}

package com.n55.menu;

import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

/**
 * NameTag Studio cizim mantigi. Yalnizca oyunun zaten gosterdigi oyuncu isim etiketlerinin
 * gorunumunu degistirir (boyut, renk, golge, kalin/italik, mesafe). Gizli oyuncu gostermez,
 * etiketi olmayan birine etiket eklemez.
 */
public final class NameTagFx {
	private NameTagFx() {
	}

	private static boolean pushed;
	private static Text savedName;
	private static PlayerEntityRenderState savedState;

	static NameTagMod mod() {
		return Modules.NAMETAG;
	}

	/** Mixin HEAD: true donerse etiket hic cizilmez (yalnizca "en fazla mesafe" asildiginda). */
	public static boolean begin(EntityRenderState state, MatrixStack matrices) {
		pushed = false;
		Diag.hit("nametag");
		NameTagMod m = mod();
		if (m == null || !m.enabled() || !(state instanceof PlayerEntityRenderState ps)) return false;
		double dist = Math.sqrt(Math.max(0.0, ps.squaredDistanceToCamera));
		float maxD = m.num("maxdist");
		if (maxD < 100f && dist > maxD) return true;
		float s = m.scaleFor(dist);
		var p = ps.nameLabelPos;
		if (p != null && Math.abs(s - 1f) > 0.01f) {
			matrices.push();
			matrices.translate(p.x, p.y, p.z);
			matrices.scale(s, s, s);
			matrices.translate(-p.x, -p.y, -p.z);
			pushed = true;
		}
		if (ps.displayName != null) {
			Text styled = m.style(ps.displayName);
			if (styled != null) {
				savedName = ps.displayName;
				savedState = ps;
				ps.displayName = styled;
			}
		}
		return false;
	}

	/** Mixin RETURN: yapilan degisiklikleri geri al. */
	public static void end(EntityRenderState state, MatrixStack matrices) {
		if (pushed) {
			matrices.pop();
			pushed = false;
		}
		if (savedState != null) {
			savedState.displayName = savedName;
			savedState = null;
			savedName = null;
		}
	}

	static Style baseStyle(NameTagMod m) {
		return m.baseStyle();
	}
}

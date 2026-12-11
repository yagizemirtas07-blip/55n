package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.List;

/** Ekranda cizilen iki panel: envanter ve yetkili listesi. */
public final class Panels {
	public static final int SLOT = 18;
	private static final int LINE = 10;

	public record Rect(int x, int y, int w, int h) {
		public boolean contains(double px, double py) {
			return px >= x && px < x + w && py >= y && py < y + h;
		}
	}

	private Panels() {
	}

	// ---------- boyutlar ----------

	private static int invW() {
		return SLOT * 9 + 8;
	}

	private static int invH() {
		int h = Theme.HEADER + 4 + SLOT * 3 + 4;
		if (N55Config.I.showHotbarRow) h += 4 + SLOT;
		return h;
	}

	private static Text staffTitle(int count) {
		return Text.literal("Yetkililer (" + count + ")");
	}

	private static String emptyHint() {
		return "Tab: " + StaffTracker.tabCount() + " oyuncu";
	}

	private static int staffW(TextRenderer tr, List<Text> list) {
		int w = 4 + tr.getWidth(Theme.brand()) + 4 + tr.getWidth(staffTitle(list.size())) + 12;
		if (list.isEmpty()) {
			w = Math.max(w, tr.getWidth("Aktif yetkili yok") + 14);
			w = Math.max(w, tr.getWidth(emptyHint()) + 14);
		}
		for (Text t : list) {
			w = Math.max(w, tr.getWidth(t) + 18);
		}
		return w;
	}

	private static int staffH(List<Text> list) {
		int rows = list.isEmpty() ? 2 : list.size();
		return Theme.HEADER + 4 + rows * LINE + 3;
	}

	// ---------- sinirlar (ekran koordinatlari) ----------

	public static Rect invBounds(MinecraftClient mc) {
		return bounds(mc, N55Config.I.invX, N55Config.I.invY, invW(), invH(), N55Config.I.invScale);
	}

	public static Rect staffBounds(MinecraftClient mc) {
		List<Text> list = StaffTracker.get();
		return bounds(mc, N55Config.I.staffX, N55Config.I.staffY,
			staffW(mc.textRenderer, list), staffH(list), N55Config.I.staffScale);
	}

	private static Rect bounds(MinecraftClient mc, int x, int y, int w, int h, float scale) {
		int sw = (int) Math.ceil(w * scale);
		int sh = (int) Math.ceil(h * scale);
		int maxX = Math.max(0, mc.getWindow().getScaledWidth() - sw);
		int maxY = Math.max(0, mc.getWindow().getScaledHeight() - sh);
		return new Rect(Math.max(0, Math.min(x, maxX)), Math.max(0, Math.min(y, maxY)), sw, sh);
	}

	// ---------- HUD ----------

	public static void renderHud(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.options.hudHidden) return;
		if (mc.currentScreen instanceof HudEditScreen) return;
		N55Config c = N55Config.I;
		if (c.inventoryEnabled) drawInventory(ctx, mc);
		if (c.staffEnabled) drawStaff(ctx, mc);
	}

	public static void drawInventory(DrawContext ctx, MinecraftClient mc) {
		Rect r = invBounds(mc);
		float scale = N55Config.I.invScale;
		int w = invW();
		int h = invH();
		var m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(r.x(), r.y());
		m.scale(scale, scale);

		Theme.panel(ctx, mc.textRenderer, w, h, Text.literal("Envanter"));

		var player = mc.player;
		if (player != null) {
			var inv = player.getInventory();
			int gx = 4;
			int gy = Theme.HEADER + 4;
			for (int row = 0; row < 3; row++) {
				for (int col = 0; col < 9; col++) {
					slot(ctx, mc, inv.getStack(9 + row * 9 + col), gx + col * SLOT, gy + row * SLOT);
				}
			}
			if (N55Config.I.showHotbarRow) {
				int hy = gy + 3 * SLOT + 4;
				for (int col = 0; col < 9; col++) {
					slot(ctx, mc, inv.getStack(col), gx + col * SLOT, hy);
				}
			}
		}
		m.popMatrix();
	}

	private static void slot(DrawContext ctx, MinecraftClient mc, ItemStack stack, int x, int y) {
		Theme.rect(ctx, x, y, SLOT - 1, SLOT - 1, Theme.SLOT_BG);
		if (!stack.isEmpty()) {
			ctx.drawItem(stack, x + 1, y + 1);
			ctx.drawStackOverlay(mc.textRenderer, stack, x + 1, y + 1);
		}
	}

	public static void drawStaff(DrawContext ctx, MinecraftClient mc) {
		Rect r = staffBounds(mc);
		float scale = N55Config.I.staffScale;
		TextRenderer tr = mc.textRenderer;
		List<Text> list = StaffTracker.get();
		int w = staffW(tr, list);
		int h = staffH(list);
		var m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(r.x(), r.y());
		m.scale(scale, scale);

		Theme.panel(ctx, tr, w, h, staffTitle(list.size()));

		int y = Theme.HEADER + 4;
		if (list.isEmpty()) {
			ctx.drawText(tr, "Aktif yetkili yok", 6, y, Theme.GRAY, false);
			ctx.drawText(tr, emptyHint(), 6, y + LINE, Theme.GRAY, false);
		} else {
			for (Text t : list) {
				Theme.rect(ctx, 5, y + 3, 3, 3, Theme.GREEN);
				ctx.drawText(tr, t, 12, y, Theme.WHITE, true);
				y += LINE;
			}
		}
		m.popMatrix();
	}
}

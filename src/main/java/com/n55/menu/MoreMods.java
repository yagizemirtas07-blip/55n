package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Ek moduller: hepsi sadece bilgi / gorunum / kolaylik. Rakibe avantaj saglayan bir sey yok. */
final class MoreMods {
	private MoreMods() {
	}

	static final class DirectionHud extends TextHud {
		DirectionHud() {
			super("direction", "Pusula", "Baktığın yönü ve açıyı (yaw/pitch) gösterir.", false, 6, 190);
			addBool("angles", "Açıları göster", true);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			var p = mc.player;
			if (p == null) return List.of();
			float yaw = ((p.getYaw() % 360f) + 360f) % 360f;
			String[] names = {"G", "GB", "B", "KB", "K", "KD", "D", "GD"};
			String dir = names[Math.round(yaw / 45f) % 8];
			List<Text> out = new ArrayList<>();
			out.add(kv("Yön", dir));
			if (flag("angles")) {
				out.add(kv("Yaw", String.format(Locale.ROOT, "%.0f°", yaw)));
				out.add(kv("Pitch", String.format(Locale.ROOT, "%.0f°", p.getPitch())));
			}
			return out;
		}
	}

	static final class WorldTimeHud extends TextHud {
		WorldTimeHud() {
			super("worldtime", "Oyun Saati", "Oyun içi saati ve kaçıncı gün olduğunu gösterir.", false, 6, 230);
			addBool("day", "Gün sayısı", true);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			if (mc.world == null) return List.of();
			long t = mc.world.getTimeOfDay();
			long dt = ((t % 24000L) + 24000L) % 24000L;
			int hour = (int) ((dt / 1000L + 6L) % 24L);
			int min = (int) ((dt % 1000L) * 60L / 1000L);
			List<Text> out = new ArrayList<>();
			out.add(kv("Oyun", String.format(Locale.ROOT, "%02d:%02d", hour, min)));
			if (flag("day")) out.add(kv("Gün", String.valueOf(t / 24000L)));
			return out;
		}
	}

	static final class SessionHud extends TextHud {
		private long start = -1L;

		SessionHud() {
			super("session", "Oyun Süresi", "Bu oyuna girdiğinden beri geçen süreyi gösterir.", false, 60, 28);
		}

		@Override
		void tick(MinecraftClient mc) {
			if (mc.player == null) start = -1L;
			else if (start < 0L) start = System.currentTimeMillis();
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			if (start < 0L) return List.of();
			long s = (System.currentTimeMillis() - start) / 1000L;
			String v = s >= 3600L
				? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600L, (s / 60L) % 60L, s % 60L)
				: String.format(Locale.ROOT, "%02d:%02d", s / 60L, s % 60L);
			return List.of(kv("Süre", v));
		}
	}

	static final class HeldItemHud extends TextHud {
		HeldItemHud() {
			super("helditem", "Eldeki Eşya", "Elindeki eşyanın adını ve dayanıklılığını gösterir.", false, 6, 260);
			addBool("dura", "Dayanıklılık", true);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			var p = mc.player;
			if (p == null) return List.of();
			ItemStack s = p.getMainHandStack();
			if (s.isEmpty()) return List.of();
			List<Text> out = new ArrayList<>();
			out.add(kv("Eşya", s.getName().getString()));
			if (flag("dura") && s.isDamageable()) {
				int left = s.getMaxDamage() - s.getDamage();
				out.add(kv("Dayanıklılık", left + "/" + s.getMaxDamage()));
			}
			return out;
		}
	}

	static final class LightHud extends TextHud {
		LightHud() {
			super("light", "Işık Seviyesi", "Durduğun yerdeki ışık seviyesini gösterir.", false, 6, 290);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			if (mc.player == null || mc.world == null) return List.of();
			int l = mc.world.getLightLevel(mc.player.getBlockPos());
			return List.of(kv("Işık", String.valueOf(l)));
		}
	}

	static final class ServerHud extends TextHud {
		ServerHud() {
			super("serverinfo", "Sunucu Bilgisi", "Bağlı olduğun sunucuyu ve oyuncu sayısını gösterir.", false, 6, 316);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			var h = mc.getNetworkHandler();
			if (h == null) return List.of();
			var info = mc.getCurrentServerEntry();
			List<Text> out = new ArrayList<>();
			out.add(kv("Sunucu", info == null ? "Tek oyunculu" : info.address));
			out.add(kv("Oyuncu", String.valueOf(h.getListedPlayerListEntries().size())));
			return out;
		}
	}

	static final class DeathPosHud extends TextHud {
		private boolean seen;
		private String where = "";

		DeathPosHud() {
			super("deathpos", "Ölüm Konumu", "Son öldüğün yerin koordinatını hatırlar.", false, 6, 342);
		}

		@Override
		void tick(MinecraftClient mc) {
			if (mc.currentScreen instanceof DeathScreen) {
				if (!seen && mc.player != null) {
					seen = true;
					where = (int) Math.floor(mc.player.getX()) + " " + (int) Math.floor(mc.player.getY())
						+ " " + (int) Math.floor(mc.player.getZ());
				}
			} else {
				seen = false;
			}
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			if (where.isEmpty()) return List.of();
			return List.of(kv("Ölüm", where));
		}
	}

	static final class FpsGraphHud extends HudMod {
		private final Deque<Integer> hist = new ArrayDeque<>();
		private int ticks;

		FpsGraphHud() {
			super("fpsgraph", "FPS Grafiği", Cat.HUD, "Son saniyelerdeki FPS değişimini çizgi olarak gösterir.",
				false, 110, 28, true);
		}

		@Override
		void tick(MinecraftClient mc) {
			if (++ticks % 2 != 0) return;
			hist.addLast(mc.getCurrentFps());
			while (hist.size() > 60) hist.pollFirst();
		}

		@Override
		int[] size(MinecraftClient mc) {
			return new int[] {72, 34};
		}

		@Override
		void paint(DrawContext ctx, MinecraftClient mc, int w, int h) {
			if (flag("bg")) Theme.round(ctx, 0, 0, w, h, 0x99080A12);
			int max = 30;
			for (int v : hist) max = Math.max(max, v);
			int x = 6;
			for (int v : hist) {
				int bh = Math.max(1, (int) ((h - 12) * (v / (float) max)));
				ctx.fill(x, h - 4 - bh, x + 1, h - 4, Theme.alpha(Theme.accentLight(), 0xDD));
				x++;
			}
			ctx.drawText(mc.textRenderer, "FPS " + mc.getCurrentFps(), 6, 3, Theme.WHITE, true);
		}
	}

	/** Ekranin kenarinda tema renginde yumusak bir cerceve. */
	static final class ScreenBorderMod extends Mod {
		ScreenBorderMod() {
			super("border", "Ekran Çerçevesi", Cat.GORSEL, "Ekranın kenarlarına tema renginde yumuşak bir ışık çerçevesi çizer.", false);
			addNum("size", "Kalınlık", 2, 24, 1, 10, 0, " px");
			addNum("alpha", "Parlaklık", 10, 100, 5, 45, 0, "%");
			addBool("pulse", "Nefes efekti", true);
		}

		@Override
		void overlay(DrawContext ctx, MinecraftClient mc) {
			if (mc.currentScreen != null) return;
			int w = mc.getWindow().getScaledWidth();
			int h = mc.getWindow().getScaledHeight();
			int th = (int) num("size");
			float pulse = flag("pulse") ? 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 700.0) : 1f;
			float base = num("alpha") / 100f * pulse;
			for (int i = 0; i < th; i++) {
				int a = (int) (255 * base * (1f - i / (float) th) * 0.6f);
				if (a < 2) continue;
				int c = Theme.alpha(Theme.accent(), a);
				ctx.fill(0, i, w, i + 1, c);
				ctx.fill(0, h - 1 - i, w, h - i, c);
				ctx.fill(i, i, i + 1, h - i, c);
				ctx.fill(w - 1 - i, i, w - i, h - i, c);
			}
		}
	}

	/** Zirh bozulmak uzereyken ekranda uyari yazisi cikarir. */
	static final class ArmorWarnMod extends Mod {
		ArmorWarnMod() {
			super("armorwarn", "Zırh Uyarısı", Cat.YARDIMCI, "Zırhın dayanıklılığı azalınca ekranda uyarı gösterir.", false);
			addNum("percent", "Uyarı sınırı", 5, 50, 5, 15, 0, "%");
		}

		@Override
		void overlay(DrawContext ctx, MinecraftClient mc) {
			var p = mc.player;
			if (p == null || mc.currentScreen != null) return;
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			String low = null;
			for (EquipmentSlot sl : slots) {
				ItemStack s = p.getEquippedStack(sl);
				if (s.isEmpty() || !s.isDamageable()) continue;
				int left = s.getMaxDamage() - s.getDamage();
				if (left * 100f / s.getMaxDamage() <= num("percent")) {
					low = s.getName().getString();
					break;
				}
			}
			if (low == null) return;
			float blink = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 200.0);
			String t = "Zırhın bozulmak üzere: " + low;
			int w = mc.getWindow().getScaledWidth();
			int x = (w - mc.textRenderer.getWidth(t)) / 2;
			ctx.drawText(mc.textRenderer, t, x, 40, Theme.alpha(0xFFFF5555, (int) (255 * blink)), true);
		}
	}

	/** Kamerayi oyuncunun bakisindan bagimsiz dondurur; yuruyus ve nisan yonu degismez. */
	static final class FreelookMod extends Mod {
		private boolean on;
		private boolean active;
		private Perspective saved;

		FreelookMod() {
			super("freelook", "Freelook", Cat.GORSEL,
				"Tuşa basınca kamerayı oyuncunun yönünden bağımsız döndürür; yürüme ve bakış yönün değişmez.", false);
			addChoice("mode", "Mod", new String[] {"Basılı tut", "Aç/kapat"}, 0);
			addNum("sens", "Hassasiyet", 0.2f, 2f, 0.1f, 1f, 1, "x");
			addNum("pitch", "Dikey sınır", 30, 90, 5, 90, 0, "°");
			addBool("invert", "Dikeyi ters çevir", false);
			addBool("third", "3. şahıs kamera", true);
			addBool("ease", "Bırakınca yumuşak dön", true);
			addBool("indicator", "Ekranda göstergeyi göster", true);
		}

		@Override
		void overlay(net.minecraft.client.gui.DrawContext ctx, MinecraftClient mc) {
			if (!active || !flag("indicator") || mc.currentScreen != null) return;
			String t = "FREELOOK";
			int tw = mc.textRenderer.getWidth(t);
			int w = tw + 16;
			int x = (mc.getWindow().getScaledWidth() - w) / 2;
			int y = 8;
			ctx.fill(x, y, x + w, y + 14, 0xCC0B0D12);
			ctx.fill(x, y, x + w, y + 1, 0xFF2F7BFF);
			ctx.drawText(mc.textRenderer, t, x + 8, y + 3, 0xFFE9ECF3, false);
		}

		@Override
		void tick(MinecraftClient mc) {
			Freelook.tick();
			boolean want = false;
			if (mc.player != null && mc.currentScreen == null && enabled() && N55Mod.freelookKey != null) {
				if (pick("mode") == 1) {
					while (N55Mod.freelookKey.wasPressed()) on = !on;
					want = on;
				} else {
					want = N55Mod.freelookKey.isPressed();
				}
			} else {
				on = false;
			}
			Freelook.sens = num("sens");
			Freelook.limit = num("pitch");
			Freelook.invert = flag("invert");
			if (want && !active) {
				Freelook.start(mc.player.getYaw(), mc.player.getPitch());
				if (flag("third")) {
					saved = mc.options.getPerspective();
					mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
				}
				active = true;
			} else if (!want && active) {
				Freelook.stop(flag("ease"));
				if (saved != null) {
					mc.options.setPerspective(saved);
					saved = null;
				}
				active = false;
			}
		}

		@Override
		void onToggle(boolean enabledNow) {
			if (!enabledNow) on = false;
		}
	}

	/** Acik modullerin listesi. */
	static final class ActiveModsHud extends TextHud {
		ActiveModsHud() {
			super("activemods", "Aktif Modüller", "Açık olan modülleri liste halinde gösterir.", false, 5000, 40);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			List<Text> out = new ArrayList<>();
			int rgb = Theme.accentLight() & 0xFFFFFF;
			for (Mod m : Modules.ALL) {
				if (m == this || !m.enabled()) continue;
				if (out.size() >= 12) break;
				out.add(Text.literal(m.name).styled(st -> st.withColor(rgb)));
			}
			return out;
		}
	}

	/** Can, aclik ve seviye. */
	static final class PlayerInfoHud extends TextHud {
		PlayerInfoHud() {
			super("playerinfo", "Oyuncu Bilgisi", "Canını, açlığını ve seviyeni gösterir.", false, 6, 370);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			var p = mc.player;
			if (p == null) return List.of();
			return List.of(
				kv("Can", String.format(Locale.ROOT, "%.1f/%.0f", p.getHealth(), p.getMaxHealth())),
				kv("Açlık", String.valueOf(p.getHungerManager().getFoodLevel())),
				kv("Seviye", String.valueOf(p.experienceLevel)));
		}
	}
}

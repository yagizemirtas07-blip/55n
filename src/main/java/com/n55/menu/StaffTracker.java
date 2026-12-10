package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Tab listesinde herkese gorunen yetkilileri bulur.
 *
 * Sadece sunucunun tab listesinde gosterdigi oyunculara bakar. Tab listesinden gizlenen
 * (vanish) oyuncular zaten bu listede olmaz; bu mod onlari ortaya cikarmaya calismaz.
 */
public final class StaffTracker {
	private static List<Text> staff = List.of();
	private static int ticks;

	private StaffTracker() {
	}

	public static List<Text> get() {
		return staff;
	}

	public static void refreshNow(MinecraftClient mc) {
		ticks = 0;
		update(mc);
	}

	public static void tick(MinecraftClient mc) {
		if (!N55Config.I.staffEnabled) return;
		if (++ticks % 10 != 0) return;
		update(mc);
	}

	private static void update(MinecraftClient mc) {
		ClientPlayNetworkHandler handler = mc.getNetworkHandler();
		if (handler == null || mc.inGameHud == null) {
			staff = List.of();
			return;
		}
		PlayerListHud hud = mc.inGameHud.getPlayerListHud();
		List<Text> out = new ArrayList<>();
		for (PlayerListEntry entry : handler.getListedPlayerListEntries()) {
			String name = entry.getProfile().name();
			Text shown = hud.getPlayerName(entry);
			if (isStaff(name, shown.getString())) {
				out.add(shown);
			}
		}
		out.sort(Comparator.comparing(Text::getString, String.CASE_INSENSITIVE_ORDER));
		staff = out;
	}

	private static boolean isStaff(String name, String shown) {
		N55Config cfg = N55Config.I;
		for (String s : cfg.staffNames) {
			if (s.equalsIgnoreCase(name)) return true;
		}
		String lowerName = name.toLowerCase(Locale.ROOT);
		// Oyuncu adini cikar, geriye kalan on ek / son ek icinde anahtar kelime ara.
		String rest = shown.toLowerCase(Locale.ROOT).replace(lowerName, " ");
		for (String k : cfg.staffKeywords) {
			String key = k.toLowerCase(Locale.ROOT).trim();
			if (!key.isEmpty() && rest.contains(key)) return true;
		}
		return false;
	}
}

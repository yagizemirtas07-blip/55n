package com.n55.menu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Ayarlar. .minecraft/config/n55menu.json dosyasinda saklanir. */
public final class N55Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("n55menu.json");

	public static N55Config I = new N55Config();

	public boolean inventoryEnabled = true;
	public boolean showHotbarRow = true;
	public boolean staffEnabled = true;

	public int invX = 6;
	public int invY = 6;
	public float invScale = 1.0f;

	public int staffX = 6;
	public int staffY = 96;
	public float staffScale = 1.0f;

	/** Elle eklenen yetkili oyuncu adlari (menuden eklenir). */
	public List<String> staffNames = new ArrayList<>();

	/**
	 * Tab listesindeki on ek / gorunen ad bu kelimelerden birini iceriyorsa oyuncu yetkili sayilir.
	 * Sadece tab listesinde gorunen oyunculara bakilir.
	 */
	public List<String> staffKeywords = new ArrayList<>(List.of(
		"owner", "admin", "mod", "helper", "staff", "yetkili", "kurucu", "sorumlu", "moderatör", "destek"
	));

	public static void load() {
		if (!Files.exists(FILE)) {
			save();
			return;
		}
		try (Reader r = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
			N55Config loaded = GSON.fromJson(r, N55Config.class);
			if (loaded != null) {
				if (loaded.staffNames == null) loaded.staffNames = new ArrayList<>();
				if (loaded.staffKeywords == null) loaded.staffKeywords = new ArrayList<>();
				loaded.invScale = clampScale(loaded.invScale);
				loaded.staffScale = clampScale(loaded.staffScale);
				I = loaded;
			}
		} catch (Exception e) {
			System.err.println("[55N Menu] Ayar dosyasi okunamadi, varsayilanlar kullaniliyor: " + e);
		}
	}

	public static void save() {
		try (Writer w = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
			GSON.toJson(I, w);
		} catch (IOException e) {
			System.err.println("[55N Menu] Ayar dosyasi yazilamadi: " + e);
		}
	}

	public void resetPositions() {
		invX = 6;
		invY = 6;
		staffX = 6;
		staffY = 96;
		save();
	}

	public static float clampScale(float v) {
		if (Float.isNaN(v)) return 1.0f;
		v = Math.max(0.5f, Math.min(2.0f, v));
		return Math.round(v * 10f) / 10f;
	}
}

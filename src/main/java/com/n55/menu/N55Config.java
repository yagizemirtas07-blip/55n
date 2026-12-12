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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ayarlar. .minecraft/config/n55menu.json dosyasinda saklanir. */
public final class N55Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("n55menu.json");

	public static N55Config I = new N55Config();

	// Yetkili ve envanter modulleri (eski ayarlar, uyumluluk icin ayri tutulur)
	public boolean inventoryEnabled = true;
	public boolean staffEnabled = true;
	public boolean staffAlert = true;
	public boolean autoKeywords = true;

	// Genel
	public boolean introEnabled = true;
	public boolean nebula = true;
	public boolean notify = true;
	public int themeIndex = 0;
	public int customAccent = 0xFF1E6BFF;
	public int customSecondary = 0xFF7B3DFF;

	// Menu gorunumu
	public float uiAlpha = 95f;
	public float animSpeed = 1f;
	public boolean animations = true;
	public List<String> collapsed = new ArrayList<>();
	public float notifyTime = 3.5f;
	/** 0 sag alt, 1 sag ust, 2 sol alt, 3 sol ust */
	public int notifyPos = 0;
	/** Kayitli ozel temalar: {ana1, ikincil1, ana2, ikincil2, ana3, ikincil3}; 0 = bos */
	public int[] savedThemes = new int[6];
	public List<String> favorites = new ArrayList<>();
	public List<String> recent = new ArrayList<>();
	/** 0 = TENGO x ATSQ, 1 = 55N */
	public int brand = 0;
	public float menuScale = 1f;
	public float panelWidth = 118f;
	public float winW = 100f;
	public float winH = 100f;
	/** Panel gorunumunde sutun konumlari (sutun id -> {x, y}). */
	public Map<String, int[]> panelPos = new HashMap<>();

	// Modul ayarlari: "modulId" ve "modulId.ayarAnahtari" seklinde
	public Map<String, Boolean> enabled = new HashMap<>();
	public Map<String, Boolean> flags = new HashMap<>();
	public Map<String, Float> nums = new HashMap<>();
	public Map<String, Integer> picks = new HashMap<>();
	public Map<String, int[]> pos = new HashMap<>();

	/** Rutbe secicide isaretlenen yetkili rutbeleri (normalize edilmis anahtarlar). */
	public List<String> staffRanks = new ArrayList<>();

	/** Elle eklenen oyuncu adlari (istege bagli, ayar dosyasindan). */
	public List<String> staffNames = new ArrayList<>();

	/**
	 * Tab listesindeki rutbe on eki bu kelimelerden biriyse oyuncu yetkili sayilir.
	 * Buyuk/kucuk harf, Turkce harfler ve ozel yazi tipleri normalize edilir.
	 */
	public List<String> staffKeywords = new ArrayList<>(List.of(
		"owner", "founder", "admin", "administrator", "mod", "moderator", "helper", "staff",
		"yetkili", "yonetici", "kurucu", "sorumlu", "destek", "support", "developer"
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
				if (loaded.staffRanks == null) loaded.staffRanks = new ArrayList<>();
				if (loaded.staffKeywords == null) loaded.staffKeywords = new ArrayList<>();
				if (loaded.enabled == null) loaded.enabled = new HashMap<>();
				if (loaded.flags == null) loaded.flags = new HashMap<>();
				if (loaded.nums == null) loaded.nums = new HashMap<>();
				if (loaded.picks == null) loaded.picks = new HashMap<>();
				if (loaded.pos == null) loaded.pos = new HashMap<>();
				if (loaded.panelPos == null) loaded.panelPos = new HashMap<>();
			if (loaded.collapsed == null) loaded.collapsed = new ArrayList<>();
				if (loaded.collapsed == null) loaded.collapsed = new ArrayList<>();
			if (loaded.favorites == null) loaded.favorites = new ArrayList<>();
			if (loaded.recent == null) loaded.recent = new ArrayList<>();
			if (loaded.savedThemes == null || loaded.savedThemes.length < 6) loaded.savedThemes = new int[6];
				if (loaded.favorites == null) loaded.favorites = new ArrayList<>();
				if (loaded.recent == null) loaded.recent = new ArrayList<>();
				if (loaded.savedThemes == null || loaded.savedThemes.length < 6) loaded.savedThemes = new int[6];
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

	/** Mevcut ayarlari profil dosyasina kaydeder (n55menu-profilN.json). */
	public static void saveProfile(int n) {
		Path p = FILE.resolveSibling("n55menu-profil" + n + ".json");
		try (Writer w = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
			GSON.toJson(I, w);
		} catch (IOException e) {
			System.err.println("[55N Menu] Profil yazilamadi: " + e);
		}
	}

	/** Profili yukler. Profil yoksa false doner. */
	public static boolean loadProfile(int n) {
		Path p = FILE.resolveSibling("n55menu-profil" + n + ".json");
		if (!Files.exists(p)) return false;
		try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
			N55Config loaded = GSON.fromJson(r, N55Config.class);
			if (loaded == null) return false;
			if (loaded.staffNames == null) loaded.staffNames = new ArrayList<>();
			if (loaded.staffRanks == null) loaded.staffRanks = new ArrayList<>();
			if (loaded.staffKeywords == null) loaded.staffKeywords = new ArrayList<>();
			if (loaded.enabled == null) loaded.enabled = new HashMap<>();
			if (loaded.flags == null) loaded.flags = new HashMap<>();
			if (loaded.nums == null) loaded.nums = new HashMap<>();
			if (loaded.picks == null) loaded.picks = new HashMap<>();
			if (loaded.pos == null) loaded.pos = new HashMap<>();
			if (loaded.panelPos == null) loaded.panelPos = new HashMap<>();
			I = loaded;
			save();
			return true;
		} catch (Exception e) {
			System.err.println("[55N Menu] Profil okunamadi: " + e);
			return false;
		}
	}

	/** Son kullanilan moduller (en yeni basta, en fazla 6). */
	public void markRecent(String id) {
		recent.remove(id);
		recent.add(0, id);
		while (recent.size() > 6) recent.remove(recent.size() - 1);
	}

	public void resetPositions() {
		pos.clear();
		save();
	}

	public void resetAll() {
		enabled.clear();
		flags.clear();
		nums.clear();
		picks.clear();
		pos.clear();
		inventoryEnabled = true;
		staffEnabled = true;
		staffAlert = true;
		autoKeywords = true;
		save();
	}
}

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
	/** Menu olcegi (yazi okunabilirligi) ve panel sutun genisligi. */
	public boolean setupDone;
	/** Efekt kalitesi carpani (Performance Center). */
	public float fxQuality = 1f;
	public boolean animOpen = true;
	public boolean animClose = true;
	public boolean animHover = true;
	/** Bildirim (toast) kayma animasyonu. */
	public boolean animNotify = true;
	public float animIntensity = 1f;
	public float skyOpacity = 1f;
	public int perfProfile = 0;
	/** 0 = Klasik, 1 = Panel */
	public int defaultGui;
	public float uiScale = 1.25f;
	public float colW = 150f;
	/** Kayitli temalar: "ad\tana\tikincil" */
	public List<String> themes = new ArrayList<>();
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
			if (loaded.themes == null) loaded.themes = new ArrayList<>();
				if (loaded.themes == null) loaded.themes = new ArrayList<>();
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

	// ------------------------------------------------ isimli profiller

	private static String safe(String n) {
		String s = n == null ? "" : n.trim().replaceAll("[^\\p{L}\\p{N}._-]", "_");
		return s.isEmpty() ? "profil" : s;
	}

	private static Path pf(String name) {
		return FILE.resolveSibling("n55menu-p-" + safe(name) + ".json");
	}

	private static void normalize(N55Config c) {
		if (c.staffNames == null) c.staffNames = new ArrayList<>();
		if (c.staffRanks == null) c.staffRanks = new ArrayList<>();
		if (c.staffKeywords == null) c.staffKeywords = new ArrayList<>();
		if (c.enabled == null) c.enabled = new HashMap<>();
		if (c.flags == null) c.flags = new HashMap<>();
		if (c.nums == null) c.nums = new HashMap<>();
		if (c.picks == null) c.picks = new HashMap<>();
		if (c.pos == null) c.pos = new HashMap<>();
		if (c.panelPos == null) c.panelPos = new HashMap<>();
		if (c.collapsed == null) c.collapsed = new ArrayList<>();
		if (c.themes == null) c.themes = new ArrayList<>();
		if (c.favorites == null) c.favorites = new ArrayList<>();
		if (c.recent == null) c.recent = new ArrayList<>();
		if (c.savedThemes == null || c.savedThemes.length < 6) c.savedThemes = new int[6];
	}

	public static List<String> listProfiles() {
		List<String> out = new ArrayList<>();
		try (var st = Files.list(FILE.getParent())) {
			st.map(p -> p.getFileName().toString())
				.filter(n -> n.startsWith("n55menu-p-") && n.endsWith(".json"))
				.forEach(n -> out.add(n.substring(10, n.length() - 5)));
		} catch (IOException | RuntimeException e) {
			System.err.println("[55N Menu] Profil listesi okunamadi: " + e);
		}
		java.util.Collections.sort(out);
		return out;
	}

	public static boolean saveProfileNamed(String name) {
		try (Writer w = Files.newBufferedWriter(pf(name), StandardCharsets.UTF_8)) {
			GSON.toJson(I, w);
			return true;
		} catch (IOException e) {
			System.err.println("[55N Menu] Profil yazilamadi: " + e);
			return false;
		}
	}

	/** Profili yukler; bozuk dosyada mevcut ayarlara dokunmaz. */
	public static boolean loadProfileNamed(String name) {
		Path p = pf(name);
		if (!Files.exists(p)) return false;
		try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
			N55Config loaded = GSON.fromJson(r, N55Config.class);
			if (loaded == null) return false;
			normalize(loaded);
			I = loaded;
			save();
			return true;
		} catch (Exception e) {
			System.err.println("[55N Menu] Profil okunamadi: " + e);
			return false;
		}
	}

	public static boolean deleteProfileNamed(String name) {
		try {
			return Files.deleteIfExists(pf(name));
		} catch (IOException e) {
			return false;
		}
	}

	public static String copyProfileNamed(String name) {
		String base = safe(name) + "-kopya";
		String target = base;
		int i = 2;
		while (Files.exists(pf(target))) target = base + i++;
		try {
			Files.copy(pf(name), pf(target));
			return target;
		} catch (IOException e) {
			return null;
		}
	}

	public static String exportJson() {
		return new com.google.gson.Gson().toJson(I);
	}

	/** Panodan gelen JSON'u profil olarak kaydeder (mevcut ayarlari degistirmez). */
	public static boolean importProfile(String name, String json) {
		try {
			N55Config c = new com.google.gson.Gson().fromJson(json, N55Config.class);
			if (c == null) return false;
			normalize(c);
			try (Writer w = Files.newBufferedWriter(pf(name), StandardCharsets.UTF_8)) {
				GSON.toJson(c, w);
			}
			return true;
		} catch (Exception e) {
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

package com.n55.menu.api;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Eklentilerin tanimladigi modul. Ayarlar 55N menulerinde otomatik gorunur, kaydedilir ve
 * ayni modul altyapisini (favori, arama, tus atama) kullanir.
 * Kategori: "HUD", "GORSEL" veya "YARDIMCI" (bilinmeyen deger GORSEL olur).
 */
public abstract class AddonModule {
	public final String id;
	public final String name;
	public final String description;
	public final String category;

	public record Setting(String type, String key, String label, float min, float max, float step, float def, String[] names) {
	}

	private final List<Setting> settings = new ArrayList<>();
	private ValueSource values;

	protected AddonModule(String id, String name, String description, String category) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category == null ? "GORSEL" : category;
	}

	public List<Setting> settings() {
		return settings;
	}

	protected final void addBool(String key, String label, boolean def) {
		settings.add(new Setting("bool", key, label, 0, 1, 1, def ? 1 : 0, null));
	}

	protected final void addNum(String key, String label, float min, float max, float step, float def) {
		settings.add(new Setting("num", key, label, min, max, step, def, null));
	}

	protected final void addChoice(String key, String label, String[] names, int def) {
		settings.add(new Setting("choice", key, label, 0, names.length - 1, 1, def, names));
	}

	public final boolean flag(String key) {
		return values != null && values.flag(key);
	}

	public final float num(String key) {
		return values == null ? 0f : values.num(key);
	}

	public final int pick(String key) {
		return values == null ? 0 : values.pick(key);
	}

	/** 55N tarafindan baglanir; eklenti cagirmaz. */
	public final void bind(ValueSource v) {
		this.values = v;
	}

	public interface ValueSource {
		boolean flag(String key);

		float num(String key);

		int pick(String key);
	}

	/** Modul acilinca. */
	public void onEnable() {
	}

	/** Modul kapaninca. */
	public void onDisable() {
	}

	/** Her oyun tick'inde (yalnizca modul aciksa). */
	public void onTick(MinecraftClient mc) {
	}

	/** HUD katmaninda (yalnizca modul aciksa, ekran acik degilken). */
	public void onRender(DrawContext ctx, MinecraftClient mc) {
	}
}

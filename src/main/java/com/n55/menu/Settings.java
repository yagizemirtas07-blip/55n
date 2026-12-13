package com.n55.menu;

import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Menunun genel ayarlari. Hem klasik menu hem panel gorunumu ayni listeyi kullanir. */
final class Settings {
	private Settings() {
	}

	private static int color(boolean secondary) {
		return secondary ? N55Config.I.customSecondary : N55Config.I.customAccent;
	}

	private static void channel(List<Opt> l, String label, boolean secondary, int shift) {
		l.add(new Opt.Num(label, 0, 255, 1, 0, "",
			() -> (float) ((color(secondary) >> shift) & 255),
			v -> {
				int nv = (color(secondary) & ~(255 << shift)) | (Math.round(v) << shift) | 0xFF000000;
				if (secondary) N55Config.I.customSecondary = nv;
				else N55Config.I.customAccent = nv;
				N55Config.I.themeIndex = Theme.CUSTOM;
			}));
	}

	static List<Opt> build() {
		List<Opt> l = new ArrayList<>();
		l.add(new Opt.Bool("Açılış animasyonu", () -> N55Config.I.introEnabled, v -> {
			N55Config.I.introEnabled = v;
			N55Config.save();
		}));
		l.add(new Opt.Bool("Nebula hareketi", () -> N55Config.I.nebula, v -> {
			N55Config.I.nebula = v;
			N55Config.save();
		}));
		l.add(new Opt.Bool("Ekran bildirimleri", () -> N55Config.I.notify, v -> {
			N55Config.I.notify = v;
			N55Config.save();
		}));
		l.add(new Opt.Choice("Bildirim yeri", new String[] {"Sağ alt", "Sağ üst", "Sol alt", "Sol üst"},
			() -> N55Config.I.notifyPos, v -> {
				N55Config.I.notifyPos = v;
				N55Config.save();
			}));
		l.add(new Opt.Num("Bildirim süresi", 1, 8, 0.5f, 1, " sn", () -> N55Config.I.notifyTime, v -> N55Config.I.notifyTime = v));

		l.add(new Opt.Bool("Animasyonlar", () -> N55Config.I.animations, v -> {
			N55Config.I.animations = v;
			N55Config.save();
		}));
		l.add(new Opt.Num("Animasyon hızı", 0.5f, 2f, 0.1f, 1, "x", () -> N55Config.I.animSpeed, v -> N55Config.I.animSpeed = v));
		l.add(new Opt.Choice("Tema", Theme.NAMES, () -> N55Config.I.themeIndex, v -> {
			N55Config.I.themeIndex = v;
			N55Config.save();
		}));
		l.add(new Opt.Swatch("Ana renk", Theme::accent));
		channel(l, "Özel ana R", false, 16);
		channel(l, "Özel ana G", false, 8);
		channel(l, "Özel ana B", false, 0);
		l.add(new Opt.Swatch("İkincil renk", Theme::secondary));
		channel(l, "Özel ikincil R", true, 16);
		channel(l, "Özel ikincil G", true, 8);
		channel(l, "Özel ikincil B", true, 0);

		for (int i = 0; i < 3; i++) {
			final int n = i;
			l.add(new Opt.Action("Temayı slot " + (n + 1) + "'e kaydet", () -> {
				N55Config.I.savedThemes[n * 2] = Theme.accent();
				N55Config.I.savedThemes[n * 2 + 1] = Theme.secondary();
				N55Config.save();
				Notify.push(Text.literal("Tema slot " + (n + 1) + " kaydedildi"));
			}));
			l.add(new Opt.Action("Tema slot " + (n + 1) + " uygula", () -> {
				if (N55Config.I.savedThemes[n * 2] == 0) {
					Notify.push(Text.literal("Tema slot " + (n + 1) + " boş"));
					return;
				}
				N55Config.I.customAccent = N55Config.I.savedThemes[n * 2];
				N55Config.I.customSecondary = N55Config.I.savedThemes[n * 2 + 1];
				N55Config.I.themeIndex = Theme.CUSTOM;
				N55Config.save();
				Notify.push(Text.literal("Tema slot " + (n + 1) + " uygulandı"));
			}));
		}
		l.add(new Opt.Num("Panel opaklığı", 40, 100, 5, 0, "%", () -> N55Config.I.uiAlpha, v -> N55Config.I.uiAlpha = v));
		l.add(new Opt.Num("Menü ölçeği", 0.8f, 2f, 0.05f, 2, "x", () -> N55Config.I.uiScale, v -> N55Config.I.uiScale = v));
		l.add(new Opt.Num("Sütun genişliği", 120, 200, 2, 0, " px", () -> N55Config.I.colW, v -> N55Config.I.colW = v));
		l.add(new Opt.Action("Hızlı ayarlar", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new QuickScreen())));
		l.add(new Opt.Action("Stüdyo (önizleme, animasyon, render)", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new StudioHub(0))));
		l.add(new Opt.Action("Eklenti yöneticisi", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new AddonScreen())));
		l.add(new Opt.Action("Gökyüzü stüdyosu (profiller, efektler)", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new SkyStudioScreen())));
		l.add(new Opt.Action("Tanılama (hata kaydı, kanca durumu)", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new DiagScreen())));
		l.add(new Opt.Action("Performans merkezi", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new PerfScreen())));
		l.add(new Opt.Action("Yardım merkezi", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new HelpScreen())));
		l.add(new Opt.Action("Kurulumu tekrar aç", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new SetupScreen())));
		l.add(new Opt.Action("Tema ve profil stüdyosu", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new StudioScreen())));
		l.add(new Opt.Num("Klasik genişlik", 70, 100, 5, 0, "%", () -> N55Config.I.winW, v -> N55Config.I.winW = v));
		l.add(new Opt.Num("Klasik yükseklik", 70, 100, 5, 0, "%", () -> N55Config.I.winH, v -> N55Config.I.winH = v));
		l.add(new Opt.Action("Panel konumlarını sıfırla", () -> {
			N55Config.I.panelPos.clear();
			N55Config.save();
		}));

		for (int i = 1; i <= 3; i++) {
			final int n = i;
			l.add(new Opt.Action("Profil " + n + " kaydet", () -> {
				N55Config.saveProfile(n);
				Notify.push(Text.literal("Profil " + n + " kaydedildi"));
			}));
			l.add(new Opt.Action("Profil " + n + " yükle", () -> {
				boolean ok = N55Config.loadProfile(n);
				Notify.push(Text.literal(ok ? "Profil " + n + " yüklendi" : "Profil " + n + " boş"));
			}));
		}

		l.add(new Opt.Action("FPS testi: menü açık", () -> Perf.start(true)));
		l.add(new Opt.Info(() -> "Açık: " + Perf.openResult));
		l.add(new Opt.Action("FPS testi: menü kapalı", () -> Perf.start(false)));
		l.add(new Opt.Info(() -> "Kapalı: " + Perf.closedResult));

		l.add(new Opt.Action("HUD konumlarını sıfırla", () -> N55Config.I.resetPositions()));
		l.add(new Opt.Action("Tüm ayarları sıfırla", () -> N55Config.I.resetAll()));
		return l;
	}
}

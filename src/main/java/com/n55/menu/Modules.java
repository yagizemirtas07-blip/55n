package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.GameOptions;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Tum moduller. Hepsi istemci tarafi, adil oyun: baskalarina karsi avantaj saglayan modul yok. */
final class Modules {
	static final List<Mod> ALL = new ArrayList<>();

	// ---- HUD ----
	static final FpsHud FPS = reg(new FpsHud());
	static final CpsHud CPS = reg(new CpsHud());
	static final KeysHud KEYS = reg(new KeysHud());
	static final CoordsHud COORDS = reg(new CoordsHud());
	static final PingHud PING = reg(new PingHud());
	static final ClockHud CLOCK = reg(new ClockHud());
	static final SpeedHud SPEED = reg(new SpeedHud());
	static final MemoryHud MEMORY = reg(new MemoryHud());
	static final ArmorHud ARMOR = reg(new ArmorHud());
	static final EffectsHud EFFECTS = reg(new EffectsHud());
	static final ItemsHud ITEMS = reg(new ItemsHud());
	static final InventoryHud INVENTORY = reg(new InventoryHud());
	static final MoreMods.ActiveModsHud ACTIVEMODS = reg(new MoreMods.ActiveModsHud());
	static final MoreMods.PlayerInfoHud PLAYERINFO = reg(new MoreMods.PlayerInfoHud());
	static final MoreMods.DirectionHud DIRECTION = reg(new MoreMods.DirectionHud());
	static final MoreMods.WorldTimeHud WORLDTIME = reg(new MoreMods.WorldTimeHud());
	static final MoreMods.SessionHud SESSION = reg(new MoreMods.SessionHud());
	static final MoreMods.HeldItemHud HELDITEM = reg(new MoreMods.HeldItemHud());
	static final MoreMods.LightHud LIGHT = reg(new MoreMods.LightHud());
	static final MoreMods.ServerHud SERVERINFO = reg(new MoreMods.ServerHud());
	static final MoreMods.DeathPosHud DEATHPOS = reg(new MoreMods.DeathPosHud());
	static final MoreMods.FpsGraphHud FPSGRAPH = reg(new MoreMods.FpsGraphHud());
	// ---- GORSEL ----
	static final MoreMods.FreelookMod FREELOOK = reg(new MoreMods.FreelookMod());
	static final MoreMods.ScreenBorderMod BORDER = reg(new MoreMods.ScreenBorderMod());
	static final CrosshairMod CROSSHAIR = reg(new CrosshairMod());
	static final ZoomMod ZOOM = reg(new ZoomMod());
	static final LowHealthMod LOWHEALTH = reg(new LowHealthMod());
	// ---- YETKILI ----
	static final StaffHud STAFF = reg(new StaffHud());
	static final StaffAlertMod STAFF_ALERT = reg(new StaffAlertMod());
	// ---- YARDIMCI ----
	static final ToggleSprintMod SPRINT = reg(new ToggleSprintMod());
	static final ChatTimeMod CHATTIME = reg(new ChatTimeMod());
	static final MoreMods.ArmorWarnMod ARMORWARN = reg(new MoreMods.ArmorWarnMod());
	static final NameTagMod NAMETAG = reg(new NameTagMod());
	static final SkyMods.SkyMod[] SKY = regSky();

	private Modules() {
	}

	private static <T extends Mod> T reg(T m) {
		ALL.add(m);
		return m;
	}

	/** Eklenti modulleri (AddonHost) icin: ayni kayit listesine eklenir. */
	static void registerExternal(Mod m) {
		for (Mod e : ALL) {
			if (e.id.equals(m.id)) throw new IllegalStateException("Ayni modul kimligi zaten var: " + m.id);
		}
		ALL.add(m);
	}

	static void init() {
		// sinif yuklenince moduller kaydedilir
	}

	static List<Mod> byCat(Cat cat) {
		List<Mod> out = new ArrayList<>();
		for (Mod m : ALL) {
			if (m.cat == cat) out.add(m);
		}
		return out;
	}

	static List<Mod> search(String q) {
		Locale tr = Locale.forLanguageTag("tr");
		List<Mod> out = new ArrayList<>();
		for (Mod m : ALL) {
			if (m.name.toLowerCase(tr).contains(q) || m.desc.toLowerCase(tr).contains(q)
				|| m.cat.label.toLowerCase(tr).contains(q)) {
				out.add(m);
			}
		}
		return out;
	}

	static List<HudMod> enabledHuds() {
		List<HudMod> out = new ArrayList<>();
		for (Mod m : ALL) {
			if (m instanceof HudMod h && m.enabled()) out.add(h);
		}
		return out;
	}

	static void toggleFav(Mod m) {
		var f = N55Config.I.favorites;
		boolean added = !f.remove(m.id);
		if (added) f.add(m.id);
		N55Config.save();
		Notify.push(Text.literal(m.name + (added ? " favorilere eklendi" : " favorilerden çıkarıldı")));
	}

	/** Modulu acar/kapatir ve bildirim gosterir. */
	static void toggle(Mod m) {
		boolean v = !m.enabled();
		m.setEnabled(v);
		N55Config.I.markRecent(m.id);
		Notify.push(Text.literal(m.name + (v ? " açıldı" : " kapandı"))
			.formatted(v ? Formatting.GREEN : Formatting.RED));
	}

	static void tick(MinecraftClient mc) {
		for (Mod m : ALL) {
			try {
				m.tick(mc);
			} catch (Throwable t) {
				Diag.modFail(m, "tick", t);
			}
		}
	}

	private static SkyMods.SkyMod[] regSky() {
		SkyMods.SkyMod[] all = SkyMods.createAll();
		for (SkyMods.SkyMod m : all) reg(m);
		return all;
	}

	/** Gokyuzu efektleri: HUD'in (hotbar vb.) ONUNDE, ayri bir katmanda cizilir. */
	static void renderSky(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.world == null || mc.options.hudHidden || mc.currentScreen != null) return;
		boolean any = false;
		for (SkyMods.SkyMod sm : SKY) if (sm.enabled()) any = true;
		if (!any) return;
		long t0 = System.nanoTime();
		try {
			SkyMods.updateMask(mc, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
		} catch (Throwable e) {
			Diag.error("Gokyuzu maskesi", e);
		}
		for (SkyMods.SkyMod sm : SKY) {
			if (!sm.enabled()) continue;
			try {
				sm.overlay(ctx, mc);
			} catch (Throwable e) {
				Diag.modFail(sm, "cizim", e);
			}
		}
		SkyMods.costMs += ((System.nanoTime() - t0) / 1_000_000.0 - SkyMods.costMs) * 0.05;
	}

	static void renderHud(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.options.hudHidden) return;
		if (mc.currentScreen instanceof HudEditScreen) return;
		for (Mod m : ALL) {
			if (!m.enabled() || m instanceof SkyMods.SkyMod) continue;
			try {
				if (m instanceof HudMod h) h.render(ctx, mc);
				m.overlay(ctx, mc);
			} catch (Throwable t) {
				Diag.modFail(m, "cizim", t);
			}
		}
		try {
			Notify.render(ctx, mc);
		} catch (Throwable t) {
			Diag.error("Bildirimler", t);
		}
	}

	// =====================================================================
	// HUD modulleri
	// =====================================================================

	static final class FpsHud extends TextHud {
		FpsHud() {
			super("fps", "FPS Sayacı", "Saniyedeki kare sayısını gösterir.", true, 6, 6);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			return List.of(kv("FPS", String.valueOf(mc.getCurrentFps())));
		}
	}

	static final class CpsHud extends TextHud {
		private final Deque<Long> left = new ArrayDeque<>();
		private final Deque<Long> right = new ArrayDeque<>();
		private boolean pl;
		private boolean pr;

		CpsHud() {
			super("cps", "CPS Sayacı", "Saniyedeki sol ve sağ tık sayını gösterir.", false, 60, 6);
		}

		private static void trim(Deque<Long> q, long now) {
			while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
		}

		@Override
		void tick(MinecraftClient mc) {
			if (!enabled() || mc.player == null || mc.currentScreen != null) {
				pl = false;
				pr = false;
				return;
			}
			long now = System.currentTimeMillis();
			boolean l = mc.options.attackKey.isPressed();
			boolean r = mc.options.useKey.isPressed();
			if (l && !pl) left.add(now);
			if (r && !pr) right.add(now);
			pl = l;
			pr = r;
			trim(left, now);
			trim(right, now);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			long now = System.currentTimeMillis();
			trim(left, now);
			trim(right, now);
			return List.of(kv("CPS", left.size() + " | " + right.size()));
		}
	}

	static final class KeysHud extends HudMod {
		KeysHud() {
			super("keys", "Tuş Göstergesi", "WASD, boşluk ve fare tuşlarını canlı gösterir.", false, 5000, 4000, false);
			addBool("mouse", "Fare tuşları", true);
			addBool("space", "Boşluk tuşu", true);
		}

		@Override
		int[] size(MinecraftClient mc) {
			int h = 38;
			if (flag("mouse")) h += 20;
			if (flag("space")) h += 10;
			return new int[] {58, h};
		}

		@Override
		void paint(DrawContext ctx, MinecraftClient mc, int w, int h) {
			GameOptions o = mc.options;
			key(ctx, mc, 20, 0, 18, 18, "W", o.forwardKey.isPressed());
			key(ctx, mc, 0, 20, 18, 18, "A", o.leftKey.isPressed());
			key(ctx, mc, 20, 20, 18, 18, "S", o.backKey.isPressed());
			key(ctx, mc, 40, 20, 18, 18, "D", o.rightKey.isPressed());
			int y = 40;
			if (flag("mouse")) {
				key(ctx, mc, 0, y, 28, 18, "LMB", o.attackKey.isPressed());
				key(ctx, mc, 30, y, 28, 18, "RMB", o.useKey.isPressed());
				y += 20;
			}
			if (flag("space")) {
				key(ctx, mc, 0, y, 58, 8, "", o.jumpKey.isPressed());
			}
		}

		private static void key(DrawContext ctx, MinecraftClient mc, int x, int y, int w, int h,
			String label, boolean down) {
			Theme.round(ctx, x, y, w, h, down ? Theme.alpha(Theme.accent(), 0xCC) : 0x99080A12);
			Theme.roundOutline(ctx, x, y, w, h, down ? Theme.accentLight() : Theme.alpha(Theme.accent(), 0x70));
			if (!label.isEmpty()) {
				ctx.drawText(mc.textRenderer, label, x + (w - mc.textRenderer.getWidth(label)) / 2,
					y + (h - 8) / 2, Theme.WHITE, false);
			}
		}
	}

	static final class CoordsHud extends TextHud {
		CoordsHud() {
			super("coords", "Koordinatlar", "Konumunu ve baktığın yönü gösterir.", true, 6, 144);
			addBool("dir", "Yönü göster", true);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			var p = mc.player;
			if (p == null) return List.of();
			List<Text> out = new ArrayList<>();
			out.add(kv("XYZ", (int) Math.floor(p.getX()) + " " + (int) Math.floor(p.getY()) + " "
				+ (int) Math.floor(p.getZ())));
			if (flag("dir")) {
				String d = switch (p.getHorizontalFacing()) {
					case NORTH -> "Kuzey (-Z)";
					case SOUTH -> "Güney (+Z)";
					case WEST -> "Batı (-X)";
					case EAST -> "Doğu (+X)";
					default -> "?";
				};
				out.add(kv("Yön", d));
			}
			return out;
		}
	}

	static final class PingHud extends TextHud {
		PingHud() {
			super("ping", "Ping", "Sunucuya olan gecikmeni gösterir.", false, 110, 6);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			var h = mc.getNetworkHandler();
			if (h == null || mc.player == null) return List.of();
			var e = h.getPlayerListEntry(mc.player.getUuid());
			return List.of(kv("Ping", e == null ? "?" : e.getLatency() + " ms"));
		}
	}

	static final class ClockHud extends TextHud {
		ClockHud() {
			super("clock", "Saat", "Bilgisayarının saatini gösterir.", false, 160, 6);
			addBool("sec", "Saniyeyi göster", false);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			String pattern = flag("sec") ? "HH:mm:ss" : "HH:mm";
			return List.of(kv("Saat", LocalTime.now().format(DateTimeFormatter.ofPattern(pattern))));
		}
	}

	static final class SpeedHud extends TextHud {
		private double lastX;
		private double lastZ;
		private boolean has;
		private float speed;

		SpeedHud() {
			super("speed", "Hız", "Yatay hızını blok/saniye olarak gösterir.", false, 6, 172);
		}

		@Override
		void tick(MinecraftClient mc) {
			var p = mc.player;
			if (p == null) {
				has = false;
				return;
			}
			double x = p.getX();
			double z = p.getZ();
			if (has) {
				float v = (float) (Math.hypot(x - lastX, z - lastZ) * 20.0);
				speed = speed * 0.7f + v * 0.3f;
			}
			lastX = x;
			lastZ = z;
			has = true;
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			return List.of(kv("Hız", String.format(Locale.ROOT, "%.1f b/s", speed)));
		}
	}

	static final class MemoryHud extends TextHud {
		MemoryHud() {
			super("memory", "Bellek (RAM)", "Oyunun kullandığı belleği gösterir.", false, 6, 188);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			Runtime rt = Runtime.getRuntime();
			long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
			long max = rt.maxMemory() / 1048576L;
			return List.of(kv("RAM", used + "/" + max + " MB"));
		}
	}

	static final class ArmorHud extends HudMod {
		ArmorHud() {
			super("armor", "Zırh Durumu", "Zırhının dayanıklılığını gösterir.", false, 5000, 100, true);
			addBool("hand", "Eldeki eşyayı da göster", false);
		}

		private List<ItemStack> stacks(MinecraftClient mc) {
			List<ItemStack> out = new ArrayList<>();
			var p = mc.player;
			if (p == null) return out;
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			for (EquipmentSlot s : slots) {
				ItemStack st = p.getEquippedStack(s);
				if (!st.isEmpty()) out.add(st);
			}
			if (flag("hand")) {
				ItemStack st = p.getMainHandStack();
				if (!st.isEmpty()) out.add(st);
			}
			return out;
		}

		private static String label(ItemStack st) {
			if (st.isDamageable()) return String.valueOf(st.getMaxDamage() - st.getDamage());
			return st.getCount() > 1 ? "x" + st.getCount() : "";
		}

		private static int color(ItemStack st) {
			if (!st.isDamageable()) return Theme.WHITE;
			float ratio = 1f - st.getDamage() / (float) Math.max(1, st.getMaxDamage());
			return Theme.lerp(0xFFFF4A4A, 0xFF4CE06A, ratio);
		}

		@Override
		int[] size(MinecraftClient mc) {
			List<ItemStack> list = stacks(mc);
			if (list.isEmpty()) return new int[] {0, 0};
			int tw = 0;
			for (ItemStack st : list) tw = Math.max(tw, mc.textRenderer.getWidth(label(st)));
			return new int[] {24 + tw + 6, list.size() * 18 + 4};
		}

		@Override
		void paint(DrawContext ctx, MinecraftClient mc, int w, int h) {
			if (flag("bg")) {
				Theme.round(ctx, 0, 0, w, h, 0x99080A12);
				Theme.rect(ctx, 0, 2, 2, h - 4, Theme.accent());
			}
			List<ItemStack> list = stacks(mc);
			for (int i = 0; i < list.size(); i++) {
				ItemStack st = list.get(i);
				ctx.drawItem(st, 4, 2 + i * 18);
				ctx.drawText(mc.textRenderer, label(st), 24, 2 + i * 18 + 5, color(st), true);
			}
		}
	}

	static final class EffectsHud extends TextHud {
		EffectsHud() {
			super("effects", "Efekt Listesi", "Aktif iksir efektlerini ve kalan süreyi gösterir.", false, 5000, 200);
		}

		private static String roman(int n) {
			String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
			return n >= 1 && n < r.length ? r[n] : String.valueOf(n);
		}

		@Override
		List<Text> lines(MinecraftClient mc) {
			var p = mc.player;
			if (p == null) return List.of();
			List<Text> out = new ArrayList<>();
			for (StatusEffectInstance e : p.getStatusEffects()) {
				String time;
				if (e.getDuration() < 0) {
					time = "inf";
				} else {
					int s = e.getDuration() / 20;
					time = String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
				}
				out.add(Text.translatable(e.getTranslationKey()).formatted(Formatting.WHITE)
					.append(Text.literal(" " + roman(e.getAmplifier() + 1) + "  " + time).formatted(Formatting.GRAY)));
			}
			return out;
		}
	}

	static final class ItemsHud extends HudMod {
		private record Entry(String key, String label, boolean def, ItemStack stack, Item item) {
		}

		private static final List<Entry> ENTRIES = List.of(
			new Entry("totem", "Totem", true, new ItemStack(Items.TOTEM_OF_UNDYING), Items.TOTEM_OF_UNDYING),
			new Entry("crystal", "End kristali", true, new ItemStack(Items.END_CRYSTAL), Items.END_CRYSTAL),
			new Entry("egap", "Büyülü altın elma", true, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
				Items.ENCHANTED_GOLDEN_APPLE),
			new Entry("gap", "Altın elma", false, new ItemStack(Items.GOLDEN_APPLE), Items.GOLDEN_APPLE),
			new Entry("xp", "XP şişesi", false, new ItemStack(Items.EXPERIENCE_BOTTLE), Items.EXPERIENCE_BOTTLE),
			new Entry("pearl", "Ender incisi", true, new ItemStack(Items.ENDER_PEARL), Items.ENDER_PEARL)
		);

		ItemsHud() {
			super("items", "Eşya Sayacı", "Envanterindeki önemli eşyaların sayısını gösterir.", false, 6, 4000, true);
			for (Entry e : ENTRIES) addBool(e.key(), e.label(), e.def());
			addBool("zero", "Sıfır olanları gizle", true);
		}

		private List<int[]> rows(MinecraftClient mc) {
			List<int[]> out = new ArrayList<>();
			var p = mc.player;
			if (p == null) return out;
			for (int i = 0; i < ENTRIES.size(); i++) {
				Entry e = ENTRIES.get(i);
				if (!flag(e.key())) continue;
				int count = p.getInventory().count(e.item());
				if (count == 0 && flag("zero")) continue;
				out.add(new int[] {i, count});
			}
			return out;
		}

		@Override
		int[] size(MinecraftClient mc) {
			List<int[]> rows = rows(mc);
			if (rows.isEmpty()) return new int[] {0, 0};
			return new int[] {24 + mc.textRenderer.getWidth("9999") + 4, rows.size() * 18 + 4};
		}

		@Override
		void paint(DrawContext ctx, MinecraftClient mc, int w, int h) {
			if (flag("bg")) {
				Theme.round(ctx, 0, 0, w, h, 0x99080A12);
				Theme.rect(ctx, 0, 2, 2, h - 4, Theme.accent());
			}
			List<int[]> rows = rows(mc);
			for (int i = 0; i < rows.size(); i++) {
				int[] r = rows.get(i);
				ctx.drawItem(ENTRIES.get(r[0]).stack(), 4, 2 + i * 18);
				ctx.drawText(mc.textRenderer, String.valueOf(r[1]), 24, 2 + i * 18 + 5,
					r[1] == 0 ? Theme.GRAY : Theme.WHITE, true);
			}
		}
	}

	static final class InventoryHud extends HudMod {
		private static final int SLOT = 18;

		InventoryHud() {
			super("inventory", "Envanter Paneli", "Envanterini ve hotbar'ını ekranda gösterir.", true, 6, 40, false);
			addBool("hotbar", "Hotbar satırı", true);
		}

		@Override
		boolean enabled() {
			return N55Config.I.inventoryEnabled;
		}

		@Override
		void setEnabled(boolean v) {
			N55Config.I.inventoryEnabled = v;
			N55Config.save();
		}

		@Override
		int[] size(MinecraftClient mc) {
			int h = Theme.HEADER + 4 + SLOT * 3 + 4;
			if (flag("hotbar")) h += 4 + SLOT;
			return new int[] {SLOT * 9 + 8, h};
		}

		@Override
		void paint(DrawContext ctx, MinecraftClient mc, int w, int h) {
			Theme.panel(ctx, mc.textRenderer, w, h, Text.literal("Envanter"));
			var player = mc.player;
			if (player == null) return;
			var inv = player.getInventory();
			int gx = 4;
			int gy = Theme.HEADER + 4;
			for (int row = 0; row < 3; row++) {
				for (int col = 0; col < 9; col++) {
					slot(ctx, mc, inv.getStack(9 + row * 9 + col), gx + col * SLOT, gy + row * SLOT);
				}
			}
			if (flag("hotbar")) {
				int hy = gy + 3 * SLOT + 4;
				for (int col = 0; col < 9; col++) {
					slot(ctx, mc, inv.getStack(col), gx + col * SLOT, hy);
				}
			}
		}

		private static void slot(DrawContext ctx, MinecraftClient mc, ItemStack stack, int x, int y) {
			Theme.rect(ctx, x, y, SLOT - 1, SLOT - 1, Theme.SLOT_BG);
			if (!stack.isEmpty()) {
				ctx.drawItem(stack, x + 1, y + 1);
				ctx.drawStackOverlay(mc.textRenderer, stack, x + 1, y + 1);
			}
		}
	}

	// =====================================================================
	// Gorsel moduller
	// =====================================================================

	static final class CrosshairMod extends Mod {
		private static final String[] STYLES = {"Artı", "Nokta", "Daire", "Köşeler"};
		private static final String[] COLORS = {"Beyaz", "Mavi", "Yeşil", "Kırmızı", "Sarı", "Pembe", "Camgöbeği"};
		private static final int[] COLOR_VALUES = {
			0xFFFFFFFF, 0xFF5CA0FF, 0xFF4CE06A, 0xFFFF4A5A, 0xFFFFE04A, 0xFFFF7ACB, 0xFF4AF0F0
		};

		CrosshairMod() {
			super("crosshair", "Crosshair", Cat.GORSEL, "Özelleştirilebilir nişangah: stil, boyut, renk.", false);
			addChoice("style", "Stil", STYLES, 0);
			addChoice("color", "Renk", COLORS, 0);
			addNum("size", "Boyut", 1, 15, 1, 5, 0, "px");
			addNum("thick", "Kalınlık", 1, 4, 1, 1, 0, "px");
			addNum("gap", "Boşluk", 0, 10, 1, 2, 0, "px");
			addBool("outline", "Dış çizgi", true);
			addBool("dot", "Orta nokta", false);
		}

		void draw(DrawContext ctx, MinecraftClient mc) {
			int cx = mc.getWindow().getScaledWidth() / 2;
			int cy = mc.getWindow().getScaledHeight() / 2;
			int size = (int) num("size");
			int t = Math.max(1, (int) num("thick"));
			int gap = (int) num("gap");
			int style = Math.floorMod(pick("style"), STYLES.length);
			int col = COLOR_VALUES[Math.floorMod(pick("color"), COLOR_VALUES.length)];
			int a = t / 2;
			int b = t - a;

			List<int[]> r = new ArrayList<>();
			switch (style) {
				case 1 -> {
					int s = Math.max(1, size / 3);
					r.add(new int[] {cx - s, cy - s, cx + s + 1, cy + s + 1});
				}
				case 2 -> {
					int rad = gap + size;
					int n = Math.max(24, rad * 6);
					for (int k = 0; k < n; k++) {
						double ang = k * (Math.PI * 2.0 / n);
						int x = cx + (int) Math.round(Math.cos(ang) * rad);
						int y = cy + (int) Math.round(Math.sin(ang) * rad);
						r.add(new int[] {x - a, y - a, x - a + t, y - a + t});
					}
				}
				case 3 -> {
					int d = gap + size;
					int arm = Math.max(2, size / 2 + 1);
					for (int sx = -1; sx <= 1; sx += 2) {
						for (int sy = -1; sy <= 1; sy += 2) {
							int px = cx + sx * d;
							int py = cy + sy * d;
							int hx1 = Math.min(px, px - sx * arm);
							int hx2 = Math.max(px, px - sx * arm);
							int vy1 = Math.min(py, py - sy * arm);
							int vy2 = Math.max(py, py - sy * arm);
							r.add(new int[] {hx1, py - a, hx2 + 1, py + b});
							r.add(new int[] {px - a, vy1, px + b, vy2 + 1});
						}
					}
				}
				default -> {
					r.add(new int[] {cx - gap - size, cy - a, cx - gap, cy + b});
					r.add(new int[] {cx + gap + 1, cy - a, cx + gap + 1 + size, cy + b});
					r.add(new int[] {cx - a, cy - gap - size, cx + b, cy - gap});
					r.add(new int[] {cx - a, cy + gap + 1, cx + b, cy + gap + 1 + size});
				}
			}
			if (flag("dot") && style != 1) r.add(new int[] {cx - 1, cy - 1, cx + 1, cy + 1});

			if (flag("outline") && style != 2) {
				for (int[] q : r) ctx.fill(q[0] - 1, q[1] - 1, q[2] + 1, q[3] + 1, 0xFF000000);
			}
			for (int[] q : r) ctx.fill(q[0], q[1], q[2], q[3], col);
		}
	}

	static final class ZoomMod extends Mod {
		private boolean zooming;
		private int saved;

		ZoomMod() {
			super("zoom", "Zoom", Cat.GORSEL, "Tuşu basılı tutunca yakınlaştırır (OptiFine tarzı).", false);
			addNum("fov", "Yakınlaştırma FOV", 30, 70, 5, 30, 0, "°");
		}

		@Override
		void tick(MinecraftClient mc) {
			if (mc.player == null) {
				zooming = false;
				return;
			}
			var opt = mc.options.getFov();
			boolean want = enabled() && mc.currentScreen == null && N55Mod.zoomKey != null
				&& N55Mod.zoomKey.isPressed();
			if (want) {
				if (!zooming) {
					saved = opt.getValue();
					zooming = true;
				}
				int target = (int) num("fov");
				int cur = opt.getValue();
				int next = cur + Math.round((target - cur) * 0.45f);
				if (next == cur) next = target;
				if (next != cur) opt.setValue(next);
			} else if (zooming) {
				opt.setValue(saved);
				zooming = false;
			}
		}
	}

	static final class LowHealthMod extends Mod {
		LowHealthMod() {
			super("lowhealth", "Düşük Can Uyarısı", Cat.GORSEL, "Canın azalınca ekran kenarları kırmızı yanıp söner.", false);
			addNum("hearts", "Uyarı sınırı", 1, 10, 1, 5, 0, " kalp");
			addBool("pulse", "Nabız efekti", true);
		}

		@Override
		void overlay(DrawContext ctx, MinecraftClient mc) {
			var p = mc.player;
			if (p == null) return;
			float limit = num("hearts") * 2f;
			float hp = p.getHealth();
			if (hp <= 0f || hp > limit) return;
			float inten = 1f - hp / limit;
			float pulse = flag("pulse") ? 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 220.0) : 1f;
			int w = mc.getWindow().getScaledWidth();
			int h = mc.getWindow().getScaledHeight();
			int steps = 10;
			int th = 5;
			for (int i = 0; i < steps; i++) {
				int al = (int) (120 * inten * pulse * (1f - i / (float) steps));
				if (al < 2) continue;
				int col = Theme.alpha(0xFFE5192B, al);
				ctx.fill(0, i * th, w, (i + 1) * th, col);
				ctx.fill(0, h - (i + 1) * th, w, h - i * th, col);
				ctx.fill(i * th, 0, (i + 1) * th, h, col);
				ctx.fill(w - (i + 1) * th, 0, w - i * th, h, col);
			}
		}
	}

	// =====================================================================
	// Yetkili modulleri
	// =====================================================================

	static final class StaffHud extends HudMod {
		private static final int LINE = 10;

		StaffHud() {
			super("stafflist", "Yetkili Listesi", Cat.YETKILI, "Tab'da görünen yetkilileri otomatik bulup listeler.",
				true, 5000, 6, false);
			addBool("rcolor", "Rütbe renkleri", true);
			addBool("compact", "Kompakt görünüm", true);
			addNum("opacity", "Arka plan saydamlığı", 10, 100, 5, 70, 0, "%");
			opts.add(new Opt.Bool("Rütbeden otomatik bul", () -> N55Config.I.autoKeywords, v -> {
				N55Config.I.autoKeywords = v;
				N55Config.save();
				StaffTracker.refreshNow(MinecraftClient.getInstance());
			}));
			opts.add(new Opt.Action("Rütbeleri seç", () -> {
				MinecraftClient mc = MinecraftClient.getInstance();
				StaffTracker.refreshNow(mc);
				mc.setScreen(new RankScreen());
			}));
		}

		@Override
		boolean enabled() {
			return N55Config.I.staffEnabled;
		}

		@Override
		void setEnabled(boolean v) {
			N55Config.I.staffEnabled = v;
			N55Config.save();
			StaffTracker.refreshNow(MinecraftClient.getInstance());
		}

		private static Text title(int count) {
			return Text.literal("Yetkililer (" + count + ")");
		}

		private static String emptyHint() {
			return "Tab: " + StaffTracker.tabCount() + " oyuncu";
		}

		@Override
		int[] size(MinecraftClient mc) {
			var tr = mc.textRenderer;
			List<Text> list = StaffTracker.get();
			if (flag("compact")) {
				int cw = tr.getWidth("YETKİLİ") + tr.getWidth(String.valueOf(list.size())) + 24;
				for (Text t : list) cw = Math.max(cw, tr.getWidth(t) + 16);
				if (list.isEmpty()) cw = Math.max(cw, tr.getWidth("Aktif yetkili yok") + 12);
				return new int[] {cw, 13 + Math.max(1, list.size()) * 9 + 3};
			}
			int w = 4 + tr.getWidth(Theme.brand()) + 4 + tr.getWidth(title(list.size())) + 12;
			if (list.isEmpty()) {
				w = Math.max(w, tr.getWidth("Aktif yetkili yok") + 14);
				w = Math.max(w, tr.getWidth(emptyHint()) + 14);
			}
			for (Text t : list) w = Math.max(w, tr.getWidth(t) + 18);
			int rows = list.isEmpty() ? 2 : list.size();
			return new int[] {w, Theme.HEADER + 4 + rows * LINE + 3};
		}

		@Override
		void paint(DrawContext ctx, MinecraftClient mc, int w, int h) {
			var tr = mc.textRenderer;
			List<Text> list = StaffTracker.get();
			if (flag("compact")) {
				Theme.round(ctx, 0, 0, w, h, ((int) (255 * num("opacity") / 100f) << 24) | 0x0B0D12);
				Theme.roundOutline(ctx, 0, 0, w, h, Ui.LINE);
				ctx.fill(1, 0, w - 1, 1, Theme.accent());
				ctx.drawText(tr, Text.literal("YETKİLİ").styled(st -> st.withBold(true)), 5, 3, Ui.TEXT, false);
				String cnt = String.valueOf(list.size());
				ctx.drawText(tr, cnt, w - 5 - tr.getWidth(cnt), 3, list.isEmpty() ? Ui.DIM : Theme.secondary(), false);
				int yy = 13;
				if (list.isEmpty()) {
					ctx.drawText(tr, "Aktif yetkili yok", 5, yy, Ui.DIM, false);
					return;
				}
				List<Integer> wts = StaffTracker.weights();
				for (int i = 0; i < list.size(); i++) {
					int c = flag("rcolor") && i < wts.size() ? StaffTracker.rankColor(wts.get(i)) : Theme.GREEN;
					ctx.fill(4, yy + 1, 5, yy + 8, c);
					ctx.drawText(tr, list.get(i), 9, yy, Theme.WHITE, false);
					yy += 9;
				}
				return;
			}
			Theme.panel(ctx, tr, w, h, title(list.size()));
			int y = Theme.HEADER + 4;
			if (list.isEmpty()) {
				ctx.drawText(tr, "Aktif yetkili yok", 6, y, Theme.GRAY, false);
				ctx.drawText(tr, emptyHint(), 6, y + LINE, Theme.GRAY, false);
			} else {
				List<Integer> ws = StaffTracker.weights();
				for (int i = 0; i < list.size(); i++) {
					int col = flag("rcolor") && i < ws.size() ? StaffTracker.rankColor(ws.get(i)) : Theme.GREEN;
					ctx.fill(4, y + 1, 6, y + LINE - 1, col);
					ctx.drawText(tr, list.get(i), 11, y, Theme.WHITE, true);
					y += LINE;
				}
			}
		}
	}

	static final class StaffAlertMod extends Mod {
		StaffAlertMod() {
			super("staffalert", "Yetkili Uyarısı", Cat.YETKILI,
				"Tab'da bir yetkili girince veya çıkınca sohbete not düşer.", true);
		}

		@Override
		boolean enabled() {
			return N55Config.I.staffAlert;
		}

		@Override
		void setEnabled(boolean v) {
			N55Config.I.staffAlert = v;
			N55Config.save();
		}
	}

	// =====================================================================
	// Yardimci moduller
	// =====================================================================

	static final class ToggleSprintMod extends Mod {
		ToggleSprintMod() {
			super("sprint", "Otomatik Koşu", Cat.YARDIMCI, "İleri tuşuna basınca koşmaya devam eder (Toggle Sprint).", false);
		}

		@Override
		void onToggle(boolean on) {
			if (!on) MinecraftClient.getInstance().options.sprintKey.setPressed(false);
		}

		@Override
		void tick(MinecraftClient mc) {
			if (!enabled() || mc.player == null || mc.currentScreen != null) return;
			if (mc.options.forwardKey.isPressed() && !mc.player.isSneaking()) {
				mc.options.sprintKey.setPressed(true);
			}
		}
	}

	static final class ChatTimeMod extends Mod {
		ChatTimeMod() {
			super("chattime", "Sohbet Saati", Cat.YARDIMCI, "Sohbet mesajlarının başına saat ekler.", false);
			addBool("sec", "Saniyeyi göster", false);
		}

		Text stamp(Text message) {
			String pattern = flag("sec") ? "HH:mm:ss" : "HH:mm";
			return Text.literal("[" + LocalTime.now().format(DateTimeFormatter.ofPattern(pattern)) + "] ")
				.formatted(Formatting.GRAY).append(message);
		}
	}
}

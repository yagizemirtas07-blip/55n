package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Tab listesinde herkese gorunen yetkilileri otomatik bulur.
 *
 * Sadece sunucunun tab listesinde gosterdigi oyunculara (ve onlarin on ek / takim bilgisine) bakar.
 * Tab listesinden gizlenen (vanish) oyuncular zaten bu listede olmaz; bu mod onlari ortaya cikarmaya calismaz.
 */
public final class StaffTracker {
	/** Tab'daki bir rutbe parcasi (ornegin "ADMIN", "MOD", "SR.HELPER"). */
	public static final class Token {
		public final String key;
		public final Text sample;
		public int count;
		public boolean auto;

		Token(String key, Text sample, boolean auto) {
			this.key = key;
			this.sample = sample;
			this.auto = auto;
		}
	}

	private static final String SMALL_CAPS =
		"ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍ"
			+ "ɴᴏᴘꞯʀꜱᴛᴜᴠᴡxʏᴢ";

	private static List<Text> staff = List.of();
	private static List<Integer> weights = List.of();
	private static Map<String, Token> tokens = new HashMap<>();
	private static Map<String, String> lastNames = new HashMap<>();
	private static int tabCount;
	private static int stable;
	private static int ticks;

	private StaffTracker() {
	}

	public static List<Text> get() {
		return staff;
	}

	/** staff listesiyle ayni sirada rutbe agirliklari (0 = en ust). */
	public static List<Integer> weights() {
		return weights;
	}

	/** Rutbeye gore renk: Owner kirmizi, Admin turuncu, Mod turkuaz, Helper yesil... */
	public static int rankColor(int w) {
		return switch (w) {
			case 0 -> 0xFFFF5555;
			case 1 -> 0xFFFFAA00;
			case 2 -> 0xFFFF77FF;
			case 3 -> 0xFFFFD34D;
			case 4 -> 0xFF55E6FF;
			case 5 -> 0xFFA6F58D;
			case 6 -> 0xFF55FF55;
			case 7 -> 0xFFE6E6E6;
			default -> 0xFF9AA4B8;
		};
	}

	public static int tabCount() {
		return tabCount;
	}

	public static List<Token> tokenSnapshot() {
		List<Token> list = new ArrayList<>(tokens.values());
		list.sort(Comparator.<Token>comparingInt(t -> -t.count).thenComparing(t -> t.key));
		return list;
	}

	public static void refreshNow(MinecraftClient mc) {
		ticks = 0;
		update(mc);
	}

	public static void tick(MinecraftClient mc) {
		if (++ticks % 10 != 0) return;
		if (!N55Config.I.staffEnabled && !N55Config.I.staffAlert) return;
		update(mc);
	}

	private static void update(MinecraftClient mc) {
		ClientPlayNetworkHandler handler = mc.getNetworkHandler();
		if (handler == null || mc.inGameHud == null) {
			staff = List.of();
			weights = List.of();
			tokens = new HashMap<>();
			lastNames = new HashMap<>();
			tabCount = 0;
			stable = 0;
			return;
		}

		N55Config cfg = N55Config.I;
		PlayerListHud hud = mc.inGameHud.getPlayerListHud();
		Set<String> keywords = new HashSet<>();
		for (String k : cfg.staffKeywords) {
			String nk = norm(k).replace(" ", "");
			if (!nk.isEmpty()) keywords.add(nk);
		}
		Set<String> ranks = new HashSet<>(cfg.staffRanks);

		Map<String, Token> tk = new HashMap<>();
		List<Object[]> ranked = new ArrayList<>();
		Map<String, String> nameByLower = new LinkedHashMap<>();
		Map<String, Text> shownByLower = new HashMap<>();
		int total = 0;

		for (PlayerListEntry entry : handler.getListedPlayerListEntries()) {
			total++;
			String name = entry.getProfile().name();
			Text shown = hud.getPlayerName(entry);

			boolean isStaff = false;
			for (String s : cfg.staffNames) {
				if (s.equalsIgnoreCase(name)) isStaff = true;
			}

			List<Token> toks = new ArrayList<>(tokensIn(shown, name));
			Team team = entry.getScoreboardTeam();
			if (team != null) {
				toks.addAll(tokensIn(team.getPrefix(), null));
				toks.addAll(tokensIn(team.getSuffix(), null));
			}

			Set<String> seen = new HashSet<>();
			for (Token tok : toks) {
				if (!seen.add(tok.key)) continue;
				boolean auto = cfg.autoKeywords && matches(tok.key, keywords);
				Token agg = tk.computeIfAbsent(tok.key, k -> new Token(k, tok.sample, auto));
				agg.count++;
				if (auto || ranks.contains(tok.key)) isStaff = true;
			}

			// Rutbe adi on ekte degil de son ekte / adin yaninda olabilir: tum metne bak.
			if (!isStaff && cfg.autoKeywords) {
				String nameKey = norm(name).replace(" ", "");
				for (Token tok : tokensIn(shown, null)) {
					if (tok.key.equals(nameKey) || tok.key.contains(nameKey)) continue;
					if (matches(tok.key, keywords)) isStaff = true;
				}
			}

			if (!isStaff && team != null && cfg.autoKeywords) {
				String teamName = team.getName().replaceAll("[0-9_]+", " ");
				for (Token tok : tokensIn(Text.literal(teamName), null)) {
					if (matches(tok.key, keywords)) isStaff = true;
				}
			}

			if (isStaff) {
				int weight = 99;
				for (Token tok : toks) weight = Math.min(weight, rankWeight(tok.key));
				for (Token tok : tokensIn(shown, null)) weight = Math.min(weight, rankWeight(tok.key));
				shown = stripTier(shown);
				ranked.add(new Object[] {weight, shown});
				String lower = name.toLowerCase(Locale.ROOT);
				nameByLower.put(lower, name);
				shownByLower.put(lower, shown);
			}
		}

		ranked.sort(Comparator.<Object[]>comparingInt(o -> (Integer) o[0])
			.thenComparing(o -> ((Text) o[1]).getString(), String.CASE_INSENSITIVE_ORDER));
		List<Text> out = new ArrayList<>();
		List<Integer> ws = new ArrayList<>();
		for (Object[] o : ranked) {
			out.add((Text) o[1]);
			ws.add((Integer) o[0]);
		}
		staff = out;
		weights = ws;
		tokens = tk;
		tabCount = total;

		if (total == 0) {
			stable = 0;
			lastNames = nameByLower;
			return;
		}
		stable += 10;
		// Giris sonrasi tab doluyor; ilk 5 saniye uyari verme.
		if (cfg.staffAlert && stable > 100 && mc.player != null && mc.inGameHud.getChatHud() != null) {
			for (Map.Entry<String, String> e : nameByLower.entrySet()) {
				if (!lastNames.containsKey(e.getKey())) {
					chat(mc, Text.literal("[55N] Yetkili girdi: ").formatted(Formatting.AQUA)
						.append(shownByLower.get(e.getKey())));
				}
			}
			for (Map.Entry<String, String> e : lastNames.entrySet()) {
				if (!nameByLower.containsKey(e.getKey())) {
					chat(mc, Text.literal("[55N] Yetkili çıktı: ").formatted(Formatting.AQUA)
						.append(Text.literal(e.getValue()).formatted(Formatting.GRAY)));
				}
			}
		}
		lastNames = nameByLower;
	}

	private static void chat(MinecraftClient mc, Text message) {
		mc.inGameHud.getChatHud().addMessage(message);
		Notify.push(message);
	}

	/** Anahtar kelime eslesmesi: tam esitlik, "sr"/"jr" on eki ya da uzun kelimelerde icerme. */
	private static boolean matches(String key, Set<String> keywords) {
		for (String k : keywords) {
			if (key.equals(k)) return true;
			if (k.length() >= 5) {
				if (key.contains(k)) return true;
			} else if (key.equals("sr" + k) || key.equals("jr" + k)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Metni bosluk ve '|' ile parcalara boler. stopAt verilirse (oyuncu adi) o noktadan oncesine bakar.
	 * Her parca icin orijinal yazi stiliyle bir ornek metin ve normalize edilmis anahtar uretir.
	 */
	private static List<Token> tokensIn(Text text, String stopAt) {
		StringBuilder sb = new StringBuilder();
		List<Style> styles = new ArrayList<>();
		text.visit((style, s) -> {
			for (int i = 0; i < s.length(); i++) {
				sb.append(s.charAt(i));
				styles.add(style);
			}
			return Optional.empty();
		}, Style.EMPTY);

		int limit = sb.length();
		if (stopAt != null && !stopAt.isEmpty()) {
			int idx = sb.indexOf(stopAt);
			if (idx >= 0) limit = idx;
		}

		List<Token> out = new ArrayList<>();
		int i = 0;
		while (i < limit) {
			char ch = sb.charAt(i);
			if (Character.isWhitespace(ch) || ch == '|') {
				i++;
				continue;
			}
			int j = i;
			while (j < limit && !Character.isWhitespace(sb.charAt(j)) && sb.charAt(j) != '|') j++;

			String key = norm(sb.substring(i, j)).replace(" ", "");
			if (!key.isEmpty() && !isTier(key)) {
				MutableText sample = Text.literal("");
				int k = i;
				while (k < j) {
					int e = k + 1;
					Style st = styles.get(k);
					while (e < j && styles.get(e).equals(st)) e++;
					sample.append(Text.literal(sb.substring(k, e)).setStyle(st));
					k = e;
				}
				out.add(new Token(key, sample, false));
			}
			i = j;
		}
		return out;
	}

	/** Kucuk sayi = ustte. Owner > Admin > Sr.Mod > Mod > Sr.Helper > Helper > digerleri. */
	static int rankWeight(String k) {
		if (k.contains("owner") || k.contains("kurucu") || k.contains("founder")) return 0;
		if (k.contains("admin") || k.contains("yonetici")) return 1;
		if (k.contains("developer") || k.equals("dev")) return 2;
		if (k.equals("srmod") || k.contains("srmoderator") || k.equals("jrmod")) return 3;
		if (k.contains("moderator") || k.equals("mod")) return 4;
		if (k.equals("srhelper")) return 5;
		if (k.contains("helper") || k.contains("destek") || k.contains("support")) return 6;
		if (k.contains("staff") || k.contains("yetkili") || k.contains("sorumlu")) return 7;
		return 99;
	}

	/** PvP seviye etiketi mi? (LT1..LT5, HT1..HT5, RLT/RHT) */
	static boolean isTier(String key) {
		return key.matches("r?[lh]t[0-9]{1,2}");
	}

	/** Gorunen metinden LT4 / HT4 gibi seviye etiketlerini cikarir; kalan stil aynen korunur. */
	static Text stripTier(Text text) {
		StringBuilder sb = new StringBuilder();
		List<Style> styles = new ArrayList<>();
		text.visit((style, str) -> {
			for (int i = 0; i < str.length(); i++) {
				sb.append(str.charAt(i));
				styles.add(style);
			}
			return Optional.empty();
		}, Style.EMPTY);

		boolean[] drop = new boolean[sb.length()];
		int i = 0;
		while (i < sb.length()) {
			if (Character.isWhitespace(sb.charAt(i))) {
				i++;
				continue;
			}
			int j = i;
			while (j < sb.length() && !Character.isWhitespace(sb.charAt(j))) j++;
			if (isTier(norm(sb.substring(i, j)).replace(" ", ""))) {
				for (int k = i; k < j; k++) drop[k] = true;
				if (j < sb.length()) drop[j] = true; // arkadaki bosluk
			}
			i = j;
		}

		MutableText out = Text.literal("");
		int k = 0;
		while (k < sb.length()) {
			if (drop[k]) {
				k++;
				continue;
			}
			int e = k + 1;
			Style st = styles.get(k);
			while (e < sb.length() && !drop[e] && styles.get(e).equals(st)) e++;
			out.append(Text.literal(sb.substring(k, e)).setStyle(st));
			k = e;
		}
		return out;
	}

	/** Kucuk harfe cevirir; Turkce harfleri, aksanlari ve kucuk buyuk harf gibi ozel yazilari sadelestirir. */
	static String norm(String s) {
		String x = s.replace('İ', 'i').replace('ı', 'i');
		x = Normalizer.normalize(x, Normalizer.Form.NFKD);
		StringBuilder b = new StringBuilder(x.length());
		for (int i = 0; i < x.length(); i++) {
			char ch = x.charAt(i);
			int type = Character.getType(ch);
			if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
				|| type == Character.COMBINING_SPACING_MARK) {
				continue;
			}
			int sc = SMALL_CAPS.indexOf(ch);
			if (sc >= 0) ch = (char) ('a' + sc);
			ch = Character.toLowerCase(ch);
			if ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9') || Character.isLetter(ch)
				|| (ch >= 0xE000 && ch <= 0xF8FF)) {
				b.append(ch);
			} else {
				b.append(' ');
			}
		}
		return b.toString().trim();
	}
}

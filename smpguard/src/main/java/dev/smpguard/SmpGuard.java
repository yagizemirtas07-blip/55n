package dev.smpguard;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.PlayerInventory;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * SmpGuard: Paper 1.21 için sunucu tarafı hile tespit eklentisi.
 * Tüm oyun durumu ana thread'de tutulur; dosya yazımı arka plan iş parçacığındadır.
 */
public final class SmpGuard extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

	// ------------------------------------------------------------------ sabitler

	/** Hız kovası: normal bir oyuncu tick başına en fazla ~0.36 blok yatay gider (sprint + zıplama). */
	private static final double SPEED_PER_TICK = 0.42;
	/** Kayma (knockback) beklenen yer değiştirme çarpanı: hızın kaç tick'lik toplamı kadar gidilebileceği. */
	private static final double KB_EXPECT_FACTOR = 3.0;
	/** Knockback kontrolü: 500 ms (10 tick) sonra yapılır. */
	private static final int KB_CHECK_TICKS = 10;
	/** Duvara dayalı durumda knockback kontrolü atlanır (yer değiştirme duvar tarafından kesilir). */
	private static final double KB_WALL_PROBE = 0.6;
	/** Teleport, knockback, hasar ve slime sonrası muafiyet süreleri (ms). */
	private static final long TP_EXEMPT_MS = 1500;
	private static final long KB_EXEMPT_MS = 1500;
	private static final long DMG_EXEMPT_MS = 800;
	private static final long SLIME_EXEMPT_MS = 1000;
	/** Aynı oyuncu için aynı kontrolün dakika başına en fazla bir kez kanıt üretmesi (log şişmesin diye). */
	private static final long XRAY_COOLDOWN_MS = 30_000;
	/** Varsayılan config (Türkçe yorumlu). İlk açılışta config.yml olarak yazılır. */
	private static final String DEFAULT_CONFIG = """
# SmpGuard yapılandırması
# Değiştirdikten sonra oyunda /sas reload yazın.
# Kurallar:
#  - Her ihlal bir "ağırlık" (weight) ekler.
#  - Puan (VL) her saniye decay-per-second kadar azalır; tek yanlış alarm kimseyi cezalandırmaz.
#  - Eşiklere ulaşınca sırayla: uyarı -> ışınlama (hareket) -> karantina (SAS) -> ban.

# Eşikler (VL)
thresholds:
  alert: 5          # Yetkililere uyarı gönderilir.
  setback: 10       # Hareket kontrollerinde son güvenli konuma döner.
  sas: 20           # Karantinaya (SAS) alınır.
  sas-ban: 35       # Karantinadayken bu eşikte ban.
  ban: 50           # Doğrudan ban.

decay-per-second: 1.0   # Saniyede azalan puan.
tps-exempt-below: 18.5  # Sunucu TPS bu değerin altındaysa hız, uçuş ve yakınlık kontrolleri geçici olarak durur.
strict-mode: false      # true: tüm ağırlıklar çarpılır (daha sert).
strict-multiplier: 1.5  # Strict modda çarpan.
sas-multiplier: 1.5     # Karantinadaki oyuncunun ağırlık çarpanı.
sas-repeat-limit: 2     # Bu kadar karantinadan sonra bir sonraki eşikte direkt ban.
cooldown-seconds: 3     # Aynı oyuncu için uyarı arası bekleme (saniye).
log-violations: true    # false ise hiçbir dosya yazılmaz.

# Ban komutu. Yer tutucular: {player} {duration} {reason}
ban-command: "tempban {player} {duration} SmpGuard: {reason}"
ban-duration: "3d"

# Çıkış yapan oyuncunun puanı bu kadar dakika bellekte kalır (çıkıp girerek sıfırlamayı engeller).
quit-memory-minutes: 10
log-max-mb: 20        # violations.log bu boyuta (MB) ulaşınca döndürülür.
log-keep: 5           # Döndürülen kaç eski log dosyası tutulsun (violations.log.1 .. .N).

# Bu dünyalarda kontroller çalışmaz.
ignored-worlds: []

# Karantina (SAS)
sas:
  radius: 8               # Merkezin bu kadar dışına çıkan oyuncu merkeze döner.
  auto-release-minutes: 0 # 0 = otomatik çıkış yok. >0: bu süre ihlal olmazsa çıkar.
  allowed-commands:       # Karantinadayken kullanılabilen komutlar.
    - "sas"
    - "msg"
    - "r"
    - "help"

checks:
  speed:
    enabled: true
    weight: 1.0
    burst-ticks: 10     # Kova kaç tick'lik sıçramayı tolere eder.
    slack: 0.3          # Ek tolerans (blok).
  fly:
    enabled: true
    weight: 2.0
    max-rise: 0.6       # Tick başına en fazla yükselme (blok), Jump Boost ile artar.
    hover-ticks: 12     # Havada bu kadar tick yükselmeden/alçalmadan asılı kalırsa ihlal.
  nofall:
    enabled: true
    weight: 3.0
  jesus:
    enabled: true
    weight: 1.0
  elytra:
    enabled: true
    weight: 2.0
  timer:
    enabled: true
    weight: 1.0
    max-packets: 26    # Saniyede en fazla hareket paketi (TPS >= 19 iken).
  badpackets:
    enabled: true
    weight: 5.0
  reach:
    enabled: true
    weight: 2.0
    max-distance: 3.2  # Oyuncu sınırı (blok); ping toleransı ayrıca eklenir.
  killaura:
    enabled: true
    weight: 2.5
    max-angle: 70.0    # Bakış ile hedef arasındaki en büyük açı (derece).
    max-targets: 3     # window-ms içinde bu kadar FARKLI oyuncuya vuruş = şüphe.
    window-ms: 600     # Çoklu hedef penceresi (milisaniye).
  wallhit:
    enabled: true
    weight: 1.5
  autoclicker:
    enabled: true
    weight: 2.0
    max-cps: 20        # 1 saniyede en fazla kol sallama.
    min-sd: 15         # Ritim standart sapması (ms) bu değerin altındaysa robotik sayılır.
  antikb:
    enabled: true
    weight: 2.0
    min-ratio: 0.25    # Beklenenin bu oranından az hareket ederse ihlal.
  nuker:
    enabled: true
    weight: 1.5
    max-breaks: 25     # 1 saniyede en fazla kırma.
    max-angle: 75.0    # Blok, bakış yönünden bu açıdan fazla uzaktaysa 'bakmadan kırma' sayılır.
    min-off-angle: 3   # 1 saniyede bu kadar bakmadan kırma olursa ihlal.
  boatfly:
    enabled: true
    weight: 1.5
    max-rise: 0.25     # Suda olmayan teknenin tick başına bu değerden fazla yükselmesi şüphe.
    max-step: 1.5      # Tek hareket olayında tekne bu mesafeden fazla yol alırsa şüphe.
    min-count: 6       # 3 saniyede bu kadar şüpheli hareket olursa ihlal.
  fastplace:
    enabled: true
    weight: 1.5
    max-places: 20     # 1 saniyede en fazla yerleştirme.
  blockreach:
    enabled: true
    weight: 2.0
    max-distance: 5.0
  freecam:
    enabled: true
    weight: 1.0
    crosshair-tolerance: 2.5  # İmleç bloğu ile etkileşilen blok arası en büyük fark (blok).
  xray:
    enabled: true
    weight: 2.0
    window-minutes: 10
    min-blocks: 300    # Pencerede en az bu kadar kırılmış blok.
    min-rare: 15       # En az bu kadar nadir cevher.
    rare-ratio: 0.08   # Nadir/toplam oranı bunu aşarsa.
  invclick:
    enabled: true
    weight: 1.0
    max-per-second: 40 # 1 saniyede en fazla envanter tıklaması.
  dropspam:
    enabled: true
    weight: 1.0
    max-per-second: 15 # 1 saniyede en fazla eşya atma.
  totem:
    enabled: true
    weight: 2.0
    window-ms: 2000    # Totem hareketi penceresi (ms).
    max-moves: 4       # Pencerede en fazla totem hareketi (eşya değiştirme / offhand).
  scaffold:
    enabled: true
    weight: 1.0
    min-pitch: 70.0    # Bakış bu açının üstündeyse (aşağı bakış) kontrol edilir.
    streak: 14         # Ardışık aşağı blok yerleştirme eşiği. Köprü kurma ile karışabilir.
  bowaim:
    enabled: true
    weight: 2.0
    min-range: 15.0    # Bu menzilin (blok) üstündeki atışlar sayılır.
    sample: 20         # Son kaç uzun menzil atışına bakılır.
    min-samples: 12    # Değerlendirme için gereken en az atış.
    max-ratio: 0.9     # İsabet oranı bunun üstündeyse ihlal.
  noswing:
    enabled: true
    weight: 1.0
    grace-ms: 600      # Kol sallamadan sonra bu süre içinde gelen kırma/vuruş normal sayılır.
    min-count: 4       # 10 saniyede bu kadar kol sallamasız eylem olursa ihlal.

# Lag ve paket spam kontrolleri (doğrudan ban; yalnızca tekrarlanan tespitte).
lag:
  enabled: true
  scan-interval-ticks: 100   # 5 saniyede bir tarama.
  confirm-scans: 3           # Üst üste bu kadar tarama aynı sonucu verirse ban.
  chunk-entities: 350        # 3x3 chunk alanındaki entity eşiği.
  player-chunk-entities: 200 # Oyuncunun kendi chunk'ındaki entity eşiği.
  mspt: 50.0                 # Sunucu MSPT eşiği (ms).
  packet-spam-per-second: 40 # Saniyede etkileşim paketi eşiği.
  packet-spam-seconds: 3     # Bu kadar ardışık saniye aşılırsa ban.
  sign-spam-per-second: 5    # Saniyede tabela değişikliği eşiği.
  sign-spam-seconds: 3       # Bu kadar ardışık saniye aşılırsa ban.

# Discord webhook: uyarıları ve cezaları bir Discord kanalına gönderir.
webhook:
  enabled: false
  url: ""             # Discord kanal webhook adresi.
  min-interval-ms: 1200  # Discord hız sınırı için iki mesaj arası en kısa süre; aradakiler atlanır (log ve panelde kalır).

# Web panel: son uyarıları JSON olarak verir. Yalnızca token (en az 16 karakter) ile açılır.
# Düz HTTP'dir: dışarıya açmadan önce güvenlik duvarı veya ters vekil (reverse proxy) kullanın.
# Kullanım: GET http://sunucu:port/api/alerts  ve başlık  Authorization: Bearer <token>
panel:
  enabled: false
  port: 8765
  token: ""

# İstemci markası kontrolü: girişte oyuncunun bildirdiği istemci markası loglanır.
# blocklist doluysa, marka bu metinlerden birini içeriyorsa oyuncu atılır (büyük/küçük harf fark etmez).
# Marka bilgisi istemci tarafından bildirilir; kolayca değiştirilebilir, tek başına yeterli bir önlem değildir.
# Oyuncuya gösterilen mesajlar. {reason} atılma sebebiyle değiştirilir.
messages:
  kick-cheat: "Hile tespit edildi. Tengo'nun selamı var."
  kick-brand: "Bu istemci sunucuda kullanılamaz."
client-brand:
  enabled: false
  log-all: true
  blocklist: []
""";

	// ------------------------------------------------------------------ durum (yalnızca ana thread)

	private final Map<UUID, PData> data = new HashMap<>();
	private final Map<UUID, SasEntry> sas = new HashMap<>();
	private final Map<UUID, Integer> sasHistory = new HashMap<>();
	private final Set<UUID> alertsOff = new HashSet<>();
	private final ConcurrentLinkedDeque<String> recentAlerts = new ConcurrentLinkedDeque<>();
	private HttpClient http;
	private HttpServer panelServer;
	private boolean webhookWarned;
	private final java.util.concurrent.ConcurrentLinkedDeque<String> webhookQueue = new java.util.concurrent.ConcurrentLinkedDeque<>();
	private volatile String statusJson = "{}";
	private Location sasCenter;
	private int scanCounter;
	private int lastScanTick;
	private double tpsCache = 20.0;

	private ExecutorService logExec;
	private File logFile;
	private File sasFile;
	private final SimpleDateFormat stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
	private final SimpleDateFormat hms = new SimpleDateFormat("HH:mm:ss");

	// ------------------------------------------------------------------ yaşam döngüsü

	@Override
	public void onEnable() {
		ensureConfig();
		reloadAll();
		logFile = new File(getDataFolder(), "violations.log");
		sasFile = new File(getDataFolder(), "sas.yml");
		logExec = Executors.newSingleThreadExecutor(r -> {
			Thread t = new Thread(r, "SmpGuard-Log");
			t.setDaemon(true);
			return t;
		});
		loadSas();
		getServer().getPluginManager().registerEvents(this, this);
		if (getCommand("sas") != null) {
			getCommand("sas").setExecutor(this);
			getCommand("sas").setTabCompleter(this);
		}
		Bukkit.getScheduler().runTaskTimer(this, this::everyTick, 1L, 1L);
		Bukkit.getScheduler().runTaskTimer(this, this::everySecond, 20L, 20L);
		startPanel();
		startWebhook();
		getLogger().info("SmpGuard etkin. Eşikler ve kontroller config.yml dosyasında.");
	}

	@Override
	public void onDisable() {
		saveSas();
		if (panelServer != null) panelServer.stop(0);
		Bukkit.getScheduler().cancelTasks(this);
		if (logExec != null) {
			logExec.shutdown();
			try {
				logExec.awaitTermination(3, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private void ensureConfig() {
		File cfg = new File(getDataFolder(), "config.yml");
		if (cfg.exists()) return;
		try {
			if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
				getLogger().warning("Veri klasörü oluşturulamadı.");
				return;
			}
			Files.writeString(cfg.toPath(), DEFAULT_CONFIG, StandardCharsets.UTF_8);
		} catch (IOException e) {
			getLogger().warning("config.yml yazılamadı: " + e.getMessage());
		}
	}

	/** /sas reload: config'i yeniden okur; eksik anahtarlar varsayılanla tamamlanır. */
	private void reloadAll() {
		reloadConfig();
		FileConfiguration c = getConfig();
		c.addDefaults(YamlConfiguration.loadConfiguration(new java.io.StringReader(DEFAULT_CONFIG)));
		c.options().copyDefaults(true);
		saveConfigSafe();
	}

	private void saveConfigSafe() {
		try {
			getConfig().save(new File(getDataFolder(), "config.yml"));
		} catch (IOException e) {
			getLogger().warning("config.yml kaydedilemedi: " + e.getMessage());
		}
	}

	// ------------------------------------------------------------------ config yardımcıları

	private double dbl(String k, double def) {
		return getConfig().getDouble(k, def);
	}

	private int integer(String k, int def) {
		return getConfig().getInt(k, def);
	}

	private boolean bool(String k, boolean def) {
		return getConfig().getBoolean(k, def);
	}

	private String str(String k, String def) {
		String s = getConfig().getString(k);
		return s == null ? def : s;
	}

	private boolean checkOn(String name) {
		return bool("checks." + name + ".enabled", true);
	}

	private double weight(String name, double def) {
		return dbl("checks." + name + ".weight", def);
	}

	private boolean ignoredWorld(World w) {
		if (w == null) return true;
		List<String> list = getConfig().getStringList("ignored-worlds");
		return list.contains(w.getName());
	}

	// ------------------------------------------------------------------ muafiyet

	private boolean exempt(Player p) {
		if (p == null || !p.isOnline()) return true;
		if (p.hasPermission("smpguard.bypass")) return true;
		GameMode gm = p.getGameMode();
		if (gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) return true;
		return ignoredWorld(p.getWorld());
	}

	private PData pd(Player p) {
		return data.computeIfAbsent(p.getUniqueId(), k -> new PData());
	}

	private boolean recentlyTp(PData d) {
		return System.currentTimeMillis() < d.tpUntil;
	}

	private boolean recentlyKb(PData d) {
		return System.currentTimeMillis() < d.kbUntil;
	}

	private boolean recentlyDmg(PData d) {
		return System.currentTimeMillis() < d.dmgUntil;
	}

	private static double horiz(Vector v) {
		return Math.sqrt(v.getX() * v.getX() + v.getZ() * v.getZ());
	}

	private static double horizDist(Location a, Location b) {
		double dx = a.getX() - b.getX();
		double dz = a.getZ() - b.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	// ------------------------------------------------------------------ ihlal, puan, cezalar

	/**
	 * Bir ihlal ekler. setbackable: hareket kontrolü ise son güvenli konuma dönülebilir.
	 */
	private void violate(Player p, String check, double baseWeight, String detail, boolean setbackable) {
		if (exempt(p)) return;
		if (!checkOn(check)) return;
		PData d = pd(p);
		boolean inSas = sas.containsKey(p.getUniqueId());
		double w = baseWeight;
		if (bool("strict-mode", false)) w *= dbl("strict-multiplier", 1.5);
		if (inSas) w *= dbl("sas-multiplier", 1.5);
		d.vl += w;
		d.lastViolationMs = System.currentTimeMillis();
		String line = "[" + hms.format(new Date()) + "] " + check + ": " + detail + " VL=" + fmt(d.vl);
		d.evidence.addLast(line);
		while (d.evidence.size() > 25) d.evidence.removeFirst();
		log("UYARI", p.getName(), check, detail, p.getLocation());

		double alert = dbl("thresholds.alert", 5);
		long now = System.currentTimeMillis();
		if (d.vl >= alert && now - d.lastAlertMs >= dbl("cooldown-seconds", 3) * 1000L) {
			d.lastAlertMs = now;
			sendAlert("§e[SmpGuard] §f" + p.getName() + " §7" + check + " §8(" + detail + ", VL=" + fmt(d.vl) + ")");
		}

		if (setbackable && d.vl >= dbl("thresholds.setback", 10) && d.safe != null) {
			Location s = d.safe;
			if (s.getWorld() != null && s.getWorld().equals(p.getWorld())) {
				p.teleport(s);
				d.tpUntil = System.currentTimeMillis() + TP_EXEMPT_MS;
			}
		}

		int history = sasHistory.getOrDefault(p.getUniqueId(), 0);
		boolean repeat = history >= integer("sas-repeat-limit", 2);

		if (d.vl >= dbl("thresholds.ban", 50)) {
			punish(p, "Yüksek puan (" + check + ")");
			return;
		}
		if (inSas && d.vl >= dbl("thresholds.sas-ban", 35)) {
			punish(p, "Karantinada ban eşiği (" + check + ")");
			return;
		}
		if (d.vl >= dbl("thresholds.sas", 20)) {
			if (repeat) {
				punish(p, "Tekrarlayan ihlal (" + check + ")");
			} else if (!inSas) {
				enterSas(p, check);
			}
		}
	}

	private static String fmt(double v) {
		return String.format(java.util.Locale.ROOT, "%.1f", v);
	}

	private void sendAlert(String msg) {
		for (Player staff : Bukkit.getOnlinePlayers()) {
			if (staff.hasPermission("smpguard.alerts") && !alertsOff.contains(staff.getUniqueId())) {
				staff.sendMessage(msg);
			}
		}
		String plain = msg.replaceAll("§.", "");
		recentAlerts.addLast("[" + hms.format(new Date()) + "] " + plain);
		while (recentAlerts.size() > 200) recentAlerts.pollFirst();
		sendWebhook(plain);
		getLogger().info(plain);
	}

	private void enterSas(Player p, String reason) {
		if (sas.containsKey(p.getUniqueId())) return;
		if (sasCenter == null) {
			sendAlert("§c[SmpGuard] Karantina merkezi ayarlanmamış. §f/sas set §cyazın.");
			return;
		}
		sas.put(p.getUniqueId(), new SasEntry(p.getName(), p.getLocation(), System.currentTimeMillis()));
		sasHistory.merge(p.getUniqueId(), 1, Integer::sum);
		p.teleport(sasCenter);
		p.sendMessage("§c[SmpGuard] Karantinaya alındınız. Yetkililer inceleyecek.");
		sendAlert("§c[SmpGuard] §f" + p.getName() + " §ckarantinaya alındı §8(" + reason + ")");
		log("SAS-GIRIS", p.getName(), reason, "karantina merkezine taşındı", p.getLocation());
		saveSas();
	}

	private void exitSas(UUID id, boolean returnToOrigin) {
		SasEntry e = sas.remove(id);
		if (e == null) return;
		Player p = Bukkit.getPlayer(id);
		if (p != null && returnToOrigin && e.origin != null && e.origin.getWorld() != null) {
			p.teleport(e.origin);
			p.sendMessage("§a[SmpGuard] Karantinadan çıkarıldınız.");
		}
		log("SAS-CIKIS", e.name, "", returnToOrigin ? "eski konuma dönüldü" : "karantinadan çıkarıldı", e.origin);
		saveSas();
	}

	/** Ban: önce kick mesajı, sonra şablon komutu. */
	private void punish(Player p, String reason) {
		if (!p.isOnline()) return;
		String duration = str("ban-duration", "3d");
		String cmd = str("ban-command", "tempban {player} {duration} SmpGuard: {reason}")
				.replace("{player}", p.getName())
				.replace("{duration}", duration)
				.replace("{reason}", reason);
		log("BAN", p.getName(), reason, cmd, p.getLocation());
		sendAlert("§4[SmpGuard] §f" + p.getName() + " §4cezalandırıldı §8(" + reason + ")");
		sas.remove(p.getUniqueId());
		saveSas();
		p.kick(Component.text(str("messages.kick-cheat", "Hile tespit edildi. Tengo'nun selamı var.")));
		Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
	}

	// ------------------------------------------------------------------ log (arka plan)

	private void log(String tag, String player, String check, String text, Location loc) {
		if (!bool("log-violations", true) || logExec == null) return;
		String where = loc == null || loc.getWorld() == null ? "?"
				: loc.getWorld().getName() + " " + (int) loc.getX() + " " + (int) loc.getY() + " " + (int) loc.getZ();
		String line = stamp.format(new Date()) + " | " + player + " | " + tag + (check.isEmpty() ? "" : "/" + check)
				+ " | " + text + " | " + where + System.lineSeparator();
		logExec.submit(() -> {
			try {
				if (!getDataFolder().exists() && !getDataFolder().mkdirs()) return;
					rotateLogIfNeeded();
				Files.writeString(logFile.toPath(), line, StandardCharsets.UTF_8,
						StandardOpenOption.CREATE, StandardOpenOption.APPEND);
			} catch (IOException e) {
				getLogger().warning("Log yazılamadı: " + e.getMessage());
			}
		});
	}

	// ------------------------------------------------------------------ SAS kalıcılığı

	private void saveSas() {
		FileConfiguration f = new YamlConfiguration();
		if (sasCenter != null) {
			f.set("merkez.dunya", sasCenter.getWorld() == null ? "world" : sasCenter.getWorld().getName());
			f.set("merkez.x", sasCenter.getX());
			f.set("merkez.y", sasCenter.getY());
			f.set("merkez.z", sasCenter.getZ());
		}
		for (Map.Entry<UUID, SasEntry> en : sas.entrySet()) {
			String base = "oyuncular." + en.getKey();
			SasEntry e = en.getValue();
			f.set(base + ".isim", e.name);
			f.set(base + ".zaman", e.since);
			if (e.origin != null && e.origin.getWorld() != null) {
				f.set(base + ".konum.dunya", e.origin.getWorld().getName());
				f.set(base + ".konum.x", e.origin.getX());
				f.set(base + ".konum.y", e.origin.getY());
				f.set(base + ".konum.z", e.origin.getZ());
				f.set(base + ".konum.yaw", (double) e.origin.getYaw());
				f.set(base + ".konum.pitch", (double) e.origin.getPitch());
			}
		}
		for (Map.Entry<UUID, Integer> en : sasHistory.entrySet()) {
			f.set("gecmis." + en.getKey(), en.getValue());
		}
		try {
			if (!getDataFolder().exists() && !getDataFolder().mkdirs()) return;
			f.save(sasFile);
		} catch (IOException e) {
			getLogger().warning("sas.yml kaydedilemedi: " + e.getMessage());
		}
	}

	private void loadSas() {
		if (!sasFile.exists()) return;
		FileConfiguration f = YamlConfiguration.loadConfiguration(sasFile);
		if (f.contains("merkez.x")) {
			World w = Bukkit.getWorld(f.getString("merkez.dunya", "world"));
			if (w != null) {
				sasCenter = new Location(w, f.getDouble("merkez.x"), f.getDouble("merkez.y"), f.getDouble("merkez.z"));
			}
		}
		if (f.isConfigurationSection("oyuncular")) {
			for (String key : f.getConfigurationSection("oyuncular").getKeys(false)) {
				try {
					UUID id = UUID.fromString(key);
					String base = "oyuncular." + key;
					Location origin = null;
					World ow = Bukkit.getWorld(f.getString(base + ".konum.dunya", "world"));
					if (ow != null && f.contains(base + ".konum.x")) {
						origin = new Location(ow, f.getDouble(base + ".konum.x"), f.getDouble(base + ".konum.y"),
								f.getDouble(base + ".konum.z"), (float) f.getDouble(base + ".konum.yaw"),
								(float) f.getDouble(base + ".konum.pitch"));
					}
					sas.put(id, new SasEntry(f.getString(base + ".isim", "?"), origin, f.getLong(base + ".zaman")));
				} catch (IllegalArgumentException ignored) {
					// bozuk anahtar: atla
				}
			}
		}
		if (f.isConfigurationSection("gecmis")) {
			for (String key : f.getConfigurationSection("gecmis").getKeys(false)) {
				try {
					sasHistory.put(UUID.fromString(key), f.getInt("gecmis." + key));
				} catch (IllegalArgumentException ignored) {
					// atla
				}
			}
		}
	}

	// ------------------------------------------------------------------ periyodik görevler

	private void everyTick() {
		int tick = Bukkit.getCurrentTick();
		// Karantina: merkezin dışına çıkanı merkeze döndür.
		if (sasCenter != null) {
			double r = dbl("sas.radius", 8);
			for (UUID id : new ArrayList<>(sas.keySet())) {
				Player p = Bukkit.getPlayer(id);
				if (p == null || !p.isOnline()) continue;
				Location l = p.getLocation();
				if (l.getWorld() == null || sasCenter.getWorld() == null || !l.getWorld().equals(sasCenter.getWorld())
						|| l.distanceSquared(sasCenter) > r * r) {
					p.teleport(sasCenter);
				}
			}
		}
		// Knockback kontrolü (500 ms sonra, hareket paketi beklemeden tick bazlı).
		for (Map.Entry<UUID, PData> en : new ArrayList<>(data.entrySet())) {
			PData d = en.getValue();
			if (!d.kbActive) continue;
			Player p = Bukkit.getPlayer(en.getKey());
			if (p == null) {
				d.kbActive = false;
				continue;
			}
			if (tick - d.kbTick < KB_CHECK_TICKS) continue;
			d.kbActive = false;
			if (!checkOn("antikb") || exempt(p) || d.kbFrom == null || !p.getWorld().equals(d.kbFrom.getWorld())) continue;
			if (p.isFlying() || p.isGliding() || p.isInsideVehicle()) continue;
			if (nearWallInDirection(p, d.kbVel)) continue;
			double actual = horizDist(p.getLocation(), d.kbFrom);
			double expected = d.kbHoriz * KB_EXPECT_FACTOR;
			if (expected < 0.4) continue;
			if (actual < expected * dbl("checks.antikb.min-ratio", 0.25)) {
				violate(p, "antikb", weight("antikb", 2.0),
						"beklenen " + fmt(expected) + " blok, gerçek " + fmt(actual), false);
			}
		}
		if (tick - lastScanTick >= integer("lag.scan-interval-ticks", 100)) {
			lastScanTick = tick;
			lagScan();
		}
	}

	private void everySecond() {
		tpsCache = currentTps();
		statusJson = buildStatus();
		// Puan azalması.
		double dec = dbl("decay-per-second", 1.0);
		long now = System.currentTimeMillis();
		for (Map.Entry<UUID, PData> en : new ArrayList<>(data.entrySet())) {
			PData d = en.getValue();
			d.vl = Math.max(0, d.vl - dec);
			// Son güvenli konum: yerde, sağlam zeminde ve düşük puanla güncellenir.
			Player p = Bukkit.getPlayer(en.getKey());
			if (p != null && p.isOnline() && p.isOnGround() && d.vl < 1 && !sas.containsKey(p.getUniqueId())) {
				Location loc = p.getLocation();
				if (solidBelow(loc)) d.safe = loc.clone();
			}
			// Paket spam sayaçları: saniye sonunda akışa al.
			d.interactStreak = d.interactCount > integer("lag.packet-spam-per-second", 40)
					? d.interactStreak + 1 : 0;
			d.signStreak = d.signCount > integer("lag.sign-spam-per-second", 5) ? d.signStreak + 1 : 0;
			d.interactCount = 0;
			d.signCount = 0;
			d.moveCount = 0;
			if (p != null && p.isOnline() && !exempt(p)) {
				if (lagEnabled() && d.interactStreak >= integer("lag.packet-spam-seconds", 3)) {
					punish(p, "Paket spam (etkileşim)");
					continue;
				}
				if (lagEnabled() && d.signStreak >= integer("lag.sign-spam-seconds", 3)) {
					punish(p, "Tabela spam");
					continue;
				}
			}
		}
		// Çıkan oyuncuların verisi bir süre saklanır, sonra silinir (bellek sızıntısını ve sıfırlamayı engeller).
		long keep = integer("quit-memory-minutes", 10) * 60_000L;
		data.entrySet().removeIf(en -> {
			PData d = en.getValue();
			return d.quitMs > 0 && now - d.quitMs > keep && !sas.containsKey(en.getKey());
		});
		// Karantina otomatik çıkış.
		int auto = integer("sas.auto-release-minutes", 0);
		if (auto > 0) {
			for (UUID id : new ArrayList<>(sas.keySet())) {
				SasEntry e = sas.get(id);
				PData d = data.get(id);
				long since = d != null && d.lastViolationMs > e.since ? d.lastViolationMs : e.since;
				if (now - since >= auto * 60_000L) {
					exitSas(id, true);
				}
			}
		}
	}

	private boolean lagEnabled() {
		return bool("lag.enabled", true);
	}

	/** Lag ve chunk yükü: MSPT ve chunk entity sayısı birlikte eşikleri aşarsa, üst üste confirm-scans kez. */
	private void lagScan() {
		if (!lagEnabled()) return;
		double mspt = serverMspt();
		if (mspt < 0) return; // okunamayan metrik taramayı atlatır, hata vermez
		double mText = dbl("lag.mspt", 50.0);
		for (Player p : Bukkit.getOnlinePlayers()) {
			if (exempt(p)) continue;
			PData d = pd(p);
			int area = 0;
			int here = 0;
			org.bukkit.Chunk c = p.getChunk();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					org.bukkit.Chunk n = p.getWorld().getChunkAt(c.getX() + dx, c.getZ() + dz);
					int cnt = n.getEntities().length;
					area += cnt;
					if (dx == 0 && dz == 0) here = cnt;
				}
			}
			boolean hot = mspt >= mText && area >= integer("lag.chunk-entities", 350)
					&& here >= integer("lag.player-chunk-entities", 200);
			d.lagStreak = hot ? d.lagStreak + 1 : 0;
			if (d.lagStreak >= integer("lag.confirm-scans", 3)) {
				d.lagStreak = 0;
				punish(p, "Chunk yükü (entity " + area + ", MSPT " + fmt(mspt) + ")");
			}
		}
	}

	// ------------------------------------------------------------------ sunucu metrikleri (reflection)

	/** Sunucu ortalama tick süresi (ms). Okunamazsa -1. */
	private double serverMspt() {
		try {
			Object s = Bukkit.getServer();
			Method m = s.getClass().getMethod("getAverageTickTime");
			Object r = m.invoke(s);
			return r instanceof Number n ? n.doubleValue() : -1;
		} catch (Throwable t) {
			return -1;
		}
	}

	/** Güncel TPS. Okunamazsa -1. */
	private double currentTps() {
		try {
			Method m = Bukkit.class.getMethod("getTPS");
			Object r = m.invoke(null);
			if (r instanceof double[] arr && arr.length > 0) return arr[0];
			return -1;
		} catch (Throwable t) {
			return -1;
		}
	}

	// ------------------------------------------------------------------ yardımcı geometri

	private boolean solidBelow(Location loc) {
		World w = loc.getWorld();
		if (w == null) return false;
		Block b = w.getBlockAt(loc.getBlockX(), (int) Math.floor(loc.getY() - 0.1), loc.getBlockZ());
		return b.getType().isSolid();
	}

	/** Oyuncunun ayaklarının altında katı blok var mı? 4 köşe x 2 yükseklik. */
	private boolean hasGroundSupport(Location loc) {
		World w = loc.getWorld();
		if (w == null) return true;
		double[] offs = {-0.28, 0.28};
		for (double ox : offs) {
			for (double oz : offs) {
				for (double dy : new double[] {0.05, 1.05}) {
					Block b = w.getBlockAt((int) Math.floor(loc.getX() + ox), (int) Math.floor(loc.getY() - dy),
							(int) Math.floor(loc.getZ() + oz));
					if (b.getType().isSolid()) return true;
				}
			}
		}
		return false;
	}

	private boolean nearWallInDirection(Player p, Vector vel) {
		if (vel == null) return false;
		Location l = p.getLocation();
		Vector dir = new Vector(vel.getX(), 0, vel.getZ());
		if (dir.lengthSquared() < 1e-6) return false;
		dir.normalize();
		Location probe = l.clone().add(dir.clone().multiply(KB_WALL_PROBE));
		return isSolidAt(probe) || isSolidAt(probe.clone().add(0, 1, 0));
	}

	private boolean isSolidAt(Location l) {
		if (l.getWorld() == null) return false;
		return l.getWorld().getBlockAt(l.getBlockX(), l.getBlockY(), l.getBlockZ()).getType().isSolid();
	}

	private boolean onSlimeOrHoney(Location loc) {
		World w = loc.getWorld();
		if (w == null) return false;
		Material m = w.getBlockAt(loc.getBlockX(), (int) Math.floor(loc.getY() - 0.1), loc.getBlockZ()).getType();
		return m == Material.SLIME_BLOCK || m == Material.HONEY_BLOCK;
	}

	private boolean inClimbableOrLiquid(Location loc) {
		World w = loc.getWorld();
		if (w == null) return false;
		Material m = w.getBlockAt(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()).getType();
		String n = m.name();
		return m == Material.WATER || m == Material.LAVA || n.contains("LADDER") || n.contains("VINE")
				|| n.contains("SCAFFOLDING") || n.contains("BUBBLE") || n.contains("WEB");
	}

	// ------------------------------------------------------------------ hareket kontrolleri

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onMove(PlayerMoveEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		Location from = e.getFrom();
		Location to = e.getTo();
		if (to == null) return;
		PData d = pd(p);
		int tick = Bukkit.getCurrentTick();

		// BadPackets: NaN ve pitch aralığı.
		if (checkOn("badpackets")) {
			if (Double.isNaN(to.getX()) || Double.isNaN(to.getY()) || Double.isNaN(to.getZ())
					|| Float.isNaN(to.getYaw()) || Float.isNaN(to.getPitch())
					|| to.getPitch() < -90.5f || to.getPitch() > 90.5f) {
				violate(p, "badpackets", weight("badpackets", 5.0), "geçersiz koordinat/bakış", false);
				return;
			}
		}

		// Timer: saniyedeki hareket paketi (TPS yeterliyken).
		d.moveCount++;
		if (checkOn("timer") && d.moveCount > integer("checks.timer.max-packets", 26)) {
			double tps = currentTps();
			if (tps >= 19.0) {
				violate(p, "timer", weight("timer", 1.0), d.moveCount + " hareket/sn", false);
				d.moveCount = 0;
			}
		}

		boolean laggy = tpsCache < dbl("tps-exempt-below", 18.5);
		boolean exemptMove = p.isFlying() || p.getAllowFlight() || p.isInsideVehicle()
				|| recentlyTp(d) || recentlyKb(d) || recentlyDmg(d) || p.isGliding() || laggy || p.hasPotionEffect(PotionEffectType.LEVITATION)
				|| System.currentTimeMillis() < d.slimeUntil;
		if (onSlimeOrHoney(to)) d.slimeUntil = System.currentTimeMillis() + SLIME_EXEMPT_MS;

		// Hız: sızıntılı kova.
		double dist = horizDist(from, to);
		d.walking = dist > 0.1;
		long tickDelta = Math.max(1, tick - d.lastMoveTick);
		d.lastMoveTick = tick;
		double leak = SPEED_PER_TICK * tickDelta;
		double amp = 0;
		PotionEffect spd = p.getPotionEffect(PotionEffectType.SPEED);
		if (spd != null) amp = spd.getAmplifier() + 1;
		double perTick = SPEED_PER_TICK * (1 + 0.2 * amp);
		d.speedBucket = Math.max(0, d.speedBucket - perTick * tickDelta) + dist;
		double limit = perTick * integer("checks.speed.burst-ticks", 10) + dbl("checks.speed.slack", 0.3) + Math.min(1.0, p.getPing() / 250.0);
		if (!exemptMove && checkOn("speed") && d.speedBucket > limit && dist > 0) {
			violate(p, "speed", weight("speed", 1.0),
					"kova " + fmt(d.speedBucket) + " > " + fmt(limit), true);
			d.speedBucket = 0;
		}
		if (leak < 0) d.speedBucket = 0;

		// Fly: yükselme ve asılı kalma.
		double dy = to.getY() - from.getY();
		PotionEffect jb = p.getPotionEffect(PotionEffectType.JUMP_BOOST);
		double jumpBonus = jb == null ? 0 : (jb.getAmplifier() + 1) * 0.5;
		boolean airborne = !p.isOnGround() && !inClimbableOrLiquid(to);
		if (airborne && !exemptMove) {
			if (checkOn("fly") && dy > dbl("checks.fly.max-rise", 0.6) + jumpBonus) {
				violate(p, "fly", weight("fly", 2.0), "yükselme " + fmt(dy), true);
			}
			if (Math.abs(dy) < 0.01 && d.lastHoverTick != tick) {
				d.hoverCount++;
				d.lastHoverTick = tick;
				if (checkOn("fly") && d.hoverCount > integer("checks.fly.hover-ticks", 12)) {
					violate(p, "fly", weight("fly", 2.0), "havada asılı kalma " + d.hoverCount + " tick", true);
					d.hoverCount = 0;
				}
			} else if (Math.abs(dy) >= 0.01) {
				d.hoverCount = 0;
			}
		} else {
			d.hoverCount = 0;
		}

		// NoFall: istemci yerde diyor ama altında katı blok yok.
		if (checkOn("nofall") && p.isOnGround() && !exemptMove && !hasGroundSupport(to)
				&& !onSlimeOrHoney(to) && !inClimbableOrLiquid(to) && p.getFallDistance() == 0) {
			violate(p, "nofall", weight("nofall", 3.0), "yerde iddiası, zemin yok", true);
		}

		// Jesus: suyun üstünde desteksiz yatay hareket.
		Block feet = to.getWorld() == null ? null : to.getWorld().getBlockAt(to.getBlockX(), to.getBlockY(), to.getBlockZ());
		Block below = to.getWorld() == null ? null : to.getWorld().getBlockAt(to.getBlockX(), to.getBlockY() - 1, to.getBlockZ());
		if (checkOn("jesus") && feet != null && below != null && !exemptMove && !p.isSwimming()
				&& feet.getType() == Material.WATER && !below.getType().isSolid()
				&& below.getType() != Material.WATER && dist > 0.1) {
			violate(p, "jesus", weight("jesus", 1.0), "su yüzeyinde yürüme", true);
		}

		// Elytra: planör açıkken göğüslük elytra değilse.
		if (checkOn("elytra") && p.isGliding()) {
			ItemStack chest = p.getInventory().getChestplate();
			if (chest == null || chest.getType() != Material.ELYTRA) {
				violate(p, "elytra", weight("elytra", 2.0), "planör açık, göğüslük elytra değil", false);
			}
		}

		// Güvenli konum: yere basarken ve puan düşükken (yukarıda her saniye de güncellenir).
		if (p.isOnGround() && d.vl < 1 && solidBelow(to) && !sas.containsKey(p.getUniqueId())) {
			if (tick - d.lastSafeTick >= 10) {
				d.safe = to.clone();
				d.lastSafeTick = tick;
			}
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onTeleport(PlayerTeleportEvent e) {
		pd(e.getPlayer()).tpUntil = System.currentTimeMillis() + TP_EXEMPT_MS;
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onVelocity(PlayerVelocityEvent e) {
		Player p = e.getPlayer();
		PData d = pd(p);
		Vector v = e.getVelocity();
		d.kbUntil = System.currentTimeMillis() + KB_EXEMPT_MS;
		double h = horiz(v);
		if (h >= 0.25) {
			d.kbActive = true;
			d.kbTick = Bukkit.getCurrentTick();
			d.kbFrom = p.getLocation().clone();
			d.kbHoriz = h;
			d.kbVel = new Vector(v.getX(), 0, v.getZ());
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onDamage(EntityDamageEvent e) {
		if (e.getEntity() instanceof Player p) {
			pd(p).dmgUntil = System.currentTimeMillis() + DMG_EXEMPT_MS;
		}
	}

	// ------------------------------------------------------------------ dövüş kontrolleri

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onDamageByEntity(EntityDamageByEntityEvent e) {
		if (!(e.getDamager() instanceof Player attacker)) return;
		if (exempt(attacker)) return;
		Entity target = e.getEntity();
		if (!(target instanceof LivingEntity)) return;
		PData d = pd(attacker);
		checkNoSwing(attacker, d, System.currentTimeMillis());

		// Karantinadaki oyuncu saldıramaz.
		if (sas.containsKey(attacker.getUniqueId())) {
			e.setCancelled(true);
			return;
		}

		Location eye = attacker.getEyeLocation();
		BoundingBox box = target.getBoundingBox();
		Vector min = box.getMin();
		Vector max = box.getMax();
		double nx = Math.max(min.getX(), Math.min(eye.getX(), max.getX()));
		double ny = Math.max(min.getY(), Math.min(eye.getY(), max.getY()));
		double nz = Math.max(min.getZ(), Math.min(eye.getZ(), max.getZ()));
		Vector nearest = new Vector(nx, ny, nz);
		double dist = eye.toVector().distance(nearest);

		// Reach: sınır + ping toleransı (en fazla 1 blok).
		if (checkOn("reach")) {
			double tol = Math.min(1.0, attacker.getPing() / 100.0);
			double limit = dbl("checks.reach.max-distance", 3.2) + tol;
			if (dist > limit) {
				violate(attacker, "reach", weight("reach", 2.0),
						"mesafe " + fmt(dist) + " > " + fmt(limit), false);
			}
		}

		// Killaura (açı): bakış yönü ile hedef merkezi arasındaki açı.
		if (checkOn("killaura")) {
			Vector center = box.getCenter();
			Vector toT = center.clone().subtract(eye.toVector());
			Vector look = eye.getDirection();
			if (toT.lengthSquared() > 1e-6) {
				double cos = toT.normalize().dot(look.normalize());
				double ang = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cos))));
				if (ang > dbl("checks.killaura.max-angle", 70.0)) {
					violate(attacker, "killaura", weight("killaura", 2.5),
							"açı " + fmt(ang) + "°", false);
				}
			}
		}

		// Killaura (çoklu hedef): kısa sürede çok sayıda farklı oyuncuya vuruş.
		if (checkOn("killaura") && target instanceof Player victim) {
			long now = System.currentTimeMillis();
			long window = integer("checks.killaura.window-ms", 600);
			d.hits.addLast(new Hit(now, victim.getUniqueId()));
			while (!d.hits.isEmpty() && now - d.hits.peekFirst().t() > window) d.hits.removeFirst();
			long distinct = d.hits.stream().map(Hit::id).distinct().count();
			if (distinct >= integer("checks.killaura.max-targets", 3)) {
				violate(attacker, "killaura", weight("killaura", 2.5),
					distinct + " farklı oyuncuya " + window + " ms içinde vuruş", false);
				d.hits.clear();
			}
		}

		// WallHit: göz ile hedef arasında geçirgen olmayan blok.
		if (checkOn("wallhit") && dist > 0.01) {
			World w = eye.getWorld();
			if (w != null && w.getBlockAt(eye).isPassable()) {
				Vector dir = nearest.clone().subtract(eye.toVector());
				double len = dir.length();
				if (len > 0.01) {
					RayTraceResult r = w.rayTraceBlocks(eye, dir.normalize(), len,
							org.bukkit.FluidCollisionMode.NEVER, true);
					if (r != null && r.getHitBlock() != null && !r.getHitBlock().isPassable()) {
						violate(attacker, "wallhit", weight("wallhit", 1.5), "duvar arkasından vuruş", false);
					}
				}
			}
		}
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onAnimation(PlayerAnimationEvent e) {
		if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
		Player p = e.getPlayer();
		if (exempt(p)) return;
		PData d = pd(p);
		long now = System.currentTimeMillis();
		d.clicks.addLast(now);
		d.lastSwingMs = now;
		while (!d.clicks.isEmpty() && now - d.clicks.peekFirst() > 1000) d.clicks.removeFirst();
		if (checkOn("autoclicker") && d.clicks.size() > integer("checks.autoclicker.max-cps", 20)) {
			violate(p, "autoclicker", weight("autoclicker", 2.0), d.clicks.size() + " CPS", false);
		}
		// Ritim: son 25 tıklamanın aralık standart sapması.
		if (d.clicks.size() >= 25) {
			Long[] arr = d.clicks.toArray(new Long[0]);
			int n = arr.length;
			double[] gaps = new double[n - 1];
			double mean = 0;
			for (int i = 1; i < n; i++) {
				gaps[i - 1] = arr[i] - arr[i - 1];
				mean += gaps[i - 1];
			}
			mean /= gaps.length;
			double var = 0;
			for (double g : gaps) var += (g - mean) * (g - mean);
			double sd = Math.sqrt(var / gaps.length);
			if (checkOn("autoclicker") && mean < 250 && sd < dbl("checks.autoclicker.min-sd", 15)) {
				violate(p, "autoclicker", weight("autoclicker", 2.0),
						"robotik ritim (sd " + fmt(sd) + " ms)", false);
				d.clicks.clear();
			}
		}
	}

	// ------------------------------------------------------------------ blok kontrolleri

	private static final Set<Material> RARE = Set.of(Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE,
			Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE, Material.ANCIENT_DEBRIS);

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBreak(BlockBreakEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		if (sas.containsKey(p.getUniqueId())) {
			e.setCancelled(true);
			return;
		}
		PData d = pd(p);
		long now = System.currentTimeMillis();
		Block b = e.getBlock();
		checkNoSwing(p, d, now);
		checkBreakAngle(p, b, d, now);

		// Nuker: 1 saniyede kırma.
		d.breaks.addLast(now);
		while (!d.breaks.isEmpty() && now - d.breaks.peekFirst() > 1000) d.breaks.removeFirst();
		if (checkOn("nuker") && d.breaks.size() > integer("checks.nuker.max-breaks", 25)) {
			violate(p, "nuker", weight("nuker", 1.5), d.breaks.size() + " kırma/sn", false);
		}

		// XRay istatistiği.
		boolean rare = RARE.contains(b.getType());
		long windowMs = (long) (dbl("checks.xray.window-minutes", 10) * 60_000L);
		d.blockTimes.addLast(now);
		if (rare) d.rareTimes.addLast(now);
		while (!d.blockTimes.isEmpty() && now - d.blockTimes.peekFirst() > windowMs) d.blockTimes.removeFirst();
		while (!d.rareTimes.isEmpty() && now - d.rareTimes.peekFirst() > windowMs) d.rareTimes.removeFirst();
		if (checkOn("xray")) {
			int total = d.blockTimes.size();
			int r = d.rareTimes.size();
			if (total >= integer("checks.xray.min-blocks", 300) && r >= integer("checks.xray.min-rare", 15)
					&& (double) r / total > dbl("checks.xray.rare-ratio", 0.08)
					&& now - d.lastXrayMs > XRAY_COOLDOWN_MS) {
				d.lastXrayMs = now;
				violate(p, "xray", weight("xray", 2.0),
						"nadir oran " + fmt(100.0 * r / total) + "% (" + r + "/" + total + ")", false);
			}
		}

		checkBlockReach(p, b.getLocation().add(0.5, 0.5, 0.5));
		checkFreecam(p, b);
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onPlace(BlockPlaceEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		if (sas.containsKey(p.getUniqueId())) {
			e.setCancelled(true);
			return;
		}
		PData d = pd(p);
		long now = System.currentTimeMillis();
		d.places.addLast(now);
		while (!d.places.isEmpty() && now - d.places.peekFirst() > 1000) d.places.removeFirst();
		if (checkOn("fastplace") && d.places.size() > integer("checks.fastplace.max-places", 20)) {
			violate(p, "fastplace", weight("fastplace", 1.5), d.places.size() + " yerleştirme/sn", false);
		}
		Block against = e.getBlockAgainst();
		checkBlockReach(p, e.getBlock().getLocation().add(0.5, 0.5, 0.5));
		checkFreecam(p, against);
		checkScaffold(p, e.getBlock(), d);
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onInteract(PlayerInteractEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		PData d = pd(p);
		d.interactCount++;
		if (sas.containsKey(p.getUniqueId())) {
			e.setCancelled(true);
			return;
		}
		if (e.getClickedBlock() != null) {
			checkBlockReach(p, e.getClickedBlock().getLocation().add(0.5, 0.5, 0.5));
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onInteractEntity(PlayerInteractEntityEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		pd(p).interactCount++;
		if (sas.containsKey(p.getUniqueId())) e.setCancelled(true);
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onDrop(PlayerDropItemEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		PData d = pd(p);
		d.interactCount++;
		long now = System.currentTimeMillis();
		d.drops.addLast(now);
		while (!d.drops.isEmpty() && now - d.drops.peekFirst() > 1000) d.drops.removeFirst();
		if (checkOn("dropspam") && d.drops.size() > integer("checks.dropspam.max-per-second", 15)) {
			violate(p, "dropspam", weight("dropspam", 1.0), d.drops.size() + " atma/sn", false);
			d.drops.clear();
		}
		if (sas.containsKey(p.getUniqueId())) e.setCancelled(true);
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onInventory(InventoryClickEvent e) {
		HumanEntity h = e.getWhoClicked();
		if (!(h instanceof Player p) || exempt(p)) return;
		PData d = pd(p);
		d.interactCount++;
		long now = System.currentTimeMillis();
		d.invClicks.addLast(now);
		while (!d.invClicks.isEmpty() && now - d.invClicks.peekFirst() > 1000) d.invClicks.removeFirst();
		if (checkOn("invclick") && d.invClicks.size() > integer("checks.invclick.max-per-second", 40)) {
			violate(p, "invclick", weight("invclick", 1.0), d.invClicks.size() + " envanter tıklaması/sn", false);
			d.invClicks.clear();
		}
		if (sas.containsKey(p.getUniqueId())) e.setCancelled(true);
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onSign(SignChangeEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		pd(p).signCount++;
		if (sas.containsKey(p.getUniqueId())) e.setCancelled(true);
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onCommand(PlayerCommandPreprocessEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		pd(p).interactCount++;
		if (!sas.containsKey(p.getUniqueId())) return;
		String msg = e.getMessage().startsWith("/") ? e.getMessage().substring(1) : e.getMessage();
		String first = msg.split(" ")[0].toLowerCase(java.util.Locale.ROOT);
		if (!getConfig().getStringList("sas.allowed-commands").contains(first)) {
			e.setCancelled(true);
			p.sendMessage("§c[SmpGuard] Karantinadayken bu komutu kullanamazsınız.");
		}
	}

	/** Blok erişimi: göz konumu ile blok merkezi arası mesafe + ping toleransı. */
	private void checkBlockReach(Player p, Location blockCenter) {
		if (!checkOn("blockreach")) return;
		if (blockCenter.getWorld() == null || !blockCenter.getWorld().equals(p.getWorld())) return;
		double dist = p.getEyeLocation().toVector().distance(blockCenter.toVector());
		double tol = Math.min(1.0, p.getPing() / 100.0);
		double limit = dbl("checks.blockreach.max-distance", 5.0) + tol;
		if (dist > limit) {
			violate(p, "blockreach", weight("blockreach", 2.0), "mesafe " + fmt(dist) + " > " + fmt(limit), false);
		}
	}

	/** Freecam: imleç bloğu ile etkileşilen blok arasında büyük fark. Sadece tutarsızlık ölçülebilir. */
	private void checkFreecam(Player p, Block used) {
		if (!checkOn("freecam") || used == null) return;
		Block target = p.getTargetBlockExact(6);
		if (target == null) return;
		double diff = target.getLocation().toVector().distance(used.getLocation().toVector());
		if (diff > dbl("checks.freecam.crosshair-tolerance", 2.5)) {
			violate(p, "freecam", weight("freecam", 1.0), "imleç ile etkileşim farkı " + fmt(diff), false);
		}
	}

	// ------------------------------------------------------------------ bağlantı olayları

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent e) {
		Player p = e.getPlayer();
		pd(p).quitMs = 0;
		if (sas.containsKey(p.getUniqueId()) && sasCenter != null) {
			p.teleport(sasCenter);
			p.sendMessage("§c[SmpGuard] Karantinadasınız. Yetkililer incelemesi bitene kadar bekleyin.");
		}
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent e) {
		// Puan ve kanıt, quit-memory-minutes kadar bellekte kalır (everySecond temizler).
		UUID id = e.getPlayer().getUniqueId();
		PData d = data.get(id);
		if (d != null) {
			d.kbActive = false;
			d.quitMs = System.currentTimeMillis();
		}
		saveSas();
	}

	// ------------------------------------------------------------------ komutlar

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (!sender.hasPermission("smpguard.admin") && !(args.length > 0 && args[0].equalsIgnoreCase("alerts")
				&& sender.hasPermission("smpguard.alerts"))) {
			sender.sendMessage("§cBu komutu kullanmak için yetkiniz yok.");
			return true;
		}
		if (args.length == 0) {
			sendHelp(sender);
			return true;
		}
		String sub = args[0].toLowerCase(java.util.Locale.ROOT);
		switch (sub) {
			case "set" -> {
				if (!(sender instanceof Player p)) {
					sender.sendMessage("§cBu komutu oyuncu olarak kullanın.");
					return true;
				}
				sasCenter = p.getLocation().clone();
				saveSas();
				sender.sendMessage("§aKarantina merkezi bu konuma ayarlandı.");
			}
			case "add" -> {
				Player t = target(sender, args);
				if (t == null) return true;
				if (sasCenter == null) {
					sender.sendMessage("§cÖnce §f/sas set §cile merkezi ayarlayın.");
					return true;
				}
				if (sas.containsKey(t.getUniqueId())) {
					sender.sendMessage("§e" + t.getName() + " zaten karantinada.");
					return true;
				}
				enterSas(t, "yetkili: " + sender.getName());
				sender.sendMessage("§a" + t.getName() + " karantinaya alındı.");
			}
			case "remove" -> {
				UUID id = findSas(args);
				if (id == null) {
					sender.sendMessage("§cKarantinada böyle bir oyuncu yok.");
					return true;
				}
				exitSas(id, true);
				sender.sendMessage("§aKarantinadan çıkarıldı.");
			}
			case "acquit" -> {
				UUID id = findSas(args);
				if (id == null) {
					sender.sendMessage("§cKarantinada böyle bir oyuncu yok.");
					return true;
				}
				PData d = data.get(id);
				if (d != null) {
					d.vl = 0;
					d.evidence.clear();
				}
				sasHistory.computeIfPresent(id, (k, v) -> Math.max(0, v - 1));
				exitSas(id, true);
				log("TEMIZ", Bukkit.getOfflinePlayer(id).getName() == null ? "?" : Bukkit.getOfflinePlayer(id).getName(),
						"", "yetkili " + sender.getName() + " tarafından temiz çıkarıldı", null);
				sender.sendMessage("§aOyuncu temiz çıkarıldı; puan ve geçmiş sayacı azaltıldı.");
			}
			case "list" -> {
				if (sas.isEmpty()) {
					sender.sendMessage("§7Karantinada kimse yok.");
					return true;
				}
				StringBuilder sb = new StringBuilder("§6Karantinadakiler: §f");
				for (SasEntry e : sas.values()) sb.append(e.name).append(' ');
				sender.sendMessage(sb.toString().trim());
			}
			case "info" -> {
				Player t = target(sender, args);
				if (t == null) return true;
				PData d = data.get(t.getUniqueId());
				sender.sendMessage("§6" + t.getName() + " §7VL=" + (d == null ? "0" : fmt(d.vl))
						+ " SAS=" + (sas.containsKey(t.getUniqueId()) ? "evet" : "hayır")
						+ " geçmiş=" + sasHistory.getOrDefault(t.getUniqueId(), 0));
			}
			case "evidence" -> {
				UUID id = args.length > 1 ? findPlayerId(args[1]) : null;
				if (id == null) {
					sender.sendMessage("§cOyuncu bulunamadı.");
					return true;
				}
				PData d = data.get(id);
				if (d == null || d.evidence.isEmpty()) {
					sender.sendMessage("§7Kanıt yok.");
					return true;
				}
				for (String line : d.evidence) sender.sendMessage("§7" + line);
			}
			case "ban" -> {
				Player t = target(sender, args);
				if (t == null) return true;
				punish(t, "yetkili: " + sender.getName());
				sender.sendMessage("§cBan uygulandı.");
			}
			case "tp" -> {
				if (!(sender instanceof Player self)) {
					sender.sendMessage("§cBu komutu oyuncu olarak kullanın.");
					return true;
				}
				Player t = target(sender, args);
				if (t == null) return true;
				self.teleport(t.getLocation());
			}
			case "alerts" -> {
				if (!(sender instanceof Player self)) {
					sender.sendMessage("§cBu komutu oyuncu olarak kullanın.");
					return true;
				}
				if (alertsOff.remove(self.getUniqueId())) {
					sender.sendMessage("§aUyarılar açıldı.");
				} else {
					alertsOff.add(self.getUniqueId());
					sender.sendMessage("§7Uyarılar kapatıldı.");
				}
			}
			case "reload" -> {
				reloadAll();
				sender.sendMessage("§aSmpGuard yapılandırması yeniden yüklendi.");
			}
			case "help" -> sendHelp(sender);
			case "status" -> {
				sender.sendMessage("§6SmpGuard durumu");
				sender.sendMessage("§7TPS: §f" + fmt(currentTps()) + "  §7MSPT: §f" + fmt(serverMspt()) + "  §7Çevrimiçi: §f" + Bukkit.getOnlinePlayers().size());
				sender.sendMessage("§7Karantinadakiler: §f" + sas.size() + "  §7İzlenen oyuncu: §f" + data.size());
				sender.sendMessage("§7Açık kontrol: §f" + enabledChecks() + "§7/§f" + CHECK_NAMES.length);
			}
			case "top" -> {
				List<Map.Entry<String, Double>> rows = new ArrayList<>();
				for (Map.Entry<UUID, PData> en : data.entrySet()) {
					if (en.getValue().vl <= 0) continue;
					String name = Bukkit.getOfflinePlayer(en.getKey()).getName();
					rows.add(Map.entry(name == null ? en.getKey().toString() : name, en.getValue().vl));
				}
				if (rows.isEmpty()) {
					sender.sendMessage("§7Puanı olan oyuncu yok.");
					return true;
				}
				rows.sort(Map.Entry.<String, Double>comparingByValue().reversed());
				sender.sendMessage("§6En yüksek puanlar:");
				for (int i = 0; i < Math.min(10, rows.size()); i++) {
					sender.sendMessage("§f" + (i + 1) + ". §e" + rows.get(i).getKey() + " §7VL=" + fmt(rows.get(i).getValue()));
				}
			}
			default -> sender.sendMessage("§cBilinmeyen alt komut: §f" + sub + " §7(yardım için §f/sas help§7)");
		}
		return true;
	}

	private static final String[] CHECK_NAMES = {"speed", "fly", "nofall", "jesus", "elytra", "timer", "badpackets",
		"reach", "killaura", "wallhit", "autoclicker", "antikb", "nuker", "fastplace", "blockreach", "freecam",
		"xray", "totem", "scaffold", "bowaim", "invclick", "dropspam", "noswing"};

	private int enabledChecks() {
		int n = 0;
		for (String c : CHECK_NAMES) if (checkOn(c)) n++;
		return n;
	}

	private void sendHelp(CommandSender s) {
		s.sendMessage("§6SmpGuard §7— /sas komutları");
		s.sendMessage("§f/sas set §7— karantina merkezini bulunduğun yere ayarlar");
		s.sendMessage("§f/sas add <oyuncu> §7— oyuncuyu karantinaya alır");
		s.sendMessage("§f/sas remove <oyuncu> §7— karantinadan çıkarır (eski konumuna döner)");
		s.sendMessage("§f/sas acquit <oyuncu> §7— temiz çıkarır, puanı ve geçmişi sıfırlar");
		s.sendMessage("§f/sas list §7— karantinadakileri listeler");
		s.sendMessage("§f/sas info <oyuncu> §7— puan ve karantina durumu");
		s.sendMessage("§f/sas top §7— en yüksek puanlı oyuncular");
		s.sendMessage("§f/sas evidence <oyuncu> §7— son kanıt satırları");
		s.sendMessage("§f/sas ban <oyuncu> §7— ban uygular");
		s.sendMessage("§f/sas tp <oyuncu> §7— oyuncunun yanına ışınlanır");
		s.sendMessage("§f/sas status §7— TPS, MSPT ve açık kontrol sayısı");
		s.sendMessage("§f/sas alerts §7— uyarıları açar/kapatır");
		s.sendMessage("§f/sas reload §7— config.yml dosyasını yeniden yükler");
	}

	/** Kol sallamadan kırma/vuruş: son swing'den grace-ms sonra gelen eylemler sayılır. */
	private void checkNoSwing(Player p, PData d, long now) {
		if (!checkOn("noswing") || now - d.lastSwingMs <= dbl("checks.noswing.grace-ms", 600)) return;
		d.noSwingTimes.addLast(now);
		while (!d.noSwingTimes.isEmpty() && now - d.noSwingTimes.peekFirst() > 10_000) d.noSwingTimes.removeFirst();
		if (d.noSwingTimes.size() >= integer("checks.noswing.min-count", 4)) {
			violate(p, "noswing", weight("noswing", 1.0), d.noSwingTimes.size() + " kol sallamasız eylem/10 sn", false);
			d.noSwingTimes.clear();
		}
	}

	/** Bakmadan kırma: kırılan blok bakış yönünden çok uzaksa (nuker benzeri). */
	private void checkBreakAngle(Player p, Block b, PData d, long now) {
		if (!checkOn("nuker")) return;
		Location eye = p.getEyeLocation();
		Vector toB = b.getLocation().add(0.5, 0.5, 0.5).toVector().subtract(eye.toVector());
		if (toB.lengthSquared() < 1e-6) return;
		double cos = toB.normalize().dot(eye.getDirection().normalize());
		double ang = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cos))));
		if (ang <= dbl("checks.nuker.max-angle", 75.0)) return;
		d.offAngle.addLast(now);
		while (!d.offAngle.isEmpty() && now - d.offAngle.peekFirst() > 1000) d.offAngle.removeFirst();
		if (d.offAngle.size() >= integer("checks.nuker.min-off-angle", 3)) {
			violate(p, "nuker", weight("nuker", 1.5), "bakmadan kırma: " + fmt(ang) + "° (" + d.offAngle.size() + "/sn)", false);
			d.offAngle.clear();
		}
	}

	private Player target(CommandSender sender, String[] args) {
		if (args.length < 2) {
			sender.sendMessage("§cKullanım: §f/sas " + args[0] + " <oyuncu>");
			return null;
		}
		Player t = Bukkit.getPlayerExact(args[1]);
		if (t == null) sender.sendMessage("§cOyuncu çevrimiçi değil.");
		return t;
	}

	private UUID findPlayerId(String name) {
		Player online = Bukkit.getPlayerExact(name);
		if (online != null) return online.getUniqueId();
		for (Map.Entry<UUID, SasEntry> en : sas.entrySet()) {
			if (en.getValue().name.equalsIgnoreCase(name)) return en.getKey();
		}
		return null;
	}

	private UUID findSas(String[] args) {
		if (args.length < 2) return null;
		for (Map.Entry<UUID, SasEntry> en : sas.entrySet()) {
			if (en.getValue().name.equalsIgnoreCase(args[1])) return en.getKey();
		}
		return null;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		List<String> out = new ArrayList<>();
		if (args.length == 1) {
			for (String s : List.of("set", "add", "remove", "acquit", "list", "info", "evidence", "ban", "tp", "alerts", "reload", "help", "status", "top")) {
				if (s.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) out.add(s);
			}
			return out;
		}
		if (args.length == 2) {
			String sub = args[0].toLowerCase(java.util.Locale.ROOT);
			if (sub.equals("remove") || sub.equals("acquit") || sub.equals("evidence")) {
				for (SasEntry e : sas.values()) {
					if (e.name.toLowerCase(java.util.Locale.ROOT).startsWith(args[1].toLowerCase(java.util.Locale.ROOT))) out.add(e.name);
				}
			} else if (sub.equals("add") || sub.equals("info") || sub.equals("ban") || sub.equals("tp")) {
				for (Player p : Bukkit.getOnlinePlayers()) {
					if (p.getName().toLowerCase(java.util.Locale.ROOT).startsWith(args[1].toLowerCase(java.util.Locale.ROOT))) out.add(p.getName());
				}
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ veri sınıfları

	private static final class PData {
		double vl;
		long lastAlertMs;
		long lastViolationMs;
		long lastXrayMs;
		final Deque<String> evidence = new ArrayDeque<>();
		Location safe;
		long lastSafeTick;
		long tpUntil;
		long kbUntil;
		long dmgUntil;
		long slimeUntil;
		// hız ve hareket
		double speedBucket;
		long lastMoveTick;
		int moveCount;
		int hoverCount;
		int lastHoverTick = -1;
		// knockback
		boolean kbActive;
		int kbTick;
		Location kbFrom;
		double kbHoriz;
		Vector kbVel;
		// tıklama ve blok
		final Deque<Long> clicks = new ArrayDeque<>();
		final Deque<Long> breaks = new ArrayDeque<>();
		final Deque<Long> places = new ArrayDeque<>();
		final Deque<Long> blockTimes = new ArrayDeque<>();
		final Deque<Long> rareTimes = new ArrayDeque<>();
		// paket spam
		int interactCount;
		int interactStreak;
		int signCount;
		int signStreak;
		int lagStreak;
		// dövüş, envanter, eşya atma
		final Deque<Hit> hits = new ArrayDeque<>();
		final Deque<Long> invClicks = new ArrayDeque<>();
		final Deque<Long> drops = new ArrayDeque<>();
		// çıkış sonrası verinin korunması (0 = oyuncu çevrimiçi)
		long quitMs;
		// totem, scaffold, yay
		final Deque<Long> totemMoves = new ArrayDeque<>();
		boolean walking;
		int scaffoldStreak;
		int lastScaffoldTick = -100;
		final Deque<Boolean> bowOutcomes = new ArrayDeque<>();
		// kol sallamasız eylem ve bakmadan kırma
		long lastSwingMs;
		final Deque<Long> noSwingTimes = new ArrayDeque<>();
		final Deque<Long> offAngle = new ArrayDeque<>();
		final Deque<Long> boatSus = new ArrayDeque<>();
	}

	private record Hit(long t, UUID id) {}

	private static final class SasEntry {
		final String name;
		final Location origin;
		final long since;

		SasEntry(String name, Location origin, long since) {
			this.name = name;
			this.origin = origin;
			this.since = since;
		}
	}

	// ------------------------------------------------------------------ totem, scaffold, yay

	private static boolean isTotem(ItemStack it) {
		return it != null && it.getType() == Material.TOTEM_OF_UNDYING;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onSwapHand(PlayerSwapHandItemsEvent e) {
		Player p = e.getPlayer();
		if (exempt(p)) return;
		if (isTotem(e.getMainHandItem()) || isTotem(e.getOffHandItem())) countTotemMove(p);
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onInventoryTotem(InventoryClickEvent e) {
		if (!(e.getWhoClicked() instanceof Player p) || exempt(p)) return;
		if (e.getSlot() != 40 || !(e.getClickedInventory() instanceof PlayerInventory)) return;
		if (isTotem(e.getCursor()) || isTotem(e.getCurrentItem())) countTotemMove(p);
	}

	/** Auto-totem: kısa sürede tekrar tekrar totem eşya değiştirme. */
	private void countTotemMove(Player p) {
		if (!checkOn("totem")) return;
		PData d = pd(p);
		long now = System.currentTimeMillis();
		long win = integer("checks.totem.window-ms", 2000);
		d.totemMoves.addLast(now);
		while (!d.totemMoves.isEmpty() && now - d.totemMoves.peekFirst() > win) d.totemMoves.removeFirst();
		if (d.totemMoves.size() >= integer("checks.totem.max-moves", 4)) {
			violate(p, "totem", weight("totem", 2.0), d.totemMoves.size() + " totem hareketi/" + win + " ms", false);
			d.totemMoves.clear();
		}
	}

	/** Scaffold: yürürken, aşağı bakarak, ardışık olarak ayağının altına blok yerleştirme. */
	private void checkScaffold(Player p, Block placed, PData d) {
		if (!checkOn("scaffold") || placed == null) return;
		Location pl = p.getLocation();
		int tick = Bukkit.getCurrentTick();
		boolean below = placed.getY() < pl.getBlockY();
		boolean looking = pl.getPitch() > dbl("checks.scaffold.min-pitch", 70.0);
		boolean suspicious = below && looking && d.walking && tick - d.lastScaffoldTick <= 4;
		d.scaffoldStreak = suspicious ? d.scaffoldStreak + 1 : 0;
		d.lastScaffoldTick = tick;
		if (d.scaffoldStreak >= integer("checks.scaffold.streak", 14)) {
			violate(p, "scaffold", weight("scaffold", 1.0), d.scaffoldStreak + " ardışık aşağı blok", false);
			d.scaffoldStreak = 0;
		}
	}

	/** Yay aimbot: uzun menzilde (min-range üstü) isabet oranı aşırı yüksekse. */
	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onProjectileHit(ProjectileHitEvent e) {
		if (!(e.getEntity() instanceof AbstractArrow)) return;
		if (!(e.getEntity().getShooter() instanceof Player shooter)) return;
		if (exempt(shooter) || !checkOn("bowaim")) return;
		double range = e.getEntity().getLocation().distance(shooter.getLocation());
		if (range < dbl("checks.bowaim.min-range", 15.0)) return;
		PData d = pd(shooter);
		d.bowOutcomes.addLast(e.getHitEntity() instanceof LivingEntity);
		int sample = integer("checks.bowaim.sample", 20);
		while (d.bowOutcomes.size() > sample) d.bowOutcomes.removeFirst();
		if (d.bowOutcomes.size() >= integer("checks.bowaim.min-samples", 12)) {
			long hits = d.bowOutcomes.stream().filter(Boolean::booleanValue).count();
			double ratio = hits / (double) d.bowOutcomes.size();
			if (ratio >= dbl("checks.bowaim.max-ratio", 0.9)) {
				violate(shooter, "bowaim", weight("bowaim", 2.0),
						"uzun menzil isabet oranı %" + (int) (ratio * 100) + " (" + d.bowOutcomes.size() + " atış)", false);
				d.bowOutcomes.clear();
			}
		}
	}

	// ------------------------------------------------------------------ Discord webhook

	private static String json(String s) {
		return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
	}

	/** Mesajı sıraya koyar; gönderim startWebhook() ile periyodik ve toplu yapılır. */
	private void sendWebhook(String text) {
		if (!bool("webhook.enabled", false) || str("webhook.url", "").isBlank()) return;
		if (webhookQueue.size() >= 500) webhookQueue.pollFirst();
		webhookQueue.addLast(text);
	}

	private void startWebhook() {
		long ticks = Math.max(20L, integer("webhook.min-interval-ms", 1200) / 50L);
		Bukkit.getScheduler().runTaskTimerAsynchronously(this, this::flushWebhook, ticks, ticks);
	}

	/** Sıradaki satırları tek embed'de (en çok 10 satır, ~3800 karakter) gönderir. Asenkron thread'de çalışır. */
	private void flushWebhook() {
		if (webhookQueue.isEmpty() || !bool("webhook.enabled", false)) return;
		String url = str("webhook.url", "");
		if (url.isBlank()) return;
		StringBuilder desc = new StringBuilder();
		int color = 0xF1C40F;
		int count = 0;
		while (count < 10 && !webhookQueue.isEmpty()) {
			String line = webhookQueue.peekFirst();
		if (desc.length() + line.length() > 3800) {
			if (desc.length() > 0) break;
			line = line.substring(0, Math.min(line.length(), 3000)) + "…";
		}
			webhookQueue.pollFirst();
			count++;
			String low = line.toLowerCase(java.util.Locale.ROOT);
			if (low.contains("ban") || low.contains("yasaklı")) color = 0xE74C3C;
			else if (color != 0xE74C3C && (low.contains("karantina") || low.contains("sas"))) color = 0xE67E22;
			desc.append("• ").append(line).append('\n');
		}
		if (count == 0) return;
		try {
			if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
			String payload = "{\"embeds\":[{\"title\":\"SmpGuard\",\"description\":" + json(desc.toString().trim())
					+ ",\"color\":" + color
					+ ",\"timestamp\":" + json(java.time.Instant.now().toString())
					+ ",\"footer\":{\"text\":\"SmpGuard " + getDescription().getVersion() + "\"}}]}";
			HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
					.header("Content-Type", "application/json")
					.POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8)).build();
			http.sendAsync(req, HttpResponse.BodyHandlers.discarding()).exceptionally(err -> {
				warnWebhook(err.getMessage());
				return null;
			});
		} catch (IllegalArgumentException bad) {
			warnWebhook(bad.getMessage());
		}
	}

	private String buildStatus() {
		java.util.Locale r = java.util.Locale.ROOT;
		return "{\"tps\":" + String.format(r, "%.2f", tpsCache)
				+ ",\"mspt\":" + String.format(r, "%.2f", serverMspt())
				+ ",\"online\":" + Bukkit.getOnlinePlayers().size()
				+ ",\"quarantine\":" + sas.size()
				+ ",\"tracked\":" + data.size()
				+ ",\"webhook_queue\":" + webhookQueue.size() + "}";
	}

	private void warnWebhook(String why) {
		if (webhookWarned) return;
		webhookWarned = true;
		getLogger().warning("Discord webhook gönderilemedi: " + why);
	}

	// ------------------------------------------------------------------ web panel

	private void startPanel() {
		if (!bool("panel.enabled", false)) return;
		String token = str("panel.token", "");
		if (token.length() < 16) {
			getLogger().warning("Panel başlatılmadı: panel.token en az 16 karakter olmalı.");
			return;
		}
		int port = integer("panel.port", 8765);
		byte[] expected = ("Bearer " + token).getBytes(StandardCharsets.UTF_8);
		try {
			panelServer = HttpServer.create(new InetSocketAddress(port), 0);
			panelServer.createContext("/api/alerts", exch -> {
				String auth = exch.getRequestHeaders().getFirst("Authorization");
				if (auth == null || !MessageDigest.isEqual(auth.getBytes(StandardCharsets.UTF_8), expected)) {
					exch.sendResponseHeaders(401, -1);
					exch.close();
					return;
				}
				java.util.Map<String, String> q = parseQuery(exch.getRequestURI().getRawQuery());
				int limit = Math.min(500, Math.max(1, parseIntSafe(q.get("limit"), 100)));
				String check = q.getOrDefault("check", "").toLowerCase(java.util.Locale.ROOT);
				String player = q.getOrDefault("player", "").toLowerCase(java.util.Locale.ROOT);
				java.util.List<String> picked = new java.util.ArrayList<>();
				for (String line : recentAlerts) {
					String low = line.toLowerCase(java.util.Locale.ROOT);
					if (!check.isEmpty() && !low.contains(check)) continue;
					if (!player.isEmpty() && !low.contains(player)) continue;
					picked.add(line);
				}
				java.util.List<String> tail = picked.subList(Math.max(0, picked.size() - limit), picked.size());
				StringBuilder sb = new StringBuilder("[");
				boolean first = true;
				for (String line : tail) {
					if (!first) sb.append(',');
					sb.append(json(line));
					first = false;
				}
				sb.append(']');
				byte[] out = sb.toString().getBytes(StandardCharsets.UTF_8);
				exch.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
				exch.sendResponseHeaders(200, out.length);
				try (OutputStream os = exch.getResponseBody()) {
					os.write(out);
				}
			});
			panelServer.createContext("/api/status", exch -> {
				String auth = exch.getRequestHeaders().getFirst("Authorization");
				if (auth == null || !MessageDigest.isEqual(auth.getBytes(StandardCharsets.UTF_8), expected)) {
					exch.sendResponseHeaders(401, -1);
					exch.close();
					return;
				}
				byte[] out = statusJson.getBytes(StandardCharsets.UTF_8);
				exch.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
				exch.sendResponseHeaders(200, out.length);
				try (OutputStream os = exch.getResponseBody()) {
					os.write(out);
				}
			});
			panelServer.start();
			getLogger().info("Panel açık: port " + port + " (/api/alerts, Authorization: Bearer <token>)");
		} catch (IOException ex) {
			getLogger().warning("Panel başlatılamadı: " + ex.getMessage());
		}
	}

	// ------------------------------------------------------------------ istemci markası

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoinBrand(PlayerJoinEvent e) {
		Player p = e.getPlayer();
		String brand = p.getClientBrandName();
		if (brand == null || brand.isBlank()) brand = "bilinmiyor";
		if (bool("client-brand.log-all", true)) {
			log("MARKA", p.getName(), "", brand, p.getLocation());
		}
		if (!bool("client-brand.enabled", false) || exempt(p)) return;
		String low = brand.toLowerCase(java.util.Locale.ROOT);
		for (String bad : getConfig().getStringList("client-brand.blocklist")) {
			if (bad == null || bad.isBlank()) continue;
			if (low.contains(bad.toLowerCase(java.util.Locale.ROOT))) {
				log("MARKA-YASAK", p.getName(), "brand", brand, p.getLocation());
				sendAlert("§c[SmpGuard] §f" + p.getName() + " §cyasaklı istemci markası: §f" + brand);
				p.kick(Component.text(str("messages.kick-brand", "Bu istemci sunucuda kullanılamaz.")));
				return;
			}
		}
	}

	/** Sadece log iş parçacığında çağrılır. Dosya log-max-mb'a ulaşınca .1, .2 ... diye kaydırır. */
	private void rotateLogIfNeeded() {
		double maxMb = dbl("log-max-mb", 20);
		if (maxMb <= 0 || logFile == null || !logFile.exists()) return;
		long max = (long) (maxMb * 1024 * 1024);
		if (logFile.length() < max) return;
		int keep = Math.max(1, integer("log-keep", 5));
		File dir = logFile.getParentFile();
		String base = logFile.getName();
		File oldest = new File(dir, base + "." + keep);
		if (oldest.exists() && !oldest.delete()) getLogger().warning("Eski log silinemedi: " + oldest.getName());
		for (int i = keep - 1; i >= 1; i--) {
			File from = new File(dir, base + "." + i);
			if (from.exists()) from.renameTo(new File(dir, base + "." + (i + 1)));
		}
		if (!logFile.renameTo(new File(dir, base + ".1"))) getLogger().warning("Log döndürülemedi.");
	}

	// ------------------------------------------------------------------ tekne uçma (boat fly) savunması

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBoatMove(VehicleMoveEvent e) {
		if (!(e.getVehicle() instanceof Boat boat) || !checkOn("boatfly")) return;
		Player rider = null;
		for (Entity en : boat.getPassengers()) {
			if (en instanceof Player pl) { rider = pl; break; }
		}
		if (rider == null || exempt(rider)) return;
		Location from = e.getFrom();
		Location to = e.getTo();
		if (from == null || to == null || !from.getWorld().equals(to.getWorld())) return;

		double dy = to.getY() - from.getY();
		double step = Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ());
		String why = null;
		if (dy > dbl("checks.boatfly.max-rise", 0.25) && !nearLiquid(to, 2)) {
			why = "suda olmayan tekne yükseliyor (" + fmt(dy) + ")";
		} else if (step > dbl("checks.boatfly.max-step", 1.5)) {
			why = "tekne çok hızlı (" + fmt(step) + " blok/olay)";
		}
		if (why == null) return;

		PData d = pd(rider);
		long now = System.currentTimeMillis();
		d.boatSus.addLast(now);
		while (!d.boatSus.isEmpty() && now - d.boatSus.peekFirst() > 3000) d.boatSus.removeFirst();
		if (d.boatSus.size() >= integer("checks.boatfly.min-count", 6)) {
			violate(rider, "boatfly", weight("boatfly", 1.5), why, false);
			d.boatSus.clear();
		}
	}

	/** Verilen konumun 'r' blok çevresinde sıvı (su vb.) var mı. Tekne suda gezebildiği için yükselme kontrolünde kullanılır. */
	private static boolean nearLiquid(Location l, int r) {
		World w = l.getWorld();
		int bx = l.getBlockX(), by = l.getBlockY(), bz = l.getBlockZ();
		for (int x = -r; x <= r; x++) {
			for (int y = -r; y <= r; y++) {
				for (int z = -r; z <= r; z++) {
					Block b = w.getBlockAt(bx + x, by + y, bz + z);
					if (b.isLiquid()) return true;
				}
			}
		}
		return false;
	}

	private static java.util.Map<String, String> parseQuery(String raw) {
		java.util.Map<String, String> m = new java.util.HashMap<>();
		if (raw == null || raw.isBlank()) return m;
		for (String part : raw.split("&")) {
			int eq = part.indexOf('=');
			if (eq <= 0) continue;
			String k = URLDecoder.decode(part.substring(0, eq), StandardCharsets.UTF_8);
			String v = URLDecoder.decode(part.substring(eq + 1), StandardCharsets.UTF_8);
			m.put(k, v);
		}
		return m;
	}

	private static int parseIntSafe(String v, int def) {
		try {
			return v == null ? def : Integer.parseInt(v.trim());
		} catch (NumberFormatException ex) {
			return def;
		}
	}
}

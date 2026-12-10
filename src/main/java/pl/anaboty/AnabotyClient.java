package pl.anaboty;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_2561;
import net.minecraft.class_304;
import net.minecraft.class_310;
import net.minecraft.class_3675;
import net.minecraft.class_437;
import net.minecraft.class_442;
import net.minecraft.class_500;
import net.minecraft.class_124;
import pl.anaboty.bot.Bot;
import pl.anaboty.gui.BotScreen;
import pl.anaboty.gui.Theme;

public class AnabotyClient implements ClientModInitializer {

    public static final int MAX_BOTS = 300;

    public static long stagger = 1000L;
    public static long joinJitter = 400L;
    public static String password = "Haslo-123";
    public static boolean autoAuth = true;

    public static int formationMode = 1;
    public static double formationSpacing = 2.0;
    public static String formationLeader = "";

    public static boolean autoFollow = true;
    public static String followNick = "";

    public static boolean autoReconnect = true;
    public static long reconnectDelay = 5000L;
    public static int maxReconnectTries = 10;

    public static int botFps = 15;
    public static boolean antiAfk = true;

    /** Auto /afk po wejściu na serwer. */
    public static boolean autoAfk = true;
    public static long afkDelayMs = 60000L;
    public static String afkCommand = "/afk";

    /** Strefa AFK – pozycja do teleportu (komenda lub coords). */
    public static String afkZoneCommand = "/warp afk";
    public static double afkX = 0, afkY = 64, afkZ = 0;
    public static boolean afkUseCommand = true;

    /** Proxy: host:port lub host:port:user:pass – jedna linia na bota albo wspólna lista rotacyjna. */
    public static final String[] proxies = new String[MAX_BOTS];
    public static boolean useProxy = false;
    /** Wspólna lista proxy (rotacja), linia = host:port lub host:port:user:pass */
    public static final List<String> proxyPool = new ArrayList<>();

    /** Masowe komendy – preset z GUI. */
    public static String massCommand = "/spawn";
    public static long massCommandCooldown = 1500L;

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("anaboty.txt");
    public static class_304 openKey;
    public static final Bot[] bots;
    public static final String[] nicks;
    private static final long[] queued;
    private static final long[] reconnectAt;
    private static final int[] reconnectTries;
    public static int count;
    public static int selected;
    public static String address;

    public static final int PROFILE_COUNT = 3;
    public static final Profile[] profiles = new Profile[PROFILE_COUNT];
    public static int activeProfile = 0;

    /** Ostatnie kicki do powiadomień. */
    public static final List<String> kickLog = new ArrayList<>();
    public static String lastKickNotify = "";

    public static final class Profile {
        public String name = "Profil";
        public String address = "localhost";
        public int count = 1;
        public String password = "Haslo-123";
        public final String[] nicks = new String[MAX_BOTS];
    }

    static {
        for (int i = 0; i < PROFILE_COUNT; ++i) {
            profiles[i] = new Profile();
            profiles[i].name = "Profil " + (i + 1);
        }
    }

    public static void saveToProfile(int idx) {
        if (idx < 0 || idx >= PROFILE_COUNT) return;
        Profile p = profiles[idx];
        p.address = address;
        p.count = count;
        p.password = password;
        for (int i = 0; i < MAX_BOTS; ++i) {
            p.nicks[i] = i < count ? nicks[i] : null;
        }
        save();
    }

    public static void loadFromProfile(int idx) {
        if (idx < 0 || idx >= PROFILE_COUNT) return;
        Profile p = profiles[idx];
        address = p.address != null ? p.address : "localhost";
        password = p.password != null ? p.password : "Haslo-123";
        setCount(Math.max(1, Math.min(MAX_BOTS, p.count)));
        for (int i = 0; i < count; ++i) {
            nicks[i] = p.nicks[i];
        }
        fillNicks();
        activeProfile = idx;
        save();
    }

    @Override
    public void onInitializeClient() {
        openKey = KeyBindingHelper.registerKeyBinding(new class_304(
            "key.anaboty.open",
            class_3675.class_307.field_1668,
            class_3675.method_15985(org.lwjgl.glfw.GLFW.GLFW_KEY_X, -1).method_1444(),
            "category.anaboty"
        ));
        load();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.method_1434()) {
                client.method_1507(new BotScreen(null));
            }
            long now = System.currentTimeMillis();

            for (int i = 0; i < MAX_BOTS; ++i) {
                if (queued[i] == 0L || now < queued[i]) continue;
                AnabotyClient.queued[i] = 0L;
                if (i >= count || bots[i] != null && bots[i].active()) continue;
                startBot(i);
            }

            if (autoReconnect) {
                for (int i = 0; i < count; ++i) {
                    if (reconnectAt[i] == 0L || now < reconnectAt[i]) continue;
                    if (bots[i] != null && bots[i].active()) {
                        reconnectAt[i] = 0L;
                        continue;
                    }
                    if (reconnectTries[i] >= maxReconnectTries) {
                        reconnectAt[i] = 0L;
                        continue;
                    }
                    reconnectAt[i] = 0L;
                    reconnectTries[i]++;
                    startBot(i);
                }
            }

            if (now % 20 == 0) {
                applyFollowAndFormation();
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof class_442) && !(screen instanceof class_500)) {
                return;
            }
            ScreenKeyboardEvents.afterKeyPress((class_437) screen).register((s, key, scancode, modifiers) -> {
                if (openKey.method_1417(key, scancode)) {
                    client.method_1507((class_437) new BotScreen(s));
                }
            });
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> AnabotyClient.disconnectAll());
    }

    public static void notify(class_310 client, String msg, boolean warn) {
        lastKickNotify = msg;
        if (client != null && client.field_1724 != null) {
            client.field_1724.method_7353(
                class_2561.method_43470(msg).method_27692(warn ? class_124.field_1061 : class_124.field_1060),
                false
            );
        }
    }

    public static void onKick(String nick, String reason) {
        String line = nick + ": " + reason;
        kickLog.add(0, line);
        while (kickLog.size() > 30) kickLog.remove(kickLog.size() - 1);
        lastKickNotify = "Kick: " + line;
        class_310 client = class_310.method_1551();
        notify(client, "Anaboty kick → " + nick + " | " + reason, true);
    }

    private static void startBot(int i) {
        if (i < 0 || i >= count) return;
        if (bots[i] != null && bots[i].active()) return;
        String proxy = resolveProxy(i);
        AnabotyClient.bots[i] = new Bot(nicks[i], address, proxy);
        assignFormationSlots();
        applyFollowAndFormation();
    }

    public static String resolveProxy(int botIndex) {
        if (!useProxy) return null;
        if (proxies[botIndex] != null && !proxies[botIndex].isBlank()) {
            return proxies[botIndex].strip();
        }
        if (!proxyPool.isEmpty()) {
            return proxyPool.get(botIndex % proxyPool.size());
        }
        return null;
    }

    public static void onBotDisconnected(int index) {
        if (!autoReconnect) return;
        if (index < 0 || index >= MAX_BOTS || index >= count) return;
        if (reconnectTries[index] >= maxReconnectTries) return;
        long jitter = joinJitter > 0 ? ThreadLocalRandom.current().nextLong(joinJitter + 1) : 0L;
        reconnectAt[index] = System.currentTimeMillis() + reconnectDelay + jitter;
    }

    public static void resetReconnect(int index) {
        if (index >= 0 && index < MAX_BOTS) {
            reconnectTries[index] = 0;
            reconnectAt[index] = 0L;
        }
    }

    public static void applyFollowAndFormation() {
        assignFormationSlots();
        String target = followNick != null ? followNick.strip() : "";
        if (target.isEmpty()) {
            target = formationLeader != null ? formationLeader.strip() : "";
        }
        for (int i = 0; i < count; ++i) {
            if (bots[i] == null || !bots[i].active()) continue;
            if (autoFollow && !target.isEmpty()) {
                if (nicks[i] != null && nicks[i].equalsIgnoreCase(target)) {
                    bots[i].setFollowTarget(null);
                } else {
                    bots[i].setFollowTarget(target);
                }
            }
        }
    }

    public static void assignFormationSlots() {
        int slot = 0;
        int leaderIdx = -1;
        if (formationLeader != null && !formationLeader.isBlank()) {
            for (int i = 0; i < count; ++i) {
                if (nicks[i] != null && nicks[i].equalsIgnoreCase(formationLeader)) {
                    leaderIdx = i;
                    break;
                }
            }
        }
        for (int i = 0; i < count; ++i) {
            if (bots[i] == null || !bots[i].active()) continue;
            if (i == leaderIdx) bots[i].setFormationSlot(0);
            else bots[i].setFormationSlot(++slot);
        }
        if (leaderIdx >= 0 && bots[leaderIdx] != null) {
            bots[leaderIdx].setFormationSlot(0);
        }
    }

    /** Masowa komenda na wszystkich online botach (z lekkim staggerem). */
    public static void massChat(String cmd) {
        if (cmd == null || cmd.isBlank()) return;
        long delay = 0;
        for (int i = 0; i < count; ++i) {
            Bot b = bots[i];
            if (b == null || b.state() != Bot.State.PLAY) continue;
            final Bot bot = b;
            final String message = cmd;
            bot.scheduleChat(message, delay);
            delay += massCommandCooldown;
        }
    }

    /** Teleport / komenda strefy AFK na wszystkich online. */
    public static void goAfkZone() {
        if (afkUseCommand && afkZoneCommand != null && !afkZoneCommand.isBlank()) {
            massChat(afkZoneCommand.strip());
        } else {
            // fallback: też komenda jeśli ktoś wpisał coords-only – wyślij /tp jeśli op
            massChat(String.format(Locale.ROOT, "/tp %.1f %.1f %.1f", afkX, afkY, afkZ));
        }
    }

    public static Bot bot() {
        return bots[selected];
    }

    public static boolean queued(int i) {
        return queued[i] > 0L;
    }

    public static boolean reconnectPending(int i) {
        return reconnectAt[i] > 0L;
    }

    public static boolean busy(int i) {
        return queued(i) || bots[i] != null && bots[i].active() || reconnectPending(i);
    }

    public static boolean anyBusy() {
        for (int i = 0; i < MAX_BOTS; ++i) {
            if (busy(i)) return true;
        }
        return false;
    }

    public static int online() {
        int n = 0;
        for (int i = 0; i < count; ++i) {
            if (bots[i] != null && bots[i].state() == Bot.State.PLAY) ++n;
        }
        return n;
    }

    public static int connecting() {
        int n = 0;
        for (int i = 0; i < count; ++i) {
            if (queued(i) || reconnectPending(i)) { ++n; continue; }
            if (bots[i] != null && bots[i].active() && bots[i].state() != Bot.State.PLAY) ++n;
        }
        return n;
    }

    public static boolean blocked() {
        return count > 1 && address.toLowerCase(Locale.ROOT).contains("mimi");
    }

    public static String problem() {
        if (address.isBlank()) return "Wpisz adres serwera";
        if (blocked()) return "Na ten serwer tylko 1 bot";
        for (int i = 0; i < count; ++i) {
            if (busy(i)) continue;
            String n = nicks[i] == null ? "" : nicks[i];
            String who = count > 1 ? "Bot " + (i + 1) + ": " : "";
            if (n.length() < 3 || n.length() > 16) return who + "nick musi mieć 3-16 znaków";
            for (int j = 0; j < count; ++j) {
                if (j != i && n.equalsIgnoreCase(nicks[j])) return who + "nick się powtarza";
            }
        }
        return null;
    }

    public static boolean canLaunch() {
        if (problem() != null) return false;
        for (int i = 0; i < count; ++i) {
            if (!busy(i)) return true;
        }
        return false;
    }

    public static boolean hasIdle() {
        for (int i = 0; i < count; ++i) {
            if (!busy(i)) return true;
        }
        return false;
    }

    public static void launch() {
        if (!canLaunch()) return;
        long at = System.currentTimeMillis();
        for (int i = 0; i < count; ++i) {
            if (busy(i)) continue;
            resetReconnect(i);
            long jitter = joinJitter > 0 ? ThreadLocalRandom.current().nextLong(joinJitter + 1) : 0L;
            queued[i] = at + jitter;
            at += stagger;
        }
        save();
    }

    public static void disconnectAll() {
        for (int i = 0; i < MAX_BOTS; ++i) {
            queued[i] = 0L;
            reconnectAt[i] = 0L;
            reconnectTries[i] = 0;
            if (bots[i] != null && bots[i].active()) bots[i].disconnect();
        }
    }

    public static void setCount(int n) {
        n = (int) Math.clamp((long) n, 1, MAX_BOTS);
        for (int i = n; i < MAX_BOTS; ++i) {
            queued[i] = 0L;
            reconnectAt[i] = 0L;
            if (bots[i] != null && bots[i].active()) bots[i].disconnect();
        }
        count = n;
        if (selected >= n) selected = n - 1;
        fillNicks();
    }

    private static void fillNicks() {
        String first = nicks[0] == null ? "" : nicks[0];
        String base = first.replaceAll("\\d+$", "");
        if (base.length() < 2) base = "Bot";
        for (int i = 1; i < count; ++i) {
            if (nicks[i] != null && !nicks[i].isEmpty()) continue;
            String num = String.valueOf(i + 1);
            nicks[i] = base.substring(0, Math.min(base.length(), 16 - num.length())) + num;
        }
        if (nicks[0] == null) nicks[0] = "";
    }

    private static void load() {
        try {
            if (!Files.exists(CONFIG, new LinkOption[0])) return;
            List<String> lines = Files.readAllLines(CONFIG, StandardCharsets.UTF_8);
            int nick = 0, profileIdx = -1, profileNick = 0;
            proxyPool.clear();
            for (String line : lines) {
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();
                try {
                    switch (key) {
                        case "address" -> address = value;
                        case "password" -> password = value;
                        case "autoAuth" -> autoAuth = value.equalsIgnoreCase("true");
                        case "stagger" -> stagger = Math.max(200L, Long.parseLong(value));
                        case "joinJitter" -> joinJitter = Math.max(0L, Long.parseLong(value));
                        case "formationMode" -> formationMode = Math.clamp(Integer.parseInt(value), 0, 3);
                        case "formationSpacing" -> formationSpacing = Math.max(0.5, Double.parseDouble(value));
                        case "formationLeader" -> formationLeader = value;
                        case "autoFollow" -> autoFollow = bool(value);
                        case "followNick" -> followNick = value;
                        case "autoReconnect" -> autoReconnect = bool(value);
                        case "reconnectDelay" -> reconnectDelay = Math.max(1000L, Long.parseLong(value));
                        case "maxReconnectTries" -> maxReconnectTries = Math.max(1, Integer.parseInt(value));
                        case "botFps" -> botFps = Math.clamp(Integer.parseInt(value), 5, 60);
                        case "antiAfk" -> antiAfk = bool(value);
                        case "autoAfk" -> autoAfk = bool(value);
                        case "afkDelayMs" -> afkDelayMs = Math.max(5000L, Long.parseLong(value));
                        case "afkCommand" -> afkCommand = value;
                        case "afkZoneCommand" -> afkZoneCommand = value;
                        case "afkUseCommand" -> afkUseCommand = bool(value);
                        case "afkX" -> afkX = Double.parseDouble(value);
                        case "afkY" -> afkY = Double.parseDouble(value);
                        case "afkZ" -> afkZ = Double.parseDouble(value);
                        case "useProxy" -> useProxy = bool(value);
                        case "proxy" -> { if (!value.isBlank()) proxyPool.add(value); }
                        case "massCommand" -> massCommand = value;
                        case "massCommandCooldown" -> massCommandCooldown = Math.max(200L, Long.parseLong(value));
                        case "themeAccent" -> Theme.setAccent(Integer.parseUnsignedInt(value.replace("#","").replace("0x",""), 16));
                        case "themePanel" -> Theme.setPanel(Integer.parseUnsignedInt(value.replace("#","").replace("0x",""), 16));
                        case "count" -> count = Math.clamp(Integer.parseInt(value), 1, MAX_BOTS);
                        case "nick" -> { if (nick < MAX_BOTS) nicks[nick++] = value; }
                        case "profile" -> { profileIdx = Integer.parseInt(value); profileNick = 0; }
                        default -> {
                            if (profileIdx >= 0 && profileIdx < PROFILE_COUNT) {
                                Profile p = profiles[profileIdx];
                                if (key.equals("p_address")) p.address = value;
                                else if (key.equals("p_password")) p.password = value;
                                else if (key.equals("p_count")) p.count = Integer.parseInt(value);
                                else if (key.equals("p_name")) p.name = value;
                                else if (key.equals("p_nick") && profileNick < MAX_BOTS) p.nicks[profileNick++] = value;
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        fillNicks();
    }

    private static boolean bool(String v) {
        return v.equals("1") || v.equalsIgnoreCase("true");
    }

    public static void save() {
        ArrayList<String> lines = new ArrayList<>();
        lines.add("address=" + address);
        lines.add("password=" + password);
        lines.add("autoAuth=" + autoAuth);
        lines.add("stagger=" + stagger);
        lines.add("joinJitter=" + joinJitter);
        lines.add("formationMode=" + formationMode);
        lines.add("formationSpacing=" + formationSpacing);
        lines.add("formationLeader=" + nullSafe(formationLeader));
        lines.add("autoFollow=" + autoFollow);
        lines.add("followNick=" + nullSafe(followNick));
        lines.add("autoReconnect=" + autoReconnect);
        lines.add("reconnectDelay=" + reconnectDelay);
        lines.add("maxReconnectTries=" + maxReconnectTries);
        lines.add("botFps=" + botFps);
        lines.add("antiAfk=" + antiAfk);
        lines.add("autoAfk=" + autoAfk);
        lines.add("afkDelayMs=" + afkDelayMs);
        lines.add("afkCommand=" + nullSafe(afkCommand));
        lines.add("afkZoneCommand=" + nullSafe(afkZoneCommand));
        lines.add("afkUseCommand=" + afkUseCommand);
        lines.add("afkX=" + afkX);
        lines.add("afkY=" + afkY);
        lines.add("afkZ=" + afkZ);
        lines.add("useProxy=" + useProxy);
        lines.add("massCommand=" + nullSafe(massCommand));
        lines.add("massCommandCooldown=" + massCommandCooldown);
        lines.add("themeAccent=" + Integer.toHexString(Theme.accent()));
        lines.add("themePanel=" + Integer.toHexString(Theme.panelSolid()));
        for (String p : proxyPool) lines.add("proxy=" + p);
        lines.add("count=" + count);
        for (int i = 0; i < count; ++i) lines.add("nick=" + nullSafe(nicks[i]));
        for (int pi = 0; pi < PROFILE_COUNT; ++pi) {
            Profile p = profiles[pi];
            lines.add("profile=" + pi);
            lines.add("p_name=" + p.name);
            lines.add("p_address=" + p.address);
            lines.add("p_password=" + p.password);
            lines.add("p_count=" + p.count);
            for (int i = 0; i < p.count; ++i) lines.add("p_nick=" + nullSafe(p.nicks[i]));
        }
        try {
            Files.write(CONFIG, lines, StandardCharsets.UTF_8, new OpenOption[0]);
        } catch (Exception ignored) {}
    }

    private static String nullSafe(String s) {
        return s == null ? "" : s;
    }

    public static String botStatus(int i) {
        if (i < 0 || i >= count) return "—";
        if (queued(i)) return "W kolejce";
        if (reconnectPending(i)) return "Reconnect…";
        Bot b = bots[i];
        if (b == null) return "Offline";
        return switch (b.state()) {
            case OFFLINE -> "Offline";
            case CONNECTING -> "Łączenie…";
            case LOGIN -> "Logowanie…";
            case CONFIG -> "Konfiguracja…";
            case PLAY -> "Online";
            default -> b.state().label;
        };
    }

    static {
        bots = new Bot[MAX_BOTS];
        nicks = new String[MAX_BOTS];
        queued = new long[MAX_BOTS];
        reconnectAt = new long[MAX_BOTS];
        reconnectTries = new int[MAX_BOTS];
        count = 1;
        address = "localhost";
    }
}

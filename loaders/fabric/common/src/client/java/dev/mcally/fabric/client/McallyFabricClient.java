package dev.mcally.fabric.client;

import dev.mcally.relation.McallyConfig;
import dev.mcally.relation.Relation;
import dev.mcally.relation.RelationStore;
import dev.mcally.relation.TownySync;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class McallyFabricClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("mcally");

    /** Relations for the current server; read by the nametag mixins. */
    public static final RelationStore STORE = new RelationStore();

    private static McallyConfig config = new McallyConfig();
    private static volatile McallyConfig renderConfig = new McallyConfig();
    private static TownySync sync = new TownySync(STORE, config.commandGapMs);
    private static boolean pendingStart;
    private static boolean skipLogged;
    private static boolean manualSyncRequested;
    private static boolean showingOwnMessage;
    private static long nextSyncAt = Long.MAX_VALUE;
    private static long lastSyncAt = Long.MIN_VALUE;

    @Override
    public void onInitializeClient() {
        Path path = configPath();
        config = McallyConfig.load(path);
        renderConfig = config.copy();
        sync = newSync();

        // Cancel command replies before they reach chat; only the local sync summary is shown.
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay || showingOwnMessage) {
                return true;
            }
            String plain = message.getString();
            if (!sync.onChatLine(plain, nextPageCommand(message), now())) {
                return true;
            }
            if (config.syncLogs) {
                LOGGER.info("Towny answer: {}", plain);
            }
            return false;
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            pendingStart = true;
            skipLogged = false;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingStart = false;
            skipLogged = false;
            manualSyncRequested = false;
            nextSyncAt = Long.MAX_VALUE;
            lastSyncAt = Long.MIN_VALUE;
            sync.stop();
            if (config.syncLogs) {
                LOGGER.info("Disconnected; clearing Towny relations ({})", STORE.summary());
            }
            STORE.reset("");
        });
        ClientTickEvents.END_CLIENT_TICK.register(McallyFabricClient::tick);
        if (config.syncLogs) {
            LOGGER.info("Mcally client initialized; config {} ({})", path, config.describe());
        }
    }

    public static McallyConfig currentConfig() {
        return config.copy();
    }

    /** Read-only render snapshot; avoids copying config for every rendered entity. */
    public static boolean shows(Relation relation) {
        return renderConfig.shows(relation);
    }

    public static String labelOf(Relation relation) {
        return renderConfig.labelOf(relation);
    }

    public static int colorOf(Relation relation) {
        return renderConfig.colorOf(relation);
    }

    public static int labelHeightPx() {
        return renderConfig.labelHeightPx;
    }

    /** Applies settings from the Mod Menu screen, saves them, and reschedules the next sync. */
    public static void applyConfig(McallyConfig updated) {
        updated.sanitize();
        config = updated;
        renderConfig = updated.copy();
        manualSyncRequested = false;
        sync.stop();
        sync = newSync();
        boolean saved = McallyConfig.save(configPath(), config);
        skipLogged = false;
        if (config.autoFetch && Minecraft.getInstance().player != null) {
            nextSyncAt = now() + 1000L;
        } else {
            nextSyncAt = Long.MAX_VALUE;
            if (!config.autoFetch) {
                STORE.reset("");
            }
        }
        if (config.syncLogs) {
            LOGGER.info("Config updated via Mod Menu: {} (saved={})", config.describe(), saved);
        }
    }

    /** Milliseconds since the last finished sync, or -1 if none happened this session. */
    public static long lastSyncAgoMillis() {
        return lastSyncAt == Long.MIN_VALUE ? -1L : Math.max(0L, now() - lastSyncAt);
    }

    /** Milliseconds until the next scheduled sync, or -1 if none is scheduled. */
    public static long nextSyncInMillis() {
        if ((!config.autoFetch && !manualSyncRequested) || nextSyncAt == Long.MAX_VALUE) {
            return -1L;
        }
        return Math.max(0L, nextSyncAt - now());
    }

    public static boolean isSyncRunning() {
        return sync.isRunning();
    }

    /** Runs one Towny sync right away, even when auto-fetch is off. */
    public static void requestSyncNow() {
        manualSyncRequested = true;
        nextSyncAt = now();
    }

    private static TownySync newSync() {
        TownySync created = new TownySync(STORE, config.commandGapMs);
        created.setProgress(McallyFabricClient::show);
        return created;
    }

    private static void show(String message) {
        if (!config.syncLogs) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            showingOwnMessage = true;
            try {
                McallyClientPlatform.sendChat(client, Component.literal(message));
            } finally {
                showingOwnMessage = false;
            }
        }
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("mcally.properties");
    }

    private static void tick(Minecraft client) {
        if (client.player == null) {
            return;
        }
        long now = now();
        if (pendingStart) {
            pendingStart = false;
            nextSyncAt = now + config.fetchDelaySeconds * 1000L;
            if (config.syncLogs) {
                LOGGER.info("Joined world as {}; first Towny sync in {}s (autoFetch={})",
                        client.player.getScoreboardName(), config.fetchDelaySeconds, config.autoFetch);
            }
        }
        if ((config.autoFetch || manualSyncRequested) && now >= nextSyncAt && !sync.isRunning()) {
            boolean manual = manualSyncRequested;
            manualSyncRequested = false;
            if (!isTownyServer(client)) {
                // Login and lobby servers do not expose Towny commands; send nothing and re-check in case a proxy moves us to a Towny server.
                if (!skipLogged && config.syncLogs) {
                    LOGGER.info("Server does not expose Towny commands (roots={}); skipping Towny sync",
                            McallyClientPlatform.commandRoots(client));
                }
                skipLogged = true;
                nextSyncAt = now + 5000L;
                if (manual) {
                    show("Towny not found on this server");
                }
            } else {
                skipLogged = false;
                sync.start(client.player.getScoreboardName(), now, 0);
                show(manual ? "checking Towny (manual)..." : "checking Towny...");
                nextSyncAt = config.autoFetch && config.refreshSeconds > 0
                        ? now + config.refreshSeconds * 1000L
                        : Long.MAX_VALUE;
                if (config.syncLogs) {
                    LOGGER.info("Starting Towny sync (refreshSeconds={})", config.refreshSeconds);
                }
            }
        }
        boolean wasRunning = sync.isRunning();
        String command = sync.pollCommand(now);
        if (command != null && client.player.connection != null) {
            client.player.connection.sendCommand(command);
            if (config.syncLogs) {
                LOGGER.info("Sending command: /{}", command);
            }
        }
        if (wasRunning && !sync.isRunning()) {
            lastSyncAt = now;
            int players = STORE.playerCount();
            if (config.syncLogs) {
                LOGGER.info("Towny sync finished ({} players; {})", players, STORE.summary());
            }
            show("synced (" + players + " players)");
            if (config.autoFetch && config.refreshSeconds > 0) {
                // Wait the full refresh interval after the check finishes, not after it started.
                nextSyncAt = now + config.refreshSeconds * 1000L;
            }
        }
    }

    private static boolean isTownyServer(Minecraft client) {
        return TownySync.looksLikeTownyServer(McallyClientPlatform.commandRoots(client));
    }

    private static String nextPageCommand(Component message) {
        String best = null;
        int bestPage = 0;
        Deque<Component> pending = new ArrayDeque<>();
        pending.push(message);
        while (!pending.isEmpty()) {
            Component part = pending.pop();
            if (part.getStyle().getClickEvent() instanceof ClickEvent.RunCommand run) {
                String command = run.command();
                if (command != null && !command.isBlank()) {
                    int page = trailingNumber(command);
                    if (page > bestPage) {
                        bestPage = page;
                        best = command.startsWith("/") ? command.substring(1) : command;
                    }
                }
            }
            pending.addAll(part.getSiblings());
        }
        return best;
    }

    private static int trailingNumber(String command) {
        int space = command.lastIndexOf(' ');
        if (space < 0 || space == command.length() - 1) {
            return Integer.MIN_VALUE;
        }
        try {
            return Integer.parseInt(command.substring(space + 1).trim());
        } catch (NumberFormatException e) {
            return Integer.MIN_VALUE;
        }
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }
}
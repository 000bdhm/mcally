package dev.mcally.relation;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class McallyConfig {
    private static final String STORE_COMMENT = "Mcally: Towny ally/town marker settings (refreshSeconds <= 0 disables periodic refresh)";

    public boolean autoFetch = true;
    public boolean syncLogs = false;
    public int fetchDelaySeconds = 3;
    public int refreshSeconds = 2400;
    public int commandGapMs = 2000;
    public int labelHeightPx = 10;
    public boolean showTown = true;
    public boolean showNation = true;
    public boolean showAlly = true;
    public boolean showEnemy = true;
    public String townLabel = "TOWN";
    public String nationLabel = "NATION";
    public String allyLabel = "ALLY";
    public String enemyLabel = "ENEMY";
    public int townColor = 0x55FF55;
    public int nationColor = 0x55FFFF;
    public int allyColor = 0x6688FF;
    public int enemyColor = 0xFF5555;

    public McallyConfig copy() {
        McallyConfig copy = new McallyConfig();
        copy.autoFetch = autoFetch;
        copy.syncLogs = syncLogs;
        copy.fetchDelaySeconds = fetchDelaySeconds;
        copy.refreshSeconds = refreshSeconds;
        copy.commandGapMs = commandGapMs;
        copy.labelHeightPx = labelHeightPx;
        copy.showTown = showTown;
        copy.showNation = showNation;
        copy.showAlly = showAlly;
        copy.showEnemy = showEnemy;
        copy.townLabel = townLabel;
        copy.nationLabel = nationLabel;
        copy.allyLabel = allyLabel;
        copy.enemyLabel = enemyLabel;
        copy.townColor = townColor;
        copy.nationColor = nationColor;
        copy.allyColor = allyColor;
        copy.enemyColor = enemyColor;
        return copy;
    }

    public void sanitize() {
        fetchDelaySeconds = Math.max(0, fetchDelaySeconds);
        commandGapMs = Math.max(0, commandGapMs);
        labelHeightPx = Math.max(0, Math.min(100, labelHeightPx));
        townColor &= 0xFFFFFF;
        nationColor &= 0xFFFFFF;
        allyColor &= 0xFFFFFF;
        enemyColor &= 0xFFFFFF;
    }

    public boolean shows(Relation relation) {
        if (relation == null) {
            return false;
        }
        return switch (relation) {
            case TOWN -> showTown;
            case NATION -> showNation;
            case ALLY -> showAlly;
            case ENEMY -> showEnemy;
            default -> false;
        };
    }

    public String labelOf(Relation relation) {
        if (relation == null) {
            return "";
        }
        String label = switch (relation) {
            case TOWN -> townLabel;
            case NATION -> nationLabel;
            case ALLY -> allyLabel;
            case ENEMY -> enemyLabel;
            default -> relation.label();
        };
        label = label == null ? "" : label.trim();
        return label.isEmpty() ? relation.label() : label;
    }

    public int colorOf(Relation relation) {
        if (relation == null) {
            return 0xFFFFFF;
        }
        return switch (relation) {
            case TOWN -> townColor;
            case NATION -> nationColor;
            case ALLY -> allyColor;
            case ENEMY -> enemyColor;
            default -> relation.color();
        };
    }

    public String describe() {
        return "autoFetch=" + autoFetch
                + ", syncLogs=" + syncLogs
                + ", fetchDelaySeconds=" + fetchDelaySeconds
                + ", refreshSeconds=" + refreshSeconds
                + ", commandGapMs=" + commandGapMs;
    }

    public static McallyConfig load(Path file) {
        McallyConfig config = new McallyConfig();
        Properties props = new Properties();
        boolean existed = Files.isRegularFile(file);
        if (existed) {
            try (Reader reader = Files.newBufferedReader(file)) {
                props.load(reader);
            } catch (IOException | IllegalArgumentException ignored) {
                // Keep defaults when the config cannot be read or is malformed.
                props.clear();
            }
        }
        config.autoFetch = Boolean.parseBoolean(props.getProperty("autoFetch", "true").trim());
        config.syncLogs = Boolean.parseBoolean(props.getProperty("syncLogs", "false").trim());
        config.fetchDelaySeconds = parseInt(props.getProperty("fetchDelaySeconds"), 3);
        config.refreshSeconds = parseInt(props.getProperty("refreshSeconds"), 2400);
        config.commandGapMs = parseInt(props.getProperty("commandGapMs"), 2000);
        config.labelHeightPx = parseInt(props.getProperty("labelHeightPx"), 10);
        config.showTown = Boolean.parseBoolean(props.getProperty("showTown", "true").trim());
        config.showNation = Boolean.parseBoolean(props.getProperty("showNation", "true").trim());
        config.showAlly = Boolean.parseBoolean(props.getProperty("showAlly", "true").trim());
        config.showEnemy = Boolean.parseBoolean(props.getProperty("showEnemy", "true").trim());
        config.townLabel = props.getProperty("townLabel", "TOWN");
        config.nationLabel = props.getProperty("nationLabel", "NATION");
        config.allyLabel = props.getProperty("allyLabel", "ALLY");
        config.enemyLabel = props.getProperty("enemyLabel", "ENEMY");
        config.townColor = parseColor(props.getProperty("townColor"), 0x55FF55);
        config.nationColor = parseColor(props.getProperty("nationColor"), 0x55FFFF);
        config.allyColor = parseColor(props.getProperty("allyColor"), 0x6688FF);
        config.enemyColor = parseColor(props.getProperty("enemyColor"), 0xFF5555);
        config.sanitize();
        if (!existed) {
            save(file, config);
        }
        return config;
    }

    public static boolean save(Path file, McallyConfig config) {
        Properties props = new Properties();
        props.setProperty("autoFetch", Boolean.toString(config.autoFetch));
        props.setProperty("syncLogs", Boolean.toString(config.syncLogs));
        props.setProperty("fetchDelaySeconds", Integer.toString(config.fetchDelaySeconds));
        props.setProperty("refreshSeconds", Integer.toString(config.refreshSeconds));
        props.setProperty("commandGapMs", Integer.toString(config.commandGapMs));
        props.setProperty("labelHeightPx", Integer.toString(config.labelHeightPx));
        props.setProperty("showTown", Boolean.toString(config.showTown));
        props.setProperty("showNation", Boolean.toString(config.showNation));
        props.setProperty("showAlly", Boolean.toString(config.showAlly));
        props.setProperty("showEnemy", Boolean.toString(config.showEnemy));
        props.setProperty("townLabel", config.townLabel == null ? "" : config.townLabel);
        props.setProperty("nationLabel", config.nationLabel == null ? "" : config.nationLabel);
        props.setProperty("allyLabel", config.allyLabel == null ? "" : config.allyLabel);
        props.setProperty("enemyLabel", config.enemyLabel == null ? "" : config.enemyLabel);
        props.setProperty("townColor", toHex(config.townColor));
        props.setProperty("nationColor", toHex(config.nationColor));
        props.setProperty("allyColor", toHex(config.allyColor));
        props.setProperty("enemyColor", toHex(config.enemyColor));
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(file)) {
                props.store(writer, STORE_COMMENT);
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static int parseColor(String value, int fallback) {
        String hex = value == null ? "" : value.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() != 6) {
            return fallback;
        }
        try {
            return Integer.parseInt(hex, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String toHex(int color) {
        return String.format("%06X", color & 0xFFFFFF);
    }
}

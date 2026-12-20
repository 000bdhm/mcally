package dev.mcally.relation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class McallyConfigTest {
    @TempDir
    Path dir;

    @Test
    void writesDefaultsWhenMissing() throws Exception {
        Path file = dir.resolve("config/mcally.properties");
        McallyConfig config = McallyConfig.load(file);

        assertTrue(Files.isRegularFile(file));
        assertTrue(config.autoFetch);
        assertFalse(config.syncLogs);
        assertEquals(3, config.fetchDelaySeconds);
        assertEquals(2400, config.refreshSeconds);
        assertEquals(2000, config.commandGapMs);
        assertEquals(10, config.labelHeightPx);
        assertTrue(config.showTown);
        assertTrue(config.showNation);
        assertTrue(config.showAlly);
        assertTrue(config.showEnemy);
        assertEquals("TOWN", config.labelOf(Relation.TOWN));
        assertEquals("NATION", config.labelOf(Relation.NATION));
        assertEquals("ALLY", config.labelOf(Relation.ALLY));
        assertEquals("ENEMY", config.labelOf(Relation.ENEMY));
        assertEquals(0x55FF55, config.townColor);
        assertEquals(0x55FFFF, config.nationColor);
        assertEquals(0x6688FF, config.allyColor);
        assertEquals(0xFF5555, config.enemyColor);
        assertEquals(config.fetchDelaySeconds, McallyConfig.load(file).fetchDelaySeconds);
    }

    @Test
    void markerSettingsRoundTripAndSanitize() throws Exception {
        Path file = dir.resolve("markers.properties");
        Files.writeString(file, "showTown=false\nshowEnemy=false\nshowAlly=false\nnationLabel=MÜTTEFİK\n"
                + "allyLabel=\nallyColor=#12AB34\nenemyColor=zzzzzz\nlabelHeightPx=999\n");
        McallyConfig config = McallyConfig.load(file);

        assertFalse(config.showTown);
        assertTrue(config.showNation);
        assertFalse(config.showAlly);
        assertFalse(config.showEnemy);
        assertEquals("MÜTTEFİK", config.nationLabel);
        assertEquals("ALLY", config.labelOf(Relation.ALLY));
        assertEquals(0x12AB34, config.allyColor);
        assertEquals(0xFF5555, config.enemyColor);
        assertEquals(100, config.labelHeightPx);
        assertTrue(config.shows(Relation.NATION));
        assertFalse(config.shows(Relation.ALLY));
        assertFalse(config.shows(Relation.SELF));
        assertEquals("MÜTTEFİK", config.labelOf(Relation.NATION));
        assertEquals(0x12AB34, config.colorOf(Relation.ALLY));

        config.showAlly = true;
        config.allyLabel = "Friend";
        config.townColor = 0x010203;
        assertTrue(McallyConfig.save(file, config));
        McallyConfig loaded = McallyConfig.load(file);
        assertTrue(loaded.showAlly);
        assertEquals("Friend", loaded.allyLabel);
        assertEquals(0x010203, loaded.townColor);
    }

    @Test
    void readsCustomValuesAndFallsBackOnGarbage() throws Exception {
        Path file = dir.resolve("mcally.properties");
        Files.writeString(file, "autoFetch=false\nsyncLogs=true\nfetchDelaySeconds=abc\nrefreshSeconds=15\ncommandGapMs=250\n");
        McallyConfig config = McallyConfig.load(file);

        assertFalse(config.autoFetch);
        assertTrue(config.syncLogs);
        assertEquals(3, config.fetchDelaySeconds);
        assertEquals(15, config.refreshSeconds);
        assertEquals(250, config.commandGapMs);
    }

    @Test
    void saveRoundTripsAndCopyIsIndependent() throws Exception {
        Path file = dir.resolve("nested/mcally.properties");
        McallyConfig config = new McallyConfig();
        config.autoFetch = false;
        config.syncLogs = true;
        config.fetchDelaySeconds = 7;
        config.refreshSeconds = 0;
        config.commandGapMs = 150;
        assertTrue(McallyConfig.save(file, config));

        McallyConfig loaded = McallyConfig.load(file);
        assertFalse(loaded.autoFetch);
        assertTrue(loaded.syncLogs);
        assertEquals(7, loaded.fetchDelaySeconds);
        assertEquals(0, loaded.refreshSeconds);
        assertEquals(150, loaded.commandGapMs);
        assertEquals("autoFetch=false, syncLogs=true, fetchDelaySeconds=7, refreshSeconds=0, commandGapMs=150", loaded.describe());

        McallyConfig copy = loaded.copy();
        copy.autoFetch = true;
        copy.syncLogs = false;
        copy.commandGapMs = 999;
        assertFalse(loaded.autoFetch);
        assertTrue(loaded.syncLogs);
        assertEquals(150, loaded.commandGapMs);
        assertFalse(McallyConfig.load(file).autoFetch);
    }

    @Test
    void sanitizeClampsNegativeTimingValues() {
        McallyConfig config = new McallyConfig();
        config.fetchDelaySeconds = -5;
        config.refreshSeconds = -1;
        config.commandGapMs = -10;
        config.sanitize();

        assertEquals(0, config.fetchDelaySeconds);
        assertEquals(-1, config.refreshSeconds);
        assertEquals(0, config.commandGapMs);
    }

    @Test
    void saveReportsFailureForUnwritableTarget() throws Exception {
        Path directory = dir.resolve("not-a-file");
        Files.createDirectory(directory);
        assertFalse(McallyConfig.save(directory, new McallyConfig()));
    }

    @Test
    void malformedUnicodeFallsBackToDefaults() throws Exception {
        Path file = dir.resolve("malformed.properties");
        Files.writeString(file, "syncLogs=true\nautoFetch=false\ntownLabel=\\uZZZZ\n");
        McallyConfig config = McallyConfig.load(file);

        assertTrue(config.autoFetch);
        assertFalse(config.syncLogs);
        assertEquals("TOWN", config.townLabel);
    }
}

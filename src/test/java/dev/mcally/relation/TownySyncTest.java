package dev.mcally.relation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class TownySyncTest {
    private static final class Harness {
        final RelationStore store = new RelationStore();
        final TownySync sync = new TownySync(store, 100);
        final List<String> progress = new ArrayList<>();
        long now = 10_000;

        Harness() {
            sync.setProgress(progress::add);
            sync.start("Me", now, 0);
        }

        String nextCommand() {
            for (int i = 0; i < 400; i++) {
                String command = sync.pollCommand(now);
                if (command != null) {
                    return command;
                }
                now += 50;
            }
            return fail("no command was scheduled");
        }

        void reply(String line) {
            now += 5;
            sync.onChatLine(line, now);
        }

        void chat(String line) {
            now += 5;
            sync.onChatLine(line, now);
        }

        boolean replyPage(String line, String nextPageCommand) {
            now += 5;
            return sync.onChatLine(line, nextPageCommand, now);
        }
    }

    @Test
    void mapsTownNationAlliesAndEnemiesFromTownyChat() {
        Harness h = new Harness();

        assertEquals("town online", h.nextCommand());
        h.reply("§2Online in Town [2]: §aAlice§7, §aBob§7");
        assertEquals("town reslist", h.nextCommand());
        h.reply("§2Residents [3]: §aAlice§7, §aBob§7, §aCarol");
        assertEquals("nation online", h.nextCommand());
        h.reply("§2Online in Nation [1]: §aDave");
        assertEquals("nation allylist", h.nextCommand());
        h.reply("§2Allies [1]: §aRedland");
        assertEquals("nation enemylist", h.nextCommand());
        h.reply("§cEnemies [1]: §aDark");
        // Towny sends the "Enemied by" list right after "Enemies"; the query stays active briefly for it.
        h.chat("§cEnemied by [1]: §aFoes");
        assertEquals("town allylist", h.nextCommand());
        h.reply("§2Allies [1]: §aBlueTown");
        assertEquals("town enemylist", h.nextCommand());
        h.reply("§cEnemies [1]: §aRedTown");
        // Online lookups for the listed nations and towns run after the fixed status commands.
        assertEquals("nation online Redland", h.nextCommand());
        h.reply("§2Online in Nation [2]: §aEve, §aFrank");
        assertEquals("nation online Dark", h.nextCommand());
        h.reply("§2Online in Nation [1]: §aGrim");
        assertEquals("nation online Foes", h.nextCommand());
        h.reply("§2Online in Nation [1]: §aVex");
        assertEquals("town online BlueTown", h.nextCommand());
        h.reply("§2Online in Town [1]: §aIvy");
        assertEquals("town online RedTown", h.nextCommand());
        h.reply("§2Online in Town [1]: §aKate");

        assertEquals(Relation.SELF, h.store.relationOf("Me"));
        assertEquals(Relation.TOWN, h.store.relationOf("Alice"));
        assertEquals(Relation.TOWN, h.store.relationOf("carol"));
        assertEquals(Relation.NATION, h.store.relationOf("Dave"));
        assertEquals(Relation.ALLY, h.store.relationOf("Eve"));
        assertEquals(Relation.ALLY, h.store.relationOf("Frank"));
        assertEquals(Relation.ALLY, h.store.relationOf("Ivy"));
        assertEquals(Relation.ENEMY, h.store.relationOf("Grim"));
        assertEquals(Relation.ENEMY, h.store.relationOf("Vex"));
        assertEquals(Relation.ENEMY, h.store.relationOf("Kate"));
        assertEquals(Relation.NEUTRAL, h.store.relationOf("Stranger"));
    }

    @Test
    void townAllyAndEnemyListsQueryTownOnline() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        replyEmptyTownOnline(h);
        assertEquals("town reslist", h.nextCommand());
        h.reply("§2Residents [1]: §aAlice");
        assertEquals("nation online", h.nextCommand());
        replyEmptyNationOnline(h);
        assertEquals("nation allylist", h.nextCommand());
        // "You are not in a nation" is not a list line, so the query times out after 2s.
        h.now += 2_100;
        assertEquals("nation enemylist", h.nextCommand());
        h.now += 2_100;
        assertEquals("town allylist", h.nextCommand());
        h.reply("§2Allies [2]: §aBlueTown, §aGreenTown");
        assertEquals("town enemylist", h.nextCommand());
        h.reply("§cEnemies [1]: §aRedTown");
        assertEquals("town online BlueTown", h.nextCommand());
        h.reply("§2Online in Town [1]: §a~Ivy");
        assertEquals("town online GreenTown", h.nextCommand());
        h.reply("§2Online in Town [1]: §a*Jack");
        assertEquals("town online RedTown", h.nextCommand());
        h.reply("§2Online in Town [1]: §aKate");

        assertEquals(Relation.ALLY, h.store.relationOf("Ivy"));
        assertEquals(Relation.ALLY, h.store.relationOf("Jack"));
        assertEquals(Relation.ENEMY, h.store.relationOf("Kate"));
    }

    @Test
    void emptyOnlineAnswersFinishWithoutWaitingForTimeout() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("0 Residents Online in Town: Testville");
        long afterAnswer = h.now + 300;
        assertEquals("town reslist", h.sync.pollCommand(afterAnswer));
    }

    @Test
    void titleLineIsConsumedWhileWaitingForTheList() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        assertTrue(h.replyPage("§2.oOo.___.[ Hititler Sakinler ].___.oOo.", null));
        assertEquals(Relation.NEUTRAL, h.store.relationOf("Zed"));
        // The query is still active, so the real answer is picked up.
        h.reply("§2Online in Town [1]: §aAlice");
        assertEquals(Relation.TOWN, h.store.relationOf("Alice"));
        assertEquals("town reslist", h.nextCommand());
    }

    @Test
    void handlesLocalizedTownyOutputAndUnsupportedNationCommands() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        // Turkish "Online in Town [3]: ..."
        assertTrue(h.replyPage("Kasabada Çevrimiçi [3]: hasansabbah, turkishcamperr, _bdhm", null));
        assertEquals("town reslist", h.nextCommand());
        assertTrue(h.replyPage(".oOo.______________.[ Hititler Sakinler ].______________.oOo.", null));
        assertTrue(h.replyPage("Sakinler [4]: Rinsu8e, hasansabbah, turkishcamperr, _bdhm", null));

        // Nation commands are disabled on this server and answer in Turkish; each must fail fast and stay hidden.
        assertEquals("nation online", h.nextCommand());
        long before = h.now;
        assertTrue(h.replyPage("Böyle bir komut yok.", null));
        assertEquals("nation allylist", h.nextCommand());
        assertTrue(h.now - before < 1000);
        assertTrue(h.replyPage("Böyle bir komut yok.", null));
        assertEquals("nation enemylist", h.nextCommand());
        assertTrue(h.replyPage("Böyle bir komut yok.", null));

        assertEquals("town allylist", h.nextCommand());
        assertTrue(h.replyPage(".oOo._____________.[ Hititler Müttefikler ]._____________.oOo.", null));
        assertTrue(h.replyPage("Müttefikler [2]: DRAKEN, Klikya", null));
        assertEquals("town enemylist", h.nextCommand());
        assertTrue(h.replyPage("? Kasaba Hata: Listelenecek düşman kasaba yok.", null));

        // Allied town online query is unsupported; the error hides and falls back to reslist.
        assertEquals("town online DRAKEN", h.nextCommand());
        assertTrue(h.replyPage("Böyle bir komut yok.", null));
        assertEquals("town reslist DRAKEN", h.nextCommand());
        assertTrue(h.replyPage("Sakinler [1]: Eve", null));
        assertEquals("town online Klikya", h.nextCommand());
        assertTrue(h.replyPage("Kasabada Çevrimiçi [1]: Frank", null));

        assertEquals(Relation.TOWN, h.store.relationOf("hasansabbah"));
        assertEquals(Relation.TOWN, h.store.relationOf("Rinsu8e"));
        assertEquals(Relation.ALLY, h.store.relationOf("Eve"));
        assertEquals(Relation.ALLY, h.store.relationOf("Frank"));
        assertEquals("town=4, nation=0, ally=2, enemy=0", h.store.summary());
    }

    @Test
    void localizedPageFooterWithClickCommandContinues() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("0 Sakinler Kasabada Çevrimiçi: Hititler");
        assertEquals("town reslist", h.nextCommand());
        h.reply("Sakinler [1]: Alice");
        assertTrue(h.replyPage("<<<   Sayfa 1 / 2   >>>", "/town reslist 2"));
        assertEquals("town reslist 2", h.nextCommand());
        h.reply("Sakinler [1]: Bob");
        assertTrue(h.replyPage("<<<   Sayfa 2 / 2   >>>", null));
        assertEquals("nation online", h.nextCommand());
        assertEquals(Relation.TOWN, h.store.relationOf("Bob"));
    }

    @Test
    void skipsUnansweredQueryAfterTimeout() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.now += 2_100;
        assertNull(h.sync.pollCommand(h.now));
        assertEquals("town reslist", h.sync.pollCommand(h.now + 100));
    }

    @Test
    void stopEndsTheQueue() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.sync.stop();
        assertFalse(h.sync.isRunning());
        h.now += 5_000;
        assertNull(h.sync.pollCommand(h.now));
        h.chat("§2Online in Town [1]: §aAlice");
        assertEquals(Relation.NEUTRAL, h.store.relationOf("Alice"));
    }

    @Test
    void reportsRunningStateAndConsumedLines() {
        Harness h = new Harness();
        assertTrue(h.sync.isRunning());
        assertFalse(h.sync.onChatLine("§2Online in Town [1]: §aAlice", h.now += 5));

        assertEquals("town online", h.nextCommand());
        assertTrue(h.sync.onChatLine("§2Kasabada Çevrimiçi [1]: §aAlice", h.now += 5));
        assertEquals(Relation.TOWN, h.store.relationOf("Alice"));

        // Let the remaining queries time out without replies; the queue must finish and stop itself.
        for (int i = 0; i < 200 && h.sync.isRunning(); i++) {
            if (h.sync.pollCommand(h.now) != null) {
                h.now += 2_100;
            } else {
                h.now += 50;
            }
        }
        assertFalse(h.sync.isRunning());
        assertEquals("town=1, nation=0, ally=0, enemy=0", h.store.summary());
    }

    @Test
    void errorRepliesHideFastAndFallBackToReslist() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        replyEmptyTownOnline(h);
        assertEquals("town reslist", h.nextCommand());
        h.reply("§2Residents [1]: §aAlice");
        assertEquals("nation online", h.nextCommand());
        replyEmptyNationOnline(h);
        assertEquals("nation allylist", h.nextCommand());
        long beforeError = h.now;
        assertTrue(h.replyPage("§c[Towny] You are not in a nation.", null));
        assertEquals("nation enemylist", h.nextCommand());
        assertTrue(h.now - beforeError < 1000, "error should not wait for the 2s timeout");
        h.reply("[Towny] You are not in a nation.");
        assertEquals("town allylist", h.nextCommand());
        h.reply("§2Allies [1]: §aBlueTown");
        assertEquals("town enemylist", h.nextCommand());
        h.reply("§cEnemies [0]: ");

        // The per-town online lookup is unsupported on this server; its click-free error falls back to reslist.
        assertEquals("town online BlueTown", h.nextCommand());
        assertTrue(h.replyPage("Unknown or incomplete command, see below for error", null));
        assertTrue(h.replyPage("<--[HERE]", null), "the error marker line must be hidden as well");
        assertEquals("town reslist BlueTown", h.nextCommand());
        h.reply("§2Residents [2]: §aIvy, §aJack");

        assertEquals(Relation.ALLY, h.store.relationOf("Ivy"));
        assertEquals(Relation.ALLY, h.store.relationOf("Jack"));
        assertEquals("town=1, nation=0, ally=2, enemy=0", h.store.summary());
    }

    @Test
    void reportsOneProgressLinePerTopLevelQuery() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("Online in Town [2]: Alice, Bob");
        assertEquals("town reslist", h.nextCommand());
        h.reply("Residents [1]: Alice");
        assertEquals("nation online", h.nextCommand());
        h.reply("Böyle bir komut yok.");
        assertEquals("nation allylist", h.nextCommand());
        h.reply("Müttefikler [1]: Klikya");
        assertEquals("nation enemylist", h.nextCommand());

        assertEquals(List.of(
                "checked town online: 2 online",
                "checked town residents: 1",
                "checked nation online: unavailable",
                "checked nation allies: 1"), h.progress);
    }

    @Test
    void aggregatesProgressOnceAcrossPaginatedReplies() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("Online in Town [1]: Alice");
        assertTrue(h.replyPage("Page 1 of 2", null));
        assertEquals("town online 2", h.nextCommand());
        h.reply("Online in Town [1]: Bob");
        assertTrue(h.replyPage("Page 2 of 2", null));
        assertEquals("town reslist", h.nextCommand());

        assertEquals(List.of("checked town online: 2 online"), h.progress);
    }

    @Test
    void aggregatesProgressAcrossEnemyAndEnemiedByLines() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        replyEmptyTownOnline(h);
        assertEquals("town reslist", h.nextCommand());
        h.reply("Residents [1]: Alice");
        assertEquals("nation online", h.nextCommand());
        h.reply("Online in Nation [0]: ");
        assertEquals("nation allylist", h.nextCommand());
        h.reply("Allies [1]: Redland");
        assertEquals("nation enemylist", h.nextCommand());
        h.reply("Enemies [1]: Dark");
        h.reply("Enemied by [1]: Foes");
        assertEquals("town allylist", h.nextCommand());

        assertEquals(List.of(
                "checked town online: 0 online",
                "checked town residents: 1",
                "checked nation online: 0 online",
                "checked nation allies: 1",
                "checked nation enemies: 2"), h.progress);
    }

    @Test
    void unrelatedSystemLineDoesNotFailActiveQuery() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.chat("[Server] Alice joined the game");
        h.now += 50;
        assertTrue(h.replyPage("Online in Town [1]: Alice", null));
        assertEquals("town reslist", h.nextCommand());

        assertEquals(Relation.TOWN, h.store.relationOf("Alice"));
        assertEquals(List.of("checked town online: 1 online"), h.progress);
    }

    @Test
    void ignoresOversizedPageNumbers() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("Online in Town [1]: Alice");
        assertTrue(h.replyPage("Page 999999999999999999999 of 2", null));
        assertEquals("town reslist", h.nextCommand());
        assertEquals(Relation.TOWN, h.store.relationOf("Alice"));

        h.reply("Residents [1]: Alice");
        assertTrue(h.replyPage("<<< 1 / 999999999999999999999 >>>", null));
        assertEquals("nation online", h.nextCommand());
    }

    @Test
    void capsFollowedPagesAtMaxPages() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        replyEmptyTownOnline(h);
        assertEquals("town reslist", h.nextCommand());
        h.reply("Residents [1]: Alice");

        int sentPages = 1;
        String next = null;
        for (int page = 2; page <= 25; page++) {
            assertTrue(h.replyPage("Page 1 of 25", "/town reslist " + page));
            next = h.nextCommand();
            if (!next.equals("town reslist " + page)) {
                break;
            }
            sentPages++;
            h.reply("Residents [1]: Alice");
        }

        assertEquals(20, sentPages);
        assertEquals("nation online", next);
    }

    @Test
    void followsPaginationFootersUntilTheLastPage() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("§2Online in Town [1]: §aAlice");
        assertEquals("town reslist", h.nextCommand());
        h.reply("§2Residents [2]: §aAlice, §aBob");
        // No click command supplied: the next page is derived from the base command.
        assertTrue(h.replyPage("§7   §bPage 1 of 2   §7", null));
        assertEquals("town reslist 2", h.nextCommand());
        h.reply("§2Residents [1]: §aCarol");
        assertTrue(h.replyPage("§7   §bPage 2 of 2   §7", "town reslist 3"));
        assertEquals("nation online", h.nextCommand());

        assertEquals(Relation.TOWN, h.store.relationOf("Alice"));
        assertEquals(Relation.TOWN, h.store.relationOf("Bob"));
        assertEquals(Relation.TOWN, h.store.relationOf("Carol"));
    }

    @Test
    void pageFooterPointingToTheSameCommandFinishesTheQuery() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("0 Residents Online in Town: Testville");
        assertEquals("town reslist", h.nextCommand());
        h.reply("§2Residents [1]: §aAlice");
        assertTrue(h.replyPage("Page 1 of 5", "town reslist"));
        assertEquals("nation online", h.nextCommand());
    }

    @Test
    void prefixedTownyAnswerStillParses() {
        Harness h = new Harness();
        assertEquals("town online", h.nextCommand());
        h.reply("0 Residents Online in Town: Testville");
        assertEquals("town reslist", h.nextCommand());
        assertTrue(h.replyPage("[Towny] Residents [2]: Alice, Bob", null));
        assertEquals(Relation.TOWN, h.store.relationOf("Bob"));
        assertEquals("town=2, nation=0, ally=0, enemy=0", h.store.summary());
    }

    @Test
    void detectsTownyServersByRootCommands() {
        assertTrue(TownySync.looksLikeTownyServer(java.util.List.of("towny", "town", "nation", "plot", "spawn")));
        assertTrue(TownySync.looksLikeTownyServer(java.util.List.of("town")));
        assertTrue(TownySync.looksLikeTownyServer(java.util.List.of("towny")));
        assertFalse(TownySync.looksLikeTownyServer(java.util.List.of("spawn", "lobby", "login", "help")));
        assertFalse(TownySync.looksLikeTownyServer(java.util.List.of("nation")));
        assertFalse(TownySync.looksLikeTownyServer(java.util.List.of()));
        assertFalse(TownySync.looksLikeTownyServer(null));
    }

    @Test
    void stripsFormattingCodes() {
        assertEquals("Online in Town [1]: Alice", TownySync.stripFormatting("§2Online in Town [1]§7: §aAlice"));
        assertEquals("x", TownySync.stripFormatting("&ax&r"));
        assertEquals("Alice", TownySync.stripFormatting("§x§f§f§5§5§5§5Alice"));
        assertEquals("Alice", TownySync.stripFormatting("&x&F&F&5&5&5&5Alice"));
        assertNotNull(TownySync.stripFormatting(""));
    }

    private static void replyEmptyTownOnline(Harness h) {
        h.reply("0 Residents Online in Town: Testville");
    }

    private static void replyEmptyNationOnline(Harness h) {
        h.reply("§2Online in Nation [0]: ");
    }
}

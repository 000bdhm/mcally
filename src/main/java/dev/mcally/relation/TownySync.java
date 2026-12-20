package dev.mcally.relation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Drives the Towny status commands and turns their chat output into relations.
 * Pure Java: the loader forwards incoming chat lines and sends returned commands.
 * Replies of running commands are consumed so the loader can hide them; page
 * footers continue to the next page and failed/missing commands move on or try
 * a fallback right away instead of waiting for the timeout.
 *
 * The parser is label-agnostic: the active query decides what a "<label> [N]: items" line
 * means, and any unrecognized reply (errors in any language) fails the query and is hidden.
 */
public final class TownySync {
    private enum Kind {
        TOWN_ONLINE("town online", null),
        TOWN_RESLIST("town reslist", null),
        NATION_ONLINE("nation online", null),
        NATION_ALLY_LIST("nation allylist", null),
        NATION_ENEMY_LIST("nation enemylist", null),
        TOWN_ALLY_LIST("town allylist", null),
        TOWN_ENEMY_LIST("town enemylist", null),
        ALLY_NATION_ONLINE("nation online ", null),
        ENEMY_NATION_ONLINE("nation online ", null),
        ALLY_TOWN_ONLINE("town online ", "town reslist "),
        ENEMY_TOWN_ONLINE("town online ", "town reslist ");

        private final String command;
        private final String fallbackPrefix;

        Kind(String command, String fallbackPrefix) {
            this.command = command;
            this.fallbackPrefix = fallbackPrefix;
        }
    }

    private static final class Query {
        final Kind kind;
        String command;
        final String fallback;
        final String baseCommand;
        int page = 1;
        String nextPageCommand;
        int nextPageNumber;
        int pagesSent;
        long suspectErrorAt = -1;
        int totalCount;
        boolean reported;
        final Set<String> visitedPages = new HashSet<>();

        Query(Kind kind, String command, String fallback) {
            this.kind = kind;
            this.command = command;
            this.fallback = fallback;
            this.baseCommand = command;
        }
    }

    private static final long RESPONSE_TIMEOUT_MS = 2000;
    private static final long REPLY_QUIET_MS = 250;
    // Unrecognized lines may be unrelated system chat; wait briefly for the real answer before failing fast.
    private static final long ERROR_GRACE_MS = 300;
    private static final long ERROR_SUPPRESS_MS = 1000;
    private static final int MAX_PAGES = 20;
    private static final Pattern LIST_LINE = Pattern.compile("^(.+?)\\s*\\[\\d+\\]\\s*:\\s*(.*)$");
    private static final Pattern PAGE_LINE = Pattern.compile("(?i)\\bPage\\s+(\\d+)\\s+of\\s+(\\d+)\\b");
    // Localized Towny footers keep the <<< ... >>> buttons; accept any language's "current / total" text.
    private static final Pattern CLICKABLE_PAGE_LINE = Pattern.compile("(?i)<<<.*?(\\d+)\\s*(?:of|von|sur|de|iz|z|/)\\s*(\\d+).*?>>>");
    private static final Pattern HEX_FORMATTING = Pattern.compile("(?i)[§&]x(?:[§&][0-9a-f]){6}");
    private static final Pattern FORMATTING = Pattern.compile("(?i)[§&][0-9a-fk-or]");
    private static final Pattern TOWNY_PREFIX = Pattern.compile("(?i)^\\[towny\\]\\s*");
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern EMPTY_ONLINE_LINE = Pattern.compile("^0\\b.*:.*");
    private static final String[] ERROR_CONTINUATIONS = {
            "unknown or incomplete command", "böyle bir komut yok", "such command"
    };

    private final RelationStore store;
    private final long gapMs;
    private final Deque<Query> queue = new ArrayDeque<>();
    private final Set<String> enqueued = new HashSet<>();
    private Consumer<String> progress = message -> {};
    private Query active;
    private long activeSentAt;
    private long activeAnsweredAt;
    private long readyAt;
    private long suppressErrorsUntil;
    private boolean running;

    private record ListLine(String label, List<String> items) {}

    public TownySync(RelationStore store, long gapMs) {
        this.store = store;
        this.gapMs = Math.max(0, gapMs);
    }

    public void start(String selfName, long nowMs, long delayMs) {
        stop();
        store.reset(selfName);
        for (Kind kind : new Kind[] {
                Kind.TOWN_ONLINE, Kind.TOWN_RESLIST, Kind.NATION_ONLINE,
                Kind.NATION_ALLY_LIST, Kind.NATION_ENEMY_LIST, Kind.TOWN_ALLY_LIST, Kind.TOWN_ENEMY_LIST
        }) {
            queue.add(new Query(kind, kind.command, null));
        }
        readyAt = nowMs + Math.max(0, delayMs);
        running = true;
    }

    public void stop() {
        running = false;
        queue.clear();
        enqueued.clear();
        active = null;
        activeSentAt = 0;
        activeAnsweredAt = 0;
        readyAt = 0;
        suppressErrorsUntil = 0;
    }

    public boolean isRunning() {
        return running;
    }

    /** Receives one short status line per finished top-level query (never for per-town lookups). */
    public void setProgress(Consumer<String> progress) {
        this.progress = progress == null ? message -> {} : progress;
    }

    /**
     * @return the next chat command to send (including follow-up pages and fallbacks),
     *         or null while waiting for a reply, the gap, or the initial delay.
     */
    public String pollCommand(long nowMs) {
        if (!running) {
            return null;
        }
        if (active != null) {
            if (active.nextPageCommand != null) {
                if (nowMs < readyAt) {
                    return null;
                }
                active.command = active.nextPageCommand;
                active.page = active.nextPageNumber;
                active.nextPageCommand = null;
                active.visitedPages.add(active.command);
                active.pagesSent++;
                activeSentAt = nowMs;
                activeAnsweredAt = 0;
                active.suspectErrorAt = -1;
                return active.command;
            }
            if (activeAnsweredAt > 0) {
                if (nowMs - activeAnsweredAt < REPLY_QUIET_MS) {
                    return null;
                }
                long answeredAt = activeAnsweredAt;
                completeActive();
                readyAt = Math.max(readyAt, answeredAt + Math.max(gapMs, REPLY_QUIET_MS));
            } else if (active.suspectErrorAt >= 0 && nowMs - active.suspectErrorAt >= ERROR_GRACE_MS) {
                failActive(nowMs);
            } else if (nowMs - activeSentAt >= RESPONSE_TIMEOUT_MS) {
                failActive(nowMs);
            } else {
                return null;
            }
        }
        if (nowMs < readyAt) {
            return null;
        }
        if (queue.isEmpty()) {
            running = false;
            return null;
        }
        active = queue.poll();
        activeSentAt = nowMs;
        activeAnsweredAt = 0;
        active.visitedPages.add(active.command);
        active.pagesSent = 1;
        return active.command;
    }

    public boolean onChatLine(String raw, long nowMs) {
        return onChatLine(raw, null, nowMs);
    }

    /**
     * Feeds an incoming system line to the active query.
     *
     * @param nextPageCommand click command of the reply's next-page button, if any
     * @return true when the line belongs to a mod command reply and should be hidden from chat
     */
    public boolean onChatLine(String raw, String nextPageCommand, long nowMs) {
        if (raw == null) {
            return false;
        }
        String plain = stripFormatting(raw);
        if (plain.isEmpty()) {
            return false;
        }
        if (nowMs < suppressErrorsUntil && isErrorContinuation(plain)) {
            return true;
        }
        if (active == null) {
            return false;
        }
        String body = TOWNY_PREFIX.matcher(plain).replaceFirst("");
        Matcher page = PAGE_LINE.matcher(body);
        if (page.find()) {
            return onPageLine(page, nextPageCommand, nowMs);
        }
        Matcher localizedPage = CLICKABLE_PAGE_LINE.matcher(body);
        if (localizedPage.find()) {
            return onPageLine(localizedPage, nextPageCommand, nowMs);
        }
        // A localized page footer may not say "Page X of Y"; the clickable next-page command is enough.
        if (nextPageCommand != null && !nextPageCommand.isBlank() && trailingNumber(nextPageCommand) > active.page) {
            return onPageLine(active.page, trailingNumber(nextPageCommand), nextPageCommand, nowMs);
        }
        // The active query decides what the list means, so labels are never matched: works in any language.
        ListLine line = parseListLine(body);
        if (line != null) {
            active.suspectErrorAt = -1;
            apply(active.kind, line);
            active.totalCount += countFor(active.kind, line.items);
            activeAnsweredAt = nowMs;
            return true;
        }
        if (isTitleLine(body)) {
            active.suspectErrorAt = -1;
            return true;
        }
        if (isEmptyOnlineLine(active.kind, body)) {
            active.suspectErrorAt = -1;
            active.totalCount = 0;
            activeAnsweredAt = nowMs;
            return true;
        }
        if (activeAnsweredAt > 0) {
            // Quiet window after a good answer: leave unrelated system messages alone.
            return false;
        }
        if (isErrorContinuation(plain) && active.suspectErrorAt >= 0) {
            return true;
        }
        // Anything else is a possible failed query in any language. Hide it but keep the query
        // alive briefly so an unrelated system message does not cause a false failure.
        if (active.suspectErrorAt < 0) {
            active.suspectErrorAt = nowMs;
        }
        return true;
    }

    private static int countFor(Kind kind, List<String> items) {
        return switch (kind) {
            case TOWN_ONLINE, TOWN_RESLIST, NATION_ONLINE -> playerNames(items).size();
            default -> items.size();
        };
    }

    private boolean onPageLine(Matcher page, String nextPageCommand, long nowMs) {
        return onPageLine(parsePageNumber(page.group(1)), parsePageNumber(page.group(2)),
                nextPageCommand, nowMs);
    }

    private static int parsePageNumber(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private boolean onPageLine(int current, int total, String nextPageCommand, long nowMs) {
        if (current >= 1 && total > current && active.pagesSent < MAX_PAGES) {
            String candidate = nextPageCommand == null || nextPageCommand.isBlank()
                    ? active.baseCommand + " " + (current + 1)
                    : nextPageCommand.trim();
            if (candidate.startsWith("/")) {
                candidate = candidate.substring(1);
            }
            // Skip commands we already sent or that point back at the current command to avoid loops.
            if (!candidate.equals(active.command) && !active.visitedPages.contains(candidate)) {
                active.page = current;
                active.nextPageNumber = current + 1;
                active.nextPageCommand = candidate;
                active.suspectErrorAt = -1;
                activeAnsweredAt = 0;
                readyAt = nowMs + gapMs;
                return true;
            }
        }
        active.page = Math.max(1, current);
        active.nextPageCommand = null;
        active.suspectErrorAt = -1;
        activeAnsweredAt = nowMs;
        return true;
    }

    private static int trailingNumber(String command) {
        String trimmed = command.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        int space = trimmed.lastIndexOf(' ');
        if (space < 0 || space == trimmed.length() - 1) {
            return -1;
        }
        try {
            return Integer.parseInt(trimmed.substring(space + 1).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void completeActive() {
        if (active == null) {
            return;
        }
        Query done = active;
        active = null;
        activeAnsweredAt = 0;
        reportProgress(done, done.totalCount, false);
    }

    private void failActive(long nowMs) {
        if (active == null) {
            return;
        }
        Query failed = active;
        active = null;
        activeAnsweredAt = 0;
        suppressErrorsUntil = nowMs + ERROR_SUPPRESS_MS;
        reportProgress(failed, 0, true);
        if (failed.fallback != null) {
            queue.addFirst(new Query(failed.kind, failed.fallback, null));
        }
        readyAt = nowMs + gapMs;
    }

    private void reportProgress(Query query, int count, boolean failed) {
        if (query.reported) {
            return;
        }
        String label = switch (query.kind) {
            case TOWN_ONLINE -> "town online";
            case TOWN_RESLIST -> "town residents";
            case NATION_ONLINE -> "nation online";
            case NATION_ALLY_LIST -> "nation allies";
            case NATION_ENEMY_LIST -> "nation enemies";
            case TOWN_ALLY_LIST -> "town allies";
            case TOWN_ENEMY_LIST -> "town enemies";
            default -> null;
        };
        if (label == null) {
            return;
        }
        query.reported = true;
        if (failed) {
            progress.accept("checked " + label + ": unavailable");
        } else if (query.kind == Kind.TOWN_ONLINE || query.kind == Kind.NATION_ONLINE) {
            progress.accept("checked " + label + ": " + count + " online");
        } else {
            progress.accept("checked " + label + ": " + count);
        }
    }

    private static boolean isEmptyOnlineLine(Kind kind, String plain) {
        return switch (kind) {
            case TOWN_ONLINE, ALLY_TOWN_ONLINE, ENEMY_TOWN_ONLINE,
                    NATION_ONLINE, ALLY_NATION_ONLINE, ENEMY_NATION_ONLINE ->
                    EMPTY_ONLINE_LINE.matcher(plain).matches();
            default -> false;
        };
    }

    private static boolean isTitleLine(String plain) {
        return plain.startsWith(".oOo.") || plain.startsWith(".[") || plain.contains(".[ ");
    }

    private static boolean isErrorContinuation(String plain) {
        String lower = plain.toLowerCase(Locale.ROOT);
        if (plain.contains("<--[HERE]") || lower.startsWith("?")) {
            return true;
        }
        for (String snippet : ERROR_CONTINUATIONS) {
            if (lower.contains(snippet)) {
                return true;
            }
        }
        return false;
    }

    private void apply(Kind kind, ListLine line) {
        switch (kind) {
            case TOWN_ONLINE, TOWN_RESLIST -> store.addTown(playerNames(line.items));
            case NATION_ONLINE -> store.addNation(playerNames(line.items));
            case ALLY_NATION_ONLINE, ALLY_TOWN_ONLINE -> store.addAlly(playerNames(line.items));
            case ENEMY_NATION_ONLINE, ENEMY_TOWN_ONLINE -> store.addEnemy(playerNames(line.items));
            case NATION_ALLY_LIST -> enqueueOnline(Kind.ALLY_NATION_ONLINE, line.items);
            case TOWN_ALLY_LIST -> enqueueOnline(Kind.ALLY_TOWN_ONLINE, line.items);
            case NATION_ENEMY_LIST -> enqueueOnline(Kind.ENEMY_NATION_ONLINE, line.items);
            case TOWN_ENEMY_LIST -> enqueueOnline(Kind.ENEMY_TOWN_ONLINE, line.items);
        }
    }

    private void enqueueOnline(Kind kind, List<String> names) {
        for (String name : names) {
            String trimmed = name.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!enqueued.add(kind + ":" + trimmed.toLowerCase(Locale.ROOT))) {
                continue;
            }
            String command = kind.command + trimmed;
            String fallback = kind.fallbackPrefix == null ? null : kind.fallbackPrefix + trimmed;
            queue.add(new Query(kind, command, fallback));
        }
    }

    /**
     * Towny registers /town and /towny as root commands. Some servers hide /nation
     * (permissions or proxy), so /town alone is enough; login and lobby servers
     * normally expose neither.
     */
    public static boolean looksLikeTownyServer(Collection<String> rootCommands) {
        if (rootCommands == null) {
            return false;
        }
        Set<String> roots = new HashSet<>();
        for (String command : rootCommands) {
            if (command != null) {
                roots.add(command.toLowerCase(Locale.ROOT));
            }
        }
        return roots.contains("town") || roots.contains("towny");
    }

    public static String stripFormatting(String raw) {
        String stripped = HEX_FORMATTING.matcher(raw).replaceAll("");
        stripped = FORMATTING.matcher(stripped).replaceAll("");
        return stripped.replace('§', ' ').trim();
    }

    static ListLine parseListLine(String plain) {
        Matcher matcher = LIST_LINE.matcher(plain);
        if (!matcher.matches()) {
            return null;
        }
        String label = matcher.group(1).trim();
        String tail = matcher.group(2).trim();
        List<String> items = tail.isEmpty()
                ? List.of()
                : Arrays.stream(tail.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return new ListLine(label, items);
    }

    private static List<String> playerNames(List<String> items) {
        List<String> names = new ArrayList<>();
        for (String item : items) {
            String name = item.trim();
            while (name.startsWith("~") || name.startsWith("*")) {
                name = name.substring(1);
            }
            if (PLAYER_NAME.matcher(name).matches()) {
                names.add(name);
            }
        }
        return names;
    }
}

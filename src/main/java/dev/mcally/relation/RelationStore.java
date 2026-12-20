package dev.mcally.relation;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class RelationStore {
    private String self = "";
    private final Set<String> town = new HashSet<>();
    private final Set<String> nation = new HashSet<>();
    private final Set<String> allies = new HashSet<>();
    private final Set<String> enemies = new HashSet<>();

    public void reset(String selfName) {
        self = normalize(selfName);
        town.clear();
        nation.clear();
        allies.clear();
        enemies.clear();
    }

    public void addTown(Collection<String> names) {
        addAll(town, names);
    }

    public void addNation(Collection<String> names) {
        addAll(nation, names);
    }

    public void addAlly(Collection<String> names) {
        addAll(allies, names);
    }

    public void addEnemy(Collection<String> names) {
        addAll(enemies, names);
    }

    public Relation relationOf(String name) {
        String key = normalize(name);
        if (key.isEmpty()) {
            return Relation.NEUTRAL;
        }
        if (key.equals(self)) {
            return Relation.SELF;
        }
        if (allies.contains(key)) {
            return Relation.ALLY;
        }
        if (town.contains(key)) {
            return Relation.TOWN;
        }
        if (enemies.contains(key)) {
            return Relation.ENEMY;
        }
        if (nation.contains(key)) {
            return Relation.NATION;
        }
        return Relation.NEUTRAL;
    }

    public int count(Relation relation) {
        return switch (relation) {
            case SELF -> self.isEmpty() ? 0 : 1;
            case TOWN -> town.size();
            case NATION -> nation.size();
            case ALLY -> allies.size();
            case ENEMY -> enemies.size();
            case NEUTRAL -> 0;
        };
    }

    public int playerCount() {
        Set<String> tracked = new HashSet<>();
        tracked.addAll(town);
        tracked.addAll(nation);
        tracked.addAll(allies);
        tracked.addAll(enemies);
        if (!self.isEmpty()) {
            tracked.remove(self);
        }
        return tracked.size();
    }

    public String summary() {
        return "town=" + town.size() + ", nation=" + nation.size()
                + ", ally=" + allies.size() + ", enemy=" + enemies.size();
    }

    private static void addAll(Set<String> target, Collection<String> names) {
        for (String name : names) {
            String key = normalize(name);
            if (!key.isEmpty()) {
                target.add(key);
            }
        }
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }
}

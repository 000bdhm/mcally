package dev.mcally.relation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class RelationStoreTest {
    @Test
    void resolvesRelationsCaseInsensitivelyWithPriority() {
        RelationStore store = new RelationStore();
        store.reset("Me");
        store.addTown(List.of("Alice", "Bob"));
        store.addNation(List.of("Dave", "Alice"));
        store.addAlly(List.of("Eve", "Bob", "Dave"));
        store.addEnemy(List.of("Grim", "Eve"));

        assertEquals(Relation.SELF, store.relationOf("me"));
        assertEquals(Relation.TOWN, store.relationOf("alice"));
        assertEquals(Relation.ALLY, store.relationOf("EVE"), "ALLY wins over ENEMY");
        assertEquals(Relation.ALLY, store.relationOf("DAVE"), "ALLY wins over NATION");
        assertEquals(Relation.ALLY, store.relationOf("Bob"), "ALLY wins over TOWN");
        assertEquals(Relation.NEUTRAL, store.relationOf("Stranger"));
        assertEquals(Relation.NEUTRAL, store.relationOf(""));
        assertEquals(Relation.NEUTRAL, store.relationOf(null));
    }

    @Test
    void resetClearsPreviousData() {
        RelationStore store = new RelationStore();
        store.reset("Me");
        store.addTown(List.of("Alice"));
        store.reset("Other");

        assertEquals(Relation.SELF, store.relationOf("Other"));
        assertEquals(Relation.NEUTRAL, store.relationOf("Me"));
        assertEquals(Relation.NEUTRAL, store.relationOf("Alice"));
    }

    @Test
    void neutralRelationHasNoLabel() {
        assertEquals("", Relation.NEUTRAL.label());
        assertEquals("ALLY", Relation.ALLY.label());
    }

    @Test
    void countsAndSummarizesByRelation() {
        RelationStore store = new RelationStore();
        store.reset("Me");
        store.addTown(List.of("Alice", "Bob"));
        store.addNation(List.of("Dave"));
        store.addAlly(List.of("Eve"));
        store.addEnemy(List.of("Grim"));

        assertEquals(1, store.count(Relation.SELF));
        assertEquals(2, store.count(Relation.TOWN));
        assertEquals(1, store.count(Relation.NATION));
        assertEquals(1, store.count(Relation.ALLY));
        assertEquals(1, store.count(Relation.ENEMY));
        assertEquals(0, store.count(Relation.NEUTRAL));
        assertEquals("town=2, nation=1, ally=1, enemy=1", store.summary());
        store.addAlly(List.of("Bob", "Me", "eve"));
        assertEquals(5, store.playerCount(), "duplicates and the local player are not counted");

        store.reset("");
        assertEquals(0, store.count(Relation.SELF));
        assertEquals(0, store.playerCount());
        assertEquals("town=0, nation=0, ally=0, enemy=0", store.summary());
    }
}

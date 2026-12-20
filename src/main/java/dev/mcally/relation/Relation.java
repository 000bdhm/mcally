package dev.mcally.relation;

public enum Relation {
    NEUTRAL("", 0xFFFFFF),
    SELF("SELF", 0xFFFFFF),
    TOWN("TOWN", 0x55FF55),
    NATION("NATION", 0x55FFFF),
    ALLY("ALLY", 0x6688FF),
    ENEMY("ENEMY", 0xFF5555);

    private final String label;
    private final int color;

    Relation(String label, int color) {
        this.label = label;
        this.color = color;
    }

    public String label() {
        return label;
    }

    public int color() {
        return color;
    }
}

package dev.mcally.fabric.client;

import dev.mcally.relation.McallyConfig;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Mod Menu settings screen; edits a copy of the config and applies it on close. */
public final class McallyConfigScreen extends Screen {
    private static final int PANEL_WIDTH = 360;
    private static final int ROW_HEIGHT = 20;
    private static final int TITLE_HEIGHT = 14;
    private static final int HEADER_HEIGHT = 12;
    private static final int CAPTION_HEIGHT = 10;
    private static final int STATUS_HEIGHT = 12;
    private static final int BUTTON_GAP = 2;
    private static final int GAP = 4;
    private static final int HALF_WIDTH = (PANEL_WIDTH - GAP * 2) / 2;
    private static final int HALF_LABEL_WIDTH = 82;

    private final Screen parent;
    private final McallyConfig working;
    private EditBox fetchDelayBox;
    private EditBox refreshMinutesBox;
    private EditBox commandGapBox;
    private EditBox markerHeightBox;
    private EditBox townLabelBox;
    private EditBox nationLabelBox;
    private EditBox allyLabelBox;
    private EditBox enemyLabelBox;
    private StringWidget statusWidget;
    private int panelLeft;

    public McallyConfigScreen(Screen parent) {
        super(Component.literal("Mcally Settings"));
        this.parent = parent;
        this.working = McallyFabricClient.currentConfig();
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        this.panelLeft = left;
        int contentHeight = TITLE_HEIGHT + HEADER_HEIGHT + 3 * ROW_HEIGHT + STATUS_HEIGHT
                + HEADER_HEIGHT + CAPTION_HEIGHT + 4 * ROW_HEIGHT + BUTTON_GAP + ROW_HEIGHT;
        int y = Math.max(0, (this.height - contentHeight) / 2);

        // ----- Title -----
        Component title = this.title.copy().withStyle(ChatFormatting.BOLD);
        int titleWidth = this.font.width(title);
        this.addRenderableWidget(new StringWidget(left + (PANEL_WIDTH - titleWidth) / 2, y,
                Math.max(1, titleWidth), 12, title, this.font));
        y += TITLE_HEIGHT;

        // ----- Server sync section -----
        addHeader(left, y, "Server sync");
        y += HEADER_HEIGHT;

        CycleButton<Boolean> autoFetch = CycleButton.onOffBuilder(this.working.autoFetch)
                .create(left, y, HALF_WIDTH, 20, Component.literal("Auto-sync"),
                        (button, value) -> this.working.autoFetch = value);
        autoFetch.setTooltip(Tooltip.create(Component.literal(
                "Sync relations automatically on Towny servers.\nOff = only when you press \"Check now\".")));
        this.addRenderableWidget(autoFetch);

        CycleButton<Boolean> syncLogs = CycleButton.onOffBuilder(this.working.syncLogs)
                .create(left + HALF_WIDTH + GAP * 2, y, HALF_WIDTH, 20, Component.literal("Debug logs"),
                        (button, value) -> this.working.syncLogs = value);
        syncLogs.setTooltip(Tooltip.create(Component.literal(
                "Show debug logs and chat lines.\nOff = fully silent.")));
        this.addRenderableWidget(syncLogs);
        y += ROW_HEIGHT;

        this.fetchDelayBox = addNumberCell(left, y, "Fetch delay (s)",
                "Seconds to wait after joining before fetching.", this.working.fetchDelaySeconds, 4);
        this.refreshMinutesBox = addNumberCell(left + HALF_WIDTH + GAP * 2, y, "Refresh (min)",
                "Minutes between automatic refreshes. 0 = off.",
                Math.max(0, this.working.refreshSeconds / 60), 5);
        y += ROW_HEIGHT;

        this.commandGapBox = addNumberCell(left, y, "Command gap (ms)",
                "Delay between commands sent to the server.", this.working.commandGapMs, 6);
        this.markerHeightBox = addNumberCell(left + HALF_WIDTH + GAP * 2, y, "Marker (px)",
                "Height of the marker label above players.", this.working.labelHeightPx, 3);
        y += ROW_HEIGHT;

        this.statusWidget = new StringWidget(left, y + 1, PANEL_WIDTH, 10, Component.empty(), this.font);
        this.addRenderableWidget(this.statusWidget);
        updateStatus();
        y += STATUS_HEIGHT;

        // ----- Relations section -----
        addHeader(left, y, "Relations");
        y += HEADER_HEIGHT;
        addCaption(left, y, "Show", 84);
        addCaption(left + 88, y, "Label", 150);
        addCaption(left + 242, y, "Color (click to pick)", 118);
        y += CAPTION_HEIGHT;

        this.townLabelBox = addRelationRow(left, y, "Town", this.working.showTown,
                v -> this.working.showTown = v, this.working.townLabel,
                this.working.townColor, c -> this.working.townColor = c);
        y += ROW_HEIGHT;
        this.nationLabelBox = addRelationRow(left, y, "Nation", this.working.showNation,
                v -> this.working.showNation = v, this.working.nationLabel,
                this.working.nationColor, c -> this.working.nationColor = c);
        y += ROW_HEIGHT;
        this.allyLabelBox = addRelationRow(left, y, "Ally", this.working.showAlly,
                v -> this.working.showAlly = v, this.working.allyLabel,
                this.working.allyColor, c -> this.working.allyColor = c);
        y += ROW_HEIGHT;
        this.enemyLabelBox = addRelationRow(left, y, "Enemy", this.working.showEnemy,
                v -> this.working.showEnemy = v, this.working.enemyLabel,
                this.working.enemyColor, c -> this.working.enemyColor = c);
        y += ROW_HEIGHT + BUTTON_GAP;

        // ----- Buttons -----
        int buttonLeft = left + (PANEL_WIDTH - 208) / 2;
        this.addRenderableWidget(Button.builder(Component.literal("Check now"), button -> {
            applyWorking();
            McallyFabricClient.requestSyncNow();
            McallyClientPlatform.openScreen(this.minecraft, this.parent);
        }).bounds(buttonLeft, y, 100, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(buttonLeft + 108, y, 100, 20)
                .build());
    }

    @Override
    public void tick() {
        super.tick();
        updateStatus();
    }

    /** "Last check 3m ago | Next check in 12m", refreshed every tick and kept centered. */
    private void updateStatus() {
        if (this.statusWidget == null) {
            return;
        }
        long last = McallyFabricClient.lastSyncAgoMillis();
        long next = McallyFabricClient.nextSyncInMillis();
        String lastText = last < 0 ? "never" : minutes(last) + " ago";
        String nextText = McallyFabricClient.isSyncRunning() ? "running now"
                : next < 0 ? "off" : "in " + minutes(next);

        Component message = Component.literal("Last check ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(lastText).withStyle(ChatFormatting.WHITE))
                .append(Component.literal("   |   Next check ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(nextText).withStyle(ChatFormatting.WHITE));
        int width = Math.max(1, this.font.width(message));
        this.statusWidget.setMessage(message);
        this.statusWidget.setWidth(width);
        this.statusWidget.setX(this.panelLeft + (PANEL_WIDTH - width) / 2);
    }

    private static String minutes(long millis) {
        long mins = Math.max(0L, millis) / 60_000L;
        return mins < 1 ? "<1m" : mins + "m";
    }

    private void addHeader(int left, int y, String text) {
        Component label = Component.literal(text).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        this.addRenderableWidget(new StringWidget(left, y + 1, PANEL_WIDTH, 10, label, this.font));
    }

    private void addCaption(int x, int y, String text, int width) {
        this.addRenderableWidget(new StringWidget(x, y, width, 10,
                Component.literal(text).withStyle(ChatFormatting.DARK_GRAY), this.font));
    }

    /** Half-width cell: label on the left, number box on the right, tooltip on both. */
    private EditBox addNumberCell(int x, int y, String label, String tooltip, int value, int maxLength) {
        Tooltip tip = Tooltip.create(Component.literal(tooltip));
        StringWidget text = new StringWidget(x, y + 4, HALF_LABEL_WIDTH, 12,
                Component.literal(label).withStyle(ChatFormatting.GRAY), this.font);
        text.setTooltip(tip);
        this.addRenderableWidget(text);
        EditBox box = addBox(x + HALF_LABEL_WIDTH + GAP, y, HALF_WIDTH - HALF_LABEL_WIDTH - GAP,
                Integer.toString(value), maxLength);
        box.setTooltip(tip);
        return box;
    }

    /** One relation: toggle, label box, and a color button showing the live color. */
    private EditBox addRelationRow(int left, int y, String name, boolean shown, Consumer<Boolean> onToggle,
                                   String labelText, int color, Consumer<Integer> onColor) {
        this.addRenderableWidget(CycleButton.onOffBuilder(shown)
                .create(left, y, 84, 20, Component.literal(name),
                        (button, value) -> onToggle.accept(value)));

        EditBox labelBox = addBox(left + 88, y, 150, labelText, 24);
        labelBox.setHint(Component.literal("Label").withStyle(ChatFormatting.DARK_GRAY));

        Component swatch = Component.literal("████ ").withStyle(Style.EMPTY.withColor(color))
                .append(Component.literal("#" + hex(color)).withStyle(ChatFormatting.WHITE));
        Button colorButton = Button.builder(swatch, button -> {
            collectFields(); // keep any unsaved typing; the screen rebuilds when we come back
            McallyClientPlatform.openScreen(this.minecraft, new McallyColorPickerScreen(
                    this, name + " color", labelBoxText(labelBox, labelText), color, picked -> {
                        onColor.accept(picked);
                    }));
        }).bounds(left + 242, y, 118, 20).build();
        colorButton.setTooltip(Tooltip.create(Component.literal("Open the color picker")));
        this.addRenderableWidget(colorButton);
        return labelBox;
    }

    private static String labelBoxText(EditBox box, String fallback) {
        String value = box.getValue().trim();
        return value.isEmpty() ? fallback : value;
    }

    private EditBox addBox(int x, int y, int width, String value, int maxLength) {
        EditBox box = new EditBox(this.font, x, y, width, 20, Component.literal(value));
        box.setMaxLength(maxLength);
        box.setValue(value);
        this.addRenderableWidget(box);
        return box;
    }

    @Override
    public void onClose() {
        applyWorking();
        McallyClientPlatform.openScreen(this.minecraft, this.parent);
    }

    /** Copies text fields into the working config (colors and toggles are already live). */
    private void collectFields() {
        this.working.fetchDelaySeconds = parse(this.fetchDelayBox, this.working.fetchDelaySeconds);
        // Keep sub-minute precision unless the displayed minute value was actually changed.
        if (this.refreshMinutesBox != null) {
            int oldMinutes = Math.max(0, this.working.refreshSeconds / 60);
            int newMinutes = parse(this.refreshMinutesBox, oldMinutes);
            if (newMinutes != oldMinutes) {
                this.working.refreshSeconds = newMinutes * 60;
            }
        }
        this.working.commandGapMs = parse(this.commandGapBox, this.working.commandGapMs);
        this.working.labelHeightPx = parse(this.markerHeightBox, this.working.labelHeightPx);
        this.working.townLabel = text(this.townLabelBox, this.working.townLabel);
        this.working.nationLabel = text(this.nationLabelBox, this.working.nationLabel);
        this.working.allyLabel = text(this.allyLabelBox, this.working.allyLabel);
        this.working.enemyLabel = text(this.enemyLabelBox, this.working.enemyLabel);
    }

    private void applyWorking() {
        collectFields();
        McallyFabricClient.applyConfig(this.working);
    }

    private static int parse(EditBox box, int fallback) {
        if (box == null) {
            return fallback;
        }
        try {
            return Math.max(0, Integer.parseInt(box.getValue().trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String text(EditBox box, String fallback) {
        return box == null ? fallback : box.getValue().trim();
    }

    private static String hex(int color) {
        return String.format("%06X", color & 0xFFFFFF);
    }
}
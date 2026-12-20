package dev.mcally.fabric.client;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Small color picker: live preview, RGB sliders, hex input and preset swatches. */
public final class McallyColorPickerScreen extends Screen {
    private static final int PANEL_WIDTH = 232;
    private static final int[] PRESETS = {
            0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x00AA00, 0x55FFFF, 0x00AAAA, 0x5555FF,
            0xAA00AA, 0xFF55FF, 0xAA0000, 0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000, 0x0000AA
    };

    private final Screen parent;
    private final String sampleText;
    private final Consumer<Integer> onPick;
    private int color;
    private boolean updating;

    private StringWidget[] previewRows;
    private StringWidget sampleWidget;
    private ChannelSlider red;
    private ChannelSlider green;
    private ChannelSlider blue;
    private EditBox hexBox;

    public McallyColorPickerScreen(Screen parent, String title, String sampleText, int initial,
                                   Consumer<Integer> onPick) {
        super(Component.literal(title));
        this.parent = parent;
        this.sampleText = sampleText;
        this.color = initial & 0xFFFFFF;
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int contentHeight = 14 + 3 * 9 + 16 + 3 * 22 + 26 + 2 * 22 + 8 + 20;
        int y = Math.max(8, (this.height - contentHeight) / 2);

        Component title = this.title.copy().withStyle(ChatFormatting.BOLD);
        int titleWidth = this.font.width(title);
        this.addRenderableWidget(new StringWidget(left + (PANEL_WIDTH - titleWidth) / 2, y,
                Math.max(1, titleWidth), 12, title, this.font));
        y += 14;

        Component blockSample = Component.literal("█".repeat(34));
        int previewWidth = this.font.width(blockSample);
        this.previewRows = new StringWidget[3];
        for (int i = 0; i < 3; i++) {
            this.previewRows[i] = new StringWidget(left + (PANEL_WIDTH - previewWidth) / 2, y,
                    Math.max(1, previewWidth), 9, blockSample, this.font);
            this.addRenderableWidget(this.previewRows[i]);
            y += 9;
        }
        Component sample = Component.literal(this.sampleText).withStyle(Style.EMPTY.withColor(this.color));
        int sampleWidth = this.font.width(sample);
        this.sampleWidget = new StringWidget(left + (PANEL_WIDTH - sampleWidth) / 2, y + 4,
                Math.max(1, sampleWidth), 12, sample, this.font);
        this.addRenderableWidget(this.sampleWidget);
        y += 16;

        this.red = new ChannelSlider(left, y, PANEL_WIDTH, 20, "R", 0xFF5555,
                (this.color >> 16) & 0xFF, v -> fromSliders());
        this.addRenderableWidget(this.red);
        y += 22;
        this.green = new ChannelSlider(left, y, PANEL_WIDTH, 20, "G", 0x55FF55,
                (this.color >> 8) & 0xFF, v -> fromSliders());
        this.addRenderableWidget(this.green);
        y += 22;
        this.blue = new ChannelSlider(left, y, PANEL_WIDTH, 20, "B", 0x5555FF,
                this.color & 0xFF, v -> fromSliders());
        this.addRenderableWidget(this.blue);
        y += 22;

        this.addRenderableWidget(new StringWidget(left, y + 6, 60, 12,
                Component.literal("Hex  #").withStyle(ChatFormatting.GRAY), this.font));
        this.hexBox = new EditBox(this.font, left + 60, y, 80, 20, Component.literal("Hex"));
        this.hexBox.setMaxLength(7);
        this.hexBox.setResponder(this::fromHex);
        this.addRenderableWidget(this.hexBox);
        y += 26;

        // Preset swatches: 8 per row
        int cell = PANEL_WIDTH / 8;
        for (int i = 0; i < PRESETS.length; i++) {
            int preset = PRESETS[i];
            int x = left + (i % 8) * cell;
            int row = i / 8;
            this.addRenderableWidget(Button.builder(
                            Component.literal("███").withStyle(Style.EMPTY.withColor(preset)),
                            button -> setColor(preset))
                    .bounds(x, y + row * 22, cell - 2, 20)
                    .build());
        }
        y += 2 * 22 + 8;

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> {
            this.onPick.accept(this.color);
            McallyClientPlatform.openScreen(this.minecraft, this.parent);
        }).bounds(left, y, 112, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose())
                .bounds(left + PANEL_WIDTH - 112, y, 112, 20)
                .build());

        setColor(this.color);
    }

    private void fromSliders() {
        if (this.updating) {
            return;
        }
        setColor((this.red.channel() << 16) | (this.green.channel() << 8) | this.blue.channel());
    }

    private void fromHex(String text) {
        if (this.updating) {
            return;
        }
        String hex = text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() != 6) {
            return;
        }
        try {
            setColor(Integer.parseInt(hex, 16) & 0xFFFFFF);
        } catch (NumberFormatException ignored) {
            // keep the last valid color while the user is typing
        }
    }

    private void setColor(int rgb) {
        this.color = rgb & 0xFFFFFF;
        this.updating = true;
        this.red.set((this.color >> 16) & 0xFF);
        this.green.set((this.color >> 8) & 0xFF);
        this.blue.set(this.color & 0xFF);
        String hex = String.format("%06X", this.color);
        if (!this.hexBox.getValue().equalsIgnoreCase(hex)) {
            this.hexBox.setValue(hex);
        }
        this.updating = false;

        Style style = Style.EMPTY.withColor(this.color);
        Component block = Component.literal("█".repeat(34)).withStyle(style);
        for (StringWidget row : this.previewRows) {
            row.setMessage(block);
        }
        this.sampleWidget.setMessage(Component.literal(this.sampleText).withStyle(style));
    }

    @Override
    public void onClose() {
        McallyClientPlatform.openScreen(this.minecraft, this.parent);
    }

    /** 0-255 slider with a colored "R: 128" style label. */
    private static final class ChannelSlider extends AbstractSliderButton {
        private final String name;
        private final int tint;
        private final IntConsumer onChange;

        ChannelSlider(int x, int y, int width, int height, String name, int tint, int initial,
                      IntConsumer onChange) {
            super(x, y, width, height, Component.empty(), initial / 255.0);
            this.name = name;
            this.tint = tint;
            this.onChange = onChange;
            updateMessage();
        }

        int channel() {
            return (int) Math.round(this.value * 255.0);
        }

        void set(int channel) {
            this.value = Math.max(0, Math.min(255, channel)) / 255.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (this.name == null) {
                return;
            }
            this.setMessage(Component.literal(this.name + ": " + channel())
                    .withStyle(Style.EMPTY.withColor(this.tint)));
        }

        @Override
        protected void applyValue() {
            this.onChange.accept(channel());
        }
    }
}
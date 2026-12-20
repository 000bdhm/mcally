package dev.mcally.fabric.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The only Fabric client calls whose API differs between Minecraft 26.4.1 and 1.21.11. */
final class McallyClientPlatform {
    private McallyClientPlatform() {
    }

    static void sendChat(Minecraft client, Component message) {
        client.player.displayClientMessage(message, false);
    }

    static void openScreen(Minecraft client, Screen screen) {
        client.setScreen(screen);
    }

    static List<String> commandRoots(Minecraft client) {
        List<String> roots = new ArrayList<>();
        if (client.player == null || client.player.connection == null) {
            return roots;
        }
        var dispatcher = client.player.connection.getCommands();
        if (dispatcher != null) {
            dispatcher.getRoot().getChildren().forEach(node -> roots.add(node.getName()));
        }
        return roots;
    }
}

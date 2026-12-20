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
        client.player.sendSystemMessage(message);
    }

    static void openScreen(Minecraft client, Screen screen) {
        client.gui.setScreen(screen);
    }

    static List<String> commandRoots(Minecraft client) {
        List<String> roots = new ArrayList<>();
        if (client.player == null || client.player.connection == null) {
            return roots;
        }
        var box = client.player.connection.commandSuggestions();
        var context = client.player.connection.getSuggestionsProvider();
        if (box == null || context == null) {
            return roots;
        }
        for (String command : List.of("town", "nation", "towny")) {
            box.parse(command, context).parseResults().getContext().getNodes().stream()
                    .map(node -> node.getNode().getName())
                    .filter(command::equals)
                    .forEach(roots::add);
        }
        return roots;
    }
}

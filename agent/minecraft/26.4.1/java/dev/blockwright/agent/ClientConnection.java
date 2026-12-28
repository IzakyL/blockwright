package dev.blockwright.agent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

final class ClientConnection {
    private ClientConnection() {
    }

    static void connect(Minecraft minecraft, String address) {
        ServerData serverData = new ServerData("Blockwright", address, ServerData.Type.OTHER);
        serverData.setResourcePackStatus(ServerData.ServerPackStatus.DISABLED);
        ConnectScreen.startConnecting(
            minecraft.gui.screen(),
            minecraft,
            ServerAddress.parseString(address),
            serverData,
            false,
            null
        );
    }
}

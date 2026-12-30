package dev.pixy.dualclash.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class PixyDualClashClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientFight.reload();
        Take.load();
        DualClashCommands.register();
        ClientTickEvents.END_CLIENT_TICK.register(ClientFight::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientFight.clear();
            ClientFight.center = null;
        });
    }
}

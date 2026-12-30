package dev.pixy.dualclash.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Client commands: the server never sees them, so it needs no mod and no operator rights. */
final class DualClashCommands {
    static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> dispatcher.register(
            literal("dualclash")
                .then(name("attacker", n -> ClientFight.attackerName = n))
                .then(name("defender", n -> ClientFight.defenderName = n))
                .then(literal("start").executes(c -> {
                    String error = ClientFight.start();
                    if (error == null) return reply(c.getSource(), "Fight started.");
                    c.getSource().sendError(Component.literal(error));
                    return 0;
                }))
                .then(literal("stop").executes(c -> {
                    ClientFight.stop();
                    return reply(c.getSource(), "Stopped.");
                }))
                .then(literal("restart").executes(c -> {
                    ClientFight.stop();
                    String error = ClientFight.start();
                    return reply(c.getSource(), error == null ? "Restarted." : error);
                }))
                .then(literal("pause").executes(c -> pause(c.getSource(), true)))
                .then(literal("resume").executes(c -> pause(c.getSource(), false)))
                .then(literal("camera")
                    .then(literal("cinematic").executes(c -> camera(c.getSource(), "cinematic")))
                    .then(literal("free").executes(c -> camera(c.getSource(), "free")))
                    .then(literal("reset").executes(c -> camera(c.getSource(), null))))
                .then(literal("center").executes(c -> {
                    ClientFight.center = c.getSource().getPlayer().position();
                    return reply(c.getSource(), "Fight centre set to your position.");
                }).then(literal("clear").executes(c -> {
                    ClientFight.center = null;
                    return reply(c.getSource(), "Centre is now midway between the fighters.");
                })))
                .then(literal("distance")
                    .then(literal("20").executes(c -> distance(c.getSource(), 20)))
                    .then(literal("30").executes(c -> distance(c.getSource(), 30)))
                    .then(literal("60").executes(c -> distance(c.getSource(), 60))))
                .then(literal("reload").executes(c -> {
                    ClientFight.reload();
                    return reply(c.getSource(), "Config reloaded (applies to the next fight).");
                }))
                .then(literal("status").executes(c -> reply(c.getSource(), ClientFight.status())))));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> name(String key, Consumer<String> setter) {
        return literal(key).then(argument("player", StringArgumentType.word())
            .suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
            .executes(c -> {
                String n = StringArgumentType.getString(c, "player");
                setter.accept(n);
                return reply(c.getSource(), key + ": " + n);
            }));
    }

    private static int pause(FabricClientCommandSource source, boolean value) {
        String error = ClientFight.setPaused(value);
        return reply(source, error != null ? error : value ? "Paused." : "Resumed.");
    }

    private static int camera(FabricClientCommandSource source, String mode) {
        ClientFight.cameraMode = mode;
        return reply(source, "Camera: " + ClientFight.mode());
    }

    private static int distance(FabricClientCommandSource source, int blocks) {
        ClientFight.config.stagingDistance = blocks;
        return reply(source, "Staging distance: " + blocks);
    }

    private static int reply(FabricClientCommandSource source, String message) {
        source.sendFeedback(Component.literal(message));
        return 1;
    }
}

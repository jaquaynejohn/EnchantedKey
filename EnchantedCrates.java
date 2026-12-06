package com.enchanted.smp.crates;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EnchantedCrates implements ModInitializer {
    public static final String MOD_ID = "enchantedcrates";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher));
        LOGGER.info("EnchantedCrates {} initialized", "0.1.0");
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("hbc")
                .then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            if (!CratePermissions.canBroadcast(source)) {
                                source.sendFailure(Component.literal(
                                        "You do not have permission to use /hbc.")
                                        .withStyle(ChatFormatting.RED));
                                return 0;
                            }

                            String message = StringArgumentType.getString(context, "message").trim();
                            if (message.isEmpty()) {
                                source.sendFailure(Component.literal("Usage: /hbc <text>")
                                        .withStyle(ChatFormatting.RED));
                                return 0;
                            }

                            String sender = source.getEntity() instanceof ServerPlayer player
                                    ? player.getGameProfile().name()
                                    : "SERVER";

                            Broadcasts.send(source, sender, message);
                            return 1;
                        })));

        dispatcher.register(Commands.literal("crate")
                .then(Commands.literal("help")
                        .executes(context -> {
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "EnchantedCrates: crate management commands are being added in the next build.")
                                    .withStyle(ChatFormatting.AQUA), false);
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "Broadcast command: /hbc <text>")
                                    .withStyle(ChatFormatting.GOLD), false);
                            return 1;
                        })));
    }
}

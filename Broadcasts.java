package com.enchanted.smp.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Compact two-line title: sender on top, announcement below.
 * No title background is drawn; vanilla title timing is used.
 */
public final class Broadcasts {
    private static final int FADE_IN_TICKS = 8;
    private static final int STAY_TICKS = 65;
    private static final int FADE_OUT_TICKS = 12;
    private static final int MAX_MESSAGE_LENGTH = 180;

    private Broadcasts() {}

    public static void send(CommandSourceStack source, String sender, String rawMessage) {
        MinecraftServer server = source.getServer();
        String message = rawMessage.length() > MAX_MESSAGE_LENGTH
                ? rawMessage.substring(0, MAX_MESSAGE_LENGTH)
                : rawMessage;

        Component senderLine = Component.literal(sender)
                .withStyle(style -> style.withColor(0xFFD166).withBold(true));
        Component messageLine = Component.literal(message)
                .withStyle(style -> style.withColor(0xFFB547).withBold(true));

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(
                    FADE_IN_TICKS, STAY_TICKS, FADE_OUT_TICKS));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(senderLine));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(messageLine));
        }

        EnchantedCrates.LOGGER.info("[HBC] {}: {}", sender, message);
    }
}

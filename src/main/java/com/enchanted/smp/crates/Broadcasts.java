package com.enchanted.smp.crates;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;

public final class Broadcasts {

    private static final int FADE_IN = 8;
    private static final int STAY = 65;
    private static final int FADE_OUT = 12;

    private Broadcasts() {}

    public static void send(
            net.minecraft.commands.CommandSourceStack source,
            String sender,
            String message
    ) {
        Component senderText = Component.literal(sender)
                .withStyle(style -> style.withColor(0xFFD166).withBold(true));

        Component messageText = Component.literal(message)
                .withStyle(style -> style.withColor(0xFFB547).withBold(true));

        for (ServerPlayer player : source.getServer()
                .getPlayerList().getPlayers()) {

            player.connection.send(
                    new ClientboundSetTitlesAnimationPacket(
                            FADE_IN, STAY, FADE_OUT
                    )
            );

            player.connection.send(
                    new ClientboundSetTitleTextPacket(senderText)
            );

            player.connection.send(
                    new ClientboundSetSubtitleTextPacket(messageText)
            );
        }
    }
}

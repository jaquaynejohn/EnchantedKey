
package com.enchanted.smp.crates;

import eu.pb4.placeholders.api.Placeholders;
import eu.pb4.placeholders.api.PlaceholderResult;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

import java.util.UUID;

public final class RandomKeyPlaceholder {

    private RandomKeyPlaceholder() {
    }

    public static void register() {
        Placeholders.registerCommon(
                Identifier.tryParse("enchantedcrates:nextkey"),
                (context, argument) -> {

                    if (!context.hasPlayer()) {
                        return PlaceholderResult.invalid();
                    }

                    UUID playerId = context.getPlayer().getUUID();

                    CrateData data = EnchantedCrates.getData();

                    if (data == null) {
                        return PlaceholderResult.invalid();
                    }

                    long nextReward =
                            data.getNextRandomKeyTime(playerId);

                    if (nextReward <= 0L) {
                        return PlaceholderResult.value(
                                Component.literal("15:00")
                        );
                    }

                    long remaining = Math.max(
                            0L,
                            nextReward - System.currentTimeMillis()
                    );

                    long minutes = remaining / 60000L;
                    long seconds = (remaining % 60000L) / 1000L;

                    return PlaceholderResult.value(
                            Component.literal(
                                    String.format("%02d:%02d", minutes, seconds)
                            )
                    );
                }
        );
    }
}

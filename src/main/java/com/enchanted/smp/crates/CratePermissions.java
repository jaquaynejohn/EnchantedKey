package com.enchanted.smp.crates;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

public final class CratePermissions {

    private CratePermissions() {}

    public static boolean canBroadcast(CommandSourceStack source) {
        if (source.hasPermission(2)) {
            return true;
        }

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }

        return LuckPermsBridge.hasPermission(
                player,
                "enchantedcrates.broadcast"
        );
    }
}

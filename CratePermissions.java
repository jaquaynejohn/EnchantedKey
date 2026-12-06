package com.enchanted.smp.crates;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class CratePermissions {

    private CratePermissions() {}

    public static boolean canBroadcast(CommandSourceStack source) {

        if (Commands.LEVEL_GAMEMASTERS.check(source.permissions())) {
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

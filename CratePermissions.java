package com.enchanted.smp.crates;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/**
 * Permission bridge.
 *
 * Operators with permission level 2 or higher are accepted by default.
 * If LuckPerms is installed, the named node is checked through its API.
 */
public final class CratePermissions {
    private CratePermissions() {}

    public static boolean canBroadcast(CommandSourceStack source) {
        if (source.hasPermission(2)) return true;
        if (!(source.getEntity() instanceof ServerPlayer player)) return false;
        return LuckPermsBridge.hasPermission(player, "enchantedcrates.broadcast");
    }
}

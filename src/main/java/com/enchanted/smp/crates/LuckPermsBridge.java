package com.enchanted.smp.crates;

import net.minecraft.server.level.ServerPlayer;

public final class LuckPermsBridge {

    private LuckPermsBridge() {}

    public static boolean hasPermission(
            ServerPlayer player,
            String permission
    ) {
        try {
            Class<?> provider = Class.forName(
                    "net.luckperms.api.LuckPermsProvider"
            );

            Object api = provider.getMethod("get").invoke(null);

            Object adapter = api.getClass()
                    .getMethod("getPlayerAdapter", Class.class)
                    .invoke(api, ServerPlayer.class);

            Object user = adapter.getClass()
                    .getMethod("getUser", Object.class)
                    .invoke(adapter, player);

            if (user == null) return false;

            Object cachedData = user.getClass()
                    .getMethod("getCachedData")
                    .invoke(user);

            Object permissionData = cachedData.getClass()
                    .getMethod("getPermissionData")
                    .invoke(cachedData);

            Object result = permissionData.getClass()
                    .getMethod("checkPermission", String.class)
                    .invoke(permissionData, permission);

            return Boolean.TRUE.equals(
                    result.getClass()
                            .getMethod("asBoolean")
                            .invoke(result)
            );

        } catch (Exception error) {
            EnchantedCrates.LOGGER.warn(
                    "LuckPerms check failed",
                    error
            );
            return false;
        }
    }
}

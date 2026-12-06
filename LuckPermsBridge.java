package com.enchanted.smp.crates;

import net.minecraft.server.level.ServerPlayer;

/**
 * Optional LuckPerms integration. Reflection keeps LuckPerms optional at runtime.
 * If LuckPerms is absent, only operators can use privileged commands.
 */
public final class LuckPermsBridge {
    private LuckPermsBridge() {}

    public static boolean hasPermission(ServerPlayer player, String permission) {
        try {
            Class<?> providerClass = Class.forName("net.luckperms.api.LuckPermsProvider");
            Object api = providerClass.getMethod("get").invoke(null);
            Object adapter = api.getClass()
                    .getMethod("getPlayerAdapter", Class.class)
                    .invoke(api, ServerPlayer.class);
            Object user = adapter.getClass()
                    .getMethod("getUser", Object.class)
                    .invoke(adapter, player);
            if (user == null) return false;

            Object cachedData = user.getClass().getMethod("getCachedData").invoke(user);
            Object permissionData = cachedData.getClass()
                    .getMethod("getPermissionData").invoke(cachedData);
            Object result = permissionData.getClass()
                    .getMethod("checkPermission", String.class)
                    .invoke(permissionData, permission);
            return Boolean.TRUE.equals(result.getClass().getMethod("asBoolean").invoke(result));
        } catch (ClassNotFoundException ignored) {
            return false;
        } catch (ReflectiveOperationException | LinkageError error) {
            EnchantedCrates.LOGGER.warn("LuckPerms permission check failed; denying access.", error);
            return false;
        }
    }
}


package com.enchanted.smp.crates;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

public final class CrateProtection {

    private CrateProtection() {}

    public static void registerEvents() {

        // Left-click: show reward preview.
        PlayerBlockBreakEvents.BEFORE.register(
                (level, player, pos, state, blockEntity) -> {
                    String world = level.dimension().toString();

                    CrateData.CrateLocation crate =
                            EnchantedCrates.getData().getPlacedCrate(
                                    world,
                                    pos.getX(),
                                    pos.getY(),
                                    pos.getZ()
                            );

                    if (crate == null) {
                        return true;
                    }

                    if (player instanceof ServerPlayer serverPlayer) {
                        CrateMenus.open(
                                serverPlayer,
                                crate.crateId,
                                true
                        );
                    }

                    return false;
                }
        );

        // Right-click: open crate menu.
        UseBlockCallback.EVENT.register(
                (player, level, hand, hitResult) -> {
                    if (!(level instanceof ServerLevel)) {
                        return InteractionResult.PASS;
                    }

                    var pos = hitResult.getBlockPos();

                    CrateData.CrateLocation crate =
                            EnchantedCrates.getData().getPlacedCrate(
                                    level.dimension().toString(),
                                    pos.getX(),
                                    pos.getY(),
                                    pos.getZ()
                            );

                    if (crate == null) {
                        return InteractionResult.PASS;
                    }

                    if (player instanceof ServerPlayer serverPlayer) {
                        CrateMenus.open(
                                serverPlayer,
                                crate.crateId,
                                false
                        );
                    }

                    return InteractionResult.SUCCESS;
                }
        );
    }
}

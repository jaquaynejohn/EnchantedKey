
package com.enchanted.smp.crates;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class CrateMenus {

    private CrateMenus() {}

    public static void open(
            ServerPlayer player,
            String crateId,
            boolean preview
    ) {
        CrateData.CrateDefinition definition =
                EnchantedCrates.getData().getCrates().get(crateId);

        if (definition == null) {
            player.sendSystemMessage(
                    Component.literal("That crate does not exist.")
            );
            return;
        }

        List<CrateReward> rewards =
                EnchantedCrates.getData().getRewards(crateId);

        int keys = EnchantedCrates.getData().getKeys(
                player.getUUID(),
                crateId
        );

        SimpleContainer container = new SimpleContainer(27);

        int slot = 0;

        for (CrateReward reward : rewards) {
            if (slot >= 26) {
                break;
            }

            Identifier itemId = Identifier.tryParse(reward.itemId);

            if (itemId == null) {
                continue;
            }

            var item = BuiltInRegistries.ITEM
                    .getOptional(itemId)
                    .orElse(null);

            if (item == null) {
                continue;
            }

            ItemStack stack = new ItemStack(item, reward.amount);

            if (reward.displayName != null
                    && !reward.displayName.isBlank()) {
                stack.set(
                        DataComponents.CUSTOM_NAME,
                        Component.literal(reward.displayName)
                );
            }

            container.setItem(slot++, stack);
        }

        if (!preview) {
            ItemStack openButton = new ItemStack(Items.TRIPWIRE_HOOK);

            openButton.set(
                    DataComponents.CUSTOM_NAME,
                    Component.literal("§6§lOPEN CRATE")
            );

            container.setItem(26, openButton);
        }

        String title = preview
                ? "Preview: " + definition.displayName
                : definition.displayName + " | Keys: " + keys;

        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, ignored) ->
                        new ReadOnlyCrateMenu(
                                containerId,
                                inventory,
                                container,
                                crateId,
                                preview
                        ),
                Component.literal(title)
        ));
    }

    private static void openCrate(
            ServerPlayer player,
            String crateId
    ) {
        CrateData data = EnchantedCrates.getData();

        List<CrateReward> rewards = data.getRewards(crateId);

        if (data.getKeys(player.getUUID(), crateId) < 1) {
            player.sendSystemMessage(
                    Component.literal("§cYou need a key to open this crate.")
            );
            return;
        }

        if (rewards.isEmpty()) {
            player.sendSystemMessage(
                    Component.literal("§cThis crate has no rewards yet.")
            );
            return;
        }

        List<CrateReward> validRewards = new ArrayList<>();
        double totalWeight = 0.0;

        for (CrateReward reward : rewards) {
            if (reward == null || !reward.isValid()) {
                continue;
            }

            Identifier itemId = Identifier.tryParse(reward.itemId);

            if (itemId == null
                    || BuiltInRegistries.ITEM.getOptional(itemId).isEmpty()) {
                continue;
            }

            validRewards.add(reward);
            totalWeight += reward.chance;
        }

        if (validRewards.isEmpty() || totalWeight <= 0.0) {
            player.sendSystemMessage(
                    Component.literal("§cThis crate has no valid rewards.")
            );
            return;
        }

        double roll = ThreadLocalRandom.current().nextDouble(totalWeight);
        double currentWeight = 0.0;
        CrateReward selected = validRewards.get(0);

        for (CrateReward reward : validRewards) {
            currentWeight += reward.chance;

            if (roll < currentWeight) {
                selected = reward;
                break;
            }
        }

        Identifier rewardId = Identifier.tryParse(selected.itemId);

        var item = BuiltInRegistries.ITEM
                .getOptional(rewardId)
                .orElse(null);

        if (item == null) {
            player.sendSystemMessage(
                    Component.literal("§cThat reward item is invalid.")
            );
            return;
        }

        if (!data.takeKeys(player.getUUID(), crateId, 1)) {
            player.sendSystemMessage(
                    Component.literal("§cYou do not have a key.")
            );
            return;
        }

        ItemStack rewardStack = new ItemStack(item, selected.amount);

        if (selected.displayName != null
                && !selected.displayName.isBlank()) {
            rewardStack.set(
                    DataComponents.CUSTOM_NAME,
                    Component.literal(selected.displayName)
            );
        }

        boolean added = player.getInventory().add(rewardStack);

        if (!added && !rewardStack.isEmpty()) {
            player.drop(
                    rewardStack,
                    false,
                    Entity.Prediction.DISALLOW
            );
        }

        player.sendSystemMessage(
                Component.literal(
                        "§6You opened " + crateId
                                + " and received "
                                + selected.displayName
                                + "!"
                )
        );
    }

    private static final class ReadOnlyCrateMenu
            extends ChestMenu {

        private final String crateId;
        private final boolean preview;

        ReadOnlyCrateMenu(
                int containerId,
                Inventory inventory,
                Container container,
                String crateId,
                boolean preview
        ) {
            super(
                    MenuType.GENERIC_9x3,
                    containerId,
                    inventory,
                    container,
                    3
            );

            this.crateId = crateId;
            this.preview = preview;
        }

        @Override
        public void clicked(
                int slotId,
                int button,
                ContainerInput input,
                Player player
        ) {
            if (preview || slotId != 26) {
                return;
            }

            if (player instanceof ServerPlayer serverPlayer) {
                openCrate(serverPlayer, crateId);
            }
        }

        @Override
        public ItemStack quickMoveStack(
                Player player,
                int slotIndex
        ) {
            return ItemStack.EMPTY;
        }
    }
}

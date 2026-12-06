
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
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.Container;

import java.util.List;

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

        for (int i = 0; i < Math.min(rewards.size(), 27); i++) {
            CrateReward reward = rewards.get(i);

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

            container.setItem(i, stack);
        }

        String title = preview
                ? "Preview: " + definition.displayName
                : definition.displayName + " | Keys: " + keys;

        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, ignored) ->
                        new ReadOnlyCrateMenu(
                                containerId,
                                inventory,
                                container
                        ),
                Component.literal(title)
        ));
    }

    private static final class ReadOnlyCrateMenu
            extends ChestMenu {

        ReadOnlyCrateMenu(
                int containerId,
                Inventory inventory,
                Container container
        ) {
            super(
                    MenuType.GENERIC_9x3,
                    containerId,
                    inventory,
                    container,
                    3
            );
        }

        @Override
        public void clicked(
                int slotId,
                int button,
                ClickType clickType,
                Player player
        ) {
            // Prevent all item movement in the display menu.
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

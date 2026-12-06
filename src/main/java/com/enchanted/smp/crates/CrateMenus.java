
package com.enchanted.smp.crates;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class CrateMenus {

    private static final Map<UUID, AnimationState> ANIMATIONS =
            new HashMap<>();

    private static boolean tickerRegistered = false;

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

            ItemStack stack = createRewardStack(reward);

            if (!stack.isEmpty()) {
                container.setItem(slot++, stack);
            }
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

    private static ItemStack createRewardStack(CrateReward reward) {
        if (reward == null || !reward.isValid()) {
            return ItemStack.EMPTY;
        }

        Identifier itemId = Identifier.tryParse(reward.itemId);

        if (itemId == null) {
            return ItemStack.EMPTY;
        }

        var item = BuiltInRegistries.ITEM
                .getOptional(itemId)
                .orElse(null);

        if (item == null) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = new ItemStack(item, reward.amount);

        String rewardName =
                reward.displayName != null && !reward.displayName.isBlank()
                        ? reward.displayName
                        : stack.getItem().getName(stack).getString();

        String rarityLabel =
                " [" + reward.getFormattedRarity().toUpperCase() + "]";

        stack.set(
                DataComponents.CUSTOM_NAME,
                Component.literal(rewardName + rarityLabel)
                        .withStyle(style ->
                                style.withColor(reward.getRarityTextColor())
                        )
        );

        return stack;
    }

    private static void registerTicker() {
        if (tickerRegistered) {
            return;
        }

        tickerRegistered = true;

        ServerTickEvents.END_SERVER_TICK.register(
                CrateMenus::tickAnimations
        );
    }

    private static void startOpening(
            ServerPlayer player,
            ReadOnlyCrateMenu menu
    ) {
        UUID playerId = player.getUUID();

        if (ANIMATIONS.containsKey(playerId)) {
            return;
        }

        CrateData data = EnchantedCrates.getData();

        List<CrateReward> rewards =
                data.getRewards(menu.crateId);

        if (data.getKeys(playerId, menu.crateId) < 1) {
            player.sendSystemMessage(
                    Component.literal("§cYou need a key to open this crate.")
            );
            return;
        }

        List<CrateReward> validRewards = new ArrayList<>();
        double totalWeight = 0.0;

        for (CrateReward reward : rewards) {
            if (reward == null || !reward.isValid()) {
                continue;
            }

            ItemStack stack = createRewardStack(reward);

            if (stack.isEmpty()) {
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

        if (!data.takeKeys(playerId, menu.crateId, 1)) {
            player.sendSystemMessage(
                    Component.literal("§cYou do not have a key.")
            );
            return;
        }

        menu.setOpening(true);

        menu.container.setItem(
                13,
                new ItemStack(Items.CLOCK)
        );

        menu.container.setItem(
                26,
                new ItemStack(Items.GLASS_PANE)
        );

        player.sendSystemMessage(
                Component.literal("§6Opening " + menu.crateId + "...")
        );

        ANIMATIONS.put(
                playerId,
                new AnimationState(
                        player,
                        menu,
                        selected,
                        validRewards
                )
        );

        registerTicker();
    }

    private static void tickAnimations(MinecraftServer server) {
        Iterator<Map.Entry<UUID, AnimationState>> iterator =
                ANIMATIONS.entrySet().iterator();

        while (iterator.hasNext()) {
            AnimationState animation = iterator.next().getValue();

            animation.ticks++;

            if (animation.ticks % 2 == 0
                    && animation.ticks < 40) {

                CrateReward randomReward =
                        animation.rewards.get(
                                ThreadLocalRandom.current().nextInt(
                                        animation.rewards.size()
                                )
                        );

                ItemStack rollingStack =
                        createRewardStack(randomReward);

                if (!rollingStack.isEmpty()) {
                    animation.menu.container.setItem(
                            13,
                            rollingStack
                    );
                }
            }

            if (animation.ticks >= 40) {
                ItemStack winningStack =
                        createRewardStack(animation.selected);

                animation.menu.container.setItem(
                        13,
                        winningStack.copy()
                );

                Component winMessage = Component.literal("CRATE OPENED! ")
                        .withStyle(style -> style.withColor(0xFFAA00))
                        .append(
                                Component.literal("You won ")
                                        .withStyle(style ->
                                                style.withColor(0xFFFF55)
                                        )
                        )
                        .append(
                                Component.literal(
                                        animation.selected.displayName
                                ).withStyle(style ->
                                        style.withColor(
                                                animation.selected
                                                        .getRarityTextColor()
                                        )
                                )
                        )
                        .append(
                                Component.literal(
                                        " [" + animation.selected
                                                .getFormattedRarity() + "]!"
                                ).withStyle(style ->
                                        style.withColor(
                                                animation.selected
                                                        .getRarityTextColor()
                                        )
                                )
                        );

                animation.player.sendSystemMessage(winMessage);

                boolean added = animation.player
                        .getInventory()
                        .add(winningStack);

                if (!added && !winningStack.isEmpty()) {
                    animation.player.drop(
                            winningStack,
                            false,
                            Prediction.SERVER_ONLY
                    );
                }

                animation.menu.setOpening(false);

                iterator.remove();
            }
        }
    }

    private static final class AnimationState {

        private final ServerPlayer player;
        private final ReadOnlyCrateMenu menu;
        private final CrateReward selected;
        private final List<CrateReward> rewards;

        private int ticks = 0;

        private AnimationState(
                ServerPlayer player,
                ReadOnlyCrateMenu menu,
                CrateReward selected,
                List<CrateReward> rewards
        ) {
            this.player = player;
            this.menu = menu;
            this.selected = selected;
            this.rewards = rewards;
        }
    }

    private static final class ReadOnlyCrateMenu
            extends ChestMenu {

        private final String crateId;
        private final boolean preview;
        private final SimpleContainer container;

        private boolean opening = false;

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
            this.container = (SimpleContainer) container;
        }

        private void setOpening(boolean opening) {
            this.opening = opening;
        }

        @Override
        public void clicked(
                int slotId,
                int button,
                ContainerInput input,
                Player player
        ) {
            if (preview || opening || slotId != 26) {
                return;
            }

            if (player instanceof ServerPlayer serverPlayer) {
                startOpening(serverPlayer, this);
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

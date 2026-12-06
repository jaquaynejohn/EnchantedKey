package com.enchanted.smp.crates;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class EnchantedCrates implements ModInitializer {

    public static final String MOD_ID = "enchantedcrates";

    public static final org.slf4j.Logger LOGGER =
            org.slf4j.LoggerFactory.getLogger(MOD_ID);

    private static final long RANDOM_KEY_INTERVAL =
            15L * 60L * 1000L;

    private static CrateData DATA;

    private static final Map<UUID, GiveawayAnimation> GIVEAWAYS =
            new HashMap<>();

    private EnchantedCrates() {}

    public static CrateData getData() {
        return DATA;
    }

    @Override
    public void onInitialize() {
        DATA = CrateData.load();

        // Register the TAB countdown placeholder
        RandomKeyPlaceholder.register();

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {
                    registerCommands(dispatcher);
                }
        );

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickGiveaways(server);
            tickRandomKeyRewards(server);
        });

        CrateRewardCommands.registerEvents();
        CrateProtection.registerEvents();

        LOGGER.info("EnchantedCrates initialized");
    }

    private static void tickRandomKeyRewards(MinecraftServer server) {
        long now = System.currentTimeMillis();

        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {

            UUID playerId = player.getUUID();

            long nextReward =
                    DATA.getNextRandomKeyTime(playerId);

            if (nextReward <= 0L) {
                DATA.setNextRandomKeyTime(
                        playerId,
                        now + RANDOM_KEY_INTERVAL
                );
                continue;
            }

            if (now < nextReward) {
                continue;
            }

            List<String> crateIds =
                    new ArrayList<>(DATA.getCrates().keySet());

            if (crateIds.isEmpty()) {
                continue;
            }

            String selectedCrate = crateIds.get(
                    ThreadLocalRandom.current().nextInt(
                            crateIds.size()
                    )
            );

            CrateData.CrateDefinition definition =
                    DATA.getCrates().get(selectedCrate);

            if (definition == null) {
                continue;
            }

            DATA.addKeys(playerId, selectedCrate, 1);

            DATA.setNextRandomKeyTime(
                    playerId,
                    now + RANDOM_KEY_INTERVAL
            );

            String crateName =
                    definition.displayName != null
                            && !definition.displayName.isBlank()
                            ? definition.displayName
                            : selectedCrate;

            player.connection.send(
                    new ClientboundSystemChatPacket(
                            Component.literal(
                                    "You received a "
                                            + crateName
                                            + " key!"
                            ).withStyle(
                                    ChatFormatting.GOLD,
                                    ChatFormatting.BOLD
                            ),
                            true
                    )
            );

            LOGGER.info(
                    "Gave random {} crate key to {}",
                    selectedCrate,
                    player.getGameProfile().name()
            );
        }
    }

    private static void registerCommands(
            CommandDispatcher<CommandSourceStack> dispatcher
    ) {
        registerBroadcast(dispatcher);
        registerCrateCommands(dispatcher);
        registerKeyAll(dispatcher);
    }

    private static void registerBroadcast(
            CommandDispatcher<CommandSourceStack> dispatcher
    ) {
        dispatcher.register(
                Commands.literal("hbc")
                        .then(Commands.argument(
                                "message",
                                StringArgumentType.greedyString()
                        ).executes(context -> {
                            CommandSourceStack source = context.getSource();

                            if (!CratePermissions.canBroadcast(source)) {
                                source.sendFailure(Component.literal(
                                        "You do not have permission to use /hbc."
                                ));
                                return 0;
                            }

                            String message = StringArgumentType.getString(
                                    context, "message"
                            ).trim();

                            if (message.isEmpty()) {
                                source.sendFailure(Component.literal(
                                        "Usage: /hbc <text>"
                                ));
                                return 0;
                            }

                            String sender =
                                    source.getEntity() instanceof ServerPlayer player
                                            ? player.getGameProfile().name()
                                            : "SERVER";

                            Broadcasts.send(source, sender, message);
                            return 1;
                        }))
        );
    }

    private static void registerKeyAll(
            CommandDispatcher<CommandSourceStack> dispatcher
    ) {
        dispatcher.register(
                Commands.literal("key")
                        .then(Commands.literal("all")
                                .executes(context -> {
                                    CommandSourceStack source =
                                            context.getSource();

                                    if (!CratePermissions.canManage(
                                            source,
                                            "enchantedcrates.key.all"
                                    )) {
                                        source.sendFailure(Component.literal(
                                                "You cannot start a crate giveaway."
                                        ));
                                        return 0;
                                    }

                                    MinecraftServer server =
                                            source.getServer();

                                    if (server.getPlayerList()
                                            .getPlayers().isEmpty()) {
                                        source.sendFailure(Component.literal(
                                                "There are no online players."
                                        ));
                                        return 0;
                                    }

                                    if (DATA.getCrates().isEmpty()) {
                                        source.sendFailure(Component.literal(
                                                "There are no crates configured."
                                        ));
                                        return 0;
                                    }

                                    int started = startGiveaway(server);

                                    if (started == 0) {
                                        source.sendFailure(Component.literal(
                                                "No crates have valid rewards."
                                        ));
                                        return 0;
                                    }

                                    source.sendSuccess(
                                            () -> Component.literal(
                                                    "Started a random crate giveaway for "
                                                            + started + " player(s)!"
                                            ).withStyle(ChatFormatting.GOLD),
                                            true
                                    );

                                    return started;
                                }))
        );
    }

    private static int startGiveaway(MinecraftServer server) {
        List<String> crateIds =
                new ArrayList<>(DATA.getCrates().keySet());

        int started = 0;

        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {

            if (GIVEAWAYS.containsKey(player.getUUID())) {
                continue;
            }

            List<CrateReward> availableRewards =
                    new ArrayList<>();

            List<String> availableCrates =
                    new ArrayList<>();

            for (String crateId : crateIds) {
                List<CrateReward> rewards =
                        DATA.getRewards(crateId);

                boolean hasValidReward = false;

                for (CrateReward reward : rewards) {
                    if (createGiveawayStack(reward) != null) {
                        hasValidReward = true;
                        break;
                    }
                }

                if (hasValidReward) {
                    availableCrates.add(crateId);
                }
            }

            if (availableCrates.isEmpty()) {
                continue;
            }

            String selectedCrate = availableCrates.get(
                    ThreadLocalRandom.current().nextInt(
                            availableCrates.size()
                    )
            );

            for (CrateReward reward :
                    DATA.getRewards(selectedCrate)) {
                if (createGiveawayStack(reward) != null) {
                    availableRewards.add(reward);
                }
            }

            if (availableRewards.isEmpty()) {
                continue;
            }

            CrateReward selectedReward =
                    availableRewards.get(
                            ThreadLocalRandom.current().nextInt(
                                    availableRewards.size()
                            )
                    );

            GIVEAWAYS.put(
                    player.getUUID(),
                    new GiveawayAnimation(
                            player,
                            selectedCrate,
                            selectedReward,
                            availableRewards
                    )
            );

            player.connection.send(
                    new ClientboundSetTitlesAnimationPacket(
                            0, 30, 10
                    )
            );

            player.connection.send(
                    new ClientboundSetTitleTextPacket(
                            Component.literal("CRATE GIVEAWAY")
                                    .withStyle(ChatFormatting.GOLD,
                                            ChatFormatting.BOLD)
                    )
            );

            player.connection.send(
                    new ClientboundSetSubtitleTextPacket(
                            Component.literal("Picking your random reward...")
                                    .withStyle(ChatFormatting.YELLOW)
                    )
            );

            started++;
        }

        return started;
    }

    private static ItemStack createGiveawayStack(
            CrateReward reward
    ) {
        if (reward == null || !reward.isValid()) {
            return null;
        }

        Identifier itemId = Identifier.tryParse(reward.itemId);

        if (itemId == null) {
            return null;
        }

        var item = BuiltInRegistries.ITEM
                .getOptional(itemId)
                .orElse(null);

        if (item == null) {
            return null;
        }

        ItemStack stack = new ItemStack(item, reward.amount);

        String name =
                reward.displayName != null
                        && !reward.displayName.isBlank()
                        ? reward.displayName
                        : stack.getItem().getName(stack).getString();

        stack.set(
                DataComponents.CUSTOM_NAME,
                Component.literal(
                        name + " [" + reward.getFormattedRarity().toUpperCase()
                                + "]"
                ).withStyle(style ->
                        style.withColor(reward.getRarityTextColor())
                )
        );

        return stack;
    }

    private static void tickGiveaways(MinecraftServer server) {
        Iterator<Map.Entry<UUID, GiveawayAnimation>> iterator =
                GIVEAWAYS.entrySet().iterator();

        while (iterator.hasNext()) {
            GiveawayAnimation animation =
                    iterator.next().getValue();

            if (animation.player.isRemoved()) {
                iterator.remove();
                continue;
            }

            animation.ticks++;

            if (animation.ticks % 2 == 0
                    && animation.ticks < 40) {

                CrateReward rollingReward =
                        animation.rewards.get(
                                ThreadLocalRandom.current().nextInt(
                                        animation.rewards.size()
                                )
                        );

                playerTitle(animation.player,
                        Component.literal(
                                rollingReward.displayName == null
                                        ? rollingReward.itemId
                                        : rollingReward.displayName
                        ).withStyle(style ->
                                style.withColor(
                                        rollingReward.getRarityTextColor()
                                )
                        )
                );

                playerSubtitle(animation.player,
                        Component.literal(
                                animation.crateId
                                        + " | "
                                        + rollingReward
                                                .getFormattedRarity()
                                                .toUpperCase()
                        ).withStyle(ChatFormatting.YELLOW)
                );
            }

            if (animation.ticks >= 40) {
                ItemStack winningStack =
                        createGiveawayStack(animation.selectedReward);

                if (winningStack == null) {
                    iterator.remove();
                    continue;
                }

                playerTitle(animation.player,
                        Component.literal("YOU WON!")
                                .withStyle(ChatFormatting.GOLD,
                                        ChatFormatting.BOLD)
                );

                playerSubtitle(animation.player,
                        Component.literal(
                                animation.selectedReward.displayName
                                        + " ["
                                        + animation.selectedReward
                                                .getFormattedRarity()
                                                .toUpperCase()
                                        + "]"
                        ).withStyle(style ->
                                style.withColor(
                                        animation.selectedReward
                                                .getRarityTextColor()
                                )
                        )
                );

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

                for (ServerPlayer online :
                        server.getPlayerList().getPlayers()) {
                    online.sendSystemMessage(
                            Component.literal(
                                    animation.player.getGameProfile().name()
                                            + " won "
                                            + animation.selectedReward.displayName
                                            + " from the "
                                            + animation.crateId
                                            + " crate!"
                            ).withStyle(ChatFormatting.GOLD)
                    );
                }

                iterator.remove();
            }
        }
    }

    private static void playerTitle(
            ServerPlayer player,
            Component component
    ) {
        player.connection.send(
                new ClientboundSetTitleTextPacket(component)
        );
    }

    private static void playerSubtitle(
            ServerPlayer player,
            Component component
    ) {
        player.connection.send(
                new ClientboundSetSubtitleTextPacket(component)
        );
    }

    private static final class GiveawayAnimation {

        private final ServerPlayer player;
        private final String crateId;
        private final CrateReward selectedReward;
        private final List<CrateReward> rewards;

        private int ticks;

        private GiveawayAnimation(
                ServerPlayer player,
                String crateId,
                CrateReward selectedReward,
                List<CrateReward> rewards
        ) {
            this.player = player;
            this.crateId = crateId;
            this.selectedReward = selectedReward;
            this.rewards = rewards;
            this.ticks = 0;
        }
    }

    private static void registerCrateCommands(
            CommandDispatcher<CommandSourceStack> dispatcher
    ) {
        var crate = Commands.literal("crate");

        crate.then(Commands.literal("help")
                .executes(context -> {
                    CommandSourceStack source = context.getSource();

                    source.sendSuccess(
                            () -> Component.literal("EnchantedCrates Commands")
                                    .withStyle(ChatFormatting.AQUA),
                            false
                    );

                    source.sendSuccess(
                            () -> Component.literal(
                                    "/crate create <id> <name> <shulker> <textcolor>"
                            ),
                            false
                    );

                    source.sendSuccess(
                            () -> Component.literal(
                                    "/crate list | delete <id> | keys"
                            ),
                            false
                    );

                    source.sendSuccess(
                            () -> Component.literal("/crate place <crate>"),
                            false
                    );

                    source.sendSuccess(
                            () -> Component.literal(
                                    "/crate key give/take <player> <crate> <amount>"
                            ),
                            false
                    );

                    source.sendSuccess(
                            () -> Component.literal("/key all"),
                            false
                    );

                    return 1;
                }));

        registerCreate(crate);
        registerList(crate);
        registerDelete(crate);
        registerKeys(crate);
        registerKeyGive(crate);
        registerKeyTake(crate);
        registerPlace(crate);

        dispatcher.register(crate);
    }

    private static void registerCreate(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> crate
    ) {
        var id = Commands.argument("id", StringArgumentType.word());
        var name = Commands.argument("name", StringArgumentType.string());
        var shulker = Commands.argument("shulker", StringArgumentType.word());
        var textColor = Commands.argument("textcolor", StringArgumentType.word());

        textColor.executes(context -> {
            CommandSourceStack source = context.getSource();

            if (!CratePermissions.canManage(
                    source, "enchantedcrates.create"
            )) {
                source.sendFailure(Component.literal(
                        "You cannot create crates."
                ));
                return 0;
            }

            String crateId = StringArgumentType.getString(context, "id");
            String crateName = StringArgumentType.getString(context, "name");
            String crateShulker = StringArgumentType.getString(context, "shulker");
            String crateTextColor = StringArgumentType.getString(
                    context, "textcolor"
            );

            if (!isValidColor(crateShulker)
                    || !isValidColor(crateTextColor)) {
                source.sendFailure(Component.literal(
                        "Invalid color. Use a Minecraft color name or HEX color."
                ));
                return 0;
            }

            if (!DATA.createCrate(
                    crateId,
                    crateName,
                    crateShulker,
                    crateTextColor
            )) {
                source.sendFailure(Component.literal(
                        "A crate with that ID already exists."
                ));
                return 0;
            }

            source.sendSuccess(
                    () -> Component.literal(
                            "Created crate: " + crateName
                    ).withStyle(ChatFormatting.GREEN),
                    true
            );

            return 1;
        });

        shulker.then(textColor);
        name.then(shulker);
        id.then(name);
        crate.then(Commands.literal("create").then(id));
    }

    private static void registerList(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> crate
    ) {
        crate.then(Commands.literal("list")
                .executes(context -> {
                    CommandSourceStack source = context.getSource();

                    Map<String, CrateData.CrateDefinition> crates =
                            DATA.getCrates();

                    source.sendSuccess(
                            () -> Component.literal(
                                    "Crates: " + crates.size()
                            ).withStyle(ChatFormatting.GOLD),
                            false
                    );

                    for (Map.Entry<String, CrateData.CrateDefinition> entry
                            : crates.entrySet()) {
                        source.sendSuccess(
                                () -> Component.literal(
                                        entry.getKey() + " - "
                                                + entry.getValue().displayName
                                ).withStyle(ChatFormatting.AQUA),
                                false
                        );
                    }

                    return 1;
                }));
    }

    private static void registerDelete(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> crate
    ) {
        var id = Commands.argument("id", StringArgumentType.word());

        id.executes(context -> {
            CommandSourceStack source = context.getSource();

            if (!CratePermissions.canManage(
                    source, "enchantedcrates.delete"
            )) {
                source.sendFailure(Component.literal(
                        "You cannot delete crates."
                ));
                return 0;
            }

            String crateId = StringArgumentType.getString(context, "id");

            if (!DATA.deleteCrate(crateId)) {
                source.sendFailure(Component.literal(
                        "That crate does not exist."
                ));
                return 0;
            }

            source.sendSuccess(
                    () -> Component.literal(
                            "Deleted crate " + crateId
                    ).withStyle(ChatFormatting.GREEN),
                    true
            );

            return 1;
        });

        crate.then(Commands.literal("delete").then(id));
    }

    private static void registerKeys(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> crate
    ) {
        crate.then(Commands.literal("keys")
                .executes(context -> {
                    ServerPlayer player =
                            context.getSource().getPlayerOrException();

                    Map<String, CrateData.CrateDefinition> crates =
                            DATA.getCrates();

                    player.sendSystemMessage(
                            Component.literal("Your crate keys:")
                                    .withStyle(ChatFormatting.GOLD)
                    );

                    for (String id : crates.keySet()) {
                        int amount = DATA.getKeys(player.getUUID(), id);

                        player.sendSystemMessage(
                                Component.literal(id + ": " + amount)
                                        .withStyle(ChatFormatting.AQUA)
                        );
                    }

                    return 1;
                }));
    }

    private static void registerKeyGive(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> crate
    ) {
        var target = Commands.argument("target", EntityArgument.player());
        var crateId = Commands.argument("crate", StringArgumentType.word());
        var amount = Commands.argument(
                "amount",
                IntegerArgumentType.integer(1, 1000000)
        );

        amount.executes(context -> {
            CommandSourceStack source = context.getSource();

            if (!CratePermissions.canManage(
                    source, "enchantedcrates.key.give"
            )) {
                source.sendFailure(Component.literal(
                        "You cannot give crate keys."
                ));
                return 0;
            }

            ServerPlayer player = EntityArgument.getPlayer(
                    context, "target"
            );

            String id = StringArgumentType.getString(context, "crate");
            int count = IntegerArgumentType.getInteger(context, "amount");

            if (!DATA.crateExists(id)) {
                source.sendFailure(Component.literal(
                        "That crate does not exist."
                ));
                return 0;
            }

            DATA.addKeys(player.getUUID(), id, count);

            source.sendSuccess(
                    () -> Component.literal(
                            "Gave " + count + " " + id
                                    + " key(s) to "
                                    + player.getGameProfile().name()
                    ).withStyle(ChatFormatting.GREEN),
                    true
            );

            player.sendSystemMessage(
                    Component.literal(
                            "You received " + count + " " + id + " key(s)!"
                    ).withStyle(ChatFormatting.GOLD)
            );

            return 1;
        });

        crateId.then(amount);
        target.then(crateId);

        crate.then(
                Commands.literal("key")
                        .then(Commands.literal("give").then(target))
        );
    }

    private static void registerKeyTake(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> crate
    ) {
        var target = Commands.argument("target", EntityArgument.player());
        var crateId = Commands.argument("crate", StringArgumentType.word());
        var amount = Commands.argument(
                "amount",
                IntegerArgumentType.integer(1, 1000000)
        );

        amount.executes(context -> {
            CommandSourceStack source = context.getSource();

            if (!CratePermissions.canManage(
                    source, "enchantedcrates.key.take"
            )) {
                source.sendFailure(Component.literal(
                        "You cannot take crate keys."
                ));
                return 0;
            }

            ServerPlayer player = EntityArgument.getPlayer(
                    context, "target"
            );

            String id = StringArgumentType.getString(context, "crate");
            int count = IntegerArgumentType.getInteger(context, "amount");

            if (!DATA.takeKeys(player.getUUID(), id, count)) {
                source.sendFailure(Component.literal(
                        "The crate does not exist or the player has insufficient keys."
                ));
                return 0;
            }

            source.sendSuccess(
                    () -> Component.literal(
                            "Removed " + count + " " + id
                                    + " key(s) from "
                                    + player.getGameProfile().name()
                    ).withStyle(ChatFormatting.GREEN),
                    true
            );

            return 1;
        });

        crateId.then(amount);
        target.then(crateId);

        crate.then(
                Commands.literal("key")
                        .then(Commands.literal("take").then(target))
        );
    }

    private static void registerPlace(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> crate
    ) {
        crate.then(Commands.literal("place")
                .then(Commands.argument(
                        "crate",
                        StringArgumentType.word()
                ).executes(context -> {
                    CommandSourceStack source = context.getSource();

                    if (!CratePermissions.canManage(
                            source, "enchantedcrates.place"
                    )) {
                        source.sendFailure(Component.literal(
                                "You cannot place crates."
                        ));
                        return 0;
                    }

                    ServerPlayer player = source.getPlayerOrException();

                    String crateId = StringArgumentType.getString(
                            context, "crate"
                    ).toLowerCase(Locale.ROOT);

                    CrateData.CrateDefinition definition =
                            DATA.getCrates().get(crateId);

                    if (definition == null) {
                        source.sendFailure(Component.literal(
                                "That crate does not exist."
                        ));
                        return 0;
                    }

                    String color = definition.shulkerColor
                            .toLowerCase(Locale.ROOT);

                    Identifier blockId = Identifier.tryParse(
                            "minecraft:" + color + "_shulker_box"
                    );

                    if (blockId == null) {
                        source.sendFailure(Component.literal(
                                "Invalid shulker color. Use a vanilla shulker color."
                        ));
                        return 0;
                    }

                    Block block = BuiltInRegistries.BLOCK
                            .getOptional(blockId)
                            .orElse(null);

                    if (!(block instanceof ShulkerBoxBlock)) {
                        source.sendFailure(Component.literal(
                                "That shulker color is not available."
                        ));
                        return 0;
                    }

                    BlockPos pos = player.blockPosition()
                            .relative(player.getDirection());

                    if (!player.level().getBlockState(pos).isAir()) {
                        source.sendFailure(Component.literal(
                                "There is already a block in the placement spot."
                        ));
                        return 0;
                    }

                    String world = player.level().dimension().toString();

                    if (DATA.getPlacedCrate(
                            world,
                            pos.getX(),
                            pos.getY(),
                            pos.getZ()
                    ) != null) {
                        source.sendFailure(Component.literal(
                                "A crate is already saved at that location."
                        ));
                        return 0;
                    }

                    if (!player.level().setBlock(
                            pos,
                            block.defaultBlockState(),
                            3
                    )) {
                        source.sendFailure(Component.literal(
                                "Could not place the crate."
                        ));
                        return 0;
                    }

                    if (!DATA.placeCrate(
                            crateId,
                            world,
                            pos.getX(),
                            pos.getY(),
                            pos.getZ()
                    )) {
                        player.level().setBlock(
                                pos,
                                Blocks.AIR.defaultBlockState(),
                                3
                        );

                        source.sendFailure(Component.literal(
                                "Could not save the crate location."
                        ));
                        return 0;
                    }

                    source.sendSuccess(
                            () -> Component.literal(
                                    "Placed " + definition.displayName
                                            + " at " + pos.getX()
                                            + ", " + pos.getY()
                                            + ", " + pos.getZ()
                            ).withStyle(ChatFormatting.GREEN),
                            true
                    );

                    return 1;
                })));
    }

    private static boolean isValidColor(String color) {
        return color.matches(
                "(?i)(#[0-9a-f]{6}|[0-9a-f]{6}|white|orange|magenta|light_blue|yellow|lime|pink|gray|light_gray|cyan|purple|blue|brown|green|red|black)"
        );
    }
        }

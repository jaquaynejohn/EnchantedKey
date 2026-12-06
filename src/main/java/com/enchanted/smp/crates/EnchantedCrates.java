
package com.enchanted.smp.crates;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.Locale;
import java.util.Map;

public final class EnchantedCrates implements ModInitializer {

    public static final String MOD_ID = "enchantedcrates";

    public static final org.slf4j.Logger LOGGER =
            org.slf4j.LoggerFactory.getLogger(MOD_ID);

    private static CrateData DATA;

    public static CrateData getData() {
        return DATA;
    }

    @Override
    public void onInitialize() {
        DATA = CrateData.load();

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) ->
                        registerCommands(dispatcher)
        );

        CrateRewardCommands.registerEvents();

        LOGGER.info("EnchantedCrates initialized");
    }

    private static void registerCommands(
            CommandDispatcher<CommandSourceStack> dispatcher
    ) {
        registerBroadcast(dispatcher);
        registerCrateCommands(dispatcher);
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
                            () -> Component.literal(
                                    "/crate place <crate>"
                            ),
                            false
                    );

                    source.sendSuccess(
                            () -> Component.literal(
                                    "/crate key give/take <player> <crate> <amount>"
                            ),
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

                    if (DATA.getPlacedCrate(
                            player.level().dimension().location().toString(),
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

                    String world = player.level()
                            .dimension()
                            .location()
                            .toString();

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

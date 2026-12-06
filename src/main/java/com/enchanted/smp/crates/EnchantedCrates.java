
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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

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

        LOGGER.info("EnchantedCrates initialized");
    }

    private static void registerCommands(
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
                                    context,
                                    "message"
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

        dispatcher.register(
                Commands.literal("crate")

                        .then(Commands.literal("help")
                                .executes(context -> {
                                    CommandSourceStack source =
                                            context.getSource();

                                    source.sendSuccess(
                                            () -> Component.literal(
                                                    "EnchantedCrates Commands"
                                            ).withStyle(ChatFormatting.AQUA),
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
                                                    "/crate key give/take <player> <crate> <amount>"
                                            ),
                                            false
                                    );

                                    return 1;
                                }))

                        .then(Commands.literal("create")
                                .then(Commands.argument(
                                        "id",
                                        StringArgumentType.word()
                                ).then(Commands.argument(
                                        "name",
                                        StringArgumentType.string()
                                ).then(Commands.argument(
                                        "shulker",
                                        StringArgumentType.word()
                                ).then(Commands.argument(
                                        "textcolor",
                                        StringArgumentType.word()
                                ).executes(context -> {

                                    CommandSourceStack source =
                                            context.getSource();

                                    if (!CratePermissions.canManage(
                                            source,
                                            "enchantedcrates.create"
                                    )) {
                                        source.sendFailure(Component.literal(
                                                "You cannot create crates."
                                        ));
                                        return 0;
                                    }

                                    String id = StringArgumentType.getString(
                                            context, "id"
                                    );

                                    String name = StringArgumentType.getString(
                                            context, "name"
                                    );

                                    String shulker = StringArgumentType.getString(
                                            context, "shulker"
                                    );

                                    String textColor =
                                            StringArgumentType.getString(
                                                    context, "textcolor"
                                            );

                                    if (!isValidColor(shulker)
                                            || !isValidColor(textColor)) {
                                        source.sendFailure(Component.literal(
                                                "Invalid color. Use a Minecraft color name or HEX color."
                                        ));
                                        return 0;
                                    }

                                    boolean created = DATA.createCrate(
                                            id,
                                            name,
                                            shulker,
                                            textColor
                                    );

                                    if (!created) {
                                        source.sendFailure(Component.literal(
                                                "A crate with that ID already exists."
                                        ));
                                        return 0;
                                    }

                                    source.sendSuccess(
                                            () -> Component.literal(
                                                    "Created crate: " + name
                                            ).withStyle(ChatFormatting.GREEN),
                                            true
                                    );

                                    return 1;
                                }))))))

                        .then(Commands.literal("list")
                                .executes(context -> {

                                    CommandSourceStack source =
                                            context.getSource();

                                    Map<String, CrateData.CrateDefinition> crates =
                                            DATA.getCrates();

                                    source.sendSuccess(
                                            () -> Component.literal(
                                                    "Crates: " + crates.size()
                                            ).withStyle(ChatFormatting.GOLD),
                                            false
                                    );

                                    for (String id : crates.keySet()) {
                                        CrateData.CrateDefinition crate =
                                                crates.get(id);

                                        source.sendSuccess(
                                                () -> Component.literal(
                                                        id + " - " + crate.displayName
                                                ).withStyle(ChatFormatting.AQUA),
                                                false
                                        );
                                    }

                                    return 1;
                                }))

                        .then(Commands.literal("delete")
                                .then(Commands.argument(
                                        "id",
                                        StringArgumentType.word()
                                ).executes(context -> {

                                    CommandSourceStack source =
                                            context.getSource();

                                    if (!CratePermissions.canManage(
                                            source,
                                            "enchantedcrates.delete"
                                    )) {
                                        source.sendFailure(Component.literal(
                                                "You cannot delete crates."
                                        ));
                                        return 0;
                                    }

                                    String id = StringArgumentType.getString(
                                            context, "id"
                                    );

                                    if (!DATA.deleteCrate(id)) {
                                        source.sendFailure(Component.literal(
                                                "That crate does not exist."
                                        ));
                                        return 0;
                                    }

                                    source.sendSuccess(
                                            () -> Component.literal(
                                                    "Deleted crate " + id
                                            ).withStyle(ChatFormatting.GREEN),
                                            true
                                    );

                                    return 1;
                                })))

                        .then(Commands.literal("keys")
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
                                        int amount = DATA.getKeys(
                                                player.getUUID(),
                                                id
                                        );

                                        player.sendSystemMessage(
                                                Component.literal(
                                                        id + ": " + amount
                                                ).withStyle(ChatFormatting.AQUA)
                                        );
                                    }

                                    return 1;
                                }))

                        .then(Commands.literal("key")
                                .then(Commands.literal("give")
                                        .then(Commands.argument(
                                                "target",
                                                EntityArgument.player()
                                        ).then(Commands.argument(
                                                "crate",
                                                StringArgumentType.word()
                                        ).then(Commands.argument(
                                                "amount",
                                                IntegerArgumentType.integer(1, 1000000)
                                        ).executes(context -> {

                                            CommandSourceStack source =
                                                    context.getSource();

                                            if (!CratePermissions.canManage(
                                                    source,
                                                    "enchantedcrates.key.give"
                                            )) {
                                                source.sendFailure(Component.literal(
                                                        "You cannot give crate keys."
                                                ));
                                                return 0;
                                            }

                                            ServerPlayer target =
                                                    EntityArgument.getPlayer(
                                                            context,
                                                            "target"
                                                    );

                                            String crate =
                                                    StringArgumentType.getString(
                                                            context, "crate"
                                                    );

                                            int amount =
                                                    IntegerArgumentType.getInteger(
                                                            context, "amount"
                                                    );

                                            if (!DATA.crateExists(crate)) {
                                                source.sendFailure(Component.literal(
                                                        "That crate does not exist."
                                                ));
                                                return 0;
                                            }

                                            DATA.addKeys(
                                                    target.getUUID(),
                                                    crate,
                                                    amount
                                            );

                                            source.sendSuccess(
                                                    () -> Component.literal(
                                                            "Gave " + amount
                                                                    + " " + crate
                                                                    + " key(s) to "
                                                                    + target.getGameProfile().name()
                                                    ).withStyle(ChatFormatting.GREEN),
                                                    true
                                            );

                                            target.sendSystemMessage(
                                                    Component.literal(
                                                            "You received " + amount
                                                                    + " " + crate
                                                                    + " key(s)!"
                                                    ).withStyle(ChatFormatting.GOLD)
                                            );

                                            return 1;
                                        }))))))

                                .then(Commands.literal("take")
                                        .then(Commands.argument(
                                                "target",
                                                EntityArgument.player()
                                        ).then(Commands.argument(
                                                "crate",
                                                StringArgumentType.word()
                                        ).then(Commands.argument(
                                                "amount",
                                                IntegerArgumentType.integer(1, 1000000)
                                        ).executes(context -> {

                                            CommandSourceStack source =
                                                    context.getSource();

                                            if (!CratePermissions.canManage(
                                                    source,
                                                    "enchantedcrates.key.take"
                                            )) {
                                                source.sendFailure(Component.literal(
                                                        "You cannot take crate keys."
                                                ));
                                                return 0;
                                            }

                                            ServerPlayer target =
                                                    EntityArgument.getPlayer(
                                                            context,
                                                            "target"
                                                    );

                                            String crate =
                                                    StringArgumentType.getString(
                                                            context, "crate"
                                                    );

                                            int amount =
                                                    IntegerArgumentType.getInteger(
                                                            context, "amount"
                                                    );

                                            if (!DATA.takeKeys(
                                                    target.getUUID(),
                                                    crate,
                                                    amount
                                            )) {
                                                source.sendFailure(Component.literal(
                                                        "The crate does not exist or the player has insufficient keys."
                                                ));
                                                return 0;
                                            }

                                            source.sendSuccess(
                                                    () -> Component.literal(
                                                            "Removed " + amount
                                                                    + " " + crate
                                                                    + " key(s) from "
                                                                    + target.getGameProfile().name()
                                                    ).withStyle(ChatFormatting.GREEN),
                                                    true
                                            );

                                            return 1;
                                        })))))))
        );
    }

    private static boolean isValidColor(String color) {
        return color.matches(
                "(?i)#?[0-9a-f]{6}|white|orange|magenta|light_blue|yellow|lime|pink|gray|light_gray|cyan|purple|blue|brown|green|red|black"
        );
    }
}

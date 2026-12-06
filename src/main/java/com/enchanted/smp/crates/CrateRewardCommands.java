
package com.enchanted.smp.crates;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class CrateRewardCommands {

    private CrateRewardCommands() {}

    public static void registerEvents() {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {
                    var root = Commands.literal("crate");
                    var reward = Commands.literal("reward");

                    var name = Commands.argument(
                            "name",
                            StringArgumentType.string()
                    ).executes(context -> {
                        CommandSourceStack source = context.getSource();

                        if (!CratePermissions.canManage(
                                source, "enchantedcrates.modify"
                        )) {
                            source.sendFailure(Component.literal(
                                    "You cannot modify crate rewards."
                            ));
                            return 0;
                        }

                        String crateId = StringArgumentType.getString(
                                context, "crate"
                        );
                        String itemId = StringArgumentType.getString(
                                context, "item"
                        );
                        int amount = IntegerArgumentType.getInteger(
                                context, "amount"
                        );
                        double chance = DoubleArgumentType.getDouble(
                                context, "chance"
                        );
                        String rarity = StringArgumentType.getString(
                                context, "rarity"
                        );
                        String displayName = StringArgumentType.getString(
                                context, "name"
                        );

                        CrateReward newReward = new CrateReward(
                                itemId,
                                displayName,
                                amount,
                                chance,
                                rarity,
                                ""
                        );

                        if (!EnchantedCrates.getData().addReward(
                                crateId, newReward
                        )) {
                            source.sendFailure(Component.literal(
                                    "Could not add reward. Check the crate ID and reward values."
                            ));
                            return 0;
                        }

                        source.sendSuccess(
                                () -> Component.literal(
                                        "Added " + displayName
                                                + " to " + crateId
                                                + " with " + chance + "% chance."
                                ).withStyle(ChatFormatting.GREEN),
                                true
                        );

                        return 1;
                    });

                    var rarity = Commands.argument(
                            "rarity",
                            StringArgumentType.word()
                    );
                    rarity.then(name);

                    var chance = Commands.argument(
                            "chance",
                            DoubleArgumentType.doubleArg(0.000001, 100.0)
                    );
                    chance.then(rarity);

                    var amount = Commands.argument(
                            "amount",
                            IntegerArgumentType.integer(1, 64)
                    );
                    amount.then(chance);

                    var item = Commands.argument(
                            "item",
                            StringArgumentType.word()
                    );
                    item.then(amount);

                    var crateId = Commands.argument(
                            "crate",
                            StringArgumentType.word()
                    );
                    crateId.then(item);

                    var add = Commands.literal("add");
                    add.then(crateId);

                    var remove = Commands.literal("remove")
                            .then(Commands.argument(
                                    "crate",
                                    StringArgumentType.word()
                            ).then(Commands.argument(
                                    "index",
                                    IntegerArgumentType.integer(1, 1000000)
                            ).executes(context -> {
                                CommandSourceStack source = context.getSource();

                                if (!CratePermissions.canManage(
                                        source, "enchantedcrates.modify"
                                )) {
                                    source.sendFailure(Component.literal(
                                            "You cannot modify crate rewards."
                                    ));
                                    return 0;
                                }

                                String id = StringArgumentType.getString(
                                        context, "crate"
                                );
                                int index = IntegerArgumentType.getInteger(
                                        context, "index"
                                );

                                if (!EnchantedCrates.getData().removeReward(
                                        id, index - 1
                                )) {
                                    source.sendFailure(Component.literal(
                                            "Reward not found. Use /crate reward list "
                                                    + id + " to see reward numbers."
                                    ));
                                    return 0;
                                }

                                source.sendSuccess(
                                        () -> Component.literal(
                                                "Removed reward " + index
                                                        + " from " + id
                                        ).withStyle(ChatFormatting.GREEN),
                                        true
                                );

                                return 1;
                            })));

                    var list = Commands.literal("list")
                            .then(Commands.argument(
                                    "crate",
                                    StringArgumentType.word()
                            ).executes(context -> {
                                CommandSourceStack source = context.getSource();

                                String id = StringArgumentType.getString(
                                        context, "crate"
                                );

                                if (!EnchantedCrates.getData().crateExists(id)) {
                                    source.sendFailure(Component.literal(
                                            "That crate does not exist."
                                    ));
                                    return 0;
                                }

                                var rewards = EnchantedCrates.getData()
                                        .getRewards(id);

                                source.sendSuccess(
                                        () -> Component.literal(
                                                "Rewards for " + id + ": "
                                                        + rewards.size()
                                        ).withStyle(ChatFormatting.GOLD),
                                        false
                                );

                                for (int i = 0; i < rewards.size(); i++) {
                                    CrateReward current = rewards.get(i);
                                    int number = i + 1;

                                    source.sendSuccess(
                                            () -> Component.literal(
                                                    number + ". "
                                                            + current.displayName
                                                            + " | " + current.itemId
                                                            + " x" + current.amount
                                                            + " | " + current.chance
                                                            + "% | " + current.rarity
                                            ).withStyle(ChatFormatting.AQUA),
                                            false
                                    );
                                }

                                return 1;
                            }));

                    reward.then(add);
                    reward.then(remove);
                    reward.then(list);
                    root.then(reward);

                    dispatcher.register(root);
                }
        );
    }
}

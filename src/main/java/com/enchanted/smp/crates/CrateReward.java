
package com.enchanted.smp.crates;

import net.minecraft.network.chat.TextColor;

public final class CrateReward {

    public String itemId;
    public String displayName;
    public int amount;
    public double chance;
    public String rarity;
    public String description;

    public CrateReward() {
    }

    public CrateReward(
            String itemId,
            String displayName,
            int amount,
            double chance,
            String rarity,
            String description
    ) {
        this.itemId = itemId;
        this.displayName = displayName;
        this.amount = amount;
        this.chance = chance;
        this.rarity = rarity;
        this.description = description;
    }

    public boolean isValid() {
        return itemId != null
                && !itemId.isBlank()
                && amount > 0
                && chance > 0.0
                && chance <= 100.0
                && rarity != null
                && !rarity.isBlank();
    }

    public String getRarityColor() {
        return switch (rarity.toLowerCase()) {
            case "common" -> "white";
            case "uncommon" -> "green";
            case "rare" -> "blue";
            case "epic" -> "light_purple";
            case "legendary" -> "gold";
            case "mythic" -> "red";
            default -> "gray";
        };
    }

    public int getRarityHex() {
        return switch (rarity.toLowerCase()) {
            case "common" -> 0xFFFFFF;
            case "uncommon" -> 0x55FF55;
            case "rare" -> 0x5555FF;
            case "epic" -> 0xAA00AA;
            case "legendary" -> 0xFFAA00;
            case "mythic" -> 0xFF3333;
            default -> 0xAAAAAA;
        };
    }

    public TextColor getRarityTextColor() {
        return TextColor.fromRgb(getRarityHex());
    }

    public String getFormattedRarity() {
        return rarity.substring(0, 1).toUpperCase()
                + rarity.substring(1).toLowerCase();
    }
}

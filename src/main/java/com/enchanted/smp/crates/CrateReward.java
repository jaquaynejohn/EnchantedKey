
package com.enchanted.smp.crates;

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
}

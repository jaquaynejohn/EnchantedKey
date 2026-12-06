
package com.enchanted.smp.crates;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CrateData {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .create();

    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("enchantedcrates/data.json");

    private final Map<String, CrateDefinition> crates =
            new LinkedHashMap<>();

    private final Map<String, Map<String, Integer>> playerKeys =
            new HashMap<>();

    private final Map<String, List<CrateReward>> rewards =
            new HashMap<>();

    public static CrateData load() {
        try {
            Files.createDirectories(FILE.getParent());

            if (Files.exists(FILE)) {
                try (Reader reader = Files.newBufferedReader(FILE)) {
                    CrateData data = GSON.fromJson(reader, CrateData.class);
                    return data == null ? new CrateData() : data;
                }
            }
        } catch (Exception error) {
            EnchantedCrates.LOGGER.error(
                    "Could not load crate data", error
            );
        }

        return new CrateData();
    }

    public synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());

            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(this, writer);
            }
        } catch (Exception error) {
            EnchantedCrates.LOGGER.error(
                    "Could not save crate data", error
            );
        }
    }

    public synchronized boolean createCrate(
            String id,
            String displayName,
            String shulkerColor,
            String textColor
    ) {
        String key = id.toLowerCase();

        if (crates.containsKey(key)) {
            return false;
        }

        crates.put(key, new CrateDefinition(
                key,
                displayName,
                shulkerColor,
                textColor
        ));

        rewards.put(key, new ArrayList<>());
        save();
        return true;
    }

    public synchronized boolean deleteCrate(String id) {
        String key = id.toLowerCase();

        if (crates.remove(key) == null) {
            return false;
        }

        rewards.remove(key);
        playerKeys.values().forEach(keys -> keys.remove(key));

        save();
        return true;
    }

    public synchronized boolean crateExists(String id) {
        return crates.containsKey(id.toLowerCase());
    }

    public synchronized Map<String, CrateDefinition> getCrates() {
        return new LinkedHashMap<>(crates);
    }

    public synchronized boolean addReward(
            String crateId,
            CrateReward reward
    ) {
        String key = crateId.toLowerCase();

        if (!crates.containsKey(key)
                || reward == null
                || !reward.isValid()) {
            return false;
        }

        rewards.computeIfAbsent(
                key,
                ignored -> new ArrayList<>()
        ).add(reward);

        save();
        return true;
    }

    public synchronized boolean removeReward(
            String crateId,
            int index
    ) {
        String key = crateId.toLowerCase();
        List<CrateReward> crateRewards = rewards.get(key);

        if (crateRewards == null
                || index < 0
                || index >= crateRewards.size()) {
            return false;
        }

        crateRewards.remove(index);
        save();
        return true;
    }

    public synchronized List<CrateReward> getRewards(String crateId) {
        List<CrateReward> crateRewards =
                rewards.get(crateId.toLowerCase());

        if (crateRewards == null) {
            return new ArrayList<>();
        }

        return new ArrayList<>(crateRewards);
    }

    public synchronized int getKeys(UUID player, String crateId) {
        Map<String, Integer> keys = playerKeys.get(player.toString());

        if (keys == null) {
            return 0;
        }

        return keys.getOrDefault(crateId.toLowerCase(), 0);
    }

    public synchronized void addKeys(
            UUID player,
            String crateId,
            int amount
    ) {
        if (amount <= 0 || !crateExists(crateId)) {
            return;
        }

        Map<String, Integer> keys = playerKeys.computeIfAbsent(
                player.toString(),
                ignored -> new HashMap<>()
        );

        String key = crateId.toLowerCase();

        keys.put(key, keys.getOrDefault(key, 0) + amount);
        save();
    }

    public synchronized boolean takeKeys(
            UUID player,
            String crateId,
            int amount
    ) {
        if (amount <= 0) {
            return false;
        }

        String playerId = player.toString();
        String key = crateId.toLowerCase();

        Map<String, Integer> keys = playerKeys.get(playerId);

        if (keys == null || keys.getOrDefault(key, 0) < amount) {
            return false;
        }

        int remaining = keys.get(key) - amount;

        if (remaining == 0) {
            keys.remove(key);
        } else {
            keys.put(key, remaining);
        }

        save();
        return true;
    }

    public static final class CrateDefinition {

        public String id;
        public String displayName;
        public String shulkerColor;
        public String textColor;

        public CrateDefinition(
                String id,
                String displayName,
                String shulkerColor,
                String textColor
        ) {
            this.id = id;
            this.displayName = displayName;
            this.shulkerColor = shulkerColor;
            this.textColor = textColor;
        }
    }
}

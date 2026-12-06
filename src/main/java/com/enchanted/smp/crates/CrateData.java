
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
import java.util.Locale;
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

    private final Map<String, CrateLocation> placedCrates =
            new LinkedHashMap<>();

    // Stores each player's next random key reward time in milliseconds.
    private final Map<String, Long> nextRandomKeyTimes =
            new HashMap<>();

    public static CrateData load() {
        try {
            Files.createDirectories(FILE.getParent());

            if (Files.exists(FILE)) {
                try (Reader reader = Files.newBufferedReader(FILE)) {
                    CrateData data = GSON.fromJson(reader, CrateData.class);

                    if (data == null) {
                        return new CrateData();
                    }

                    data.initializeMissingData();
                    return data;
                }
            }
        } catch (Exception error) {
            EnchantedCrates.LOGGER.error(
                    "Could not load crate data", error
            );
        }

        return new CrateData();
    }

    private void initializeMissingData() {
        if (nextRandomKeyTimes == null) {
            // Compatibility with older data files.
        }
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
        String key = id.toLowerCase(Locale.ROOT);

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
        String key = id.toLowerCase(Locale.ROOT);

        if (crates.remove(key) == null) {
            return false;
        }

        rewards.remove(key);
        playerKeys.values().forEach(keys -> keys.remove(key));

        placedCrates.entrySet().removeIf(
                entry -> entry.getValue().crateId.equals(key)
        );

        save();
        return true;
    }

    public synchronized boolean crateExists(String id) {
        return crates.containsKey(id.toLowerCase(Locale.ROOT));
    }

    public synchronized Map<String, CrateDefinition> getCrates() {
        return new LinkedHashMap<>(crates);
    }

    public synchronized boolean addReward(
            String crateId,
            CrateReward reward
    ) {
        String key = crateId.toLowerCase(Locale.ROOT);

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
        String key = crateId.toLowerCase(Locale.ROOT);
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
                rewards.get(crateId.toLowerCase(Locale.ROOT));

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

        return keys.getOrDefault(
                crateId.toLowerCase(Locale.ROOT), 0
        );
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

        String key = crateId.toLowerCase(Locale.ROOT);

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
        String key = crateId.toLowerCase(Locale.ROOT);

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

    // Get a player's next random key reward timestamp.
    public synchronized long getNextRandomKeyTime(UUID player) {
        if (nextRandomKeyTimes == null) {
            return 0L;
        }

        return nextRandomKeyTimes.getOrDefault(
                player.toString(), 0L
        );
    }

    // Save a player's next random key reward timestamp.
    public synchronized void setNextRandomKeyTime(
            UUID player,
            long timestamp
    ) {
        if (nextRandomKeyTimes == null) {
            return;
        }

        nextRandomKeyTimes.put(player.toString(), timestamp);
        save();
    }

    // Remove a player's saved random key timer.
    public synchronized void removeNextRandomKeyTime(UUID player) {
        if (nextRandomKeyTimes != null
                && nextRandomKeyTimes.remove(player.toString()) != null) {
            save();
        }
    }

    public synchronized boolean placeCrate(
            String crateId,
            String world,
            int x,
            int y,
            int z
    ) {
        String id = crateId.toLowerCase(Locale.ROOT);

        if (!crates.containsKey(id)
                || world == null
                || world.isBlank()) {
            return false;
        }

        String positionKey = getPositionKey(world, x, y, z);

        if (placedCrates.containsKey(positionKey)) {
            return false;
        }

        placedCrates.put(positionKey, new CrateLocation(
                id,
                world,
                x,
                y,
                z
        ));

        save();
        return true;
    }

    public synchronized boolean removePlacedCrate(
            String world,
            int x,
            int y,
            int z
    ) {
        String positionKey = getPositionKey(world, x, y, z);

        if (placedCrates.remove(positionKey) == null) {
            return false;
        }

        save();
        return true;
    }

    public synchronized CrateLocation getPlacedCrate(
            String world,
            int x,
            int y,
            int z
    ) {
        CrateLocation location = placedCrates.get(
                getPositionKey(world, x, y, z)
        );

        if (location == null) {
            return null;
        }

        return new CrateLocation(
                location.crateId,
                location.world,
                location.x,
                location.y,
                location.z
        );
    }

    public synchronized Map<String, CrateLocation> getPlacedCrates() {
        return new LinkedHashMap<>(placedCrates);
    }

    private static String getPositionKey(
            String world,
            int x,
            int y,
            int z
    ) {
        return world + ":" + x + ":" + y + ":" + z;
    }

    public static final class CrateLocation {

        public String crateId;
        public String world;
        public int x;
        public int y;
        public int z;

        public CrateLocation(
                String crateId,
                String world,
                int x,
                int y,
                int z
        ) {
            this.crateId = crateId;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
        }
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

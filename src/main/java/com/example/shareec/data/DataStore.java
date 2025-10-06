package com.example.shareec.data;

import com.example.shareec.ShareEnderChestPlugin;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ShareEnderChest データ管理クラス（完全安定版）
 * 一方向共有（shared_to / shared_from）構造 + OP自動管理対応
 */
public class DataStore {

    private final ShareEnderChestPlugin plugin;
    private final File dataFile;
    private final File adminFile;
    private FileConfiguration dataConfig;
    private FileConfiguration adminConfig;

    // メモリキャッシュ
    private final Map<UUID, List<UUID>> sharedToMap = new HashMap<>();
    private final Map<UUID, List<UUID>> sharedFromMap = new HashMap<>();
    private final Map<UUID, Boolean> enabledMap = new HashMap<>();
    private final Map<UUID, Integer> limitMap = new HashMap<>();

    public DataStore(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        adminFile = new File(plugin.getDataFolder(), "admins.yml");
        load();
    }

    // ===================================================
    // 初期化
    // ===================================================
    public void load() {
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        if (!dataFile.exists()) plugin.saveResource("data.yml", false);
        if (!adminFile.exists()) plugin.saveResource("admins.yml", false);

        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        adminConfig = YamlConfiguration.loadConfiguration(adminFile);

        loadPlayers();
    }

    private void loadPlayers() {
        sharedToMap.clear();
        sharedFromMap.clear();
        enabledMap.clear();
        limitMap.clear();

        if (dataConfig.getConfigurationSection("players") == null) return;

        for (String uuidStr : dataConfig.getConfigurationSection("players").getKeys(false)) {
            UUID uuid = UUID.fromString(uuidStr);

            List<UUID> toList = dataConfig.getStringList("players." + uuidStr + ".shared_to")
                    .stream().map(UUID::fromString).collect(Collectors.toList());
            List<UUID> fromList = dataConfig.getStringList("players." + uuidStr + ".shared_from")
                    .stream().map(UUID::fromString).collect(Collectors.toList());

            boolean enabled = dataConfig.getBoolean("players." + uuidStr + ".enabled", true);
            int limit = dataConfig.getInt("players." + uuidStr + ".limit",
                    plugin.getConfig().getInt("default_share_limit", 2));

            sharedToMap.put(uuid, toList);
            sharedFromMap.put(uuid, fromList);
            enabledMap.put(uuid, enabled);
            limitMap.put(uuid, limit);
        }

        plugin.getLogger().info("DataStore: " + sharedToMap.size() + " プレイヤーデータを読み込みました。");
    }

    // ===================================================
    // 保存
    // ===================================================
    public void saveAll() {
        for (UUID uuid : sharedToMap.keySet()) {
            savePlayer(uuid);
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("data.yml 保存中にエラー: " + e.getMessage());
        }
    }

    public void savePlayer(UUID uuid) {
        dataConfig.set("players." + uuid + ".shared_to",
                sharedToMap.getOrDefault(uuid, new ArrayList<>())
                        .stream().map(UUID::toString).toList());
        dataConfig.set("players." + uuid + ".shared_from",
                sharedFromMap.getOrDefault(uuid, new ArrayList<>())
                        .stream().map(UUID::toString).toList());
        dataConfig.set("players." + uuid + ".enabled",
                enabledMap.getOrDefault(uuid, true));
        dataConfig.set("players." + uuid + ".limit",
                limitMap.getOrDefault(uuid, plugin.getConfig().getInt("default_share_limit", 2)));

        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("プレイヤー " + uuid + " 保存中にエラー: " + e.getMessage());
        }
    }

    // ===================================================
    // 共有管理
    // ===================================================
    /** owner が target に共有を付与する */
    public void addSharedTo(UUID owner, UUID target) {
        sharedToMap.computeIfAbsent(owner, k -> new ArrayList<>());
        sharedFromMap.computeIfAbsent(target, k -> new ArrayList<>());

        if (!sharedToMap.get(owner).contains(target)) {
            sharedToMap.get(owner).add(target);
        }
        if (!sharedFromMap.get(target).contains(owner)) {
            sharedFromMap.get(target).add(owner);
        }

        savePlayer(owner);
        savePlayer(target);
    }

    /** owner → target の共有を削除 */
    public void removeSharedTo(UUID owner, UUID target) {
        List<UUID> to = sharedToMap.getOrDefault(owner, new ArrayList<>());
        List<UUID> from = sharedFromMap.getOrDefault(target, new ArrayList<>());
        to.remove(target);
        from.remove(owner);
        sharedToMap.put(owner, to);
        sharedFromMap.put(target, from);
        savePlayer(owner);
        savePlayer(target);
    }

    /** owner が共有しているプレイヤー一覧 */
    public List<UUID> getSharedTo(UUID owner) {
        return sharedToMap.getOrDefault(owner, new ArrayList<>());
    }

    /** uuid が他人から共有されているプレイヤー一覧 */
    public List<UUID> getSharedFrom(UUID uuid) {
        return sharedFromMap.getOrDefault(uuid, new ArrayList<>());
    }

    // ===================================================
    // オンオフ設定
    // ===================================================
    public boolean isEnabled(UUID uuid) {
        return enabledMap.getOrDefault(uuid, true);
    }

    public void setPlayerEnabled(UUID uuid, boolean state) {
        enabledMap.put(uuid, state);
        savePlayer(uuid);
    }

    // ===================================================
    // 共有上限管理
    // ===================================================
    public int getShareLimit(UUID uuid) {
        return limitMap.getOrDefault(uuid, plugin.getConfig().getInt("default_share_limit", 2));
    }

    public void setShareLimit(UUID uuid, int limit) {
        limitMap.put(uuid, limit);
        savePlayer(uuid);
    }

    // ===================================================
    // 管理者関連
    // ===================================================
    public List<String> getAdmins() {
        return adminConfig.getStringList("admins");
    }

    public boolean isAdmin(UUID uuid) {
        // admins.yml に登録 or OP の場合に管理者扱い
        if (getAdmins().contains(uuid.toString())) return true;
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        return player.isOp();
    }

    // ===================================================
    // 共有関係全削除
    // ===================================================
    public void clearAllShares() {
        sharedToMap.clear();
        sharedFromMap.clear();
        saveAll();
    }

    // ===================================================
    // 個別データ削除
    // ===================================================
    public void removePlayer(UUID uuid) {
        dataConfig.set("players." + uuid, null);
        sharedToMap.remove(uuid);
        sharedFromMap.remove(uuid);
        enabledMap.remove(uuid);
        limitMap.remove(uuid);
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("プレイヤーデータ削除中にエラー: " + e.getMessage());
        }
    }
}

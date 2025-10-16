package com.example.shareec.data;

import com.example.shareec.ShareEnderChestPlugin;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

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
    private final Map<UUID, Boolean> playerEnabledMap = new HashMap<>(); // ← 統一
    private final Map<UUID, Integer> limitMap = new HashMap<>();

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
        playerEnabledMap.clear();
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
            playerEnabledMap.put(uuid, enabled); // ← 修正済み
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
                playerEnabledMap.getOrDefault(uuid, true)); // ← 修正済み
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
    public boolean isPlayerEnabled(UUID uuid) {
        return playerEnabledMap.getOrDefault(uuid, false);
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
        playerEnabledMap.remove(uuid); // ← 修正済み
        limitMap.remove(uuid);
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("プレイヤーデータ削除中にエラー: " + e.getMessage());
        }
    }

    // ===================================================
    // 管理者が現在ONのプレイヤー一覧
    // ===================================================
    // ===== 有効プレイヤー一覧取得 =====
    public List<String> getEnabledPlayers() {
        List<String> enabled = new ArrayList<>();

        ConfigurationSection players = dataConfig.getConfigurationSection("players");
        if (players == null) return enabled;

        for (String key : players.getKeys(false)) {
            boolean enabledFlag = dataConfig.getBoolean("players." + key + ".enabled", false);
            if (enabledFlag) {
                String name = Bukkit.getOfflinePlayer(UUID.fromString(key)).getName();
                if (name != null) {
                    enabled.add(name);
                }
            }
        }

        return enabled;
    }

    // ===== プレイヤーのON/OFF設定を保存 =====
    public void setPlayerEnabled(UUID uuid, boolean enabled) {
        // メモリ上のデータを即時更新
        playerEnabledMap.put(uuid, enabled);

        // ファイルにも保存
        dataConfig.set("players." + uuid.toString() + ".enabled", enabled);
        savePlayer(uuid); // ← saveAll() より効率が良く、1人分だけ保存
    }

    // ===================================================
    // BAN系
    // ===================================================

    // ===== BAN管理 =====
    private final File banFile;
    private final FileConfiguration banConfig;
    private final Set<UUID> bannedPlayers = new HashSet<>();

    // ===================================================
    // BAN関連 
    // ===================================================
    public DataStore(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        adminFile = new File(plugin.getDataFolder(), "admins.yml");
        load();

        // 🔽 BANファイル初期化
        banFile = new File(plugin.getDataFolder(), "ban.yml");
        if (!banFile.exists()) {
            try {
                banFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("ban.yml の作成に失敗しました。");
            }
        }
        banConfig = YamlConfiguration.loadConfiguration(banFile);

        // 🔽 BANリスト読込
        if (banConfig.contains("banned")) {
            ConfigurationSection bannedSection = banConfig.getConfigurationSection("banned");
            if (bannedSection != null) {
                for (String key : bannedSection.getKeys(false)) {
                    try {
                        UUID uuid = UUID.fromString(key);
                        bannedPlayers.add(uuid);
                    } catch (IllegalArgumentException ignored) {}
                }
            }
        }
    }

    // ===== BAN操作 =====
    public void banPlayer(UUID uuid) {
        bannedPlayers.add(uuid);
        OfflinePlayer p = Bukkit.getOfflinePlayer(uuid);
        String name = (p != null && p.getName() != null) ? p.getName() : "unknown";

        // 📅 現在時刻をフォーマット
        String date = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());

        // 🔽 ban.yml に詳細保存
        banConfig.set("banned." + uuid + ".name", name);
        banConfig.set("banned." + uuid + ".uuid", uuid.toString());
        banConfig.set("banned." + uuid + ".date", date);

        saveBanList();
    }

    public void unbanPlayer(UUID uuid) {
        bannedPlayers.remove(uuid);
        banConfig.set("banned." + uuid.toString(), null);
        saveBanList();
    }

    public boolean isBanned(UUID uuid) {
        return bannedPlayers.contains(uuid);
    }

    public Set<UUID> getBannedPlayers() {
        return new HashSet<>(bannedPlayers);
    }

    // ===== BANリスト保存 =====
    private void saveBanList() {
        try {
            banConfig.save(banFile);
        } catch (IOException e) {
            plugin.getLogger().warning("ban.yml の保存に失敗しました: " + e.getMessage());
        }
    }

    // ===== BAN情報取得 =====
    public String getBanName(UUID uuid) {
        return banConfig.getString("banned." + uuid + ".name", "(不明)");
    }

    public String getBanDate(UUID uuid) {
        return banConfig.getString("banned." + uuid + ".date", "(不明)");
    }

}
package com.example.shareec;

import com.example.shareec.command.*;
import com.example.shareec.data.*;
import com.example.shareec.gui.UnifiedGui;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * ShareEnderChest メインプラグインクラス
 * Java 21 / UTF-8 / Paper 1.21 対応
 * 統合版（UnifiedGui）対応済み
 */
public final class ShareEnderChestPlugin extends JavaPlugin {

    private static ShareEnderChestPlugin instance;
    private DataStore dataStore;
    private LockService lockService;
    private UnifiedGui unifiedGui;
    private ShareCommand shareCommand; // ✅ GUIから参照される用にフィールド定義

    public static ShareEnderChestPlugin getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();
        getConfig().options().copyDefaults(true);

        getLogger().info("==========================================");
        getLogger().info(" ShareEnderChest v" + getDescription().getVersion());
        getLogger().info(" Running on Paper " + Bukkit.getBukkitVersion());
        getLogger().info(" Java: " + System.getProperty("java.version"));
        getLogger().info("==========================================");

        // データ系初期化
        this.dataStore = new DataStore(this);
        this.lockService = new LockService(this);

        // 統合GUI初期化（Listenerも内部登録される）
        this.unifiedGui = new UnifiedGui(this);

        // コマンド登録
        registerCommands();

        getLogger().info("✅ ShareEnderChest が正常に有効化されました。");
    }

    @Override
    public void onDisable() {
        if (lockService != null) lockService.releaseAllLocks();
        if (dataStore != null) dataStore.saveAll();
        getLogger().info("💾 ShareEnderChest の全データを保存しました。");
    }

    // --------------------------------
    // Getter
    // --------------------------------
    public DataStore getDataStore() {
        return dataStore;
    }

    public LockService getLockService() {
        return lockService;
    }

    public UnifiedGui getUnifiedGui() {
        return unifiedGui;
    }

    // ✅ GUIなどが使うgetterを追加
    public ShareCommand getShareCommand() {
        return shareCommand;
    }

    // --------------------------------
    // コマンド登録
    // --------------------------------
    private void registerCommands() {
        // ✅ shareCommand をフィールドに保持するよう修正
        this.shareCommand = new ShareCommand(this);
        getCommand("shareec").setExecutor(shareCommand);
        getCommand("shareec").setTabCompleter(shareCommand);
    }
}

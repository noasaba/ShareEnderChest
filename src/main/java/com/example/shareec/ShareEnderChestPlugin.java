package com.example.shareec;

import com.example.shareec.command.ShareCommand;
import com.example.shareec.data.*;
import com.example.shareec.gui.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import com.example.shareec.log.LogManager;
import com.example.shareec.log.ChestWatcher;

/**
 * ✅ ShareEnderChestPlugin
 * 統合エントリポイント。
 * - データ層（DataStore / LockService）
 * - GUI層（GuiFactory / GuiManager / GuiListener）
 * - 同期層（EnderChestSyncService）
 * - コマンド層（ShareCommand）
 */
public class ShareEnderChestPlugin extends JavaPlugin {

    private DataStore dataStore;
    private LockService lockService;
    private EnderChestSyncService syncService;
    private GuiFactory guiFactory;
    private GuiManager guiManager;
    private GuiListener guiListener;
    private ShareCommand shareCommand;
    private LogManager logManager;
    private ChestWatcher chestWatcher;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        // ====== ログ初期化 ======
        this.logManager = new LogManager(this);
        this.chestWatcher = new ChestWatcher(this, guiManager);
        getLogger().info("🧾 ログ機能と監視機能を初期化しました。");

        // ====== データ系 ======
        this.dataStore = new DataStore(this);
        this.lockService = new LockService(this);

        // ====== 同期・GUI系 ======
        this.syncService = new EnderChestSyncService(this, lockService);
        this.guiFactory = new GuiFactory(this, dataStore);
        this.guiManager = new GuiManager(this, guiFactory, dataStore, lockService, syncService);
        this.guiListener = new GuiListener(this, guiManager, syncService);

        // ✅ GUIリスナー登録
        getServer().getPluginManager().registerEvents(guiListener, this);

        // ====== コマンド登録 ======
        this.shareCommand = new ShareCommand(this);
        getCommand("shareec").setExecutor(shareCommand);
        getCommand("shareec").setTabCompleter(shareCommand); 

        getLogger().info("✅ ShareEnderChestPlugin が有効になりました。");

        // ====== ログ ===========
        this.logManager = new LogManager(this);
        getLogger().info("🧾 ログ機能を初期化しました。");

        logManager.log("=== ShareEnderChest 起動テストログ ===");

    }

    @Override
    public void onDisable() {
        if (syncService != null) syncService.unregisterAll();
        getLogger().info("🟥 ShareEnderChestPlugin が無効になりました。");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("status") && args[1].equalsIgnoreCase("openinv")) {
            showOpenInvStatus(sender);
            return true;
        }

        sender.sendMessage(ChatColor.YELLOW + "使用方法: /shareec status openinv");
        return true;
    }

    private void showOpenInvStatus(CommandSender sender) {
        boolean openInvDetected = false;
        boolean openInvEnabled = false;

        try {
            var plugin = getServer().getPluginManager().getPlugin("OpenInv");
            if (plugin != null) {
                openInvDetected = true;
                openInvEnabled = plugin.isEnabled();
            }
        } catch (Exception ignore) {}

        sender.sendMessage(ChatColor.AQUA + "==== ShareEnderChest 状態 ====");
        sender.sendMessage(ChatColor.GRAY + "OpenInv プラグイン: " + (openInvDetected
                ? (openInvEnabled ? ChatColor.GREEN + "有効 ✅" : ChatColor.RED + "無効 ❌")
                : ChatColor.RED + "見つかりません ❌"));
        sender.sendMessage(ChatColor.GRAY + "リアルタイム同期モード: " +
                (openInvEnabled ? ChatColor.GREEN + "OpenInv連携モード" : ChatColor.YELLOW + "ShareEC単独モード"));
        sender.sendMessage(ChatColor.AQUA + "===========================");
    }

    // ===== Getter =====
    public DataStore getDataStore() { return dataStore; }
    public LockService getLockService() { return lockService; }
    public GuiManager getGuiManager() { return guiManager; }
    public ShareCommand getShareCommand() { return shareCommand; }
    public LogManager getLogManager() { return logManager; }
    public ChestWatcher getChestWatcher() { return chestWatcher; }
}

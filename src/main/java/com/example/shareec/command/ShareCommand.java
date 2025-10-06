package com.example.shareec.command;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.data.DataStore;
import com.example.shareec.gui.UnifiedGui;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * /shareec コマンド
 * UnifiedGui対応 + openecサブコマンド（GUI専用）+ config GUI追加
 */
public class ShareCommand implements CommandExecutor, TabCompleter {

    private final ShareEnderChestPlugin plugin;
    private final DataStore data;
    private final UnifiedGui unifiedGui;
    private final Set<UUID> guiAuthorized = new HashSet<>(); // GUI経由許可フラグ

    public ShareCommand(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
        this.data = plugin.getDataStore();
        this.unifiedGui = plugin.getUnifiedGui();
    }

    /** GUIからのみコマンド実行を許可 */
    public void authorizeFromGui(UUID playerId) {
        guiAuthorized.add(playerId);
        Bukkit.getScheduler().runTaskLater(plugin, () -> guiAuthorized.remove(playerId), 40L); // 2秒でリセット
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "このコマンドはプレイヤーのみ使用できます。");
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add" -> handleAdd(player, args);
            case "remove" -> handleRemove(player, args);
            case "timelist" -> handleTimelist(player);
            case "on" -> handleToggle(player, true);
            case "off" -> handleToggle(player, false);
            case "config" -> handleConfig(player, args); // ✅ 新しい設定GUI呼び出し
            case "openec" -> handleOpenEc(player, args);
            case "help" -> sendHelp(player);
            default -> sendHelp(player);
        }
        return true;
    }

    // ===================================================
    // /shareec config [プレイヤー名]
    // ===================================================
    private void handleConfig(Player player, String[] args) {
        if (args.length == 1) {
            unifiedGui.openConfigGui(player);
        } else {
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
            if (target == null || !target.hasPlayedBefore()) {
                player.sendMessage(ChatColor.RED + "そのプレイヤーは存在しません。");
                return;
            }

            List<UUID> sharedTo = data.getSharedTo(player.getUniqueId());
            if (!sharedTo.contains(target.getUniqueId())) {
                player.sendMessage(ChatColor.RED + "そのプレイヤーとは共有していません。");
                return;
            }

            unifiedGui.openPlayerConfigGui(player, target.getUniqueId());
        }
    }

    // ===================================================
    // /shareec openec <プレイヤー>（GUI専用）
    // ===================================================
    private void handleOpenEc(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "使用方法: /shareec openec <プレイヤー>");
            return;
        }

        if (!guiAuthorized.contains(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "このコマンドはGUIからのみ使用できます。");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target == null || !target.hasPlayedBefore()) {
            player.sendMessage(ChatColor.RED + "そのプレイヤーは存在しません。");
            return;
        }

        unifiedGui.openMainGui(player, target.getUniqueId());
        player.sendMessage(ChatColor.GREEN + target.getName() + " のエンダーチェストを開きました。");
    }

    // ===================================================
    // /shareec add <プレイヤー>
    // ===================================================
    private void handleAdd(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "使用方法: /shareec add <プレイヤー>");
            return;
        }

        if (!plugin.getConfig().getBoolean("enabled")) {
            player.sendMessage(ChatColor.RED + "現在プラグインは無効化されています。");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        UUID uuid = player.getUniqueId();

        if (target == null || !target.hasPlayedBefore()) {
            player.sendMessage(ChatColor.RED + "そのプレイヤーは存在しません。");
            return;
        }

        List<UUID> sharedTo = data.getSharedTo(uuid);
        int limit = data.getShareLimit(uuid);

        if (sharedTo.contains(target.getUniqueId())) {
            player.sendMessage(ChatColor.YELLOW + "すでに " + target.getName() + " と共有しています。");
            return;
        }

        if (sharedTo.size() >= limit) {
            player.sendMessage(ChatColor.RED + "共有できる人数は最大 " + limit + " 人までです。");
            return;
        }

        data.addSharedTo(uuid, target.getUniqueId());
        player.sendMessage(ChatColor.GREEN + target.getName() + " とエンダーチェストを共有しました。");
    }

    // ===================================================
    // /shareec remove <プレイヤー>
    // ===================================================
    private void handleRemove(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "使用方法: /shareec remove <プレイヤー>");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        UUID uuid = player.getUniqueId();
        List<UUID> sharedTo = data.getSharedTo(uuid);

        if (!sharedTo.contains(target.getUniqueId())) {
            player.sendMessage(ChatColor.YELLOW + "そのプレイヤーとは共有していません。");
            return;
        }

        data.removeSharedTo(uuid, target.getUniqueId());
        player.sendMessage(ChatColor.RED + target.getName() + " との共有を解除しました。");

        // ✅ GUIが開いている場合、再描画
        unifiedGui.refreshConfigGui(player);
    }

    // ===================================================
    // /shareec timelist
    // ===================================================
    private void handleTimelist(Player player) {
        List<UUID> sharedTo = data.getSharedTo(player.getUniqueId());
        int limit = data.getShareLimit(player.getUniqueId());
        int remain = limit - sharedTo.size();

        player.sendMessage(ChatColor.AQUA + "===== 共有中のプレイヤー =====");
        if (sharedTo.isEmpty()) {
            player.sendMessage(ChatColor.GRAY + "共有中のプレイヤーはいません。");
        } else {
            for (UUID u : sharedTo) {
                player.sendMessage(ChatColor.GREEN + "- " + Bukkit.getOfflinePlayer(u).getName());
            }
        }
        player.sendMessage(ChatColor.YELLOW + "残り共有可能数: " + remain);
    }

    // ===================================================
    // /shareec on / off
    // ===================================================
    private void handleToggle(Player player, boolean state) {
        data.setPlayerEnabled(player.getUniqueId(), state);
        if (state)
            player.sendMessage(ChatColor.GREEN + "共有機能を有効化しました。");
        else
            player.sendMessage(ChatColor.RED + "共有機能を無効化しました。");
    }

    // ===================================================
    // ヘルプ
    // ===================================================
    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.AQUA + "========== ShareEnderChest ==========");
        player.sendMessage(ChatColor.YELLOW + "/shareec add <プレイヤー> §f- 共有を追加");
        player.sendMessage(ChatColor.YELLOW + "/shareec remove <プレイヤー> §f- 共有を解除");
        player.sendMessage(ChatColor.YELLOW + "/shareec timelist §f- 共有一覧を表示");
        player.sendMessage(ChatColor.YELLOW + "/shareec on/off §f- 機能のON/OFF");
        player.sendMessage(ChatColor.YELLOW + "/shareec config §f- 設定GUIを開く");
        player.sendMessage(ChatColor.YELLOW + "/shareec config <プレイヤー> §f- 詳細設定を開く");
        player.sendMessage(ChatColor.GRAY + "(※ /shareec openec はGUI専用コマンドです)");
    }

    // ===================================================
    // タブ補完
    // ===================================================
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) return Collections.emptyList();

        if (args.length == 1) {
            return List.of("add", "remove", "timelist", "on", "off", "config", "help");
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("config")) {
            List<UUID> sharedTo = data.getSharedTo(player.getUniqueId());
            List<String> names = new ArrayList<>();
            for (UUID id : sharedTo) {
                OfflinePlayer p = Bukkit.getOfflinePlayer(id);
                if (p.getName() != null) names.add(p.getName());
            }
            return names;
        }

        return Collections.emptyList();
    }
}

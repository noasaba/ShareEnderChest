package com.example.shareec.command;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.data.DataStore;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * 管理者用コマンド
 * /shareec admin [subcommand]
 * isOp() による自動管理者認識対応版
 */
public class AdminCommand implements CommandExecutor {

    private final ShareEnderChestPlugin plugin;
    private final DataStore data;

    public AdminCommand(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
        this.data = plugin.getDataStore();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // ===== 管理者判定 =====
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "プレイヤーのみ実行可能です。");
            return true;
        }

        if (!data.isAdmin(player.getUniqueId())) {
            sender.sendMessage(ChatColor.RED + "このコマンドを実行する権限がありません。");
            return true;
        }

        // ===== サブコマンド判定 =====
        if (args.length < 2) {
            sendAdminHelp(sender);
            return true;
        }

        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "time" -> handleSetLimit(sender, args);
            case "timelist" -> handleTimelist(sender, args);
            case "add" -> handleAdminAdd(sender, args);
            case "remove" -> handleAdminRemove(sender, args);
            case "on" -> handlePluginToggle(sender, true);
            case "off" -> handlePluginToggle(sender, false);
            default -> sendAdminHelp(sender);
        }
        return true;
    }

    // ===================================================
    //  /shareec admin time <数>
    // ===================================================
    private void handleSetLimit(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "使用方法: /shareec admin time <数>");
            return;
        }

        try {
            int limit = Integer.parseInt(args[2]);
            plugin.getConfig().set("default_share_limit", limit);
            plugin.saveConfig();
            sender.sendMessage(ChatColor.GREEN + "共有上限を " + limit + " に設定しました。");
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "数値を入力してください。");
        }
    }

    // ===================================================
    //  /shareec admin timelist <プレイヤー>
    // ===================================================
    private void handleTimelist(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "使用方法: /shareec admin timelist <プレイヤー>");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
        List<UUID> sharedTo = data.getSharedTo(target.getUniqueId());
        int limit = data.getShareLimit(target.getUniqueId());
        int remain = limit - sharedTo.size();

        sender.sendMessage(ChatColor.AQUA + target.getName() + " の共有状況:");
        if (sharedTo.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "（共有相手なし）");
        } else {
            for (UUID u : sharedTo) {
                sender.sendMessage(ChatColor.GREEN + "- " + Bukkit.getOfflinePlayer(u).getName());
            }
        }
        sender.sendMessage(ChatColor.YELLOW + "残り共有可能数: " + remain);
    }

    // ===================================================
    //  /shareec admin add <A> <B>
    // ===================================================
    private void handleAdminAdd(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(ChatColor.RED + "使用方法: /shareec admin add <A> <B>");
            return;
        }

        OfflinePlayer a = Bukkit.getOfflinePlayer(args[2]);
        OfflinePlayer b = Bukkit.getOfflinePlayer(args[3]);
        List<UUID> sharedTo = data.getSharedTo(a.getUniqueId());

        if (sharedTo.contains(b.getUniqueId())) {
            sender.sendMessage(ChatColor.YELLOW + a.getName() + " はすでに " + b.getName() + " に共有済みです。");
            return;
        }

        data.addSharedTo(a.getUniqueId(), b.getUniqueId());
        sender.sendMessage(ChatColor.GREEN + a.getName() + " のエンダーチェストを " + b.getName() + " に共有しました。");
    }

    // ===================================================
    //  /shareec admin remove <A> <B> or /shareec admin remove all
    // ===================================================
    private void handleAdminRemove(CommandSender sender, String[] args) {
        if (args.length == 3 && args[2].equalsIgnoreCase("all")) {
            data.clearAllShares();
            sender.sendMessage(ChatColor.RED + "すべての共有関係を削除しました。");
            return;
        }

        if (args.length < 4) {
            sender.sendMessage(ChatColor.RED + "使用方法: /shareec admin remove <A> <B>");
            return;
        }

        OfflinePlayer a = Bukkit.getOfflinePlayer(args[2]);
        OfflinePlayer b = Bukkit.getOfflinePlayer(args[3]);
        List<UUID> sharedTo = data.getSharedTo(a.getUniqueId());

        if (!sharedTo.contains(b.getUniqueId())) {
            sender.sendMessage(ChatColor.YELLOW + "共有関係が見つかりません。");
            return;
        }

        data.removeSharedTo(a.getUniqueId(), b.getUniqueId());
        sender.sendMessage(ChatColor.GREEN + a.getName() + " と " + b.getName() + " の共有を解除しました。");
    }

    // ===================================================
    //  /shareec admin on / off
    // ===================================================
    private void handlePluginToggle(CommandSender sender, boolean state) {
        plugin.getConfig().set("enabled", state);
        plugin.saveConfig();

        if (state)
            sender.sendMessage(ChatColor.GREEN + "ShareEnderChestを有効化しました。");
        else
            sender.sendMessage(ChatColor.RED + "ShareEnderChestを無効化しました。");
    }

    // ===================================================
    //  管理者ヘルプ
    // ===================================================
    private void sendAdminHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "========== 管理者コマンド ==========");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin time <数> §f- 共有上限を設定");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin timelist <プレイヤー> §f- 他人の共有状況を確認");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin add <A> <B> §f- 強制的に共有設定");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin remove <A> <B> §f- 強制的に共有解除");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin remove all §f- 全共有削除");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin on/off §f- プラグイン全体のON/OFF");
    }
}

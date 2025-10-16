package com.example.shareec.command;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.data.DataStore;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;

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
            case "status" -> handleStatus(sender, args);
            case "ban" -> handleBan(sender, args);
            case "unban" -> handleUnban(sender, args);
            case "banlist" -> handleBanList(sender);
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
    //  /shareec admin status
    //  /shareec admin status on|off <player>
    //  /shareec admin status openinv
    // ===================================================
    private void handleStatus(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player) || !player.hasPermission("shareec.admin")) {
            sender.sendMessage(ChatColor.RED + "このコマンドは管理者専用です。");
            return;
        }

        // ===== /shareec admin status =====
        if (args.length == 2) {
            List<String> enabledPlayers = plugin.getDataStore().getEnabledPlayers();
            if (enabledPlayers.isEmpty()) {
                sender.sendMessage(ChatColor.GRAY + "現在ONのプレイヤーはいません。");
                return;
            }

            sender.sendMessage(ChatColor.AQUA + "===== ShareEnderChest 有効プレイヤー一覧 =====");
            for (String name : enabledPlayers) {
                sender.sendMessage(ChatColor.GREEN + "- " + name);
            }
            sender.sendMessage(ChatColor.YELLOW + "（計 " + enabledPlayers.size() + " 名）");
            return;
        }

        // ===== /shareec admin status openinv =====
        if (args.length == 3 && args[2].equalsIgnoreCase("openinv")) {
            org.bukkit.plugin.Plugin openInvPlugin = plugin.getServer().getPluginManager().getPlugin("OpenInv");

            boolean found = openInvPlugin != null;
            boolean enabled = found && openInvPlugin.isEnabled();

            sender.sendMessage(ChatColor.AQUA + "==== ShareEnderChest 状態 ====");
            sender.sendMessage(ChatColor.GRAY + "OpenInv プラグイン: " +
                    (found ? (enabled ? ChatColor.GREEN + "有効 ✅" : ChatColor.RED + "無効 ❌")
                            : ChatColor.RED + "見つかりません ❌"));
            sender.sendMessage(ChatColor.GRAY + "リアルタイム同期モード: " +
                    (enabled ? ChatColor.GREEN + "OpenInv連携モード" : ChatColor.YELLOW + "ShareEC単独モード"));
            sender.sendMessage(ChatColor.AQUA + "===========================");
            return;
        }

        // ===== /shareec admin status on|off <player> =====
        if (args.length == 4 && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
            String subAction = args[2].toLowerCase(Locale.ROOT);
            String targetName = args[3];

            OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
            if (target == null || (target.getName() == null && !target.hasPlayedBefore())) {
                sender.sendMessage(ChatColor.RED + "そのプレイヤーは存在しません。");
                return;
            }

            boolean state = subAction.equals("on");
            plugin.getDataStore().setPlayerEnabled(target.getUniqueId(), state);

            sender.sendMessage(ChatColor.YELLOW + target.getName() + " のShareEnderChestを " + (state ? "ON" : "OFF") + " にしました。");

            if (!state && target.isOnline()) {
                Player online = target.getPlayer();
                if (online != null) {
                    plugin.getGuiManager().close(online);
                    online.closeInventory();
                    online.sendMessage(ChatColor.RED + "管理者によりShareEnderChest機能が無効化されました。");
                }
            }
            return;
        }

        sender.sendMessage(ChatColor.RED + "使用方法: /shareec admin status または /shareec admin status on|off <プレイヤー> または /shareec admin status openinv");
    }

    // ===================================================
    //  /shareec admin on / off
    // ===================================================
    private void handlePluginToggle(CommandSender sender, boolean state) {
        plugin.getConfig().set("enabled", state);
        plugin.saveConfig();

        if (state) {
            sender.sendMessage(ChatColor.GREEN + "ShareEnderChestを有効化しました。");
        } else {
            sender.sendMessage(ChatColor.RED + "ShareEnderChestを無効化しました。");

            // 🔒 全員のGUIを閉じて通常のエンダーチェスト状態に戻す
            for (Player p : Bukkit.getOnlinePlayers()) {
                plugin.getGuiManager().close(p);
                p.closeInventory();
                p.sendMessage(ChatColor.RED + "共有エンダーチェスト機能が一時的に無効化されました。");
            }
        }
    }

    // ===================================================
    //  /BANコマンド系
    // ===================================================
    // BANするコマンド
    private void handleBan(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "使用方法: /shareec admin ban <プレイヤー>");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
        UUID uuid = target.getUniqueId();

        if (plugin.getDataStore().isBanned(uuid)) {
            sender.sendMessage(ChatColor.YELLOW + target.getName() + " はすでにBANされています。");
            return;
        }

        plugin.getDataStore().banPlayer(uuid);
        plugin.getDataStore().setPlayerEnabled(uuid, false);

        sender.sendMessage(ChatColor.RED + target.getName() + " をBANしました。");

        Player online = target.getPlayer();
        if (online != null && online.isOnline()) {
            plugin.getGuiManager().close(online);
            online.closeInventory();
            online.sendMessage(ChatColor.RED + "あなたのShareEnderChest機能はBANされました。");
        }
    }

    // BAN解除
    private void handleUnban(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "使用方法: /shareec admin unban <プレイヤー>");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
        UUID uuid = target.getUniqueId();

        if (!plugin.getDataStore().isBanned(uuid)) {
            sender.sendMessage(ChatColor.YELLOW + target.getName() + " はBANされていません。");
            return;
        }

        plugin.getDataStore().unbanPlayer(uuid);
        sender.sendMessage(ChatColor.GREEN + target.getName() + " のBANを解除しました。");

        Player online = target.getPlayer();
        if (online != null && online.isOnline()) {
            online.sendMessage(ChatColor.GREEN + "あなたのShareEnderChest機能のBANが解除されました。");
        }
    }

    // ===================================================
    //  /shareec admin banlist
    // ===================================================
    private void handleBanList(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("このコマンドはプレイヤーのみ使用できます。");
            return;
        }

        Set<UUID> banned = plugin.getDataStore().getBannedPlayers();
        if (banned.isEmpty()) {
            player.sendMessage(ChatColor.GRAY + "BANされているプレイヤーはいません。");
            return;
        }

        player.sendMessage(ChatColor.RED + "===== BANリスト =====");

        for (UUID uuid : banned) {
            String name = plugin.getDataStore().getBanName(uuid);
            String date = plugin.getDataStore().getBanDate(uuid);

            // [unban] ボタンをクリックで解除コマンドを補完
            TextComponent unban = new TextComponent(ChatColor.YELLOW + "[unban]");
            unban.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/shareec admin unban " + name));
            unban.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    new ComponentBuilder("クリックで解除コマンドを入力").color(net.md_5.bungee.api.ChatColor.GRAY).create()));

            player.spigot().sendMessage(
                    new ComponentBuilder(ChatColor.GRAY + date + "  ")
                            .append(ChatColor.RED + name + "  ")
                            .append(unban)
                            .create()
            );
        }

        player.sendMessage(ChatColor.YELLOW + "（計 " + banned.size() + " 名）");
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

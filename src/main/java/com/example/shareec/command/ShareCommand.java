package com.example.shareec.command;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.data.DataStore;
import com.example.shareec.gui.GuiManager;
import org.bukkit.*;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import com.example.shareec.log.ChestWatcher;

import java.util.*;

/**
 * ✅ ShareCommand
 * UnifiedGui 廃止後の最新版。
 * /shareec add/remove/on/off/config/openec/timelist/help 対応。
 */
public class ShareCommand implements CommandExecutor, TabCompleter {

    private final ShareEnderChestPlugin plugin;
    private final DataStore data;
    private final GuiManager guiManager;
    private final Set<UUID> guiAuthorized = new HashSet<>();
    private final AdminCommand adminCommand;

    public ShareCommand(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
        this.data = plugin.getDataStore();
        this.guiManager = plugin.getGuiManager();
        this.adminCommand = new AdminCommand(plugin);
    }

    /** GUI経由でのみ使える専用許可 */
    public void authorizeFromGui(UUID playerId) {
        guiAuthorized.add(playerId);
        Bukkit.getScheduler().runTaskLater(plugin, () -> guiAuthorized.remove(playerId), 40L); // 2秒で削除
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "このコマンドはプレイヤー専用です。");
            return true;
        }

        // 🔒 BANチェック追加
        if (plugin.getDataStore().isBanned(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "あなたはShareEnderChest機能をBANされています！");
            player.sendMessage(ChatColor.GRAY + "管理者により機能が制限されています。");
            return true; // ここで処理を中断（コマンド拒否）
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        // 🔒 プラグイン全体が無効の場合（管理者以外は使用禁止）
        if (!plugin.getConfig().getBoolean("enabled", true)) {
            if (!(sender.hasPermission("shareec.admin") || sender.isOp())) {
                sender.sendMessage(ChatColor.RED + "現在ShareEnderChest機能は一時的に停止中です。");
                return true;
            }
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add" -> handleAdd(player, args);
            case "remove" -> handleRemove(player, args);
            case "timelist" -> handleTimelist(player);
            case "on" -> handleToggle(player, true);
            case "off" -> handleToggle(player, false);
            case "config" -> handleConfig(player, args);
            case "openec" -> handleOpenEc(player, args);
            case "help" -> sendHelp(player);

            default -> sendHelp(player);

            case "admin" -> {
                adminCommand.onCommand(sender, command, label, args);
                return true;
            }
        }
        return true;
    }

    // ===================================================
    // /shareec config [player]
    // ===================================================
    private void handleConfig(Player player, String[] args) {
        if (args.length == 1) {
            guiManager.openConfigFromCommand(player);
            return;
        }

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

        guiManager.openDetailFromConfig2(player, target.getUniqueId());
    }

    // ===================================================
    // /shareec openec <player>（GUI専用）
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

        guiManager.openMain(player, target.getUniqueId());
        player.sendMessage(ChatColor.GREEN + target.getName() + " のエンダーチェストを開きました。");
    }

    // ===================================================
    // /shareec add <player>
    // ===================================================
    private void handleAdd(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "使用方法: /shareec add <プレイヤー>");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target == null || !target.hasPlayedBefore()) {
            player.sendMessage(ChatColor.RED + "そのプレイヤーは存在しません。");
            return;
        }

        UUID uuid = player.getUniqueId();
        List<UUID> sharedTo = data.getSharedTo(uuid);
        int limit = data.getShareLimit(uuid);

        if (sharedTo.contains(target.getUniqueId())) {
            player.sendMessage(ChatColor.YELLOW + "すでに共有済みです。");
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
    // /shareec remove <player>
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
        guiManager.openConfig(player);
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

        if (state) {
            player.sendMessage(ChatColor.GREEN + "共有機能を有効化しました。");
        } else {
            player.sendMessage(ChatColor.RED + "共有機能を無効化しました。");
            // 🔒 自分のエンダーチェストを通常動作に戻す（同期解除）
            plugin.getGuiManager().close(player);
        }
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

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) return Collections.emptyList();

        boolean isAdmin = player.hasPermission("shareec.admin") || player.isOp();

        // 一般ユーザー補完
        if (args.length == 1) {
            List<String> base = new ArrayList<>(List.of("add", "remove", "timelist", "on", "off", "help", "config"));
            if (isAdmin) {
                base.add("admin");
                base.add("status");
            }
            return partial(base, args[0]);
        }

        // /shareec add <player>
        if (args.length == 2 && args[0].equalsIgnoreCase("add")) return onlinePlayers(args[1]);

        // /shareec remove <player>
        if (args.length == 2 && args[0].equalsIgnoreCase("remove")) return onlinePlayers(args[1]);

        // /shareec config <player>
        if (args.length == 2 && args[0].equalsIgnoreCase("config")) {
            List<UUID> sharedTo = data.getSharedTo(player.getUniqueId());
            List<String> names = new ArrayList<>();
            for (UUID id : sharedTo) {
                OfflinePlayer p = Bukkit.getOfflinePlayer(id);
                if (p.getName() != null) names.add(p.getName());
            }
            return partial(names, args[1]);
        }

        // ===== 管理者用補完 =====
        if (isAdmin && args[0].equalsIgnoreCase("admin")) {

            // /shareec admin
            if (args.length == 2) {
                return partial(List.of(
                        "help", "status", "on", "off", "ban", "unban", "banlist", "time", "timelist", "add", "remove"
                ), args[1]);
            }

            // /shareec admin status <sub>
            if (args.length == 3 && args[1].equalsIgnoreCase("status")) {
                return partial(List.of("openinv", "on", "off"), args[2]);
            }

            // /shareec admin status on|off <player>
            if (args.length == 4 && args[1].equalsIgnoreCase("status")
                    && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
                return onlinePlayers(args[3]);
            }

            // /shareec admin ban|unban <player>
            if (args.length == 3 && (args[1].equalsIgnoreCase("ban") || args[1].equalsIgnoreCase("unban"))) {
                return onlinePlayers(args[2]);
            }

            // ✅ /shareec admin timelist <player>
            if (args.length == 3 && args[1].equalsIgnoreCase("timelist")) {
                return onlinePlayers(args[2]);
            }
        }

        return Collections.emptyList();
    }

    /** 部分一致補完 */
    private List<String> partial(Collection<String> base, String arg) {
        return base.stream()
                .filter(s -> s.toLowerCase().startsWith(arg.toLowerCase()))
                .sorted()
                .toList();
    }

    /** オンラインプレイヤー一覧 */
    private List<String> onlinePlayers(String arg) {
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase().startsWith(arg.toLowerCase()))
                .sorted()
                .toList();
    }
}

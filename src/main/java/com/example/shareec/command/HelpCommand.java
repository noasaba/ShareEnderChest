package com.example.shareec.command;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * ShareEnderChest のヘルプ専用クラス。
 * 他のコマンドクラスからも呼び出し可能。
 */
public class HelpCommand {

    /**
     * 通常プレイヤー用ヘルプを表示
     */
    public static void sendPlayerHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "========== ShareEnderChest Help ==========");
        sender.sendMessage(ChatColor.YELLOW + "/shareec add <player1> [player2...] §f- プレイヤーを共有登録");
        sender.sendMessage(ChatColor.YELLOW + "/shareec remove <player1> [player2...] §f- 共有解除");
        sender.sendMessage(ChatColor.YELLOW + "/shareec timelist §f- 現在の共有状況を確認");
        sender.sendMessage(ChatColor.YELLOW + "/shareec on/off §f- 共有機能の有効/無効切替");
        sender.sendMessage(ChatColor.YELLOW + "/shareec settings §f- 設定GUIを開く");
        sender.sendMessage(ChatColor.YELLOW + "/shareec help §f- このヘルプを表示");
    }

    /**
     * 管理者用ヘルプを表示
     */
    public static void sendAdminHelp(CommandSender sender) {
        sendPlayerHelp(sender);
        sender.sendMessage("");
        sender.sendMessage(ChatColor.RED + "========== 管理者コマンド ==========");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin time <数> §f- 共有上限を設定");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin timelist <プレイヤー> §f- 他人の共有状況を確認");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin add <A> <B> §f- 強制的に共有設定");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin remove <A> <B> §f- 強制的に共有解除");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin remove all §f- 全共有削除");
        sender.sendMessage(ChatColor.YELLOW + "/shareec admin on/off §f- プラグインの有効/無効切替");
    }

    /**
     * 自動選択（管理者ならadmin版を表示）
     */
    public static void sendAuto(CommandSender sender) {
        if (sender instanceof Player player && player.hasPermission("shareec.admin")) {
            sendAdminHelp(sender);
        } else {
            sendPlayerHelp(sender);
        }
    }
}

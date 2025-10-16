package com.example.shareec.visual;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * 🎵 VisualSoundManager
 * エンダーチェスト開閉や切り替え時のサウンド制御専用クラス。
 * （旧 VisualEnderChestManager のサウンド部分のみ抽出）
 */
public class VisualSoundManager {

    /**
     * エンダーチェスト開く音を鳴らす
     */
    public void playOpenSound(Player player) {
        if (player == null || !player.isOnline()) return;
        player.getWorld().playSound(
                player.getLocation(),
                Sound.BLOCK_ENDER_CHEST_OPEN,
                0.35f,  // 音量控えめ
                1.0f
        );
    }

    /**
     * エンダーチェスト閉じる音を鳴らす（Esc閉じ含む）
     */
    public void playCloseSound(Player player) {
        if (player == null || !player.isOnline()) return;
        Bukkit.getScheduler().runTaskLater(
                Bukkit.getPluginManager().getPlugin("ShareEnderChest"),
                () -> {
                    if (player.isOnline()) {
                        player.getWorld().playSound(
                                player.getLocation(),
                                Sound.BLOCK_ENDER_CHEST_CLOSE,
                                0.35f,
                                1.0f
                        );
                    }
                },
                1L
        );
    }
}

package com.example.shareec.data;

import com.example.shareec.ShareEnderChestPlugin;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * OpenInvなどによる同時アクセスを防ぐロック制御クラス（共有閲覧許可版）
 */
public class LockService {

    private final ShareEnderChestPlugin plugin;

    // UUID単位の「編集中」ロック管理
    private final Set<UUID> editingPlayers = new HashSet<>();

    public LockService(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 指定プレイヤーが「編集中」か確認
     */
    public boolean isLocked(UUID uuid) {
        return editingPlayers.contains(uuid);
    }

    /**
     * ロックを試行（成功ならtrue）
     * - 共有閲覧は許可するが、同一プレイヤーが同時編集しようとすると拒否。
     */
    public synchronized boolean tryLock(UUID uuid) {
        if (editingPlayers.contains(uuid)) {
            return false;
        }
        editingPlayers.add(uuid);
        plugin.getLogger().fine("Lock acquired for " + uuid);
        return true;
    }

    /**
     * ロック解除
     */
    public synchronized void unlock(UUID uuid) {
        if (editingPlayers.remove(uuid)) {
            plugin.getLogger().fine("Lock released for " + uuid);
        }
    }

    /**
     * 全ロック解除（サーバー終了時）
     */
    public synchronized void releaseAllLocks() {
        editingPlayers.clear();
        plugin.getLogger().info("LockService: 全ロックを解除しました。");
    }

    /**
     * OpenInvとの競合検出（簡易）
     */
    public boolean isOpenInvActive(Player target) {
        return editingPlayers.contains(target.getUniqueId());
    }

    /**
     * デバッグ用：現在ロック中のUUIDを返す
     */
    public Set<UUID> getLockedPlayers() {
        return Collections.unmodifiableSet(editingPlayers);
    }
}

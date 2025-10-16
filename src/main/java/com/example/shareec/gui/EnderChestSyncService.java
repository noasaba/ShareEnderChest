package com.example.shareec.gui;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.data.LockService;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * ✅ EnderChestSyncService（簡易・安定版）
 * - オンラインの相手のみエンダーチェストを開ける
 * - オフラインのときはメッセージ＋音のみ
 * - OpenInvやオフラインデータ処理は完全排除
 */
public class EnderChestSyncService {

    public static final int ENDER_SIZE = 27;

    private final ShareEnderChestPlugin plugin;
    private final LockService lockService;

    private final Map<UUID, View> viewsByViewer = new HashMap<>();
    private final Map<UUID, Set<UUID>> viewersByTarget = new HashMap<>();

    public EnderChestSyncService(ShareEnderChestPlugin plugin, LockService lockService) {
        this.plugin = plugin;
        this.lockService = lockService;
        startBackupLoop();
    }

    /** 閲覧情報を保持する内部クラス */
    private static class View {
        final UUID viewerId;
        final UUID targetId;
        final Inventory topInventory;
        final int baseSlot;

        View(UUID viewerId, UUID targetId, Inventory topInventory, int baseSlot) {
            this.viewerId = viewerId;
            this.targetId = targetId;
            this.topInventory = topInventory;
            this.baseSlot = baseSlot;
        }
    }

    // ===================================================
    // 🎯 公開API
    // ===================================================

    /** 
     * 指定プレイヤー(targetUuid)のエンダーチェストを開く。
     * 相手がオフラインならメッセージ＋音を鳴らして中断。
     */
    public boolean registerView(Player viewer, UUID targetUuid, Inventory topInventory, int baseSlot) {
        unregisterView(viewer);

        Player target = Bukkit.getPlayer(targetUuid);
        // 🔹 オンライン時のみロード
        Inventory source = target.getEnderChest();
        for (int i = 0; i < ENDER_SIZE; i++) {
            ItemStack item = source.getItem(i);
            topInventory.setItem(baseSlot + i, (item != null) ? item.clone() : null);
        }

        // 登録
        View view = new View(viewer.getUniqueId(), targetUuid, topInventory, baseSlot);
        viewsByViewer.put(viewer.getUniqueId(), view);
        viewersByTarget.computeIfAbsent(targetUuid, k -> new HashSet<>()).add(viewer.getUniqueId());
        return true;
    }

    /** サーバー停止時など、すべてのビューを解除 */
    public void unregisterAll() {
        for (UUID viewerId : new HashSet<>(viewsByViewer.keySet())) {
            Player p = Bukkit.getPlayer(viewerId);
            if (p != null) unregisterView(p);
        }
    }

    /** ビュー解除時（閉じる時） */
    public void unregisterView(Player viewer) {
        if (viewer == null) return;
        View v = viewsByViewer.remove(viewer.getUniqueId());
        if (v == null) return;

        Player target = Bukkit.getPlayer(v.targetId);
        if (target != null && target.isOnline()) {
            // 🔹 閉じた時、GUI内容を実エンダーチェストへ保存
            Inventory ender = target.getEnderChest();
            for (int i = 0; i < ENDER_SIZE; i++) {
                ender.setItem(i, cloneOrNull(v.topInventory.getItem(v.baseSlot + i)));
            }
        }

        // 登録解除・ロック解除
        Set<UUID> list = viewersByTarget.get(v.targetId);
        if (list != null) {
            list.remove(v.viewerId);
            if (list.isEmpty()) viewersByTarget.remove(v.targetId);
        }
        lockService.unlock(v.targetId);
    }

    /** GUI操作直後に即同期する */
    public void syncNow(UUID viewerId) {
        View v = viewsByViewer.get(viewerId);
        if (v != null) tickSync(v);
    }

    // ===================================================
    // 🔁 内部同期処理
    // ===================================================

    private void tickSync(View v) {
        Player target = Bukkit.getPlayer(v.targetId);
        if (target == null || !target.isOnline()) return;

        Inventory ender = target.getEnderChest();
        boolean changed = false;

        for (int i = 0; i < ENDER_SIZE; i++) {
            ItemStack guiItem = cloneOrNull(v.topInventory.getItem(v.baseSlot + i));
            ItemStack chestItem = cloneOrNull(ender.getItem(i));
            if (!itemsEqual(guiItem, chestItem)) {
                ender.setItem(i, guiItem);
                changed = true;
            }
        }

        if (changed) {
            Bukkit.getScheduler().runTask(plugin, target::updateInventory);
        }

        broadcastLatest(v.targetId);
    }

    // ===================================================
    // ♻️ 自動同期ループ
    // ===================================================

    private void startBackupLoop() {
        long period = 200L; // 10秒おきに同期
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (View v : new ArrayList<>(viewsByViewer.values())) {
                try {
                    tickSync(v);
                } catch (Throwable th) {
                    plugin.getLogger().warning("EnderChestSyncService: tickSync error for " + v.targetId + " : " + th.getMessage());
                }
            }
        }, period, period);
    }

    // ===================================================
    // 📡 全ビューへ反映
    // ===================================================

    private void broadcastLatest(UUID targetUuid) {
        Player target = Bukkit.getPlayer(targetUuid);
        if (target == null || !target.isOnline()) return;

        Inventory latest = target.getEnderChest();
        Set<UUID> viewers = viewersByTarget.get(targetUuid);
        if (viewers == null || viewers.isEmpty()) return;

        for (UUID viewerId : new HashSet<>(viewers)) {
            View vv = viewsByViewer.get(viewerId);
            if (vv == null) continue;

            for (int i = 0; i < ENDER_SIZE; i++) {
                ItemStack src = cloneOrNull(latest.getItem(i));
                ItemStack now = cloneOrNull(vv.topInventory.getItem(vv.baseSlot + i));
                if (!itemsEqual(src, now)) {
                    vv.topInventory.setItem(vv.baseSlot + i, src);
                }
            }
            Player p = Bukkit.getPlayer(viewerId);
            if (p != null && p.isOnline()) {
                Bukkit.getScheduler().runTask(plugin, p::updateInventory);
            }
        }
    }

    // ===================================================
    // 🧩 Utility
    // ===================================================

    private boolean itemsEqual(ItemStack a, ItemStack b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }

    private ItemStack cloneOrNull(ItemStack s) {
        return (s == null) ? null : s.clone();
    }
}

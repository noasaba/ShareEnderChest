package com.example.shareec.log;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.gui.GuiManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * 📘 ChestWatcher
 * エンダーチェストの内容変化を監視し、
 * 取得 / 挿入 / 数量変化 / ダブルクリック / シフトクリックなどを検知してログ出力する。
 */
public class ChestWatcher {

    private final ShareEnderChestPlugin plugin;
    private final GuiManager manager;

    // 各プレイヤーのスナップショット (プレイヤーUUID → スロット状態)
    private final Map<UUID, Map<Integer, ItemStack>> snapshots = new HashMap<>();

    // GUIオープン時刻を記録（プレイヤーUUID→tick値）
    private final Map<UUID, Long> openTickMap = new HashMap<>();

    // 一時的にログ出力を止めるプレイヤー
    private final Set<UUID> temporarilyDisabled = new HashSet<>();

    public ChestWatcher(ShareEnderChestPlugin plugin, GuiManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    public void disableForTicks(Player player, long ticks) {
        UUID uuid = player.getUniqueId();
        temporarilyDisabled.add(uuid);
        Bukkit.getScheduler().runTaskLater(plugin, () -> temporarilyDisabled.remove(uuid), ticks);
    }

    // ============================================================
    // イベント連携用メソッド
    // ============================================================

    /** GUIオープン時：初期スナップショットを保存 */
    public void handleOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player player)) return;
        String title = ChatColor.stripColor(e.getView().getTitle());
        if (!title.contains("のエンダーチェスト")) return;

        // 開いたtickを記録
        openTickMap.put(player.getUniqueId(), player.getWorld().getFullTime());

        // 1tick遅らせて内容確定後にスナップショットを保存
        Bukkit.getScheduler().runTaskLater(plugin, () ->
                snapshots.put(player.getUniqueId(), cloneInventory(e.getView().getTopInventory())), 1L);
    }

    /** GUIクリック時：1tick後に差分を比較してログ出力 */
    public void handleClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;

        String title = ChatColor.stripColor(e.getView().getTitle());
        if (!title.contains("のエンダーチェスト")) return;

        Bukkit.getScheduler().runTaskLater(plugin, () ->
                compare(player, e.getView().getTopInventory(), title), 1L);
    }

    /** GUIクローズ時：監視データ削除 */
    public void handleClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player player)) return;
        snapshots.remove(player.getUniqueId());
        openTickMap.remove(player.getUniqueId());
    }

    // ============================================================
    // 差分比較メイン処理
    // ============================================================

    private void compare(Player player, Inventory top, String title) {
        UUID uuid = player.getUniqueId();

        // GUI種別チェック：「main」以外ではログ出さない
        String type = manager.getType(player);
        if (!"main".equalsIgnoreCase(type)) return;

        // 一時停止中ならスキップ
        if (temporarilyDisabled.contains(uuid)) return;

        if (!title.contains("のエンダーチェスト")) return;
        String targetName = title.replace("のエンダーチェスト", "");

        Map<Integer, ItemStack> before = snapshots.getOrDefault(uuid, new HashMap<>());
        Map<Integer, ItemStack> after = cloneInventory(top);

        // 開いてすぐ(3tick以内)は比較スキップ
        long nowTick = player.getWorld().getFullTime();
        long openTick = openTickMap.getOrDefault(uuid, 0L);
        if (nowTick - openTick <= 3) return;

        for (int i = 0; i < top.getSize(); i++) {
            ItemStack oldItem = before.get(i);
            ItemStack newItem = after.get(i);

            if (i < 9) continue; // GUIボタン帯は除外

            // 変化なし
            if ((oldItem == null && newItem == null) ||
                (oldItem != null && newItem != null && oldItem.isSimilar(newItem)
                        && oldItem.getAmount() == newItem.getAmount()))
                continue;

            // 自分自身の操作は無視
            if (player.getName().equalsIgnoreCase(targetName)) continue;

            // ✅ 日本語アイテム名の取得（サーバーのローカライズを利用）
            String oldName = getItemDisplayName(oldItem);
            String newName = getItemDisplayName(newItem);

            // ===== 取得 =====
            if (oldItem != null && newItem == null) {
                plugin.getLogManager().log("[" + player.getName() + "] は [" + targetName +
                        "] のエンダーチェストのスロット" + i + "番の [" +
                        oldName + "] を取得しました。");
                continue;
            }

            // ===== 挿入 =====
            if (oldItem == null && newItem != null) {
                plugin.getLogManager().log("[" + player.getName() + "] は [" + targetName +
                        "] のエンダーチェストのスロット" + i + "番に [" +
                        newName + "] を挿入しました。");
                continue;
            }

            // ===== 置き換え =====
            if (oldItem != null && newItem != null && !oldItem.isSimilar(newItem)) {
                plugin.getLogManager().log("[" + player.getName() + "] は [" + targetName +
                        "] のスロット" + i + "番を [" + oldName + "] から [" +
                        newName + "] に置き換えました。");
                continue;
            }

            // ===== 数量変化 =====
            if (oldItem != null && newItem != null && oldItem.isSimilar(newItem)) {
                int diff = newItem.getAmount() - oldItem.getAmount();
                if (diff > 0) {
                    plugin.getLogManager().log("[" + player.getName() + "] は [" + targetName +
                            "] のスロット" + i + "番の [" + newName + "] に " + diff +
                            "個追加し、合計" + newItem.getAmount() + "個になりました。");
                } else {
                    plugin.getLogManager().log("[" + player.getName() + "] は [" + targetName +
                            "] のスロット" + i + "番の [" + newName + "] から " + (-diff) +
                            "個取得し、合計" + newItem.getAmount() + "個になりました。");
                }
            }        
        }

        snapshots.put(uuid, after);
    }

    // ============================================================
    // 🧩 ヘルパー関数
    // ============================================================

    private Map<Integer, ItemStack> cloneInventory(Inventory inv) {
        Map<Integer, ItemStack> map = new HashMap<>();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item != null) map.put(i, item.clone());
        }
        return map;
    }

    private String getItemDisplayName(ItemStack item) {
        if (item == null) return "なし";
        try {
            String baseName = item.getI18NDisplayName();
            if (baseName == null || baseName.isEmpty()) {
                baseName = item.getType().name().toLowerCase(Locale.ROOT);
            }

            int amount = item.getAmount();
            boolean stackable = item.getMaxStackSize() > 1;

            // カスタム名がある場合
            if (item.getItemMeta() != null && item.getItemMeta().hasDisplayName()) {
                String custom = ChatColor.stripColor(item.getItemMeta().getDisplayName());
                if (stackable && amount > 1) {
                    return custom + "（" + baseName + "）×" + amount;
                } else {
                    return custom + "（" + baseName + "）";
                }
            }

            // 通常アイテム（スタックあり）
            if (stackable && amount > 1) {
                return baseName + "×" + amount;
            }

            // スタック不可 or 数量1
            return baseName;

        } catch (Throwable ignored) {
            return item.getType().name().toLowerCase(Locale.ROOT);
        }
    }
}

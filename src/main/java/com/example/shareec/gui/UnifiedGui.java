package com.example.shareec.gui;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.command.ShareCommand;
import com.example.shareec.data.DataStore;
import com.example.shareec.data.LockService;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.PluginManager;

import java.util.*;

/**
 * ✅ UnifiedGui
 * ShareEnderChestの全GUI・イベント・遷移処理を1ファイルに統合
 * （MainGui + Listener + GuiManagerの機能を一元管理）
 */
public class UnifiedGui implements Listener {

    private final ShareEnderChestPlugin plugin;
    private final DataStore data;
    private final LockService lockService;
    private final Map<UUID, String> openGuiMap = new HashMap<>();
    private final Map<UUID, Inventory> openInventoryMap = new HashMap<>();
    private final Map<UUID, UUID> targetMap = new HashMap<>();

    public UnifiedGui(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
        this.data = plugin.getDataStore();
        this.lockService = plugin.getLockService();

        // 自動登録
        PluginManager pm = plugin.getServer().getPluginManager();
        pm.registerEvents(this, plugin);
    }

    // ===================================================
    // 🎯 メインGUIを開く
    // ===================================================
    public void openMainGui(Player player, UUID target) {
        if (target == null) return;

        // ロック確認
        if (!target.equals(player.getUniqueId()) && !lockService.tryLock(target)) {
            player.sendMessage("§c他のプレイヤーが使用中です。");
            return;
        }

        Inventory inv = Bukkit.createInventory(null, 36, "§8" + Bukkit.getOfflinePlayer(target).getName() + "のエンダーチェスト");
        setupMainGui(inv, player, target);

        openGuiMap.put(player.getUniqueId(), "main");
        openInventoryMap.put(player.getUniqueId(), inv);
        targetMap.put(player.getUniqueId(), target);

        player.openInventory(inv);
    }

    // ===================================================
    // 🧱 GUI構築
    // ===================================================
    private void setupMainGui(Inventory inv, Player viewer, UUID targetUuid) {
        DataStore data = plugin.getDataStore();
        inv.clear();

        // 自分のエンダーチェスト
        ItemStack self = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta selfMeta = (SkullMeta) self.getItemMeta();
        selfMeta.setOwningPlayer(viewer);
        selfMeta.setDisplayName("§a自分のエンダーチェスト");
        selfMeta.setLore(List.of("§7クリックで自分のエンチェを表示"));
        self.setItemMeta(selfMeta);
        inv.setItem(0, self);

        // 共有相手
        List<UUID> sharedFrom = data.getSharedFrom(viewer.getUniqueId());
        int slot = 1;
        for (UUID sharedOwner : sharedFrom) {
            if (slot >= 6) break;
            OfflinePlayer sharedPlayer = Bukkit.getOfflinePlayer(sharedOwner);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skull = (SkullMeta) head.getItemMeta();
            skull.setOwningPlayer(sharedPlayer);
            skull.setDisplayName("§e" + sharedPlayer.getName() + "のエンダーチェスト");
            skull.setLore(List.of("§7クリックで開く"));
            head.setItemMeta(skull);
            inv.setItem(slot++, head);
        }

        // 設定ボタン
        ItemStack settings = new ItemStack(Material.NETHER_STAR);
        ItemMeta sMeta = settings.getItemMeta();
        sMeta.setDisplayName("§b設定を開く");
        sMeta.setLore(List.of("§7クリックで設定GUIを開く"));
        settings.setItemMeta(sMeta);
        inv.setItem(8, settings);

        // 空きスロット保護
        fillEmptySlots(inv);

        // エンダーチェスト内容コピー
        copyFromEnderChest(inv, targetUuid);
    }

    private void fillEmptySlots(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i) == null) {
                ItemStack glass = new ItemStack(Material.IRON_BARS);
                ItemMeta meta = glass.getItemMeta();
                meta.setDisplayName("§7使用不可スロット");
                glass.setItemMeta(meta);
                inv.setItem(i, glass);
            }
        }
    }

    private void copyFromEnderChest(Inventory inv, UUID target) {
        Player targetPlayer = Bukkit.getPlayer(target);
        Inventory enderInv = (targetPlayer != null && targetPlayer.isOnline())
                ? targetPlayer.getEnderChest()
                : Bukkit.createInventory(null, 27);

        for (int i = 0; i < 27; i++) {
            ItemStack item = enderInv.getItem(i);
            inv.setItem(9 + i, (item != null) ? item.clone() : null);
        }
    }

    // ===================================================
    // 🖱 クリックイベント
    // ===================================================
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        String guiType = openGuiMap.get(player.getUniqueId());
        if (guiType == null || !guiType.equals("main")) return;

        ItemStack item = e.getCurrentItem();
        int slot = e.getSlot();
        if (item == null || item.getType() == Material.AIR) return;

        // --- 1段目：完全固定 ---
        if (slot < 9) {
            e.setCancelled(true);
            e.setResult(Event.Result.DENY);

            // 🔒クリック後すぐにGUIの該当スロットを強制リセット
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Inventory inv = openInventoryMap.get(player.getUniqueId());
                if (inv != null) inv.setItem(slot, item);
                player.updateInventory();
            }, 1L);

            // --- ボタン処理 ---
            if (item.getType() == Material.NETHER_STAR) {
                player.sendMessage("§b設定画面は後で実装予定です。");
                return;
            }

            if (item.getType() == Material.PLAYER_HEAD) {
                SkullMeta skull = (SkullMeta) item.getItemMeta();
                if (skull == null || skull.getOwningPlayer() == null) return;
                UUID target = skull.getOwningPlayer().getUniqueId();
                UUID currentTarget = targetMap.get(player.getUniqueId());

                if (currentTarget != null && currentTarget.equals(target)) {
                    player.sendMessage(ChatColor.YELLOW + "すでに " + Bukkit.getOfflinePlayer(target).getName() + " のエンダーチェストを開いています。");
                    return;
                }

                // 🎵 エンダーチェスト開く音と動作
                player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 1.0f, 1.0f);
                player.swingMainHand();

                // 🧩 閉じずにGUIを差し替え
                Bukkit.getScheduler().runTask(plugin, () -> {
                    InventoryView view = player.getOpenInventory();
                    if (view == null) return;

                    Inventory newInv = Bukkit.createInventory(null, 36, "§8" + Bukkit.getOfflinePlayer(target).getName() + "のエンダーチェスト");
                    setupMainGui(newInv, player, target);

                    // 現在のインベントリに中身をコピー
                    view.getTopInventory().setContents(newInv.getContents());
                    player.updateInventory();

                    // 現在のターゲットを更新
                    targetMap.put(player.getUniqueId(), target);
                });
            }
            return;
        }

        // --- 2段目以降は通常操作可 ---
        e.setCancelled(false);
        UUID targetUuid = targetMap.get(player.getUniqueId());
        if (targetUuid == null) return;

        Bukkit.getScheduler().runTaskLater(plugin, () -> syncToTarget(player, targetUuid), 2L);
    }

    // ===================================================
    // 🧱 ドラッグ禁止（1段目）
    // ===================================================
    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        String guiType = openGuiMap.get(player.getUniqueId());
        if (guiType == null || !guiType.equals("main")) return;

        int minSlot = e.getInventorySlots().stream().min(Integer::compareTo).orElse(0);
        if (minSlot < 9) e.setCancelled(true);
    }

    // ===================================================
    // 📦 閉じた時の処理
    // ===================================================
    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player player)) return;
        UUID targetUuid = targetMap.get(player.getUniqueId());
        if (targetUuid == null) return;

        syncToTarget(player, targetUuid);
        lockService.unlock(targetUuid);
        openGuiMap.remove(player.getUniqueId());
        targetMap.remove(player.getUniqueId());
        openInventoryMap.remove(player.getUniqueId());
    }

    // ===================================================
    // 🚪 ログアウト時もロック解除
    // ===================================================
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player player = e.getPlayer();
        UUID targetUuid = targetMap.get(player.getUniqueId());
        if (targetUuid != null) lockService.unlock(targetUuid);
        openGuiMap.remove(player.getUniqueId());
        targetMap.remove(player.getUniqueId());
        openInventoryMap.remove(player.getUniqueId());
    }

    // ===================================================
    // 🧭 エンダーチェスト右クリック → GUIオープン
    // ===================================================
    @EventHandler
    public void onEnderChestInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player player = e.getPlayer();
        Block block = e.getClickedBlock();
        if (block == null || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (block.getType() != Material.ENDER_CHEST) return;

        if (!plugin.getConfig().getBoolean("enabled", true)) return;
        if (!data.isEnabled(player.getUniqueId())) return;

        e.setCancelled(true);
        openMainGui(player, player.getUniqueId());
    }

    // ===================================================
    // 💾 同期
    // ===================================================
    private void syncToTarget(Player viewer, UUID targetUuid) {
        Inventory inv = openInventoryMap.get(viewer.getUniqueId());
        if (inv == null) return;

        if (targetUuid.equals(viewer.getUniqueId())) {
            Inventory ender = viewer.getEnderChest();
            for (int i = 0; i < 27; i++) {
                ender.setItem(i, inv.getItem(9 + i));
            }
        } else {
            Player target = Bukkit.getPlayer(targetUuid);
            if (target != null && target.isOnline()) {
                Inventory ender = target.getEnderChest();
                for (int i = 0; i < 27; i++) {
                    ender.setItem(i, inv.getItem(9 + i));
                }
            }
        }
    }

    // ===================================================
    // ⚙ 設定GUI（自分の共有設定一覧）
    // ===================================================
    public void openConfigGui(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, "§8共有設定");
        List<UUID> sharedList = data.getSharedTo(player.getUniqueId());

        int slot = 0;
        for (UUID target : sharedList) {
            OfflinePlayer p = Bukkit.getOfflinePlayer(target);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(p);
            meta.setDisplayName("§e" + p.getName());
            meta.setLore(List.of("§7クリックで詳細設定を開く"));
            head.setItemMeta(meta);
            inv.setItem(slot++, head);
        }

        // 戻るボタン
        ItemStack door = new ItemStack(Material.OAK_DOOR);
        ItemMeta d = door.getItemMeta();
        d.setDisplayName("§c戻る");
        door.setItemMeta(d);
        inv.setItem(18, door);

        // 残りを鉄柵で保護
        for (int i = 0; i < 27; i++) {
            if (inv.getItem(i) == null) {
                ItemStack bar = new ItemStack(Material.IRON_BARS);
                ItemMeta b = bar.getItemMeta();
                b.setDisplayName("§7使用不可スロット");
                bar.setItemMeta(b);
                inv.setItem(i, bar);
            }
        }

        openGuiMap.put(player.getUniqueId(), "config");
        player.openInventory(inv);
    }

    // ===================================================
    // ⚙ 詳細設定GUI（プレイヤー単位）
    // ===================================================
    public void openPlayerConfigGui(Player player, UUID targetUuid) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetUuid);
        Inventory inv = Bukkit.createInventory(null, 27, "§8" + target.getName() + " の設定");

        // 戻るボタン
        ItemStack door = new ItemStack(Material.OAK_DOOR);
        ItemMeta d = door.getItemMeta();
        d.setDisplayName("§a戻る");
        door.setItemMeta(d);
        inv.setItem(18, door);

        // 削除ボタン
        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemMeta b = barrier.getItemMeta();
        b.setDisplayName("§c共有を解除");
        b.setLore(List.of("§7クリックで共有を解除"));
        barrier.setItemMeta(b);
        inv.setItem(26, barrier);

        // 鉄柵埋め
        for (int i = 0; i < 27; i++) {
            if (inv.getItem(i) == null) {
                ItemStack bar = new ItemStack(Material.IRON_BARS);
                ItemMeta m = bar.getItemMeta();
                m.setDisplayName("§7使用不可スロット");
                bar.setItemMeta(m);
                inv.setItem(i, bar);
            }
        }

        openGuiMap.put(player.getUniqueId(), "config_detail");
        targetMap.put(player.getUniqueId(), targetUuid);
        player.openInventory(inv);
    }

    // ===================================================
    // 🧩 設定GUIクリック処理
    // ===================================================
    @EventHandler
    public void onConfigClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        String gui = openGuiMap.get(player.getUniqueId());
        if (gui == null) return;

        ItemStack item = e.getCurrentItem();
        if (item == null) return;

        if (gui.equals("config")) {
            e.setCancelled(true);
            if (item.getType() == Material.OAK_DOOR) {
                player.closeInventory();
                openMainGui(player, player.getUniqueId());
                return;
            }
            if (item.getType() == Material.PLAYER_HEAD) {
                SkullMeta meta = (SkullMeta) item.getItemMeta();
                if (meta != null && meta.getOwningPlayer() != null) {
                    UUID target = meta.getOwningPlayer().getUniqueId();
                    openPlayerConfigGui(player, target);
                }
            }
        }

        if (gui.equals("config_detail")) {
            e.setCancelled(true);
            if (item.getType() == Material.OAK_DOOR) {
                openConfigGui(player);
                return;
            }
            if (item.getType() == Material.BARRIER) {
                UUID target = targetMap.get(player.getUniqueId());
                if (target != null) {
                    OfflinePlayer t = Bukkit.getOfflinePlayer(target);
                    // GUIから安全に削除コマンドを実行
                    ShareCommand cmd = plugin.getShareCommand();
                    cmd.authorizeFromGui(player.getUniqueId());
                    player.performCommand("shareec remove " + t.getName());
                    Bukkit.getScheduler().runTaskLater(plugin, () -> openConfigGui(player), 2L);
                }
            }
        }
    }

    // ===================================================
    // 🔁 設定GUI再描画
    // ===================================================
    public void refreshConfigGui(Player player) {
        if ("config".equals(openGuiMap.get(player.getUniqueId()))) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> openConfigGui(player), 1L);
        }
    }
}


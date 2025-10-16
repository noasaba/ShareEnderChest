package com.example.shareec.gui;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.command.ShareCommand;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import com.example.shareec.log.LogManager;
import java.util.Set;
import java.util.HashSet;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;
import com.example.shareec.log.ChestWatcher;
import com.example.shareec.visual.VisualSoundManager;


import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class GuiListener implements Listener {

    private final GuiManager manager;
    private final EnderChestSyncService sync;
    private final ShareEnderChestPlugin plugin;
    private final VisualSoundManager soundManager = new VisualSoundManager();

    // 🎨 プレイヤーヘッド選択状態を記録
    private final Map<UUID, Integer> selectedSlot = new HashMap<>();

    public GuiListener(ShareEnderChestPlugin plugin, GuiManager manager, EnderChestSyncService sync) {
        this.plugin = plugin;
        this.manager = manager;
        this.sync = sync;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        this.chestWatcher = new ChestWatcher(plugin, manager);
    }

    // 🔸 二重メッセージ防止用
    private final Map<UUID, Long> lastWarnTime = new HashMap<>();


    // =========================
    // 📦 クリックイベント処理
    // =========================

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        
        if (!(e.getWhoClicked() instanceof Player player)) return;
        String type = manager.getType(player);
        if (type.isEmpty()) return;

        ItemStack item = e.getCurrentItem();
        // item は null のことがある（空スロットクリックなど）
        // ここで即 return しない。同期トリガは必要なので下で拾う

        // ===== main =====
        if (type.equals("main")) {
            final int raw = e.getRawSlot();
            final int topSize = e.getView().getTopInventory().getSize();
            final boolean inTop = raw < topSize;
            final boolean isReserved = inTop && raw < 9; // 0..8 はGUIボタン帯

            if (isReserved) {
                // ボタン帯だけキャンセル
                e.setCancelled(true);

                // 設定ボタン
                if (item != null && item.getType() == Material.NETHER_STAR) {
                    manager.openConfig(player);
                    return;
                }
                // プレイヤーヘッド (ターゲット切替)
                if (item != null && item.getType() == Material.PLAYER_HEAD) {
                    SkullMeta sm = (SkullMeta) item.getItemMeta();
                    if (sm != null && sm.getOwningPlayer() != null) {
                        UUID targetId = sm.getOwningPlayer().getUniqueId();

                        // 🔸 1. 相手がプラグイン未登録 or 無効化状態
                        if (!plugin.getDataStore().isPlayerEnabled(targetId)) {
                            player.sendMessage(ChatColor.RED + sm.getOwningPlayer().getName() + " は現在プラグインをオフにしています。");
                            player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.5f, 1.0f); // ← カン音
                            return;
                        }

                        // 🔸 2. 相手がオフライン
                        Player target = Bukkit.getPlayer(targetId);
                        if (target == null || !target.isOnline()) {
                            player.sendMessage(ChatColor.RED + sm.getOwningPlayer().getName() + " は現在オフラインのため開けません。");
                            player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.5f,1.0f);
                            return;
                        }

                        // 🔹 3. オンラインなら開く
                        soundManager.playOpenSound(player);
                        manager.openMain(player, targetId);
                    }
                }
                return;
            }

            // それ以外（9番以降の上段 & 下段）は **キャンセルしない** ＝
            // バニラに移動処理をさせる。そのうえで、同 tick の最後に同期。
            Bukkit.getScheduler().runTask(plugin, () -> sync.syncNow(player.getUniqueId()));
            return;
        }

        // ===== config =====
        if (type.equals("config")) {
            e.setCancelled(true);
            if (item != null && item.getType() == Material.OAK_DOOR) {
                manager.openMain(player, player.getUniqueId());
                return;
            }
            if (item != null && item.getType() == Material.PLAYER_HEAD) {
                SkullMeta sm = (SkullMeta) item.getItemMeta();
                if (sm != null && sm.getOwningPlayer() != null) {
                    manager.openDetail(player, sm.getOwningPlayer().getUniqueId());
                }
            }
            return;
        }

        // ===== config2 =====
        if (type.equals("config2")) {
            e.setCancelled(true);
            if (item != null && item.getType() == Material.BARRIER) {
                player.closeInventory();
                manager.clearFromConfig2(player);
                return;
            }
            if (item != null && item.getType() == Material.PLAYER_HEAD) {
                SkullMeta sm = (SkullMeta) item.getItemMeta();
                if (sm != null && sm.getOwningPlayer() != null) {
                    UUID target = sm.getOwningPlayer().getUniqueId();
                    manager.markLastOpenedFromConfig2(player);
                    manager.openDetailFromConfig2(player, target);
                }
            }
            return;
        }

        // ===== detail =====
        if (type.equals("config_detail")) {
            e.setCancelled(true);
            if (item != null && item.getType() == Material.OAK_DOOR) {
                if (manager.wasOpenedFromConfig2(player)) {
                    manager.openConfigFromCommand(player);
                    manager.clearFromConfig2(player);
                } else {
                    manager.openConfig(player);
                }
                return;
            }
            if (item != null && item.getType() == Material.BARRIER) {
                UUID target = manager.getTarget(player);
                if (target != null) {
                    ShareCommand cmd = plugin.getShareCommand();
                    cmd.authorizeFromGui(player.getUniqueId());
                    player.performCommand("shareec remove " + plugin.getServer().getOfflinePlayer(target).getName());
                    if (manager.wasOpenedFromConfig2(player)) {
                        manager.openConfigFromCommand(player);
                        manager.clearFromConfig2(player);
                    } else {
                        manager.openConfig(player);
                    }
                }
            }
            return;
        }

        // ===== config_detail2 =====
        if (type.equals("config_detail2")) {
            e.setCancelled(true);
            if (item != null && item.getType() == Material.OAK_DOOR) {
                manager.openConfigFromCommand(player);
                manager.clearFromConfig2(player);
                return;
            }
            if (item != null && item.getType() == Material.BARRIER) {
                UUID target = manager.getTarget(player);
                if (target != null) {
                    ShareCommand cmd = plugin.getShareCommand();
                    cmd.authorizeFromGui(player.getUniqueId());
                    player.performCommand("shareec remove " + plugin.getServer().getOfflinePlayer(target).getName());
                    manager.openConfigFromCommand(player);
                    manager.clearFromConfig2(player);
                }
            }
        }
    }

    // =========================
    // 📦 インベントリを閉じたとき
    // =========================
    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        String type = manager.getType(p);

        // mainを閉じた場合のみ
        if (type.equals("main")) {
            // 🔊 Esc/tab閉じも含めて閉じる音を鳴らす
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline() && !p.getOpenInventory().getTitle().contains("のエンダーチェスト")) {
                    soundManager.playCloseSound(p);
                }
            }, 1L);
        }

        manager.close(p);
    }
    
    // =========================
    // 📦 ドラッグ操作
    // =========================
    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String type = manager.getType(p);
        if (!type.equals("main")) return;

        int topSize = e.getView().getTopInventory().getSize();

        // GUIボタン帯(0..8)に触るドラッグはキャンセル
        for (int raw : e.getRawSlots()) {
            if (raw < 9 && raw < topSize) {
                e.setCancelled(true);
                return;
            }
        }

        // それ以外は許可。結果が確定した次のtickで同期
        Bukkit.getScheduler().runTask(plugin, () -> sync.syncNow(p.getUniqueId()));
    }

    // =========================
    // 📦 エンダーチェスト右クリック時
    // =========================
    @EventHandler(ignoreCancelled = true)
    public void onRightClick(PlayerInteractEvent e) {
        // 右手のブロック右クリックのみ扱う
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;
        if (e.getClickedBlock().getType() != Material.ENDER_CHEST) return;

        Player p = e.getPlayer();

        boolean globalEnabled = plugin.getConfig().getBoolean("enabled", true);
        boolean personalEnabled = plugin.getDataStore().isPlayerEnabled(p.getUniqueId());

        // 🔒 全体OFFのとき
        if (!globalEnabled) {
            // 個人設定がONの人だけ警告（OFFの人は静かにバニラ動作）
            if (personalEnabled) {
                p.sendMessage(ChatColor.RED + "現在、ShareEnderChest機能は無効化されています。");
            }
            return; // バニラの動作に任せる
        }

        // 自分がOFFならバニラのエンダーチェストをそのまま開かせる（キャンセルしない）
        if (!plugin.getDataStore().isPlayerEnabled(p.getUniqueId())) {
            return; // 何もしない＝バニラの開閉挙動に任せる
        }

        // 自分がONのときだけバニラを止めて、ShareECのGUIを開く
        e.setCancelled(true);
        
        // 👇 開く音（周囲にも聞こえる）
        soundManager.playOpenSound(p);

        manager.openMain(p, p.getUniqueId());
    }

    // ============================================================
    // 🔊 共通サウンドヘルパー
    // ============================================================
    private void playChestSound(Player player, Sound sound) {
        // 半径16ブロック以内の全プレイヤーに聞こえる音
        player.getWorld().playSound(
            player.getLocation(),
            sound,
            0.5f,  // 🔉 音量
            1.0f   // ピッチ標準
        );
    }

    // =========================
    // 🎨 ヘッド装飾ユーティリティ
    // =========================
    private ItemStack highlightHead(ItemStack head) {
        ItemStack glass = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        meta.setDisplayName("§a選択中");
        glass.setItemMeta(meta);
        return glass;
    }

    private ItemStack restoreHead(ItemStack current) {
        return new ItemStack(Material.AIR);
    }

    // =========================
    // ログ関係
    // =========================
    // フィールド
    private final ChestWatcher chestWatcher;

    // イベントに追加
    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent e) {
        chestWatcher.handleOpen(e);
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        chestWatcher.handleClick(e);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        chestWatcher.handleClose(e);
    }

}

package com.example.shareec.gui;

import com.example.shareec.data.DataStore;
import com.example.shareec.ShareEnderChestPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.UUID;

public class GuiFactory {

    private final ShareEnderChestPlugin plugin;
    private final DataStore data;

    public GuiFactory(ShareEnderChestPlugin plugin, DataStore data) {
        this.plugin = plugin;
        this.data = data;
    }

    // ===== メインGUI（36スロット） =====
    public Inventory createMain(Player viewer, UUID targetUuid) {
        Inventory inv = Bukkit.createInventory(null, 36, "§8" + Bukkit.getOfflinePlayer(targetUuid).getName() + "のエンダーチェスト");

        // 自分の頭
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

        // 空スロット保護
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i) == null) {
                ItemStack bar = new ItemStack(Material.IRON_BARS);
                ItemMeta m = bar.getItemMeta();
                m.setDisplayName("§7使用不可スロット");
                bar.setItemMeta(m);
                inv.setItem(i, bar);
            }
        }

        return inv;
    }

    // ===== 設定GUI（27スロット） =====
    public Inventory createConfig(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, "§8設定");

        List<UUID> sharedList = data.getSharedTo(player.getUniqueId());
        int index = 0;
        for (UUID target : sharedList) {
            OfflinePlayer p = Bukkit.getOfflinePlayer(target);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(p);
            meta.setDisplayName("§e" + p.getName());
            meta.setLore(List.of("§7クリックで詳細設定を開く"));
            head.setItemMeta(meta);
            inv.setItem(index++, head);
        }

        // 戻るボタン
        ItemStack door = new ItemStack(Material.OAK_DOOR);
        ItemMeta d = door.getItemMeta();
        d.setDisplayName("§c戻る");
        door.setItemMeta(d);
        inv.setItem(26, door);

        // 残りを保護
        fill(inv);
        return inv;
    }

    // ===== /shareec config から開くGUI =====
    public Inventory createConfigFromCommand(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, "§8共有設定（コマンド）");

        List<UUID> sharedList = data.getSharedTo(player.getUniqueId());
        int index = 0;
        for (UUID target : sharedList) {
            OfflinePlayer p = Bukkit.getOfflinePlayer(target);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(p);
            meta.setDisplayName("§e" + p.getName());
            meta.setLore(List.of("§7クリックで詳細設定を開く"));
            head.setItemMeta(meta);
            inv.setItem(index++, head);
        }

        // 閉じるボタン
        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemMeta b = barrier.getItemMeta();
        b.setDisplayName("§c閉じる");
        barrier.setItemMeta(b);
        inv.setItem(26, barrier);

        fill(inv);
        return inv;
    }

    // ===== 詳細設定GUI（27スロット） =====
    public Inventory createDetail(UUID targetUuid) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetUuid);
        Inventory inv = Bukkit.createInventory(null, 27, "§8" + target.getName() + " の設定");

        ItemStack door = new ItemStack(Material.OAK_DOOR);
        ItemMeta d = door.getItemMeta();
        d.setDisplayName("§a戻る");
        door.setItemMeta(d);
        inv.setItem(18, door);

        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemMeta b = barrier.getItemMeta();
        b.setDisplayName("§c共有を解除");
        b.setLore(List.of("§7クリックで共有を解除"));
        barrier.setItemMeta(b);
        inv.setItem(26, barrier);

        fill(inv);
        return inv;
    }

    private void fill(Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null) {
                ItemStack bar = new ItemStack(Material.IRON_BARS);
                ItemMeta m = bar.getItemMeta();
                m.setDisplayName("§7使用不可スロット");
                bar.setItemMeta(m);
                inv.setItem(i, bar);
            }
        }
    }

    public Inventory createConfigDetail2(Player player, UUID targetUuid) {
        Inventory inv = Bukkit.createInventory(null, 27, "Config Detail 2");
        // 必要なアイテム配置処理をここに書く
        return inv;
    }
}

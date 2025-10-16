package com.example.shareec.gui;

import com.example.shareec.ShareEnderChestPlugin;
import com.example.shareec.data.DataStore;
import com.example.shareec.data.LockService;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.Sound;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import com.example.shareec.gui.EnderChestSyncService;

import java.util.*;

public class GuiManager {

    private final ShareEnderChestPlugin plugin;
    private final GuiFactory factory;
    private final DataStore data;
    private final LockService lockService;
    private final EnderChestSyncService syncService;
    private final Set<UUID> fromConfig2 = new HashSet<>();

    // 状態管理
    private final Map<UUID, String> openGui = new HashMap<>();
    private final Map<UUID, UUID> targetMap = new HashMap<>();

    public GuiManager(ShareEnderChestPlugin plugin, GuiFactory factory, DataStore data, LockService lockService, EnderChestSyncService syncService) {
        this.plugin = plugin;
        this.factory = factory;
        this.data = data;
        this.lockService = lockService;
        this.syncService = syncService;
    }

    public void markLastOpenedFromConfig2(Player p) {
        fromConfig2.add(p.getUniqueId());
    }

    public boolean wasOpenedFromConfig2(Player p) {
        return fromConfig2.contains(p.getUniqueId());
    }

    public void clearFromConfig2(Player p) {
        fromConfig2.remove(p.getUniqueId());
    }

    // ===== GUIを閉じたとき =====
    public void close(Player player) {
        syncService.unregisterView(player);
        openGui.remove(player.getUniqueId());
        targetMap.remove(player.getUniqueId());
        fromConfig2.remove(player.getUniqueId());
    }

    // ===== Main GUIを開く =====
    public void openMain(Player player, UUID target) {
        // 🔒 プラグイン無効化時は何もしない（onRightClick に任せる）
        if (!plugin.getConfig().getBoolean("enabled", true)) {
            return; // ← ここで何も開かない！
        }
        
        // 通常時はShareECの専用GUIを開く
        Inventory inv = factory.createMain(player, target);
        player.openInventory(inv);

        openGui.put(player.getUniqueId(), "main");
        targetMap.put(player.getUniqueId(), target);
        syncService.registerView(player, target, inv, 9);
    }

    // ===== 設定GUIを開く =====
    public void openConfig(Player player) {

        Inventory inv = factory.createConfig(player);
        player.openInventory(inv);
        openGui.put(player.getUniqueId(), "config");
        targetMap.remove(player.getUniqueId());
    }

    // ===== 設定GUI2を開く =====
    public void openConfigFromCommand(Player player) {
        Inventory inv = factory.createConfigFromCommand(player);
        player.openInventory(inv);
        openGui.put(player.getUniqueId(), "config2");
        targetMap.remove(player.getUniqueId());
    }

    // ===== 詳細設定GUIを開く =====
    public void openDetail(Player player, UUID target) {
        Inventory inv = factory.createDetail(target);
        player.openInventory(inv);
        openGui.put(player.getUniqueId(), "config_detail");
        targetMap.put(player.getUniqueId(), target);
    }

    public String getType(Player p) {
        return openGui.getOrDefault(p.getUniqueId(), "");
    }

    public UUID getTarget(Player p) {
        return targetMap.get(p.getUniqueId());
    }

    // ===== 詳細設定GUI2（config_detail2）を開く =====
    public void openDetailFromConfig2(Player player, UUID target) {
        Inventory inv = factory.createDetail(target); // 内容は同じ
        player.openInventory(inv);
        openGui.put(player.getUniqueId(), "config_detail2");
        targetMap.put(player.getUniqueId(), target);
    }
    
}

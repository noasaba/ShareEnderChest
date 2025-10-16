package com.example.shareec.data;

import com.example.shareec.ShareEnderChestPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.StandardOpenOption;
import java.util.*;

public class LockService {

    private final ShareEnderChestPlugin plugin;

    // メモリロック（プロセス内排他）
    private final Set<UUID> editingPlayers = new HashSet<>();

    // 追加：簡易ファイルロック（別スレッドや再起動時の痕跡保持用）
    private final Map<UUID, FileLock> fileLocks = new HashMap<>();
    private final Map<UUID, FileChannel> fileChannels = new HashMap<>();

    public LockService(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized boolean isLocked(UUID uuid) {
        return editingPlayers.contains(uuid);
    }

    /**
     * 編集ロックを試行。
     * - メモリロック（同プロセス内）
     * - 可能ならファイルロック（簡易）
     */
    public synchronized boolean tryLock(UUID uuid) {
        if (editingPlayers.contains(uuid)) {
            return false;
        }

        // メモリロック確保
        editingPlayers.add(uuid);

        // 可能ならファイルロックも試す（失敗しても致命ではない）
        try {
            File lockDir = new File(plugin.getDataFolder(), "locks");
            if (!lockDir.exists()) lockDir.mkdirs();
            File lockFile = new File(lockDir, uuid.toString() + ".lock");

            FileChannel ch = FileChannel.open(lockFile.toPath(),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            FileLock fl = ch.tryLock(); // 取得できない場合はnull

            if (fl != null) {
                fileLocks.put(uuid, fl);
                fileChannels.put(uuid, ch);
            } else {
                // ファイルロックが取れなかった場合でも、メモリロックは保持
                // （他プラグインはこのファイルロックを見ない可能性があるため、ここでは通知程度）
                plugin.getLogger().fine("File lock not acquired for " + uuid + " (maybe held externally).");
            }
        } catch (IOException e) {
            plugin.getLogger().warning("LockService: file lock failed for " + uuid + " : " + e.getMessage());
        }
        return true;
    }

    /** ロック解除（メモリ＆ファイル） */
    public synchronized void unlock(UUID uuid) {
        editingPlayers.remove(uuid);

        FileLock fl = fileLocks.remove(uuid);
        FileChannel ch = fileChannels.remove(uuid);
        if (fl != null) {
            try { fl.release(); } catch (IOException ignored) {}
        }
        if (ch != null) {
            try { ch.close(); } catch (IOException ignored) {}
        }
    }

    /** サーバー停止時など全解除 */
    public synchronized void releaseAllLocks() {
        for (UUID u : new HashSet<>(editingPlayers)) unlock(u);
        plugin.getLogger().info("LockService: 全ロックを解除しました。");
    }

    /** 現在ロック中のUUID一覧（デバッグ用） */
    public synchronized Set<UUID> getLockedPlayers() {
        return Collections.unmodifiableSet(new HashSet<>(editingPlayers));
    }
}

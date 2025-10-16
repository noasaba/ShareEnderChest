package com.example.shareec.log;

import com.example.shareec.ShareEnderChestPlugin;
import org.bukkit.Bukkit;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

public class LogManager {

    private final ShareEnderChestPlugin plugin;
    private final File logFolder;
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");

    private String currentDate;
    private File currentLogFile;

    public LogManager(ShareEnderChestPlugin plugin) {
        this.plugin = plugin;
        this.logFolder = new File(plugin.getDataFolder(), "log");

        if (!logFolder.exists()) {
            logFolder.mkdirs();
        }

        updateLogFile(); // 起動時に今日のファイルを準備
    }

    // ===== ログ出力 =====
    public void log(String message) {
        updateLogFile(); // 日付が変わっていたら新ファイルに切替

        String timestamp = "[" + timeFormat.format(new Date()) + "]";
        String entry = timestamp + " : " + message;

        // ファイル追記
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(currentLogFile, true))) {
            writer.write(entry);
            writer.newLine();
        } catch (IOException e) {
            plugin.getLogger().warning("ログ書き込みに失敗しました: " + e.getMessage());
        }
    }

    // ===== 日付チェックしてファイル更新 =====
    private void updateLogFile() {
        String today = dateFormat.format(new Date());
        if (currentDate == null || !today.equals(currentDate)) {
            currentDate = today;
            currentLogFile = new File(logFolder, today + ".log");

            if (!currentLogFile.exists()) {
                try {
                    currentLogFile.createNewFile();
                    plugin.getLogger().info("📄 新しいログファイルを作成: " + currentLogFile.getName());
                } catch (IOException e) {
                    plugin.getLogger().warning("ログファイル作成に失敗しました: " + e.getMessage());
                }
            }
        }
    }
}

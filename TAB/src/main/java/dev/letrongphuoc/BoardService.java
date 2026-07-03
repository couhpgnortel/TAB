package dev.letrongphuoc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

final class BoardService implements Listener {
    private final tab plugin;
    private final Map<UUID, PlayerBoard> boards = new HashMap<>();
    private BoardConfig config;
    private BukkitTask task;

    BoardService(tab plugin) {
        this.plugin = plugin;
    }

    void start() {
        config = BoardConfig.load(plugin);
        if (!config.enabled()) {
            return;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            show(player);
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 1L, config.updateInterval());
    }

    void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        boards.values().forEach(PlayerBoard::clear);
        boards.clear();
    }

    void reload() {
        stop();
        start();
    }

    void update(Player player) {
        if (config != null && config.enabled()) {
            boards.computeIfAbsent(player.getUniqueId(), id -> new PlayerBoard(player)).update(config);
        }
    }

    @EventHandler
    private void onJoin(PlayerJoinEvent event) {
        if (config != null && config.enabled()) {
            show(event.getPlayer());
        }
    }

    @EventHandler
    private void onQuit(PlayerQuitEvent event) {
        PlayerBoard board = boards.remove(event.getPlayer().getUniqueId());
        if (board != null) {
            board.clear();
        }
    }

    private void show(Player player) {
        boards.computeIfAbsent(player.getUniqueId(), id -> new PlayerBoard(player)).update(config);
    }

    private void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            update(player);
        }
    }
}

package dev.letrongphuoc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerHideEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerShowEntityEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.scheduler.BukkitTask;

final class TabListService implements Listener {
    private static final long VANISH_CHECK_PERIOD = 2L;

    private final tab plugin;
    private final AnimationAssignments animationAssignments;
    private TabListConfig config;
    private GroupFormats groups;
    private NameTags nameTags;
    private AboveNameTags aboveNameTags;
    private Animations animations;
    private BukkitTask task;
    private BukkitTask visibilityTask;
    private final Map<UUID, TabState> tabStates = new HashMap<>();
    private final Map<UUID, Boolean> vanishFlags = new HashMap<>();
    private Set<UUID> roster = Set.of();
    private boolean updateQueued;

    TabListService(tab plugin, AnimationAssignments animationAssignments) {
        this.plugin = plugin;
        this.animationAssignments = animationAssignments;
    }

    void start() {
        config = TabListConfig.load(plugin);
        if (!config.enabled()) {
            return;
        }

        groups = GroupFormats.load(plugin);
        animations = Animations.load(plugin);
        nameTags = new NameTags(plugin, config.hideDefaultNametag(), !config.aboveName());
        aboveNameTags = config.aboveName() ? new AboveNameTags(plugin, config.aboveNameYOffset(), config.aboveNameLineSpacing(), config.aboveNameBackground(), animations, animationAssignments) : null;
        if (aboveNameTags != null) {
            aboveNameTags.start();
        }
        updateAll();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 1L, config.updateInterval());
        visibilityTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkVanishFlags, 1L, VANISH_CHECK_PERIOD);
    }

    void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (visibilityTask != null) {
            visibilityTask.cancel();
            visibilityTask = null;
        }
        if (nameTags != null || aboveNameTags != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                clear(player);
            }
        }
        if (aboveNameTags != null) {
            aboveNameTags.stop();
            aboveNameTags = null;
        }
        nameTags = null;
        animations = null;
        groups = null;
        config = null;
        tabStates.clear();
        vanishFlags.clear();
        roster = Set.of();
        updateQueued = false;
    }

    void reload() {
        stop();
        start();
    }

    boolean hasAnimation(String animation) {
        return animations != null && animations.contains(animation);
    }

    List<String> animationNames() {
        return animations == null ? List.of() : animations.names();
    }

    @EventHandler
    private void onJoin(PlayerJoinEvent event) {
        if (config != null && config.enabled()) {
            updateAll();
        }
    }

    @EventHandler
    private void onQuit(PlayerQuitEvent event) {
        tabStates.remove(event.getPlayer().getUniqueId());
        vanishFlags.remove(event.getPlayer().getUniqueId());
        if (aboveNameTags != null) {
            aboveNameTags.remove(event.getPlayer());
        }
    }

    @EventHandler
    private void onHideEntity(PlayerHideEntityEvent event) {
        refreshIfPlayerVisibilityChanged(event.getEntity());
    }

    @EventHandler
    private void onShowEntity(PlayerShowEntityEvent event) {
        refreshIfPlayerVisibilityChanged(event.getEntity());
    }

    @EventHandler
    private void onToggleSneak(PlayerToggleSneakEvent event) {
        queueUpdate();
    }

    private void refreshIfPlayerVisibilityChanged(Entity entity) {
        if (entity instanceof Player) {
            queueUpdate();
        }
    }

    private void updateAll() {
        List<Player> players = List.copyOf(Bukkit.getOnlinePlayers());
        if (players.isEmpty()) {
            return;
        }
        syncVanishFlags(players);

        Set<UUID> currentRoster = roster(players);
        boolean cleanTeams = !currentRoster.equals(roster);
        roster = currentRoster;

        List<NameTags.Target> targets = new ArrayList<>(players.size());
        for (Player player : players) {
            GroupFormats.Tag tag = groups.tag(player);
            NameTags.Target target = NameTags.target(player, tag);
            targets.add(target);
        }

        for (int i = 0; i < players.size(); i++) {
            update(players.get(i), targets, cleanTeams, targets.get(i).tag());
        }
    }

    private void checkVanishFlags() {
        if (config == null || !config.enabled()) {
            return;
        }

        boolean changed = false;
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID playerId = player.getUniqueId();
            boolean vanished = PlayerVisibility.hasVanishFlag(player);
            Boolean previous = vanishFlags.put(playerId, vanished);
            if (previous != null && previous != vanished) {
                changed = true;
            }
        }
        if (changed) {
            queueUpdate();
        }
    }

    private void syncVanishFlags(List<Player> players) {
        for (Player player : players) {
            vanishFlags.put(player.getUniqueId(), PlayerVisibility.hasVanishFlag(player));
        }
    }

    private void queueUpdate() {
        if (config == null || !config.enabled() || updateQueued) {
            return;
        }

        updateQueued = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            updateQueued = false;
            if (config != null && config.enabled()) {
                updateAll();
            }
        });
    }

    private void update(Player player, List<NameTags.Target> targets, boolean cleanTeams, GroupFormats.Tag tag) {
        TabState state = tabStates.computeIfAbsent(player.getUniqueId(), ignored -> new TabState());
        String header = format(player, config.header());
        String footer = format(player, config.footer());
        if (!Objects.equals(state.header, header) || !Objects.equals(state.footer, footer)) {
            player.setPlayerListHeaderFooter(header, footer);
            state.header = header;
            state.footer = footer;
        }

        String listName = groups.name(player);
        if (!Objects.equals(state.listName, listName)) {
            player.setPlayerListName(listName);
            state.listName = listName;
        }

        nameTags.update(player, targets, cleanTeams);
        if (aboveNameTags != null) {
            aboveNameTags.update(player, tag);
        }
    }

    private void clear(Player player) {
        player.setPlayerListHeaderFooter("", "");
        player.setPlayerListName(player.getName());
        if (nameTags != null) {
            nameTags.clear(player);
        }
        if (aboveNameTags != null) {
            aboveNameTags.remove(player);
        }
        tabStates.remove(player.getUniqueId());
    }

    private static Set<UUID> roster(List<Player> players) {
        Set<UUID> ids = new HashSet<>(players.size() * 2);
        for (Player player : players) {
            ids.add(player.getUniqueId());
        }
        return ids;
    }

    private String format(Player player, String text) {
        return Color.color(Placeholders.apply(player, text, config.placeholderApi()));
    }

    private String format(Player player, List<String> lines) {
        if (lines.isEmpty()) {
            return "";
        }

        StringBuilder out = new StringBuilder(lines.size() * 24);
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(format(player, lines.get(i)));
        }
        return out.toString();
    }

    private static final class TabState {
        private String header = "";
        private String footer = "";
        private String listName = "";
    }
}

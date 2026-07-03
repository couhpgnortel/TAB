package dev.letrongphuoc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class AboveNameTags {
    private static final long ANIMATION_PERIOD = 1L;
    private static final long MAINTENANCE_PERIOD = 5L;
    private static final byte OPAQUE_TEXT_OPACITY = (byte) 0xFF;
    private static final byte SNEAKING_TEXT_OPACITY = 96;
    private static final float SNEAKING_BACKGROUND_ALPHA_MULTIPLIER = 0.35F;

    private final tab plugin;
    private final double yOffset;
    private final double lineSpacing;
    private final Color lineBackground;
    private final Color sneakingLineBackground;
    private final Animations animations;
    private final AnimationAssignments assignments;
    private final Map<UUID, Holder> holders = new HashMap<>();
    private BukkitTask task;
    private long tick;
    private int animatedHolders;

    AboveNameTags(tab plugin, double yOffset, double lineSpacing, Color lineBackground, Animations animations, AnimationAssignments assignments) {
        this.plugin = plugin;
        this.yOffset = yOffset;
        this.lineSpacing = lineSpacing;
        this.lineBackground = lineBackground;
        this.sneakingLineBackground = faded(lineBackground);
        this.animations = animations;
        this.assignments = assignments;
    }

    void start() {
        if (task == null) {
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, ANIMATION_PERIOD);
        }
    }

    void update(Player player, GroupFormats.Tag tag) {
        if (PlayerVisibility.isVanished(player)) {
            remove(player);
            return;
        }

        Holder holder = holder(player);
        List<String> templates = lines(player, tag);
        syncDisplays(holder, player, templates.size());
        holder.templates = List.copyOf(templates);
        setAnimated(holder, Animations.hasToken(holder.templates));
        applyDisplayState(holder, player);
        render(holder);
        mount(holder, player);
    }

    void remove(Player player) {
        Holder holder = holders.remove(player.getUniqueId());
        if (holder != null) {
            remove(holder);
        }
    }

    void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        holders.values().forEach(Holder::remove);
        holders.clear();
        animatedHolders = 0;
    }

    private Holder holder(Player player) {
        Holder holder = holders.computeIfAbsent(player.getUniqueId(), Holder::new);
        if (invalid(holder, player)) {
            holder.remove();
            syncDisplays(holder, player, Math.max(1, holder.templates.size()));
            render(holder);
        }
        return holder;
    }

    private TextDisplay spawn(Player player) {
        return player.getWorld().spawn(baseLocation(player), TextDisplay.class, display -> {
            display.setBillboard(Display.Billboard.CENTER);
            display.setGravity(false);
            display.setInvulnerable(true);
            display.setPersistent(false);
            display.setSilent(true);
            display.setShadowed(false);
            display.setDefaultBackground(false);
            display.setBackgroundColor(lineBackground);
            display.setTextOpacity(OPAQUE_TEXT_OPACITY);
            display.setSeeThrough(true);
            display.setAlignment(TextDisplay.TextAlignment.CENTER);
            display.setViewRange(64.0F);
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(1);
            display.setTeleportDuration(1);
            display.addScoreboardTag("tab_abovename");
        });
    }

    private void tick() {
        tick++;
        boolean maintenance = tick % MAINTENANCE_PERIOD == 0L;
        if (!maintenance && animatedHolders == 0) {
            return;
        }

        Iterator<Map.Entry<UUID, Holder>> iterator = holders.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Holder> entry = iterator.next();
            Holder holder = entry.getValue();
            if (!maintenance && !holder.animated) {
                continue;
            }

            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                remove(holder);
                iterator.remove();
                continue;
            }
            if (PlayerVisibility.isVanished(player)) {
                remove(holder);
                iterator.remove();
                continue;
            }

            if (maintenance && invalid(holder, player)) {
                holder.remove();
                syncDisplays(holder, player, Math.max(1, holder.templates.size()));
                render(holder);
            }
            if (maintenance) {
                applyDisplayState(holder, player);
            }
            if (holder.animated) {
                render(holder);
            }
            if (maintenance) {
                mount(holder, player);
            }
        }
    }

    private void mount(Holder holder, Player player) {
        List<Entity> passengers = player.getPassengers();
        for (TextDisplay display : holder.displays) {
            if (passengers.contains(display)) {
                continue;
            }
            if (!player.addPassenger(display)) {
                display.teleport(baseLocation(player));
            }
        }
    }

    private void applyDisplayState(Holder holder, Player player) {
        boolean sneaking = player.isSneaking();
        byte textOpacity = sneaking ? SNEAKING_TEXT_OPACITY : OPAQUE_TEXT_OPACITY;
        Color background = sneaking ? sneakingLineBackground : lineBackground;
        boolean seeThrough = !sneaking;

        for (TextDisplay display : holder.displays) {
            if (display.getTextOpacity() != textOpacity) {
                display.setTextOpacity(textOpacity);
            }
            if (!Objects.equals(display.getBackgroundColor(), background)) {
                display.setBackgroundColor(background);
            }
            if (display.isSeeThrough() != seeThrough) {
                display.setSeeThrough(seeThrough);
            }
        }
    }

    private static Color faded(Color color) {
        return Color.fromARGB(
                Math.round(color.getAlpha() * SNEAKING_BACKGROUND_ALPHA_MULTIPLIER),
                color.getRed(),
                color.getGreen(),
                color.getBlue()
        );
    }

    private void syncDisplays(Holder holder, Player player, int count) {
        boolean layoutChanged = holder.layoutCount != count;
        while (holder.displays.size() < count) {
            holder.displays.add(spawn(player));
            layoutChanged = true;
        }
        while (holder.displays.size() > count) {
            holder.displays.remove(holder.displays.size() - 1).remove();
            layoutChanged = true;
        }

        if (layoutChanged) {
            for (int i = 0; i < holder.displays.size(); i++) {
                holder.displays.get(i).setTransformation(transformation(i, count));
            }
            holder.layoutCount = count;
        }
    }

    private Transformation transformation(int index, int count) {
        float y = (float) (yOffset + (count - index - 1) * lineSpacing);
        return new Transformation(
                new Vector3f(0.0F, y, 0.0F),
                new Quaternionf(),
                new Vector3f(1.0F, 1.0F, 1.0F),
                new Quaternionf()
        );
    }

    private Location baseLocation(Player player) {
        return player.getLocation().add(0.0D, 1.8D, 0.0D);
    }

    private static List<String> lines(Player player, GroupFormats.Tag tag) {
        List<String> lines = tag.aboveName().isEmpty()
                ? List.of(tag.prefix() + player.getName() + tag.suffix())
                : tag.aboveName();
        List<String> all = new ArrayList<>(lines.size() + tag.belowName().size());
        all.addAll(lines);
        all.addAll(tag.belowName());
        return all;
    }

    private static boolean invalid(Holder holder, Player player) {
        for (TextDisplay display : holder.displays) {
            if (!display.isValid() || !display.getWorld().equals(player.getWorld())) {
                return true;
            }
        }
        return false;
    }

    private void render(Holder holder) {
        String assigned = assignments.get(holder.owner);
        for (int i = 0; i < holder.templates.size(); i++) {
            TextDisplay display = holder.displays.get(i);
            String line = animations.render(holder.templates.get(i), tick, assigned, holder.owner, assignments);
            if (!Objects.equals(display.getText(), line)) {
                display.setText(line);
            }
        }
    }

    private void setAnimated(Holder holder, boolean animated) {
        if (holder.animated == animated) {
            return;
        }
        holder.animated = animated;
        animatedHolders += animated ? 1 : -1;
    }

    private void remove(Holder holder) {
        setAnimated(holder, false);
        holder.remove();
    }

    private static final class Holder {
        private final UUID owner;
        private final List<TextDisplay> displays = new ArrayList<>();
        private List<String> templates = List.of();
        private int layoutCount = -1;
        private boolean animated;

        private Holder(UUID owner) {
            this.owner = owner;
        }

        private void remove() {
            for (TextDisplay display : displays) {
                if (display != null) {
                    display.remove();
                }
            }
            displays.clear();
            layoutCount = -1;
        }
    }
}

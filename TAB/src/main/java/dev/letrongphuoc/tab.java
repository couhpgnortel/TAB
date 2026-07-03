package dev.letrongphuoc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public final class tab extends JavaPlugin {
    private BoardService boardService;
    private TabListService tabListService;
    private ChatService chatService;
    private AnimationAssignments animationAssignments;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("groups.yml", false);
        saveResource("chat.yml", false);
        saveResource("animations.yml", false);
        animationAssignments = AnimationAssignments.load(this);
        boardService = new BoardService(this);
        tabListService = new TabListService(this, animationAssignments);
        chatService = new ChatService(this);
        boardService.start();
        tabListService.start();
        chatService.start();
        getServer().getPluginManager().registerEvents(boardService, this);
        getServer().getPluginManager().registerEvents(tabListService, this);
        getServer().getPluginManager().registerEvents(chatService, this);
    }

    @Override
    public void onDisable() {
        if (boardService != null) {
            boardService.stop();
        }
        if (tabListService != null) {
            tabListService.stop();
        }
        if (chatService != null) {
            chatService.stop();
        }
        if (animationAssignments != null) {
            animationAssignments.save();
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            boardService.reload();
            tabListService.reload();
            chatService.reload();
            sender.sendMessage(Color.color("&aTAB reloaded."));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("animation")) {
            animationCommand(sender, label, args);
            return true;
        }

        if (sender instanceof Player player) {
            boardService.update(player);
        }
        usage(sender, label);
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return matches(args[0], List.of("reload", "animation"));
        }

        if (!args[0].equalsIgnoreCase("animation")) {
            return List.of();
        }

        if (args.length == 2) {
            return matches(args[1], List.of("set", "unset"));
        }

        if (invalidAnimationAction(args[1])) {
            return List.of();
        }

        if (args.length == 3) {
            return matches(args[2], tabListService.animationNames());
        }

        if (args.length == 4) {
            ArrayList<String> targets = new ArrayList<>();
            targets.add("*");
            for (Player player : Bukkit.getOnlinePlayers()) {
                targets.add(player.getName());
            }
            return matches(args[3], targets);
        }

        return List.of();
    }

    private void animationCommand(CommandSender sender, String label, String[] args) {
        if (args.length != 4 || invalidAnimationAction(args[1])) {
            animationUsage(sender, label);
            return;
        }

        String animation = args[2];
        if (!tabListService.hasAnimation(animation)) {
            sender.sendMessage(Color.color("&cAnimation not found: &f" + animation));
            return;
        }

        List<Player> targets = targets(args[3]);
        if (targets.isEmpty()) {
            sender.sendMessage(Color.color(args[3].equals("*") ? "&cNo online players." : "&cPlayer not found: &f" + args[3]));
            return;
        }

        int changed = 0;
        if (args[1].equalsIgnoreCase("set")) {
            for (Player player : targets) {
                if (animationAssignments.set(player, animation)) {
                    changed++;
                }
            }
            saveAnimations(sender);
            sender.sendMessage(Color.color("&aSet animation &f" + animation + " &afor &f" + changed + " &aplayer(s)."));
            return;
        }

        for (Player player : targets) {
            if (animationAssignments.unset(player, animation)) {
                changed++;
            }
        }
        saveAnimations(sender);
        sender.sendMessage(Color.color("&aUnset animation &f" + animation + " &afrom &f" + changed + " &aplayer(s)."));
    }

    private void saveAnimations(CommandSender sender) {
        if (!animationAssignments.save()) {
            sender.sendMessage(Color.color("&cCould not save animation data. Check console."));
        }
    }

    private List<Player> targets(String target) {
        if (target.equals("*")) {
            return List.copyOf(Bukkit.getOnlinePlayers());
        }

        Player player = Bukkit.getPlayerExact(target);
        return player == null ? List.of() : List.of(player);
    }

    private static boolean invalidAnimationAction(String value) {
        return !value.equalsIgnoreCase("set") && !value.equalsIgnoreCase("unset");
    }

    private static List<String> matches(String prefix, List<String> values) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        ArrayList<String> matches = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(lower)) {
                matches.add(value);
            }
        }
        return List.copyOf(matches);
    }

    private static void usage(CommandSender sender, String label) {
        sender.sendMessage(Color.color("&eUse /" + label + " reload"));
        animationUsage(sender, label);
    }

    private static void animationUsage(CommandSender sender, String label) {
        sender.sendMessage(Color.color("&eUse /" + label + " animation set/unset <animation> <player/*>"));
    }
}

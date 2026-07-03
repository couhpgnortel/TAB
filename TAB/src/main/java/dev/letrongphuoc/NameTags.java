package dev.letrongphuoc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

final class NameTags {
    private static final String TEAM_PREFIX = "tabg_";
    private static final String BELOW_OBJECTIVE = "tab_below";

    private final tab plugin;
    private final boolean hideDefaultNametag;
    private final boolean belowName;
    private final Map<UUID, Set<String>> visibleTeams = new HashMap<>();
    private boolean belowTextWarning;

    NameTags(tab plugin, boolean hideDefaultNametag, boolean belowName) {
        this.plugin = plugin;
        this.hideDefaultNametag = hideDefaultNametag;
        this.belowName = belowName;
    }

    void update(Player viewer, List<Target> targets, boolean cleanTeams) {
        Scoreboard scoreboard = viewer.getScoreboard();
        List<Target> visibleTargets = visibleTargets(viewer, targets);
        List<Target> shownTargets = shownTargets(visibleTargets);
        Set<String> expectedTeams = teamNames(visibleTargets);
        boolean visibilityChanged = updateVisibleTeams(viewer, expectedTeams);
        if (staticHiddenTeams() && !cleanTeams && !visibilityChanged) {
            return;
        }

        for (Target target : visibleTargets) {
            updateTeam(scoreboard, target);
        }
        if (cleanTeams || visibilityChanged) {
            cleanTeams(scoreboard, expectedTeams);
        }
        if (belowName) {
            updateBelowName(scoreboard, shownTargets, targets);
        } else {
            clearBelowName(scoreboard);
        }
    }

    private boolean staticHiddenTeams() {
        return hideDefaultNametag && !belowName;
    }

    void clear(Player viewer) {
        Scoreboard scoreboard = viewer.getScoreboard();
        for (Team team : List.copyOf(scoreboard.getTeams())) {
            if (team.getName().startsWith(TEAM_PREFIX)) {
                team.unregister();
            }
        }

        Objective objective = scoreboard.getObjective(BELOW_OBJECTIVE);
        if (objective != null) {
            objective.unregister();
        }
        visibleTeams.remove(viewer.getUniqueId());
    }

    private void updateTeam(Scoreboard scoreboard, Target target) {
        Team team = scoreboard.getTeam(target.teamName());
        if (team == null) {
            team = scoreboard.registerNewTeam(target.teamName());
        }

        if (hideDefaultNametag) {
            setPrefix(team, "");
            setSuffix(team, "");
        } else {
            setPrefix(team, limit(target.tag().prefix()));
            setSuffix(team, limit(target.tag().suffix()));
        }
        setNameTagVisibility(team);

        Team old = scoreboard.getEntryTeam(target.entryName());
        if (old != null && old != team && old.getName().startsWith(TEAM_PREFIX)) {
            old.removeEntry(target.entryName());
        }
        if (!team.hasEntry(target.entryName())) {
            team.addEntry(target.entryName());
        }
    }

    private void updateBelowName(Scoreboard scoreboard, List<Target> visibleTargets, List<Target> targets) {
        boolean hasBelowName = hasBelowName(visibleTargets);
        Objective objective = scoreboard.getObjective(BELOW_OBJECTIVE);
        if (!hasBelowName) {
            if (objective != null) {
                objective.unregister();
            }
            return;
        }

        if (objective == null) {
            objective = scoreboard.registerNewObjective(BELOW_OBJECTIVE, Criteria.DUMMY, "");
        }
        if (objective.getDisplaySlot() != DisplaySlot.BELOW_NAME) {
            objective.setDisplaySlot(DisplaySlot.BELOW_NAME);
        }

        resetHiddenScores(scoreboard, visibleTargets, targets);
        for (Target target : visibleTargets) {
            String text = firstLine(target.tag().belowName());
            if (text.isBlank()) {
                scoreboard.resetScores(target.entryName());
                continue;
            }

            Score score = objective.getScore(target.entryName());
            score.setScore(scoreValue(text));
            if (!ScoreNumbers.text(score, text) && !isNumber(text)) {
                scoreboard.resetScores(target.entryName());
                if (!belowTextWarning) {
                    belowTextWarning = true;
                    plugin.getLogger().warning("Text/color belowname requires Paper number formats. Spigot fallback can only show a number.");
                }
            }
        }
    }

    private void clearBelowName(Scoreboard scoreboard) {
        Objective objective = scoreboard.getObjective(BELOW_OBJECTIVE);
        if (objective != null) {
            objective.unregister();
        }
    }

    private void cleanTeams(Scoreboard scoreboard, Set<String> expected) {
        for (Team team : List.copyOf(scoreboard.getTeams())) {
            if (team.getName().startsWith(TEAM_PREFIX) && !expected.contains(team.getName())) {
                team.unregister();
            }
        }
    }

    private static void setPrefix(Team team, String value) {
        if (!team.getPrefix().equals(value)) {
            team.setPrefix(value);
        }
    }

    private static void setSuffix(Team team, String value) {
        if (!team.getSuffix().equals(value)) {
            team.setSuffix(value);
        }
    }

    private void setNameTagVisibility(Team team) {
        Team.OptionStatus status = hideDefaultNametag
                ? Team.OptionStatus.NEVER
                : Team.OptionStatus.ALWAYS;
        if (team.getOption(Team.Option.NAME_TAG_VISIBILITY) != status) {
            team.setOption(Team.Option.NAME_TAG_VISIBILITY, status);
        }
    }

    static Target target(Player player, GroupFormats.Tag tag) {
        return new Target(player, player.getName(), teamName(player), tag);
    }

    static String teamName(Player player) {
        return TEAM_PREFIX + player.getUniqueId().toString().replace("-", "").substring(0, 11);
    }

    private static String limit(String text) {
        return LineText.of(text).prefix();
    }

    private static boolean isNumber(String text) {
        String plain = ChatColor.stripColor(text).trim();
        if (plain.isEmpty()) {
            return false;
        }
        int start = plain.charAt(0) == '-' ? 1 : 0;
        if (start == plain.length()) {
            return false;
        }
        for (int i = start; i < plain.length(); i++) {
            if (!Character.isDigit(plain.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static int scoreValue(String text) {
        String plain = ChatColor.stripColor(text);
        int sign = 1;
        int value = 0;
        boolean reading = false;

        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (!reading && c == '-' && i + 1 < plain.length() && Character.isDigit(plain.charAt(i + 1))) {
                sign = -1;
                reading = true;
                continue;
            }
            if (Character.isDigit(c)) {
                value = Math.min(999999999, value * 10 + Character.digit(c, 10));
                reading = true;
                continue;
            }
            if (reading) {
                break;
            }
        }
        return sign * value;
    }

    private static String firstLine(List<String> lines) {
        return lines.isEmpty() ? "" : lines.get(0);
    }

    private static List<Target> visibleTargets(Player viewer, List<Target> targets) {
        ArrayList<Target> visible = new ArrayList<>(targets.size());
        for (Target target : targets) {
            if (PlayerVisibility.canSeeName(viewer, target.player())) {
                visible.add(target);
            }
        }
        return visible.size() == targets.size() ? targets : List.copyOf(visible);
    }

    private static List<Target> shownTargets(List<Target> targets) {
        ArrayList<Target> shown = new ArrayList<>(targets.size());
        for (Target target : targets) {
            if (!target.player().isSneaking()) {
                shown.add(target);
            }
        }
        return shown.size() == targets.size() ? targets : List.copyOf(shown);
    }

    private boolean updateVisibleTeams(Player viewer, Set<String> expectedTeams) {
        Set<String> previous = visibleTeams.put(viewer.getUniqueId(), expectedTeams);
        return previous == null || !previous.equals(expectedTeams);
    }

    private static Set<String> teamNames(List<Target> targets) {
        Set<String> teams = new HashSet<>(targets.size() * 2);
        for (Target target : targets) {
            teams.add(target.teamName());
        }
        return teams;
    }

    private static void resetHiddenScores(Scoreboard scoreboard, List<Target> visibleTargets, List<Target> targets) {
        if (visibleTargets.size() == targets.size()) {
            return;
        }

        Set<String> visibleEntries = new HashSet<>(visibleTargets.size() * 2);
        for (Target target : visibleTargets) {
            visibleEntries.add(target.entryName());
        }
        for (Target target : targets) {
            if (!visibleEntries.contains(target.entryName())) {
                scoreboard.resetScores(target.entryName());
            }
        }
    }

    private static boolean hasBelowName(List<Target> targets) {
        for (Target target : targets) {
            for (String line : target.tag().belowName()) {
                if (!line.isBlank()) {
                    return true;
                }
            }
        }
        return false;
    }

    record Target(Player player, String entryName, String teamName, GroupFormats.Tag tag) {
    }
}

package dev.letrongphuoc;

import java.util.List;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;

final class PlayerBoard {
    private static final String OBJECTIVE = "tab";
    private static final String[] ENTRIES = {
            ChatColor.BLACK.toString(), ChatColor.DARK_BLUE.toString(), ChatColor.DARK_GREEN.toString(),
            ChatColor.DARK_AQUA.toString(), ChatColor.DARK_RED.toString(), ChatColor.DARK_PURPLE.toString(),
            ChatColor.GOLD.toString(), ChatColor.GRAY.toString(), ChatColor.DARK_GRAY.toString(),
            ChatColor.BLUE.toString(), ChatColor.GREEN.toString(), ChatColor.AQUA.toString(),
            ChatColor.RED.toString(), ChatColor.LIGHT_PURPLE.toString(), ChatColor.YELLOW.toString()
    };

    private final Player player;
    private final Scoreboard scoreboard;
    private final Objective objective;
    private final Team[] teams = new Team[ENTRIES.length];
    private final String[] prefixes = new String[ENTRIES.length];
    private final String[] suffixes = new String[ENTRIES.length];

    private int shownLines;
    private boolean numberFormatChecked;
    private String title = "";

    PlayerBoard(Player player) {
        this.player = player;
        this.scoreboard = scoreboardManager().getNewScoreboard();
        this.objective = scoreboard.registerNewObjective(OBJECTIVE, Criteria.DUMMY, "");
        this.objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        this.player.setScoreboard(scoreboard);
    }

    void update(BoardConfig config) {
        setTitle(format(config.title(), config));
        if (config.hideNumbers() && !numberFormatChecked) {
            ScoreNumbers.hide(objective);
            numberFormatChecked = true;
        }

        List<String> lines = config.lines();
        int size = config.lineCount();
        boolean resized = shownLines != size;

        for (int i = 0; i < size; i++) {
            setLine(i, LineText.of(format(lines.get(i), config)));
            if (resized) {
                objective.getScore(ENTRIES[i]).setScore(size - i);
            }
        }

        if (resized) {
            for (int i = size; i < shownLines; i++) {
                scoreboard.resetScores(ENTRIES[i]);
            }
            shownLines = size;
        }
    }

    void clear() {
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        if (player.isOnline() && manager != null) {
            player.setScoreboard(manager.getMainScoreboard());
        }
    }

    private void setTitle(String next) {
        if (!title.equals(next)) {
            title = next;
            objective.setDisplayName(next);
        }
    }

    private void setLine(int index, LineText line) {
        Team team = team(index);
        if (!line.prefix().equals(prefixes[index])) {
            prefixes[index] = line.prefix();
            team.setPrefix(line.prefix());
        }
        if (!line.suffix().equals(suffixes[index])) {
            suffixes[index] = line.suffix();
            team.setSuffix(line.suffix());
        }
    }

    private String format(String text, BoardConfig config) {
        return Color.color(Placeholders.apply(player, text, config.placeholderApi()));
    }

    private Team team(int index) {
        Team team = teams[index];
        if (team != null) {
            return team;
        }

        String name = "tab_" + index;
        team = scoreboard.getTeam(name);
        if (team == null) {
            team = scoreboard.registerNewTeam(name);
        }
        if (!team.hasEntry(ENTRIES[index])) {
            team.addEntry(ENTRIES[index]);
        }
        teams[index] = team;
        return team;
    }

    private static ScoreboardManager scoreboardManager() {
        return Objects.requireNonNull(Bukkit.getScoreboardManager(), "Scoreboard manager is not available.");
    }
}

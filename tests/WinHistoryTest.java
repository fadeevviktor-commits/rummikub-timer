import ru.tileclock.WinHistory;
import java.util.List;
import java.util.TimeZone;

public class WinHistoryTest {
    static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        WinHistory h = new WinHistory();
        check(h.isEmpty() && h.size() == 0, "starts empty");

        long t1 = 1766304000000L; // 2025-12-21 08:00:00 UTC
        long t2 = t1 + 3600_000L;
        long t3 = t2 + 3600_000L;

        h.add("Анна", 0, t1, 14, 4);
        h.add("Миша", 1, t2, 9, 3);
        h.add("Анна", 5, t3, 10, 4);

        check(h.size() == 3, "three records added");
        check(h.records().get(0).winnerName.equals("Анна") && h.records().get(0).turns == 10, "newest first");
        check(h.records().get(2).winnerName.equals("Анна") && h.records().get(2).turns == 14, "oldest last");

        List<WinHistory.PlayerStats> stats = h.summarize();
        check(stats.size() == 2, "two unique winners");
        check(stats.get(0).name.equals("Анна"), "Anna leads by wins");
        check(stats.get(0).wins == 2, "Anna has 2 wins");
        check(stats.get(0).bestTurns == 10, "Anna best turns is 10");
        check(stats.get(0).averageTurns == 12, "Anna average turns is 12");
        check(stats.get(0).face == 5, "Anna uses avatar from latest win");
        check(stats.get(1).name.equals("Миша") && stats.get(1).wins == 1 && stats.get(1).bestTurns == 9, "Misha stats");

        // Serialization round-trip including special characters and malformed lines
        h.add("Игрок\tс\\переносом\nимя", 23, t3 + 1000L, 1, 2);
        String serialized = h.serialize() + "\n\nbad-line\nv1\tnotanumber\t1\t2\t0\tName\n";
        WinHistory restored = WinHistory.parse(serialized);
        check(restored.size() == 4, "round-trip keeps valid records and skips malformed");
        check(restored.records().get(0).winnerName.equals("Игрок\tс\\переносом\nимя"), "special chars preserved");
        check(restored.records().get(0).winnerFace == 23 && restored.records().get(0).turns == 1 && restored.records().get(0).players == 2, "fields preserved");

        // Clamping and defaults
        WinHistory.Record clamped = new WinHistory.Record("   ", 99, 0L, 0, 1);
        check(clamped.winnerName.equals("Игрок"), "blank name defaults");
        check(clamped.winnerFace == 23, "face clamped to 23");
        check(clamped.turns == 1, "turns clamped to >= 1");
        check(clamped.players == 2, "players clamped to >= 2");

        // Remove & clear
        restored.removeAt(0);
        check(restored.size() == 3, "removeAt deletes single entry");
        restored.clear();
        check(restored.isEmpty(), "clear removes all");

        // Russian pluralization & date formatting
        check(WinHistory.formatTurns(1).equals("1 ход"), "1 ход");
        check(WinHistory.formatTurns(2).equals("2 хода"), "2 хода");
        check(WinHistory.formatTurns(4).equals("4 хода"), "4 хода");
        check(WinHistory.formatTurns(5).equals("5 ходов"), "5 ходов");
        check(WinHistory.formatTurns(11).equals("11 ходов"), "11 ходов");
        check(WinHistory.formatTurns(12).equals("12 ходов"), "12 ходов");
        check(WinHistory.formatTurns(21).equals("21 ход"), "21 ход");
        check(WinHistory.formatTurns(22).equals("22 хода"), "22 хода");
        check(WinHistory.formatWins(1).equals("1 победа"), "1 победа");
        check(WinHistory.formatWins(3).equals("3 победы"), "3 победы");
        check(WinHistory.formatWins(5).equals("5 побед"), "5 побед");
        check(WinHistory.formatWins(11).equals("11 побед"), "11 побед");
        check(WinHistory.formatDate(t1, TimeZone.getTimeZone("UTC")).equals("21.12.2025, 08:00"), "date format");

        System.out.println("PASS: win history recording, leaderboard aggregation, serialization, pluralization and date formatting");
    }
}

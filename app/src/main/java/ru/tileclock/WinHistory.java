package ru.tileclock;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Stores game victory records and computes per-player win statistics. */
public final class WinHistory {
    public static final class Record {
        public final String winnerName;
        public final int winnerFace;
        public final long timestamp;
        public final int turns;
        public final int players;

        public Record(String winnerName, int winnerFace, long timestamp, int turns, int players) {
            String clean = winnerName == null ? "" : winnerName.trim();
            this.winnerName = clean.isEmpty() ? "Игрок" : clean;
            this.winnerFace = Math.max(0, Math.min(23, winnerFace));
            this.timestamp = timestamp;
            this.turns = Math.max(1, turns);
            this.players = Math.max(2, Math.min(4, players));
        }
    }

    public static final class PlayerStats {
        public final String name;
        public final int face;
        public final int wins;
        public final int bestTurns;
        public final int averageTurns;
        public final long lastWinTimestamp;

        PlayerStats(String name, int face, int wins, int bestTurns, int averageTurns, long lastWinTimestamp) {
            this.name = name;
            this.face = face;
            this.wins = wins;
            this.bestTurns = bestTurns;
            this.averageTurns = averageTurns;
            this.lastWinTimestamp = lastWinTimestamp;
        }
    }

    private final List<Record> records = new ArrayList<>();

    public void add(Record record) {
        if (record == null) throw new IllegalArgumentException("record == null");
        records.add(0, record);
    }

    public void add(String winnerName, int winnerFace, long timestamp, int turns, int players) {
        add(new Record(winnerName, winnerFace, timestamp, turns, players));
    }

    public List<Record> records() {
        return Collections.unmodifiableList(records);
    }

    public int size() {
        return records.size();
    }

    public boolean isEmpty() {
        return records.isEmpty();
    }

    public void removeAt(int index) {
        if (index >= 0 && index < records.size()) records.remove(index);
    }

    public void clear() {
        records.clear();
    }

    public List<PlayerStats> summarize() {
        Map<String, int[]> agg = new LinkedHashMap<>();
        Map<String, Long> lastTs = new LinkedHashMap<>();
        // agg values: [wins, bestTurns, totalTurns, latestFace]
        for (Record r : records) {
            int[] cur = agg.get(r.winnerName);
            if (cur == null) {
                agg.put(r.winnerName, new int[]{1, r.turns, r.turns, r.winnerFace});
                lastTs.put(r.winnerName, r.timestamp);
            } else {
                cur[0] += 1;
                if (r.turns < cur[1]) cur[1] = r.turns;
                cur[2] += r.turns;
                if (r.timestamp > lastTs.get(r.winnerName)) {
                    lastTs.put(r.winnerName, r.timestamp);
                    cur[3] = r.winnerFace;
                }
            }
        }
        List<PlayerStats> out = new ArrayList<>(agg.size());
        for (Map.Entry<String, int[]> e : agg.entrySet()) {
            int[] v = e.getValue();
            int avg = (int) Math.round((double) v[2] / v[0]);
            out.add(new PlayerStats(e.getKey(), v[3], v[0], v[1], avg, lastTs.get(e.getKey())));
        }
        Collections.sort(out, (a, b) -> {
            if (a.wins != b.wins) return Integer.compare(b.wins, a.wins);
            if (a.bestTurns != b.bestTurns) return Integer.compare(a.bestTurns, b.bestTurns);
            return Long.compare(b.lastWinTimestamp, a.lastWinTimestamp);
        });
        return out;
    }

    public String serialize() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < records.size(); i++) {
            Record r = records.get(i);
            if (i > 0) sb.append('\n');
            sb.append("v1\t")
              .append(r.timestamp).append('\t')
              .append(r.turns).append('\t')
              .append(r.players).append('\t')
              .append(r.winnerFace).append('\t')
              .append(escape(r.winnerName));
        }
        return sb.toString();
    }

    public static WinHistory parse(String raw) {
        WinHistory history = new WinHistory();
        if (raw == null || raw.isEmpty()) return history;
        String[] lines = raw.split("\n");
        for (String line : lines) {
            if (line.isEmpty()) continue;
            String[] parts = line.split("\t", 6);
            if (parts.length != 6 || !"v1".equals(parts[0])) continue;
            try {
                long ts = Long.parseLong(parts[1]);
                int turns = Integer.parseInt(parts[2]);
                int players = Integer.parseInt(parts[3]);
                int face = Integer.parseInt(parts[4]);
                String name = unescape(parts[5]);
                history.records.add(new Record(name, face, ts, turns, players));
            } catch (NumberFormatException ignored) {
            }
        }
        return history;
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') sb.append("\\\\");
            else if (c == '\t') sb.append("\\t");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else sb.append(c);
        }
        return sb.toString();
    }

    private static String unescape(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                if (next == 't') sb.append('\t');
                else if (next == 'n') sb.append('\n');
                else if (next == 'r') sb.append('\r');
                else sb.append(next);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String plural(int n, String one, String few, String many) {
        int mod100 = Math.abs(n) % 100;
        int mod10 = mod100 % 10;
        if (mod100 >= 11 && mod100 <= 14) return many;
        if (mod10 == 1) return one;
        if (mod10 >= 2 && mod10 <= 4) return few;
        return many;
    }

    public static String formatTurns(int turns) {
        return turns + " " + plural(turns, "ход", "хода", "ходов");
    }

    public static String formatWins(int wins) {
        return wins + " " + plural(wins, "победа", "победы", "побед");
    }

    public static String formatDate(long timestamp) {
        return formatDate(timestamp, TimeZone.getDefault());
    }

    public static String formatDate(long timestamp, TimeZone tz) {
        SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.ROOT);
        fmt.setTimeZone(tz);
        return fmt.format(new Date(timestamp));
    }
}

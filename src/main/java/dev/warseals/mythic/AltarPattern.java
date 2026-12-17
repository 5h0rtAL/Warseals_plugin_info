package dev.warseals.mythic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Shaped-recipe matching on the Altar's 4x4 grid (pure Java, no Bukkit types).
 * Grid cells hold ingredient ids such as "minecraft:fire_charge" or "warseals:warheart", null when empty.
 * Like a vanilla crafting table, a shape matches anywhere it fits, and mirrored left-to-right.
 */
public final class AltarPattern {
    public static final int SIZE = 4;

    /** Where a shape matched: its top-left cell, whether it was mirrored, and the grid slots it uses. */
    public record Placement(int row, int col, boolean mirrored, int[] usedSlots) { }

    private AltarPattern() { }

    private static boolean empty(char c) { return c == '.' || c == ' '; }

    /** The shape trimmed to the bounding box of its ingredients, every row padded to the same width. */
    static List<String> trim(List<String> shape) {
        int top = Integer.MAX_VALUE, bottom = -1, left = Integer.MAX_VALUE, right = -1;
        for (int r = 0; r < shape.size(); r++) {
            String line = shape.get(r);
            for (int c = 0; c < line.length(); c++) {
                if (empty(line.charAt(c))) continue;
                top = Math.min(top, r); bottom = Math.max(bottom, r);
                left = Math.min(left, c); right = Math.max(right, c);
            }
        }
        List<String> out = new ArrayList<>();
        if (bottom < 0) return out;
        for (int r = top; r <= bottom; r++) {
            StringBuilder sb = new StringBuilder();
            String line = shape.get(r);
            for (int c = left; c <= right; c++) sb.append(c < line.length() ? line.charAt(c) : '.');
            out.add(sb.toString());
        }
        return out;
    }

    public static Optional<Placement> match(List<String> shape, Map<Character, String> key, String[] grid) {
        List<String> s = trim(shape);
        if (s.isEmpty() || grid.length != SIZE * SIZE) return Optional.empty();
        int h = s.size(), w = s.get(0).length();
        if (h > SIZE || w > SIZE) return Optional.empty();
        for (boolean mirror : new boolean[]{false, true}) {
            for (int row = 0; row + h <= SIZE; row++) {
                for (int col = 0; col + w <= SIZE; col++) {
                    int[] used = tryAt(s, key, grid, row, col, mirror);
                    if (used != null) return Optional.of(new Placement(row, col, mirror, used));
                }
            }
        }
        return Optional.empty();
    }

    private static int[] tryAt(List<String> s, Map<Character, String> key, String[] grid, int row, int col, boolean mirror) {
        int h = s.size(), w = s.get(0).length();
        List<Integer> used = new ArrayList<>();
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                String expected = null;
                if (r >= row && r < row + h && c >= col && c < col + w) {
                    String line = s.get(r - row);
                    char ch = line.charAt(mirror ? w - 1 - (c - col) : c - col);
                    if (!empty(ch)) {
                        expected = key.get(ch);
                        if (expected == null) return null; // a symbol with no ingredient never matches
                    }
                }
                if (!Objects.equals(expected, grid[r * SIZE + c])) return null;
                if (expected != null) used.add(r * SIZE + c);
            }
        }
        return used.stream().mapToInt(Integer::intValue).toArray();
    }

    /** The top-left grid slot of a 3x3 window holding every item in the grid, if there is one (for vanilla recipes). */
    public static OptionalInt fitsIn3x3(String[] grid) {
        int top = SIZE, bottom = -1, left = SIZE, right = -1;
        for (int i = 0; i < grid.length; i++) {
            if (grid[i] == null) continue;
            int r = i / SIZE, c = i % SIZE;
            top = Math.min(top, r); bottom = Math.max(bottom, r);
            left = Math.min(left, c); right = Math.max(right, c);
        }
        if (bottom < 0 || bottom - top > 2 || right - left > 2) return OptionalInt.empty();
        return OptionalInt.of(Math.min(top, SIZE - 3) * SIZE + Math.min(left, SIZE - 3));
    }
}

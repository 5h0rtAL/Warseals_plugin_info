package dev.warseals.rules;

import java.util.List;

/** A config number that is either one value for every tier or a list of three (Squire, Knight, Champion). */
public final class StatValue {
    private final double[] values;

    private StatValue(double[] values) { this.values = values; }

    public static StatValue of(Object raw) {
        if (raw instanceof List<?> list) {
            if (list.size() != 3) throw new IllegalArgumentException("Tier list must have exactly 3 values, got " + list);
            double[] v = new double[3];
            for (int i = 0; i < 3; i++) v[i] = toDouble(list.get(i));
            return new StatValue(v);
        }
        double d = toDouble(raw);
        return new StatValue(new double[]{d, d, d});
    }

    public double forTier(int tierIndex) { return values[tierIndex]; }

    private static double toDouble(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        if (o instanceof String s) {
            try { return Double.parseDouble(s.trim()); } catch (NumberFormatException ignored) { }
        }
        throw new IllegalArgumentException("Not a number: " + o);
    }
}

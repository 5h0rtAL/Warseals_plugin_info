package dev.warseals.rules;

/** Pure Valor (life) rules. */
public record ValorRules(int start, int max) {
    public int afterDeath(int valor) { return Math.max(0, valor - 1); }
    public int afterKill(int valor) { return Math.min(max, valor + 1); }
    public int clamp(int valor) { return Math.max(0, Math.min(max, valor)); }
    public boolean tarnished(int valor) { return valor <= 0; }

    public double damageMultiplier(int valor) {
        if (valor <= 2) return 0.75;
        if (valor >= 8) return 1.10;
        return 1.0;
    }

    public double cooldownMultiplier(int valor) {
        return valor >= 8 ? 0.9 : 1.0;
    }
}

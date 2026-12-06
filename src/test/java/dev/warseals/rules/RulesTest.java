package dev.warseals.rules;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {
    private final ValorRules valor = new ValorRules(5, 10);

    @Test void deathLosesOneAndFloorsAtZero() {
        assertEquals(4, valor.afterDeath(5));
        assertEquals(0, valor.afterDeath(0));
    }

    @Test void killGainsOneAndCapsAtMax() {
        assertEquals(6, valor.afterKill(5));
        assertEquals(10, valor.afterKill(10));
    }

    @Test void tarnishedOnlyAtZero() {
        assertTrue(valor.tarnished(0));
        assertFalse(valor.tarnished(1));
    }

    @Test void damageMultipliers() {
        assertEquals(0.75, valor.damageMultiplier(0));
        assertEquals(0.75, valor.damageMultiplier(2));
        assertEquals(1.0, valor.damageMultiplier(5));
        assertEquals(1.10, valor.damageMultiplier(8));
        assertEquals(1.10, valor.damageMultiplier(10));
    }

    @Test void cooldownMultipliers() {
        assertEquals(1.0, valor.cooldownMultiplier(7));
        assertEquals(0.9, valor.cooldownMultiplier(8));
    }

    @Test void repeatKillWithinWindowNotRewardable() {
        KillLedger ledger = new KillLedger(30 * 60_000L);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        assertTrue(ledger.rewardable(a, b, 0));
        ledger.record(a, b, 0);
        assertFalse(ledger.rewardable(a, b, 29 * 60_000L));
        assertTrue(ledger.rewardable(a, c, 29 * 60_000L));
        assertTrue(ledger.rewardable(a, b, 30 * 60_000L));
    }

    @Test void selfKillNeverRewardable() {
        KillLedger ledger = new KillLedger(1000);
        UUID a = UUID.randomUUID();
        assertFalse(ledger.rewardable(a, a, 0));
    }

    @Test void cooldownsCountDown() {
        Cooldowns cd = new Cooldowns();
        UUID p = UUID.randomUUID();
        assertEquals(0, cd.remainingMillis(p, "x", 0));
        cd.start(p, "x", 10_000, 1_000);
        assertEquals(10_000, cd.remainingMillis(p, "x", 1_000));
        assertEquals(4_000, cd.remainingMillis(p, "x", 7_000));
        assertEquals(0, cd.remainingMillis(p, "x", 20_000));
        cd.clear(p);
        assertEquals(0, cd.remainingMillis(p, "x", 2_000));
    }

    @Test void statValueScalarOrList() {
        assertEquals(12, StatValue.of(List.of(8, 10, 12)).forTier(2));
        assertEquals(8, StatValue.of(List.of(8, 10, 12)).forTier(0));
        assertEquals(5, StatValue.of(5).forTier(0));
        assertEquals(5, StatValue.of(5).forTier(2));
        assertEquals(1.5, StatValue.of("1.5").forTier(1));
    }

    @Test void statValueRejectsBadList() {
        assertThrows(IllegalArgumentException.class, () -> StatValue.of(List.of(1, 2)));
    }
}

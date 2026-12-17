package dev.warseals.fx;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParticlesTest {
    @Test
    void zeroExpectedGivesNothing() {
        for (int i = 0; i < 100; i++) assertEquals(0, Particles.stochastic(0));
    }

    @Test
    void averagesToTheExpectedCount() {
        long total = 0;
        int runs = 20000;
        for (int i = 0; i < runs; i++) total += Particles.stochastic(2.3);
        double mean = total / (double) runs;
        assertTrue(Math.abs(mean - 2.3) < 0.05, "mean was " + mean);
    }

    @Test
    void capsLargeCounts() {
        for (int i = 0; i < 100; i++) assertTrue(Particles.stochastic(500) <= 49);
    }
}

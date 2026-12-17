package dev.warseals.mythic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MythicCoreTest {
    private static final List<String> EMBER = List.of(".F.B", "FMH.", ".NMF", "L.F.");
    private static final Map<Character, String> EMBER_KEY = Map.of(
            'F', "minecraft:fire_charge", 'M', "minecraft:magma_block", 'B', "minecraft:blaze_rod",
            'N', "minecraft:netherite_ingot", 'L', "minecraft:lava_bucket", 'H', "warseals:warheart");

    /** Lays a pattern into a 16-slot grid at (row, col), optionally mirrored. */
    private static String[] lay(List<String> shape, Map<Character, String> key, int row, int col, boolean mirror) {
        String[] g = new String[16];
        for (int r = 0; r < shape.size(); r++) {
            String line = shape.get(r);
            for (int c = 0; c < line.length(); c++) {
                char ch = line.charAt(mirror ? line.length() - 1 - c : c);
                if (ch == '.' || ch == ' ') continue;
                g[(row + r) * 4 + col + c] = key.get(ch);
            }
        }
        return g;
    }

    @Test void matchesExactAndMirrored() {
        var plain = AltarPattern.match(EMBER, EMBER_KEY, lay(EMBER, EMBER_KEY, 0, 0, false));
        assertTrue(plain.isPresent());
        assertFalse(plain.get().mirrored());
        var mirrored = AltarPattern.match(EMBER, EMBER_KEY, lay(EMBER, EMBER_KEY, 0, 0, true));
        assertTrue(mirrored.isPresent());
        assertTrue(mirrored.get().mirrored());
        assertEquals(10, plain.get().usedSlots().length);
    }

    @Test void rejectsExtraItem() {
        String[] g = lay(EMBER, EMBER_KEY, 0, 0, false);
        g[0] = "minecraft:dirt";
        assertTrue(AltarPattern.match(EMBER, EMBER_KEY, g).isEmpty());
    }

    @Test void rejectsMissingItem() {
        String[] g = lay(EMBER, EMBER_KEY, 0, 0, false);
        g[1] = null;
        assertTrue(AltarPattern.match(EMBER, EMBER_KEY, g).isEmpty());
    }

    @Test void smallPatternMatchesAnyOffset() {
        List<String> shape = List.of("AB", "C.");
        Map<Character, String> key = Map.of('A', "minecraft:a", 'B', "minecraft:b", 'C', "minecraft:c");
        var m = AltarPattern.match(shape, key, lay(shape, key, 2, 1, false));
        assertTrue(m.isPresent());
        assertEquals(2, m.get().row());
        assertEquals(1, m.get().col());
        // padded shapes are trimmed to their bounding box
        var padded = AltarPattern.match(List.of("....", ".AB.", ".C..", "...."), key, lay(shape, key, 0, 0, false));
        assertTrue(padded.isPresent());
    }

    @Test void fitsIn3x3() {
        String[] one = new String[16];
        one[15] = "minecraft:oak_planks";
        assertTrue(AltarPattern.fitsIn3x3(one).isPresent());
        String[] two = new String[16];
        two[0] = "minecraft:oak_planks";
        two[15] = "minecraft:oak_planks";
        assertTrue(AltarPattern.fitsIn3x3(two).isEmpty());
        assertTrue(AltarPattern.fitsIn3x3(new String[16]).isEmpty());
    }

    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID();

    @Test void claimUniqueBlocksOthers() {
        ClaimBook book = new ClaimBook();
        assertTrue(book.canClaim("emberfall", a, true));
        book.record("emberfall", a, "Al", 1, true);
        assertFalse(book.canClaim("emberfall", b, true));
        assertFalse(book.canClaim("emberfall", a, true));
        assertEquals("Al", book.claim("emberfall").orElseThrow().name());
    }

    @Test void claimPerPlayerAllowsOthersOnce() {
        ClaimBook book = new ClaimBook();
        book.record("emberfall", a, "Al", 1, false);
        assertFalse(book.canClaim("emberfall", a, false));
        assertTrue(book.canClaim("emberfall", b, false));
        assertTrue(book.claimBy(a, "emberfall").isPresent());
    }

    @Test void resetFreesAndKillsInstance() {
        ClaimBook book = new ClaimBook();
        UUID inst = book.record("emberfall", a, "Al", 1, true).instance();
        assertTrue(book.isLive("emberfall", inst));
        assertEquals(1, book.reset("emberfall"));
        assertFalse(book.isLive("emberfall", inst));
        assertTrue(book.canClaim("emberfall", b, true));
        book.record("duskfang", a, "Al", 1, true);
        book.record("duskfang", b, "Bo", 1, false);
        assertEquals(2, book.resetAll());
    }

    @Test void saveLoadRoundTrip() {
        ClaimBook book = new ClaimBook();
        ClaimBook.Claim c = book.record("emberfall", a, "Al", 42, true);
        ClaimBook.Claim d = book.record("hoarfang", b, "Bo", 7, false);
        ClaimBook back = ClaimBook.load(book.save());
        assertEquals(c, back.claim("emberfall").orElseThrow());
        assertEquals(d, back.claimBy(b, "hoarfang").orElseThrow());
        assertTrue(back.isLive("hoarfang", d.instance()));
    }

    @Test void headerInsertedOnceAtTop() {
        String yaml = "# ===\n# x\n# ===\n\nresource-pack:\n  a: 1\n";
        String out = ConfigHeader.ensureTopToggles(yaml);
        assertTrue(out.indexOf("enable-mythical-weapons: true") < out.indexOf("resource-pack:"));
        assertTrue(out.indexOf("enable-mythical-weapons: true") > out.lastIndexOf("# ==="));
        assertTrue(out.contains("mythical-weapons-unique-per-world: true"));
        assertEquals(out, ConfigHeader.ensureTopToggles(out));
    }
}

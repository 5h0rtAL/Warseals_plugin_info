package dev.warseals.mythic;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClaimBookSpareTest {
    @Test
    void spareCopiesAreLiveAndDoNotBlockCrafting() {
        ClaimBook book = new ClaimBook();
        UUID a = book.grantSpare("emberfall");
        UUID b = book.grantSpare("emberfall");
        assertTrue(book.isLive("emberfall", a));
        assertTrue(book.isLive("emberfall", b));
        assertTrue(book.canClaim("emberfall", UUID.randomUUID(), true), "a spare must not stop the one craft");
    }

    @Test
    void craftedClaimStillBlocksSecondCraft() {
        ClaimBook book = new ClaimBook();
        ClaimBook.Claim c = book.record("skyrend", UUID.randomUUID(), "Ann", 0L, true);
        assertTrue(book.isLive("skyrend", c.instance()));
        assertFalse(book.canClaim("skyrend", UUID.randomUUID(), true));
    }

    @Test
    void sparesSurviveSaveAndLoad() {
        ClaimBook book = new ClaimBook();
        UUID spare = book.grantSpare("hoarfang");
        ClaimBook loaded = ClaimBook.load(book.save());
        assertTrue(loaded.isLive("hoarfang", spare));
    }

    @Test
    void resetClearsSpares() {
        ClaimBook book = new ClaimBook();
        UUID spare = book.grantSpare("duskfang");
        book.reset("duskfang");
        assertFalse(book.isLive("duskfang", spare));
    }
}

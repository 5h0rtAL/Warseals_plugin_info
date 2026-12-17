package dev.warseals.item;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemIdsTest {
    @Test
    void titlesEachUnderscoreWord() {
        assertEquals("Netherite_Sword", ItemIds.title("NETHERITE_SWORD"));
        assertEquals("Amethyst_Shard", ItemIds.title("amethyst_shard"));
        assertEquals("Paper", ItemIds.title("PAPER"));
    }

    @Test
    void skipsEmptyWords() {
        assertEquals("Lodestone", ItemIds.title("LODESTONE"));
        assertEquals("A_B", ItemIds.title("A__B"));
    }
}

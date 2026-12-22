package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.core.types.FilterType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterEntriesTest {

    private static final FilterType<Item> ITEMS = new FilterType<>(Registries.ITEM);

    @Test
    void kinds(){
        assertEquals(FilterEntries.Kind.ID, FilterEntries.kindOf("minecraft:stone"));
        assertEquals(FilterEntries.Kind.ID, FilterEntries.kindOf("stone"));
        assertEquals(FilterEntries.Kind.ID, FilterEntries.kindOf(""));
        assertEquals(FilterEntries.Kind.TAG, FilterEntries.kindOf("#c:ores"));
        assertEquals(FilterEntries.Kind.TAG, FilterEntries.kindOf("  #c:ores"));
        assertEquals(FilterEntries.Kind.MODID, FilterEntries.kindOf("@create"));
    }

    @Test
    void pastedEntries(){
        FilterEntries.Pasted pasted = FilterEntries.parsePaste("minecraft:stone, #c:ores\n@create");
        assertFalse(pasted.blacklist());
        assertEquals(List.of("minecraft:stone", "#c:ores", "@create"), pasted.entries());
    }

    @Test
    void pastedBlacklistWithLoneBang(){
        FilterEntries.Pasted pasted = FilterEntries.parsePaste("!, minecraft:stone, #c:ores");
        assertTrue(pasted.blacklist());
        assertEquals(List.of("minecraft:stone", "#c:ores"), pasted.entries());
    }

    @Test
    void pastedBlacklistWithBangInFrontOfTheFirstEntry(){
        FilterEntries.Pasted pasted = FilterEntries.parsePaste("!stone\ndirt");
        assertTrue(pasted.blacklist());
        assertEquals(List.of("stone", "dirt"), pasted.entries());
        FilterEntries.Pasted spaced = FilterEntries.parsePaste("! stone");
        assertTrue(spaced.blacklist());
        assertEquals(List.of("stone"), spaced.entries());
    }

    @Test
    void bangOnlyCountsAtTheStart(){
        FilterEntries.Pasted pasted = FilterEntries.parsePaste("stone, !");
        assertFalse(pasted.blacklist());
        assertEquals(List.of("stone", "!"), pasted.entries());
    }

    @Test
    void pastedBracketList(){
        FilterEntries.Pasted pasted = FilterEntries.parsePaste("[\"!\", \"minecraft:stone\"]");
        assertTrue(pasted.blacklist());
        assertEquals(List.of("minecraft:stone"), pasted.entries());
    }

    @Test
    void emptyPaste(){
        FilterEntries.Pasted pasted = FilterEntries.parsePaste("  ");
        assertFalse(pasted.blacklist());
        assertEquals(List.of(), pasted.entries());
    }

    @Test
    void normalizesIds(){
        assertEquals("minecraft:stone", FilterEntries.normalize(ITEMS, "stone"));
        assertEquals("minecraft:stone", FilterEntries.normalize(ITEMS, "  minecraft:stone "));
        assertEquals("create:andesite_casing", FilterEntries.normalize(ITEMS, "create:andesite_casing"));
    }

    @Test
    void normalizesTagsAndModIds(){
        assertEquals("#c:ores", FilterEntries.normalize(ITEMS, "#c:ores"));
        assertEquals("#minecraft:logs", FilterEntries.normalize(ITEMS, "# logs"));
        assertEquals("@create", FilterEntries.normalize(ITEMS, "@create"));
        assertEquals("@create", FilterEntries.normalize(ITEMS, " @ create "));
    }

    @Test
    void refusesEmptyEntries(){
        assertThrows(InvalidValueException.class, () -> FilterEntries.normalize(ITEMS, ""));
        assertThrows(InvalidValueException.class, () -> FilterEntries.normalize(ITEMS, "   "));
    }

    @Test
    void refusesSeveralEntries(){
        assertThrows(InvalidValueException.class, () -> FilterEntries.normalize(ITEMS, "stone, dirt"));
    }

    @Test
    void refusesNonsense(){
        assertThrows(InvalidValueException.class, () -> FilterEntries.normalize(ITEMS, "Not Valid"));
        assertThrows(InvalidValueException.class, () -> FilterEntries.normalize(ITEMS, "@Bad Mod"));
        assertThrows(InvalidValueException.class, () -> FilterEntries.normalize(ITEMS, "#"));
    }

    @Test
    void entryTypeUsesTheSameRules(){
        FilterEntryType type = new FilterEntryType(ITEMS);
        assertEquals("minecraft:dirt", type.parseText("dirt"));
        assertEquals("#c:ores", type.toText("#c:ores"));
        assertThrows(InvalidValueException.class, () -> type.parseText(""));
    }
}

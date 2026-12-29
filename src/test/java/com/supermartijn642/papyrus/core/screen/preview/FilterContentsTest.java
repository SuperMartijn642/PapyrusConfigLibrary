package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.value.Filter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterContentsTest {

    @Test
    void entriesThatMatchNothingAreNamed(){
        Filter<Item> filter = Filter.blacklist(Registries.ITEM, "minecraft:bedrock", "@create", "minecraft:no_such_item", "#minecraft:planks");
        FilterContents contents = FilterContents.of(BuiltInRegistries.ITEM, filter, false);
        assertEquals(1, contents.items().size());
        assertTrue(contents.items().get(0).is(Items.BEDROCK));
        assertEquals(List.of("@create", "minecraft:no_such_item"), contents.unmatched());
        assertEquals(List.of("#minecraft:planks"), contents.uncounted());
        assertEquals(List.of(
            "2 entries match nothing right now: @create, minecraft:no_such_item.",
            "With other mods or data packs they can match items.",
            "Tags are only known in a world, so 1 entry isn't counted: #minecraft:planks."
        ), contents.notes().stream().map(Message::getText).toList());
    }

    @Test
    void longListsOfEntriesAreCutShort(){
        Filter<Item> filter = Filter.whitelist(Registries.ITEM, "@a", "@b", "@c", "@d", "@e", "@f", "@g");
        FilterContents contents = FilterContents.of(BuiltInRegistries.ITEM, filter, false);
        assertTrue(contents.items().isEmpty());
        assertEquals("7 entries match nothing right now: @a, @b, @c, @d, @e and 2 more.", contents.notes().get(0).getText());
    }

    @Test
    void aFilterThatMatchesHasNothingToSay(){
        FilterContents contents = FilterContents.of(BuiltInRegistries.ITEM, Filter.whitelist(Registries.ITEM, "minecraft:stone"), false);
        assertTrue(contents.notes().isEmpty());
    }
}

package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.Filter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.supermartijn642.papyrus.core.types.TypeAsserts.assertInvalid;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.message;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.roundTrip;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The parts of the registry, tag and filter types that work without a bootstrapped game: reading, writing, text and
 * network forms. Matching holders and checking ids against registries needs the game's registries and is not covered.
 */
class RegistryTypesTest {

    private static final ResourceKey<Item> STONE = ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("minecraft", "stone"));

    @Test
    void registryKeys(){
        ValueType<ResourceKey<Item>> type = ValueTypes.registryType(Registries.ITEM);
        roundTrip(type, STONE);
        assertEquals("minecraft:stone", type.write(STONE).asString());
        assertEquals(STONE, type.read(ConfigElement.of("stone")));
        ResourceKey<Item> unknown = type.read(ConfigElement.of("othermod:thing"));
        assertEquals("othermod:thing", unknown.location().toString(), "ids of other mods are kept");
        assertInvalid(() -> type.read(ConfigElement.of("Not Valid")));
        assertInvalid(() -> type.read(ConfigElement.of(3L)));
        assertSame(STONE, type.correct(STONE));
        assertEquals("Format: namespace:path, an entry of minecraft:item", type.getHint());
    }

    @Test
    void tags(){
        ValueType<TagKey<Item>> type = ValueTypes.tagType(Registries.ITEM);
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));
        roundTrip(type, tag);
        assertEquals("#c:ores", type.write(tag).asString());
        assertEquals(tag, type.read(ConfigElement.of("#c:ores")));
        assertEquals(tag, type.read(ConfigElement.of("c:ores")), "the # is optional");
        assertInvalid(() -> type.read(ConfigElement.of("#Bad Tag")));
    }

    @Test
    void checksWithoutRegistriesNeverThrow(){
        // No platform and no bootstrapped registries here: the checks are skipped instead of failing
        assertDoesNotThrow(() -> ValueTypes.registryType(Registries.ITEM).checkLoaded(STONE));
        assertDoesNotThrow(() -> ValueTypes.tagType(Registries.ITEM).checkLoaded(TagKey.create(Registries.ITEM, STONE.location())));
        assertDoesNotThrow(() -> ValueTypes.filterType(Registries.ITEM).checkLoaded(Filter.whitelist(Registries.ITEM, "minecraft:stone", "#c:ores")));
    }

    @Test
    void filtersAreArraysOfEntries(){
        ValueType<Filter<Item>> type = ValueTypes.filterType(Registries.ITEM);
        Filter<Item> whitelist = Filter.whitelist(Registries.ITEM, "minecraft:stone", "#c:ores", "@create");
        roundTrip(type, whitelist);
        ConfigArray array = type.write(whitelist).asArray();
        assertEquals(3, array.size());
        assertEquals("minecraft:stone", array.get(0).asString());
        assertEquals("#c:ores", array.get(1).asString());
        assertEquals("@create", array.get(2).asString());

        Filter<Item> blacklist = Filter.blacklist(Registries.ITEM, "minecraft:dirt");
        roundTrip(type, blacklist);
        ConfigArray written = type.write(blacklist).asArray();
        assertEquals(2, written.size());
        assertEquals("!", written.get(0).asString());
        assertEquals("minecraft:dirt", written.get(1).asString());
        assertFalse(type.read(written).isWhitelist());
        roundTrip(type, Filter.whitelist(Registries.ITEM));
        roundTrip(type, Filter.blacklist(Registries.ITEM));
    }

    @Test
    void filterSplitsEntriesByKind(){
        Filter<Item> filter = Filter.whitelist(Registries.ITEM, "stone", "#c:ores", "@create", "minecraft:stone", "#c:ores", "othermod:unknown");
        assertTrue(filter.isWhitelist());
        assertEquals(Set.of(ResourceLocation.fromNamespaceAndPath("minecraft", "stone"), ResourceLocation.fromNamespaceAndPath("othermod", "unknown")), filter.getIds());
        assertEquals(Set.of(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"))), filter.getTags());
        assertEquals(Set.of("create"), filter.getModids());
        assertEquals(List.of("minecraft:stone", "#c:ores", "@create", "othermod:unknown"), filter.getEntries(), "entries are normalized without duplicates");
        assertEquals(Registries.ITEM, filter.getRegistry());
    }

    @Test
    void filterReadsAreLenient(){
        ValueType<Filter<Item>> type = ValueTypes.filterType(Registries.ITEM);
        Filter<Item> lone = type.read(ConfigElement.of("minecraft:stone"));
        assertEquals(List.of("minecraft:stone"), lone.getEntries(), "a lone string is a list of one");
        assertTrue(lone.isWhitelist());
        ConfigArray array = new ConfigArray();
        array.add(ConfigElement.of("  !  "));
        array.add(ConfigElement.of(" #c:ores "));
        Filter<Item> blacklist = type.read(array);
        assertFalse(blacklist.isWhitelist());
        assertEquals(List.of("#c:ores"), blacklist.getEntries());
        ConfigArray attached = new ConfigArray();
        attached.add(ConfigElement.of("!minecraft:stone"));
        assertFalse(type.read(attached).isWhitelist(), "a ! in front of the first entry works too");
        assertEquals(List.of("minecraft:stone"), type.read(attached).getEntries());
    }

    @Test
    void filterReadsRejectBadEntries(){
        ValueType<Filter<Item>> type = ValueTypes.filterType(Registries.ITEM);
        assertInvalid(() -> type.read(ConfigElement.of(5L)));
        assertEquals("'@Bad Mod' is not a valid mod id", message(() -> type.parseText("@Bad Mod")));
        assertEquals("'#Bad Tag' is not a valid tag, use #namespace:path", message(() -> type.parseText("#Bad Tag")));
        assertEquals("'Not Valid' is not a valid id, tag (#) or mod id (@)", message(() -> type.parseText("Not Valid")));
        ConfigArray array = new ConfigArray();
        array.add(ConfigElement.of(true));
        assertInvalid(() -> type.read(array));
        assertThrows(IllegalArgumentException.class, () -> Filter.whitelist(Registries.ITEM, "Not Valid"));
    }

    @Test
    void filterKeepsTheReadableEntries(){
        ValueType<Filter<Item>> type = ValueTypes.filterType(Registries.ITEM);
        ConfigArray array = new ConfigArray();
        array.add(ConfigElement.of("!"));
        array.add(ConfigElement.of("minecraft:stone"));
        array.add(ConfigElement.of("Minecraft:Stone"));
        array.add(ConfigElement.of("@Create"));
        array.add(ConfigElement.of(7L));
        array.add(ConfigElement.of("#c:ores"));
        InvalidValueException e = assertThrows(InvalidValueException.class, () -> type.read(array));
        assertTrue(e.getMessage().contains("'Minecraft:Stone' is not a valid id"), e.getMessage());
        assertTrue(e.getMessage().contains("'@Create' is not a valid mod id"), e.getMessage());
        @SuppressWarnings("unchecked")
        Filter<Item> partial = (Filter<Item>)e.getPartialValue();
        assertNotNull(partial);
        assertFalse(partial.isWhitelist());
        assertEquals(List.of("minecraft:stone", "#c:ores"), partial.getEntries());

        ConfigArray allBad = new ConfigArray();
        allBad.add(ConfigElement.of("Not Valid"));
        assertNull(assertThrows(InvalidValueException.class, () -> type.read(allBad)).getPartialValue());
        assertNull(assertThrows(InvalidValueException.class, () -> type.read(ConfigElement.of(5L))).getPartialValue());
    }

    @Test
    void emptyIdsAreRejected(){
        assertInvalid(() -> ValueTypes.registryType(Registries.ITEM).read(ConfigElement.of("")));
        assertInvalid(() -> ValueTypes.registryType(Registries.ITEM).read(ConfigElement.of("minecraft:")));
        assertInvalid(() -> ValueTypes.tagType(Registries.ITEM).read(ConfigElement.of("#")));
        ValueType<Filter<Item>> type = ValueTypes.filterType(Registries.ITEM);
        ConfigArray array = new ConfigArray();
        array.add(ConfigElement.of(""));
        assertInvalid(() -> type.read(array));
        assertInvalid(() -> type.read(ConfigElement.of("#")));
        assertThrows(IllegalArgumentException.class, () -> Filter.whitelist(Registries.ITEM, ""));
        assertEquals(List.of("minecraft:stone"), type.parseText("minecraft:stone, ").getEntries(), "a trailing comma adds nothing");
        assertEquals(List.of("a:b", "c:d"), type.parseText("[a:b, , c:d,]").getEntries());
    }

    @Test
    void filterText(){
        ValueType<Filter<Item>> type = ValueTypes.filterType(Registries.ITEM);
        assertEquals("minecraft:stone, #c:ores", type.toText(Filter.whitelist(Registries.ITEM, "stone", "#c:ores")));
        assertEquals("!, minecraft:stone", type.toText(Filter.blacklist(Registries.ITEM, "stone")));
        assertEquals(List.of("a:b", "#c:d"), type.parseText("[a:b, #c:d]").getEntries());
        assertEquals(List.of(), type.parseText("").getEntries());
        assertFalse(type.parseText("!, a:b").isWhitelist());
    }

    @Test
    void filterEquality(){
        ValueType<Filter<Item>> type = ValueTypes.filterType(Registries.ITEM);
        Filter<Item> a = Filter.whitelist(Registries.ITEM, "a:b", "#c:d");
        assertTrue(type.areEqual(a, Filter.whitelist(Registries.ITEM, "#c:d", "a:b")), "the order doesn't matter");
        assertFalse(type.areEqual(a, Filter.blacklist(Registries.ITEM, "a:b", "#c:d")));
        assertFalse(type.areEqual(a, Filter.whitelist(Registries.ITEM, "a:b")));
    }
}

package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.CategoryBuilder;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.screen.ThemeColour;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.preview.PreviewSound;
import com.supermartijn642.papyrus.api.screen.preview.Previews;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.DoubleRange;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.api.value.IntRange;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import com.supermartijn642.papyrus.api.value.Size;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Locale;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * A config with every kind of value, for trying the screens in Papyrus's own development runs: {@code
 * papyrus-showcase-common.toml}. Only built when the system property {@code papyrus.showcase} is true, which Papyrus's
 * build sets for its runs, so mods that depend on Papyrus never get it.
 */
public final class ShowcaseConfig {

    public static final String PROPERTY = "papyrus.showcase";

    static{
        build();
    }

    // Also called by tests, which start each with an empty config manager
    static void build(){
        ConfigBuilder builder = Papyrus.builder(Papyrus.MODID, "showcase", ConfigSide.COMMON);

        CategoryBuilder basics = builder.push("basics").comment("One value of each simple type.").icon(() -> Items.CRAFTING_TABLE);
        ConfigValue<Boolean> enabled = builder.booleanValue("enabled")
            .comment("Turns the feature on. Turning it off greys out the values that depend on it.")
            .defaultValue(true)
            .live()
            .perWorld();
        ConfigValue<Integer> radius = builder.intValue("radius")
            .comment("A whole number between 1 and 16.")
            .range(1, 16)
            .defaultValue(4)
            .live()
            .perWorld()
            .condition(Condition.value(enabled))
            .preview(context -> Previews.sphere(context::getValue));
        builder.longValue("seed")
            .comment("A long number without limits.")
            .defaultValue(1234567890123L)
            .rejoin();
        builder.floatValue("speed")
            .comment("A decimal number between 0 and 2.")
            .range(0, 2)
            .defaultValue(1.0f)
            .live()
            .perWorld()
            .condition(Condition.value(enabled));
        builder.doubleValue("chance")
            .comment("A chance between 0 and 1.")
            .range(0, 1)
            .defaultValue(0.25)
            .live()
            .description(value -> Message.literal("Happens about " + Math.round(value * 100) + "% of the time."));
        builder.stringValue("greeting")
            .comment("Any text up to 32 characters.")
            .maxLength(32)
            .defaultValue("Hello there")
            .live()
            .preview(context -> {
                boolean[] shouting = new boolean[1];
                Widget greeting = Previews.draw(30, (draw, area) -> draw.centeredText(
                    Message.literal(shouting[0] ? context.getValue().toUpperCase(Locale.ROOT) : context.getValue()),
                    area.x() + area.width() / 2, area.y() + (area.height() - draw.getText().lineHeight()) / 2, ThemeColour.TEXT.argb(), false));
                return Previews.withButtons(
                    Previews.captioned(greeting, () -> Message.literal(context.areTagsKnown() ? "Tags are known" : "Tags aren't known yet")),
                    Previews.button(() -> Message.literal(shouting[0] ? "Quieter" : "Shout"), () -> shouting[0] = !shouting[0]));
            });
        builder.stringValue("code")
            .comment("Text that must be 3 to 6 capital letters.")
            .length(3, 6)
            .pattern("[A-Z]+", Message.literal("Only capital letters"))
            .defaultValue("ABC")
            .gameRestart();
        ConfigValue<Shape> shape = builder.enumValue("shape", Shape.class)
            .comment("One of a few choices.")
            .defaultValue(Shape.CIRCLE)
            .live()
            .perWorld();
        builder.intValue("maxTargets")
            .comment("A number with a special choice: -1 means no limit.")
            .range(1, 64)
            .specialValue(-1, Message.literal("No limit"))
            .defaultValue(-1)
            .live();
        builder.intValue("maxEntities")
            .comment("A wide range, set with the slider or the field.")
            .range(0, 1500)
            .defaultValue(200)
            .live();
        builder.enumValue("hud", Hud.class)
            .comment("Many choices. Click for the list, or scroll to step through them.")
            .optionName(Hud.BAR_AND_NUMBERS, "Bar with numbers")
            .defaultValue(Hud.BAR)
            .live();
        // Set after the values it reads exist
        basics.preview(context -> Previews.captioned(
            Previews.chunkGrid(() -> context.get(radius), (x, z) -> context.get(enabled) && context.get(shape).contains(x, z, context.get(radius))),
            () -> context.getSelected() == radius ? Message.literal("A radius of " + context.get(radius)) : null
        ));
        builder.pop();

        CategoryBuilder special = builder.push("special").comment("Values with their own editors.").icon(() -> Items.AMETHYST_SHARD);
        builder.colourValue("tint")
            .comment("A colour without transparency.")
            .defaultValue(0xFF3FA9F5)
            .live()
            .preview(context -> Previews.draw(48, (draw, area) -> {
                int size = Math.min(area.height(), (area.width() - 4) / 2);
                int x = area.x() + (area.width() - size * 2 - 4) / 2;
                draw.pushClip(area.x(), area.y(), area.width(), area.height());
                draw.item(Items.DIAMOND, x, area.y(), size);
                draw.blockTexture(ResourceLocation.withDefaultNamespace("block/water_still"), x + size + 4, area.y(), size, size, context.getValue());
                draw.popClip();
            }));
        builder.colourValue("overlay")
            .comment("A colour with transparency.")
            .withAlpha()
            .defaultValue(0x80FF8800)
            .live();
        ConfigValue<Long> cooldown = builder.durationValue("cooldown", DurationUnit.TICKS)
            .comment("A duration, given to the mod in ticks.")
            .range(0, 20 * 60 * 10)
            .defaultValue(100)
            .live()
            .preview(context -> {
                // A charge that fills up in the cooldown's time
                IntSupplier length = () -> (int)Math.max(1000, context.getValue() * 50);
                return Previews.animated(30, length, () -> length.getAsInt() / 2, (draw, area, time) -> {
                    int height = 8, y = area.y() + (area.height() - height) / 2;
                    draw.fill(area.x(), y, area.width(), height, ThemeColour.SEPARATOR.argb());
                    draw.fill(area.x(), y, (int)(area.width() * Math.min(1, (double)time / length.getAsInt())), height, ThemeColour.GREEN.argb());
                });
            });
        builder.intRangeValue("spawnHeight", -64, 320)
            .comment("A range of heights.")
            .defaultValue(new IntRange(0, 64))
            .live();
        builder.durationValue("flash", DurationUnit.MILLISECONDS)
            .comment("A duration, given to the mod in milliseconds.")
            .range(0, 10000)
            .defaultValue(250)
            .live();
        builder.intRangeWithDefaultValue("veinSize", 1, 32)
            .comment("A range of sizes, with the size veins usually have.")
            .defaultName(Message.literal("Usual size"))
            .defaultValue(new IntRangeWithDefault(3, 11, 8))
            .live();
        builder.intRangeWithDefaultValue("groupSize", 1, 24)
            .comment("A range with the number it starts at.")
            .defaultValue(new IntRangeWithDefault(2, 6, 4))
            .live();
        // One value that replaced two old keys
        builder.intRangeValue("veinHeight", -64, 320)
            .comment("The heights veins are found at.")
            .defaultValue(new IntRange(-16, 48))
            .migrateFromKeys(List.of("veinLowest", "veinHighest"), old -> {
                int lowest = old.get("veinLowest", ValueTypes.intType(), -16);
                int highest = old.get("veinHighest", ValueTypes.intType(), 48);
                return new IntRange(Math.min(lowest, highest), Math.max(lowest, highest));
            })
            .live();
        ConfigValue<DoubleRange> damage = builder.doubleRangeValue("damage", 0, 100)
            .comment("A range of decimal numbers.")
            .defaultValue(new DoubleRange(2.5, 7.5))
            .live();
        builder.sizeValue("gridSize", 6, 9)
            .comment("Rows and columns, at most 6 by 9.")
            .defaultValue(new Size(3, 9))
            .live()
            .preview(context -> Previews.slotGrid(() -> context.getValue().columns(), () -> context.getValue().rows()));
        builder.identifierValue("sound")
            .comment("Any id.")
            .defaultValue(ResourceLocation.withDefaultNamespace("block.note_block.bell"))
            .live()
            .preview(context -> Previews.sound(
                PreviewSound.of(Message.literal("Chosen sound"), () -> SoundEvent.createVariableRangeEvent(context.getValue()), SoundSource.BLOCKS),
                PreviewSound.of(Message.literal("Lever"), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS).pitch(() -> 0.6)
            ));
        special.preview(context -> Previews.tooltip(() -> List.of(
            Message.literal("Showcase sword"),
            Message.literal(context.get(damage).min() + " to " + context.get(damage).max() + " damage"),
            Message.literal(context.get(cooldown) / 20f + " s cooldown")
        )));
        builder.pop();

        // Values can have an item too
        builder.push("registries").comment("Values that pick from the game's registries.").icon(() -> Items.BOOKSHELF);
        builder.registryValue("reward", Registries.ITEM)
            .comment("An item.")
            .icon(() -> Items.CHEST)
            .defaultValue(ResourceKey.create(Registries.ITEM, ResourceLocation.withDefaultNamespace("diamond")))
            .live();
        builder.registryValue("mob", Registries.ENTITY_TYPE)
            .comment("A kind of entity.")
            .icon(() -> Items.EGG)
            .defaultValue(ResourceKey.create(Registries.ENTITY_TYPE, ResourceLocation.withDefaultNamespace("creeper")))
            .live();
        builder.tagValue("minable", Registries.BLOCK)
            .comment("A block tag.")
            .icon(() -> Items.IRON_PICKAXE)
            .defaultValue(TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores")))
            .live();
        builder.<Block>filterValue("allowedBlocks", Registries.BLOCK)
            .comment("Blocks by id, tag or mod, as a whitelist or a blacklist.")
            .icon(() -> Items.STONE)
            .defaultValue(Filter.whitelist(Registries.BLOCK, "minecraft:stone", "#c:ores", "@minecraft"))
            .live();
        builder.<Item>filterValue("bannedItems", Registries.ITEM)
            .comment("A blacklist of items.")
            .icon(() -> Items.BARRIER)
            // The mod entry shows what an entry that matches nothing looks like without that mod
            .defaultValue(Filter.blacklist(Registries.ITEM, "minecraft:bedrock", "@create"))
            .live();
        builder.pop();

        builder.push("lists").comment("Lists of values.").icon(() -> Items.WRITABLE_BOOK);
        builder.listValue("names", ValueTypes.stringType())
            .comment("A list of names, at most 8, no duplicates.")
            .size(0, 8)
            .noDuplicates()
            .defaultValue(List.of("Alex", "Steve"))
            .live();
        builder.listValue("levels", ValueTypes.intType(0, 100))
            .comment("A list of numbers between 0 and 100.")
            .defaultValue(List.of(10, 20, 40))
            .live();
        builder.listValue("blocks", ValueTypes.registryType(Registries.BLOCK))
            .comment("A list of blocks.")
            .defaultValue(List.of(ResourceKey.create(Registries.BLOCK, ResourceLocation.withDefaultNamespace("stone"))))
            .live();
        builder.pop();

        builder.push("machines").comment("One row per machine tier.").icon(() -> Items.BLAST_FURNACE).table().perWorld();
        machineTier(builder, "basic", () -> Items.FURNACE, 1000, 20, 1.0);
        machineTier(builder, "advanced", () -> Items.SMOKER, 8000, 80, 2.0);
        machineTier(builder, "elite", () -> Items.BLAST_FURNACE, 64000, 320, 4.0);
        builder.pop();

        builder.push("checks").comment("Values checked against each other.");
        ConfigValue<Integer> minimum = builder.intValue("minimum")
            .comment("Must not be more than the maximum.")
            .range(0, 100)
            .defaultValue(10)
            .live()
            .perWorld();
        ConfigValue<Integer> maximum = builder.intValue("maximum")
            .comment("Must not be less than the minimum.")
            .range(0, 100)
            .defaultValue(90)
            .live();
        builder.check(values -> values.get(minimum) <= values.get(maximum), Message.literal("The minimum is more than the maximum"), minimum, maximum);
        builder.intValue("even")
            .comment("Must be an even number.")
            .defaultValue(2)
            .validate(value -> value % 2 == 0, Message.literal("Must be even"))
            .live();
        builder.pop();

        builder.push("advanced").comment("Only shown with advanced values on.").advanced();
        builder.intValue("threads")
            .comment("An advanced setting.")
            .range(1, 16)
            .defaultValue(2)
            .gameRestart();
        builder.booleanValue("debugLogging")
            .comment("Another advanced setting.")
            .defaultValue(false)
            .live();
        builder.pop();

        builder.push("integration").comment("Only active with another mod installed.").condition(Condition.modLoaded("create"));
        builder.booleanValue("useCreatePower")
            .comment("Inactive unless Create is installed.")
            .defaultValue(true)
            .live();
        builder.pop();

        builder.push("power").comment("Sections inside sections.").icon(() -> Items.REDSTONE);
        ConfigValue<Boolean> usePower = builder.booleanValue("usePower").comment("Whether machines need power.").defaultValue(true).live();
        builder.push("storage").comment("Where power is kept.").icon(() -> Items.REDSTONE_BLOCK);
        ConfigValue<Integer> batterySize = builder.intValue("batterySize").comment("How much one battery holds.").range(1, 100).defaultValue(20).live();
        builder.push("upgrades").comment("Upgrades for batteries.");
        builder.intValue("maximumUpgrades").comment("How many upgrades fit in one battery.").range(0, 8).defaultValue(4).live();
        builder.pop();
        builder.pop();
        builder.push("cables").comment("How power moves.").icon(() -> Items.LIGHTNING_ROD);
        builder.intValue("cableLength").comment("How long one cable can be.").range(1, 64).defaultValue(16).live();
        builder.pop();
        builder.intValue("fuelTime")
            .comment("How long fuel burns when machines don't need power.")
            .range(1, 200)
            .defaultValue(80)
            .live()
            .condition(Condition.not(Condition.value(usePower)));
        builder.intValue("machinePower")
            .comment("How much power a machine takes.")
            .range(1, 100)
            .defaultValue(5)
            .description((value, values) -> Message.literal("Takes " + value + " of the " + values.get(batterySize) + " power in a battery."))
            .live();
        builder.pop();

        builder.push("loot").comment("A table with short controls.").icon(() -> Items.CHEST).table();
        lootDrop(builder, "zombie", new IntRange(0, 2));
        lootDrop(builder, "cave_spider", new IntRange(1, 4));
        lootDrop(builder, "wandering_trader", new IntRange(2, 8));
        builder.pop();

        builder.push("automation_and_item_transport").comment("A section and a setting with long names.").icon(() -> Items.HOPPER);
        builder.intValue("maximumItemsMovedPerTickBetweenContainers")
            .comment("How many items are moved each tick between two containers, for every pipe which connects them.")
            .range(1, 64)
            .defaultValue(8)
            .live();
        builder.pop();

        builder.build();
    }

    private ShowcaseConfig(){
    }

    private static void machineTier(ConfigBuilder builder, String tier, Supplier<Item> machine, int capacity, int transfer, double speed){
        builder.push(tier).icon(machine);
        builder.intValue("capacity").comment("How much energy the machine stores.").range(0, 1000000).defaultValue(capacity).live();
        builder.intValue("transfer").comment("How much energy the machine takes per tick.").range(0, 10000).defaultValue(transfer).live();
        builder.doubleValue("speed").comment("How fast the machine works.").range(0.1, 10).defaultValue(speed).live();
        builder.pop();
    }

    private static void lootDrop(ConfigBuilder builder, String mob, IntRange amount){
        builder.push(mob);
        builder.booleanValue("drops").comment("Whether the mob drops anything.").defaultValue(true).live();
        builder.intRangeValue("amount", 0, 64).comment("How many items the mob drops.").defaultValue(amount).live();
        builder.pop();
    }

    public enum Hud {
        BAR, NUMBERS, BAR_AND_NUMBERS, WHEN_LOOKING, WHEN_SNEAKING, HIDDEN
    }

    public enum Shape {
        CIRCLE, SQUARE, TRIANGLE, DIAMOND;

        boolean contains(int x, int z, int radius){
            return switch(this){
                case CIRCLE -> x * x + z * z <= radius * radius;
                case SQUARE -> true;
                case TRIANGLE -> 2 * Math.abs(x) <= z + radius;
                case DIAMOND -> Math.abs(x) + Math.abs(z) <= radius;
            };
        }
    }
}

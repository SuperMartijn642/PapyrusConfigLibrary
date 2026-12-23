package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ChangeCause;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.EditResult;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusCore;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class CodeEditsTest extends CoreTestBase {

    private static final String COMMON_FILE = "testmod-common.toml";
    private static final String CLIENT_FILE = "testmod-client.toml";

    private final List<String> radiusChanges = new ArrayList<>();
    private final List<ChangeCause> causes = new ArrayList<>();
    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> low;
    private ConfigValue<Integer> high;
    private ConfigValue<Integer> late;
    private ConfigValue<List<String>> names;
    private ConfigValue<Integer> zoom;

    private void build(){
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = common.intValue("radius").comment("How far it reaches.").range(1, 6).defaultValue(2).live().perWorld()
            .onChange((oldValue, newValue) -> this.radiusChanges.add(oldValue + "->" + newValue));
        this.low = common.intValue("low").defaultValue(1).live();
        this.high = common.intValue("high").defaultValue(5).live();
        this.late = common.intValue("late").defaultValue(1).gameRestart();
        this.names = common.listValue("names", ValueTypes.stringType()).defaultValue(List.of("a")).live();
        common.check(values -> values.get(this.low) <= values.get(this.high), Message.literal("Low must not be above high"), this.low, this.high);
        common.onChange(changes -> this.causes.add(changes.getCause()));
        common.build();
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        this.zoom = client.intValue("zoom").defaultValue(1).live();
        client.build();
    }

    private static EditResult.Reason reason(EditResult result){
        assertFalse(result.isAccepted());
        assertNotNull(result.getMessage());
        return result.refusals().get(0).reason();
    }

    @Test
    public void setsAtOnceAndSavesLater() throws Exception{
        this.build();
        String before = this.readConfig(COMMON_FILE);
        this.platform.taskSides.clear();
        for(int i = 3; i <= 5; i++){
            EditResult result = this.radius.set(i);
            assertTrue(result.isAccepted());
            assertFalse(result.isCorrected());
            assertNull(result.getMessage());
            assertEquals(i, this.radius.get());
        }
        assertEquals(List.of("2->3", "3->4", "4->5"), this.radiusChanges);
        assertEquals(List.of(ChangeCause.CODE, ChangeCause.CODE, ChangeCause.CODE), this.causes);
        assertEquals(List.of(true, true, true), this.platform.taskSides);
        assertEquals(before, this.readConfig(COMMON_FILE));

        CodeEdits.saveAll();
        assertEquals(before.replace("radius = 2", "radius = 5"), this.readConfig(COMMON_FILE));
        assertTrue(this.readConfig(COMMON_FILE).contains("How far it reaches."));
        assertFalse(ConfigManager.getConfig("testmod-common").getFile().hasUnsaved());

        // The same value again changes nothing
        assertTrue(this.radius.set(5).isAccepted());
        assertEquals(3, this.causes.size());
        assertFalse(ConfigManager.getConfig("testmod-common").getFile().hasUnsaved());
    }

    @Test
    public void theTimerSaves() throws Exception{
        this.build();
        this.zoom.set(4);
        long end = System.nanoTime() + 10_000_000_000L;
        while(!this.readConfig(CLIENT_FILE).contains("zoom = 4") && System.nanoTime() < end)
            Thread.sleep(50);
        assertTrue(this.readConfig(CLIENT_FILE).contains("zoom = 4"));
    }

    @Test
    public void setsSeveralValuesTogether(){
        this.build();
        // Only valid together
        EditResult result = Papyrus.edit().set(this.low, 8).set(this.high, 9).set(this.radius, 4).set(this.zoom, 3).apply();
        assertTrue(result.isAccepted());
        assertEquals(8, this.low.get());
        assertEquals(9, this.high.get());
        assertEquals(4, this.radius.get());
        assertEquals(3, this.zoom.get());
        assertEquals(1, this.causes.size());

        // One that's refused stops all of them
        result = Papyrus.edit().reset(this.high).set(this.radius, 1).apply();
        assertEquals(EditResult.Reason.CHECK_FAILED, reason(result));
        assertEquals("Low must not be above high", result.getMessage().getText());
        assertSame(this.high, result.refusals().get(0).value());
        assertEquals(9, this.high.get());
        assertEquals(4, this.radius.get());

        assertTrue(Papyrus.edit().reset(this.low).reset(this.high).reset(this.radius).apply().isAccepted());
        assertEquals(1, this.low.get());
        assertEquals(5, this.high.get());
        assertEquals(2, this.radius.get());
        assertEquals(2, this.causes.size());
    }

    @Test
    public void correctsValues(){
        this.build();
        EditResult result = this.radius.set(50);
        assertTrue(result.isAccepted());
        assertTrue(result.isCorrected());
        assertNotNull(result.getMessage());
        assertEquals(50, result.corrections().get(0).requested());
        assertEquals(6, result.corrections().get(0).used());
        assertEquals(6, this.radius.get());
        assertThrows(NullPointerException.class, () -> this.radius.set(null));
    }

    @Test
    public void keepsItsOwnCopyOfAList(){
        this.build();
        List<String> list = new ArrayList<>(List.of("b"));
        assertTrue(this.names.set(list).isAccepted());
        list.add("c");
        assertEquals(List.of("b"), this.names.get());
    }

    @Test
    public void resetsToThePackDefault() throws Exception{
        this.writeFile(this.gameDirectory.resolve("defaultconfigs").resolve(COMMON_FILE), "radius = 4\n");
        this.build();
        this.radius.set(1);
        assertEquals(1, this.radius.get());
        assertTrue(this.radius.reset().isAccepted());
        assertEquals(4, this.radius.get());
        assertNull(((ValueImpl<?,?>)this.radius).getLayer(ValueLayer.CONFIG_FILE));
    }

    @Test
    public void laterTimingsAreSavedOnly() throws Exception{
        this.build();
        assertTrue(this.late.set(7).isAccepted());
        assertEquals(1, this.late.get());
        assertEquals(Optional.of(7), this.late.getPending());
        assertTrue(this.causes.isEmpty());
        CodeEdits.saveAll();
        assertTrue(this.readConfig(COMMON_FILE).contains("late = 7"));
    }

    @Test
    public void valuesThatDontExistHereAreRefused(){
        this.platform.physicalClient = false;
        this.build();
        assertEquals(EditResult.Reason.NOT_AVAILABLE, reason(this.zoom.set(3)));
        ConfigBuilder builder = Papyrus.builder("othermod", ConfigSide.COMMON);
        ConfigValue<Integer> unbuilt = builder.intValue("unbuilt").defaultValue(1);
        assertEquals(EditResult.Reason.NOT_AVAILABLE, reason(unbuilt.set(3)));
    }

    @Test
    public void theServerDecidesItsValues(){
        this.build();
        ConfigBuilder builder = Papyrus.builder("servermod", ConfigSide.SERVER);
        ConfigValue<Integer> rate = builder.intValue("rate").defaultValue(1).live();
        builder.build();
        assertTrue(rate.set(2).isAccepted());
        ((ValueImpl<Integer,?>)this.radius).setLayer(ValueLayer.SERVER, 3);
        PapyrusCore.onClientJoined();
        assertEquals(3, this.radius.get());
        assertEquals(EditResult.Reason.SERVER_DECIDES, reason(this.radius.set(5)));
        assertEquals(EditResult.Reason.SERVER_DECIDES, reason(rate.set(5)));
        assertEquals(3, this.radius.get());
        // Not sent by the server, so the player's own
        assertTrue(this.zoom.set(5).isAccepted());
        ConfigManager.onClientLeft();
        assertEquals(2, this.radius.get());
        assertTrue(this.radius.set(5).isAccepted());
    }

    @Test
    public void brokenFilesAreLeftAlone() throws Exception{
        this.build();
        this.writeConfig(COMMON_FILE, "radius = = 3\n");
        assertEquals(EditResult.Reason.FILE_UNREADABLE, reason(this.radius.set(5)));
        assertEquals(2, this.radius.get());
        assertEquals("radius = = 3\n", this.readConfig(COMMON_FILE));

        // One that breaks before the save keeps the value until it can be written
        this.writeConfig(COMMON_FILE, "radius = 3\n");
        assertTrue(this.radius.set(5).isAccepted());
        this.writeConfig(COMMON_FILE, "radius = = 3\n");
        CodeEdits.saveAll();
        assertEquals("radius = = 3\n", this.readConfig(COMMON_FILE));
        assertEquals(5, this.radius.get());
        this.writeConfig(COMMON_FILE, "radius = 3\nlow = 2\n");
        assertTrue(this.high.set(7).isAccepted());
        CodeEdits.saveAll();
        String text = this.readConfig(COMMON_FILE);
        assertTrue(text.contains("radius = 5"));
        assertTrue(text.contains("low = 2"));
        assertTrue(text.contains("high = 7"));
    }

    @Test
    public void changesOnDiskStay() throws Exception{
        this.build();
        this.radius.set(5);
        this.writeConfig(COMMON_FILE, "radius = 3\nlow = 2\n");
        CodeEdits.saveAll();
        assertEquals(5, this.radius.get());
        assertEquals(2, this.low.get());
        assertTrue(this.readConfig(COMMON_FILE).contains("radius = 5"));
        assertTrue(this.readConfig(COMMON_FILE).contains("low = 2"));

        // Also when the change is noticed before the save
        this.radius.set(6);
        this.writeConfig(COMMON_FILE, "radius = 3\nlow = 4\n");
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-common").getFile());
        assertEquals(6, this.radius.get());
        assertEquals(4, this.low.get());
        assertTrue(this.readConfig(COMMON_FILE).contains("radius = 6"));
    }

    @Test
    public void setsTheWorldsOwnValue() throws Exception{
        this.build();
        Path world = this.gameDirectory.resolve("saves").resolve("world");
        Path worldFile = world.resolve("serverconfig").resolve(COMMON_FILE);
        this.writeFile(worldFile, "radius = 5\n");
        ConfigManager.onServerStarting(world);
        assertTrue(this.radius.set(3).isAccepted());
        assertTrue(this.low.set(2).isAccepted());
        assertEquals(3, this.radius.get());
        assertEquals(ValueLayer.WORLD_FILE, this.radius.getSource());
        // Leaving the world doesn't wait for the save
        ConfigManager.onServerStopped();
        assertTrue(Files.readString(worldFile).contains("radius = 3"));
        assertTrue(this.readConfig(COMMON_FILE).contains("radius = 2"));
        assertTrue(this.readConfig(COMMON_FILE).contains("low = 2"));
        assertEquals(2, this.radius.get());

        // The default stays the world's own value
        ConfigManager.onServerStarting(world);
        assertTrue(this.radius.reset().isAccepted());
        assertEquals(ValueLayer.WORLD_FILE, this.radius.getSource());
        ConfigManager.onServerStopped();
        assertTrue(Files.readString(worldFile).contains("radius = 2"));
    }

    @Test
    public void waitingEditsAreCheckedAgain(){
        this.build();
        this.platform.waitingTasks = new ArrayList<>();
        assertTrue(this.high.set(3).isAccepted());
        assertTrue(this.low.set(4).isAccepted());
        assertEquals(5, this.high.get());
        this.platform.waitingTasks.forEach(Runnable::run);
        assertEquals(3, this.high.get());
        assertEquals(1, this.low.get());
    }

    @Test
    public void conflictingChangesOnDiskWin() throws Exception{
        this.build();
        assertTrue(this.low.set(4).isAccepted());
        assertTrue(this.radius.set(6).isAccepted());
        this.writeConfig(COMMON_FILE, "low = 2\nhigh = 3\n");
        CodeEdits.saveAll();
        assertEquals(2, this.low.get());
        assertEquals(3, this.high.get());
        assertEquals(6, this.radius.get());
        String text = this.readConfig(COMMON_FILE);
        assertTrue(text.contains("low = 2"));
        assertTrue(text.contains("high = 3"));
        assertTrue(text.contains("radius = 6"));
    }

    @Test
    public void brokenWorldFilesRefuseWorldValues() throws Exception{
        this.build();
        Path world = this.gameDirectory.resolve("saves").resolve("world");
        Path worldFile = world.resolve("serverconfig").resolve(COMMON_FILE);
        this.writeFile(worldFile, "radius = 5\n");
        ConfigManager.onServerStarting(world);
        this.writeFile(worldFile, "radius = = 5\n");
        assertEquals(EditResult.Reason.FILE_UNREADABLE, reason(this.radius.set(3)));
        assertEquals(EditResult.Reason.FILE_UNREADABLE, reason(this.radius.set(3)));
        assertNull(((ValueImpl<?,?>)this.radius).getLayer(ValueLayer.CONFIG_FILE));
        // Not per world, so its own file decides
        assertTrue(this.low.set(2).isAccepted());
        this.writeFile(worldFile, "radius = 5\n");
        assertTrue(this.radius.set(3).isAccepted());
        ConfigManager.onServerStopped();
        assertTrue(Files.readString(worldFile).contains("radius = 3"));
    }

    @Test
    public void ignoredWorldValuesAreReplaced() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(1).live().perWorld();
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(5).live();
        builder.check(values -> values.get(min) <= values.get(max), Message.literal("Min must not be above max"), min, max);
        builder.build();
        Path world = this.gameDirectory.resolve("saves").resolve("world");
        Path worldFile = world.resolve("serverconfig").resolve(COMMON_FILE);
        this.writeFile(worldFile, "min = 8\n");
        ConfigManager.onServerStarting(world);
        assertEquals(1, min.get());
        assertTrue(Papyrus.edit().set(min, 6).set(max, 9).apply().isAccepted());
        assertEquals(6, min.get());
        assertEquals(9, max.get());
        ConfigManager.onServerStopped();
        assertTrue(Files.readString(worldFile).contains("min = 6"));
        assertEquals(1, min.get());
    }

    @Test
    public void listenersGetChangesInOrder(){
        List<String> changes = new ArrayList<>();
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> value = builder.intValue("value").defaultValue(1).live();
        ConfigValue<Boolean> toggle = builder.booleanValue("toggle").defaultValue(false).live();
        builder.build();
        value.onChange((oldValue, newValue) -> {
            if(newValue == 2)
                assertTrue(value.set(3).isAccepted());
        });
        value.onChange((oldValue, newValue) -> changes.add(oldValue + "->" + newValue));
        value.set(2);
        assertEquals(3, value.get());
        assertEquals(List.of("1->2", "2->3"), changes);
        // One that never stops doesn't hang the game
        toggle.onChange((oldValue, newValue) -> toggle.set(oldValue));
        assertTrue(toggle.set(true).isAccepted());
        changes.clear();
        value.set(5);
        assertEquals(List.of("3->5"), changes);
    }

    @Test
    public void sendsSyncedValues(){
        this.build();
        this.platform.sentSyncs.clear();
        this.radius.set(4);
        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeSync("testmod-common", buffer);
        assertTrue(buffer.toByteArray().length > 0);
        assertEquals(List.of("testmod-common"), this.platform.sentSyncs);
    }
}

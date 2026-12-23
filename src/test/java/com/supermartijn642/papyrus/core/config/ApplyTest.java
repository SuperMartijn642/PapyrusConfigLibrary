package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ChangeCause;
import com.supermartijn642.papyrus.api.ConfigChanges;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ReloadAction;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusCore;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class ApplyTest extends CoreTestBase {

    private static final String FILE = "testmod-common.toml";

    private void reload(){
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-common").getFile());
    }

    @Test
    public void liveValuesApplyAtOnceAndCallListeners() throws Exception{
        List<String> changes = new ArrayList<>();
        int[] customRuns = new int[1];
        ReloadAction custom = ReloadAction.custom("testmod:rebuild", () -> customRuns[0]++);
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> a = builder.intValue("a").defaultValue(1).live().reloadAction(custom).reloadAction(ReloadAction.RESOURCES).onChange((oldValue, newValue) -> changes.add(oldValue + "->" + newValue));
        ConfigValue<Integer> b = builder.intValue("b").defaultValue(1).live().reloadAction(custom);
        builder.build();
        assertTrue(changes.isEmpty());
        assertTrue(this.platform.sentSyncs.isEmpty());

        this.writeConfig(FILE, "a = 2\nb = 3\n");
        this.reload();
        assertEquals(2, a.get());
        assertEquals(3, b.get());
        assertEquals(List.of("1->2"), changes);
        assertEquals(1, customRuns[0]);
        assertEquals(List.of(ReloadAction.RESOURCES), this.platform.reloadActions);
        assertEquals(List.of("testmod-common"), this.platform.sentSyncs);
    }

    @Test
    public void configListenersGetEveryChangeOnce() throws Exception{
        List<ConfigChanges> calls = new ArrayList<>();
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> a = builder.intValue("a").defaultValue(1).live();
        ConfigValue<Integer> b = builder.intValue("b").defaultValue(1).live();
        ConfigValue<Integer> c = builder.intValue("c").defaultValue(1).rejoin();
        builder.onChange(calls::add);
        builder.build();
        assertTrue(calls.isEmpty());

        this.writeConfig(FILE, "a = 2\nb = 3\n");
        this.reload();
        assertEquals(1, calls.size());
        ConfigChanges changes = calls.getFirst();
        assertEquals(ChangeCause.FILE, changes.getCause());
        assertEquals(2, changes.getChanges().size());
        assertEquals(new ConfigChanges.ValueChange<>(a, 1, 2), changes.get(a));
        assertEquals(3, changes.get(b).newValue());
        assertFalse(changes.contains(c));
        assertNull(changes.get(c));

        // Nothing changed: no call
        this.reload();
        assertEquals(1, calls.size());

        // A rejoin value is included when it takes effect
        ConfigManager.onServerStarting(this.gameDirectory.resolve("world"));
        this.writeConfig(FILE, "a = 2\nb = 3\nc = 4\n");
        this.reload();
        assertEquals(1, calls.size());
        ConfigManager.onServerStopped();
        assertEquals(2, calls.size());
        assertEquals(ChangeCause.WORLD, calls.get(1).getCause());
        assertEquals(List.of(new ConfigChanges.ValueChange<>(c, 1, 4)), calls.get(1).getChanges());
    }

    @Test
    public void failingConfigListenerDoesntStopTheOthers() throws Exception{
        List<ChangeCause> causes = new ArrayList<>();
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("a").defaultValue(1).live();
        builder.onChange(changes -> {
            throw new IllegalStateException("Test");
        });
        builder.onChange(changes -> causes.add(changes.getCause()));
        builder.build();
        this.writeConfig(FILE, "a = 2\n");
        this.reload();
        assertEquals(List.of(ChangeCause.FILE), causes);
    }

    @Test
    public void unchangedReloadDoesNothing() throws Exception{
        List<Integer> changes = new ArrayList<>();
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.intValue("a").defaultValue(1).live().onChange((oldValue, newValue) -> changes.add(newValue));
        builder.build();
        this.reload();
        assertTrue(changes.isEmpty());
        assertTrue(this.platform.sentSyncs.isEmpty());
    }

    @Test
    public void rejoinValuesWaitWhileAWorldIsLoaded() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> a = builder.intValue("a").defaultValue(1).rejoin();
        builder.build();

        // No world: applies at once
        this.writeConfig(FILE, "a = 2\n");
        this.reload();
        assertEquals(2, a.get());

        ConfigManager.onServerStarting(this.gameDirectory.resolve("world"));
        this.writeConfig(FILE, "a = 3\n");
        this.reload();
        assertEquals(2, a.get());
        assertEquals(Optional.of(3), a.getPending());

        ConfigManager.onServerStopped();
        assertEquals(3, a.get());
        assertEquals(Optional.empty(), a.getPending());
    }

    @Test
    public void rejoinValuesApplyWhenAWorldLoads() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> a = builder.intValue("a").defaultValue(1).rejoin();
        builder.build();
        ConfigManager.onClientJoined();
        this.writeConfig(FILE, "a = 3\n");
        this.reload();
        assertEquals(1, a.get());
        ConfigManager.onServerStarting(this.gameDirectory.resolve("world"));
        assertEquals(3, a.get());
    }

    @Test
    public void gameRestartValuesNeverApply() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> a = builder.intValue("a").defaultValue(1).gameRestart();
        builder.build();
        this.writeConfig(FILE, "a = 4\n");
        this.reload();
        ConfigManager.onServerStarting(this.gameDirectory.resolve("world"));
        assertEquals(1, a.get());
        assertEquals(Optional.of(4), a.getPending());
    }

    @Test
    public void conditionsSwitchToTheFallback() throws Exception{
        this.writeConfig(FILE, "enabled = true\nradius = 4\nheight = 4\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Boolean> enabled = builder.booleanValue("enabled").defaultValue(true).live();
        ConfigValue<Integer> radius = builder.intValue("radius").defaultValue(2).fallback(0).live().condition(Condition.value(enabled));
        ConfigValue<Integer> height = builder.intValue("height").defaultValue(2).live().condition(Condition.value(enabled));
        builder.build();
        assertEquals(4, radius.get());
        assertTrue(radius.isActive());

        this.writeConfig(FILE, "enabled = false\nradius = 4\nheight = 4\n");
        this.reload();
        assertFalse(enabled.get());
        assertFalse(radius.isActive());
        assertEquals(0, radius.get());
        // Without a fallback, the default
        assertEquals(2, height.get());
        // The file keeps the player's values
        assertEquals(4, this.readToml(FILE).get("radius").asLong());
    }

    @Test
    public void categoryAndConfigConditionsApply(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.push("compat").condition(Condition.modLoaded("othermod"));
        ConfigValue<Integer> compat = builder.intValue("value").defaultValue(2).fallback(0);
        builder.pop();
        ConfigValue<Integer> plain = builder.intValue("plain").defaultValue(2);
        builder.build();
        assertFalse(compat.isActive());
        assertEquals(0, compat.get());
        assertTrue(plain.isActive());

        ConfigManager.reset();
        this.platform.loadedMods.add("othermod");
        builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        builder.condition(Condition.not(Condition.modLoaded("othermod")));
        plain = builder.intValue("plain").defaultValue(2).fallback(1);
        builder.build();
        assertFalse(plain.isActive());
        assertEquals(1, plain.get());
    }

    @Test
    public void conditionReasonsUseTheValueName(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Boolean> enabled = builder.booleanValue("allowUnbreakableBlocks").defaultValue(false);
        builder.build();
        assertEquals("Needs Allow unbreakable blocks", Condition.value(enabled).getReason(ValueImpl.TARGET_VALUES).getText());
        assertEquals("Needs Test Mod", Condition.modLoaded("testmod").getReason(ValueImpl.TARGET_VALUES).getText());
    }

    @Test
    public void findValueLooksInCommonFirst(){
        ConfigBuilder server = Papyrus.builder("testmod", ConfigSide.SERVER);
        ConfigValue<Integer> serverValue = server.intValue("shared").defaultValue(1);
        ConfigValue<Integer> serverOnly = server.intValue("serverOnly").defaultValue(1);
        server.build();
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> commonValue = common.intValue("shared").defaultValue(1);
        common.build();
        assertSame(commonValue, PapyrusCore.findValue("testmod", "shared"));
        assertSame(serverOnly, PapyrusCore.findValue("testmod", "serverOnly"));
        assertNotSame(serverValue, PapyrusCore.findValue("testmod", "shared"));
        assertNull(PapyrusCore.findValue("testmod", "missing"));
        assertNull(PapyrusCore.findValue("othermod", "shared"));
    }

    @Test
    public void dataConditionValuesReloadDataPacks() throws Exception{
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Boolean> recipes = builder.booleanValue("recipes").defaultValue(true).live();
        builder.build();
        PapyrusCore.markUsedByDataCondition(recipes);
        this.writeConfig(FILE, "recipes = false\n");
        this.reload();
        assertEquals(List.of(ReloadAction.DATAPACKS), this.platform.reloadActions);
    }

    @Test
    public void layersArePickedInOrder() throws Exception{
        this.writeFile(this.gameDirectory.resolve("defaultconfigs").resolve(FILE), "a = 2\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ValueImpl<Integer,?> a = (ValueImpl<Integer,?>)builder.intValue("a").defaultValue(1).live();
        builder.build();
        assertEquals(ValueLayer.PACK_DEFAULT, a.getSource());
        a.setLayer(ValueLayer.SERVER, 5);
        a.setLayer(ValueLayer.CONFIG_FILE, 3);
        assertEquals(5, a.rawTarget());
        assertEquals(ValueLayer.SERVER, a.rawSource());
        a.setLayer(ValueLayer.SERVER, null);
        assertEquals(3, a.rawTarget());
        assertEquals(1, a.getCodeDefault());
        assertEquals(2, a.getDefault());
    }
}

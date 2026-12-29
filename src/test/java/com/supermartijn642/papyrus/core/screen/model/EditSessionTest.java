package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.WorldState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class EditSessionTest extends CoreTestBase {

    private ConfigValue<Integer> zoom;
    private ConfigValue<Integer> radius;
    private ConfigValue<Integer> local;
    private ConfigValue<Integer> speed;
    private ConfigValue<Integer> height;
    private ConfigValue<Integer> spawn;

    @SuppressWarnings("unchecked")
    static <T> ValueEdit<T> edit(EditSession session, ConfigValue<T> value){
        ValueEdit<T> edit = session.getEdit((ValueImpl<T,?>)value);
        assertNotNull(edit);
        return edit;
    }

    private void buildAll(){
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        this.zoom = client.intValue("zoom").defaultValue(1).live();
        client.build();
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = common.intValue("radius").range(1, 6).defaultValue(2).live();
        this.local = common.intValue("local").defaultValue(1).live().dontSync();
        common.push("blocks");
        this.speed = common.intValue("speed").defaultValue(3).live();
        this.height = common.intValue("height").defaultValue(4).live();
        common.pop();
        common.intValue("secret").defaultValue(1).live().hidden();
        common.build();
        ConfigBuilder server = Papyrus.builder("testmod", ConfigSide.SERVER);
        this.spawn = server.intValue("spawn").defaultValue(5).live();
        server.build();
    }

    @Test
    public void groupsValuesIntoTabsAndSections(){
        this.buildAll();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        assertEquals(List.of(ConfigTab.CLIENT, ConfigTab.SERVER), session.getTabs());

        // One client config: its values sit in the root
        SectionNode clientRoot = session.getRoot(ConfigTab.CLIENT);
        assertEquals("Test Mod", clientRoot.getName().getText());
        assertEquals(List.of(edit(session, this.zoom)), clientRoot.getValues());
        assertTrue(clientRoot.getChildren().isEmpty());

        // Common and server configs: one child per config
        SectionNode serverRoot = session.getRoot(ConfigTab.SERVER);
        assertEquals(2, serverRoot.getChildren().size());
        SectionNode common = serverRoot.getChildren().get(0);
        SectionNode server = serverRoot.getChildren().get(1);
        assertEquals("Common", common.getName().getText());
        assertEquals("Server", server.getName().getText());
        assertEquals(List.of(edit(session, this.radius), edit(session, this.local)), common.getValues());
        SectionNode blocks = common.getChildren().getFirst();
        assertEquals("Blocks", blocks.getName().getText());
        assertEquals(List.of(edit(session, this.speed), edit(session, this.height)), blocks.getValues());
        assertEquals(List.of(edit(session, this.spawn)), server.getValues());
        assertEquals(5, serverRoot.getAllValues().size());

        // Hidden values aren't part of the session
        assertNull(session.getEdit(ConfigManager.getConfig("testmod-common").getValue("secret")));
        for(ValueEdit<?> edit : session.getEdits())
            assertEquals(Editability.EDITABLE, edit.getEditability());
        assertTrue(session.getServerOnly(ConfigTab.SERVER).isEmpty());
    }

    @Test
    public void singleplayerEditsEverything(){
        this.buildAll();
        EditSession session = EditSession.create("testmod", WorldState.SINGLEPLAYER, null);
        for(ValueEdit<?> edit : session.getEdits()){
            assertEquals(Editability.EDITABLE, edit.getEditability());
            assertTrue(edit.isWorldLoaded());
        }
    }

    @Test
    public void remoteServerValuesAreReadOnly() throws Exception{
        this.writeConfig("testmod-common.toml", "radius = 4\n");
        this.buildAll();
        PapyrusBuffer buffer = new PapyrusBuffer();
        PapyrusCore.writeSync("testmod-common", buffer);
        this.writeConfig("testmod-common.toml", "radius = 1\n");
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-common").getFile());
        PapyrusCore.readSync("testmod-common", PapyrusBuffer.wrap(buffer.toByteArray()));
        PapyrusCore.onClientJoined();

        EditSession session = EditSession.create("testmod", WorldState.REMOTE, null);
        ValueEdit<Integer> radius = edit(session, this.radius);
        assertEquals(Editability.REMOTE, radius.getEditability());
        // Shows the server's value
        assertEquals(4, radius.getStoredValue());
        assertFalse(radius.isEditable());
        radius.setValue(5);
        assertEquals(4, radius.getValue());
        assertFalse(session.canUndo());

        // Not synced, so what the server has isn't known
        assertEquals(Editability.SERVER_ONLY, edit(session, this.local).getEditability());
        assertEquals(Editability.EDITABLE, edit(session, this.zoom).getEditability());

        // Server values aren't known: listed apart, outside the tree
        ValueEdit<Integer> spawn = edit(session, this.spawn);
        assertEquals(Editability.SERVER_ONLY, spawn.getEditability());
        assertEquals(List.of(edit(session, this.local), spawn), session.getServerOnly(ConfigTab.SERVER));
        assertFalse(session.getRoot(ConfigTab.SERVER).getAllValues().contains(spawn));
        assertFalse(spawn.isNotDefault());
    }

    @Test
    public void lockedValuesIgnoreEdits(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> fixed = builder.intValue("fixed").defaultValue(1).live().locked();
        builder.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<Integer> edit = edit(session, fixed);
        assertEquals(Editability.LOCKED, edit.getEditability());
        edit.setValue(3);
        edit.setInvalid("x", List.of());
        assertEquals(1, edit.getValue());
        assertFalse(edit.isChanged());
        assertFalse(session.canUndo());
    }

    @Test
    public void changedAndNotDefaultDiffer() throws Exception{
        this.writeConfig("testmod-common.toml", "radius = 4\n");
        this.buildAll();
        // Counts without a session leave out hidden values
        assertEquals(1, ConfigCounts.countNotDefault("testmod"));
        assertEquals(6, ConfigCounts.countShown("testmod"));
        assertEquals(0, ConfigCounts.countPending("testmod"));
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<Integer> radius = edit(session, this.radius);
        assertEquals(4, radius.getStoredValue());
        assertFalse(radius.isChanged());
        assertTrue(radius.isNotDefault());
        assertFalse(session.hasChanges());

        radius.setValue(2);
        assertTrue(radius.isChanged());
        assertFalse(radius.isNotDefault());
        assertTrue(session.canSave());
        assertEquals(1, session.countChanged());

        radius.revert();
        assertFalse(radius.isChanged());
        assertFalse(session.canSave());
        radius.resetToDefault();
        assertEquals(2, radius.getValue());

        SectionNode common = session.getRoot(ConfigTab.SERVER).getChildren().getFirst();
        edit(session, this.speed).setValue(10);
        assertEquals(2, common.countChanged());
        assertEquals(1, common.countNotDefault());
        assertEquals(1, common.getChildren().getFirst().countNotDefault());
    }

    @Test
    public void invalidValuesBlockSaving(){
        this.buildAll();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<Integer> radius = edit(session, this.radius);
        radius.setValue(99);
        assertTrue(radius.isInvalid());
        assertFalse(session.canSave());
        assertEquals(1, session.countInvalid());

        radius.setValue(3);
        assertFalse(radius.isInvalid());
        // Text the editor can't read
        radius.setInvalid("abc", List.of());
        assertTrue(radius.isInvalid());
        assertTrue(radius.isChanged());
        assertEquals("abc", radius.getInvalidText());
        assertEquals(List.of(Message.translatable("papyrus.edit.invalid", "Invalid value")), radius.getProblems());
        assertEquals(1, session.getRoot(ConfigTab.SERVER).countInvalid());
        radius.setInvalid(null, null);
        assertNull(radius.getInvalidText());
        assertFalse(radius.isInvalid());
        assertEquals(3, radius.getValue());

        radius.setInvalid("abc", List.of(Message.literal("Not a number")));
        session.undo();
        assertNull(radius.getInvalidText());
        session.redo();
        assertEquals(List.of(Message.literal("Not a number")), radius.getProblems());
    }

    @Test
    public void conditionsAndChecksFollowEdits(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Boolean> enabled = builder.booleanValue("enabled").defaultValue(true).live();
        ConfigValue<Integer> extra = builder.intValue("extra").defaultValue(1).live().condition(Condition.value(enabled));
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(1).live();
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(5).live();
        builder.check(values -> values.get(min) <= values.get(max), Message.literal("Min above max"), min, max);
        builder.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        int[] sessionCalls = new int[1];
        int[] maxCalls = new int[1];
        session.addListener(() -> sessionCalls[0]++);
        edit(session, max).addListener(() -> maxCalls[0]++);

        ValueEdit<Integer> extraEdit = edit(session, extra);
        assertTrue(extraEdit.isActive());
        extraEdit.setValue(2);
        edit(session, enabled).setValue(false);
        assertFalse(extraEdit.isActive());
        assertNotNull(extraEdit.getInactiveReason());
        // Not editable while inactive, but the change made before still saves
        assertFalse(extraEdit.isEditable());
        assertTrue(extraEdit.isWritable());
        extraEdit.setValue(3);
        assertEquals(2, extraEdit.getValue());
        assertEquals(2, sessionCalls[0]);
        assertEquals(0, maxCalls[0]);

        edit(session, min).setValue(9);
        assertTrue(edit(session, min).isInvalid());
        assertEquals(List.of(Message.literal("Min above max")), edit(session, max).getProblems());
        assertEquals(1, maxCalls[0]);
        assertFalse(session.canSave());

        session.undo();
        assertFalse(edit(session, max).isInvalid());
        assertEquals(2, maxCalls[0]);
        session.undo();
        assertTrue(extraEdit.isActive());
        assertTrue(extraEdit.isEditable());
        assertNull(extraEdit.getInactiveReason());
        assertEquals(2, extraEdit.getValue());
    }

    /**
     * A value changed while its condition held goes back too, whichever of the two comes first.
     */
    @Test
    public void revertAllTakesInactiveValuesBack(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Boolean> enabled = builder.booleanValue("enabled").defaultValue(false).live();
        ConfigValue<Integer> extra = builder.intValue("extra").defaultValue(1).live().condition(Condition.value(enabled));
        builder.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        int[] calls = new int[1];

        edit(session, enabled).setValue(true);
        edit(session, extra).setValue(2);
        edit(session, enabled).setValue(false);
        assertFalse(edit(session, extra).isActive());
        assertTrue(session.hasChanges());
        session.addListener(() -> calls[0]++);

        session.revertAll();
        assertFalse(session.hasChanges());
        assertEquals(1, edit(session, extra).getValue());
        assertEquals(1, calls[0]);

        // One step, so one undo brings the change back
        session.undo();
        assertEquals(2, edit(session, extra).getValue());
    }

    @Test
    public void aThrowingCheckCountsAsPassed(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(1).live();
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(5).live();
        builder.check(values -> {
            throw new IllegalStateException("Broken check");
        }, Message.literal("Never shown"), min, max);
        builder.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, min).setValue(3);
        edit(session, min).setValue(4);
        assertEquals(4, edit(session, min).getValue());
        assertFalse(edit(session, min).isInvalid());
        assertFalse(edit(session, max).isInvalid());
        assertTrue(session.canSave());
    }

    @Test
    public void storedProblemsOnlyBlockSavingWhenTheCheckInvolvesAChange(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> min = builder.intValue("min").defaultValue(9).live();
        ConfigValue<Integer> max = builder.intValue("max").defaultValue(5).live();
        ConfigValue<Integer> other = builder.intValue("other").defaultValue(1).live();
        builder.check(values -> values.get(min) <= values.get(max), Message.literal("Min above max"), min, max);
        builder.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        // The check fails for values the player didn't touch
        assertTrue(edit(session, min).isInvalid());
        assertTrue(edit(session, max).isInvalid());
        assertEquals(2, session.countInvalid());
        assertFalse(session.canSave());

        // Another value can be saved
        edit(session, other).setValue(2);
        assertTrue(session.canSave());

        // Changing a value of the failing check blocks saving until the check passes
        edit(session, max).setValue(6);
        assertTrue(edit(session, min).isInvalid());
        assertFalse(session.canSave());
        edit(session, max).setValue(10);
        assertFalse(edit(session, min).isInvalid());
        assertTrue(session.canSave());
    }

    @Test
    public void aConditionWithoutReasonStillSaysWhy(){
        Condition never = new Condition() {
            @Override
            public boolean test(Values values){
                return false;
            }

            @Override
            public Message getReason(Values values){
                return null;
            }

            @Override
            public Set<ConfigValue<?>> getDependencies(){
                return Set.of();
            }
        };
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> value = builder.intValue("value").defaultValue(1).live().condition(never);
        builder.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<Integer> edit = edit(session, value);
        assertFalse(edit.isActive());
        assertEquals(Message.translatable("papyrus.condition.not", "Not available with the current settings"), edit.getInactiveReason());
    }

    @Test
    public void resetSectionIsOneStep(){
        this.buildAll();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        edit(session, this.speed).setValue(7);
        edit(session, this.height).setValue(8);
        int[] calls = new int[1];
        session.addListener(() -> calls[0]++);
        SectionNode blocks = session.getRoot(ConfigTab.SERVER).getChildren().getFirst().getChildren().getFirst();
        session.resetToDefaults(blocks);
        assertEquals(1, calls[0]);
        assertEquals(3, edit(session, this.speed).getValue());
        assertEquals(4, edit(session, this.height).getValue());

        session.undo();
        assertEquals(7, edit(session, this.speed).getValue());
        assertEquals(8, edit(session, this.height).getValue());
        assertEquals(2, calls[0]);
        session.redo();
        assertEquals(3, edit(session, this.speed).getValue());
        session.undo();
        // The step before the reset: height's own edit
        session.undo();
        assertEquals(7, edit(session, this.speed).getValue());
        assertEquals(4, edit(session, this.height).getValue());
    }

    @Test
    public void descriptionsPreferTranslations(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> plain = builder.intValue("plain").defaultValue(1).live();
        ConfigValue<Integer> commented = builder.intValue("commented").defaultValue(1).live().comment("From the comment");
        ConfigValue<Integer> translated = builder.intValue("translated").defaultValue(1).live().comment("Not shown");
        ConfigValue<Integer> described = builder.intValue("described").defaultValue(1).live().description(value -> Message.literal("Now " + value));
        builder.build();
        TranslationScreenPlatform screenPlatform = new TranslationScreenPlatform();
        screenPlatform.translations.put("config.testmod.translated.tooltip", "Translated");
        EditSession session = EditSession.create("testmod", WorldState.NONE, screenPlatform);
        assertNull(edit(session, plain).getDescription());
        assertEquals(Message.literal("From the comment"), edit(session, commented).getDescription());
        assertEquals("config.testmod.translated.tooltip", edit(session, translated).getDescription().getTranslationKey());
        edit(session, described).setValue(4);
        assertEquals(Message.literal("Now 4"), edit(session, described).getDescription());
        assertEquals("Commented", edit(session, commented).getName().getText());
    }

    @Test
    public void codeDescriptionsBeatTranslations(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Integer> capacity = builder.intValue("capacity").defaultValue(200).live();
        ConfigValue<Integer> usage = builder.intValue("usage").defaultValue(40).live()
            .description((value, values) -> Message.literal(value + " of " + values.get(capacity)));
        builder.build();
        TranslationScreenPlatform screenPlatform = new TranslationScreenPlatform();
        screenPlatform.translations.put("config.testmod.usage.tooltip", "Translated");
        EditSession session = EditSession.create("testmod", WorldState.NONE, screenPlatform);
        assertEquals("40 of 200", edit(session, usage).getDescription().getText());
        edit(session, capacity).setValue(500);
        assertEquals("40 of 500", edit(session, usage).getDescription().getText());
    }

    @Test
    public void editorGroupsMergeSteps(){
        this.buildAll();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<Integer> zoom = edit(session, this.zoom);
        zoom.beginGroup();
        zoom.setValue(2);
        zoom.setValue(3);
        zoom.setValue(4);
        zoom.endGroup();
        // Setting the same value again adds no step
        zoom.setValue(4);
        session.undo();
        assertEquals(1, zoom.getValue());
        assertFalse(session.canUndo());
    }
}

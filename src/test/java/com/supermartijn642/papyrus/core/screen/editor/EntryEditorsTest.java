package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.SegmentedChoice;
import com.supermartijn642.papyrus.core.types.Texts;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The list and filter editors on a real edit session: one undo step per paste, quoted texts that read back, and invalid rows
 * that come back after undo and redo.
 */
public class EntryEditorsTest extends CoreTestBase {

    @SuppressWarnings("unchecked")
    private static <T> ValueEdit<T> edit(EditSession session, ConfigValue<T> value){
        ValueEdit<T> edit = session.getEdit((ValueImpl<T,?>)value);
        assertNotNull(edit);
        return edit;
    }

    private static EntryList<?> entryList(ContainerWidget editor, int index){
        return (EntryList<?>)editor.getChildren().get(index);
    }

    private static EditorWidget<?> rowEditor(EntryList<?> list, int index){
        ContainerWidget rows = (ContainerWidget)list.getChildren().get(0);
        ContainerWidget row = (ContainerWidget)rows.getChildren().get(index);
        return (EditorWidget<?>)row.getChildren().get(1);
    }

    private ConfigValue<List<String>> buildList(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<List<String>> names = builder.listValue("names", ValueTypes.stringType()).defaultValue(List.of("x, y", "b")).live();
        builder.build();
        return names;
    }

    private ConfigValue<Filter<Item>> buildFilter(){
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<Filter<Item>> items = builder.filterValue("items", Registries.ITEM)
            .defaultValue(Filter.whitelist(Registries.ITEM, "minecraft:stone")).live();
        builder.build();
        return items;
    }

    @Test
    public void listEntriesWithCommasReadBack() throws Exception{
        ConfigValue<List<String>> names = this.buildList();
        ValueEdit<List<String>> edit = edit(EditSession.create("testmod", WorldState.NONE, null), names);
        List<String> entries = List.of("x, y", "b", "say \"hi\"", "[a, b", "\"quoted\"");
        List<String> texts = new ArrayList<>();
        for(String entry : entries)
            texts.add(Texts.quoteIfNeeded(entry));
        String text = "[" + String.join(", ", texts) + "]";
        assertEquals(entries, edit.getType().parseText(text));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void listUndoAndRedoShowTheInvalidRowsAgain(){
        ConfigValue<List<String>> names = this.buildList();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<List<String>> edit = edit(session, names);
        ListEditor<String> editor = (ListEditor<String>)BuiltinEditors.create(edit);
        EntryList<?> list = entryList(editor, 0);

        EditorWidget<String> second = (EditorWidget<String>)rowEditor(list, 1);
        second.editContext.setInvalid("abc", List.of(Message.literal("Broken")));
        // The entry with a comma is quoted, so the whole text reads back
        assertEquals("[\"x, y\", abc]", edit.getInvalidText());
        ((EditorWidget<String>)rowEditor(list, 1)).editContext.setValue("c");
        assertNull(edit.getInvalidText());
        assertEquals(List.of("x, y", "c"), edit.getValue());

        session.undo();
        editor.showValue(edit.getValue());
        assertEquals("abc", rowEditor(list, 1).editContext.getInvalidText());
        assertEquals(List.of(Message.literal("Broken")), rowEditor(list, 1).editContext.getProblems());
        assertNull(rowEditor(list, 0).editContext.getInvalidText());

        session.redo();
        editor.showValue(edit.getValue());
        assertNull(rowEditor(list, 1).editContext.getInvalidText());
        assertEquals("c", rowEditor(list, 1).editContext.getValue());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void pastingIntoAFilterIsOneUndoStep(){
        ConfigValue<Filter<Item>> items = this.buildFilter();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<Filter<Item>> edit = edit(session, items);
        FilterEditor<Item> editor = (FilterEditor<Item>)BuiltinEditors.create(edit);
        EntryList<String> list = (EntryList<String>)entryList(editor, 1);
        assertTrue(edit.getValue().isWhitelist());

        // The ! turns the filter into a blacklist and the entries are added, together
        list.submit("!minecraft:dirt, minecraft:dirt, minecraft:stone");
        assertFalse(edit.getValue().isWhitelist());
        assertEquals(2, edit.getValue().getEntries().size());
        assertEquals(2, list.getValues().size());

        session.undo();
        assertTrue(edit.getValue().isWhitelist());
        assertEquals(1, edit.getValue().getEntries().size());
        assertFalse(session.canUndo());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void filterUndoAndRedoShowTheModeAndInvalidRowsAgain(){
        ConfigValue<Filter<Item>> items = this.buildFilter();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<Filter<Item>> edit = edit(session, items);
        FilterEditor<Item> editor = (FilterEditor<Item>)BuiltinEditors.create(edit);
        SegmentedChoice<Boolean> mode = (SegmentedChoice<Boolean>)editor.getChildren().get(0);
        EntryList<String> list = (EntryList<String>)entryList(editor, 1);

        list.submit("!minecraft:dirt");
        ((EditorWidget<String>)rowEditor(list, 0)).editContext.setInvalid("bad id", List.of(Message.literal("Broken")));
        assertEquals("!, bad id, minecraft:dirt", edit.getInvalidText());

        session.undo();
        session.undo();
        editor.showValue(edit.getValue());
        assertTrue(mode.getValue());
        assertEquals(1, list.getValues().size());

        session.redo();
        session.redo();
        editor.showValue(edit.getValue());
        assertEquals("!, bad id, minecraft:dirt", edit.getInvalidText());
        assertFalse(mode.getValue());
        assertEquals("bad id", rowEditor(list, 0).editContext.getInvalidText());
        assertEquals(2, list.getTexts().size());
    }
}

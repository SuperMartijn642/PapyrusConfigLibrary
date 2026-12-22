package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.screen.editor.EditorFactory;
import com.supermartijn642.papyrus.api.screen.editor.Editors;
import com.supermartijn642.papyrus.api.type.CompoundType;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import net.minecraft.core.registries.Registries;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuiltinEditorsTest extends CoreTestBase {

    enum Small {
        A, B, C
    }

    enum Four {
        A, B, C, D
    }

    enum Five {
        A, B, C, D, E
    }

    record Point(int x, int y) {
    }

    private static final CompoundType.Builder<Point> POINT_BUILDER = CompoundType.builder("test:point");
    private static final CompoundType.Field<Point,Integer> POINT_X = POINT_BUILDER.field("x", ValueTypes.intType(), Point::x);
    private static final CompoundType.Field<Point,Integer> POINT_Y = POINT_BUILDER.field("y", ValueTypes.intType(), Point::y);
    private static final ValueType<Point> POINT = POINT_BUILDER.build(values -> new Point(values.get(POINT_X), values.get(POINT_Y)));

    /**
     * A type that names its own editor.
     */
    private static final class OwnEditorType implements ValueType<String> {

        private final EditorFactory<String> editor = Editors.text();

        @Override
        public String getId(){
            return "test:own";
        }

        @Override
        public ConfigElement write(String value){
            return ConfigElement.of(value);
        }

        @Override
        public String read(ConfigElement element) throws InvalidValueException{
            return element.asString();
        }

        @Override
        public void encode(String value, PapyrusBuffer buffer){
            buffer.writeString(value);
        }

        @Override
        public String decode(PapyrusBuffer buffer) throws InvalidValueException{
            return buffer.readString();
        }

        @Override
        public String toText(String value){
            return value;
        }

        @Override
        public String parseText(String text) throws InvalidValueException{
            return text;
        }

        @Override
        public EditorFactory<String> getEditor(){
            return this.editor;
        }
    }

    /**
     * A type without an editor that the built-in ones know.
     */
    private static final class PlainType implements ValueType<String> {

        @Override
        public String getId(){
            return "test:plain";
        }

        @Override
        public ConfigElement write(String value){
            return ConfigElement.of(value);
        }

        @Override
        public String read(ConfigElement element) throws InvalidValueException{
            return element.asString();
        }

        @Override
        public void encode(String value, PapyrusBuffer buffer){
            buffer.writeString(value);
        }

        @Override
        public String decode(PapyrusBuffer buffer) throws InvalidValueException{
            return buffer.readString();
        }

        @Override
        public String toText(String value){
            return value;
        }

        @Override
        public String parseText(String text) throws InvalidValueException{
            return text;
        }
    }

    @Test
    void toggleForBooleans(){
        assertEquals(EditorKind.TOGGLE, BuiltinEditors.kindOf(ValueTypes.booleanType()));
    }

    @Test
    void numberEditorForEveryNumberClass(){
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.intType()));
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.intType(0, 10)));
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.longType()));
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.longType(1, 5)));
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.floatType()));
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.floatType(0, 1)));
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.doubleType()));
        assertEquals(EditorKind.NUMBER, BuiltinEditors.kindOf(ValueTypes.doubleType(0, 1)));
    }

    @Test
    void textForEveryString(){
        assertEquals(EditorKind.TEXT, BuiltinEditors.kindOf(ValueTypes.stringType()));
        assertEquals(EditorKind.TEXT, BuiltinEditors.kindOf(ValueTypes.stringType(0, 100, null, null)));
        // The length doesn't decide, a line break in the value does
        assertEquals(EditorKind.TEXT, BuiltinEditors.kindOf(ValueTypes.stringType(0, 100_000, null, null)));
    }

    @SuppressWarnings("unchecked")
    private ValueEdit<String> stringEdit(String defaultValue, String stored) throws Exception{
        this.writeConfig("testmod-common.toml", "text = \"" + stored.replace("\n", "\\n") + "\"\n");
        ConfigBuilder builder = Papyrus.builder("testmod", ConfigSide.COMMON);
        ConfigValue<String> value = builder.stringValue("text").defaultValue(defaultValue).live();
        builder.build();
        EditSession session = EditSession.create("testmod", WorldState.NONE, null);
        ValueEdit<String> edit = session.getEdit((ValueImpl<String,?>)value);
        assertNotNull(edit);
        assertEquals(stored, edit.getValue());
        return edit;
    }

    @Test
    void aSingleLineStringGetsATextField() throws Exception{
        assertInstanceOf(TextEditor.class, BuiltinEditors.create(this.stringEdit("one", "two")));
    }

    @Test
    void aLineBreakInTheValueGivesAMultiLineBox() throws Exception{
        assertInstanceOf(MultiLineEditor.class, BuiltinEditors.create(this.stringEdit("one", "two\nthree")));
    }

    @Test
    void aLineBreakInTheDefaultGivesAMultiLineBox() throws Exception{
        ValueEdit<String> edit = this.stringEdit("one\ntwo", "three");
        assertInstanceOf(MultiLineEditor.class, BuiltinEditors.create(edit));
        // The cells of a table stay single-line
        assertInstanceOf(TextEditor.class, BuiltinEditors.cellFactoryFor(ValueTypes.stringType()).create(edit));
    }

    @Test
    void smallEnumsCycleAndBigOnesPick(){
        assertEquals(EditorKind.ENUM_CYCLE, BuiltinEditors.kindOf(ValueTypes.enumType(Small.class)));
        assertEquals(EditorKind.ENUM_CYCLE, BuiltinEditors.kindOf(ValueTypes.enumType(Four.class)));
        assertEquals(EditorKind.ENUM_PICKER, BuiltinEditors.kindOf(ValueTypes.enumType(Five.class)));
    }

    @Test
    void colours(){
        assertEquals(EditorKind.COLOUR, BuiltinEditors.kindOf(ValueTypes.colourType(false)));
        assertEquals(EditorKind.COLOUR, BuiltinEditors.kindOf(ValueTypes.colourType(true)));
    }

    @Test
    void registryTypes(){
        assertEquals(EditorKind.REGISTRY, BuiltinEditors.kindOf(ValueTypes.registryType(Registries.ITEM)));
        assertEquals(EditorKind.TAG, BuiltinEditors.kindOf(ValueTypes.tagType(Registries.ITEM)));
        assertEquals(EditorKind.FILTER, BuiltinEditors.kindOf(ValueTypes.filterType(Registries.ITEM)));
    }

    @Test
    void lists(){
        assertEquals(EditorKind.LIST, BuiltinEditors.kindOf(ValueTypes.listType(ValueTypes.intType(), 0, 10, false)));
        assertEquals(EditorKind.LIST, BuiltinEditors.kindOf(ValueTypes.listType(ValueTypes.stringType(), 0, 10, true)));
        assertEquals(EditorKind.LIST,
            BuiltinEditors.kindOf(ValueTypes.listType(ValueTypes.listType(ValueTypes.stringType(), 0, 3, false), 0, 3, false)));
    }

    @Test
    void compounds(){
        assertEquals(EditorKind.COMPOUND, BuiltinEditors.kindOf(POINT));
    }

    @Test
    void rangesAndSizes(){
        assertEquals(EditorKind.INT_RANGE, BuiltinEditors.kindOf(ValueTypes.intRangeType(0, 10)));
        assertEquals(EditorKind.DOUBLE_RANGE, BuiltinEditors.kindOf(ValueTypes.doubleRangeType(0, 10)));
        assertEquals(EditorKind.SIZE, BuiltinEditors.kindOf(ValueTypes.sizeType(4, 4)));
    }

    @Test
    void unknownTypesGetText(){
        assertEquals(EditorKind.TEXT, BuiltinEditors.kindOf(new PlainType()));
        assertEquals(EditorKind.TEXT, BuiltinEditors.kindOf(ValueTypes.identifierType()));
    }

    @Test
    void ownEditorsWin(){
        OwnEditorType type = new OwnEditorType();
        assertEquals(EditorKind.OWN, BuiltinEditors.kindOf(type));
        assertSame(type.getEditor(), BuiltinEditors.factoryFor(type));
        assertSame(type.getEditor(), BuiltinEditors.cellFactoryFor(type));
    }

    @Test
    void everyTypeGetsAFactory(){
        List<ValueType<?>> types = List.of(ValueTypes.booleanType(), ValueTypes.intType(), ValueTypes.doubleType(0, 1),
            ValueTypes.stringType(), ValueTypes.stringType(0, 2000, null, null), ValueTypes.enumType(Small.class),
            ValueTypes.enumType(Five.class), ValueTypes.colourType(true), ValueTypes.registryType(Registries.ITEM),
            ValueTypes.tagType(Registries.ITEM), ValueTypes.filterType(Registries.ITEM),
            ValueTypes.listType(ValueTypes.intType(), 0, 5, false), POINT, ValueTypes.intRangeType(0, 5),
            ValueTypes.doubleRangeType(0, 5), ValueTypes.sizeType(3, 3), ValueTypes.identifierType(), new PlainType(),
            ValueTypes.durationType(DurationUnit.TICKS, 0, 100));
        for(ValueType<?> type : types){
            assertNotNull(BuiltinEditors.factoryFor(type), type.getId());
            assertNotNull(BuiltinEditors.cellFactoryFor(type), type.getId());
        }
    }

    @Test
    void kindNamesAreUniqueAndLowercase(){
        Set<String> names = new HashSet<>();
        for(EditorKind kind : EditorKind.values()){
            assertEquals(kind.getName(), kind.getName().toLowerCase());
            assertTrue(names.add(kind.getName()), kind.getName());
        }
        assertEquals(EditorKind.values().length, names.size());
    }
}

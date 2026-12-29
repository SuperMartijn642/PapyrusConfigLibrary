package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.screen.editor.EditorFactory;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;
import com.supermartijn642.papyrus.api.type.ValueType;
import com.supermartijn642.papyrus.api.value.Filter;
import com.supermartijn642.papyrus.core.types.BooleanType;
import com.supermartijn642.papyrus.core.types.ColourType;
import com.supermartijn642.papyrus.core.types.CompoundInfo;
import com.supermartijn642.papyrus.core.types.DoubleRangeType;
import com.supermartijn642.papyrus.core.types.EnumType;
import com.supermartijn642.papyrus.core.types.FilterType;
import com.supermartijn642.papyrus.core.types.IntRangeType;
import com.supermartijn642.papyrus.core.types.IntRangeWithDefaultType;
import com.supermartijn642.papyrus.core.types.ListType;
import com.supermartijn642.papyrus.core.types.NumberType;
import com.supermartijn642.papyrus.core.types.RegistryType;
import com.supermartijn642.papyrus.core.types.SizeType;
import com.supermartijn642.papyrus.core.types.StringType;
import com.supermartijn642.papyrus.core.types.TagType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Picks the editor for a value: the type's own factory when it names one, else the built-in editor for the built-in
 * types (toggle, slider plus number field, text, enum cycle, colour, registry and tag pickers, filter, list, compound,
 * duration, range and size), else {@link EditorsImpl#text()}.
 */
public final class BuiltinEditors {

    /**
     * Enums with up to this many constants show them side by side or cycle through them; bigger enums get a picker.
     */
    public static final int MAX_CYCLE_CONSTANTS = 4;

    private BuiltinEditors(){
    }

    public static <T> ValueEditor<T> create(EditorContext<T> context){
        return factoryFor(context.getType()).create(context);
    }

    public static <T> EditorFactory<T> factoryFor(ValueType<T> type){
        EditorFactory<T> own = type.getEditor();
        if(own != null)
            return own;
        EditorKind kind = kindOf(type);
        return context -> make(kind, context, false);
    }

    /**
     * Like {@link #factoryFor}, for the cells of a table: the editor is compact, so lists, filters, compound values and
     * multi-line text are edited as text.
     */
    public static <T> EditorFactory<T> cellFactoryFor(ValueType<T> type){
        EditorFactory<T> own = type.getEditor();
        if(own != null)
            return own;
        EditorKind kind = kindOf(type);
        return context -> make(kind, context, true);
    }

    /**
     * The kind of built-in editor for the type. Types without an editor of their own kind are edited as text.
     */
    public static EditorKind kindOf(ValueType<?> type){
        if(type.getEditor() != null)
            return EditorKind.OWN;
        if(type instanceof BooleanType)
            return EditorKind.TOGGLE;
        if(type instanceof NumberType<?>)
            return EditorKind.NUMBER;
        if(type instanceof StringType)
            return EditorKind.TEXT;
        if(type instanceof EnumType<?> enumType)
            return enumType.getConstants().size() <= MAX_CYCLE_CONSTANTS ? EditorKind.ENUM_CYCLE : EditorKind.ENUM_PICKER;
        if(type instanceof ColourType)
            return EditorKind.COLOUR;
        if(type instanceof RegistryType<?>)
            return EditorKind.REGISTRY;
        if(type instanceof TagType<?>)
            return EditorKind.TAG;
        if(type instanceof FilterType<?>)
            return EditorKind.FILTER;
        if(type instanceof ListType<?>)
            return EditorKind.LIST;
        if(type instanceof CompoundInfo<?>)
            return EditorKind.COMPOUND;
        if(type instanceof IntRangeType)
            return EditorKind.INT_RANGE;
        if(type instanceof DoubleRangeType)
            return EditorKind.DOUBLE_RANGE;
        if(type instanceof IntRangeWithDefaultType)
            return EditorKind.INT_RANGE_WITH_DEFAULT;
        if(type instanceof SizeType)
            return EditorKind.SIZE;
        return EditorKind.TEXT;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> ValueEditor<T> make(EditorKind kind, EditorContext<T> context, boolean cell){
        ValueType<T> type = context.getType();
        return switch(kind){
            case OWN -> type.getEditor().create(context);
            case TOGGLE -> (ValueEditor<T>)new ToggleEditor((EditorContext)context);
            case NUMBER -> (ValueEditor<T>)new NumberEditor((EditorContext)context, (NumberType)type, !cell);
            case TEXT -> !cell && hasLineBreak(context.getValue()) || !cell && hasLineBreak(context.getDefault())
                ? (ValueEditor<T>)new MultiLineEditor((EditorContext)context) : new TextEditor<T>(context);
            case ENUM_CYCLE, ENUM_PICKER -> (ValueEditor<T>)new ChoiceEditor((EditorContext)context, enumChoices((EnumType)type), cell);
            case COLOUR -> (ValueEditor<T>)new ColourEditor((EditorContext)context, ((ColourType)type).hasAlpha());
            case REGISTRY -> (ValueEditor<T>)registryEditor((EditorContext)context, (RegistryType)type);
            case TAG -> (ValueEditor<T>)tagEditor((EditorContext)context, (TagType)type);
            case FILTER -> cell ? new TextEditor<T>(context) : (ValueEditor<T>)filterEditor((EditorContext)context, (FilterType)type);
            case LIST -> cell ? new TextEditor<T>(context) : (ValueEditor<T>)listEditor((EditorContext)context, (ListType)type);
            case COMPOUND -> cell ? new TextEditor<T>(context)
                : (ValueEditor<T>)new CompoundEditor((EditorContext)context, (CompoundInfo)type);
            case INT_RANGE, DOUBLE_RANGE -> cell ? rangeFields(context) : RangeEditor.create(context, rangeFields(context));
            case INT_RANGE_WITH_DEFAULT -> (ValueEditor<T>)RangeEditor.createWithDefault((EditorContext)context,
                (IntRangeWithDefaultType)type, cell);
            case SIZE -> new PairEditor<T>(context, "x", Message.translatable("papyrus.editor.size.rows", "Rows"),
                Message.translatable("papyrus.editor.size.columns", "Columns"));
        };
    }

    private static <T> PairEditor<T> rangeFields(EditorContext<T> context){
        return new PairEditor<>(context, "..", Message.translatable("papyrus.editor.range.min", "Min"),
            Message.translatable("papyrus.editor.range.max", "Max"));
    }

    /**
     * Strings with a line break are edited in a box of several lines.
     */
    private static boolean hasLineBreak(Object value){
        return value instanceof String text && text.indexOf('\n') >= 0;
    }

    private static <E extends Enum<E>> List<Choice<E>> enumChoices(EnumType<E> type){
        List<Choice<E>> choices = new ArrayList<>();
        for(E constant : type.getConstants())
            choices.add(new Choice<>(constant, type.getName(constant)));
        return choices;
    }

    private static <R> ValueEditor<ResourceKey<R>> registryEditor(EditorContext<ResourceKey<R>> context, RegistryType<R> type){
        if(context.getRegistry(type.getRegistry()) == null)
            return new TextEditor<>(context);
        return new PickerEditor<>(context, () -> RegistryChoices.entries(context, type.getRegistry()));
    }

    private static <R> ValueEditor<TagKey<R>> tagEditor(EditorContext<TagKey<R>> context, TagType<R> type){
        // Without a loaded world no tags are bound, so there is nothing to pick from
        if(context.getRegistry(type.getRegistry()) == null || !context.isWorldLoaded())
            return new TextEditor<>(context);
        return new PickerEditor<>(context, () -> RegistryChoices.tags(context, type.getRegistry()));
    }

    private static <R> ValueEditor<Filter<R>> filterEditor(EditorContext<Filter<R>> context, FilterType<R> type){
        return new FilterEditor<>(context, type);
    }

    private static <E> ValueEditor<List<E>> listEditor(EditorContext<List<E>> context, ListType<E> type){
        return new ListEditor<>(context, type, factoryFor(type.getElementType()), suggestionsFor(context, type.getElementType()));
    }

    /**
     * A list editor for the list type of the context, with the given editor for the entries. Other types are edited as text.
     */
    static <E> ValueEditor<List<E>> listEditorWith(EditorContext<List<E>> context, EditorFactory<E> elementEditor){
        if(context.getType() instanceof ListType<?> listType){
            //noinspection unchecked
            ListType<E> type = (ListType<E>)listType;
            return new ListEditor<>(context, type, elementEditor, suggestionsFor(context, type.getElementType()));
        }
        return new TextEditor<>(context);
    }

    /**
     * The choices behind the pick button of a list of this entry type, or null when the entries can't be picked from a list.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <E> Supplier<Collection<Choice<E>>> suggestionsFor(EditorContext<?> context, ValueType<E> entryType){
        if(entryType instanceof RegistryType<?> registryType){
            if(context.getRegistry(registryType.getRegistry()) == null)
                return null;
            return () -> (Collection)RegistryChoices.entries(context, registryType.getRegistry());
        }
        if(entryType instanceof TagType<?> tagType){
            if(context.getRegistry(tagType.getRegistry()) == null || !context.isWorldLoaded())
                return null;
            return () -> (Collection)RegistryChoices.tags(context, tagType.getRegistry());
        }
        if(entryType instanceof EnumType<?> enumType){
            List choices = enumChoices((EnumType)enumType);
            return () -> choices;
        }
        return null;
    }
}

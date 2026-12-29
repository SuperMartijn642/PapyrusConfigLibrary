package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;
import com.supermartijn642.papyrus.api.type.CompoundType;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.core.screen.widget.Label;
import com.supermartijn642.papyrus.core.screen.widget.NarrationScope;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.types.CompoundInfo;
import com.supermartijn642.papyrus.core.types.Texts;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Edits a value made with {@link CompoundType} field by field: each field gets its name and the editor for its type. The
 * value is made again from the fields after each edit.
 */
public class CompoundEditor<T> extends EditorWidget<T> implements NarrationScope {

    private final CompoundInfo<T> info;
    private final List<Part<?>> parts = new ArrayList<>();

    public CompoundEditor(EditorContext<T> editContext, CompoundInfo<T> info){
        super(editContext, Layouts.column(Theme.GAP));
        this.info = info;
        for(CompoundType.Field<T,?> field : info.getFields())
            this.addPart(field);
    }

    private <F> void addPart(CompoundType.Field<T,F> field){
        Part<F> part = new Part<>(field, this);
        this.parts.add(part);
        Label label = new Label(Message.literal(field.getName()));
        label.colour(Theme.TEXT_MUTED);
        if(part.editor.isWide()){
            ContainerWidget group = new ContainerWidget(Layouts.column(2));
            group.add(label);
            group.add(part.editor);
            this.add(group);
        }else{
            ContainerWidget line = new ContainerWidget(Layouts.row(Theme.GAP, 1, 0));
            line.add(label);
            line.add(part.editor);
            this.add(line);
        }
    }

    @Override
    public Message getNarrationName(Widget child){
        for(Part<?> part : this.parts){
            if(child.getChildren().contains(part.editor))
                return Message.literal(part.field.getName());
        }
        return null;
    }

    /**
     * Called when a field's editor reports an edit: reports the whole value, or what's wrong with it.
     */
    private void commit(){
        Map<CompoundType.Field<?,?>,Object> values = new IdentityHashMap<>();
        List<String> texts = new ArrayList<>();
        List<Message> problems = new ArrayList<>();
        boolean invalid = false;
        for(Part<?> part : this.parts){
            invalid |= part.collect(values, texts, problems);
        }
        String text = "{" + String.join(", ", texts) + "}";
        if(invalid){
            this.editContext.setInvalid(text, problems, this.captureParts());
            return;
        }
        T value;
        try{
            value = this.info.create(new Values(values));
        }catch(InvalidValueException e){
            this.editContext.setInvalid(text, List.of(e.getReason()), this.captureParts());
            return;
        }catch(RuntimeException e){
            this.editContext.setInvalid(text, List.of(Message.literal(String.valueOf(e.getMessage()))), this.captureParts());
            return;
        }
        this.editContext.setValue(value);
    }

    private Snapshot captureParts(){
        List<ChildContext.State<?>> states = new ArrayList<>();
        for(Part<?> part : this.parts)
            states.add(part.context.capture());
        return new Snapshot(states);
    }

    @Override
    public void showValue(T value){
        if(this.editContext.getInvalidText() == null){
            for(Part<?> part : this.parts)
                part.show(value);
            return;
        }
        // After undo or redo into an invalid state the fields come back as they were, the invalid ones as typed
        if(this.editContext.getInvalidSnapshot() instanceof Snapshot snapshot && snapshot.states().size() == this.parts.size()){
            for(int i = 0; i < this.parts.size(); i++)
                this.parts.get(i).restore(snapshot.states().get(i));
        }
    }

    private record Snapshot(List<ChildContext.State<?>> states) {
    }

    @Override
    public boolean isWide(){
        return true;
    }

    private static final class Values implements CompoundType.FieldValues {

        private final Map<CompoundType.Field<?,?>,Object> values;

        private Values(Map<CompoundType.Field<?,?>,Object> values){
            this.values = values;
        }

        @Override
        public <F> F get(CompoundType.Field<?,F> field){
            if(!this.values.containsKey(field))
                throw new IllegalArgumentException("Field '" + field.getName() + "' doesn't belong to this type!");
            //noinspection unchecked
            return (F)this.values.get(field);
        }
    }

    /**
     * One field: its context and the editor.
     */
    private static final class Part<F> {

        private final CompoundType.Field<?,F> field;
        private final ChildContext<F> context;
        private final ValueEditor<F> editor;

        private <T> Part(CompoundType.Field<T,F> field, CompoundEditor<T> owner){
            this.field = field;
            EditorContext<T> parent = owner.editContext;
            this.context = new ChildContext<>(parent, field.getType(), Message.literal(field.getName()), field.get(parent.getValue()),
                field.get(parent.getDefault()), owner::commit);
            this.editor = BuiltinEditors.create(this.context);
        }

        private boolean collect(Map<CompoundType.Field<?,?>,Object> values, List<String> texts, List<Message> problems){
            if(this.context.isInvalid()){
                texts.add(this.field.getName() + " = " + Texts.quoteIfNeeded(this.context.getInvalidText()));
                for(Message problem : this.context.getProblems())
                    problems.add(Message.translatable("papyrus.type.compound.field", "%s: %s", this.field.getName(), problem));
                return true;
            }
            values.put(this.field, this.context.getValue());
            texts.add(this.field.getName() + " = " + Texts.quoteIfNeeded(this.field.getType().toText(this.context.getValue())));
            return false;
        }

        private void restore(ChildContext.State<?> state){
            //noinspection unchecked
            ChildContext.State<F> typed = (ChildContext.State<F>)state;
            this.context.restore(typed);
            this.editor.showValue(typed.value());
        }

        private <T> void show(T value){
            //noinspection unchecked
            F fieldValue = ((CompoundType.Field<T,F>)this.field).get(value);
            this.context.reset(fieldValue);
            this.editor.showValue(fieldValue);
        }
    }
}

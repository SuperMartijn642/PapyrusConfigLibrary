package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.type.CompoundType;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

public class CompoundTypeBuilder<T> implements CompoundType.Builder<T> {

    private final String id;
    private final List<FieldImpl<T,?>> fields = new ArrayList<>();

    public CompoundTypeBuilder(String id){
        this.id = Objects.requireNonNull(id);
    }

    @Override
    public <F> CompoundType.Field<T,F> field(String name, ValueType<F> type, Function<? super T,? extends F> getter){
        if(name == null || name.isBlank() || name.contains("=") || name.contains(",") || name.contains("{") || name.contains("}"))
            throw new IllegalArgumentException("Field name '" + name + "' of " + this.id + " is invalid!");
        for(FieldImpl<T,?> field : this.fields){
            if(field.getName().equals(name))
                throw new IllegalArgumentException("Type " + this.id + " already has a field '" + name + "'!");
        }
        FieldImpl<T,F> field = new FieldImpl<>(name, Objects.requireNonNull(type), Objects.requireNonNull(getter));
        this.fields.add(field);
        return field;
    }

    @Override
    public ValueType<T> build(Function<CompoundType.FieldValues,? extends T> constructor){
        if(this.fields.isEmpty())
            throw new IllegalStateException("Type " + this.id + " has no fields!");
        return new CompoundValueType<>(this.id, List.copyOf(this.fields), Objects.requireNonNull(constructor));
    }

    private static final class FieldImpl<T, F> implements CompoundType.Field<T,F> {

        private final String name;
        private final ValueType<F> type;
        private final Function<? super T,? extends F> getter;

        private FieldImpl(String name, ValueType<F> type, Function<? super T,? extends F> getter){
            this.name = name;
            this.type = type;
            this.getter = getter;
        }

        @Override
        public String getName(){
            return this.name;
        }

        @Override
        public ValueType<F> getType(){
            return this.type;
        }

        @Override
        public F get(T value){
            return this.getter.apply(value);
        }
    }

    private static final class Values implements CompoundType.FieldValues {

        private final Map<CompoundType.Field<?,?>,Object> values = new IdentityHashMap<>();

        @Override
        public <F> F get(CompoundType.Field<?,F> field){
            if(!this.values.containsKey(field))
                throw new IllegalArgumentException("Field '" + field.getName() + "' doesn't belong to this type!");
            //noinspection unchecked
            return (F)this.values.get(field);
        }
    }

    private static final class CompoundValueType<T> implements ValueType<T>, CompoundInfo<T> {

        private final String id;
        private final List<FieldImpl<T,?>> fields;
        private final Function<CompoundType.FieldValues,? extends T> constructor;

        private CompoundValueType(String id, List<FieldImpl<T,?>> fields, Function<CompoundType.FieldValues,? extends T> constructor){
            this.id = id;
            this.fields = fields;
            this.constructor = constructor;
        }

        @Override
        public String getId(){
            return this.id;
        }

        @Override
        public List<CompoundType.Field<T,?>> getFields(){
            return new ArrayList<>(this.fields);
        }

        @Override
        public T create(CompoundType.FieldValues values){
            return this.construct(values);
        }

        private T construct(CompoundType.FieldValues values){
            T value;
            try{
                value = this.constructor.apply(values);
            }catch(InvalidValueException e){
                throw e;
            }catch(RuntimeException e){
                throw Elements.invalid("papyrus.type.compound.construct", "The value can't be made from its fields: %s", String.valueOf(e.getMessage()));
            }
            if(value == null)
                throw Elements.invalid("papyrus.type.compound.construct", "The value can't be made from its fields: %s", "no value");
            return value;
        }

        // Writing

        @Override
        public ConfigElement write(T value){
            ConfigTable table = ConfigTable.inline();
            for(FieldImpl<T,?> field : this.fields)
                this.writeField(field, value, table);
            return table;
        }

        private <F> void writeField(FieldImpl<T,F> field, T value, ConfigTable table){
            table.put(field.getName(), field.getType().write(field.get(value)));
        }

        // Reading

        @Override
        public T read(ConfigElement element){
            ConfigTable table = Elements.readTable(element);
            Values values = new Values();
            for(FieldImpl<T,?> field : this.fields){
                ConfigElement fieldElement = table.get(field.getName());
                if(fieldElement == null)
                    throw Elements.missingField(field.getName());
                this.readField(field, fieldElement, values);
            }
            return this.construct(values);
        }

        private <F> void readField(FieldImpl<T,F> field, ConfigElement element, Values values){
            try{
                values.values.put(field, field.getType().read(element));
            }catch(InvalidValueException e){
                throw Elements.invalid("papyrus.type.compound.field", "%s: %s", field.getName(), e.getReason());
            }
        }

        // Network

        @Override
        public void encode(T value, PapyrusBuffer buffer){
            for(FieldImpl<T,?> field : this.fields)
                this.encodeField(field, value, buffer);
        }

        private <F> void encodeField(FieldImpl<T,F> field, T value, PapyrusBuffer buffer){
            field.getType().encode(field.get(value), buffer);
        }

        @Override
        public T decode(PapyrusBuffer buffer){
            Values values = new Values();
            for(FieldImpl<T,?> field : this.fields)
                this.decodeField(field, buffer, values);
            return this.construct(values);
        }

        private <F> void decodeField(FieldImpl<T,F> field, PapyrusBuffer buffer, Values values){
            values.values.put(field, field.getType().decode(buffer));
        }

        // Checks

        @Override
        public List<Message> validate(T value){
            List<Message> messages = new ArrayList<>();
            for(FieldImpl<T,?> field : this.fields)
                this.validateField(field, value, messages);
            return messages;
        }

        private <F> void validateField(FieldImpl<T,F> field, T value, List<Message> messages){
            for(Message message : field.getType().validate(field.get(value)))
                messages.add(this.prefix(field, message));
        }

        private Message prefix(FieldImpl<T,?> field, Message message){
            return Message.translatable("papyrus.type.compound.field", "%s: %s", field.getName(), message);
        }

        @Override
        public List<Message> checkLoaded(T value){
            List<Message> messages = new ArrayList<>();
            for(FieldImpl<T,?> field : this.fields)
                this.checkField(field, value, messages);
            return messages;
        }

        private <F> void checkField(FieldImpl<T,F> field, T value, List<Message> messages){
            for(Message message : field.getType().checkLoaded(field.get(value)))
                messages.add(this.prefix(field, message));
        }

        /**
         * Corrects each field that is invalid. Null when a field can't be corrected.
         */
        @Override
        public T correct(T value){
            Values values = new Values();
            boolean changed = false;
            for(FieldImpl<T,?> field : this.fields){
                int result = this.correctField(field, value, values);
                if(result < 0)
                    return null;
                changed |= result > 0;
            }
            if(!changed)
                return value;
            try{
                return this.construct(values);
            }catch(InvalidValueException e){
                return null;
            }
        }

        /**
         * @return -1 when the field can't be corrected, 1 when it was changed, else 0
         */
        private <F> int correctField(FieldImpl<T,F> field, T value, Values values){
            F fieldValue = field.get(value);
            if(field.getType().validate(fieldValue).isEmpty()){
                values.values.put(field, fieldValue);
                return 0;
            }
            F corrected = field.getType().correct(fieldValue);
            if(corrected == null)
                return -1;
            values.values.put(field, corrected);
            return 1;
        }

        // Text

        @Override
        public String toText(T value){
            List<String> pieces = new ArrayList<>();
            for(FieldImpl<T,?> field : this.fields)
                pieces.add(this.textOfField(field, value));
            return "{" + String.join(", ", pieces) + "}";
        }

        private <F> String textOfField(FieldImpl<T,F> field, T value){
            return field.getName() + " = " + Texts.quoteIfNeeded(field.getType().toText(field.get(value)));
        }

        @Override
        public T parseText(String text){
            String stripped = Texts.stripBrackets(text, '{', '}');
            Map<String,String> pieces = new HashMap<>();
            if(!stripped.isBlank()){
                for(String piece : Texts.split(stripped, ',')){
                    int equals = piece.indexOf('=');
                    if(equals < 0)
                        throw Elements.invalid("papyrus.type.compound.piece", "'%s' is not a field, use name = value", piece);
                    pieces.put(piece.substring(0, equals).trim(), Texts.unquote(piece.substring(equals + 1).trim()));
                }
            }
            Values values = new Values();
            for(FieldImpl<T,?> field : this.fields){
                String fieldText = pieces.get(field.getName());
                if(fieldText == null)
                    throw Elements.missingField(field.getName());
                this.parseField(field, fieldText, values);
            }
            return this.construct(values);
        }

        private <F> void parseField(FieldImpl<T,F> field, String text, Values values){
            try{
                values.values.put(field, field.getType().parseText(text));
            }catch(InvalidValueException e){
                throw Elements.invalid("papyrus.type.compound.field", "%s: %s", field.getName(), e.getReason());
            }
        }

        @Override
        public String getHint(){
            List<String> parts = new ArrayList<>();
            for(FieldImpl<T,?> field : this.fields){
                String hint = field.getType().getHint();
                parts.add(hint == null ? field.getName() : field.getName() + " (" + hint + ")");
            }
            return "Fields: " + String.join(", ", parts);
        }

        @Override
        public boolean areEqual(T a, T b){
            for(FieldImpl<T,?> field : this.fields){
                if(!this.fieldsEqual(field, a, b))
                    return false;
            }
            return true;
        }

        private <F> boolean fieldsEqual(FieldImpl<T,F> field, T a, T b){
            return field.getType().areEqual(field.get(a), field.get(b));
        }
    }
}

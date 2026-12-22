package com.supermartijn642.papyrus.api.type;

import com.supermartijn642.papyrus.core.types.CompoundTypeBuilder;

import java.util.function.Function;

/**
 * Builds a value type out of named fields, each of an existing type. The file form (an inline table), the network
 * codec, the text form and the checks come from the fields:
 * <pre>{@code
 * record Cost(ResourceKey<Item> item, int count) {}
 *
 * CompoundType.Builder<Cost> builder = CompoundType.builder("mymod:cost");
 * CompoundType.Field<Cost,ResourceKey<Item>> item = builder.field("item", ValueTypes.registryType(Registries.ITEM), Cost::item);
 * CompoundType.Field<Cost,Integer> count = builder.field("count", ValueTypes.intType(1, 64), Cost::count);
 * ValueType<Cost> COST = builder.build(fields -> new Cost(fields.get(item), fields.get(count)));
 * }</pre>
 */
public final class CompoundType {

    private CompoundType(){
    }

    /**
     * @param id the type's id, such as {@code mymod:cost}
     */
    public static <T> Builder<T> builder(String id){
        return new CompoundTypeBuilder<>(id);
    }

    public interface Builder<T> {

        /**
         * Adds a field. The getter reads the field from a value.
         */
        <F> Field<T,F> field(String name, ValueType<F> type, Function<? super T,? extends F> getter);

        /**
         * Creates the type. The constructor makes a value from its fields.
         */
        ValueType<T> build(Function<FieldValues,? extends T> constructor);
    }

    public interface Field<T, F> {

        String getName();

        ValueType<F> getType();

        F get(T value);
    }

    public interface FieldValues {

        <F> F get(Field<?,F> field);
    }
}

package com.supermartijn642.papyrus.api.condition;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;

import java.util.Set;
import java.util.function.Predicate;

/**
 * When a value, category or config is active. While a condition isn't met, the mod reads the value's fallback and the
 * screen shows the value greyed out with the condition's reason.
 */
public interface Condition {

    /**
     * Whether the condition is met for the given values.
     */
    boolean test(Values values);

    /**
     * What's needed, shown while the condition isn't met, such as "Needs Allow unbreakable blocks".
     */
    Message getReason(Values values);

    /**
     * The values this condition reads; it's checked again when one of them changes.
     */
    Set<ConfigValue<?>> getDependencies();

    /**
     * The same condition with another reason.
     */
    default Condition withReason(Message reason){
        return new BasicConditions.ReasonCondition(this, reason);
    }

    /**
     * Met while the boolean value is true.
     */
    static Condition value(ConfigValue<Boolean> value){
        return new BasicConditions.ValueCondition<>(value, Boolean.TRUE::equals, null);
    }

    /**
     * Met while the value passes the predicate.
     */
    static <T> Condition when(ConfigValue<T> value, Predicate<? super T> predicate, Message reason){
        return new BasicConditions.ValueCondition<>(value, predicate, reason);
    }

    /**
     * Met when a mod with the given id is installed.
     */
    static Condition modLoaded(String modid){
        return new BasicConditions.ModLoadedCondition(modid);
    }

    static Condition not(Condition condition){
        return new BasicConditions.NotCondition(condition);
    }

    /**
     * Met when all conditions are met. The reason is that of the first one that isn't.
     */
    static Condition and(Condition... conditions){
        return new BasicConditions.AllCondition(conditions);
    }

    /**
     * Met when any condition is met. The reason is that of the first one.
     */
    static Condition or(Condition... conditions){
        return new BasicConditions.AnyCondition(conditions);
    }
}

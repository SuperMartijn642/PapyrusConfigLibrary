package com.supermartijn642.papyrus.api.condition;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.PapyrusCore;

import java.util.*;
import java.util.function.Predicate;

final class BasicConditions {

    private BasicConditions(){
    }

    static final class ValueCondition<T> implements Condition {

        private final ConfigValue<T> value;
        private final Predicate<? super T> predicate;
        private final Message reason;

        ValueCondition(ConfigValue<T> value, Predicate<? super T> predicate, Message reason){
            this.value = Objects.requireNonNull(value);
            this.predicate = Objects.requireNonNull(predicate);
            this.reason = reason;
        }

        @Override
        public boolean test(Values values){
            return this.predicate.test(values.get(this.value));
        }

        @Override
        public Message getReason(Values values){
            if(this.reason != null)
                return this.reason;
            Message name = Message.translatable(PapyrusCore.translationKey(this.value), PapyrusCore.displayName(this.value));
            return Message.translatable("papyrus.condition.needs_value", "Needs %s", name);
        }

        @Override
        public Set<ConfigValue<?>> getDependencies(){
            return Set.of(this.value);
        }
    }

    static final class ModLoadedCondition implements Condition {

        private final String modid;

        ModLoadedCondition(String modid){
            this.modid = Objects.requireNonNull(modid);
        }

        @Override
        public boolean test(Values values){
            return PapyrusCore.isModLoaded(this.modid);
        }

        @Override
        public Message getReason(Values values){
            return Message.translatable("papyrus.condition.needs_mod", "Needs %s", PapyrusCore.modName(this.modid));
        }

        @Override
        public Set<ConfigValue<?>> getDependencies(){
            return Set.of();
        }
    }

    static final class NotCondition implements Condition {

        private final Condition condition;

        NotCondition(Condition condition){
            this.condition = Objects.requireNonNull(condition);
        }

        @Override
        public boolean test(Values values){
            return !this.condition.test(values);
        }

        @Override
        public Message getReason(Values values){
            return Message.translatable("papyrus.condition.not", "Not available with the current settings");
        }

        @Override
        public Set<ConfigValue<?>> getDependencies(){
            return this.condition.getDependencies();
        }
    }

    static final class AllCondition implements Condition {

        private final Condition[] conditions;

        AllCondition(Condition[] conditions){
            this.conditions = conditions.clone();
        }

        @Override
        public boolean test(Values values){
            for(Condition condition : this.conditions){
                if(!condition.test(values))
                    return false;
            }
            return true;
        }

        @Override
        public Message getReason(Values values){
            for(Condition condition : this.conditions){
                if(!condition.test(values))
                    return condition.getReason(values);
            }
            return this.conditions.length == 0 ? Message.literal("") : this.conditions[0].getReason(values);
        }

        @Override
        public Set<ConfigValue<?>> getDependencies(){
            return collectDependencies(this.conditions);
        }
    }

    static final class AnyCondition implements Condition {

        private final Condition[] conditions;

        AnyCondition(Condition[] conditions){
            this.conditions = conditions.clone();
        }

        @Override
        public boolean test(Values values){
            for(Condition condition : this.conditions){
                if(condition.test(values))
                    return true;
            }
            return this.conditions.length == 0;
        }

        @Override
        public Message getReason(Values values){
            return this.conditions.length == 0 ? Message.literal("") : this.conditions[0].getReason(values);
        }

        @Override
        public Set<ConfigValue<?>> getDependencies(){
            return collectDependencies(this.conditions);
        }
    }

    static final class ReasonCondition implements Condition {

        private final Condition condition;
        private final Message reason;

        ReasonCondition(Condition condition, Message reason){
            this.condition = Objects.requireNonNull(condition);
            this.reason = Objects.requireNonNull(reason);
        }

        @Override
        public boolean test(Values values){
            return this.condition.test(values);
        }

        @Override
        public Message getReason(Values values){
            return this.reason;
        }

        @Override
        public Set<ConfigValue<?>> getDependencies(){
            return this.condition.getDependencies();
        }
    }

    private static Set<ConfigValue<?>> collectDependencies(Condition[] conditions){
        Set<ConfigValue<?>> dependencies = new HashSet<>();
        for(Condition condition : conditions)
            dependencies.addAll(condition.getDependencies());
        return Collections.unmodifiableSet(dependencies);
    }
}

package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.condition.Values;
import com.supermartijn642.papyrus.core.PapyrusCore;

import java.util.List;
import java.util.function.Predicate;

/**
 * A check over several values of a config.
 */
public record CrossCheck(Predicate<Values> check, Message message, List<ConfigValue<?>> involved) {

    /**
     * Whether the check passes. A check that throws counts as passed and is logged.
     */
    public boolean test(Values values){
        try{
            return this.check.test(values);
        }catch(Exception e){
            PapyrusCore.LOGGER.error("A config check of '" + this.message.getText() + "' threw an exception!", e);
            return true;
        }
    }
}

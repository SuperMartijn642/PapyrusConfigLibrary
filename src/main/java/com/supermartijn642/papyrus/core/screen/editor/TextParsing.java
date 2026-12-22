package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.ValueType;

/**
 * Parses the text of an editor with a type's {@code parseText}. Types that come with other mods may throw other exceptions
 * than {@link InvalidValueException} on half-typed text, which count as invalid text as well.
 */
final class TextParsing {

    private TextParsing(){
    }

    /**
     * The result of parsing: the value, or the problem when the text is invalid.
     */
    record Result<T>(T value, Message problem) {

        boolean isValid(){
            return this.problem == null;
        }
    }

    static <T> Result<T> tryParse(ValueType<T> type, String text){
        try{
            T value = type.parseText(text);
            if(value == null)
                return new Result<>(null, Message.translatable("papyrus.edit.invalid", "Invalid value"));
            return new Result<>(value, null);
        }catch(InvalidValueException e){
            return new Result<>(null, e.getReason());
        }catch(RuntimeException e){
            return new Result<>(null, Message.literal(String.valueOf(e.getMessage())));
        }
    }
}

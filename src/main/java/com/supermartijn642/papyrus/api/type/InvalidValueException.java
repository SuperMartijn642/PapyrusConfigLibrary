package com.supermartijn642.papyrus.api.type;

import com.supermartijn642.papyrus.api.Message;

/**
 * Thrown by a {@link ValueType} when a file element, text or network data can't be turned into a value.
 */
public class InvalidValueException extends RuntimeException {

    private final Message reason;
    private final Object partialValue;

    /**
     * Creates an exception for data that can't be used at all.
     * @param reason why the data is invalid
     */
    public InvalidValueException(Message reason){
        this(reason, null);
    }

    /**
     * Creates an exception for data that can't be used at all.
     * @param reason why the data is invalid, as plain text
     */
    public InvalidValueException(String reason){
        this(Message.literal(reason));
    }

    /**
     * Creates an exception for data of which only a part can be used, such as a list with some entries that can't be read.
     * @param reason       why the data is invalid, for example which entries were dropped
     * @param partialValue the value made from the parts that could be read, or null when nothing could be kept
     */
    public InvalidValueException(Message reason, Object partialValue){
        super(reason.getText());
        this.reason = reason;
        this.partialValue = partialValue;
    }

    public Message getReason(){
        return this.reason;
    }

    /**
     * Returns the value made from the parts of the data that could be read, or null when nothing could be kept. It is
     * of the value type's own value class. Callers may use it instead of the default value, after reporting the reason.
     */
    public Object getPartialValue(){
        return this.partialValue;
    }
}

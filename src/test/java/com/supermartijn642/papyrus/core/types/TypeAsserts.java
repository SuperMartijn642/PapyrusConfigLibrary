package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.type.InvalidValueException;
import com.supermartijn642.papyrus.api.type.PapyrusBuffer;
import com.supermartijn642.papyrus.api.type.ValueType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Round trips shared by the type tests.
 */
final class TypeAsserts {

    private TypeAsserts(){
    }

    /**
     * Checks that the value survives the file form, the network codec and the text form.
     */
    static <T> void roundTrip(ValueType<T> type, T value){
        ConfigElement element = type.write(value);
        assertTrue(type.areEqual(value, type.read(element)), "file form " + element + " of " + type.toText(value));

        PapyrusBuffer buffer = new PapyrusBuffer();
        type.encode(value, buffer);
        PapyrusBuffer received = PapyrusBuffer.wrap(buffer.toByteArray());
        assertTrue(type.areEqual(value, type.decode(received)), "network form of " + type.toText(value));
        assertEquals(0, received.readableBytes(), "bytes left after decoding " + type.toText(value));

        String text = type.toText(value);
        assertTrue(type.areEqual(value, type.parseText(text)), "text form '" + text + "'");
    }

    static void assertInvalid(Runnable action){
        assertThrows(InvalidValueException.class, action::run);
    }

    static String message(Runnable action){
        return assertThrows(InvalidValueException.class, action::run).getMessage();
    }
}

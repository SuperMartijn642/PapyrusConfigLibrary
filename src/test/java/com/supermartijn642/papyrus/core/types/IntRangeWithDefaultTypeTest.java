package com.supermartijn642.papyrus.core.types;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import org.junit.jupiter.api.Test;

import static com.supermartijn642.papyrus.core.types.TypeAsserts.assertInvalid;
import static com.supermartijn642.papyrus.core.types.TypeAsserts.roundTrip;
import static org.junit.jupiter.api.Assertions.*;

class IntRangeWithDefaultTypeTest {

    private final IntRangeWithDefaultType type = new IntRangeWithDefaultType(0, 20);

    @Test
    void roundTrips(){
        roundTrip(this.type, new IntRangeWithDefault(3, 11, 8));
        roundTrip(this.type, new IntRangeWithDefault(5, 5, 5));
        roundTrip(new IntRangeWithDefaultType(-10, 10), new IntRangeWithDefault(-9, -2, -4));
        ConfigTable table = (ConfigTable)this.type.write(new IntRangeWithDefault(3, 11, 8));
        assertEquals(3, table.get("min").asLong());
        assertEquals(11, table.get("max").asLong());
        assertEquals(8, table.get("default").asLong());
    }

    @Test
    void readsTypedText(){
        IntRangeWithDefault expected = new IntRangeWithDefault(3, 11, 8);
        assertEquals(expected, this.type.parseText("3..11, default 8"));
        assertEquals(expected, this.type.parseText("3 to 11, 8"));
        assertEquals(expected, this.type.parseText(" 3-11 default 8 "));
        assertEquals(expected, this.type.read(ConfigElement.of("3..11, default 8")));
        assertInvalid(() -> this.type.parseText("3..11"));
        assertInvalid(() -> this.type.parseText("11..3, default 8"));
        ConfigTable missing = ConfigTable.inline();
        missing.put("min", ConfigElement.of(3));
        missing.put("max", ConfigElement.of(11));
        assertInvalid(() -> this.type.read(missing));
    }

    @Test
    void checksTheEndsAndTheDefault(){
        assertTrue(this.type.validate(new IntRangeWithDefault(0, 20, 20)).isEmpty());
        assertEquals("papyrus.type.range.bounds", this.type.validate(new IntRangeWithDefault(-1, 5, 2)).get(0).getTranslationKey());
        assertEquals("The default must be between 3 and 11", this.type.validate(new IntRangeWithDefault(3, 11, 12)).get(0).getText());
        assertEquals(new IntRangeWithDefault(3, 11, 11), this.type.correct(new IntRangeWithDefault(3, 11, 12)));
        assertEquals(new IntRangeWithDefault(0, 20, 0), this.type.correct(new IntRangeWithDefault(-5, 30, -4)));
        assertThrows(IllegalArgumentException.class, () -> new IntRangeWithDefault(5, 3, 4));
    }

    @Test
    void theExampleInTheFileIsAllowed(){
        assertTrue(this.type.getHint().contains("{min = 3, max = 11, default = 8}"));
        assertTrue(new IntRangeWithDefaultType(1, 10).getHint().contains("{min = 1, max = 10, default = 5}"));
    }

    @Test
    void theDefaultNameBelongsToOneValue(){
        Message name = Message.literal("Usual size");
        assertEquals(name, this.type.withDefaultName(name).getDefaultName());
        assertNull(this.type.getDefaultName());
    }
}

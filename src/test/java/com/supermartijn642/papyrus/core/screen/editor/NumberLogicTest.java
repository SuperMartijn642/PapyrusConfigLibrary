package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.core.types.NumberType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NumberLogicTest {

    private static NumberType<?> number(Object type){
        return (NumberType<?>)type;
    }

    @Test
    void integerTypes(){
        assertTrue(NumberLogic.isInteger(number(ValueTypes.intType(0, 10))));
        assertTrue(NumberLogic.isInteger(number(ValueTypes.longType(0, 10))));
        assertFalse(NumberLogic.isInteger(number(ValueTypes.floatType(0, 10))));
        assertFalse(NumberLogic.isInteger(number(ValueTypes.doubleType(0, 10))));
    }

    @Test
    void slidersNeedANarrowRange(){
        assertTrue(NumberLogic.wantsSlider(number(ValueTypes.intType(0, 10))));
        assertTrue(NumberLogic.wantsSlider(number(ValueTypes.doubleType(-1, 1))));
        assertTrue(NumberLogic.wantsSlider(number(ValueTypes.floatType(0, 5))));
        assertFalse(NumberLogic.wantsSlider(number(ValueTypes.intType())));
        assertFalse(NumberLogic.wantsSlider(number(ValueTypes.longType())));
        assertFalse(NumberLogic.wantsSlider(number(ValueTypes.doubleType())));
        assertFalse(NumberLogic.wantsSlider(number(ValueTypes.floatType())));
        assertFalse(NumberLogic.wantsSlider(number(ValueTypes.intType(0, 100_000_000))));
        assertFalse(NumberLogic.wantsSlider(number(ValueTypes.intType(0, Integer.MAX_VALUE))));
    }

    @Test
    void steps(){
        assertEquals(1, NumberLogic.sliderStep(number(ValueTypes.intType(0, 10))));
        assertEquals(1, NumberLogic.sliderStep(number(ValueTypes.longType(0, 1000))));
        assertEquals(0.01, NumberLogic.sliderStep(number(ValueTypes.doubleType(0, 5))), 1e-12);
        assertEquals(1, NumberLogic.sliderStep(number(ValueTypes.doubleType(0, 1000))), 1e-12);
        assertEquals(1, NumberLogic.sliderStep(number(ValueTypes.doubleType(0, 100000))), 1e-12);
    }

    @Test
    void decimalsOfASteps(){
        assertEquals(0, NumberLogic.decimals(1));
        assertEquals(0, NumberLogic.decimals(10));
        assertEquals(1, NumberLogic.decimals(0.1));
        assertEquals(2, NumberLogic.decimals(0.01));
        assertEquals(3, NumberLogic.decimals(0.001));
    }

    @Test
    void formatting(){
        assertEquals("4", NumberLogic.format(3.7, 1));
        assertEquals("0.50", NumberLogic.format(0.5, 0.01));
        assertEquals("2.3", NumberLogic.format(2.25, 0.1));
        assertEquals("-1.00", NumberLogic.format(-1, 0.01));
    }

    @Test
    void convertingKeepsTheClassOfTheType(){
        assertEquals(4, NumberLogic.convert(number(ValueTypes.intType(0, 10)), 3.6, 1));
        assertInstanceOf(Integer.class, NumberLogic.convert(number(ValueTypes.intType(0, 10)), 3.6, 1));
        assertEquals(4L, NumberLogic.convert(number(ValueTypes.longType(0, 10)), 3.6, 1));
        assertInstanceOf(Long.class, NumberLogic.convert(number(ValueTypes.longType(0, 10)), 3.6, 1));
        assertEquals(2.35, NumberLogic.convert(number(ValueTypes.doubleType(0, 5)), 2.3456, 0.01));
        assertInstanceOf(Double.class, NumberLogic.convert(number(ValueTypes.doubleType(0, 5)), 2.3456, 0.01));
        assertEquals(2.35f, NumberLogic.convert(number(ValueTypes.floatType(0, 5)), 2.3456, 0.01));
        assertInstanceOf(Float.class, NumberLogic.convert(number(ValueTypes.floatType(0, 5)), 2.3456, 0.01));
    }

    @Test
    void convertingStaysInTheRange(){
        assertEquals(10, NumberLogic.convert(number(ValueTypes.intType(0, 10)), 12.4, 1));
        assertEquals(0, NumberLogic.convert(number(ValueTypes.intType(0, 10)), -3, 1));
        assertEquals(5.0, NumberLogic.convert(number(ValueTypes.doubleType(0, 5)), 9, 0.01));
    }

    @Test
    void roundingNeverLeavesTheRange(){
        // Ends with more decimals than the step
        assertEquals(0.1234, NumberLogic.convert(number(ValueTypes.doubleType(0.1234, 0.5)), 0.1234, 0.001));
        assertEquals(0.125, NumberLogic.convert(number(ValueTypes.doubleType(0, 0.125)), 0.125, 0.01));
        assertEquals(0.12, NumberLogic.convert(number(ValueTypes.doubleType(0, 0.125)), 0.1249, 0.01));
        // Longs beyond what a double holds
        NumberType<?> big = number(ValueTypes.longType(100000000000000001L, 100000000000000011L));
        assertEquals(100000000000000001L, NumberLogic.convert(big, 1e17, 1));
        assertEquals(100000000000000011L, NumberLogic.convert(big, 1.0000000000000002e17, 1));
        assertFalse(NumberLogic.wantsSlider(big));
        assertTrue(NumberLogic.wantsSlider(number(ValueTypes.longType(-5, 5))));
    }

    @Test
    void wideRangesKeepTheirSlider(){
        assertTrue(NumberLogic.sliderFits(0, 2000, 1));
        assertFalse(NumberLogic.sliderFits(0, 2001, 1));
        assertTrue(NumberLogic.wantsSlider(number(ValueTypes.intType(0, 1500))));
        NumberType<?> wide = number(ValueTypes.doubleType(0, 1000));
        assertTrue(NumberLogic.stepsReach(wide, 25.0));
        assertTrue(NumberLogic.stepsReach(wide, 0.0));
        assertFalse(NumberLogic.stepsReach(wide, 0.25), "a default smaller than a step needs the field");
        NumberType<Integer> open = (NumberType<Integer>)ValueTypes.intType(0, Integer.MAX_VALUE);
        assertEquals("0", NumberLogic.endText(open, open.getMin()));
        assertNull(NumberLogic.endText(open, open.getMax()));
    }

    @Test
    void specialNumbersAreNotPartOfTheControl(){
        NumberType<Integer> top = (NumberType<Integer>)ValueTypes.intType(0, 10);
        top.markSpecial(10, Message.literal("All"));
        assertEquals(9, NumberLogic.normalMax(top));
        assertEquals(0, NumberLogic.normalMin(top));
        assertEquals(9, NumberLogic.offsetNormal(top, 9, 1));

        NumberType<Integer> bottom = (NumberType<Integer>)ValueTypes.intType(0, 10);
        bottom.markSpecial(0, Message.literal("Off"));
        assertEquals(1, NumberLogic.normalMin(bottom));
        assertEquals(1, NumberLogic.offsetNormal(bottom, 1, -1));

        NumberType<Integer> middle = (NumberType<Integer>)ValueTypes.intType(0, 10);
        middle.markSpecial(5, Message.literal("Half"));
        assertEquals(6, NumberLogic.offsetNormal(middle, 4, 1));
        assertEquals(4, NumberLogic.offsetNormal(middle, 6, -1));

        NumberType<Integer> outside = (NumberType<Integer>)ValueTypes.intType(1, 10);
        outside.markSpecial(-1, Message.literal("No limit"));
        assertEquals(1, NumberLogic.normalMin(outside));
        assertEquals(1, NumberLogic.offsetNormal(outside, 1, -1));
    }

    @Test
    void nanBecomesTheMinimum(){
        assertEquals(1.0, NumberLogic.convert(number(ValueTypes.doubleType(1, 5)), Double.NaN, 0.01));
    }
}

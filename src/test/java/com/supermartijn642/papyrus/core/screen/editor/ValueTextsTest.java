package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.type.ValueTypes;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import com.supermartijn642.papyrus.api.value.IntRangeWithDefault;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.types.DurationType;
import com.supermartijn642.papyrus.core.types.EnumType;
import com.supermartijn642.papyrus.core.types.IntRangeWithDefaultType;
import com.supermartijn642.papyrus.core.types.NumberType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValueTextsTest {

    private enum Display {
        BAR_AND_NUMBERS, hidden, WhenSneaking
    }

    private static List<String> texts(List<Message> messages){
        return messages.stream().map(Message::getText).toList();
    }

    @Test
    void specialNumbersShowTheirLabel(){
        NumberType<Integer> type = (NumberType<Integer>)ValueTypes.intType(1, 64);
        type.markSpecial(-1, Message.literal("No limit"));
        assertEquals("No limit", ValueTexts.shown(type, -1).getText());
        assertEquals("12", ValueTexts.shown(type, 12).getText());
    }

    @Test
    void rangesWithADefaultSayWhatIsWhat(){
        IntRangeWithDefaultType type = new IntRangeWithDefaultType(0, 20);
        IntRangeWithDefault value = new IntRangeWithDefault(3, 11, 8);
        assertEquals("3 to 11, starts at 8", ValueTexts.shown(type, value).getText());
        assertEquals("3 to 11, Usual size: 8", ValueTexts.shown(type.withDefaultName(Message.literal("Usual size")), value).getText());
    }

    @Test
    void enumOptionsAreNamedAfterTheirConstants(){
        EnumType<Display> type = new EnumType<>(Display.class, false);
        assertEquals("Bar and numbers", type.getName(Display.BAR_AND_NUMBERS).getText());
        assertEquals("Hidden", type.getName(Display.hidden).getText());
        assertEquals("When sneaking", type.getName(Display.WhenSneaking).getText());

        EnumType<Display> named = type.named("config.testmod.display", Map.of(Display.hidden, "Never"));
        Message name = named.getName(Display.hidden);
        assertEquals("config.testmod.display.hidden", name.getTranslationKey());
        assertEquals("Never", name.getText());
        assertEquals("config.testmod.display.bar_and_numbers", named.getName(Display.BAR_AND_NUMBERS).getTranslationKey());
        assertEquals("config.testmod.display.whensneaking", named.getName(Display.WhenSneaking).getTranslationKey());
    }

    @Test
    void tickDurationsAreShownInTicks(){
        DurationType type = new DurationType(DurationUnit.TICKS, 0, 100_000);
        assertEquals("50 ticks", ValueTexts.shown(type, 50L).getText());
        assertEquals("1 tick", ValueTexts.shown(type, 1L).getText());
        assertEquals(List.of("20 ticks = 1 second, so 50 ticks = 2.5 seconds", "You can also type 5s or 1m 30s"), texts(Durations.hints(type, 50L, true)));
        assertEquals(List.of("20 ticks = 1 second, so 1800 ticks = 1 minute 30 seconds"), texts(Durations.hints(type, 1800L, false)));
        assertEquals(List.of("20 ticks = 1 second"), texts(Durations.hints(type, 0L, false)));
        assertTrue(Durations.hints(ValueTypes.intType(0, 10), 3, true).isEmpty());
    }

    @Test
    void durationFieldsExplainWhatIsTyped(){
        TextField.Annotation ticks = Durations.annotation(new DurationType(DurationUnit.TICKS, 0, 100_000));
        assertEquals("t", ticks.suffix("50"));
        assertEquals("", ticks.suffix("5s"));
        assertEquals("= 2.5s", ticks.note("50"));
        assertEquals("= 100t", ticks.note("5s"));
        assertEquals("", ticks.note("soon"));
        assertEquals("50 ticks", ticks.narrated("50").getText());
        assertEquals("5s", ticks.narrated("5s").getText());

        TextField.Annotation milliseconds = Durations.annotation(new DurationType(DurationUnit.MILLISECONDS, 0, 1_000_000));
        assertEquals("ms", milliseconds.suffix("250"));
        assertEquals("", milliseconds.note("250"));
        assertEquals("= 1.5s", milliseconds.note("1500"));
        assertEquals("= 1m 30s", milliseconds.note("90000"));
        assertEquals("= 2000ms", milliseconds.note("2s"));
    }

    @Test
    void onlyBareNumbersArePlain(){
        assertTrue(DurationType.isPlainNumber(" 50 "));
        assertTrue(!DurationType.isPlainNumber("50t"));
        assertTrue(!DurationType.isPlainNumber("1m 30s"));
    }
}

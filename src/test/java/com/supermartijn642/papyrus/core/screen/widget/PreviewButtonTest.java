package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.screen.preview.PreviewButton;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class PreviewButtonTest {

    private final FakeScreenContext context = new FakeScreenContext();
    private int presses;

    @Test
    public void aLabelChangedByAPressIsNarrated(){
        PreviewButton button = new PreviewButton(() -> Message.literal("Pressed " + this.presses), () -> this.presses++);
        button.attach(this.context);
        button.press();
        assertEquals(1, this.presses);
        assertEquals(List.of(button), this.context.narrated);
    }

    @Test
    public void aLabelThatStaysTheSameIsNotRepeated(){
        PreviewButton button = new PreviewButton(() -> Message.literal("Play"), () -> this.presses++);
        button.attach(this.context);
        button.press();
        assertEquals(1, this.presses);
        assertEquals(List.of(), this.context.narrated);
    }
}

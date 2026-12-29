package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.core.screen.widget.Button;

import java.util.function.Supplier;

/**
 * A button for previews, whose label follows the values.
 */
public final class PreviewButton extends Button {

    private final Supplier<Message> label;

    public PreviewButton(Supplier<Message> label, Runnable action){
        super(label.get(), action);
        this.label = label;
    }

    @Override
    public int getPreferredWidth(){
        this.setLabel(this.label.get());
        return super.getPreferredWidth();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.setLabel(this.label.get());
        super.render(context, mouseX, mouseY);
    }

    @Override
    public void narrate(Narration narration){
        this.setLabel(this.label.get());
        super.narrate(narration);
    }
}

package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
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

    /**
     * The narrator says the new label when pressing the button changed it.
     */
    @Override
    protected void activate(){
        Message before = this.label.get();
        super.activate();
        ScreenContext context = this.getContext();
        if(context != null && !before.equals(this.label.get()))
            context.narrate(this);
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

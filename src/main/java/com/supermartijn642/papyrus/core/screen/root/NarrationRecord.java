package com.supermartijn642.papyrus.core.screen.root;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Widget;

/**
 * What a widget told the narrator, kept so that something can be added before it is passed on.
 */
public final class NarrationRecord implements Narration {

    private Message title, position, hint, usage;

    public static NarrationRecord of(Widget widget){
        NarrationRecord record = new NarrationRecord();
        widget.narrate(record);
        return record;
    }

    @Override
    public void title(Message message){
        this.title = message;
    }

    @Override
    public void position(Message message){
        this.position = message;
    }

    @Override
    public void hint(Message message){
        this.hint = message;
    }

    @Override
    public void usage(Message message){
        this.usage = message;
    }

    public Message getTitle(){
        return this.title;
    }

    /**
     * Adds to the hint, as a second hint would replace the first.
     *
     * @param message what to add, or null for nothing
     */
    public void addHint(Message message){
        if(message == null)
            return;
        this.hint = this.hint == null ? message : Message.translatable("papyrus.narration.both", "%s. %s", this.hint, message);
    }

    public void passTo(Narration narration){
        if(this.title != null)
            narration.title(this.title);
        if(this.position != null)
            narration.position(this.position);
        if(this.hint != null)
            narration.hint(this.hint);
        if(this.usage != null)
            narration.usage(this.usage);
    }
}

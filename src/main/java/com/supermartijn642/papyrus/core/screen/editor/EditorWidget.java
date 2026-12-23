package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.api.screen.editor.ValueEditor;

/**
 * The base of the built-in editors: a container that keeps the editor's context and the undo group of a typing burst.
 */
public abstract class EditorWidget<T> extends ContainerWidget implements ValueEditor<T> {

    protected final EditorContext<T> editContext;
    private boolean grouped;

    protected EditorWidget(EditorContext<T> editContext, Layout layout){
        super(layout);
        this.editContext = editContext;
    }

    protected EditorWidget(EditorContext<T> editContext){
        this(editContext, Layouts.stack());
    }

    /**
     * Starts the undo group of a burst of edits, unless one is running.
     */
    protected void startGroup(){
        if(!this.grouped){
            this.grouped = true;
            this.editContext.beginGroup();
        }
    }

    protected void stopGroup(){
        if(this.grouped){
            this.grouped = false;
            this.editContext.endGroup();
        }
    }

    protected void groupWhile(boolean active){
        if(active)
            this.startGroup();
        else
            this.stopGroup();
    }

    @Override
    public void detach(){
        // A group left open would swallow later edits
        this.stopGroup();
        super.detach();
    }
}

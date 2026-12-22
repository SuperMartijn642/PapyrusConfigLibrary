package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.widget.Slider;
import com.supermartijn642.papyrus.core.screen.widget.Stepper;

import java.util.List;

/**
 * Places a control and, over the part of it that shows the value, the editor its value is typed in. The editor is only
 * shown while it's used. The control is the first child and sets the size.
 */
final class TypingOverlay implements Layout {

    /**
     * Shows the text editor, focuses it and selects its text, so typing replaces the value.
     */
    static void open(TextEditor<?> editor, ScreenContext context){
        editor.setVisible(true);
        if(context == null)
            return;
        context.setFocus(editor.field());
        editor.field().getModel().selectAll();
    }

    @Override
    public int getPreferredWidth(List<? extends Widget> children){
        return children.isEmpty() ? 0 : children.get(0).getPreferredWidth();
    }

    @Override
    public int getMinimumWidth(List<? extends Widget> children){
        return children.isEmpty() ? 0 : children.get(0).getMinimumWidth();
    }

    @Override
    public int getPreferredHeight(List<? extends Widget> children, int width){
        return children.isEmpty() ? 0 : children.get(0).getPreferredHeight(width);
    }

    @Override
    public void arrange(List<? extends Widget> children, Rect area){
        if(children.isEmpty())
            return;
        Widget control = children.get(0);
        control.setBounds(area);
        if(children.size() < 2)
            return;
        Rect typing;
        if(control instanceof Slider slider)
            typing = slider.getEditArea();
        else if(control instanceof Stepper stepper)
            typing = stepper.getEditArea();
        else{
            // The control can be higher than the fields
            int height = Math.min(area.height(), children.get(1).getPreferredHeight(area.width()));
            typing = new Rect(area.x(), area.y() + (area.height() - height) / 2, area.width(), height);
        }
        children.get(1).setBounds(typing);
    }
}

package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;

import java.util.List;

/**
 * A control with its text editor and a chip: the chip left of the control, or below it where there's no room next to
 * it. The children are the control, the text editor and the chip.
 */
final class ChipLayout implements Layout {

    private static final int GAP = 4;
    private static final int BELOW_GAP = 2;
    /**
     * The control goes above the chip rather than get narrower than this.
     */
    private static final int CONTROL_ROOM = 84;

    private final TypingOverlay typing = new TypingOverlay();

    private static boolean beside(List<? extends Widget> children, int width){
        return width - GAP - children.get(2).getPreferredWidth() >= Math.min(children.get(0).getPreferredWidth(), CONTROL_ROOM);
    }

    @Override
    public int getPreferredWidth(List<? extends Widget> children){
        return children.get(0).getPreferredWidth() + GAP + children.get(2).getPreferredWidth();
    }

    @Override
    public int getMinimumWidth(List<? extends Widget> children){
        return Math.max(children.get(0).getMinimumWidth(), children.get(2).getMinimumWidth());
    }

    @Override
    public int getPreferredHeight(List<? extends Widget> children, int width){
        Widget control = children.get(0), chip = children.get(2);
        int chipHeight = chip.getPreferredHeight(width);
        if(beside(children, width))
            return Math.max(control.getPreferredHeight(width - GAP - chip.getPreferredWidth()), chipHeight);
        return control.getPreferredHeight(width) + BELOW_GAP + chipHeight;
    }

    @Override
    public void arrange(List<? extends Widget> children, Rect area){
        // While the editor is being filled
        if(children.size() < 3)
            return;
        Widget control = children.get(0), chip = children.get(2);
        int chipWidth = Math.min(area.width(), chip.getPreferredWidth()), chipHeight = chip.getPreferredHeight(chipWidth);
        Rect controlArea;
        if(beside(children, area.width())){
            int width = area.width() - GAP - chipWidth;
            int height = Math.min(area.height(), control.getPreferredHeight(width));
            chip.setBounds(new Rect(area.x(), area.y() + (area.height() - chipHeight) / 2, chipWidth, chipHeight));
            controlArea = new Rect(area.right() - width, area.y() + (area.height() - height) / 2, width, height);
        }else{
            int height = control.getPreferredHeight(area.width());
            controlArea = new Rect(area.x(), area.y(), area.width(), height);
            chip.setBounds(new Rect(area.right() - chipWidth, area.y() + height + BELOW_GAP, chipWidth, chipHeight));
        }
        this.typing.arrange(children.subList(0, 2), controlArea);
    }
}

package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.List;
import java.util.Objects;

/**
 * A preview with a centred row of buttons below it.
 */
public final class ButtonRowPreview extends ContainerWidget {

    private static final int GAP = 4, BOTTOM = 1;

    public ButtonRowPreview(Widget preview, List<Widget> buttons){
        super(new Row());
        this.add(Objects.requireNonNull(preview));
        buttons.forEach(this::add);
        this.setArrowNavigation(ArrowNavigation.HORIZONTAL);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        // Labels change, and with them the widths
        this.relayout();
        super.render(context, mouseX, mouseY);
    }

    /**
     * The first child is the preview, the others are the buttons below it.
     */
    private static final class Row implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return 150;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 0;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            int preview = children.isEmpty() ? 0 : children.get(0).getPreferredHeight(width);
            return Math.min(PreviewWidget.DEFAULT_HEIGHT, preview + (children.size() > 1 ? Theme.BUTTON_HEIGHT + GAP : 0));
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            if(children.isEmpty())
                return;
            List<? extends Widget> buttons = children.subList(1, children.size());
            int height = buttons.isEmpty() ? 0 : Theme.BUTTON_HEIGHT + GAP;
            children.get(0).setBounds(new Rect(area.x(), area.y(), area.width(), Math.max(0, area.height() - height)));
            if(buttons.isEmpty())
                return;

            int gaps = (buttons.size() - 1) * GAP, total = gaps;
            for(Widget button : buttons)
                total += button.getPreferredWidth();
            int available = area.width() - GAP * 2;
            // Equal shares when they don't fit
            int share = total > available ? Math.max(0, (available - gaps) / buttons.size()) : 0;
            int x = area.x() + (area.width() - (share > 0 ? share * buttons.size() + gaps : total)) / 2;
            for(Widget button : buttons){
                int width = share > 0 ? share : button.getPreferredWidth();
                button.setBounds(new Rect(x, area.bottom() - Theme.BUTTON_HEIGHT - BOTTOM, width, Theme.BUTTON_HEIGHT));
                x += width + GAP;
            }
        }
    }
}

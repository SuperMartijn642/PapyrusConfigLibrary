package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.TooltipAnchor;

import java.util.List;

/**
 * The mod's icon, name and version at the top of the window. On one line when there's no sidebar.
 */
final class HeaderBar extends WidgetBase implements TooltipAnchor {

    private static final int ICON_SIZE = 20;
    private static final int ICON_GAP = 6;
    private static final int SMALL_ICON_SIZE = 12;
    private static final int LOW_HEIGHT = 18;

    private final ConfigScreenPage page;
    private final String modName;
    private final String version;
    private boolean cut;

    HeaderBar(ConfigScreenPage page, String modName){
        this.page = page;
        this.modName = modName;
        this.version = page.getSession().getPlatform().getModVersion(page.getSession().getModid());
    }

    /**
     * The width at which the name and version fit beside the icon.
     */
    int getNeededWidth(TextMetrics text){
        int name = text.width(this.modName);
        if(this.version != null)
            name = Math.max(name, text.width(this.version));
        return ICON_SIZE + ICON_GAP + name;
    }

    @Override
    public int getPreferredWidth(){
        return 110;
    }

    @Override
    public int getPreferredHeight(int width){
        return ICON_SIZE + 2;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        TextMetrics text = context.getText();
        boolean low = bounds.height() <= LOW_HEIGHT;
        int size = low ? SMALL_ICON_SIZE : ICON_SIZE;
        int iconY = bounds.y() + (low ? (bounds.height() - size) / 2 : 0);
        ModIcon.draw(context, this.page.getSession().getPlatform(), this.page.getSession().getModid(), this.modName, bounds.x(), iconY, size);
        int x = bounds.x() + size + (low ? Theme.GAP : ICON_GAP);
        int room = Math.max(0, bounds.right() - x);
        String name = text.shorten(this.modName, room);
        this.cut = text.width(this.modName) > room || !low && this.version != null && text.width(this.version) > room;
        if(this.isFocused() && this.getContext().isKeyboardFocus())
            Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
        if(low)
            context.text(name, x, bounds.y() + (bounds.height() - text.lineHeight()) / 2 + 1, Theme.TEXT, false);
        else if(this.version == null)
            context.text(name, x, bounds.y() + (size - text.lineHeight()) / 2 + 1, Theme.TEXT, false);
        else{
            context.text(name, x, bounds.y() + 2, Theme.TEXT, false);
            context.text(text.shorten(this.version, room), x, bounds.y() + 12, Theme.TEXT_MUTED, false);
        }
    }

    @Override
    public boolean isFocusable(){
        // Only with something cut, to show it in full
        return this.isVisible() && this.cut;
    }

    @Override
    public List<Message> getTooltip(){
        if(!this.cut)
            return List.of();
        return this.version == null ? List.of(Message.literal(this.modName)) : List.of(Message.literal(this.modName), Message.literal(this.version));
    }

    @Override
    public Rect getTooltipAnchor(double x, double y){
        return this.getBounds();
    }

    @Override
    public boolean isTooltipBeside(){
        // In the sidebar there is room beside it; on the line above the list there isn't
        return !this.page.isNarrow();
    }

    @Override
    public void narrate(Narration narration){
        narration.title(Message.literal(this.modName));
    }
}

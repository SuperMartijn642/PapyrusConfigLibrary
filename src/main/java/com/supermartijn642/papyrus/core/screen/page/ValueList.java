package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.root.FocusOrder;
import com.supermartijn642.papyrus.core.screen.widget.ScrollPanel;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * The rows of the config screen below each other, with a panel around each top section and the previews of sections over
 * them. The previews are the last children, so that they are drawn over the rows and get the mouse first.
 */
final class ValueList extends ContainerWidget implements FocusOrder {

    /**
     * Between the edge of a top section's panel and the rows in it.
     */
    static final int SECTION_INSET = 4;
    /**
     * Above a row that comes after a section inside the row's own section.
     */
    private static final int AFTER_SECTION_SPACE = 6;
    /**
     * How far around a row its drawing may reach.
     */
    private static final int CLIP_MARGIN = 8;
    /**
     * A mouse position no widget contains, for rows under a preview.
     */
    private static final int OUTSIDE = -100000;

    private final ToDoubleFunction<Widget> folds;
    // What each row is in, from the last time the rows were placed
    private final Map<Widget,Fold> foldOf = new IdentityHashMap<>();
    private final List<Fold> panels = new ArrayList<>();

    /**
     * The rows under a section's or group's header, which can be partly open.
     */
    private static final class Fold {

        private final Fold parent;
        private final Widget header;
        private final int depth, top;
        private final float open;
        private int bottom;

        private Fold(Fold parent, Widget header, int depth, int top, float open){
            this.parent = parent;
            this.header = header;
            this.depth = depth;
            this.top = top;
            this.open = open;
        }

        /**
         * Whether this is a top section, which has a panel around it.
         */
        private boolean hasPanel(){
            return this.parent == null && this.header instanceof ListRows.SectionHeader;
        }

        /**
         * @param y the bottom of the rows when fully open
         * @return where the next row goes
         */
        private int close(int y){
            if(y > this.top && this.hasPanel())
                y += SECTION_INSET;
            this.bottom = this.top + Math.round((y - this.top) * this.open);
            return this.bottom;
        }
    }

    /**
     * @param folds how far the rows under a header are open, from 0 to 1
     */
    ValueList(ToDoubleFunction<Widget> folds){
        super(new RowLayout());
        this.folds = folds;
        ((RowLayout)this.getLayout()).list = this;
        this.setArrowNavigation(ArrowNavigation.VERTICAL);
    }

    /**
     * Whether two rows below each other are in one card: not when a section inside their section ended between them.
     */
    static boolean sharesCard(Widget above, Widget below){
        return above instanceof CardRow first && below instanceof CardRow second
            && (above instanceof ListPreview.Space || first.getDepth() <= second.getDepth() || !(below instanceof ListRows.GroupHeader));
    }

    private static int depthOf(Widget child){
        return child instanceof ListRows.SectionHeader header ? header.getDepth() : child instanceof CardRow row ? row.getDepth() : -1;
    }

    /**
     * Goes over the rows from top to bottom.
     *
     * @param apply whether to move the rows, or only find the height
     * @return the height of all rows
     */
    private int placeRows(List<? extends Widget> children, Rect area, boolean apply){
        if(apply){
            this.foldOf.clear();
            this.panels.clear();
        }
        int y = area.y();
        Fold fold = null;
        for(Widget child : children){
            if(child instanceof ListPreview || !child.isVisible())
                continue;
            int depth = depthOf(child);
            boolean left = false;
            while(fold != null && depth <= fold.depth){
                y = fold.close(y);
                left = true;
                fold = fold.parent;
            }
            if(left && child instanceof CardRow)
                y += AFTER_SECTION_SPACE;
            Fold outer = fold;
            while(outer != null && outer.parent != null)
                outer = outer.parent;
            int inset = outer != null && outer.hasPanel() ? SECTION_INSET : 0;
            int width = Math.max(0, area.width() - 2 * inset);
            int height = child.getPreferredHeight(width);
            if(apply){
                child.setBounds(new Rect(area.x() + inset, y, width, height));
                this.foldOf.put(child, fold);
            }
            y += height;
            if(child instanceof ListRows.SectionHeader || child instanceof ListRows.GroupHeader){
                fold = new Fold(fold, child, depth, y, (float)this.folds.applyAsDouble(child));
                if(apply && fold.hasPanel())
                    this.panels.add(fold);
            }
        }
        for(; fold != null; fold = fold.parent)
            y = fold.close(y);
        return y - area.y();
    }

    /**
     * Where the row is cut off by a header above it that isn't fully open.
     */
    private int getCut(Widget child){
        int cut = Integer.MAX_VALUE;
        for(Fold fold = this.foldOf.get(child instanceof ListPreview preview ? preview.getSpace() : child); fold != null; fold = fold.parent){
            if(fold.open < 1)
                // The bottom of a top section's frame stays in view
                cut = Math.min(cut, this.panels.contains(fold) ? fold.bottom - SECTION_INSET : fold.bottom);
        }
        return cut;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.placePreviews(ScrollPanel.getViewTop());
        this.drawPanels(context);
        boolean covered = this.previewAt(mouseX, mouseY) != null;
        for(Widget child : List.copyOf(this.getChildren())){
            if(!child.isVisible())
                continue;
            int cut = this.getCut(child);
            Rect bounds = child.getBounds();
            if(bounds.y() >= cut)
                continue;
            boolean hidden = covered && !(child instanceof ListPreview) || mouseY >= cut;
            if(cut != Integer.MAX_VALUE){
                int top = bounds.y() - CLIP_MARGIN;
                context.pushClip(new Rect(bounds.x() - CLIP_MARGIN, top, bounds.width() + 2 * CLIP_MARGIN, cut - top));
            }
            child.render(context, hidden ? OUTSIDE : mouseX, hidden ? OUTSIDE : mouseY);
            if(cut != Integer.MAX_VALUE)
                context.popClip();
        }
    }

    /**
     * Draws a frame in the section's colour around each top section, so it is clear where one ends.
     */
    private void drawPanels(DrawContext context){
        for(Fold fold : this.panels){
            ListRows.SectionHeader header = (ListRows.SectionHeader)fold.header;
            Rect strip = header.strip();
            Rect panel = new Rect(strip.x(), strip.y(), strip.width(), Math.max(strip.bottom(), fold.bottom) - strip.y());
            int colour = EntryIcons.colour(header.getSection());
            header.getEntrance().push(context);
            Shapes.round(context, panel, Theme.CARD_RADIUS, Shapes.withAlpha(colour, 0.07f));
            Shapes.ring(context, panel, Theme.CARD_RADIUS, Shapes.withAlpha(colour, 0.25f));
            header.getEntrance().pop(context);
        }
    }

    private void placePreviews(int viewTop){
        ListPreview last = null;
        for(Widget child : this.getChildren()){
            if(child instanceof ListPreview)
                break;
            if(last != null && !(child instanceof CardRow)){
                last.place(viewTop, child.getBounds().y());
                last = null;
            }
            if(child instanceof ListPreview.Space space)
                last = space.getPreview();
        }
        if(last != null)
            last.place(viewTop, this.getBounds().bottom());
    }

    private ListPreview previewAt(double x, double y){
        for(Widget child : this.getChildren()){
            if(child instanceof ListPreview preview && preview.getBounds().contains(x, y) && y < this.getCut(preview))
                return preview;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        // Rows of a last section that is sliding shut reach past the end of the list
        return input.y() < this.getBounds().bottom() && super.mouseClicked(input, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        // Over a preview the list scrolls, not the editor under it
        ListPreview preview = this.previewAt(mouseX, mouseY);
        return preview != null ? preview.mouseScrolled(mouseX, mouseY, scrollX, scrollY) : super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * The keyboard goes through the previews where they are on screen, not after all rows.
     */
    @Override
    public List<? extends Widget> getFocusChildren(){
        List<Widget> order = new ArrayList<>();
        for(Widget child : this.getChildren()){
            if(child instanceof ListPreview)
                continue;
            order.add(child);
            if(child instanceof ListPreview.Space space)
                order.add(space.getPreview());
        }
        return order;
    }

    /**
     * The preview that stays above the widget's row while it scrolls, or null.
     */
    ListPreview getPreviewOver(Widget widget){
        int y = widget.getBounds().y();
        ListPreview above = null;
        for(Widget child : this.getChildren()){
            if(child instanceof ListPreview preview){
                if(isInside(preview, widget))
                    return null;
                continue;
            }
            if(child.getBounds().y() > y)
                continue;
            if(child instanceof ListPreview.Space space)
                above = space.getPreview();
            else if(!(child instanceof CardRow))
                above = null;
        }
        return above;
    }

    /**
     * How much of the top of the view a preview covers when the widget is scrolled there.
     */
    int getCovered(Widget widget){
        ListPreview above = this.getPreviewOver(widget);
        return above == null ? 0 : above.getBounds().height();
    }

    private static boolean isInside(Widget parent, Widget target){
        if(parent == target)
            return true;
        for(Widget child : parent.getChildren()){
            if(isInside(child, target))
                return true;
        }
        return false;
    }

    /**
     * A column of the rows; the previews place themselves over them.
     */
    private static final class RowLayout implements Layout {

        private final Layout column = Layouts.column(0);
        private ValueList list;

        private static List<? extends Widget> rows(List<? extends Widget> children){
            return children.stream().filter(child -> !(child instanceof ListPreview)).toList();
        }

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return this.column.getPreferredWidth(rows(children));
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return this.column.getMinimumWidth(rows(children));
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return this.list.placeRows(children, new Rect(0, 0, width, 0), false);
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            this.list.placeRows(children, area, true);
        }
    }
}

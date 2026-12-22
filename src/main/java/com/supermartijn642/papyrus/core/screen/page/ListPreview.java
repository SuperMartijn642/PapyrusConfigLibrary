package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.List;

/**
 * The preview of a section in the list, for windows without room for the details panel. It is at the top of the section's
 * card, and stays at the top of the list while the section's values scroll by under it. {@link ValueList} places it.
 */
final class ListPreview extends WidgetBase {

    private static final int INSET = 4;
    private static final int SHADOW_HEIGHT = 4, SHADOW_COLOUR = 0x60000000;

    private final PreviewHost host;
    private final List<Object> target;
    private final Space space = new Space();
    private boolean pinned;
    private int height;

    /**
     * @param section a section with a preview
     */
    ListPreview(ConfigScreenPage page, SectionNode section){
        this.host = new PreviewHost(page);
        this.target = List.of(section.getCategory());
    }

    /**
     * The row that keeps the preview's place in the list.
     */
    Space getSpace(){
        return this.space;
    }

    void setHeight(int height){
        this.height = height;
    }

    /**
     * Follows its place in the list, but not further up than the top of the view and not further down than its section.
     */
    void place(int viewTop, int sectionBottom){
        Rect place = this.space.getBounds();
        int y = Math.max(place.y(), Math.min(viewTop, sectionBottom - place.height()));
        this.pinned = y > place.y();
        this.setBounds(new Rect(place.x(), y, place.width(), place.height()));
    }

    @Override
    public int getPreferredWidth(){
        return 0;
    }

    @Override
    public int getPreferredHeight(int width){
        return this.height;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        if(bounds.width() <= 2 * INSET || bounds.height() <= 2 * INSET)
            return;
        this.host.show(this.target);
        this.host.setBounds(bounds.inset(INSET));
        this.host.animateHeight(this.host.getWantedHeight(bounds.width(), bounds.height() - 2 * INSET, bounds.height() - 2 * INSET), context.getClock(), true);
        if(this.pinned){
            Shapes.round(context, bounds.x(), bounds.y(), bounds.width(), bounds.height(), Theme.CARD_RADIUS, Theme.CARD, Shapes.BOTTOM);
            context.fillGradient(bounds.x(), bounds.bottom(), bounds.width(), SHADOW_HEIGHT, SHADOW_COLOUR, 0);
            this.host.render(context, mouseX, mouseY);
        }else{
            this.space.card.getEntrance().push(context);
            this.host.render(context, mouseX, mouseY);
            this.space.card.getEntrance().pop(context);
        }
    }

    @Override
    public List<? extends Widget> getChildren(){
        return List.of(this.host);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.host.attach(context);
    }

    @Override
    public void detach(){
        this.host.detach();
        super.detach();
    }

    @Override
    public void tick(){
        this.host.tick();
    }

    /**
     * Takes every click, as the rows under it can't be seen.
     */
    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.host.mouseClicked(input, doubleClick);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        return this.host.mouseReleased(input);
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.host.mouseDragged(input, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        return this.host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * The first row of the section's card, empty apart from the preview over it.
     */
    final class Space extends WidgetBase implements CardRow {

        private final Card card = new Card();

        ListPreview getPreview(){
            return ListPreview.this;
        }

        @Override
        public Card getCard(){
            return this.card;
        }

        @Override
        public int getDepth(){
            return Integer.MAX_VALUE;
        }

        @Override
        public int getPreferredWidth(){
            return 0;
        }

        @Override
        public int getPreferredHeight(int width){
            return ListPreview.this.height;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            this.card.getEntrance().push(context);
            this.card.draw(context, this.getBounds(), false, false);
            this.card.getEntrance().pop(context);
        }
    }
}

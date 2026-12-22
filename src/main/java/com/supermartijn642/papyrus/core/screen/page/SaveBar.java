package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.widget.Button;
import com.supermartijn642.papyrus.core.screen.widget.Icons;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.List;

/**
 * The bar floating over the bottom of the list while there are changes: how many, Discard and Save, and a globe when Save
 * also changes other worlds. It slides up when the first value changes and away when nothing is changed anymore.
 */
final class SaveBar extends ContainerWidget {

    static final int HEIGHT = 24;
    private static final int SLIDE = 40;
    private static final int SLIDE_MILLIS = 190;
    private static final int TEXT_X = 17;
    private static final int TEXT_GAP = 12;
    private static final int BUTTON_GAP = 4;
    private static final int GLOBE_SIZE = 8, GLOBE_GAP = 3;

    private final Button discardButton, saveButton;
    private final Globe globe = new Globe();
    private final AnimatedValue slide = new AnimatedValue(0, SLIDE_MILLIS, false);
    private final AnimatedValue fade = new AnimatedValue(0, SLIDE_MILLIS, true);
    private Message message = Message.literal("");
    private boolean wanted, invalid;

    SaveBar(Runnable discard, Runnable save){
        super(new BarLayout());
        ((BarLayout)this.getLayout()).bar = this;
        // While the bar slides away its buttons are out of the focus order
        this.discardButton = new Button(PageDialogs.text("unsaved.discard", "Discard"), discard){
            @Override
            public boolean isFocusable(){
                return SaveBar.this.wanted && super.isFocusable();
            }
        };
        this.saveButton = new Button(PageDialogs.text("save", "Save"), save){
            @Override
            public boolean isFocusable(){
                return SaveBar.this.wanted && super.isFocusable();
            }
        };
        this.saveButton.primary();
        this.add(this.discardButton);
        this.add(this.saveButton);
        this.add(this.globe);
        this.globe.setVisible(false);
        this.setArrowNavigation(ArrowNavigation.HORIZONTAL);
        this.setVisible(false);
    }

    /**
     * @param changed      how many values are changed
     * @param invalidCount how many values are invalid
     * @param canSave      whether Save works; if not and values are invalid, the bar says how many
     * @param forAllWorlds the changed values that are saved for all worlds although a world is open
     */
    void update(boolean wanted, int changed, int invalidCount, boolean canSave, boolean saving, List<ValueEdit<?>> forAllWorlds){
        this.wanted = wanted;
        if(!wanted){
            // Keep the last text while sliding away
            ScreenContext context = this.getContext();
            if(context != null && (this.discardButton.isFocused() || this.saveButton.isFocused()))
                context.setFocus(null);
            return;
        }
        this.invalid = !canSave && invalidCount > 0;
        if(this.invalid)
            this.message = invalidCount == 1 ? PageDialogs.text("bar.invalid_one", "1 invalid value")
                : PageDialogs.text("bar.invalid", "%s invalid values", invalidCount);
        else
            this.message = changed == 1 ? PageDialogs.text("bar.change", "1 change") : PageDialogs.text("bar.changes", "%s changes", changed);
        this.saveButton.setEnabled(canSave && !saving);
        // The Save button has the globe's text too, for the keyboard
        List<Message> worldsTooltip = forAllWorlds.isEmpty() ? List.of()
            : ExitDialog.groupLines(PageDialogs.text("save.all_worlds", "Saved for all worlds:"), forAllWorlds);
        this.globe.setTooltip(worldsTooltip);
        if(this.globe.isVisible() == forAllWorlds.isEmpty()){
            this.globe.setVisible(!forAllWorlds.isEmpty());
            // In a narrow list the bar keeps its size
            this.relayout();
        }
        this.saveButton.setTooltip(!this.invalid ? worldsTooltip : List.of(invalidCount == 1
            ? PageDialogs.text("save.invalid_one", "1 value is invalid and can't be saved")
            : PageDialogs.text("save.invalid", "%s values are invalid and can't be saved", invalidCount)));
    }

    /**
     * Moves the bar towards shown or hidden; called every frame before drawing.
     *
     * @param covered whether a prompt with the same choices is open, which the bar makes way for
     */
    void animate(AnimationClock clock, boolean covered){
        boolean shown = this.wanted && !covered;
        this.slide.set(shown ? 1 : 0, clock);
        this.fade.set(shown ? 1 : 0, clock);
        this.setVisible(this.wanted || this.fade.get(clock) > 0.01f);
    }

    boolean isWanted(){
        return this.wanted;
    }

    int barWidth(TextMetrics text){
        return TEXT_X + text.width(this.message) + TEXT_GAP + this.discardWidth() + BUTTON_GAP + this.saveWidth() + BUTTON_GAP + this.globeWidth();
    }

    private int discardWidth(){
        return Math.max(50, this.discardButton.getPreferredWidth());
    }

    private int saveWidth(){
        return Math.max(46, this.saveButton.getPreferredWidth());
    }

    private int globeWidth(){
        return this.globe.isVisible() ? GLOBE_SIZE + 2 * GLOBE_GAP : 0;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        AnimationClock clock = context.getClock();
        Rect bounds = this.getBounds();
        context.pushAlpha(this.fade.get(clock));
        context.pushTransform();
        context.translate(0, Math.round((1 - this.slide.get(clock)) * SLIDE));
        Shapes.shadow(context, bounds, 6, 6, 0.12f);
        Shapes.round(context, bounds, 6, Shapes.mix(Theme.CARD, Theme.TRACK_OFF, 0.4f));
        Shapes.round(context, bounds.x() + 8, bounds.y() + 10, 4, 4, 2, this.invalid ? Theme.TEXT_INVALID : Theme.TEXT_CHANGED);
        TextMetrics text = context.getText();
        int room = Math.max(0, this.discardButton.getBounds().x() - bounds.x() - TEXT_X - BUTTON_GAP);
        context.text(text.shorten(text.translate(this.message), room), bounds.x() + TEXT_X, bounds.y() + 8,
            this.invalid ? Theme.TEXT_INVALID : Theme.TEXT, false);
        super.render(context, mouseX, mouseY);
        context.popTransform();
        context.popAlpha();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!this.wanted)
            return false;
        // The bar takes clicks on itself, so they don't reach the rows below
        return super.mouseClicked(input, doubleClick) || this.getBounds().contains(input.x(), input.y());
    }

    private static final class BarLayout implements Layout {

        private SaveBar bar;

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return 180;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 120;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return HEIGHT;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            int y = area.y() + (area.height() - Theme.BUTTON_HEIGHT) / 2;
            int saveWidth = this.bar.saveWidth(), discardWidth = this.bar.discardWidth();
            int saveX = area.right() - BUTTON_GAP - this.bar.globeWidth() - saveWidth;
            this.bar.saveButton.setBounds(new Rect(saveX, y, saveWidth, Theme.BUTTON_HEIGHT));
            this.bar.discardButton.setBounds(new Rect(saveX - BUTTON_GAP - discardWidth, y, discardWidth, Theme.BUTTON_HEIGHT));
            this.bar.globe.setBounds(new Rect(saveX + saveWidth, y, GLOBE_SIZE + 2 * GLOBE_GAP + 1, Theme.BUTTON_HEIGHT));
        }
    }

    /**
     * Tells that some of the changes are for all worlds; the tooltip has which.
     */
    private static final class Globe extends WidgetBase {

        @Override
        public int getPreferredWidth(){
            return GLOBE_SIZE + 2 * GLOBE_GAP;
        }

        @Override
        public int getPreferredHeight(int width){
            return Theme.BUTTON_HEIGHT;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            Icons.draw(context, Theme.ICON_WORLD, bounds.x() + GLOBE_GAP + 1, bounds.y() + (bounds.height() - GLOBE_SIZE) / 2, GLOBE_SIZE, Theme.tint(Theme.GREEN));
        }
    }
}

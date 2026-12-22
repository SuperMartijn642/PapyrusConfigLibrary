package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A layer that dims the screen and shows a centered card: a title, a body widget and a row of buttons. Opened with
 * {@code ScreenContext.openLayer}; it fades and grows in with the clock. Focus starts on the default button, which is
 * drawn as the primary one; Escape runs the cancel action.
 */
public class Dialog extends WidgetBase {

    private static final int PANEL_PADDING = 10;
    private static final int GAP = 8;
    private static final int SCREEN_MARGIN = 10;
    private static final int MAXIMUM_INNER_WIDTH = 320;
    private static final int MINIMUM_INNER_WIDTH = 160;
    private static final int FADE_MILLIS = 150;
    private static final float START_SCALE = 0.88f;

    private final Message title;
    private final Widget body;
    private Widget bodyView;
    private final List<Button> buttons;
    private final int defaultButton;
    private final Runnable onCancel;
    private final List<Widget> children = new ArrayList<>();
    private final AnimatedValue fade = new AnimatedValue(0, FADE_MILLIS, true);
    private final AnimatedValue grow = new AnimatedValue(0, FADE_MILLIS, false);
    private Rect panel = Rect.EMPTY;
    private Widget captured;
    private boolean focusPlaced, closing;

    /**
     * @param defaultButton the index of the button focused first and activated by Enter outside text fields
     * @param onCancel      run on Escape and on clicks outside the panel; the dialog closes either way
     */
    public Dialog(Message title, Widget body, List<Button> buttons, int defaultButton, Runnable onCancel){
        this.title = Objects.requireNonNull(title);
        this.body = Objects.requireNonNull(body);
        // A body taller than the screen scrolls, so the buttons stay inside the panel
        this.bodyView = new ScrollPanel(body);
        this.buttons = List.copyOf(buttons);
        this.defaultButton = defaultButton;
        this.onCancel = Objects.requireNonNull(onCancel);
        this.children.add(this.bodyView);
        this.children.addAll(this.buttons);
        if(defaultButton >= 0 && defaultButton < this.buttons.size())
            this.buttons.get(defaultButton).primary();
    }

    /**
     * A dialog with a wrapped message and buttons, the common case.
     */
    public static Dialog message(Message title, Message text, List<Button> buttons, int defaultButton, Runnable onCancel){
        return new Dialog(title, new Label(text).wrap(), buttons, defaultButton, onCancel);
    }

    /**
     * For a body that scrolls by itself: on small screens it gets the height that is left, instead of scrolling as a whole.
     * Call it before opening the dialog.
     */
    public Dialog shrinkBody(){
        this.bodyView = this.body;
        this.children.set(0, this.body);
        return this;
    }

    /**
     * Closes the dialog's layer.
     */
    public void close(){
        ScreenContext context = this.getContext();
        if(context != null && !this.closing){
            this.closing = true;
            context.closeLayer(this);
        }
    }

    private void cancel(){
        this.onCancel.run();
        this.close();
    }

    @Override
    public List<? extends Widget> getChildren(){
        return this.children;
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        for(Widget child : this.children)
            child.attach(context);
        this.closing = false;
        this.focusPlaced = false;
        this.fade.set(1, context.getClock());
        this.grow.set(1, context.getClock());
        this.layout();
    }

    @Override
    public void detach(){
        for(Widget child : this.children)
            child.detach();
        this.captured = null;
        super.detach();
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        this.layout();
    }

    @Override
    public void tick(){
        for(Widget child : this.children)
            child.tick();
    }

    // layout

    private int rowWidth(){
        int width = Math.max(0, this.buttons.size() - 1) * Theme.GAP;
        for(Button button : this.buttons)
            width += button.getPreferredWidth();
        return width;
    }

    private int innerWidth(int available){
        int limit = Math.max(40, Math.min(MAXIMUM_INNER_WIDTH, available - 2 * SCREEN_MARGIN - 2 * PANEL_PADDING));
        int wanted = Math.max(MINIMUM_INNER_WIDTH, Math.max(Controls.textWidth(this, this.title), this.body.getPreferredWidth()));
        return Math.min(limit, Math.max(wanted, this.rowWidth()));
    }

    private boolean stacked(int innerWidth){
        return this.rowWidth() > innerWidth;
    }

    private int buttonsHeight(int innerWidth){
        if(this.buttons.isEmpty())
            return 0;
        int count = this.stacked(innerWidth) ? this.buttons.size() : 1;
        return count * Theme.BUTTON_HEIGHT + (count - 1) * Theme.GAP;
    }

    private int panelHeight(int innerWidth){
        int buttons = this.buttonsHeight(innerWidth);
        return PANEL_PADDING * 2 + Controls.lineHeight(this) + GAP + this.body.getPreferredHeight(innerWidth)
            + (buttons > 0 ? GAP + buttons : 0);
    }

    @Override
    public int getPreferredWidth(){
        return this.innerWidth(Integer.MAX_VALUE / 2) + 2 * PANEL_PADDING;
    }

    @Override
    public int getPreferredHeight(int width){
        return this.panelHeight(this.innerWidth(width));
    }

    private void layout(){
        Rect bounds = this.getBounds();
        if(!this.isAttached())
            return;
        int innerWidth = this.innerWidth(bounds.width());
        int buttonsHeight = this.buttonsHeight(innerWidth);
        int chrome = PANEL_PADDING * 2 + Controls.lineHeight(this) + GAP + (buttonsHeight > 0 ? GAP + buttonsHeight : 0);
        int maximumBodyHeight = Math.max(0, bounds.height() - 2 * SCREEN_MARGIN - chrome);
        int bodyHeight = Math.min(this.body.getPreferredHeight(innerWidth), maximumBodyHeight);
        int panelWidth = innerWidth + 2 * PANEL_PADDING;
        int panelHeight = chrome + bodyHeight;
        int panelX = bounds.x() + (bounds.width() - panelWidth) / 2;
        int panelY = bounds.y() + (bounds.height() - panelHeight) / 2;
        this.panel = new Rect(panelX, panelY, panelWidth, panelHeight);

        int x = panelX + PANEL_PADDING;
        int y = panelY + PANEL_PADDING + Controls.lineHeight(this) + GAP;
        this.bodyView.setBounds(new Rect(x, y, innerWidth, bodyHeight));
        y += bodyHeight + GAP;

        // Buttons keep their own width and line up at the right
        if(this.stacked(innerWidth)){
            for(Button button : this.buttons){
                int width = Math.min(innerWidth, button.getPreferredWidth());
                button.setBounds(new Rect(x + innerWidth - width, y, width, Theme.BUTTON_HEIGHT));
                y += Theme.BUTTON_HEIGHT + Theme.GAP;
            }
        }else{
            int buttonX = x + innerWidth - this.rowWidth();
            for(Button button : this.buttons){
                int width = button.getPreferredWidth();
                button.setBounds(new Rect(buttonX, y, width, Theme.BUTTON_HEIGHT));
                buttonX += width + Theme.GAP;
            }
        }
    }

    // input

    private Widget childAt(double mouseX, double mouseY){
        for(int i = this.children.size() - 1; i >= 0; i--){
            Widget child = this.children.get(i);
            if(child.isVisible() && child.getBounds().contains(mouseX, mouseY))
                return child;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        this.captured = null;
        if(!this.panel.contains(input.x(), input.y())){
            if(input.isLeft())
                this.cancel();
            return true;
        }
        Widget child = this.childAt(input.x(), input.y());
        if(child != null && child.mouseClicked(input, doubleClick))
            this.captured = child;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        return this.captured != null && this.captured.mouseDragged(input, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        Widget widget = this.captured;
        this.captured = null;
        return widget != null && widget.mouseReleased(input);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        Widget child = this.childAt(mouseX, mouseY);
        if(child != null)
            child.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(input.is(Keys.ESCAPE)){
            this.cancel();
            return true;
        }
        if((input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER)) && this.defaultButton >= 0 && this.defaultButton < this.buttons.size()){
            Button button = this.buttons.get(this.defaultButton);
            if(button.isEnabled()){
                button.press();
                return true;
            }
        }
        return false;
    }

    // drawing

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        if(!this.focusPlaced){
            this.focusPlaced = true;
            ScreenContext screen = this.getContext();
            // Something the opener focused, such as a text field in the body, keeps the focus
            if(screen != null && screen.getFocus() == null && this.defaultButton >= 0 && this.defaultButton < this.buttons.size())
                screen.setFocus(this.buttons.get(this.defaultButton));
        }
        Rect bounds = this.getBounds();
        TextMetrics metrics = context.getText();
        AnimationClock clock = context.getClock();
        context.pushAlpha(this.fade.get(clock));
        context.fill(bounds.x(), bounds.y(), bounds.width(), bounds.height(), Theme.DIM);
        Shapes.pushScale(context, this.panel, START_SCALE + (1 - START_SCALE) * this.grow.get(clock));
        Shapes.shadow(context, this.panel, Theme.WINDOW_RADIUS, 6, 0.12f);
        Shapes.round(context, this.panel, Theme.WINDOW_RADIUS, Theme.WINDOW);

        String title = metrics.shorten(metrics.translate(this.title), this.panel.width() - 2 * PANEL_PADDING);
        context.text(title, this.panel.x() + PANEL_PADDING, this.panel.y() + PANEL_PADDING, Theme.TEXT, false);
        for(Widget child : this.children){
            if(child.isVisible())
                child.render(context, mouseX, mouseY);
        }
        context.popTransform();
        context.popAlpha();
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.title);
    }
}

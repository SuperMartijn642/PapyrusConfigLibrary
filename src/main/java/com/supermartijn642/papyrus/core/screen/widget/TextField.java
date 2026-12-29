package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A one-line text field over a {@link TextModel}: mouse selection, double-click word selection, Ctrl+A, C, X and V
 * through the screen's clipboard, horizontal scrolling, a hint while empty and a red underline while invalid. Ctrl+Z and
 * Ctrl+Y are left to the screen's undo.
 */
public class TextField extends WidgetBase {

    private static final int PADDING = 4;
    /**
     * Where the text starts in a field with an icon.
     */
    private static final int ICON_TEXT_OFFSET = 17;
    private static final int ICON_SIZE = 9;
    /**
     * The width at the right of a clearable field that the clear button takes.
     */
    private static final int CLEAR_WIDTH = 14;
    private static final long BLINK_MILLIS = 530;
    /**
     * The space before a suffix, and the least space before a note.
     */
    private static final int SUFFIX_GAP = 3, NOTE_GAP = 10;

    private final Message hint;
    private Message name;
    private final TextModel model = new TextModel();
    private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue iconAccent = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue line = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    private final AnimatedValue clearHover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private Consumer<String> responder = text -> {
    };
    private Consumer<Boolean> focusListener = focused -> {
    };
    private Runnable submitListener;
    private Annotation annotation;
    private ResourceLocation icon;
    private boolean invalid, editable = true, dragging, clearable, drawn;
    private int scrollOffset;
    private long blinkStart;

    /**
     * What belongs to a text without being part of it, such as the unit of a number.
     */
    public interface Annotation {

        /**
         * A grayer text right after the typed one, or an empty string.
         */
        String suffix(String text);

        /**
         * A grayer text at the end of the field while it has focus, or an empty string.
         */
        String note(String text);

        /**
         * The text as the narrator reads it.
         */
        Message narrated(String text);
    }

    public TextField(Message hint){
        this.hint = Objects.requireNonNull(hint);
    }

    public TextField annotation(Annotation annotation){
        this.annotation = annotation;
        return this;
    }

    private String suffix(String text){
        return this.annotation == null || text.isEmpty() ? "" : this.annotation.suffix(text);
    }

    public TextModel getModel(){
        return this.model;
    }

    /**
     * What the field holds, for fields that don't have a label of their own: shown as tooltip and narrated with the text.
     */
    public TextField name(Message name){
        this.name = Objects.requireNonNull(name);
        this.setTooltip(name);
        return this;
    }

    public String getText(){
        return this.model.getText();
    }

    /**
     * Sets the text without calling the responder.
     */
    public void setText(String text){
        this.model.setText(text);
        this.scrollOffset = 0;
        this.restartBlink();
    }

    /**
     * Called with the text after every change the player makes.
     */
    public TextField responder(Consumer<String> responder){
        this.responder = Objects.requireNonNull(responder);
        return this;
    }

    public TextField filter(Predicate<String> filter){
        this.model.setFilter(filter);
        return this;
    }

    public TextField maxLength(int maxLength){
        this.model.setMaxLength(maxLength);
        return this;
    }

    /**
     * Shows a small icon at the left, which turns the accent colour while the field has focus.
     */
    public TextField icon(ResourceLocation icon){
        this.icon = icon;
        return this;
    }

    /**
     * Adds a button at the right that empties the field.
     */
    public TextField clearable(){
        this.clearable = true;
        return this;
    }

    /**
     * Called when the field gains (true) or loses (false) focus, for undo groups.
     */
    public TextField focusListener(Consumer<Boolean> listener){
        this.focusListener = Objects.requireNonNull(listener);
        return this;
    }

    /**
     * Called when Enter is pressed in the field. Without one, Enter is left to the parents.
     */
    public TextField submitListener(Runnable listener){
        this.submitListener = listener;
        return this;
    }

    public void setInvalid(boolean invalid){
        this.invalid = invalid;
    }

    public boolean isInvalid(){
        return this.invalid;
    }

    public void setEditable(boolean editable){
        this.editable = editable;
    }

    public boolean isEditable(){
        return this.editable;
    }

    @Override
    public void setFocused(boolean focused){
        boolean changed = focused != this.isFocused();
        super.setFocused(focused);
        if(changed){
            this.restartBlink();
            if(!focused)
                this.dragging = false;
            this.focusListener.accept(focused);
        }
    }

    @Override
    public void detach(){
        if(this.isFocused())
            this.setFocused(false);
        super.detach();
    }

    @Override
    public int getPreferredWidth(){
        return 150;
    }

    @Override
    public int getMinimumWidth(){
        return 40;
    }

    @Override
    public int getPreferredHeight(int width){
        return Theme.BUTTON_HEIGHT;
    }

    @Override
    public boolean isFocusable(){
        return this.isVisible() && this.isEnabled();
    }

    private void restartBlink(){
        this.blinkStart = Controls.millis(this);
    }

    private void changed(){
        this.restartBlink();
        this.responder.accept(this.model.getText());
    }

    private boolean showsClearButton(){
        return this.clearable && this.editable && this.isEnabled() && !this.model.getText().isEmpty();
    }

    private boolean isOverClearButton(double mouseX, double mouseY){
        return this.showsClearButton() && this.isHovered(mouseX, mouseY) && mouseX >= this.getBounds().right() - CLEAR_WIDTH;
    }

    private int textLeft(){
        return this.getBounds().x() + (this.icon == null ? PADDING : ICON_TEXT_OFFSET);
    }

    // input

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
            return false;
        if(!this.isEnabled())
            return true;
        boolean gainsFocus = !this.isFocused();
        Controls.requestFocus(this);
        if(this.isOverClearButton(input.x(), input.y())){
            Controls.playClick(this);
            this.model.selectAll();
            if(this.model.delete(0, false))
                this.changed();
            return true;
        }
        // A number with a unit is most often replaced as a whole
        if(gainsFocus && !doubleClick && !input.hasShift() && !this.suffix(this.model.getText()).isEmpty()){
            this.model.selectAll();
            this.restartBlink();
            return true;
        }
        this.dragging = true;
        int index = this.indexAt(input.x());
        if(doubleClick)
            this.model.selectWord(index);
        else
            this.model.moveCursor(index, input.hasShift());
        this.restartBlink();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        if(!this.dragging)
            return false;
        this.model.moveCursor(this.indexAt(input.x()), true);
        this.restartBlink();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        boolean was = this.dragging;
        this.dragging = false;
        return was;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isFocused() || !this.isEnabled())
            return false;
        boolean control = input.hasControl(), shift = input.hasShift();
        if(control && !shift){
            if(input.is(Keys.A)){
                this.model.selectAll();
                this.restartBlink();
                return true;
            }
            if(input.is(Keys.C)){
                this.copy();
                return true;
            }
            if(input.is(Keys.X)){
                this.copy();
                if(this.editable && this.model.delete(0, false))
                    this.changed();
                return true;
            }
            if(input.is(Keys.V)){
                if(this.editable)
                    this.paste();
                return true;
            }
        }
        if(input.is(Keys.LEFT) || input.is(Keys.RIGHT)){
            int direction = input.is(Keys.LEFT) ? -1 : 1;
            if(control)
                this.model.moveByWords(direction, shift);
            else
                this.model.moveByChars(direction, shift);
            this.restartBlink();
            return true;
        }
        // Home and End, also with Ctrl, move the cursor like in any text field, so the page's Ctrl+Home and Ctrl+End don't fire here
        if(input.is(Keys.HOME)){
            this.model.moveCursor(0, shift);
            this.restartBlink();
            return true;
        }
        if(input.is(Keys.END)){
            this.model.moveCursor(this.model.getText().length(), shift);
            this.restartBlink();
            return true;
        }
        if(input.is(Keys.BACKSPACE) || input.is(Keys.DELETE)){
            if(!this.editable)
                return false;
            if(this.model.delete(input.is(Keys.BACKSPACE) ? -1 : 1, control))
                this.changed();
            return true;
        }
        if((input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER)) && this.submitListener != null){
            this.submitListener.run();
            return true;
        }
        return false;
    }

    @Override
    public boolean takesText(){
        return this.isEnabled() && this.editable;
    }

    @Override
    public boolean charTyped(CharInput input){
        // No check for Control: AltGr counts as Ctrl and Alt on Windows, and a Ctrl shortcut never produces a character
        if(!this.isFocused() || !this.isEnabled() || !this.editable)
            return false;
        if(this.model.insert(input.text()))
            this.changed();
        return true;
    }

    private void copy(){
        ScreenContext context = this.getContext();
        if(context != null && this.model.hasSelection())
            context.setClipboard(this.model.getSelectedText());
    }

    private void paste(){
        ScreenContext context = this.getContext();
        if(context == null)
            return;
        String clipboard = context.getClipboard();
        if(clipboard != null && this.model.insert(clipboard))
            this.changed();
    }

    /**
     * The char index of the text boundary nearest to the mouse.
     */
    private int indexAt(double mouseX){
        ScreenContext context = this.getContext();
        if(context == null)
            return 0;
        TextMetrics metrics = context.getText();
        String text = this.model.getText();
        double relative = mouseX - this.textLeft() + this.scrollOffset;
        if(relative <= 0)
            return 0;
        int low = 0, high = text.length();
        while(low < high){
            int middle = (low + high) / 2;
            if(metrics.width(text.substring(0, middle)) < relative)
                low = middle + 1;
            else
                high = middle;
        }
        // low is the first boundary at or beyond the mouse; the one before it may be nearer
        if(low > 0){
            double beyond = metrics.width(text.substring(0, low));
            double before = metrics.width(text.substring(0, low - 1));
            if(relative - before < beyond - relative)
                low--;
        }
        return low;
    }

    // drawing

    /**
     * Draws the two pixel line inside the bottom of a well that shows which text field has focus, growing from the middle.
     *
     * @param progress how far it has grown, 0 to 1
     */
    public static void underline(DrawContext context, Rect well, float progress, int colour){
        int width = Math.round(well.width() * progress);
        if(width <= 0)
            return;
        int start = well.x() + (well.width() - width) / 2, end = start + width;
        // Follows the rounded corners of the well, so the line doesn't stick out of them
        for(int row = 0; row < 2; row++){
            int inset = row == 0 ? Theme.RADIUS : Theme.RADIUS / 2;
            int from = Math.max(start, well.x() + inset), to = Math.min(end, well.right() - inset);
            if(to > from)
                context.fill(from, well.bottom() - 1 - row, to - from, 1, colour);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        TextMetrics metrics = context.getText();
        AnimationClock clock = context.getClock();
        boolean enabled = this.isEnabled();
        boolean focused = this.isFocused();

        float hovered = enabled && this.isHovered(mouseX, mouseY) ? 1 : 0;
        float underlined = focused || this.invalid ? 1 : 0;
        if(!this.drawn){
            this.drawn = true;
            this.hover.jump(hovered);
            this.iconAccent.jump(focused ? 1 : 0);
            this.line.jump(underlined);
        }
        this.hover.set(hovered, clock);
        this.iconAccent.set(focused ? 1 : 0, clock);
        this.line.set(underlined, clock);

        // Stays dark, so it keeps standing out from a hovered row
        Shapes.round(context, bounds, Theme.RADIUS, Theme.WELL);
        if(this.hover.get(clock) > 0)
            Shapes.ring(context, bounds, Theme.RADIUS, Shapes.withAlpha(Theme.WELL_HOVER, this.hover.get(clock)));
        underline(context, bounds, this.line.get(clock), this.invalid ? Theme.TEXT_INVALID : Theme.ACCENT);
        Controls.focusOutline(context, this, bounds);

        if(this.icon != null){
            int colour = Shapes.mix(Theme.TEXT_MUTED, Theme.ACCENT, this.iconAccent.get(clock));
            Icons.draw(context, this.icon, bounds.x() + PADDING, bounds.y() + (bounds.height() - ICON_SIZE) / 2, ICON_SIZE, colour);
        }
        if(this.showsClearButton()){
            this.clearHover.set(this.isOverClearButton(mouseX, mouseY) ? 1 : 0, clock);
            int colour = Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, this.clearHover.get(clock));
            Icons.draw(context, Theme.ICON_CLOSE, bounds.right() - CLEAR_WIDTH + 1, bounds.y() + (bounds.height() - ICON_SIZE) / 2,
                ICON_SIZE, colour);
        }

        int left = this.textLeft();
        int right = bounds.right() - (this.clearable ? CLEAR_WIDTH + 1 : PADDING);
        Rect inner = new Rect(left, bounds.y() + 1, Math.max(0, right - left), Math.max(0, bounds.height() - 2));
        String text = this.model.getText();
        int textY = Controls.centerTextY(context, bounds.y(), bounds.height());
        int cursorX = metrics.width(text.substring(0, this.model.getCursor()));
        String suffix = this.suffix(text);
        int textWidth = metrics.width(text), annotatedWidth = textWidth + (suffix.isEmpty() ? 0 : SUFFIX_GAP + metrics.width(suffix));
        // Without focus the start of the text says more than the place the cursor was left
        this.scrollOffset = focused ? this.fitScroll(annotatedWidth, cursorX, inner.width()) : 0;

        context.pushClip(inner);
        int originX = inner.x() - this.scrollOffset;
        if(this.model.hasSelection()){
            int from = originX + metrics.width(text.substring(0, this.model.getSelectionStart()));
            int to = originX + metrics.width(text.substring(0, this.model.getSelectionEnd()));
            context.fill(from, textY - 1, Math.max(1, to - from), metrics.lineHeight(), Theme.SELECTION);
        }
        if(text.isEmpty())
            context.text(metrics.shorten(metrics.translate(this.hint), inner.width()), inner.x(), textY, Theme.TEXT_MUTED, false);
        else
            context.text(text, originX, textY, this.invalid ? Theme.TEXT_INVALID : Theme.TEXT, false);
        if(!suffix.isEmpty())
            context.text(suffix, originX + textWidth + SUFFIX_GAP, textY, Theme.TEXT_MUTED, false);
        if(focused && this.annotation != null && !this.invalid && !text.isEmpty()){
            String note = this.annotation.note(text);
            int noteWidth = note.isEmpty() ? 0 : metrics.width(note);
            // Only where it doesn't come near the text
            if(noteWidth > 0 && annotatedWidth + NOTE_GAP + noteWidth <= inner.width())
                context.text(note, inner.right() - noteWidth, textY, Theme.TEXT_DISABLED, false);
        }
        if(focused && enabled && ((clock.getMillis() - this.blinkStart) / BLINK_MILLIS) % 2 == 0)
            context.fill(originX + cursorX, textY - 1, 1, metrics.lineHeight(), Theme.TEXT);
        context.popClip();
    }

    /**
     * The horizontal scroll that keeps the cursor inside the view and doesn't leave empty space after the text.
     */
    private int fitScroll(int textWidth, int cursorX, int viewWidth){
        int offset = this.scrollOffset;
        if(cursorX - offset < 0)
            offset = cursorX;
        else if(cursorX - offset > viewWidth - 1)
            offset = cursorX - viewWidth + 1;
        return Math.max(0, Math.min(offset, Math.max(0, textWidth - viewWidth + 1)));
    }

    @Override
    public void narrate(Narration narration){
        String text = this.model.getText();
        Message title = text.isEmpty() ? this.hint : this.annotation != null ? this.annotation.narrated(text) : Message.literal(text);
        if(this.name != null)
            title = text.isEmpty() ? this.name : WidgetText.value(this.name, title);
        if(this.invalid)
            title = WidgetText.invalid(title);
        narration.title(this.isEnabled() ? title : WidgetText.disabled(title));
        if(this.editable)
            narration.usage(WidgetText.USAGE_TEXT);
    }
}

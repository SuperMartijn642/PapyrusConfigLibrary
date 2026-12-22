package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import com.supermartijn642.papyrus.core.screen.widget.Theme;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * A text box of several lines over a {@link LineBuffer}: Enter starts a new line, the mouse selects, Ctrl+A, C, X and V
 * use the screen's clipboard, and the wheel scrolls. Ctrl+Z and Ctrl+Y are left to the screen's undo.
 */
public class MultiLineField extends WidgetBase {

    private static final int VISIBLE_LINES = 5;
    private static final int PADDING = 4;

    private final LineBuffer buffer = new LineBuffer();
    private final Message hint;
    private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
    private final AnimatedValue line = new AnimatedValue(0, Theme.SLIDE_MILLIS, false);
    private boolean drawn;
    private int maxLength = Integer.MAX_VALUE;
    private boolean invalid;
    private boolean editable = true;
    private boolean dragging;
    private int scrollLine;
    private Consumer<String> responder = text -> {
    };
    private Consumer<Boolean> focusListener = focused -> {
    };

    public MultiLineField(Message hint){
        this.hint = hint;
    }

    public String getText(){
        return this.buffer.getText();
    }

    /**
     * Sets the text without calling the responder.
     */
    public void setText(String text){
        this.buffer.setText(text);
        this.scrollLine = 0;
        this.keepCursorVisible();
    }

    public MultiLineField responder(Consumer<String> responder){
        this.responder = responder;
        return this;
    }

    public MultiLineField focusListener(Consumer<Boolean> listener){
        this.focusListener = listener;
        return this;
    }

    public MultiLineField maxLength(int maxLength){
        this.maxLength = maxLength;
        return this;
    }

    public void setInvalid(boolean invalid){
        this.invalid = invalid;
    }

    public void setEditable(boolean editable){
        this.editable = editable;
    }

    @Override
    public boolean isFocusable(){
        return this.isEnabled();
    }

    @Override
    public void setFocused(boolean focused){
        boolean changed = focused != this.isFocused();
        super.setFocused(focused);
        if(changed){
            if(!focused)
                this.dragging = false;
            this.focusListener.accept(focused);
        }
    }

    @Override
    public int getPreferredWidth(){
        return 200;
    }

    @Override
    public int getMinimumWidth(){
        return 80;
    }

    @Override
    public int getPreferredHeight(int width){
        return VISIBLE_LINES * this.lineHeight() + 2 * PADDING;
    }

    private int lineHeight(){
        return this.isAttached() ? this.getContext().getText().lineHeight() : 9;
    }

    private int visibleLines(){
        return Math.max(1, (this.getBounds().height() - 2 * PADDING) / this.lineHeight());
    }

    private int textWidth(String text){
        return this.isAttached() ? this.getContext().getText().width(text) : text.length() * 6;
    }

    // Input

    private void changed(){
        this.keepCursorVisible();
        this.responder.accept(this.buffer.getText());
    }

    private void keepCursorVisible(){
        int line = this.buffer.lineOf(this.buffer.getCursor());
        int visible = this.visibleLines();
        if(line < this.scrollLine)
            this.scrollLine = line;
        else if(line >= this.scrollLine + visible)
            this.scrollLine = line - visible + 1;
        this.clampScroll();
    }

    private void clampScroll(){
        this.scrollLine = Math.max(0, Math.min(this.buffer.getLineCount() - this.visibleLines(), this.scrollLine));
        this.scrollLine = Math.max(0, this.scrollLine);
    }

    private int positionAt(double mouseX, double mouseY){
        Rect bounds = this.getBounds();
        int line = this.scrollLine + (int)Math.floor((mouseY - bounds.y() - PADDING) / this.lineHeight());
        line = Math.max(0, Math.min(this.buffer.getLineCount() - 1, line));
        String text = this.buffer.getLines().get(line);
        double relative = mouseX - bounds.x() - PADDING;
        int column = 0;
        while(column < text.length() && this.textWidth(text.substring(0, column + 1)) - this.charWidth(text, column) / 2.0 <= relative)
            column++;
        return this.buffer.positionAt(line, column);
    }

    private int charWidth(String text, int column){
        return this.textWidth(text.substring(0, column + 1)) - this.textWidth(text.substring(0, column));
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!this.isEnabled() || !this.isHovered(input.x(), input.y()) || !input.isLeft())
            return false;
        if(this.isAttached())
            this.getContext().setFocus(this);
        int position = this.positionAt(input.x(), input.y());
        if(doubleClick)
            this.selectWordAt(position);
        else
            this.buffer.moveCursor(position, input.hasShift());
        this.dragging = true;
        return true;
    }

    private void selectWordAt(int position){
        String text = this.buffer.getText();
        int start = position;
        int end = position;
        while(start > 0 && Character.isLetterOrDigit(text.charAt(start - 1)))
            start--;
        while(end < text.length() && Character.isLetterOrDigit(text.charAt(end)))
            end++;
        this.buffer.moveCursor(start, false);
        this.buffer.moveCursor(end, true);
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        if(!this.dragging)
            return false;
        this.buffer.moveCursor(this.positionAt(input.x(), input.y()), true);
        this.keepCursorVisible();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        boolean was = this.dragging;
        this.dragging = false;
        return was;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        if(!this.isHovered(mouseX, mouseY) || this.buffer.getLineCount() <= this.visibleLines())
            return false;
        this.scrollLine -= (int)Math.signum(scrollY) * 2;
        this.clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!this.isEnabled())
            return false;
        boolean control = input.hasControl();
        boolean shift = input.hasShift();
        if(control)
            return this.controlKey(input);
        if(input.is(Keys.ENTER) || input.is(Keys.KEYPAD_ENTER))
            return this.edit(() -> this.buffer.insert("\n", this.maxLength));
        if(input.is(Keys.BACKSPACE))
            return this.edit(() -> this.buffer.delete(-1));
        if(input.is(Keys.DELETE))
            return this.edit(() -> this.buffer.delete(1));
        if(input.is(Keys.LEFT))
            return this.move(() -> this.buffer.moveByChars(-1, shift));
        if(input.is(Keys.RIGHT))
            return this.move(() -> this.buffer.moveByChars(1, shift));
        if(input.is(Keys.UP))
            return this.move(() -> this.buffer.moveByLines(-1, shift));
        if(input.is(Keys.DOWN))
            return this.move(() -> this.buffer.moveByLines(1, shift));
        if(input.is(Keys.PAGE_UP))
            return this.move(() -> this.buffer.moveByLines(-this.visibleLines(), shift));
        if(input.is(Keys.PAGE_DOWN))
            return this.move(() -> this.buffer.moveByLines(this.visibleLines(), shift));
        if(input.is(Keys.HOME))
            return this.move(() -> this.buffer.moveToLineStart(shift));
        if(input.is(Keys.END))
            return this.move(() -> this.buffer.moveToLineEnd(shift));
        return false;
    }

    private boolean controlKey(KeyInput input){
        boolean shift = input.hasShift();
        if(input.is(Keys.A))
            return this.move(this.buffer::selectAll);
        if(input.is(Keys.C)){
            this.copy();
            return true;
        }
        if(input.is(Keys.X)){
            this.copy();
            return this.edit(() -> this.buffer.delete(0));
        }
        if(input.is(Keys.V) && this.isAttached())
            return this.edit(() -> this.buffer.insert(this.getContext().getClipboard(), this.maxLength));
        if(input.is(Keys.HOME))
            return this.move(() -> this.buffer.moveCursor(0, shift));
        if(input.is(Keys.END))
            return this.move(() -> this.buffer.moveCursor(this.buffer.getText().length(), shift));
        // Undo, redo and everything else belong to the screen
        return false;
    }

    private void copy(){
        if(this.buffer.hasSelection() && this.isAttached())
            this.getContext().setClipboard(this.buffer.getSelectedText());
    }

    private boolean move(Runnable move){
        move.run();
        this.keepCursorVisible();
        return true;
    }

    private boolean edit(BooleanSupplier edit){
        if(!this.editable)
            return true;
        if(edit.getAsBoolean())
            this.changed();
        return true;
    }

    @Override
    public boolean takesText(){
        return this.isEnabled() && this.editable;
    }

    @Override
    public boolean charTyped(CharInput input){
        // No check for Control: AltGr counts as Ctrl and Alt on Windows, and a Ctrl shortcut never produces a character
        if(!this.isEnabled() || !this.isFocused())
            return false;
        String text = input.text();
        if(text.isEmpty() || Character.isISOControl(text.codePointAt(0)))
            return false;
        return this.edit(() -> this.buffer.insert(text, this.maxLength));
    }

    // Drawing

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        AnimationClock clock = context.getClock();
        float hovered = this.isEnabled() && this.isHovered(mouseX, mouseY) ? 1 : 0;
        float underlined = this.isFocused() || this.invalid ? 1 : 0;
        if(!this.drawn){
            this.drawn = true;
            this.hover.jump(hovered);
            this.line.jump(underlined);
        }
        this.hover.set(hovered, clock);
        this.line.set(underlined, clock);
        // Stays dark, so it keeps standing out from a hovered row
        Shapes.round(context, bounds, Theme.RADIUS, Theme.WELL);
        if(this.hover.get(clock) > 0)
            Shapes.ring(context, bounds, Theme.RADIUS, Shapes.withAlpha(Theme.WELL_HOVER, this.hover.get(clock)));
        TextField.underline(context, bounds, this.line.get(clock), this.invalid ? Theme.TEXT_INVALID : Theme.ACCENT);
        if(this.isFocused() && this.isAttached() && this.getContext().isKeyboardFocus())
            Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);

        // Leaves the underline free
        context.pushClip(new Rect(bounds.x() + 1, bounds.y() + 1, Math.max(0, bounds.width() - 2), Math.max(0, bounds.height() - 3)));
        int lineHeight = this.lineHeight();
        if(this.buffer.getText().isEmpty() && !this.isFocused()){
            String hint = context.getText().shorten(context.getText().translate(this.hint), Math.max(0, bounds.width() - 2 * PADDING));
            context.text(hint, bounds.x() + PADDING, bounds.y() + PADDING, Theme.TEXT_MUTED, false);
        }else
            this.renderLines(context, bounds, lineHeight);
        context.popClip();
    }

    private void renderLines(DrawContext context, Rect bounds, int lineHeight){
        List<String> lines = this.buffer.getLines();
        int colour = this.invalid ? Theme.TEXT_INVALID : Theme.TEXT;
        int selectionStart = Math.min(this.buffer.getCursor(), this.buffer.getAnchor());
        int selectionEnd = Math.max(this.buffer.getCursor(), this.buffer.getAnchor());
        int cursorLine = this.buffer.lineOf(this.buffer.getCursor());
        boolean blink = this.isFocused() && this.isAttached() && (this.getContext().getClock().getMillis() / 500) % 2 == 0;
        for(int row = 0; row < this.visibleLines() + 1; row++){
            int line = this.scrollLine + row;
            if(line >= lines.size())
                break;
            String text = lines.get(line);
            int x = bounds.x() + PADDING;
            int y = bounds.y() + PADDING + row * lineHeight;
            int start = this.buffer.lineStart(line);
            if(selectionStart < selectionEnd && selectionEnd > start && selectionStart <= start + text.length()){
                int from = Math.max(selectionStart, start) - start;
                int to = Math.min(selectionEnd, start + text.length()) - start;
                int left = this.textWidth(text.substring(0, Math.min(from, text.length())));
                int right = this.textWidth(text.substring(0, Math.min(to, text.length())));
                // A selection that runs past the line's end shows a little extra for the line break
                if(selectionEnd > start + text.length())
                    right += 3;
                context.fill(x + left, y - 1, Math.max(1, right - left), lineHeight, Theme.SELECTION);
            }
            context.text(text, x, y, colour, false);
            if(blink && line == cursorLine){
                int column = this.buffer.getCursor() - start;
                int cursorX = x + this.textWidth(text.substring(0, Math.min(column, text.length())));
                context.fill(cursorX, y - 1, 1, lineHeight, Theme.TEXT);
            }
        }
    }
}

package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.api.screen.Widget;

import java.util.ArrayList;
import java.util.List;

/**
 * A screen context for widget tests: six pixels per character, a clock the test moves, a clipboard, focus that follows
 * {@link #setFocus(Widget)} and counters for what the widgets ask of the screen.
 */
final class FakeScreenContext implements ScreenContext {

    long millis;
    AnimationMode mode = AnimationMode.OFF;
    String clipboard = "";
    Widget focus;
    int clicks;
    final List<Widget> narrated = new ArrayList<>();

    private final AnimationClock clock = new AnimationClock() {
        @Override
        public long getTicks(){
            return FakeScreenContext.this.millis / 50;
        }

        @Override
        public float getPartialTick(){
            return 0;
        }

        @Override
        public long getMillis(){
            return FakeScreenContext.this.millis;
        }

        @Override
        public AnimationMode getMode(){
            return FakeScreenContext.this.mode;
        }
    };

    private final TextMetrics text = new TextMetrics() {
        @Override
        public int width(String text){
            return text.length() * 6;
        }

        @Override
        public int width(Message message){
            return this.width(message.getText());
        }

        @Override
        public int lineHeight(){
            return 9;
        }

        @Override
        public String translate(Message message){
            return message.getText();
        }

        @Override
        public List<String> wrap(String text, int width){
            return List.of(text);
        }

        @Override
        public String shorten(String text, int width){
            return this.width(text) <= width ? text : text.substring(0, Math.max(0, width / 6 - 1)) + "...";
        }
    };

    @Override
    public AnimationClock getClock(){
        return this.clock;
    }

    @Override
    public TextMetrics getText(){
        return this.text;
    }

    @Override
    public Rect getScreenBounds(){
        return new Rect(0, 0, 400, 300);
    }

    @Override
    public Rect getBoundsOnScreen(Widget widget){
        return widget.getBounds();
    }

    @Override
    public String getClipboard(){
        return this.clipboard;
    }

    @Override
    public void setClipboard(String text){
        this.clipboard = text;
    }

    @Override
    public void openLayer(Widget layer){
    }

    @Override
    public void closeLayer(Widget layer){
    }

    @Override
    public void setFocus(Widget widget){
        if(this.focus != null)
            this.focus.setFocused(false);
        this.focus = widget;
        if(widget != null)
            widget.setFocused(true);
    }

    @Override
    public Widget getFocus(){
        return this.focus;
    }

    @Override
    public boolean isKeyboardFocus(){
        return false;
    }

    @Override
    public void playClickSound(){
        this.clicks++;
    }

    @Override
    public void narrate(Widget widget){
        this.narrated.add(widget);
    }
}

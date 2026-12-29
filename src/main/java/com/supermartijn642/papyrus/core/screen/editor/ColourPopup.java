package com.supermartijn642.papyrus.core.screen.editor;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ScreenContext;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.WidgetBase;
import com.supermartijn642.papyrus.api.screen.editor.EditorContext;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.widget.Shapes;
import com.supermartijn642.papyrus.core.screen.widget.Slider;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The layer a colour chip opens: a small panel next to the chip with swatches, a hue bar, a slider per channel and a hex
 * field. Clicks outside it and Escape close it.
 */
final class ColourPopup extends ContainerWidget {

    private static final int WIDTH = 140;
    private static final int PADDING = 8;
    private static final int GAP = 4;
    private static final int SLIDER_GAP = 2;
    private static final int ANCHOR_GAP = 2;
    private static final int SCREEN_MARGIN = 4;
    private static final int OPEN_MILLIS = 110;
    private static final float START_SCALE = 0.9f;

    private final EditorContext<Integer> editContext;
    private final boolean alpha;
    private final Widget anchor;
    private final Runnable close;
    private final Palette palette;
    /**
     * The game's text colours, or null where the game isn't there to ask.
     */
    private final Palette textColours;
    private final HueBar hueBar;
    private final List<Slider> sliders = new ArrayList<>();
    private final int[] shifts;
    private final TextEditor<Integer> hex;
    private final AnimatedValue grow = new AnimatedValue(0, OPEN_MILLIS, false);
    private final AnimatedValue fade = new AnimatedValue(0, OPEN_MILLIS, true);
    private Rect anchorBounds = Rect.EMPTY;
    private Rect panel = Rect.EMPTY;
    private boolean below = true, focusPlaced;

    /**
     * @param pick    stores a colour picked with the swatches, the hue bar or a slider
     * @param typed   called after a colour was typed in the hex field, which stored it itself
     * @param close   closes this popup
     */
    ColourPopup(EditorContext<Integer> editContext, boolean alpha, Widget anchor, IntConsumer pick, IntConsumer typed, Runnable close){
        super(Layouts.stack());
        this.editContext = editContext;
        this.alpha = alpha;
        this.anchor = anchor;
        this.close = close;
        IntConsumer pickColour = rgb -> pick.accept(this.colour() & 0xFF000000 | rgb);
        this.palette = this.add(Palette.swatches(this::colour, pickColour));
        ScreenPlatform platform = PapyrusScreens.getPlatform();
        List<ScreenPlatform.TextColour> colours = platform == null ? List.of() : platform.getTextColours();
        this.textColours = colours.isEmpty() ? null : this.add(Palette.textColours(this::colour, pickColour, colours));
        this.hueBar = this.add(new HueBar(this::colour, pickColour));
        this.shifts = alpha ? new int[]{24, 16, 8, 0} : new int[]{16, 8, 0};
        for(int shift : this.shifts)
            this.sliders.add(this.add(this.channel(shift, pick)));
        this.hex = this.add(new TextEditor<>(editContext).showProblemsAsTooltip());
        this.hex.follow(typed::accept);
        this.hex.field().submitListener(close);
    }

    private int colour(){
        int colour = this.editContext.getValue();
        return this.alpha ? colour : colour | 0xFF000000;
    }

    private Slider channel(int shift, IntConsumer pick){
        String key = shift == 24 ? "alpha" : shift == 16 ? "red" : shift == 8 ? "green" : "blue";
        String fallback = shift == 24 ? "Alpha" : shift == 16 ? "Red" : shift == 8 ? "Green" : "Blue";
        return new Slider(0, 255, 1, (this.colour() >>> shift) & 0xFF,
            value -> pick.accept(this.colour() & ~(0xFF << shift) | (int)Math.round(value) << shift),
            value -> Message.translatable("papyrus.editor.colour." + key, fallback + ": %s", (int)Math.round(value)));
    }

    /**
     * Shows a colour that changed, in the sliders and the hex field.
     */
    void showValue(int colour){
        for(int i = 0; i < this.shifts.length; i++)
            this.sliders.get(i).setValue((colour >>> this.shifts[i]) & 0xFF);
        this.hex.showValue(colour);
    }

    /**
     * Where the chip is on the screen, also in a list that is scrolled.
     */
    private Rect findAnchor(){
        ScreenContext context = this.getContext();
        return context == null ? this.anchor.getBounds() : context.getBoundsOnScreen(this.anchor);
    }

    @Override
    public void relayout(){
        Rect screen = this.getBounds();
        // Also runs while the children are added, before there is anything to place
        if(this.hex == null || screen.width() <= 0)
            return;
        int sliderCount = this.sliders.size();
        int textColoursHeight = this.textColours == null ? 0 : this.textColours.getPreferredHeight(WIDTH - 2 * PADDING) + GAP;
        int height = PADDING * 2 + this.palette.getPreferredHeight(WIDTH - 2 * PADDING) + GAP + textColoursHeight + HueBar.HEIGHT + GAP
            + sliderCount * Theme.BUTTON_HEIGHT + (sliderCount - 1) * SLIDER_GAP + GAP + Theme.BUTTON_HEIGHT;
        this.anchorBounds = this.findAnchor();
        int x = Math.max(screen.x() + SCREEN_MARGIN, Math.min(screen.right() - WIDTH - SCREEN_MARGIN, this.anchorBounds.right() - WIDTH));
        // Below the chip, else above it, else as low as the screen allows
        int y = this.anchorBounds.bottom() + ANCHOR_GAP;
        this.below = true;
        if(y + height > screen.bottom() - SCREEN_MARGIN){
            int above = this.anchorBounds.y() - ANCHOR_GAP - height;
            if(above >= screen.y() + SCREEN_MARGIN){
                y = above;
                this.below = false;
            }else
                y = Math.max(screen.y() + SCREEN_MARGIN, screen.bottom() - SCREEN_MARGIN - height);
        }
        this.panel = new Rect(x, y, WIDTH, height);

        int left = x + PADDING, width = WIDTH - 2 * PADDING;
        int top = y + PADDING;
        for(Palette group : new Palette[]{this.palette, this.textColours}){
            if(group == null)
                continue;
            int groupHeight = group.getPreferredHeight(width);
            group.setBounds(new Rect(left, top, width, groupHeight));
            top += groupHeight + GAP;
        }
        this.hueBar.setBounds(new Rect(left, top, width, HueBar.HEIGHT));
        top += HueBar.HEIGHT + GAP;
        for(Slider slider : this.sliders){
            slider.setBounds(new Rect(left, top, width, Theme.BUTTON_HEIGHT));
            top += Theme.BUTTON_HEIGHT + SLIDER_GAP;
        }
        this.hex.setBounds(new Rect(left, top - SLIDER_GAP + GAP, width, Theme.BUTTON_HEIGHT));
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        Slider.alignValues(this.sliders);
        this.grow.set(1, context.getClock());
        this.fade.set(1, context.getClock());
    }

    @Override
    public void detach(){
        super.detach();
        // Also when the screen drops the layer itself, so the undo group gets closed
        this.close.run();
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!this.panel.contains(input.x(), input.y())){
            this.close.run();
            return true;
        }
        super.mouseClicked(input, doubleClick);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        if(!input.is(Keys.ESCAPE))
            return false;
        this.close.run();
        return true;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        if(!this.findAnchor().equals(this.anchorBounds))
            this.relayout();
        ScreenContext screen = this.getContext();
        if(!this.focusPlaced && screen != null){
            this.focusPlaced = true;
            if(screen.getFocus() == null)
                screen.setFocus(this.palette);
        }
        AnimationClock clock = context.getClock();
        float scale = START_SCALE + (1 - START_SCALE) * this.grow.get(clock);
        // Grows out of the side the chip is on
        float originX = this.panel.right() - 20, originY = this.below ? this.panel.y() : this.panel.bottom();
        context.pushAlpha(this.fade.get(clock));
        context.pushTransform();
        context.translate(originX, originY);
        context.scale(scale, scale);
        context.translate(-originX, -originY);
        Shapes.shadow(context, this.panel, Theme.WINDOW_RADIUS, 6, 0.12f);
        Shapes.round(context, this.panel, Theme.WINDOW_RADIUS, Theme.WINDOW);
        Shapes.ring(context, this.panel, Theme.WINDOW_RADIUS, Theme.SEPARATOR);
        super.render(context, mouseX, mouseY);
        context.popTransform();
        context.popAlpha();
    }

    @Override
    public void narrate(Narration narration){
        narration.title(this.editContext.getName());
    }

    /**
     * The colour with hue in degrees, at the saturation and lightness of the hue bar, without alpha.
     */
    static int fromHue(float hue){
        int rgb = 0;
        for(int n : new int[]{0, 8, 4}){
            float k = (n + hue / 30) % 12;
            rgb = rgb << 8 | Math.round(255 * (0.62f - 0.266f * Math.max(-1, Math.min(Math.min(k - 3, 9 - k), 1))));
        }
        return rgb;
    }

    /**
     * The hue of a colour in degrees, or -1 when it's too grey to have one.
     */
    static float hueOf(int colour){
        int red = (colour >> 16) & 0xFF, green = (colour >> 8) & 0xFF, blue = colour & 0xFF;
        int max = Math.max(red, Math.max(green, blue)), delta = max - Math.min(red, Math.min(green, blue));
        if(delta < 8)
            return -1;
        float sixth;
        if(max == red)
            sixth = (green - blue) / (float)delta;
        else if(max == green)
            sixth = (blue - red) / (float)delta + 2;
        else
            sixth = (red - green) / (float)delta + 4;
        return (sixth * 60 + 360) % 360;
    }

    /**
     * Two rows of swatches, with an optional small heading above them. It's one focus stop: the arrow keys move between
     * swatches and Enter applies one.
     */
    private static final class Palette extends WidgetBase {

        private static final int[] COLOURS = {0xE5554F, 0xFFB454, 0xF6E05E, 0x63B96B, 0x45C4A0, 0x5AA9E6,
            0x6B7CFF, 0xC98BDB, 0xFF8AC2, 0xFFFFFF, 0x8D99AE, 0x2B2F38};
        private static final int ROWS = 2;
        private static final int HEADING_HEIGHT = 9;
        private static final float HEADING_SCALE = 0.75f;
        /**
         * Swatches darker than this get an edge, so they don't get lost on the popup.
         */
        private static final int DARK = 90;

        private final IntSupplier colour;
        private final IntConsumer pick;
        private final int[] colours;
        /**
         * A name per swatch, or null for swatches that only have their code.
         */
        private final Message[] names;
        private final Message heading;
        private final int columns, size, rowPitch;
        private final AnimatedValue[] hover;
        private final AnimatedValue[] selected;
        private int cursor;
        private boolean drawn;

        private Palette(IntSupplier colour, IntConsumer pick, int[] colours, Message[] names, Message heading, int size, int rowPitch){
            this.colour = colour;
            this.pick = pick;
            this.colours = colours;
            this.names = names;
            this.heading = heading;
            this.columns = (colours.length + ROWS - 1) / ROWS;
            this.size = size;
            this.rowPitch = rowPitch;
            this.hover = new AnimatedValue[colours.length];
            this.selected = new AnimatedValue[colours.length];
            for(int i = 0; i < colours.length; i++){
                this.hover[i] = new AnimatedValue(0, Theme.HOVER_MILLIS, false);
                this.selected[i] = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
            }
        }

        static Palette swatches(IntSupplier colour, IntConsumer pick){
            return new Palette(colour, pick, COLOURS, null, null, 16, 18);
        }

        static Palette textColours(IntSupplier colour, IntConsumer pick, List<ScreenPlatform.TextColour> textColours){
            int[] colours = new int[textColours.size()];
            Message[] names = new Message[colours.length];
            for(int i = 0; i < colours.length; i++){
                ScreenPlatform.TextColour textColour = textColours.get(i);
                colours[i] = textColour.rgb() & 0xFFFFFF;
                names[i] = Message.translatable("papyrus.editor.colour.text." + textColour.name(),
                    PapyrusCore.displayName(textColour.name()));
            }
            return new Palette(colour, pick, colours, names,
                Message.translatable("papyrus.editor.colour.text_colours", "Text colors"), 12, 15);
        }

        private Rect swatch(int index){
            Rect bounds = this.getBounds();
            int x = bounds.x() + Math.round((index % this.columns) * (bounds.width() - this.size) / (float)Math.max(1, this.columns - 1));
            int y = bounds.y() + (this.heading == null ? 0 : HEADING_HEIGHT) + index / this.columns * this.rowPitch;
            return new Rect(x, y, this.size, this.size);
        }

        private void apply(int index){
            this.cursor = index;
            this.pick.accept(this.colours[index]);
        }

        private Message code(int index){
            return Message.literal(String.format("#%06X", this.colours[index]));
        }

        @Override
        public boolean isFocusable(){
            return true;
        }

        @Override
        public int getPreferredWidth(){
            return this.columns * this.size;
        }

        @Override
        public int getPreferredHeight(int width){
            return (this.heading == null ? 0 : HEADING_HEIGHT) + (ROWS - 1) * this.rowPitch + this.size;
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft())
                return false;
            for(int i = 0; i < this.colours.length; i++){
                if(!this.swatch(i).contains(input.x(), input.y()))
                    continue;
                ScreenContext context = this.getContext();
                if(context != null){
                    context.setFocus(this);
                    context.playClickSound();
                }
                this.apply(i);
                return true;
            }
            return false;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(!this.isFocused())
                return false;
            if(input.isActivate()){
                this.apply(this.cursor);
                return true;
            }
            int move = input.is(Keys.LEFT) ? -1 : input.is(Keys.RIGHT) ? 1
                : input.is(Keys.UP) ? -this.columns : input.is(Keys.DOWN) ? this.columns : 0;
            if(move == 0)
                return false;
            this.cursor = Math.floorMod(this.cursor + move, this.colours.length);
            ScreenContext context = this.getContext();
            if(context != null)
                context.narrate(this);
            return true;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            AnimationClock clock = context.getClock();
            ScreenContext screen = this.getContext();
            boolean keyboard = this.isFocused() && screen != null && screen.isKeyboardFocus();
            int current = this.colour.getAsInt() & 0xFFFFFF;
            if(this.heading != null){
                context.pushTransform();
                context.translate(this.getBounds().x(), this.getBounds().y());
                context.scale(HEADING_SCALE, HEADING_SCALE);
                context.text(this.heading, 0, 0, Theme.TEXT_MUTED, false);
                context.popTransform();
            }
            int named = -1;
            for(int i = 0; i < this.colours.length; i++){
                Rect area = this.swatch(i);
                boolean hovered = area.contains(mouseX, mouseY);
                boolean highlighted = hovered || keyboard && i == this.cursor;
                if(this.names != null && (hovered || highlighted && named < 0))
                    named = i;
                float chosen = current == this.colours[i] ? 1 : 0;
                if(!this.drawn)
                    this.selected[i].jump(chosen);
                this.hover[i].set(highlighted ? 1 : 0, clock);
                this.selected[i].set(chosen, clock);
                int grow = Math.round(this.hover[i].get(clock));
                Rect swatch = new Rect(area.x() - grow, area.y() - grow, this.size + 2 * grow, this.size + 2 * grow);
                Shapes.round(context, swatch, 3, 0xFF000000 | this.colours[i]);
                if(isDark(this.colours[i]))
                    Shapes.ring(context, swatch, 3, Shapes.withAlpha(Theme.TEXT, 0.3f));
                float ring = this.selected[i].get(clock);
                if(ring > 0)
                    Shapes.ring(context, area.x() - 2, area.y() - 2, this.size + 4, this.size + 4, 3, Shapes.withAlpha(Theme.TEXT, ring));
                if(keyboard && i == this.cursor)
                    Shapes.ring(context, area.x() - 1, area.y() - 1, this.size + 2, this.size + 2, 3, Theme.FOCUS_OUTLINE);
            }
            if(named >= 0)
                context.tooltip(List.of(Message.translatable("papyrus.editor.colour.text_tooltip", "%s, %s", this.names[named],
                    this.code(named))), this.swatch(named));
            this.drawn = true;
        }

        private static boolean isDark(int colour){
            return 0.299f * ((colour >> 16) & 0xFF) + 0.587f * ((colour >> 8) & 0xFF) + 0.114f * (colour & 0xFF) < DARK;
        }

        @Override
        public void narrate(Narration narration){
            narration.title(this.names != null ? this.names[this.cursor]
                : Message.translatable("papyrus.editor.colour.swatch", "Swatch %s", this.code(this.cursor)));
            narration.usage(Message.translatable("papyrus.editor.colour.usage.swatches",
                "Use the arrow keys to choose a swatch and Enter to apply it"));
        }
    }

    /**
     * A bar through all hues. Picking one gives a colour at the bar's saturation and lightness.
     */
    private static final class HueBar extends WidgetBase {

        private static final int HEIGHT = 10;
        private static final int BAR_HEIGHT = 6;
        private static final int STRIPE_WIDTH = 2;
        private static final int KNOB_WIDTH = 8;
        private static final int KEY_STEP = 5;

        private final IntSupplier colour;
        private final IntConsumer pick;
        private final AnimatedValue hover = new AnimatedValue(0, Theme.HOVER_MILLIS, true);
        private boolean dragging;

        private HueBar(IntSupplier colour, IntConsumer pick){
            this.colour = colour;
            this.pick = pick;
        }

        @Override
        public boolean isFocusable(){
            return true;
        }

        @Override
        public int getPreferredWidth(){
            return 100;
        }

        @Override
        public int getPreferredHeight(int width){
            return HEIGHT;
        }

        private void pickAt(double mouseX){
            Rect bounds = this.getBounds();
            double fraction = Math.max(0, Math.min(1, (mouseX - bounds.x()) / Math.max(1, bounds.width() - 1)));
            this.pick.accept(fromHue((float)(fraction * 359)));
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft() || !this.isHovered(input.x(), input.y()))
                return false;
            ScreenContext context = this.getContext();
            if(context != null)
                context.setFocus(this);
            this.dragging = true;
            this.pickAt(input.x());
            return true;
        }

        @Override
        public boolean mouseDragged(MouseInput input, double dragX, double dragY){
            if(!this.dragging)
                return false;
            this.pickAt(input.x());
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
            if(!this.isFocused() || !input.is(Keys.LEFT) && !input.is(Keys.RIGHT))
                return false;
            float hue = Math.max(0, hueOf(this.colour.getAsInt()));
            this.pick.accept(fromHue((hue + (input.is(Keys.LEFT) ? 360 - KEY_STEP : KEY_STEP)) % 360));
            ScreenContext context = this.getContext();
            if(context != null)
                context.narrate(this);
            return true;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            Rect bounds = this.getBounds();
            ScreenContext screen = this.getContext();
            boolean keyboard = this.isFocused() && screen != null && screen.isKeyboardFocus();
            int barY = bounds.y() + (bounds.height() - BAR_HEIGHT) / 2;
            for(int x = 0; x < bounds.width(); x += STRIPE_WIDTH){
                int stripe = fromHue(x * 360f / bounds.width());
                context.fill(bounds.x() + x, barY, Math.min(STRIPE_WIDTH, bounds.width() - x), BAR_HEIGHT, 0xFF000000 | stripe);
            }
            float hue = hueOf(this.colour.getAsInt());
            this.hover.set(this.dragging || keyboard || this.isHovered(mouseX, mouseY) ? 1 : 0, context.getClock());
            if(hue >= 0){
                int knobX = bounds.x() + KNOB_WIDTH / 2 + Math.round((bounds.width() - KNOB_WIDTH) * hue / 360);
                int grow = Math.round(this.hover.get(context.getClock()));
                Shapes.round(context, knobX - KNOB_WIDTH / 2 - grow, bounds.y() - grow, KNOB_WIDTH + 2 * grow,
                    bounds.height() + 2 * grow, 4, Theme.KNOB);
                Shapes.round(context, knobX - KNOB_WIDTH / 2 + 2, bounds.y() + 2, KNOB_WIDTH - 4, bounds.height() - 4, 2,
                    0xFF000000 | this.colour.getAsInt());
            }
            if(keyboard)
                Shapes.ring(context, bounds, Theme.RADIUS, Theme.FOCUS_OUTLINE);
        }

        @Override
        public void narrate(Narration narration){
            float hue = Math.max(0, hueOf(this.colour.getAsInt()));
            narration.title(Message.translatable("papyrus.editor.colour.hue", "Hue: %s", Math.round(hue)));
            narration.usage(WidgetText.USAGE_SLIDER);
        }
    }
}

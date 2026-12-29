package com.supermartijn642.papyrus.core.screen.root;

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
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.widget.ChildDescriber;
import com.supermartijn642.papyrus.core.screen.widget.NarrationScope;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import com.supermartijn642.papyrus.core.screen.widget.TooltipAnchor;
import com.supermartijn642.papyrus.core.screen.widget.Tooltips;
import com.supermartijn642.papyrus.core.screen.widget.WidgetText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One open Papyrus screen without the game: the base widget, the layers over it, focus, hover, tooltips and the
 * clock. The era layer ({@code client.PapyrusScreen}) forwards the game's screen calls here; tests drive it directly
 * with a fake platform and draw context.
 * <p>
 * Input goes to the top layer only. Mouse clicks go to the deepest visible widget under the mouse that uses them,
 * which then gets the drags and the release; keys go to the focused widget, then its parents. Escape not used by them
 * closes the top layer, or at the base runs the close handler.
 */
public final class ScreenRoot implements ScreenContext {

    /**
     * How long the mouse rests on a widget before its tooltip shows.
     */
    private static final long TOOLTIP_DELAY_MILLIS = 300;
    /**
     * The mouse position given to layers below the top one, so nothing in them looks hovered.
     */
    private static final int OFF_SCREEN = Integer.MIN_VALUE / 2;
    private static final int CLOSE_MILLIS = 120;
    /**
     * How far below its place the screen starts when it opens, and ends when it closes.
     */
    private static final int OPEN_SLIDE = 18, CLOSE_SLIDE = 8;

    private final ScreenPlatform platform;
    private final Message title;
    private Widget base;
    private final ScreenClock clock = new ScreenClock();
    private FocusManager baseFocus;
    private final List<FocusManager> layerFocus = new ArrayList<>();
    private final List<Widget> pendingDetach = new ArrayList<>();
    private Runnable closeHandler;
    private Rect screenBounds = Rect.EMPTY;
    private boolean attached;
    private int depth;
    private boolean keyboardInput;
    private Widget pressedLayer;
    private Widget requestedNarration, narrationTarget;
    private Widget hoverWidget;
    private long hoverSinceMillis;
    private AnimatedValue visibility = new AnimatedValue(0, Theme.WINDOW_MILLIS, true);
    private AnimatedValue slide = new AnimatedValue(OPEN_SLIDE, Theme.WINDOW_MILLIS, false);
    private boolean opened, closing;

    public ScreenRoot(ScreenPlatform platform, Message title, Widget base){
        this.platform = platform;
        this.title = title;
        this.base = base;
        this.baseFocus = new FocusManager(base);
        this.closeHandler = this::close;
    }

    public ScreenPlatform getPlatform(){
        return this.platform;
    }

    public Message getTitle(){
        return this.title;
    }

    public Widget getBase(){
        return this.base;
    }

    /**
     * Puts another widget in the place of the base, without an animation. The focus starts over.
     */
    public void setBase(Widget base){
        this.begin();
        try{
            if(this.attached)
                this.base.detach();
            this.base = base;
            this.baseFocus = new FocusManager(base);
            this.pressedLayer = null;
            this.requestedNarration = null;
            this.narrationTarget = null;
            this.hoverWidget = null;
            if(this.attached){
                this.base.attach(this);
                this.base.setBounds(this.screenBounds);
            }
        }finally{
            this.end();
        }
    }

    /**
     * Whether a widget got a press that wasn't released yet.
     */
    public boolean isPressed(){
        return this.pressedLayer != null;
    }

    public ScreenClock getScreenClock(){
        return this.clock;
    }

    /**
     * What Escape at the base and the game's close request do; the config screen asks about unsaved changes here.
     * The default closes the screen.
     */
    public void setCloseHandler(Runnable handler){
        this.closeHandler = handler;
    }

    /**
     * Runs the close handler.
     */
    public void requestClose(){
        if(!this.closing)
            this.closeHandler.run();
    }

    /**
     * The open layers above the base, bottom first.
     */
    public List<Widget> getLayers(){
        List<Widget> layers = new ArrayList<>(this.layerFocus.size());
        for(FocusManager manager : this.layerFocus)
            layers.add(manager.getLayer());
        return Collections.unmodifiableList(layers);
    }

    /**
     * The focus of the layer that gets the input: the top layer, or the base.
     */
    public FocusManager getTopFocusManager(){
        return this.layerFocus.isEmpty() ? this.baseFocus : this.layerFocus.get(this.layerFocus.size() - 1);
    }

    /**
     * Called when the screen opens and on every resize: attaches the base on the first call and lays out the base and
     * the layers over the whole screen.
     */
    public void init(int width, int height){
        this.begin();
        try{
            this.screenBounds = new Rect(0, 0, Math.max(0, width), Math.max(0, height));
            if(!this.attached){
                this.attached = true;
                this.base.attach(this);
                for(Widget layer : this.getLayers())
                    layer.attach(this);
                // Detaching cleared the widgets' focus flags, but the managers still know what was focused
                this.baseFocus.restore();
                for(FocusManager manager : this.layerFocus)
                    manager.restore();
            }
            this.base.setBounds(this.screenBounds);
            for(Widget layer : this.getLayers())
                layer.setBounds(this.screenBounds);
        }finally{
            this.end();
        }
    }

    /**
     * Called when the screen closes, and when another screen opens over it: detaches every widget. A later
     * {@link #init(int, int)} attaches them again.
     */
    public void removed(){
        this.begin();
        try{
            if(this.attached){
                List<Widget> layers = this.getLayers();
                for(int i = layers.size() - 1; i >= 0; i--)
                    layers.get(i).detach();
                this.base.detach();
                this.flushDetaches();
                this.attached = false;
            }
            if(this.closing)
                this.resetTransition();
            this.pressedLayer = null;
            this.requestedNarration = null;
            this.narrationTarget = null;
            this.hoverWidget = null;
        }finally{
            this.end();
        }
    }

    /**
     * Counts one client tick: advances the clock and ticks the base and the layers.
     */
    public void tick(){
        this.begin();
        try{
            this.clock.tick();
            this.base.tick();
            for(Widget layer : this.getLayers())
                layer.tick();
        }finally{
            this.end();
        }
    }

    /**
     * Draws the base, the layers and the tooltip of the hovered or keyboard-focused widget.
     */
    public void render(DrawContext context, int mouseX, int mouseY, float partialTick, long millis){
        this.begin();
        try{
            this.clock.update(partialTick, millis);
            if(!this.opened){
                this.opened = true;
                this.visibility.set(1, this.clock);
                this.slide.set(0, this.clock);
            }
            this.baseFocus.validate();
            for(FocusManager manager : new ArrayList<>(this.layerFocus))
                manager.validate();
            context.fill(0, 0, this.screenBounds.width(), this.screenBounds.height(), Theme.BACKDROP);
            float alpha = this.visibility.get(this.clock), offset = this.slide.get(this.clock);
            context.pushAlpha(alpha);
            context.pushTransform();
            context.translate(0, offset);
            List<Widget> layers = this.getLayers();
            boolean baseOnTop = layers.isEmpty() && !this.closing;
            this.base.render(context, baseOnTop ? mouseX : OFF_SCREEN, baseOnTop ? mouseY : OFF_SCREEN);
            for(int i = 0; i < layers.size(); i++){
                boolean top = i == layers.size() - 1 && !this.closing;
                layers.get(i).render(context, top ? mouseX : OFF_SCREEN, top ? mouseY : OFF_SCREEN);
            }
            context.popTransform();
            context.popAlpha();
            if(!this.closing)
                this.renderTooltip(context, mouseX, mouseY, millis);
        }finally{
            this.end();
        }
        this.finishClosing();
    }

    /**
     * Lets the screen fade out and then closes it through the platform. Closes at once when animations are off or the
     * screen was never drawn. Input is ignored in the meantime.
     */
    public void close(){
        if(this.closing)
            return;
        if(this.opened){
            this.visibility = new AnimatedValue(this.visibility.get(this.clock), CLOSE_MILLIS, true);
            this.slide = new AnimatedValue(this.slide.get(this.clock), CLOSE_MILLIS, false);
            this.visibility.set(0, this.clock);
            this.slide.set(CLOSE_SLIDE, this.clock);
            if(this.visibility.isMoving(this.clock)){
                this.closing = true;
                return;
            }
        }
        this.resetTransition();
        this.platform.close(this);
    }

    private void finishClosing(){
        if(this.closing && !this.visibility.isMoving(this.clock)){
            this.resetTransition();
            this.platform.close(this);
        }
    }

    /**
     * Makes the next first frame open the screen again.
     */
    private void resetTransition(){
        this.closing = false;
        this.opened = false;
        this.visibility = new AnimatedValue(0, Theme.WINDOW_MILLIS, true);
        this.slide = new AnimatedValue(OPEN_SLIDE, Theme.WINDOW_MILLIS, false);
    }

    private void renderTooltip(DrawContext context, int mouseX, int mouseY, long millis){
        FocusManager manager = this.getTopFocusManager();
        if(manager.isKeyboard() && manager.getFocus() != null){
            List<Widget> path = manager.getFocusPath();
            for(int i = path.size() - 1; i >= 0; i--){
                List<Message> lines = describedTooltip(path, i);
                if(!lines.isEmpty()){
                    Rect bounds = screenBounds(path, i, path.get(i).getBounds());
                    if(!tooltipClearOfRow(context, path, i, lines, bounds.x() + bounds.width() / 2d, bounds.y() + bounds.height() / 2d, bounds.x()))
                        context.tooltip(lines, bounds);
                    return;
                }
            }
        }
        Widget hovered = null;
        List<Widget> path = hitPath(manager.getLayer(), mouseX, mouseY);
        for(int i = path.size() - 1; i >= 0 && hovered == null; i--){
            if(!path.get(i).getTooltip().isEmpty())
                hovered = path.get(i);
        }
        if(hovered != this.hoverWidget){
            this.hoverWidget = hovered;
            this.hoverSinceMillis = millis;
        }
        if(hovered != null && millis - this.hoverSinceMillis >= TOOLTIP_DELAY_MILLIS){
            List<Message> lines = describedTooltip(path, path.indexOf(hovered));
            if(!tooltipClearOfRow(context, path, path.indexOf(hovered), lines, mouseX, mouseY, mouseX + 8))
                context.tooltip(lines, mouseX, mouseY);
        }
    }

    /**
     * The tooltip of the widget on the path, completed by the widgets it is in.
     */
    private static List<Message> describedTooltip(List<Widget> path, int index){
        List<Message> lines = path.get(index).getTooltip();
        for(int parent = index - 1; parent >= 0; parent--){
            if(path.get(parent) instanceof ChildDescriber describer)
                lines = describer.describeTooltip(path.get(index), lines);
        }
        return lines;
    }

    /**
     * The area of a widget on the path as it is on screen: the bounds of a widget in a scrolling panel are unshifted, it
     * is drawn higher by the shifts of its parents.
     */
    private static Rect screenBounds(List<Widget> path, int index, Rect bounds){
        return new Rect(bounds.x(), (int)Math.round(bounds.y() - shiftOf(path, index)), bounds.width(), bounds.height());
    }

    private static double shiftOf(List<Widget> path, int index){
        double shift = 0;
        for(int parent = 0; parent < index; parent++)
            shift = path.get(parent).toChildY(shift);
        return shift;
    }

    /**
     * Shows the tooltip clear of the row the widget is or is in.
     *
     * @param index the widget's place on the path
     * @param x     where on screen the row is looked for
     * @param left  where a tooltip above or below the row starts
     * @return false when the widget isn't in a row
     */
    private static boolean tooltipClearOfRow(DrawContext context, List<Widget> path, int index, List<Message> lines, double x, double y, int left){
        for(int i = index; i >= 0; i--){
            if(!(path.get(i) instanceof TooltipAnchor anchor))
                continue;
            Rect row = anchor.getTooltipAnchor(x, y + shiftOf(path, i));
            if(row == null)
                continue;
            context.tooltip(lines, Tooltips.clearOf(context, lines, screenBounds(path, i, row), left, anchor.isTooltipBeside()));
            return true;
        }
        return false;
    }

    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(this.closing)
            return true;
        this.keyboardInput = false;
        this.begin();
        try{
            FocusManager manager = this.getTopFocusManager();
            Widget layer = manager.getLayer();
            Widget target = findFocusableAt(layer, input.x(), input.y());
            Widget before = manager.getFocus();
            boolean used = layer.mouseClicked(input, doubleClick);
            this.pressedLayer = used ? layer : null;
            if(manager.getFocus() == before && this.isManaged(manager)){
                if(target == null)
                    manager.setFocus(null, false);
                else if(used && containsIdentity(manager.getFocusOrder(), target))
                    manager.setFocus(target, false);
            }
            return used;
        }finally{
            this.end();
        }
    }

    public boolean mouseReleased(MouseInput input){
        this.begin();
        try{
            // The release goes to the layer that got the press, also when a layer opened over it since
            Widget layer = this.pressedLayer;
            this.pressedLayer = null;
            return layer != null && layer.mouseReleased(input);
        }finally{
            this.end();
        }
    }

    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        this.begin();
        try{
            Widget layer = this.pressedLayer;
            return layer != null && layer.mouseDragged(input, dragX, dragY);
        }finally{
            this.end();
        }
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        if(this.closing)
            return true;
        this.begin();
        try{
            Widget layer = this.getTopFocusManager().getLayer();
            if(this.pressedLayer == layer && holdScroll(layer, mouseX, mouseY, scrollX, scrollY))
                return true;
            return layer.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }finally{
            this.end();
        }
    }

    /**
     * Gives the scroll to the {@link ScrollHolder} being dragged in, if there is one, wherever the mouse is.
     */
    private static boolean holdScroll(Widget widget, double mouseX, double mouseY, double scrollX, double scrollY){
        if(widget instanceof ScrollHolder holder && holder.holdScroll(mouseX, mouseY, scrollX, scrollY))
            return true;
        double childY = widget.toChildY(mouseY);
        for(Widget child : widget.getChildren()){
            if(child.isVisible() && holdScroll(child, mouseX, childY, scrollX, scrollY))
                return true;
        }
        return false;
    }

    public boolean keyPressed(KeyInput input){
        if(this.closing)
            return true;
        this.keyboardInput = true;
        this.begin();
        try{
            FocusManager manager = this.getTopFocusManager();
            manager.validate();
            List<Widget> path = manager.getFocusPath();
            if(path.isEmpty())
                path = List.of(manager.getLayer());
            if(path.get(path.size() - 1).keyPressed(input))
                return true;
            if(manager.handleNavigation(input))
                return true;
            for(int i = path.size() - 2; i >= 0; i--){
                if(path.get(i).keyPressed(input))
                    return true;
            }
            if(input.is(Keys.ESCAPE)){
                if(this.layerFocus.isEmpty())
                    this.requestClose();
                else
                    this.closeLayer(manager.getLayer());
                return true;
            }
            return false;
        }finally{
            this.end();
        }
    }

    public boolean charTyped(CharInput input){
        if(this.closing)
            return true;
        this.begin();
        try{
            FocusManager manager = this.getTopFocusManager();
            manager.validate();
            List<Widget> path = manager.getFocusPath();
            if(path.isEmpty())
                path = List.of(manager.getLayer());
            for(int i = path.size() - 1; i >= 0; i--){
                if(path.get(i).charTyped(input))
                    return true;
            }
            return false;
        }finally{
            this.end();
        }
    }

    /**
     * The widget the narrator should read: the focused one, else the hovered one, else null.
     */
    public Widget getNarratedWidget(int mouseX, int mouseY){
        if(this.narrationTarget != null)
            return this.narrationTarget;
        FocusManager manager = this.getTopFocusManager();
        manager.validate();
        if(manager.getFocus() != null)
            return manager.getFocus();
        return findFocusableAt(manager.getLayer(), mouseX, mouseY);
    }

    /**
     * Fills the narration for the screen: the title and the narrated widget.
     */
    public void narrate(Narration narration, int mouseX, int mouseY){
        Widget widget = this.getNarratedWidget(mouseX, mouseY);
        this.narrationTarget = null;
        if(widget == null){
            narration.title(this.title);
            return;
        }
        Narration named = this.named(widget, narration);
        NarrationFrame frame = this.frameOf(widget);
        if(frame != null)
            frame.narrate(widget, named);
        else
            widget.narrate(named);
    }

    private NarrationFrame frameOf(Widget widget){
        for(int i = this.layerFocus.size() - 1; i >= -1; i--){
            FocusManager manager = i < 0 ? this.baseFocus : this.layerFocus.get(i);
            List<Widget> path = FocusManager.getPath(manager.getLayer(), widget);
            for(int parent = path.size() - 2; parent >= 0; parent--){
                if(path.get(parent) instanceof NarrationFrame frame)
                    return frame;
            }
            if(!path.isEmpty())
                return null;
        }
        return null;
    }

    /**
     * The narration for a widget which puts the names of what it belongs to before its title, such as the setting's.
     */
    private Narration named(Widget widget, Narration narration){
        List<Widget> path = this.getTopFocusManager().getPath(widget);
        List<Message> names = new ArrayList<>();
        for(int i = 0; i < path.size() - 1; i++){
            if(path.get(i) instanceof NarrationScope scope){
                Message name = scope.getNarrationName(path.get(i + 1));
                if(name != null)
                    names.add(name);
            }
        }
        if(names.isEmpty())
            return narration;
        return new Narration() {
            @Override
            public void title(Message message){
                TextMetrics text = ScreenRoot.this.getText();
                // Some controls already say the name, such as the color buttons
                int count = text.translate(message).startsWith(text.translate(names.get(names.size() - 1))) ? names.size() - 1 : names.size();
                Message title = message;
                for(int i = count - 1; i >= 0; i--)
                    title = WidgetText.value(names.get(i), title);
                narration.title(title);
            }

            @Override
            public void position(Message message){
                narration.position(message);
            }

            @Override
            public void hint(Message message){
                narration.hint(message);
            }

            @Override
            public void usage(Message message){
                narration.usage(message);
            }
        };
    }

    /**
     * Whether a widget asked to be narrated now since the last call; clears the request. The next
     * {@link #narrate(Narration, int, int)} reads that widget.
     */
    public Widget takeNarrationRequest(){
        Widget widget = this.requestedNarration;
        this.requestedNarration = null;
        if(widget != null)
            this.narrationTarget = widget;
        return widget;
    }

    @Override
    public AnimationClock getClock(){
        return this.clock;
    }

    @Override
    public TextMetrics getText(){
        return this.platform.getText();
    }

    @Override
    public Rect getScreenBounds(){
        return this.screenBounds;
    }

    @Override
    public Rect getBoundsOnScreen(Widget widget){
        for(int i = this.layerFocus.size() - 1; i >= -1; i--){
            Widget layer = i < 0 ? this.base : this.layerFocus.get(i).getLayer();
            List<Widget> path = FocusManager.getPath(layer, widget);
            if(!path.isEmpty())
                return screenBounds(path, path.size() - 1, widget.getBounds());
        }
        return widget.getBounds();
    }

    @Override
    public String getClipboard(){
        return this.platform.getClipboard();
    }

    @Override
    public void setClipboard(String text){
        this.platform.setClipboard(text);
    }

    @Override
    public void openLayer(Widget layer){
        for(FocusManager manager : this.layerFocus){
            if(manager.getLayer() == layer)
                return;
        }
        // A layer closed during this event and opened again starts over, so it doesn't keep its closing state
        if(removeIdentity(this.pendingDetach, layer))
            layer.detach();
        if(this.attached)
            layer.attach(this);
        layer.setBounds(this.screenBounds);
        this.layerFocus.add(new FocusManager(layer));
    }

    @Override
    public void closeLayer(Widget layer){
        for(int i = 0; i < this.layerFocus.size(); i++){
            FocusManager manager = this.layerFocus.get(i);
            if(manager.getLayer() != layer)
                continue;
            this.layerFocus.remove(i);
            manager.setFocus(null, false);
            if(this.pressedLayer == layer)
                this.pressedLayer = null;
            if(this.attached)
                this.pendingDetach.add(layer);
            if(this.depth == 0)
                this.flushDetaches();
            return;
        }
    }

    @Override
    public void setFocus(Widget widget){
        if(widget == null){
            this.getTopFocusManager().setFocus(null, false);
            return;
        }
        for(int i = this.layerFocus.size() - 1; i >= -1; i--){
            FocusManager manager = i < 0 ? this.baseFocus : this.layerFocus.get(i);
            if(containsIdentity(manager.getFocusOrder(), widget)){
                manager.setFocus(widget, this.keyboardInput);
                return;
            }
        }
    }

    @Override
    public Widget getFocus(){
        return this.getTopFocusManager().getFocus();
    }

    @Override
    public boolean isKeyboardFocus(){
        return this.getTopFocusManager().isKeyboard();
    }

    @Override
    public void playClickSound(){
        this.platform.playClickSound();
    }

    @Override
    public void narrate(Widget widget){
        this.requestedNarration = widget;
    }

    private void begin(){
        this.depth++;
    }

    private void end(){
        this.depth--;
        if(this.depth == 0)
            this.flushDetaches();
    }

    private void flushDetaches(){
        if(this.pendingDetach.isEmpty())
            return;
        List<Widget> pending = new ArrayList<>(this.pendingDetach);
        this.pendingDetach.clear();
        for(Widget widget : pending)
            widget.detach();
    }

    private boolean isManaged(FocusManager manager){
        return manager == this.baseFocus || this.layerFocus.contains(manager);
    }

    /**
     * The visible widgets containing the point from the root down to the deepest, the topmost child at each step.
     */
    private static List<Widget> hitPath(Widget root, double x, double y){
        List<Widget> path = new ArrayList<>();
        Widget current = root;
        double currentY = y;
        while(current != null && current.isVisible() && current.getBounds().contains(x, currentY)){
            path.add(current);
            // Scrolling panels draw their children shifted, so the children are tested at the shifted position
            double childY = current.toChildY(currentY);
            Widget next = null;
            List<? extends Widget> children = current.getChildren();
            for(int i = children.size() - 1; i >= 0; i--){
                Widget child = children.get(i);
                if(child.isVisible() && child.getBounds().contains(x, childY)){
                    next = child;
                    break;
                }
            }
            current = next;
            currentY = childY;
        }
        return path;
    }

    private static Widget findFocusableAt(Widget root, double x, double y){
        List<Widget> path = hitPath(root, x, y);
        for(int i = path.size() - 1; i >= 0; i--){
            if(path.get(i).isFocusable())
                return path.get(i);
        }
        return null;
    }

    private static boolean containsIdentity(List<Widget> widgets, Widget widget){
        for(Widget other : widgets){
            if(other == widget)
                return true;
        }
        return false;
    }

    private static boolean removeIdentity(List<Widget> widgets, Widget widget){
        for(int i = 0; i < widgets.size(); i++){
            if(widgets.get(i) == widget){
                widgets.remove(i);
                return true;
            }
        }
        return false;
    }
}

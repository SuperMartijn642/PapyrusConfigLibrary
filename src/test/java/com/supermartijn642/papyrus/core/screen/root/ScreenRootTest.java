package com.supermartijn642.papyrus.core.screen.root;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.TestWidget;
import com.supermartijn642.papyrus.core.screen.widget.ScrollPanel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ScreenRootTest {

    private FakeScreenPlatform platform;
    private TestWidget a, b;
    private ContainerWidget base;
    private ScreenRoot root;
    private final List<List<Message>> tooltips = new ArrayList<>();
    private final List<int[]> tooltipPositions = new ArrayList<>();
    private DrawContext draw;

    @BeforeEach
    @SuppressWarnings("unchecked")
    public void setUp(){
        this.platform = new FakeScreenPlatform();
        this.a = new TestWidget("a", 100, 20).focusable();
        this.b = new TestWidget("b", 100, 20).focusable();
        this.base = new ContainerWidget(Layouts.column(0));
        this.base.setArrowNavigation(ArrowNavigation.VERTICAL);
        this.base.add(this.a);
        this.base.add(this.b);
        this.root = new ScreenRoot(this.platform, Message.literal("Test"), this.base);
        this.draw = (DrawContext)Proxy.newProxyInstance(
            DrawContext.class.getClassLoader(), new Class<?>[]{DrawContext.class}, (proxy, method, args) -> {
                if(method.getName().equals("tooltip")){
                    this.tooltips.add((List<Message>)args[0]);
                    this.tooltipPositions.add(args[1] instanceof Rect area ? new int[]{area.x(), area.bottom()} : new int[]{(Integer)args[1], (Integer)args[2]});
                }
                Class<?> type = method.getReturnType();
                if(type == boolean.class)
                    return false;
                if(type == int.class)
                    return 0;
                if(type == float.class)
                    return 0f;
                if(type == long.class)
                    return 0L;
                if(type == double.class)
                    return 0d;
                return null;
            }
        );
    }

    private static KeyInput key(int key){
        return new KeyInput(key, 0, 0);
    }

    private static MouseInput click(double x, double y){
        return new MouseInput(x, y, 0, 0);
    }

    @Test
    public void theScrollGoesToWhatIsDraggedInWhileTheMouseIsElsewhere(){
        class Holding extends ContainerWidget implements ScrollHolder {

            private int scrolls;
            private boolean pressed;

            private Holding(){
                super(Layouts.column(0));
            }

            @Override
            public boolean mouseClicked(MouseInput input, boolean doubleClick){
                this.pressed = true;
                return true;
            }

            @Override
            public boolean holdScroll(double mouseX, double mouseY, double scrollX, double scrollY){
                if(this.pressed)
                    this.scrolls++;
                return this.pressed;
            }
        }
        Holding holding = new Holding();
        holding.add(new TestWidget("inside", 100, 20));
        this.base.add(holding);
        this.root.init(100, 100);
        this.root.mouseScrolled(10, 90, 0, 1);
        assertEquals(0, holding.scrolls);
        this.root.mouseClicked(click(10, 41), false);
        assertTrue(this.root.mouseScrolled(10, 5, 0, 1));
        assertEquals(1, holding.scrolls);
    }

    @Test
    public void theClosestFrameSaysWhatIsAroundAWidget(){
        class Frame extends ContainerWidget implements NarrationFrame {

            private Widget narrated;

            private Frame(){
                super(Layouts.column(0));
            }

            @Override
            public void narrate(Widget widget, Narration narration){
                this.narrated = widget;
            }
        }
        Frame frame = new Frame();
        TestWidget inner = new TestWidget("inner", 100, 20).focusable();
        frame.add(inner);
        this.base.add(frame);
        this.root.init(100, 100);
        this.root.setFocus(inner);
        this.root.narrate((Narration)Proxy.newProxyInstance(Narration.class.getClassLoader(), new Class<?>[]{Narration.class},
            (proxy, method, args) -> null), -1, -1);
        assertSame(inner, frame.narrated);
    }

    @Test
    public void initAttachesAndPlacesTheBase(){
        this.root.init(100, 60);
        assertEquals(1, this.a.attachCount);
        assertSame(this.root, this.a.getContext());
        assertEquals(new Rect(0, 0, 100, 60), this.base.getBounds());
        assertEquals(new Rect(0, 0, 100, 20), this.a.getBounds());
        assertEquals(new Rect(0, 20, 100, 20), this.b.getBounds());
        this.root.init(200, 80);
        assertEquals(1, this.a.attachCount);
        assertEquals(new Rect(0, 0, 200, 80), this.base.getBounds());
        assertEquals(new Rect(0, 0, 200, 80), this.root.getScreenBounds());
    }

    @Test
    public void removedDetachesAndInitAttachesAgain(){
        this.root.init(100, 60);
        this.root.removed();
        assertEquals(1, this.a.detachCount);
        assertFalse(this.a.isAttached());
        this.root.init(100, 60);
        assertEquals(2, this.a.attachCount);
    }

    @Test
    public void tickCountsTicksAndTicksTheWidgets(){
        this.root.init(100, 60);
        this.root.tick();
        this.root.tick();
        assertEquals(2, this.root.getClock().getTicks());
        assertEquals(2, this.a.tickCount);
    }

    @Test
    public void escapeAtTheBaseRunsTheCloseHandler(){
        this.root.init(100, 60);
        assertTrue(this.root.keyPressed(key(Keys.ESCAPE)));
        assertEquals(List.of(this.root), this.platform.closed);
        int[] calls = new int[1];
        this.root.setCloseHandler(() -> calls[0]++);
        this.root.keyPressed(key(Keys.ESCAPE));
        assertEquals(1, calls[0]);
        assertEquals(1, this.platform.closed.size());
    }

    @Test
    public void escapeClosesTheTopLayerBeforeAnythingElse(){
        this.root.init(100, 60);
        TestWidget inLayer = new TestWidget("inLayer", 10, 10).focusable();
        ContainerWidget layer = new ContainerWidget(Layouts.stack());
        layer.add(inLayer);
        this.root.openLayer(layer);
        assertEquals(1, inLayer.attachCount);
        assertEquals(new Rect(0, 0, 100, 60), layer.getBounds());
        assertEquals(List.of(layer), this.root.getLayers());

        assertTrue(this.root.keyPressed(key(Keys.ESCAPE)));
        assertTrue(this.root.getLayers().isEmpty());
        assertEquals(1, inLayer.detachCount);
        assertTrue(this.platform.closed.isEmpty());
        this.root.keyPressed(key(Keys.ESCAPE));
        assertEquals(1, this.platform.closed.size());
    }

    @Test
    public void aWidgetThatUsesEscapeKeepsTheScreenOpen(){
        this.root.init(100, 60);
        this.a.usesKeys = true;
        this.root.keyPressed(key(Keys.TAB));
        assertSame(this.a, this.root.getFocus());
        assertTrue(this.root.keyPressed(key(Keys.ESCAPE)));
        assertTrue(this.platform.closed.isEmpty());
        assertEquals(Keys.ESCAPE, this.a.keys.get(this.a.keys.size() - 1).key());
    }

    @Test
    public void onlyTheTopLayerGetsInput(){
        this.root.init(100, 60);
        this.a.usesClicks = true;
        TestWidget inLayer = new TestWidget("inLayer", 10, 10).focusable();
        inLayer.usesClicks = true;
        ContainerWidget layer = new ContainerWidget(Layouts.stack());
        layer.add(inLayer);
        this.root.openLayer(layer);
        assertTrue(this.root.mouseClicked(click(5, 5), false));
        assertTrue(this.a.clicks.isEmpty());
        assertEquals(1, inLayer.clicks.size());
        this.root.keyPressed(key(Keys.TAB));
        assertSame(inLayer, this.root.getFocus());
        assertFalse(this.a.isFocused());
    }

    @Test
    public void clickingAFocusableWidgetFocusesItWithoutKeyboardFocus(){
        this.root.init(100, 60);
        this.b.usesClicks = true;
        this.root.mouseClicked(click(10, 25), false);
        assertSame(this.b, this.root.getFocus());
        assertFalse(this.root.isKeyboardFocus());
        assertTrue(this.b.isFocused());
        this.root.mouseReleased(click(10, 25));
    }

    @Test
    public void clickingNothingFocusableClearsFocus(){
        this.root.init(100, 60);
        this.b.usesClicks = true;
        this.root.mouseClicked(click(10, 25), false);
        this.root.mouseClicked(click(10, 55), false);
        assertNull(this.root.getFocus());
        assertFalse(this.b.isFocused());
    }

    @Test
    public void aClickTheWidgetDoesNotUseDoesNotFocusIt(){
        this.root.init(100, 60);
        this.root.mouseClicked(click(10, 25), false);
        assertNull(this.root.getFocus());
        assertEquals(1, this.b.clicks.size());
    }

    @Test
    public void tabGivesKeyboardFocusAndArrowsMove(){
        this.root.init(100, 60);
        this.root.keyPressed(key(Keys.TAB));
        assertSame(this.a, this.root.getFocus());
        assertTrue(this.root.isKeyboardFocus());
        assertTrue(this.root.keyPressed(key(Keys.DOWN)));
        assertSame(this.b, this.root.getFocus());
        assertTrue(this.root.keyPressed(new KeyInput(Keys.TAB, 0, Keys.MOD_SHIFT)));
        assertSame(this.a, this.root.getFocus());
    }

    @Test
    public void keysGoToTheFocusedWidgetFirst(){
        this.root.init(100, 60);
        this.root.keyPressed(key(Keys.TAB));
        this.a.usesKeys = true;
        assertTrue(this.root.keyPressed(key(Keys.TAB)));
        assertSame(this.a, this.root.getFocus());
        assertEquals(Keys.TAB, this.a.keys.get(this.a.keys.size() - 1).key());
    }

    @Test
    public void programmaticFocusFollowsTheLastInputKind(){
        this.root.init(100, 60);
        this.root.keyPressed(key(Keys.TAB));
        this.root.setFocus(this.b);
        assertSame(this.b, this.root.getFocus());
        assertTrue(this.root.isKeyboardFocus());
        this.root.mouseClicked(click(10, 55), false);
        this.root.setFocus(this.a);
        assertSame(this.a, this.root.getFocus());
        assertFalse(this.root.isKeyboardFocus());
        this.root.setFocus(null);
        assertNull(this.root.getFocus());
    }

    @Test
    public void aLayerThatClosesItselfWhileHandlingAKeyIsDetachedAfterwards(){
        this.root.init(100, 60);
        int[] detachedDuringEvent = {-1};
        TestWidget layer = new TestWidget("layer", 10, 10){
            @Override
            public boolean keyPressed(KeyInput input){
                this.getContext().closeLayer(this);
                detachedDuringEvent[0] = this.detachCount;
                return true;
            }
        };
        this.root.openLayer(layer);
        assertTrue(this.root.keyPressed(key(Keys.ENTER)));
        assertEquals(0, detachedDuringEvent[0]);
        assertEquals(1, layer.detachCount);
        assertTrue(this.root.getLayers().isEmpty());
    }

    @Test
    public void closingALayerOutsideAnEventDetachesImmediately(){
        this.root.init(100, 60);
        TestWidget layer = new TestWidget("layer", 10, 10);
        this.root.openLayer(layer);
        this.root.closeLayer(layer);
        assertEquals(1, layer.detachCount);
        this.root.closeLayer(layer);
        assertEquals(1, layer.detachCount);
    }

    @Test
    public void hoverTooltipShowsAfterADelay(){
        this.root.init(100, 60);
        this.a.setTooltip(Message.literal("tip"));
        this.root.render(this.draw, 10, 5, 0, 1000);
        this.root.render(this.draw, 10, 5, 0, 1200);
        assertTrue(this.tooltips.isEmpty());
        this.root.render(this.draw, 10, 5, 0, 1300);
        assertEquals(1, this.tooltips.size());
        assertArrayEquals(new int[]{10, 5}, this.tooltipPositions.get(0));
        this.root.render(this.draw, 10, 30, 0, 1400);
        assertEquals(1, this.tooltips.size());
    }

    @Test
    public void keyboardFocusShowsTheTooltipAtOnce(){
        this.root.init(100, 60);
        this.a.setTooltip(Message.literal("tip"));
        this.root.keyPressed(key(Keys.TAB));
        this.root.render(this.draw, 90, 55, 0, 1000);
        assertEquals(1, this.tooltips.size());
        assertArrayEquals(new int[]{0, 20},this.tooltipPositions.get(0));
    }

    @Test
    public void focusSurvivesTheScreenBeingRemovedAndInitAgain(){
        this.root.init(100, 60);
        this.root.keyPressed(key(Keys.TAB));
        this.root.keyPressed(key(Keys.DOWN));
        assertSame(this.b, this.root.getFocus());
        this.root.removed();
        // Widgets such as text fields clear their own focus flag when they detach
        this.b.setFocused(false);
        this.root.init(100, 60);
        assertSame(this.b, this.root.getFocus());
        assertTrue(this.b.isFocused());
    }

    @Test
    public void clicksInAScrolledPanelHitTheShiftedContent(){
        TestWidget[] rows = new TestWidget[5];
        ContainerWidget content = new ContainerWidget(Layouts.column(0));
        for(int i = 0; i < rows.length; i++){
            rows[i] = new TestWidget("row" + i, 100, 20).focusable();
            rows[i].usesClicks = true;
            content.add(rows[i]);
        }
        ScrollPanel panel = new ScrollPanel(content);
        ScreenRoot scrolled = new ScreenRoot(this.platform, Message.literal("Test"), panel);
        scrolled.init(100, 40);
        panel.getScroll().jumpTo(30);
        // Content 45 is under the mouse at 15: the third row, which spans 40 to 60
        assertTrue(scrolled.mouseClicked(click(10, 15), false));
        assertEquals(1, rows[2].clicks.size());
        assertEquals(45, rows[2].clicks.get(0).y());
        assertTrue(rows[1].clicks.isEmpty());
        assertSame(rows[2], scrolled.getFocus());
        scrolled.mouseReleased(click(10, 15));
    }

    @Test
    public void theTooltipOfAFocusedWidgetInAShiftingParentFollowsTheShift(){
        ContainerWidget shifting = new ContainerWidget(Layouts.column(0)) {
            @Override
            public double toChildY(double y){
                return y + 30;
            }
        };
        TestWidget[] rows = new TestWidget[3];
        for(int i = 0; i < rows.length; i++){
            rows[i] = new TestWidget("row" + i, 100, 20).focusable();
            shifting.add(rows[i]);
        }
        rows[2].setTooltip(Message.literal("tip"));
        ScreenRoot scrolled = new ScreenRoot(this.platform, Message.literal("Test"), shifting);
        scrolled.init(100, 60);
        scrolled.keyPressed(key(Keys.TAB));
        scrolled.setFocus(rows[2]);
        assertSame(rows[2], scrolled.getFocus());
        assertTrue(scrolled.isKeyboardFocus());
        scrolled.render(this.draw, 90, 55, 0, 1000);
        assertEquals(1, this.tooltips.size());
        // The row spans 40 to 60 unshifted and is drawn 30 higher
        assertArrayEquals(new int[]{0, 30},this.tooltipPositions.get(0));
    }

    @Test
    public void theReleaseGoesToThePressedLayerWhenAnotherLayerOpenedSince(){
        this.root.init(100, 60);
        int[] released = {0};
        int[] dragged = {0};
        TestWidget first = new TestWidget("first", 10, 10) {
            @Override
            public boolean mouseClicked(MouseInput input, boolean doubleClick){
                return true;
            }

            @Override
            public boolean mouseReleased(MouseInput input){
                released[0]++;
                return true;
            }

            @Override
            public boolean mouseDragged(MouseInput input, double dragX, double dragY){
                dragged[0]++;
                return true;
            }
        };
        this.root.openLayer(first);
        assertTrue(this.root.mouseClicked(click(5, 5), false));
        TestWidget second = new TestWidget("second", 10, 10);
        this.root.openLayer(second);
        assertTrue(this.root.mouseDragged(click(6, 6), 1, 1));
        assertEquals(1, dragged[0]);
        assertTrue(this.root.mouseReleased(click(6, 6)));
        assertEquals(1, released[0]);
        assertFalse(this.root.mouseReleased(click(6, 6)));
        assertEquals(1, released[0]);
    }

    @Test
    public void aLayerClosedAndOpenedAgainInOneEventIsAttachedAgain(){
        this.root.init(100, 60);
        TestWidget layer = new TestWidget("layer", 10, 10){
            @Override
            public boolean keyPressed(KeyInput input){
                this.getContext().closeLayer(this);
                this.getContext().openLayer(this);
                return true;
            }
        };
        this.root.openLayer(layer);
        assertEquals(1, layer.attachCount);
        assertTrue(this.root.keyPressed(key(Keys.ENTER)));
        assertEquals(List.of(layer), this.root.getLayers());
        assertEquals(1, layer.detachCount);
        assertEquals(2, layer.attachCount);
        assertTrue(layer.isAttached());
    }

    @Test
    public void narrationReadsTheFocusedWidgetThenTheHoveredOne(){
        this.root.init(100, 60);
        assertNull(this.root.getNarratedWidget(300, 300));
        assertSame(this.b, this.root.getNarratedWidget(10, 25));
        this.root.keyPressed(key(Keys.TAB));
        assertSame(this.a, this.root.getNarratedWidget(10, 25));
    }

    @Test
    public void aNarrationRequestIsTakenOnceAndReadsThatWidget(){
        this.root.init(100, 60);
        this.root.keyPressed(key(Keys.TAB));
        this.root.narrate(this.b);
        assertSame(this.b, this.root.takeNarrationRequest());
        assertNull(this.root.takeNarrationRequest());
        assertSame(this.b, this.root.getNarratedWidget(0, 0));
        this.root.narrate(new com.supermartijn642.papyrus.api.screen.Narration() {
            @Override
            public void title(Message message){
            }

            @Override
            public void position(Message message){
            }

            @Override
            public void hint(Message message){
            }

            @Override
            public void usage(Message message){
            }
        }, 0, 0);
        assertSame(this.a, this.root.getNarratedWidget(0, 0));
    }

    private static void assertArrayEquals(int[] expected, int[] actual){
        org.junit.jupiter.api.Assertions.assertArrayEquals(expected, actual);
    }
}

package com.supermartijn642.papyrus.core.screen.root;

import com.supermartijn642.papyrus.api.screen.ArrowNavigation;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.TestWidget;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class FocusManagerTest {

    private static KeyInput key(int key){
        return new KeyInput(key, 0, 0);
    }

    private static KeyInput key(int key, int modifiers){
        return new KeyInput(key, 0, modifiers);
    }

    private static TestWidget button(String name){
        return new TestWidget(name, 50, 10).focusable();
    }

    private static ContainerWidget container(com.supermartijn642.papyrus.api.screen.Layout layout, ArrowNavigation navigation,
                                             Widget... children){
        ContainerWidget container = new ContainerWidget(layout);
        container.setArrowNavigation(navigation);
        for(Widget child : children)
            container.add(child);
        return container;
    }

    private static <W extends Widget> W place(W root){
        root.setBounds(new Rect(0, 0, 100, 100));
        return root;
    }

    @Test
    public void tabWalksTheFocusableWidgetsInReadingOrderAndWraps(){
        TestWidget a = button("a"), b1 = button("b1"), hidden = button("hidden"), b2 = button("b2"), disabled = button("disabled");
        TestWidget plain = new TestWidget("plain", 50, 10), d = button("d");
        hidden.setVisible(false);
        disabled.setEnabled(false);
        ContainerWidget row = container(Layouts.row(0), ArrowNavigation.NONE, b1, hidden, b2);
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, a, row, disabled, plain, d));
        FocusManager manager = new FocusManager(root);

        assertEquals(List.of(a, b1, b2, d), manager.getFocusOrder());
        assertNull(manager.getFocus());
        assertTrue(manager.handleNavigation(key(Keys.TAB)));
        assertSame(a, manager.getFocus());
        assertTrue(manager.isKeyboard());
        assertTrue(a.isFocused());
        manager.handleNavigation(key(Keys.TAB));
        assertSame(b1, manager.getFocus());
        assertFalse(a.isFocused());
        manager.handleNavigation(key(Keys.TAB));
        assertSame(b2, manager.getFocus());
        manager.handleNavigation(key(Keys.TAB));
        assertSame(d, manager.getFocus());
        manager.handleNavigation(key(Keys.TAB));
        assertSame(a, manager.getFocus());
    }

    @Test
    public void shiftTabWalksBackwardsAndWraps(){
        TestWidget a = button("a"), b = button("b"), c = button("c");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, a, b, c));
        FocusManager manager = new FocusManager(root);
        KeyInput back = key(Keys.TAB, Keys.MOD_SHIFT);

        assertTrue(manager.handleNavigation(back));
        assertSame(c, manager.getFocus());
        manager.handleNavigation(back);
        assertSame(b, manager.getFocus());
        manager.handleNavigation(back);
        assertSame(a, manager.getFocus());
        manager.handleNavigation(back);
        assertSame(c, manager.getFocus());
    }

    @Test
    public void tabWithControlOrAltIsIgnored(){
        TestWidget a = button("a");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, a));
        FocusManager manager = new FocusManager(root);
        assertFalse(manager.handleNavigation(key(Keys.TAB, Keys.MOD_CONTROL)));
        assertFalse(manager.handleNavigation(key(Keys.TAB, Keys.MOD_ALT)));
        assertNull(manager.getFocus());
    }

    @Test
    public void tabWithNothingToFocusDoesNothing(){
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, new TestWidget("plain", 10, 10)));
        FocusManager manager = new FocusManager(root);
        assertFalse(manager.handleNavigation(key(Keys.TAB)));
    }

    @Test
    public void tabWithOneFocusableWidgetDoesNotReportAMove(){
        TestWidget a = button("a");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, a));
        FocusManager manager = new FocusManager(root);
        assertTrue(manager.handleNavigation(key(Keys.TAB)));
        assertFalse(manager.handleNavigation(key(Keys.TAB)));
        assertSame(a, manager.getFocus());
    }

    @Test
    public void everyLayerHasItsOwnFocusOrder(){
        TestWidget a = button("a"), b = button("b"), x = button("x"), y = button("y");
        ContainerWidget base = place(container(Layouts.column(0), ArrowNavigation.NONE, a, b));
        ContainerWidget layer = place(container(Layouts.column(0), ArrowNavigation.NONE, x, y));
        FocusManager baseManager = new FocusManager(base), layerManager = new FocusManager(layer);
        baseManager.handleNavigation(key(Keys.TAB));
        layerManager.handleNavigation(key(Keys.TAB));
        layerManager.handleNavigation(key(Keys.TAB));
        assertSame(a, baseManager.getFocus());
        assertSame(y, layerManager.getFocus());
        assertEquals(List.of(x, y), layerManager.getFocusOrder());
        layerManager.handleNavigation(key(Keys.TAB));
        assertSame(x, layerManager.getFocus());
        assertSame(a, baseManager.getFocus());
    }

    @Test
    public void verticalContainerMovesBetweenItemsKeepingTheColumn(){
        TestWidget[][] cells = new TestWidget[3][2];
        Widget[] rows = new Widget[3];
        for(int i = 0; i < 3; i++){
            cells[i][0] = button("r" + i + "c0");
            cells[i][1] = button("r" + i + "c1");
            rows[i] = container(Layouts.row(0), ArrowNavigation.NONE, cells[i][0], cells[i][1]);
        }
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.VERTICAL, rows));
        FocusManager manager = new FocusManager(root);

        manager.setFocus(cells[0][1], true);
        assertTrue(manager.handleNavigation(key(Keys.DOWN)));
        assertSame(cells[1][1], manager.getFocus());
        assertTrue(manager.handleNavigation(key(Keys.DOWN)));
        assertSame(cells[2][1], manager.getFocus());
        assertFalse(manager.handleNavigation(key(Keys.DOWN)));
        assertSame(cells[2][1], manager.getFocus());
        assertTrue(manager.handleNavigation(key(Keys.UP)));
        assertSame(cells[1][1], manager.getFocus());
        manager.setFocus(cells[1][0], true);
        manager.handleNavigation(key(Keys.UP));
        assertSame(cells[0][0], manager.getFocus());
        assertFalse(manager.handleNavigation(key(Keys.UP)));
        assertFalse(manager.handleNavigation(key(Keys.LEFT)));
        assertFalse(manager.handleNavigation(key(Keys.RIGHT)));
        assertSame(cells[0][0], manager.getFocus());
    }

    @Test
    public void horizontalContainerMovesLeftAndRight(){
        TestWidget a = button("a"), b = button("b"), c = button("c");
        ContainerWidget root = place(container(Layouts.row(0), ArrowNavigation.HORIZONTAL, a, b, c));
        FocusManager manager = new FocusManager(root);
        manager.setFocus(a, true);
        assertFalse(manager.handleNavigation(key(Keys.LEFT)));
        assertTrue(manager.handleNavigation(key(Keys.RIGHT)));
        assertSame(b, manager.getFocus());
        assertTrue(manager.handleNavigation(key(Keys.RIGHT)));
        assertSame(c, manager.getFocus());
        assertFalse(manager.handleNavigation(key(Keys.RIGHT)));
        assertFalse(manager.handleNavigation(key(Keys.UP)));
        assertFalse(manager.handleNavigation(key(Keys.DOWN)));
        assertTrue(manager.handleNavigation(key(Keys.LEFT)));
        assertSame(b, manager.getFocus());
    }

    @Test
    public void containersWithoutArrowNavigationLeaveArrowsAlone(){
        TestWidget a = button("a"), b = button("b");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, a, b));
        FocusManager manager = new FocusManager(root);
        manager.setFocus(a, true);
        assertFalse(manager.handleNavigation(key(Keys.DOWN)));
        assertSame(a, manager.getFocus());
    }

    @Test
    public void gridMovesToTheNearestWidgetInTheDirection(){
        TestWidget w0 = button("w0"), w1 = button("w1"), w2 = button("w2"), w3 = button("w3");
        ContainerWidget root = place(container(Layouts.grid(2, 0, 0), ArrowNavigation.GRID, w0, w1, w2, w3));
        FocusManager manager = new FocusManager(root);
        manager.setFocus(w0, true);
        assertFalse(manager.handleNavigation(key(Keys.LEFT)));
        assertFalse(manager.handleNavigation(key(Keys.UP)));
        assertTrue(manager.handleNavigation(key(Keys.RIGHT)));
        assertSame(w1, manager.getFocus());
        assertFalse(manager.handleNavigation(key(Keys.RIGHT)));
        assertTrue(manager.handleNavigation(key(Keys.DOWN)));
        assertSame(w3, manager.getFocus());
        assertFalse(manager.handleNavigation(key(Keys.DOWN)));
        assertTrue(manager.handleNavigation(key(Keys.LEFT)));
        assertSame(w2, manager.getFocus());
        assertTrue(manager.handleNavigation(key(Keys.UP)));
        assertSame(w0, manager.getFocus());
    }

    @Test
    public void arrowsLeaveAGridFromItsEdgeThroughTheContainerAbove(){
        TestWidget w0 = button("w0"), w1 = button("w1"), below = button("below");
        ContainerWidget grid = container(Layouts.grid(2, 0, 0), ArrowNavigation.GRID, w0, w1);
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.VERTICAL, grid, below));
        FocusManager manager = new FocusManager(root);
        manager.setFocus(w1, true);
        assertTrue(manager.handleNavigation(key(Keys.DOWN)));
        assertSame(below, manager.getFocus());
        assertTrue(manager.handleNavigation(key(Keys.UP)));
        // The button is centred between both grid widgets, so the first one wins the tie
        assertSame(w0, manager.getFocus());
    }

    @Test
    public void arrowsWithModifiersOrWithoutFocusDoNothing(){
        TestWidget a = button("a"), b = button("b");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.VERTICAL, a, b));
        FocusManager manager = new FocusManager(root);
        assertFalse(manager.handleNavigation(key(Keys.DOWN)));
        manager.setFocus(a, true);
        assertFalse(manager.handleNavigation(key(Keys.DOWN, Keys.MOD_SHIFT)));
        assertFalse(manager.handleNavigation(key(Keys.DOWN, Keys.MOD_CONTROL)));
        assertFalse(manager.handleNavigation(key(Keys.DOWN, Keys.MOD_ALT)));
        assertSame(a, manager.getFocus());
    }

    @Test
    public void otherKeysAreNotNavigation(){
        TestWidget a = button("a");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.VERTICAL, a));
        FocusManager manager = new FocusManager(root);
        manager.setFocus(a, true);
        assertFalse(manager.handleNavigation(key(Keys.ESCAPE)));
        assertFalse(manager.handleNavigation(key(Keys.ENTER)));
    }

    @Test
    public void focusPathRunsFromTheLayerToTheFocusedWidget(){
        TestWidget a = button("a"), b = button("b");
        ContainerWidget row = container(Layouts.row(0), ArrowNavigation.NONE, a, b);
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, row));
        FocusManager manager = new FocusManager(root);
        assertTrue(manager.getFocusPath().isEmpty());
        manager.setFocus(b, false);
        assertEquals(List.of(root, row, b), manager.getFocusPath());
        assertFalse(manager.isKeyboard());
    }

    @Test
    public void validateClearsFocusOfHiddenOrRemovedWidgets(){
        TestWidget a = button("a"), b = button("b");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, a, b));
        FocusManager manager = new FocusManager(root);

        manager.setFocus(a, true);
        manager.validate();
        assertSame(a, manager.getFocus());
        a.setVisible(false);
        manager.validate();
        assertNull(manager.getFocus());
        assertFalse(a.isFocused());

        a.setVisible(true);
        manager.setFocus(b, true);
        b.setEnabled(false);
        manager.validate();
        assertNull(manager.getFocus());

        b.setEnabled(true);
        manager.setFocus(b, true);
        root.remove(b);
        manager.validate();
        assertNull(manager.getFocus());
        assertFalse(b.isFocused());
    }

    @Test
    public void validateClearsFocusWhenAParentIsHidden(){
        TestWidget a = button("a");
        ContainerWidget row = container(Layouts.row(0), ArrowNavigation.NONE, a);
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, row));
        FocusManager manager = new FocusManager(root);
        manager.setFocus(a, true);
        row.setVisible(false);
        manager.validate();
        assertNull(manager.getFocus());
    }

    @Test
    public void aContainerAndALayerCanPutTheFocusInAnotherOrder(){
        TestWidget a = button("a"), b = button("b"), last = button("last");
        class Reversed extends ContainerWidget implements FocusOrder {

            private Reversed(){
                super(Layouts.column(0));
            }

            @Override
            public List<? extends Widget> getFocusChildren(){
                return this.getChildren().reversed();
            }

            @Override
            public void arrangeFocus(List<Widget> order){
                order.remove(last);
                order.addFirst(last);
            }
        }
        ContainerWidget root = new Reversed();
        ContainerWidget inner = container(Layouts.column(0), ArrowNavigation.NONE, a, b);
        root.add(last);
        root.add(inner);
        place(root);
        FocusManager manager = new FocusManager(root);
        assertEquals(List.of(last, a, b), manager.getFocusOrder());
        assertEquals(List.of(root, inner, b), FocusManager.getPath(root, b));
        assertEquals(List.of(), FocusManager.getPath(inner, last));
    }

    @Test
    public void settingFocusToNullClearsIt(){
        TestWidget a = button("a");
        ContainerWidget root = place(container(Layouts.column(0), ArrowNavigation.NONE, a));
        FocusManager manager = new FocusManager(root);
        manager.setFocus(a, true);
        manager.setFocus(null, true);
        assertNull(manager.getFocus());
        assertFalse(manager.isKeyboard());
        assertFalse(a.isFocused());
    }
}

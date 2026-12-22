package com.supermartijn642.papyrus.core.screen.layout;

import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.Layout;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.screen.TestWidget;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LayoutsTest {

    private static void arrange(Layout layout, Rect area, Widget... children){
        layout.arrange(List.of(children), area);
    }

    @Test
    public void columnStacksChildrenWithGap(){
        TestWidget a = new TestWidget("a", 10, 4), b = new TestWidget("b", 20, 6);
        Layout layout = Layouts.column(2);
        arrange(layout, new Rect(5, 7, 30, 100), a, b);
        assertEquals(new Rect(5, 7, 30, 4), a.getBounds());
        assertEquals(new Rect(5, 13, 30, 6), b.getBounds());
        assertEquals(20, layout.getPreferredWidth(List.of(a, b)));
        assertEquals(12, layout.getPreferredHeight(List.of(a, b), 30));
    }

    @Test
    public void columnSkipsInvisibleChildren(){
        TestWidget a = new TestWidget("a", 10, 4), b = new TestWidget("b", 20, 6), c = new TestWidget("c", 10, 5);
        b.setVisible(false);
        Layout layout = Layouts.column(2);
        arrange(layout, new Rect(0, 0, 30, 100), a, b, c);
        assertEquals(new Rect(0, 0, 30, 4), a.getBounds());
        assertEquals(new Rect(0, 6, 30, 5), c.getBounds());
        assertEquals(11, layout.getPreferredHeight(List.of(a, b, c), 30));
        assertEquals(10, layout.getPreferredWidth(List.of(a, b, c)));
    }

    @Test
    public void rowGivesPreferredWidths(){
        TestWidget a = new TestWidget("a", 10, 4), b = new TestWidget("b", 20, 6);
        Layout layout = Layouts.row(2);
        arrange(layout, new Rect(0, 0, 100, 8), a, b);
        assertEquals(new Rect(0, 0, 10, 8), a.getBounds());
        assertEquals(new Rect(12, 0, 20, 8), b.getBounds());
        assertEquals(32, layout.getPreferredWidth(List.of(a, b)));
        assertEquals(6, layout.getPreferredHeight(List.of(a, b), 100));
    }

    @Test
    public void rowGivesLeftoverToTheWeightedChild(){
        TestWidget a = new TestWidget("a", 10, 4), b = new TestWidget("b", 20, 6);
        arrange(Layouts.row(2, 0, 1), new Rect(0, 0, 100, 8), a, b);
        assertEquals(new Rect(0, 0, 10, 8), a.getBounds());
        assertEquals(new Rect(12, 0, 88, 8), b.getBounds());
    }

    @Test
    public void rowSplitsLeftoverInProportion(){
        TestWidget a = new TestWidget("a", 10, 4), b = new TestWidget("b", 20, 6);
        arrange(Layouts.row(2, 1, 3), new Rect(0, 0, 100, 8), a, b);
        assertEquals(new Rect(0, 0, 27, 8), a.getBounds());
        assertEquals(new Rect(29, 0, 71, 8), b.getBounds());
    }

    @Test
    public void rowWeightsFollowTheIndexAmongAllChildren(){
        TestWidget a = new TestWidget("a", 10, 4), b = new TestWidget("b", 10, 4), c = new TestWidget("c", 10, 4);
        a.setVisible(false);
        arrange(Layouts.row(0, 0, 0, 1), new Rect(0, 0, 50, 8), a, b, c);
        assertEquals(new Rect(0, 0, 10, 8), b.getBounds());
        assertEquals(new Rect(10, 0, 40, 8), c.getBounds());
    }

    @Test
    public void rowShrinksUnweightedChildrenToTheirMinimumFirst(){
        TestWidget a = new TestWidget("a", 40, 10, 4), b = new TestWidget("b", 40, 10, 4);
        arrange(Layouts.row(2), new Rect(0, 0, 62, 8), a, b);
        assertEquals(new Rect(0, 0, 30, 8), a.getBounds());
        assertEquals(new Rect(32, 0, 30, 8), b.getBounds());
    }

    @Test
    public void rowShrinksWeightedChildrenOnlyAfterTheOthersAreAtTheirMinimum(){
        TestWidget a = new TestWidget("a", 40, 10, 4), b = new TestWidget("b", 40, 10, 4);
        arrange(Layouts.row(2, 0, 1), new Rect(0, 0, 62, 8), a, b);
        assertEquals(new Rect(0, 0, 20, 8), a.getBounds());
        assertEquals(new Rect(22, 0, 40, 8), b.getBounds());
        arrange(Layouts.row(2, 0, 1), new Rect(0, 0, 22, 8), a, b);
        assertEquals(new Rect(0, 0, 10, 8), a.getBounds());
        assertEquals(new Rect(12, 0, 10, 8), b.getBounds());
    }

    @Test
    public void rowOverflowsWhenEveryChildIsAtItsMinimum(){
        TestWidget a = new TestWidget("a", 40, 10, 4), b = new TestWidget("b", 40, 10, 4);
        arrange(Layouts.row(2, 0, 1), new Rect(0, 0, 10, 8), a, b);
        assertEquals(new Rect(0, 0, 10, 8), a.getBounds());
        assertEquals(new Rect(12, 0, 10, 8), b.getBounds());
    }

    @Test
    public void rowSkipsInvisibleChildren(){
        TestWidget a = new TestWidget("a", 10, 4), b = new TestWidget("b", 20, 6), c = new TestWidget("c", 10, 5);
        b.setVisible(false);
        Layout layout = Layouts.row(3);
        arrange(layout, new Rect(0, 0, 100, 8), a, b, c);
        assertEquals(new Rect(0, 0, 10, 8), a.getBounds());
        assertEquals(new Rect(13, 0, 10, 8), c.getBounds());
        assertEquals(23, layout.getPreferredWidth(List.of(a, b, c)));
    }

    @Test
    public void gridFillsRowByRowWithEqualColumns(){
        TestWidget a = new TestWidget("a", 5, 5), b = new TestWidget("b", 5, 8), c = new TestWidget("c", 5, 4);
        Layout layout = Layouts.grid(2, 2, 3);
        arrange(layout, new Rect(0, 0, 41, 100), a, b, c);
        assertEquals(new Rect(0, 0, 20, 8), a.getBounds());
        assertEquals(new Rect(22, 0, 19, 8), b.getBounds());
        assertEquals(new Rect(0, 11, 20, 4), c.getBounds());
        assertEquals(15, layout.getPreferredHeight(List.of(a, b, c), 41));
        assertEquals(12, layout.getPreferredWidth(List.of(a, b, c)));
    }

    @Test
    public void gridSkipsInvisibleChildren(){
        TestWidget a = new TestWidget("a", 5, 5), b = new TestWidget("b", 5, 8), c = new TestWidget("c", 5, 4);
        b.setVisible(false);
        arrange(Layouts.grid(2, 0, 0), new Rect(0, 0, 40, 100), a, b, c);
        assertEquals(new Rect(0, 0, 20, 5), a.getBounds());
        assertEquals(new Rect(20, 0, 20, 5), c.getBounds());
    }

    @Test
    public void stackGivesEveryChildTheWholeArea(){
        TestWidget a = new TestWidget("a", 5, 5), b = new TestWidget("b", 15, 8);
        Layout layout = Layouts.stack();
        arrange(layout, new Rect(3, 4, 50, 60), a, b);
        assertEquals(new Rect(3, 4, 50, 60), a.getBounds());
        assertEquals(new Rect(3, 4, 50, 60), b.getBounds());
        assertEquals(15, layout.getPreferredWidth(List.of(a, b)));
        assertEquals(8, layout.getPreferredHeight(List.of(a, b), 50));
    }

    @Test
    public void paddedLaysOutInsideTheMargin(){
        TestWidget a = new TestWidget("a", 10, 5);
        Layout layout = Layouts.padded(Layouts.column(0), 1, 2, 3, 4);
        arrange(layout, new Rect(10, 10, 50, 50), a);
        assertEquals(new Rect(11, 12, 46, 5), a.getBounds());
        assertEquals(14, layout.getPreferredWidth(List.of(a)));
        assertEquals(11, layout.getPreferredHeight(List.of(a), 50));
    }

    @Test
    public void containerPlacesChildrenWhenAddedAndResized(){
        ContainerWidget container = new ContainerWidget(Layouts.column(1));
        TestWidget a = container.add(new TestWidget("a", 10, 4));
        TestWidget b = container.add(new TestWidget("b", 10, 6));
        container.setBounds(new Rect(0, 0, 20, 50));
        assertEquals(new Rect(0, 0, 20, 4), a.getBounds());
        assertEquals(new Rect(0, 5, 20, 6), b.getBounds());
        container.setBounds(new Rect(2, 3, 30, 50));
        assertEquals(new Rect(2, 3, 30, 4), a.getBounds());
        assertEquals(new Rect(2, 8, 30, 6), b.getBounds());
        a.setVisible(false);
        container.relayout();
        assertEquals(new Rect(2, 3, 30, 6), b.getBounds());
    }
}

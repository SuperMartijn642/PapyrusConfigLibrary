package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.Rect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PageGeometryTest {

    private static final int[][] SIZES = {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}};

    @Test
    public void breakpoints(){
        assertEquals(PageGeometry.Mode.NARROW, PageGeometry.modeFor(320));
        assertEquals(PageGeometry.Mode.NARROW, PageGeometry.modeFor(399));
        assertEquals(PageGeometry.Mode.MEDIUM, PageGeometry.modeFor(400));
        assertEquals(PageGeometry.Mode.MEDIUM, PageGeometry.modeFor(599));
        assertEquals(PageGeometry.Mode.WIDE, PageGeometry.modeFor(600));
        assertEquals(PageGeometry.Mode.WIDE, PageGeometry.modeFor(1920));
    }

    @Test
    public void theWindowFloatsInTheMiddle(){
        for(int[] size : SIZES){
            Rect screen = new Rect(0, 0, size[0], size[1]);
            Rect window = PageGeometry.compute(screen, true).window();
            assertTrue(window.x() > 0 && window.y() > 0 && window.right() < size[0] && window.bottom() < size[1], "outside the screen at " + size[0]);
            assertTrue(Math.abs(window.x() - (screen.right() - window.right())) <= 1, "not centered at " + size[0]);
            assertTrue(Math.abs(window.y() - (screen.bottom() - window.bottom())) <= 1, "not centered at " + size[0]);
        }
    }

    @Test
    public void partsStayInTheWindowAndDontOverlap(){
        for(int[] size : SIZES){
            for(boolean tabs : new boolean[]{true, false}){
                PageGeometry geometry = PageGeometry.compute(new Rect(0, 0, size[0], size[1]), tabs);
                String at = " at " + size[0] + "x" + size[1] + (tabs ? " with tabs" : " without tabs");
                List<Rect> parts = List.of(geometry.header(), geometry.tabs(), geometry.outline(), geometry.tools(), geometry.toolbar(), geometry.list());
                for(int i = 0; i < parts.size(); i++){
                    assertInside(geometry.window(), parts.get(i), "part " + i + at);
                    for(int j = i + 1; j < parts.size(); j++)
                        assertFalse(overlap(parts.get(i), parts.get(j)), "parts " + i + " and " + j + at);
                }
                assertTrue(geometry.list().width() > 0 && geometry.list().height() > 0, "no list" + at);
                assertTrue(geometry.header().width() > 0 && geometry.header().height() > 0, "no header" + at);
                assertEquals(tabs, geometry.tabs().height() > 0, "tabs" + at);
            }
        }
    }

    @Test
    public void onlyASmallSidebarGrowsForItsNames(){
        Rect small = new Rect(0, 0, 427, 240);
        assertEquals(PageGeometry.SMALL_SIDEBAR_WIDTH, PageGeometry.compute(small, true, 0).sidebar().width());
        assertEquals(110, PageGeometry.compute(small, true, 110).sidebar().width());
        PageGeometry grown = PageGeometry.compute(small, true, 1000);
        assertTrue(grown.sidebar().width() > 110 && grown.sidebar().width() <= PageGeometry.SIDEBAR_WIDTH);
        assertTrue(grown.list().width() >= 260, "the list is " + grown.list().width() + " wide");
        Rect large = new Rect(0, 0, 960, 540);
        assertEquals(PageGeometry.compute(large, true), PageGeometry.compute(large, true, 1000));
    }

    @Test
    public void narrowHasNoSidebarOrPanel(){
        PageGeometry geometry = PageGeometry.compute(new Rect(0, 0, 320, 240), true);
        assertEquals(PageGeometry.Mode.NARROW, geometry.mode());
        assertEquals(0, geometry.sidebar().width());
        assertEquals(0, geometry.outline().width());
        assertEquals(0, geometry.panel().width());
    }

    @Test
    public void theSidebarHoldsItsParts(){
        for(int[] size : SIZES){
            PageGeometry geometry = PageGeometry.compute(new Rect(0, 0, size[0], size[1]), true);
            if(!geometry.mode().hasSidebar())
                continue;
            assertInside(geometry.window(), geometry.sidebar(), "sidebar");
            for(Rect part : List.of(geometry.header(), geometry.tabs(), geometry.outline(), geometry.tools()))
                assertInside(geometry.sidebar(), part, "sidebar part at " + size[0]);
            assertTrue(geometry.list().x() >= geometry.sidebar().right(), "the list is over the sidebar at " + size[0]);
        }
    }

    @Test
    public void thePanelIsBesideTheList(){
        PageGeometry geometry = PageGeometry.compute(new Rect(0, 0, 640, 360), true);
        assertEquals(PageGeometry.Mode.WIDE, geometry.mode());
        assertEquals(PageGeometry.PANEL_WIDTH, geometry.panel().width());
        assertEquals(geometry.window().right(), geometry.panel().right());
        assertInside(geometry.window(), geometry.panel(), "panel");
        assertFalse(overlap(geometry.panel(), geometry.list()));
        assertFalse(overlap(geometry.panel(), geometry.sidebar()));
        // The bar above the list runs on over the panel's top, above what the panel shows
        assertTrue(geometry.toolbar().bottom() <= geometry.panel().y() + PageGeometry.LIST_TOP);
    }

    @Test
    public void tinyScreensDontBreak(){
        PageGeometry geometry = PageGeometry.compute(new Rect(0, 0, 100, 50), true);
        assertFalse(geometry.mode().hasSidebar());
        assertEquals(0, geometry.list().height());
        for(Rect part : List.of(geometry.window(), geometry.header(), geometry.tabs(), geometry.tools(), geometry.toolbar(), geometry.list()))
            assertTrue(part.width() >= 0 && part.height() >= 0);
    }

    private static void assertInside(Rect outer, Rect inner, String name){
        if(inner.width() == 0 || inner.height() == 0)
            return;
        assertTrue(inner.x() >= outer.x() && inner.y() >= outer.y() && inner.right() <= outer.right() && inner.bottom() <= outer.bottom(), name + " " + inner + " leaves " + outer);
    }

    private static boolean overlap(Rect first, Rect second){
        if(first.width() == 0 || first.height() == 0 || second.width() == 0 || second.height() == 0)
            return false;
        return first.x() < second.right() && second.x() < first.right() && first.y() < second.bottom() && second.y() < first.bottom();
    }
}

package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.screen.Rect;

import java.util.Locale;

/**
 * Where the parts of the config screen go for a screen size. The screen is one floating window: a sidebar with the mod's
 * name, the tabs, the sections and the tool buttons, the value list with a bar above it, and a panel with the preview and
 * details on the right. Pure, so the breakpoints are tested without the game.
 * @param window  the whole window
 * @param sidebar the darker column on the left, empty when narrow
 * @param header  the mod's icon, name and version
 * @param tabs    the tab switch, zero high without tabs
 * @param outline the sections, empty when narrow
 * @param tools   the row of icon buttons for undo, redo, resetting the tab and About
 * @param toolbar the bar above the list with the search field, the filters and the close button
 * @param list    the value list, up to the bottom of the window
 * @param panel   the column with the preview and details, empty when it doesn't fit
 */
public record PageGeometry(Mode mode, Rect window, Rect sidebar, Rect header, Rect tabs, Rect outline, Rect tools, Rect toolbar, Rect list, Rect panel) {

    /**
     * From this screen width the sidebar shows.
     */
    public static final int SIDEBAR_BREAKPOINT = 400;
    /**
     * From this screen width the panel shows beside the list.
     */
    public static final int PANEL_BREAKPOINT = 600;
    public static final int SIDEBAR_WIDTH = 132;
    /**
     * The sidebar's width in windows up to {@link #SMALL_WINDOW} wide.
     */
    public static final int SMALL_SIDEBAR_WIDTH = 98;
    public static final int SMALL_WINDOW = 440;
    /**
     * The least width a sidebar that grows for its names leaves the list.
     */
    private static final int SMALL_LIST_WIDTH = 260;
    public static final int PANEL_WIDTH = 174;
    public static final int BAR_HEIGHT = 16;
    public static final int TABS_HEIGHT = 18;
    /**
     * From the top of the window to the list and to the panel's content.
     */
    public static final int LIST_TOP = 34;
    private static final int MARGIN = 10;
    /**
     * How much wider the sidebar is than the header in it.
     */
    static final int HEADER_SPACE = MARGIN + 4;
    /**
     * How much wider the sidebar is than the sections in it.
     */
    static final int OUTLINE_SPACE = 12;

    public enum Mode {
        /**
         * No sidebar: a menu button opens the sections, and the preview sits in the list.
         */
        NARROW,
        /**
         * The sidebar on the left, the preview sits in the list.
         */
        MEDIUM,
        /**
         * The sidebar on the left and the panel on the right.
         */
        WIDE;

        public String getName(){
            return this.name().toLowerCase(Locale.ROOT);
        }

        public boolean hasSidebar(){
            return this != NARROW;
        }

        public boolean hasPanel(){
            return this == WIDE;
        }
    }

    public static Mode modeFor(int screenWidth){
        if(screenWidth >= PANEL_BREAKPOINT)
            return Mode.WIDE;
        if(screenWidth >= SIDEBAR_BREAKPOINT)
            return Mode.MEDIUM;
        return Mode.NARROW;
    }

    /**
     * The floating window for a screen, centered. It grows a little on very large screens.
     */
    public static Rect window(Rect screen, Mode mode){
        int width = switch(mode){
            case WIDE -> Math.min(screen.width() - 16, clamp(screen.width() * 55 / 100, 740, 1000));
            case MEDIUM -> Math.min(screen.width() - 24, 580);
            case NARROW -> screen.width() - 12;
        };
        int height = Math.min(screen.height() - (mode == Mode.NARROW ? 12 : 20), Math.max(330, screen.height() * 6 / 10));
        width = Math.max(0, width);
        height = Math.max(0, height);
        return new Rect(screen.x() + (screen.width() - width) / 2, screen.y() + (screen.height() - height) / 2, width, height);
    }

    /**
     * @param screen  the whole screen
     * @param hasTabs whether the tab switch shows (more than one tab)
     */
    public static PageGeometry compute(Rect screen, boolean hasTabs){
        return compute(screen, hasTabs, 0);
    }

    /**
     * @param screen        the whole screen
     * @param hasTabs       whether the tab switch shows (more than one tab)
     * @param sidebarWanted the sidebar width at which its names fit; a small sidebar grows towards it
     */
    public static PageGeometry compute(Rect screen, boolean hasTabs, int sidebarWanted){
        Mode mode = modeFor(screen.width());
        Rect window = window(screen, mode);
        return mode.hasSidebar() ? withSidebar(mode, window, hasTabs, sidebarWanted) : narrow(window, hasTabs);
    }

    private static PageGeometry withSidebar(Mode mode, Rect window, boolean hasTabs, int sidebarWanted){
        int x = window.x(), y = window.y();
        int sidebarWidth = window.width() > SMALL_WINDOW ? SIDEBAR_WIDTH
            : clamp(sidebarWanted, SMALL_SIDEBAR_WIDTH, Math.min(SIDEBAR_WIDTH, window.width() - MARGIN - 6 - SMALL_LIST_WIDTH));
        Rect sidebar = new Rect(x, y, sidebarWidth, window.height());
        Rect header = new Rect(x + MARGIN, y + MARGIN, sidebarWidth - HEADER_SPACE, 22);
        Rect tabs = new Rect(x + MARGIN, y + 38, sidebarWidth - MARGIN * 2, hasTabs ? TABS_HEIGHT : 0);
        Rect tools = new Rect(x + MARGIN - 2, window.bottom() - BAR_HEIGHT - 8, sidebarWidth - MARGIN * 2 + 4, BAR_HEIGHT);
        int outlineY = hasTabs ? y + 64 : y + 42;
        Rect outline = new Rect(x + 6, outlineY, sidebarWidth - OUTLINE_SPACE, Math.max(0, tools.y() - 4 - outlineY));

        int panelWidth = mode.hasPanel() ? PANEL_WIDTH : 0;
        Rect panel = new Rect(window.right() - panelWidth, y, panelWidth, window.height());
        int contentX = sidebar.right() + MARGIN;
        Rect toolbar = new Rect(contentX, y + 9, Math.max(0, window.right() - 8 - contentX), BAR_HEIGHT);
        Rect list = new Rect(contentX, y + LIST_TOP, Math.max(0, panel.x() - 6 - contentX), Math.max(0, window.height() - LIST_TOP - 3));
        return new PageGeometry(mode, window, sidebar, header, tabs, outline, tools, toolbar, list, panel);
    }

    private static PageGeometry narrow(Rect window, boolean hasTabs){
        int x = window.x() + 8, y = window.y(), width = Math.max(0, window.width() - 16);
        Rect toolbar = new Rect(x, y + 8, width, BAR_HEIGHT);
        int tabsWidth = hasTabs ? Math.min(140, width / 2) : 0;
        Rect header = new Rect(x, y + 28, Math.max(0, width - tabsWidth - 4), TABS_HEIGHT);
        Rect tabs = new Rect(x + width - tabsWidth, y + 28, tabsWidth, hasTabs ? TABS_HEIGHT : 0);
        Rect tools = new Rect(x, window.bottom() - BAR_HEIGHT - 5, width, BAR_HEIGHT);
        int listY = y + 50;
        Rect list = new Rect(x, listY, width, Math.max(0, tools.y() - 4 - listY));
        Rect none = new Rect(window.x(), y, 0, 0);
        return new PageGeometry(Mode.NARROW, window, none, header, tabs, none, tools, toolbar, list, none);
    }

    private static int clamp(int value, int minimum, int maximum){
        return Math.max(minimum, Math.min(maximum, value));
    }
}
